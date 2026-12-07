package com.pancake.tfc.skyblock.design.scenariobuilder.application;

import com.pancake.tfc.skyblock.design.persistence.entities.*;
import com.pancake.tfc.skyblock.design.persistence.entities.Process;
import com.pancake.tfc.skyblock.design.persistence.repositories.*;
import com.pancake.tfc.skyblock.design.scenariobuilder.graph.ScenarioGraphBuilder;
import com.pancake.tfc.skyblock.design.reachability.services.ReachabilityResult;
import com.pancake.tfc.skyblock.design.reachability.services.ReachabilityGraphLoader;
import com.pancake.tfc.skyblock.design.reachability.services.ReachabilityService;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
public class ScenarioBuilderService {

    private static final int RESOURCE_SEARCH_LIMIT = 40;
    private static final int RESOURCE_LIST_LIMIT = 100;
    private final ScenarioRepository scenarioRepository;
    private final ScenarioResourceRepository scenarioResourceRepository;
    private final ScenarioResourceExclusionRepository exclusionRepository;
    private final ResourceRepository resourceRepository;
    private final ReachabilityGraphLoader graphLoader;
    private final ReachabilityService reachabilityService;
    private final ScenarioGraphBuilder graphBuilder;

    public ScenarioBuilderService(
            ScenarioRepository scenarioRepository,
            ScenarioResourceRepository scenarioResourceRepository,
            ScenarioResourceExclusionRepository exclusionRepository,
            ResourceRepository resourceRepository,
            ReachabilityGraphLoader graphLoader,
            ReachabilityService reachabilityService,
            ScenarioGraphBuilder graphBuilder
    ) {
        this.scenarioRepository = scenarioRepository;
        this.scenarioResourceRepository = scenarioResourceRepository;
        this.exclusionRepository = exclusionRepository;
        this.resourceRepository = resourceRepository;
        this.graphLoader = graphLoader;
        this.reachabilityService = reachabilityService;
        this.graphBuilder = graphBuilder;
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
        List<ScenarioResourceExclusion> exclusions =
                exclusionRepository.findAllByScenario_IdOrderByResource_Id(scenarioId);
        Set<String> excludedResourceIds = exclusions.stream()
                .map(exclusion -> exclusion.getResource().getId())
                .collect(Collectors.toSet());
        ReachabilityGraphLoader.ReachabilityGraphData graph = graphLoader.load();
        ReachabilityResult reachability =
                reachabilityService.infiniteReachableResources(scenarioId);

        Set<String> reachableResourceIds = resourceIds(reachability.reachableResources());
        Set<String> infinitelyReachableResourceIds =
                resourceIds(reachability.infinitelyReachableResources());
        Set<String> reachableTechnologyIds = technologyIds(reachability.reachableTechnologies());
        List<Resource> progressionResources = graph.resources().stream()
                .filter(resource -> !excludedResourceIds.contains(resource.getId()))
                .toList();
        List<String> reachable = progressionResources.stream()
                .map(Resource::getId)
                .filter(reachableResourceIds::contains)
                .sorted()
                .toList();
        List<String> unreachable = progressionResources.stream()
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
                progressionResources
        );
        Set<String> startingResourceIds = startingResources.stream()
                .map(resource -> resource.getResource().getId())
                .collect(Collectors.toSet());
        // Preserve conflicting configuration so the user can decide which setting to remove.
        List<String> inconsistencies = excludedResourceIds.stream()
                .filter(startingResourceIds::contains)
                .sorted()
                .map(resourceId -> "Resource is both a starting resource and excluded: "
                        + resourceId)
                .toList();

        return new ScenarioSnapshot(
                scenario.getId(),
                scenario.getName(),
                startingResources.size(),
                startingResources.stream()
                        .limit(RESOURCE_LIST_LIMIT)
                        .map(resource -> new ScenarioSnapshot.StartingResource(
                                resource.getResource().getId(),
                                resource.isInfinite()
                        ))
                        .toList(),
                reachable.size(),
                infinitelyReachableResourceIds.size(),
                unreachable.size(),
                reachable.stream().limit(RESOURCE_LIST_LIMIT).toList(),
                unreachable.stream().limit(RESOURCE_LIST_LIMIT).toList(),
                exclusions.size(),
                exclusions.stream()
                        .limit(RESOURCE_LIST_LIMIT)
                        .map(exclusion -> exclusion.getResource().getId())
                        .toList(),
                inconsistencies,
                graphBuilder.build(
                        startingResources,
                        reachableResourceIds,
                        infinitelyReachableResourceIds,
                        reachableTechnologyIds,
                        excludedResourceIds,
                        graph.resources(),
                        processes,
                        technologies,
                        graphFocus
                )
        );
    }

    @Transactional(readOnly = true)
    public List<Resource> searchResources(String scenarioId, String query) {
        scenario(scenarioId);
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
    public List<Resource> searchExclusionCandidates(String scenarioId, String query) {
        scenario(scenarioId);
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return resourceRepository.findNotExcludedForScenario(
                scenarioId,
                query.trim(),
                PageRequest.of(0, RESOURCE_SEARCH_LIMIT)
        );
    }

    @Transactional(readOnly = true)
    public List<String> searchExcludedResources(String scenarioId, String query) {
        scenario(scenarioId);
        if (query == null || query.isBlank()) {
            return List.of();
        }
        return exclusionRepository
                .findByScenario_IdAndResource_IdContainingIgnoreCaseOrderByResource_Id(
                        scenarioId,
                        query.trim(),
                        PageRequest.of(0, RESOURCE_SEARCH_LIMIT)
                )
                .stream()
                .map(exclusion -> exclusion.getResource().getId())
                .toList();
    }

    @Transactional(readOnly = true)
    public List<ScenarioSnapshot.StartingResource> searchStartingResources(
            String scenarioId,
            String query
    ) {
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
                .map(resource -> new ScenarioSnapshot.StartingResource(
                        resource.getResource().getId(),
                        resource.isInfinite()
                ))
                .toList();
    }

    @Transactional
    public void addStartingResource(String scenarioId, String resourceId, boolean infinite) {
        Scenario scenario = scenario(scenarioId);
        if (exclusionRepository.existsById(
                new ScenarioResourceExclusionId(scenarioId, resourceId)
        )) {
            throw conflict("Resource is excluded from this scenario: " + resourceId);
        }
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
    public void excludeResource(String scenarioId, String resourceId) {
        Scenario scenario = scenario(scenarioId);
        Resource resource = resourceRepository.findById(resourceId)
                .orElseThrow(() -> notFound("Unknown resource: " + resourceId));
        ScenarioResourceExclusionId id =
                new ScenarioResourceExclusionId(scenarioId, resourceId);
        if (!exclusionRepository.existsById(id)) {
            exclusionRepository.save(new ScenarioResourceExclusion(scenario, resource));
        }
    }

    @Transactional
    public void includeResource(String scenarioId, String resourceId) {
        scenario(scenarioId);
        ScenarioResourceExclusionId id =
                new ScenarioResourceExclusionId(scenarioId, resourceId);
        if (!exclusionRepository.existsById(id)) {
            throw notFound("Resource is not excluded from scenario: " + resourceId);
        }
        exclusionRepository.deleteById(id);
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
        String startingFocus = startingResources.stream()
                .map(resource -> resource.getResource().getId())
                .filter(resourcesById::containsKey)
                .findFirst()
                .orElse(null);
        if (startingFocus != null) {
            return startingFocus;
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

    private ScenarioNotFoundException notFound(String message) {
        return new ScenarioNotFoundException(message);
    }

    private ScenarioConflictException conflict(String message) {
        return new ScenarioConflictException(message);
    }
}
