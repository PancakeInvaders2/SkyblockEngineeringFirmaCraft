package com.pancake.tfc.skyblock.design.scenariobuilder.application;

import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import com.pancake.tfc.skyblock.design.persistence.entities.Scenario;
import com.pancake.tfc.skyblock.design.persistence.entities.ScenarioResource;
import com.pancake.tfc.skyblock.design.persistence.entities.ScenarioResourceExclusion;
import com.pancake.tfc.skyblock.design.persistence.repositories.ResourceRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.ScenarioRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.ScenarioResourceExclusionRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.ScenarioResourceRepository;
import com.pancake.tfc.skyblock.design.reachability.services.ReachabilityGraphLoader;
import com.pancake.tfc.skyblock.design.reachability.services.ReachabilityResult;
import com.pancake.tfc.skyblock.design.reachability.services.ReachabilityService;
import com.pancake.tfc.skyblock.design.scenariobuilder.graph.ScenarioGraphBuilder;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class ScenarioBuilderServiceTest {

    @Test
    void reportsWhenAStartingResourceIsAlsoExcluded() {
        Scenario scenario = new Scenario("test", "Test");
        Resource resource = new Resource("test:resource");
        ScenarioResource startingResource = new ScenarioResource(scenario, resource, false);
        ScenarioResourceExclusion exclusion = new ScenarioResourceExclusion(scenario, resource);
        scenario.getResources().add(startingResource);

        ScenarioRepository scenarios = mock(ScenarioRepository.class);
        ScenarioResourceRepository startingResources = mock(ScenarioResourceRepository.class);
        ScenarioResourceExclusionRepository exclusions =
                mock(ScenarioResourceExclusionRepository.class);
        ResourceRepository resources = mock(ResourceRepository.class);
        ReachabilityGraphLoader graphLoader = mock(ReachabilityGraphLoader.class);
        ReachabilityService reachability = mock(ReachabilityService.class);
        when(scenarios.findById("test")).thenReturn(Optional.of(scenario));
        when(startingResources.findAllByScenario_IdOrderByResource_Id("test"))
                .thenReturn(List.of(startingResource));
        when(exclusions.findAllByScenario_IdOrderByResource_Id("test"))
                .thenReturn(List.of(exclusion));
        when(graphLoader.load()).thenReturn(
                new ReachabilityGraphLoader.ReachabilityGraphData(
                        List.of(resource),
                        List.of(),
                        List.of()
                )
        );
        when(reachability.infiniteReachableResources("test")).thenReturn(
                new ReachabilityResult(Set.of(), Set.of(), Set.of())
        );

        ScenarioBuilderService service = new ScenarioBuilderService(
                scenarios,
                startingResources,
                exclusions,
                resources,
                graphLoader,
                reachability,
                new ScenarioGraphBuilder()
        );

        ScenarioSnapshot snapshot = service.snapshot("test");

        assertEquals(1, snapshot.startingResourceCount());
        assertEquals(1, snapshot.excludedResourceCount());
        assertEquals(0, snapshot.reachableCount());
        assertEquals(0, snapshot.unreachableCount());
        assertEquals("test:resource", snapshot.startingResources().getFirst().resourceId());
        assertEquals(
                List.of("Resource is both a starting resource and excluded: test:resource"),
                snapshot.inconsistencies()
        );
        assertTrue(snapshot.graph().elements().isEmpty());
    }
}
