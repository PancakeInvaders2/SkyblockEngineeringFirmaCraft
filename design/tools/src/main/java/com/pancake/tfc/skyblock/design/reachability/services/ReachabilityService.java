package com.pancake.tfc.skyblock.design.reachability.services;

import com.pancake.tfc.skyblock.design.persistence.entities.*;
import com.pancake.tfc.skyblock.design.persistence.entities.Process;
import com.pancake.tfc.skyblock.design.persistence.repositories.ScenarioResourceExclusionRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.ScenarioRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class ReachabilityService {

    private final ScenarioRepository scenarioRepository;
    private final ScenarioResourceExclusionRepository exclusionRepository;
    private final ReachabilityGraphLoader graphLoader;

    public ReachabilityService(
            ScenarioRepository scenarioRepository,
            ScenarioResourceExclusionRepository exclusionRepository,
            ReachabilityGraphLoader graphLoader
    ) {
        this.scenarioRepository = scenarioRepository;
        this.exclusionRepository = exclusionRepository;
        this.graphLoader = graphLoader;
    }

    public ReachabilityResult infiniteReachableResources(String scenarioId) {
        Scenario scenario = scenarioRepository.findByIdWithResources(scenarioId)
                .orElseThrow(() ->
                        new IllegalArgumentException("Unknown scenario: " + scenarioId));

        ReachabilityGraphLoader.ReachabilityGraphData graph = graphLoader.load();
        List<Resource> allResources = graph.resources();
        List<Process> allProcesses = graph.processes();
        List<Technology> allTechnologies = graph.technologies();
        Set<String> excludedResourceIds = exclusionRepository
                .findAllByScenario_IdOrderByResource_Id(scenarioId)
                .stream()
                .map(exclusion -> exclusion.getResource().getId())
                .collect(Collectors.toSet());

        // Exclusion takes precedence over a starting-resource entry without mutating either setting.
        Set<Resource> initialResources = scenario.getResources().stream()
                .map(ScenarioResource::getResource)
                .filter(resource -> !excludedResourceIds.contains(resource.getId()))
                .collect(Collectors.toSet());
        RegularReachabilityResult reachable = calculateReachability(
                initialResources,
                excludedResourceIds,
                allResources,
                allProcesses,
                allTechnologies
        );

        Set<Resource> infiniteInitialResources = scenario.getResources().stream()
                .filter(ScenarioResource::isInfinite)
                .map(ScenarioResource::getResource)
                .filter(resource -> !excludedResourceIds.contains(resource.getId()))
                .collect(Collectors.toSet());
        Set<Resource> infinitelyReachableResources = calculateInfiniteReachability(
                infiniteInitialResources,
                excludedResourceIds,
                allResources,
                allProcesses,
                reachable.reachableTechnologies()
        );

        return new ReachabilityResult(
                reachable.reachableResources(),
                reachable.reachableTechnologies(),
                infinitelyReachableResources
        );
    }

    private RegularReachabilityResult calculateReachability(
            Set<Resource> initialResources,
            Set<String> excludedResourceIds,
            List<Resource> allResources,
            List<Process> allProcesses,
            List<Technology> allTechnologies
    ) {
        Set<String> reachableResourceIds = initialResources.stream()
                .map(Resource::getId)
                .collect(Collectors.toSet());
        Set<String> reachableTechnologyIds = new java.util.HashSet<>();
        Map<String, Resource> resourcesById = allResources.stream()
                .collect(Collectors.toMap(Resource::getId, Function.identity()));
        Map<String, Technology> technologiesById = allTechnologies.stream()
                .collect(Collectors.toMap(Technology::getId, Function.identity()));

        boolean changed;
        // Keep applying enabled processes until chained outputs and technology unlocks stabilize.
        do {
            changed = false;

            for (Technology technology : allTechnologies) {
                if (!reachableTechnologyIds.contains(technology.getId())
                        && requirementsReachable(
                        technology.getResourceRequirements(),
                        TechnologyResourceRequirement::getRequirementGroup,
                        requirement -> requirement.getResource().getId(),
                        reachableResourceIds
                )) {
                    reachableTechnologyIds.add(technology.getId());
                    changed = true;
                }
            }

            for (Process process : allProcesses) {
                if (!processInputsReachable(process, reachableResourceIds)
                        || !technologyAvailable(process, reachableTechnologyIds)) {
                    continue;
                }

                for (Resource output : process.getOutputs()) {
                    if (!excludedResourceIds.contains(output.getId())
                            && reachableResourceIds.add(output.getId())) {
                        changed = true;
                    }
                }
            }
        } while (changed);

        Set<Resource> reachableResources = reachableResourceIds.stream()
                .map(resourcesById::get)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
        Set<Technology> reachableTechnologies = reachableTechnologyIds.stream()
                .map(technologiesById::get)
                .filter(java.util.Objects::nonNull)
                .collect(Collectors.toUnmodifiableSet());
        return new RegularReachabilityResult(
                reachableResources,
                reachableTechnologies
        );
    }

    private Set<Resource> calculateInfiniteReachability(
            Set<Resource> initialResources,
            Set<String> excludedResourceIds,
            List<Resource> allResources,
            List<Process> allProcesses,
            Set<Technology> availableTechnologies
    ) {
        Set<String> reachableResourceIds = initialResources.stream()
                .map(Resource::getId)
                .collect(Collectors.toSet());
        Set<String> availableTechnologyIds = availableTechnologies.stream()
                .map(Technology::getId)
                .collect(Collectors.toSet());

        boolean changed;
        // Only infinite starting resources seed this pass; all technologies unlocked by
        // ordinary reachability remain available, even if their requirements were finite.
        do {
            changed = false;
            for (Process process : allProcesses) {
                if (!processInputsReachable(process, reachableResourceIds)
                        || !technologyAvailable(process, availableTechnologyIds)) {
                    continue;
                }

                for (Resource output : process.getOutputs()) {
                    if (!excludedResourceIds.contains(output.getId())
                            && reachableResourceIds.add(output.getId())) {
                        changed = true;
                    }
                }
            }
        } while (changed);

        return allResources.stream()
                .filter(resource -> reachableResourceIds.contains(resource.getId())
                        && !excludedResourceIds.contains(resource.getId()))
                .collect(Collectors.toUnmodifiableSet());
    }

    private boolean processInputsReachable(
            Process process,
            Set<String> reachableResourceIds
    ) {
        return requirementsReachable(
                process.getInputs(),
                ProcessInput::getInputGroup,
                input -> input.getResource().getId(),
                reachableResourceIds
        );
    }

    private boolean technologyAvailable(
            Process process,
            Set<String> availableTechnologyIds
    ) {
        return !process.isTechnologyRequired()
                || process.getUnlockedBy().stream()
                .anyMatch(technology -> availableTechnologyIds.contains(technology.getId()));
    }

    private <T> boolean requirementsReachable(
            Collection<T> requirements,
            Function<T, Integer> groupOf,
            Function<T, String> resourceIdOf,
            Set<String> reachableResourceIds
    ) {
        Map<Integer, Set<String>> groups = requirements.stream()
                .collect(Collectors.groupingBy(
                        groupOf,
                        Collectors.mapping(resourceIdOf, Collectors.toSet())
                ));
        // Groups are ANDed, alternatives within a group are ORed. Empty inputs pass,
        // which intentionally allows zero-input source processes.
        return groups.values().stream()
                .allMatch(group -> group.stream().anyMatch(reachableResourceIds::contains));
    }

    private record RegularReachabilityResult(
            Set<Resource> reachableResources,
            Set<Technology> reachableTechnologies
    ) {
    }
}
