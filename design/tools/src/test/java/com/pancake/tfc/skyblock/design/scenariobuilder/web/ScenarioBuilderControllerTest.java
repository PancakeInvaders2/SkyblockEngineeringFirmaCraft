package com.pancake.tfc.skyblock.design.scenariobuilder.web;

import com.pancake.tfc.skyblock.design.persistence.entities.Scenario;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioBuilderService;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioConflictException;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioNotFoundException;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioSnapshot;
import com.pancake.tfc.skyblock.design.scenariobuilder.graph.ScenarioGraph;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.util.List;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class ScenarioBuilderControllerTest {

    private ScenarioBuilderService service;
    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        service = mock(ScenarioBuilderService.class);
        mockMvc = MockMvcBuilders.standaloneSetup(
                new ScenarioBuilderController(service)
        ).build();
        when(service.scenarios()).thenReturn(List.of(new Scenario("test", "Test scenario")));
        when(service.snapshot("test")).thenReturn(snapshot());
        when(service.snapshot("test", null)).thenReturn(snapshot());
    }

    @Test
    void listsScenariosAsJson() throws Exception {
        mockMvc.perform(get("/api/scenarios"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$[0].id").value("test"))
                .andExpect(jsonPath("$[0].name").value("Test scenario"));
    }

    @Test
    void servesTheVueAppForScenarioUrls() throws Exception {
        MockMvc pageMvc = MockMvcBuilders.standaloneSetup(
                new ScenarioBuilderPageController()
        ).build();

        pageMvc.perform(get("/scenarios/test"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }

    @Test
    void returnsScenarioSnapshotAsJson() throws Exception {
        mockMvc.perform(get("/api/scenarios/test"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("test"))
                .andExpect(jsonPath("$.graph.elements").isArray());
    }

    @Test
    void removesStartingResourcesByQueryParameterIncludingSlashIds() throws Exception {
        mockMvc.perform(delete("/api/scenarios/test/resources")
                        .param("resourceId", "minecraft:entities/creeper"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("test"));

        verify(service).removeStartingResource("test", "minecraft:entities/creeper");
    }

    @Test
    void updatesInfiniteStatusFromJson() throws Exception {
        mockMvc.perform(post("/api/scenarios/test/resources/infinite")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"resourceId":"minecraft:entities/creeper","infinite":true}
                                """))
                .andExpect(status().isOk());

        verify(service).setInfinite("test", "minecraft:entities/creeper", true);
    }

    @Test
    void excludesResourcesFromJson() throws Exception {
        mockMvc.perform(post("/api/scenarios/test/exclusions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"resourceId":"create:some/item"}
                                """))
                .andExpect(status().isOk());

        verify(service).excludeResource("test", "create:some/item");
    }

    @Test
    void returnsFocusedGraphAsJson() throws Exception {
        when(service.snapshot("test", "minecraft:stone")).thenReturn(snapshot());

        mockMvc.perform(get("/api/scenarios/test/graph")
                        .param("focusId", "minecraft:stone"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.elements").isArray());

        verify(service).snapshot("test", "minecraft:stone");
    }

    @Test
    void returnsStructuredNotFoundErrors() throws Exception {
        when(service.snapshot("missing")).thenThrow(
                new ScenarioNotFoundException("Unknown scenario: missing")
        );

        mockMvc.perform(get("/api/scenarios/missing"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.message").value("Unknown scenario: missing"));
    }

    @Test
    void returnsStructuredConflictErrors() throws Exception {
        doThrow(new ScenarioConflictException("Resource is excluded"))
                .when(service).addStartingResource("test", "minecraft:stone", false);

        mockMvc.perform(post("/api/scenarios/test/resources")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"resourceId":"minecraft:stone","infinite":false}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value("Resource is excluded"));
    }

    private ScenarioSnapshot snapshot() {
        return new ScenarioSnapshot(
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
    }
}
