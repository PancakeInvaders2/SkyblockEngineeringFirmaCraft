package com.pancake.tfc.skyblock.design.scenariobuilder.graph;

import com.pancake.tfc.skyblock.design.persistence.entities.Process;
import com.pancake.tfc.skyblock.design.persistence.entities.ProcessInput;
import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import com.pancake.tfc.skyblock.design.persistence.entities.ScenarioResource;
import com.pancake.tfc.skyblock.design.persistence.entities.Technology;
import com.pancake.tfc.skyblock.design.persistence.entities.TechnologyResourceRequirement;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Component
public class ScenarioGraphBuilder {

    private static final int GRAPH_PROCESS_LIMIT = 40;

    public ScenarioGraph build(
            List<ScenarioResource> startingResources,
            Set<String> reachableResourceIds,
            Set<String> infinitelyReachableResourceIds,
            Set<String> reachableTechnologyIds,
            Set<String> excludedResourceIds,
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
            process.getInputs().stream()
                    .map(input -> input.getResource().getId())
                    .filter(resourceId -> !excludedResourceIds.contains(resourceId))
                    .forEach(graphResourceIds::add);
            process.getOutputs().stream()
                    .map(Resource::getId)
                    .filter(resourceId -> !excludedResourceIds.contains(resourceId))
                    .forEach(graphResourceIds::add);
            process.getUnlockedBy().forEach(technology ->
                    graphTechnologyIds.add(technology.getId()));
        }

        Map<String, Technology> technologiesById = allTechnologies.stream()
                .collect(Collectors.toMap(Technology::getId, Function.identity()));
        for (String technologyId : graphTechnologyIds) {
            Technology technology = technologiesById.get(technologyId);
            if (technology != null) {
                technology.getResourceRequirements().stream()
                        .map(requirement -> requirement.getResource().getId())
                        .filter(resourceId -> !excludedResourceIds.contains(resourceId))
                        .forEach(graphResourceIds::add);
            }
        }

        List<ScenarioGraph.Element> elements = new ArrayList<>();
        for (String resourceId : graphResourceIds.stream().sorted().toList()) {
            Resource resource = resourcesById.get(resourceId);
            if (resource != null && !excludedResourceIds.contains(resourceId)) {
                String classes = reachableResourceIds.contains(resourceId)
                        ? "resource reachable"
                        : "resource blocked";
                if (infinitelyReachableResourceIds.contains(resourceId)) {
                    classes += " infinite";
                }
                if (startingResourceIds.contains(resourceId)) {
                    classes += " starting";
                }
                elements.add(ScenarioGraph.Element.node(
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
            elements.add(ScenarioGraph.Element.node(
                    processNodeId,
                    process.getName() == null || process.getName().isBlank()
                            ? process.getType()
                            : process.getName(),
                    unlockedProcessIds.contains(process.getId())
                            ? "process available"
                            : "process blocked"
            ));

            for (ProcessInput input : process.getInputs()) {
                String resourceId = input.getResource().getId();
                if (!excludedResourceIds.contains(resourceId)) {
                    elements.add(ScenarioGraph.Element.edge(
                            "edge:" + edgeNumber++,
                            "resource:" + resourceId,
                            processNodeId,
                            "input group " + input.getInputGroup()
                    ));
                }
            }
            for (Resource output : process.getOutputs()) {
                if (!excludedResourceIds.contains(output.getId())) {
                    elements.add(ScenarioGraph.Element.edge(
                            "edge:" + edgeNumber++,
                            processNodeId,
                            "resource:" + output.getId(),
                            "output"
                    ));
                }
            }
            for (Technology technology : process.getUnlockedBy()) {
                elements.add(ScenarioGraph.Element.edge(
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
            elements.add(ScenarioGraph.Element.node(
                    "technology:" + technologyId,
                    technology.getName(),
                    reachableTechnologyIds.contains(technologyId)
                            ? "technology reachable"
                            : "technology blocked"
            ));
            for (TechnologyResourceRequirement requirement : technology.getResourceRequirements()) {
                String resourceId = requirement.getResource().getId();
                if (!excludedResourceIds.contains(resourceId)) {
                    elements.add(ScenarioGraph.Element.edge(
                            "edge:" + edgeNumber++,
                            "resource:" + resourceId,
                            "technology:" + technologyId,
                            "requirement group " + requirement.getRequirementGroup()
                    ));
                }
            }
        }

        return new ScenarioGraph(
                focusResourceId,
                allAdjacentProcesses.size(),
                contextProcesses.size(),
                elements
        );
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
}
