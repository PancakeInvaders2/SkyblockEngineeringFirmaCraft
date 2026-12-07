package com.pancake.tfc.skyblock.design.scenariobuilder.graph;

import com.pancake.tfc.skyblock.design.persistence.entities.Process;
import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ScenarioGraphBuilderTest {

    @Test
    void omitsExcludedResourcesAndTheirEdgesFromTheGraph() {
        Resource focus = new Resource("test:focus");
        Resource excluded = new Resource("test:excluded");
        Resource visibleOutput = new Resource("test:visible_output");
        Process process = new Process(
                "test:process",
                "Test process",
                "test:type",
                Optional.empty(),
                false,
                new HashSet<>(),
                Set.of(excluded, visibleOutput),
                Set.of()
        );
        process.addInput(0, focus);
        process.addInput(0, excluded);

        ScenarioGraph graph = new ScenarioGraphBuilder().build(
                List.of(),
                Set.of(focus.getId()),
                Set.of(),
                Set.of(),
                Set.of(excluded.getId()),
                List.of(focus, excluded, visibleOutput),
                List.of(process),
                List.of(),
                focus.getId()
        );

        List<String> graphData = graph.elements().stream()
                .flatMap(element -> element.data().values().stream())
                .toList();
        assertFalse(graphData.contains("resource:" + excluded.getId()));
        assertFalse(graphData.contains(excluded.getId()));
        assertTrue(graphData.contains("resource:" + visibleOutput.getId()));
    }
}
