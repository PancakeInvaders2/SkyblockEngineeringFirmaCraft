package com.pancake.tfc.skyblock.design.reachability.services;

import com.pancake.tfc.skyblock.design.persistence.entities.Process;
import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import com.pancake.tfc.skyblock.design.persistence.entities.Scenario;
import com.pancake.tfc.skyblock.design.persistence.entities.ScenarioResourceExclusion;
import com.pancake.tfc.skyblock.design.persistence.entities.ScenarioResource;
import com.pancake.tfc.skyblock.design.persistence.entities.Technology;
import com.pancake.tfc.skyblock.design.persistence.repositories.ScenarioResourceExclusionRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.ScenarioRepository;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ReachabilityServiceTest {

    @Test
    void honorsAlternativesWithinGroupsAndRequirementsBetweenGroups() {
        Resource alternativeA = new Resource("test:a");
        Resource alternativeB = new Resource("test:b");
        Resource required = new Resource("test:c");
        Resource output = new Resource("test:output");
        Scenario scenario = new Scenario("test", "Test");
        scenario.getResources().add(new ScenarioResource(scenario, alternativeB, false));
        scenario.getResources().add(new ScenarioResource(scenario, required, false));

        Technology technology = new Technology("test:technology", "Test technology");
        technology.addResourceRequirement(0, alternativeA);
        technology.addResourceRequirement(0, alternativeB);
        technology.addResourceRequirement(1, required);

        Process process = new Process(
                "test:process",
                "Test process",
                "test:type",
                Optional.empty(),
                true,
                new HashSet<>(),
                Set.of(output),
                Set.of(technology)
        );
        process.addInput(0, alternativeA);
        process.addInput(0, alternativeB);
        process.addInput(1, required);

        ReachabilityService service = serviceFor(
                scenario,
                List.of(alternativeA, alternativeB, required, output),
                List.of(process),
                List.of(technology)
        );

        ReachabilityResult result = service.infiniteReachableResources("test");

        assertTrue(result.reachableResources().contains(output));
        assertTrue(result.reachableTechnologies().contains(technology));
        assertFalse(result.infinitelyReachableResources().contains(output));
    }

    @Test
    void doesNotReachTechnologyWhenARequiredGroupIsMissing() {
        Resource alternative = new Resource("test:alternative");
        Resource required = new Resource("test:required");
        Resource output = new Resource("test:output");
        Scenario scenario = new Scenario("test", "Test");
        scenario.getResources().add(new ScenarioResource(scenario, alternative, false));

        Technology technology = new Technology("test:technology", "Test technology");
        technology.addResourceRequirement(0, alternative);
        technology.addResourceRequirement(1, required);
        Process process = new Process(
                "test:process",
                "Test process",
                "test:type",
                Optional.empty(),
                true,
                new HashSet<>(),
                Set.of(output),
                Set.of(technology)
        );
        process.addInput(0, alternative);

        ReachabilityService service = serviceFor(
                scenario,
                List.of(alternative, required, output),
                List.of(process),
                List.of(technology)
        );

        ReachabilityResult result = service.infiniteReachableResources("test");

        assertFalse(result.reachableTechnologies().contains(technology));
        assertFalse(result.reachableResources().contains(output));
    }

    @Test
    void allowsZeroInputSourceProcesses() {
        Resource output = new Resource("test:rainwater");
        Scenario scenario = new Scenario("test", "Test");
        Process source = new Process(
                "test:source",
                "Rainwater",
                "test:source",
                Optional.empty(),
                false
        );
        source.addOutput(output);

        ReachabilityService service = serviceFor(
                scenario,
                List.of(output),
                List.of(source),
                List.of()
        );

        assertTrue(service.infiniteReachableResources("test")
                .reachableResources().contains(output));
    }

    @Test
    void excludesResourcesFromStartsAndOutputsButKeepsOtherAlternativesUsable() {
        Resource seed = new Resource("test:seed");
        Resource forbidden = new Resource("test:forbidden");
        Resource producedForbidden = new Resource("test:produced_forbidden");
        Resource blockedOutput = new Resource("test:blocked_output");
        Resource alternativeOutput = new Resource("test:alternative_output");
        Resource safeOutput = new Resource("test:safe_output");
        Resource technologyLockedOutput = new Resource("test:technology_locked_output");
        Scenario scenario = new Scenario("test", "Test");
        scenario.getResources().add(new ScenarioResource(scenario, seed, false));
        scenario.getResources().add(new ScenarioResource(scenario, forbidden, true));

        Process producesForbiddenAndSafe = new Process(
                "test:source",
                "Source",
                "test:type",
                Optional.empty(),
                false,
                new HashSet<>(),
                Set.of(producedForbidden, safeOutput),
                Set.of()
        );
        producesForbiddenAndSafe.addInput(0, seed);

        Process requiresOnlyForbidden = new Process(
                "test:blocked",
                "Blocked",
                "test:type",
                Optional.empty(),
                false,
                new HashSet<>(),
                Set.of(blockedOutput),
                Set.of()
        );
        requiresOnlyForbidden.addInput(0, forbidden);

        Process hasAUsableAlternative = new Process(
                "test:alternative",
                "Alternative",
                "test:type",
                Optional.empty(),
                false,
                new HashSet<>(),
                Set.of(alternativeOutput),
                Set.of()
        );
        hasAUsableAlternative.addInput(0, forbidden);
        hasAUsableAlternative.addInput(0, seed);

        Technology blockedTechnology =
                new Technology("test:blocked_technology", "Blocked technology");
        blockedTechnology.addResourceRequirement(0, forbidden);
        Process requiresBlockedTechnology = new Process(
                "test:technology_locked",
                "Technology locked",
                "test:type",
                Optional.empty(),
                true,
                new HashSet<>(),
                Set.of(technologyLockedOutput),
                Set.of(blockedTechnology)
        );

        ReachabilityService service = serviceFor(
                scenario,
                List.of(seed, forbidden, producedForbidden, blockedOutput, alternativeOutput,
                        safeOutput, technologyLockedOutput),
                List.of(producesForbiddenAndSafe, requiresOnlyForbidden,
                        hasAUsableAlternative, requiresBlockedTechnology),
                List.of(blockedTechnology),
                List.of(new ScenarioResourceExclusion(scenario, forbidden),
                        new ScenarioResourceExclusion(scenario, producedForbidden))
        );

        ReachabilityResult result = service.infiniteReachableResources("test");

        assertTrue(result.reachableResources().contains(seed));
        assertTrue(result.reachableResources().contains(safeOutput));
        assertTrue(result.reachableResources().contains(alternativeOutput));
        assertFalse(result.reachableResources().contains(forbidden));
        assertFalse(result.reachableResources().contains(producedForbidden));
        assertFalse(result.reachableResources().contains(blockedOutput));
        assertFalse(result.reachableResources().contains(technologyLockedOutput));
        assertFalse(result.reachableTechnologies().contains(blockedTechnology));
        assertFalse(result.infinitelyReachableResources().contains(forbidden));
    }

    private ReachabilityService serviceFor(
            Scenario scenario,
            List<Resource> resources,
            List<Process> processes,
            List<Technology> technologies
    ) {
        return serviceFor(scenario, resources, processes, technologies, List.of());
    }

    private ReachabilityService serviceFor(
            Scenario scenario,
            List<Resource> resources,
            List<Process> processes,
            List<Technology> technologies,
            List<ScenarioResourceExclusion> exclusions
    ) {
        ScenarioRepository scenarios = mock(ScenarioRepository.class);
        ScenarioResourceExclusionRepository exclusionRepository =
                mock(ScenarioResourceExclusionRepository.class);
        ReachabilityGraphLoader graphLoader = mock(ReachabilityGraphLoader.class);
        when(scenarios.findByIdWithResources(scenario.getId()))
                .thenReturn(Optional.of(scenario));
        when(exclusionRepository.findAllByScenario_IdOrderByResource_Id(scenario.getId()))
                .thenReturn(exclusions);
        when(graphLoader.load()).thenReturn(
                new ReachabilityGraphLoader.ReachabilityGraphData(
                        resources,
                        processes,
                        technologies
                )
        );
        return new ReachabilityService(scenarios, exclusionRepository, graphLoader);
    }
}
