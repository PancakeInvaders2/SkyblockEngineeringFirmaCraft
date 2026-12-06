package com.pancake.tfc.skyblock.design.scenariobuilder;

import com.pancake.tfc.skyblock.design.persistence.entities.*;
import com.pancake.tfc.skyblock.design.persistence.entities.Process;
import com.pancake.tfc.skyblock.design.persistence.repositories.*;
import com.pancake.tfc.skyblock.design.reachability.services.ReachabilityResult;
import com.pancake.tfc.skyblock.design.reachability.services.ReachabilityGraphLoader;
import com.pancake.tfc.skyblock.design.reachability.services.ReachabilityService;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ScenarioBuilderService {

    private static final int RESOURCE_SEARCH_LIMIT = 40;
    private static final int RESOURCE_LIST_LIMIT = 100;
    private static final int GRAPH_PROCESS_LIMIT = 40;

    private final ScenarioRepository scenarioRepository;
    private final ScenarioResourceRepository scenarioResourceRepository;
    private final ResourceRepository resourceRepository;
    private final ReachabilityGraphLoader graphLoader;
    private final ReachabilityService reachabilityService;

    public ScenarioBuilderService(
            ScenarioRepository scenarioRepository,
            ScenarioResourceRepository scenarioResourceRepository,
            ResourceRepository resourceRepository,
            ReachabilityGraphLoader graphLoader,
            ReachabilityService reachabilityService
    ) {
        this.scenarioRepository = scenarioRepository;
        this.scenarioResourceRepository = scenarioResourceRepository;
        this.resourceRepository = resourceRepository;
        this.graphLoader = graphLoader;
        this.reachabilityService = reachabilityService;
    }

    @Transactional(readOnly = true)
    public List<Scenario> scenarios() {
        return scenarioRepository.findAll().stream()
                .sorted(Comparator.comparing(Scenario::getName))
                .toList();
    }

    @Transactional(readOnly = true)
    public ScenarioSnapshot snapshot(String scenarioId) {
        return snapshot(scenarioId, null);
    }

    @Transactional(readOnly = true)
    public ScenarioSnapshot snapshot(String scenarioId, String focusResourceId) {
        Scenario scenario = scenario(scenarioId);
        List<ScenarioResource> startingResources =
                scenarioResourceRepository.findAllByScenario_IdOrderByResource_Id(scenarioId);
        ReachabilityGraphLoader.ReachabilityGraphData graph = graphLoader.load();
        ReachabilityResult reachability =
                reachabilityService.infiniteReachableResources(scenarioId);

        Set<String> reachableResourceIds = resourceIds(reachability.reachableResources());
        Set<String> infinitelyReachableResourceIds =
                resourceIds(reachability.infinitelyReachableResources());
        Set<String> reachableTechnologyIds = technologyIds(reachability.reachableTechnologies());
        List<Resource> allResources = graph.resources();
        List<String> reachable = allResources.stream()
                .map(Resource::getId)
                .filter(reachableResourceIds::contains)
                .sorted()
                .toList();
        List<String> unreachable = allResources.stream()
                .map(Resource::getId)
                .filter(id -> !reachableResourceIds.contains(id))
                .sorted()
                .toList();
        List<Process> processes = graph.processes();
        List<Technology> technologies = graph.technologies();
        String graphFocus = graphFocus(
                focusResourceId,
                startingResources,
                reachableResourceIds,
                allResources
        );

        return new ScenarioSnapshot(
                scenario.getId(),
                scenario.getName(),
                startingResources.size(),
                startingResources.stream()
                        .limit(RESOURCE_LIST_LIMIT)
                        .map(resource -> new StartingResource(
                                resource.getResource().getId(),
                                resource.isInfinite()
                        ))
                        .toList(),
                reachable.size(),
                infinitelyReachableResourceIds.size(),
                unreachable.size(),
                reachable.stream().limit(RESOURCE_LIST_LIMIT).toList(),
                unreachable.stream().limit(RESOURCE_LIST_LIMIT).toList(),
                graph(
                        startingResources,
                        reachableResourceIds,
                        infinitelyReachableResourceIds,
                        reachableTechnologyIds,
                        allResources,
                        processes,
                        technologies,
                        graphFocus
                )
        );
    }

    @Transactional(readOnly = true)
    public List<Resource> searchResources(String scenarioId, String query) {
        Scenario scenario = scenario(scenarioId);
        if (query == null || query.isBlank()) {
            return List.of();
        }

        return resourceRepository.findAvailableForScenario(
                scenarioId,
                query.trim(),
                PageRequest.of(0, RESOURCE_SEARCH_LIMIT)
        );
    }

    @Transactional(readOnly = true)
    public List<StartingResource> searchStartingResources(String scenarioId, String query) {
        scenario(scenarioId);
        if (query == null || query.isBlank()) {
            return List.of();
        }
        String normalizedQuery = query.trim().toLowerCase();
        return scenarioResourceRepository
                .findAllByScenario_IdOrderByResource_Id(scenarioId)
                .stream()
                .filter(resource -> resource.getResource().getId()
                        .toLowerCase()
                        .contains(normalizedQuery))
                .limit(RESOURCE_SEARCH_LIMIT)
                .map(resource -> new StartingResource(
                        resource.getResource().getId(),
                        resource.isInfinite()
                ))
                .toList();
    }

    @Transactional
    public void addStartingResource(String scenarioId, String resourceId, boolean infinite) {
        Scenario scenario = scenario(scenarioId);
        Resource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> notFound("Unknown resource: " + resourceId));
        ScenarioResourceId id = new ScenarioResourceId(scenarioId, resourceId);

        scenarioResourceRepository.findById(id).ifPresentOrElse(
                existing -> {
                    existing.setInfinite(infinite);
                    scenarioResourceRepository.save(existing);
                },
                () -> scenarioResourceRepository.save(
                        new ScenarioResource(scenario, resource, infinite)
                )
        );
    }

    @Transactional
    public void setInfinite(String scenarioId, String resourceId, boolean infinite) {
        scenario(scenarioId);
        ScenarioResource scenarioResource = scenarioResourceRepository
                .findById(new ScenarioResourceId(scenarioId, resourceId))
                .orElseThrow(() -> notFound(
                        "Resource is not available in scenario: " + resourceId
                ));
        scenarioResource.setInfinite(infinite);
        scenarioResourceRepository.save(scenarioResource);
    }

    @Transactional
    public void removeStartingResource(String scenarioId, String resourceId) {
        scenario(scenarioId);
        ScenarioResourceId id = new ScenarioResourceId(scenarioId, resourceId);
        if (!scenarioResourceRepository.existsById(id)) {
            throw notFound("Resource is not available in scenario: " + resourceId);
        }
        scenarioResourceRepository.deleteById(id);
    }

    private Scenario scenario(String scenarioId) {
        return scenarioRepository.findById(scenarioId)
                .orElseThrow(() -> notFound("Unknown scenario: " + scenarioId));
    }

    private ScenarioGraph graph(
            List<ScenarioResource> startingResources,
            Set<String> reachableResourceIds,
            Set<String> infinitelyReachableResourceIds,
            Set<String> reachableTechnologyIds,
            List<Resource> allResources,
            List<Process> allProcesses,
            List<Technology> allTechnologies,
            String focusResourceId
    ) {
        Set<String> startingResourceIds = startingResources.stream()
                .map(resource -> resource.getResource().getId())
                .collect(Collectors.toSet());
        Map<String, Resource> resourcesById = allResources.stream()
                .collect(Collectors.toMap(Resource::getId, Function.identity()));
        Set<String> graphResourceIds = new HashSet<>();
        if (focusResourceId != null) {
            graphResourceIds.add(focusResourceId);
        }
        Set<String> graphTechnologyIds = new HashSet<>();
        List<Process> allAdjacentProcesses = allProcesses.stream()
                .filter(process ->
                        process.getInputs().stream().anyMatch(input ->
                                input.getResource().getId().equals(focusResourceId))
                                || process.getOutputs().stream().anyMatch(output ->
                                output.getId().equals(focusResourceId))
                )
                .sorted(Comparator.comparing(Process::getId))
                .toList();
        List<Process> contextProcesses = allAdjacentProcesses.stream()
                .limit(GRAPH_PROCESS_LIMIT)
                .toList();

        for (Process process : contextProcesses) {
            process.getInputs().forEach(input ->
                    graphResourceIds.add(input.getResource().getId()));
            process.getOutputs().forEach(output ->
                    graphResourceIds.add(output.getId()));
            process.getUnlockedBy().forEach(technology ->
                    graphTechnologyIds.add(technology.getId()));
        }

        Map<String, Technology> technologiesById = allTechnologies.stream()
                .collect(Collectors.toMap(Technology::getId, Function.identity()));
        for (String technologyId : graphTechnologyIds) {
            Technology technology = technologiesById.get(technologyId);
            if (technology != null) {
                technology.getResourceRequirements().forEach(requirement ->
                        graphResourceIds.add(requirement.getResource().getId()));
            }
        }

        List<GraphElement> elements = new ArrayList<>();
        for (String resourceId : graphResourceIds.stream().sorted().toList()) {
            Resource resource = resourcesById.get(resourceId);
            if (resource != null) {
                String classes = reachableResourceIds.contains(resourceId)
                        ? "resource reachable"
                        : "resource blocked";
                if (infinitelyReachableResourceIds.contains(resourceId)) {
                    classes += " infinite";
                }
                if (startingResourceIds.contains(resourceId)) {
                    classes += " starting";
                }
                elements.add(GraphElement.node(
                        "resource:" + resourceId,
                        resourceId,
                        classes
                ));
            }
        }

        int edgeNumber = 0;
        Set<String> unlockedProcessIds = contextProcesses.stream()
                .filter(process -> processReady(process, reachableResourceIds, reachableTechnologyIds))
                .map(Process::getId)
                .collect(Collectors.toSet());

        for (Process process : contextProcesses) {
            String processNodeId = "process:" + process.getId();
            elements.add(GraphElement.node(
                    processNodeId,
                    process.getName() == null || process.getName().isBlank()
                            ? process.getType()
                            : process.getName(),
                    unlockedProcessIds.contains(process.getId())
                            ? "process available"
                            : "process blocked"
            ));

            for (ProcessInput input : process.getInputs()) {
                elements.add(GraphElement.edge(
                        "edge:" + edgeNumber++,
                        "resource:" + input.getResource().getId(),
                        processNodeId,
                        "input group " + input.getInputGroup()
                ));
            }
            for (Resource output : process.getOutputs()) {
                elements.add(GraphElement.edge(
                        "edge:" + edgeNumber++,
                        processNodeId,
                        "resource:" + output.getId(),
                        "output"
                ));
            }
            for (Technology technology : process.getUnlockedBy()) {
                elements.add(GraphElement.edge(
                        "edge:" + edgeNumber++,
                        "technology:" + technology.getId(),
                        processNodeId,
                        "unlocks"
                ));
            }
        }

        for (String technologyId : graphTechnologyIds.stream().sorted().toList()) {
            Technology technology = technologiesById.get(technologyId);
            if (technology == null) {
                continue;
            }
            elements.add(GraphElement.node(
                    "technology:" + technologyId,
                    technology.getName(),
                    reachableTechnologyIds.contains(technologyId)
                            ? "technology reachable"
                            : "technology blocked"
            ));
            for (TechnologyResourceRequirement requirement : technology.getResourceRequirements()) {
                elements.add(GraphElement.edge(
                        "edge:" + edgeNumber++,
                        "resource:" + requirement.getResource().getId(),
                        "technology:" + technologyId,
                        "requirement group " + requirement.getRequirementGroup()
                ));
            }
        }

        return new ScenarioGraph(
                focusResourceId,
                allAdjacentProcesses.size(),
                contextProcesses.size(),
                elements
        );
    }

    private String graphFocus(
            String requestedFocus,
            List<ScenarioResource> startingResources,
            Set<String> reachableResourceIds,
            List<Resource> allResources
    ) {
        Map<String, Resource> resourcesById = allResources.stream()
                .collect(Collectors.toMap(Resource::getId, Function.identity()));
        if (requestedFocus != null) {
            if (!resourcesById.containsKey(requestedFocus)) {
                throw notFound("Unknown resource: " + requestedFocus);
            }
            return requestedFocus;
        }
        if (!startingResources.isEmpty()) {
            return startingResources.getFirst().getResource().getId();
        }
        return reachableResourceIds.stream()
                .sorted()
                .findFirst()
                .orElseGet(() -> allResources.stream()
                        .map(Resource::getId)
                        .sorted()
                        .findFirst()
                        .orElse(null));
    }

    private boolean processReady(
            Process process,
            Set<String> reachableResourceIds,
            Set<String> reachableTechnologyIds
    ) {
        Map<Integer, Set<String>> inputGroups = process.getInputs().stream()
                .collect(Collectors.groupingBy(
                        ProcessInput::getInputGroup,
                        Collectors.mapping(
                                input -> input.getResource().getId(),
                                Collectors.toSet()
                        )
                ));
        boolean inputsReady = inputGroups.values().stream()
                .allMatch(group -> group.stream().anyMatch(reachableResourceIds::contains));
        boolean technologyReady = !process.isTechnologyRequired()
                || process.getUnlockedBy().stream()
                .anyMatch(technology -> reachableTechnologyIds.contains(technology.getId()));
        return inputsReady && technologyReady;
    }

    private Set<String> resourceIds(Set<Resource> resources) {
        return resources.stream()
                .map(Resource::getId)
                .collect(Collectors.toSet());
    }

    private Set<String> technologyIds(Set<Technology> technologies) {
        return technologies.stream()
                .map(Technology::getId)
                .collect(Collectors.toSet());
    }

    private ResponseStatusException notFound(String message) {
        return new ResponseStatusException(HttpStatus.NOT_FOUND, message);
    }

    public record ScenarioSnapshot(
            String id,
            String name,
            int startingResourceCount,
            List<StartingResource> startingResources,
            int reachableCount,
            int infinitelyReachableCount,
            int unreachableCount,
            List<String> reachableResources,
            List<String> unreachableResources,
            ScenarioGraph graph
    ) {
    }

    public record StartingResource(String resourceId, boolean infinite) {
    }

    public record ScenarioGraph(
            String focusResourceId,
            int adjacentProcessCount,
            int displayedProcessCount,
            List<GraphElement> elements
    ) {
    }

    public record GraphElement(Map<String, String> data, String classes) {
        private static GraphElement node(String id, String label, String classes) {
            return new GraphElement(
                    Map.of("id", id, "label", label, "kind", "node"),
                    classes
            );
        }

        private static GraphElement edge(
                String id,
                String source,
                String target,
                String label
        ) {
            Map<String, String> data = new LinkedHashMap<>();
            data.put("id", id);
            data.put("source", source);
            data.put("target", target);
            data.put("label", label);
            data.put("kind", "edge");
            return new GraphElement(data, "edge");
        }
    }
}
