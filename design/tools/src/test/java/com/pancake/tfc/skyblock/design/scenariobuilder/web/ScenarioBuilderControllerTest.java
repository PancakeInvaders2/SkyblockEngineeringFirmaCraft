package com.pancake.tfc.skyblock.design.scenariobuilder.web;

import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioBuilderService;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioSnapshot;
import com.pancake.tfc.skyblock.design.scenariobuilder.graph.ScenarioGraph;
import com.pancake.tfc.skyblock.design.scenariobuilder.view.ScenarioBuilderView;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ScenarioBuilderControllerTest {

    private ScenarioBuilderService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(ScenarioBuilderService.class);
        ScenarioBuilderView view = new ScenarioBuilderView(new ObjectMapper());
        mockMvc = MockMvcBuilders.standaloneSetup(
                new ScenarioBuilderController(service, view)
        ).build();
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
        when(service.snapshot("test")).thenReturn(snapshot);
        when(service.snapshot("test", null)).thenReturn(snapshot);
    }

    @Test
    void removesStartingResourcesByQueryParameterIncludingSlashIds() throws Exception {
        mockMvc.perform(delete("/scenarios/test/resources")
                        .param("resourceId", "minecraft:entities/creeper"))
                .andExpect(status().isOk());

        verify(service).removeStartingResource("test", "minecraft:entities/creeper");
    }

    @Test
    void includesExcludedResourcesByQueryParameterIncludingSlashIds() throws Exception {
        mockMvc.perform(delete("/scenarios/test/exclusions")
                        .param("resourceId", "create:some/item"))
                .andExpect(status().isOk());

        verify(service).includeResource("test", "create:some/item");
    }

    @Test
    void updatesInfiniteStatusFromFormValues() throws Exception {
        mockMvc.perform(post("/scenarios/test/resources/infinite")
                        .param("resourceId", "minecraft:entities/creeper")
                        .param("infinite", "true"))
                .andExpect(status().isOk());

        verify(service).setInfinite("test", "minecraft:entities/creeper", true);
    }

    @Test
    void resetsGraphFocusWhenNoFocusIdIsProvided() throws Exception {
        mockMvc.perform(get("/scenarios/test/graph"))
                .andExpect(status().isOk());

        verify(service).snapshot("test", null);
    }
}
