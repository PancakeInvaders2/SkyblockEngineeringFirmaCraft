package com.pancake.tfc.skyblock.design.scenariobuilder.view;

import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioSnapshot;
import com.pancake.tfc.skyblock.design.scenariobuilder.graph.ScenarioGraph;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ScenarioBuilderViewTest {

    @Test
    void keepsExclusionQueryAndRemainingCandidatesAfterPanelRefresh() {
        ScenarioSnapshot snapshot = new ScenarioSnapshot(
                "test",
                "Test scenario",
                0,
                List.of(),
                0,
                0,
                0,
                List.of(),
                List.of(),
                0,
                List.of(),
                List.of(),
                new ScenarioGraph(null, 0, 0, List.of())
        );
        ScenarioBuilderView view = new ScenarioBuilderView(new ObjectMapper());

        String html = view.scenarioPanel(
                snapshot,
                "create:",
                List.of(new Resource("create:stone"))
        ).render();

        assertTrue(html.contains("id=\"exclusion-query\""));
        assertTrue(html.contains("value=\"create:\""));
        assertTrue(html.contains("create:stone"));
        assertTrue(html.contains("name=\"q\""));
    }

    @Test
    void usesFormAndQueryParametersForResourceIdsContainingSlashes() {
        ScenarioSnapshot snapshot = new ScenarioSnapshot(
                "test",
                "Test scenario",
                1,
                List.of(new ScenarioSnapshot.StartingResource(
                        "minecraft:entities/creeper",
                        true
                )),
                0,
                0,
                0,
                List.of(),
                List.of(),
                1,
                List.of("create:some/item"),
                List.of(),
                new ScenarioGraph(null, 0, 0, List.of())
        );
        ScenarioBuilderView view = new ScenarioBuilderView(new ObjectMapper());

        String html = view.scenarioPanel(snapshot).render();

        assertTrue(html.contains("hx-post=\"/scenarios/test/resources/infinite\""));
        assertTrue(html.contains("name=\"resourceId\" value=\"minecraft:entities/creeper\""));
        assertTrue(html.contains("hx-delete=\"/scenarios/test/resources?resourceId=minecraft%3Aentities%2Fcreeper\""));
        assertTrue(html.contains("hx-delete=\"/scenarios/test/exclusions?resourceId=create%3Asome%2Fitem\""));
        assertTrue(html.contains("Reset focus"));
    }
}
