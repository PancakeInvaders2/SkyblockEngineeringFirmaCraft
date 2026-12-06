package com.pancake.tfc.skyblock.design.scenariobuilder;

import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import com.pancake.tfc.skyblock.design.persistence.entities.Scenario;
import com.pancake.tfc.skyblock.design.scenariobuilder.ScenarioBuilderService.ScenarioSnapshot;
import com.pancake.tfc.skyblock.design.scenariobuilder.ScenarioBuilderService.StartingResource;
import j2html.tags.DomContent;
import tools.jackson.core.JacksonException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;

import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static j2html.TagCreator.*;

@Controller
public class ScenarioBuilderController {

    private final ScenarioBuilderService service;
    private final ObjectMapper objectMapper;

    public ScenarioBuilderController(
            ScenarioBuilderService service,
            ObjectMapper objectMapper
    ) {
        this.service = service;
        this.objectMapper = objectMapper;
    }

    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String home() {
        List<Scenario> scenarios = service.scenarios();
        return page(
                "Scenario builder",
                main().withClass("container")
                        .with(h1("Scenario builder"))
                        .with(p("Choose a scenario to edit its starting resources and inspect reachability."))
                        .with(scenarioLinks(scenarios))
        );
    }

    @GetMapping(value = "/scenarios/{scenarioId}", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String scenario(@PathVariable String scenarioId) {
        return page(
                "Scenario builder",
                main().withClass("container")
                        .with(a("All scenarios").withHref("/"))
                        .with(scenarioPanel(service.snapshot(scenarioId)))
        );
    }

    @GetMapping(
            value = "/scenarios/{scenarioId}/resource-search",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String searchResources(
            @PathVariable String scenarioId,
            @RequestParam(required = false) String q
    ) {
        List<Resource> resources = service.searchResources(scenarioId, q);
        if (resources.isEmpty()) {
            return div().withId("resource-results")
                    .withClass("search-results muted")
                    .withText(q == null || q.isBlank()
                            ? "Type part of a resource ID to search."
                            : "No available resources match that search.")
                    .render();
        }

        return div().withId("resource-results")
                .withClass("search-results")
                .with(each(resources, resource -> form()
                        .withClass("search-result")
                        .attr("hx-post", "/scenarios/" + scenarioId + "/resources")
                        .attr("hx-target", "#scenario-panel")
                        .attr("hx-swap", "outerHTML")
                        .with(input().withType("hidden").withName("resourceId")
                                .withValue(resource.getId()))
                        .with(span(resource.getId()))
                        .with(label().with(
                                input().withType("checkbox")
                                        .withName("infinite")
                                        .withValue("true"),
                                text(" Infinite")
                        ))
                        .with(button("Add").withType("submit"))
                ))
                .render();
    }

    @GetMapping(
            value = "/scenarios/{scenarioId}/starting-resource-search",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String searchStartingResources(
            @PathVariable String scenarioId,
            @RequestParam(required = false) String q
    ) {
        List<StartingResource> resources = service.searchStartingResources(scenarioId, q);
        DomContent results = resources.isEmpty()
                ? p(q == null || q.isBlank()
                        ? "Type part of a resource ID to search."
                        : "No starting resources match that search.")
                : startingResourceRows(resources, scenarioId);
        return div().withId("starting-resource-results")
                .withClass("search-results")
                .with(results)
                .render();
    }

    @GetMapping(
            value = "/scenarios/{scenarioId}/graph",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String graph(
            @PathVariable String scenarioId,
            @RequestParam String focusId
    ) {
        return graphCanvas(service.snapshot(scenarioId, focusId)).render();
    }

    @PostMapping(
            value = "/scenarios/{scenarioId}/resources",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String addResource(
            @PathVariable String scenarioId,
            @RequestParam String resourceId,
            @RequestParam(defaultValue = "false") boolean infinite
    ) {
        service.addStartingResource(scenarioId, resourceId, infinite);
        return scenarioPanel(service.snapshot(scenarioId)).render();
    }

    @PostMapping(
            value = "/scenarios/{scenarioId}/resources/{resourceId}/infinite",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String setInfinite(
            @PathVariable String scenarioId,
            @PathVariable String resourceId,
            @RequestParam(defaultValue = "false") boolean infinite
    ) {
        service.setInfinite(scenarioId, resourceId, infinite);
        return scenarioPanel(service.snapshot(scenarioId)).render();
    }

    @DeleteMapping(
            value = "/scenarios/{scenarioId}/resources/{resourceId}",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String removeResource(
            @PathVariable String scenarioId,
            @PathVariable String resourceId
    ) {
        service.removeStartingResource(scenarioId, resourceId);
        return scenarioPanel(service.snapshot(scenarioId)).render();
    }

    private DomContent scenarioLinks(List<Scenario> scenarios) {
        if (scenarios.isEmpty()) {
            return p("No scenarios are present in the database.");
        }
        return ul().withClass("scenario-list").with(each(scenarios, scenario ->
                li().with(a(scenario.getName())
                        .withHref("/scenarios/" + scenario.getId()))
                        .with(span(" (" + scenario.getId() + ")").withClass("muted"))
        ));
    }

    private DomContent scenarioPanel(ScenarioSnapshot snapshot) {
        return section().withId("scenario-panel")
                .withClass("scenario-panel")
                .with(h1(snapshot.name()))
                .with(p().withClass("muted").withText("Scenario ID: " + snapshot.id()))
                .with(div().withClass("summary")
                        .with(span(snapshot.startingResourceCount() + " starting resources"))
                        .with(span(snapshot.reachableCount() + " reachable"))
                        .with(span(snapshot.infinitelyReachableCount()
                                + " infinitely reachable"))
                        .with(span(snapshot.unreachableCount() + " unreachable")))
                .with(div().withClass("workspace")
                        .with(section().withClass("controls")
                                .with(h2("Starting resources"))
                                .with(p("Add or remove resources; the graph updates with every change."))
                                .with(input().withType("search")
                                        .withId("resource-query")
                                        .withName("q")
                                        .attr("placeholder", "Search resource IDs")
                                        .attr("autocomplete", "off")
                                        .attr("hx-get", "/scenarios/" + snapshot.id()
                                                + "/resource-search")
                                        .attr("hx-trigger", "keyup changed delay:250ms")
                                        .attr("hx-target", "#resource-results")
                                        .attr("hx-swap", "outerHTML"))
                                .with(div().withId("resource-results")
                                        .withClass("search-results muted")
                                        .withText("Type part of a resource ID to search."))
                                .with(startingResources(snapshot)))
                        .with(section().withClass("graph-panel")
                                .with(h2("Reachability graph"))
                                .with(p("Green nodes are reachable or available; gray nodes are blocked. "
                                        + "Blue outlines mark resources infinitely reachable from infinite starts. "
                                                + "Input and requirement groups allow alternatives within a group, but all groups are required. "
                                                + "Click a resource to re-center; the graph limits context to 40 adjacent processes."))
                                .with(graphCanvas(snapshot))))
                .with(resourceLists(snapshot));
    }

    private DomContent startingResources(ScenarioSnapshot snapshot) {
        return div().with(input().withType("search")
                        .withName("q")
                        .attr("placeholder", "Search starting resources")
                        .attr("autocomplete", "off")
                        .attr("hx-get", "/scenarios/" + snapshot.id()
                                + "/starting-resource-search")
                        .attr("hx-trigger", "keyup changed delay:250ms")
                        .attr("hx-target", "#starting-resource-results")
                        .attr("hx-swap", "outerHTML"))
                .with(snapshot.startingResourceCount() > snapshot.startingResources().size()
                        ? p().withClass("muted").withText(
                                "Showing " + snapshot.startingResources().size() + " of "
                                        + snapshot.startingResourceCount()
                                        + "; search to manage other starting resources."
                        )
                        : text(""))
                .with(div().withId("starting-resource-results")
                        .withClass("search-results")
                        .with(startingResourceRows(
                                snapshot.startingResources(),
                                snapshot.id()
                        )));
    }

    private DomContent startingResourceRows(
            List<StartingResource> resources,
            String scenarioId
    ) {
        if (resources.isEmpty()) {
            return p("No starting resources match.");
        }
        return ul().withClass("starting-resources").with(each(
                resources,
                resource -> li().withClass("starting-resource")
                        .with(span(resource.resourceId()))
                        .with(label().withClass("infinite-control").with(
                                infiniteCheckbox(scenarioId, resource),
                                text(" Infinite")
                        ))
                        .with(button("Remove")
                                .withClass("remove-button")
                                .attr("hx-delete", "/scenarios/" + scenarioId
                                        + "/resources/" + resource.resourceId())
                                .attr("hx-target", "#scenario-panel")
                                .attr("hx-swap", "outerHTML"))
        ));
    }

    private DomContent infiniteCheckbox(
            String scenarioId,
            StartingResource resource
    ) {
        var checkbox = input().withType("checkbox")
                .withName("infinite")
                .withValue("true")
                .attr("hx-post", "/scenarios/" + scenarioId
                        + "/resources/" + resource.resourceId() + "/infinite")
                .attr("hx-trigger", "change")
                .attr("hx-target", "#scenario-panel")
                .attr("hx-swap", "outerHTML");
        if (resource.infinite()) {
            checkbox.attr("checked", "checked");
        }
        return checkbox;
    }

    private DomContent graphCanvas(ScenarioSnapshot snapshot) {
        String graphJson;
        try {
            graphJson = objectMapper.writeValueAsString(snapshot.graph())
                    .replace("&", "\\u0026")
                    .replace("<", "\\u003c")
                    .replace(">", "\\u003e");
        } catch (JacksonException exception) {
            throw new IllegalStateException("Could not serialize scenario graph", exception);
        }
        String contextSummary = snapshot.graph().adjacentProcessCount()
                == snapshot.graph().displayedProcessCount()
                ? "Showing all " + snapshot.graph().displayedProcessCount() + " adjacent processes."
                : "Showing " + snapshot.graph().displayedProcessCount() + " of "
                + snapshot.graph().adjacentProcessCount() + " adjacent processes.";
        return div().withId("scenario-graph-container")
                .attr("data-scenario-id", snapshot.id())
                .with(div().withId("scenario-graph"))
                .with(div().withId("graph-selection")
                        .withClass("muted")
                        .withText(contextSummary + " Focus: "
                                + (snapshot.graph().focusResourceId() == null
                                ? "none"
                                : snapshot.graph().focusResourceId())))
                .with(script().attr("type", "application/json")
                        .with(rawHtml(graphJson)));
    }

    private DomContent resourceLists(ScenarioSnapshot snapshot) {
        return div().withClass("resource-lists")
                .with(details().with(
                        summary("Reachable resources (" + snapshot.reachableCount() + ")"),
                        resourceList(snapshot.reachableResources(), snapshot.reachableCount())
                ))
                .with(details().with(
                        summary("Unreachable resources (" + snapshot.unreachableCount() + ")"),
                        resourceList(snapshot.unreachableResources(), snapshot.unreachableCount())
                ));
    }

    private DomContent resourceList(List<String> resources, int total) {
        DomContent list = ul().with(each(resources, id -> li(id)));
        if (total > resources.size()) {
            return div().with(list)
                    .with(p().withClass("muted")
                            .withText("Showing " + resources.size() + " of " + total
                                    + "; use resource search to inspect more."));
        }
        return list;
    }

    private String page(String title, DomContent content) {
        return "<!doctype html>" + html(
                head(
                        meta().withCharset("utf-8"),
                        meta().attr("name", "viewport")
                                .attr("content", "width=device-width, initial-scale=1"),
                        title(title),
                        link().withRel("stylesheet").withHref("/styles/scenario-builder.css"),
                        script().withSrc("/webjars/htmx.org/2.0.4/dist/htmx.min.js"),
                        script().withSrc("/webjars/cytoscape/3.30.4/dist/cytoscape.min.js")
                ),
                body(content, script().withSrc("/scripts/scenario-builder.js"))
        ).render();
    }
}
