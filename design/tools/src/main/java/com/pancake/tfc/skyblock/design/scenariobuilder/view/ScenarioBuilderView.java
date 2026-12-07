package com.pancake.tfc.skyblock.design.scenariobuilder.view;

import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import com.pancake.tfc.skyblock.design.persistence.entities.Scenario;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioSnapshot;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioSnapshot.StartingResource;
import j2html.tags.DomContent;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.List;

import static j2html.TagCreator.*;

@Component
public class ScenarioBuilderView {

    private final ObjectMapper objectMapper;

    public ScenarioBuilderView(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public String home(List<Scenario> scenarios) {
        return page(
                "Scenario builder",
                main().withClass("container")
                        .with(h1("Scenario builder"))
                        .with(p("Choose a scenario to edit its starting resources and inspect reachability."))
                        .with(scenarioLinks(scenarios))
        );
    }

    public String scenario(ScenarioSnapshot snapshot) {
        return page(
                "Scenario builder",
                main().withClass("container")
                        .with(a("All scenarios").withHref("/"))
                        .with(scenarioPanel(snapshot))
        );
    }

    public String resourceSearchResults(
            String scenarioId,
            String query,
            List<Resource> resources
    ) {
        if (resources.isEmpty()) {
            return div().withId("resource-results")
                    .withClass("search-results muted")
                    .withText(query == null || query.isBlank()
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

    public String startingResourceSearchResults(
            String scenarioId,
            String query,
            List<StartingResource> resources
    ) {
        DomContent results = resources.isEmpty()
                ? p(query == null || query.isBlank()
                        ? "Type part of a resource ID to search."
                        : "No starting resources match that search.")
                : startingResourceRows(resources, scenarioId);
        return div().withId("starting-resource-results")
                .withClass("search-results")
                .with(results)
                .render();
    }

    public String exclusionSearchResults(
            String scenarioId,
            String query,
            List<Resource> resources
    ) {
        if (resources.isEmpty()) {
            return div().withId("exclusion-candidates")
                    .withClass("search-results muted")
                    .withText(query == null || query.isBlank()
                            ? "Type part of a resource ID to search."
                            : "No resources match that search.")
                    .render();
        }
        return div().withId("exclusion-candidates")
                .withClass("search-results")
                .with(each(resources, resource -> form()
                        .withClass("search-result")
                        .attr("hx-post", "/scenarios/" + scenarioId + "/exclusions")
                        .attr("hx-target", "#scenario-panel")
                        .attr("hx-swap", "outerHTML")
                        .with(input().withType("hidden").withName("resourceId")
                                .withValue(resource.getId()))
                        .with(input().withType("hidden").withName("q")
                                .withValue(query == null ? "" : query))
                        .with(span(resource.getId()))
                        .with(button("Exclude").withType("submit"))
                ))
                .render();
    }

    public String excludedResourceSearchResults(
            String scenarioId,
            String query,
            List<String> resources
    ) {
        DomContent results = resources.isEmpty()
                ? p(query == null || query.isBlank()
                        ? "Type part of a resource ID to search."
                        : "No excluded resources match.")
                : excludedResourceRows(scenarioId, resources);
        return div().withId("excluded-resource-results")
                .withClass("search-results")
                .with(results)
                .render();
    }

    public String graph(ScenarioSnapshot snapshot) {
        return graphCanvas(snapshot).render();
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

    public DomContent scenarioPanel(ScenarioSnapshot snapshot) {
        return scenarioPanel(snapshot, null, List.of());
    }

    public DomContent scenarioPanel(
            ScenarioSnapshot snapshot,
            String exclusionQuery,
            List<Resource> exclusionCandidates
    ) {
        return section().withId("scenario-panel")
                .withClass("scenario-panel")
                .with(h1(snapshot.name()))
                .with(p().withClass("muted").withText("Scenario ID: " + snapshot.id()))
                .with(inconsistencies(snapshot))
                .with(div().withClass("summary")
                        .with(span(snapshot.startingResourceCount() + " starting resources"))
                        .with(span(snapshot.reachableCount() + " reachable"))
                        .with(span(snapshot.infinitelyReachableCount()
                                + " infinitely reachable"))
                        .with(span(snapshot.unreachableCount() + " unreachable"))
                        .with(span(snapshot.excludedResourceCount() + " excluded")))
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
                                .with(startingResources(snapshot))
                                .with(excludedResources(
                                        snapshot,
                                        exclusionQuery,
                                        exclusionCandidates
                                )))
                        .with(section().withClass("graph-panel")
                                .with(h2("Reachability graph"))
                                .with(p("Green nodes are reachable or available; gray nodes are blocked. "
                                        + "Blue outlines mark resources infinitely reachable from infinite starts. "
                                                + "Input and requirement groups allow alternatives within a group, but all groups are required. "
                                                + "Click a resource to re-center; Reset focus returns to the scenario's default resource. "
                                                + "The graph limits context to 40 adjacent processes."))
                                .with(graphCanvas(snapshot))))
                .with(resourceLists(snapshot));
    }

    private DomContent inconsistencies(ScenarioSnapshot snapshot) {
        if (snapshot.inconsistencies().isEmpty()) {
            return text("");
        }
        return section().withClass("inconsistencies")
                .with(h2("Scenario inconsistencies"))
                .with(p("Excluded resources cannot also be starting resources. "
                        + "Resolve these settings; excluded resources are omitted from progression."))
                .with(each(snapshot.inconsistencies(), message -> p(message)));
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

    private DomContent excludedResources(
            ScenarioSnapshot snapshot,
            String query,
            List<Resource> candidates
    ) {
        var candidateSearch = input().withType("search")
                .withId("exclusion-query")
                .withName("q")
                .attr("placeholder", "Search resources to exclude")
                .attr("autocomplete", "off")
                .attr("hx-get", "/scenarios/" + snapshot.id() + "/exclusion-search")
                .attr("hx-trigger", "keyup changed delay:250ms")
                .attr("hx-target", "#exclusion-candidates")
                .attr("hx-swap", "outerHTML");
        if (query != null && !query.isBlank()) {
            candidateSearch.withValue(query);
        }

        return section().withClass("excluded-controls")
                .with(h2("Excluded from progression"))
                .with(p("Excluded resources are omitted from the graph and reachability lists."))
                .with(candidateSearch)
                .with(rawHtml(exclusionSearchResults(snapshot.id(), query, candidates)))
                .with(input().withType("search")
                        .withName("q")
                        .attr("placeholder", "Search excluded resources")
                        .attr("autocomplete", "off")
                        .attr("hx-get", "/scenarios/" + snapshot.id()
                                + "/excluded-resource-search")
                        .attr("hx-trigger", "keyup changed delay:250ms")
                        .attr("hx-target", "#excluded-resource-results")
                        .attr("hx-swap", "outerHTML"))
                .with(snapshot.excludedResourceCount() > snapshot.excludedResources().size()
                        ? p().withClass("muted").withText(
                                "Showing " + snapshot.excludedResources().size() + " of "
                                        + snapshot.excludedResourceCount()
                                        + "; search to manage other exclusions."
                        )
                        : text(""))
                .with(div().withId("excluded-resource-results")
                        .withClass("search-results")
                        .with(excludedResourceRows(
                                snapshot.id(),
                                snapshot.excludedResources()
                        )));
    }

    private DomContent excludedResourceRows(String scenarioId, List<String> resources) {
        if (resources.isEmpty()) {
            return p("No resources are excluded.");
        }
        return ul().withClass("excluded-resources").with(each(
                resources,
                resourceId -> li().withClass("excluded-resource")
                        .with(span(resourceId))
                        .with(button("Include").withType("button")
                                .attr("hx-delete", resourceActionUrl(
                                        scenarioId,
                                        "exclusions",
                                        resourceId
                                ))
                                .attr("hx-target", "#scenario-panel")
                                .attr("hx-swap", "outerHTML"))
        ));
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
                        .with(form().withClass("infinite-control")
                                .attr("hx-post", "/scenarios/" + scenarioId
                                        + "/resources/infinite")
                                .attr("hx-trigger", "change")
                                .attr("hx-target", "#scenario-panel")
                                .attr("hx-swap", "outerHTML")
                                .with(input().withType("hidden")
                                        .withName("resourceId")
                                        .withValue(resource.resourceId()))
                                .with(label().with(
                                        infiniteCheckbox(resource),
                                        text(" Infinite")
                                )))
                        .with(button("Remove").withType("button")
                                .withClass("remove-button")
                                .attr("hx-delete", resourceActionUrl(
                                        scenarioId,
                                        "resources",
                                        resource.resourceId()
                                ))
                                .attr("hx-target", "#scenario-panel")
                                .attr("hx-swap", "outerHTML"))
        ));
    }

    private DomContent infiniteCheckbox(StartingResource resource) {
        var checkbox = input().withType("checkbox")
                .withName("infinite")
                .withValue("true");
        if (resource.infinite()) {
            checkbox.attr("checked", "checked");
        }
        return checkbox;
    }

    private String resourceActionUrl(String scenarioId, String action, String resourceId) {
        return "/scenarios/" + scenarioId + "/" + action + "?resourceId="
                + URLEncoder.encode(resourceId, StandardCharsets.UTF_8);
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
                .with(button("Reset focus").withType("button")
                        .withClass("reset-focus")
                        .attr("hx-get", "/scenarios/" + snapshot.id() + "/graph")
                        .attr("hx-target", "#scenario-graph-container")
                        .attr("hx-swap", "outerHTML"))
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
