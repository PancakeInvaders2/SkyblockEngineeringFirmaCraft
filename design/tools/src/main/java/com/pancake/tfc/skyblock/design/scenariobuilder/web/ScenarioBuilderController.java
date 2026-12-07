package com.pancake.tfc.skyblock.design.scenariobuilder.web;

import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioBuilderService;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioConflictException;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioNotFoundException;
import com.pancake.tfc.skyblock.design.scenariobuilder.view.ScenarioBuilderView;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseBody;
import org.springframework.web.bind.annotation.ResponseStatus;

@Controller
public class ScenarioBuilderController {

    private final ScenarioBuilderService service;
    private final ScenarioBuilderView view;

    public ScenarioBuilderController(ScenarioBuilderService service, ScenarioBuilderView view) {
        this.service = service;
        this.view = view;
    }

    @GetMapping(value = "/", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String home() {
        return view.home(service.scenarios());
    }

    @GetMapping(value = "/scenarios/{scenarioId}", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String scenario(@PathVariable String scenarioId) {
        return view.scenario(service.snapshot(scenarioId));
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
        return view.resourceSearchResults(
                scenarioId,
                q,
                service.searchResources(scenarioId, q)
        );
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
        return view.startingResourceSearchResults(
                scenarioId,
                q,
                service.searchStartingResources(scenarioId, q)
        );
    }

    @GetMapping(
            value = "/scenarios/{scenarioId}/exclusion-search",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String searchExclusionCandidates(
            @PathVariable String scenarioId,
            @RequestParam(required = false) String q
    ) {
        return view.exclusionSearchResults(
                scenarioId,
                q,
                service.searchExclusionCandidates(scenarioId, q)
        );
    }

    @GetMapping(
            value = "/scenarios/{scenarioId}/excluded-resource-search",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String searchExcludedResources(
            @PathVariable String scenarioId,
            @RequestParam(required = false) String q
    ) {
        return view.excludedResourceSearchResults(
                scenarioId,
                q,
                service.searchExcludedResources(scenarioId, q)
        );
    }

    @GetMapping(
            value = "/scenarios/{scenarioId}/graph",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String graph(
            @PathVariable String scenarioId,
            @RequestParam(required = false) String focusId
    ) {
        String requestedFocus = focusId == null || focusId.isBlank() ? null : focusId;
        return view.graph(service.snapshot(scenarioId, requestedFocus));
    }

    @PostMapping(value = "/scenarios/{scenarioId}/resources", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String addResource(
            @PathVariable String scenarioId,
            @RequestParam String resourceId,
            @RequestParam(defaultValue = "false") boolean infinite
    ) {
        service.addStartingResource(scenarioId, resourceId, infinite);
        return scenarioPanel(scenarioId);
    }

    @PostMapping(
            value = "/scenarios/{scenarioId}/resources/infinite",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String setInfinite(
            @PathVariable String scenarioId,
            @RequestParam String resourceId,
            @RequestParam(defaultValue = "false") boolean infinite
    ) {
        service.setInfinite(scenarioId, resourceId, infinite);
        return scenarioPanel(scenarioId);
    }

    @DeleteMapping(
            value = "/scenarios/{scenarioId}/resources",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String removeResource(
            @PathVariable String scenarioId,
            @RequestParam String resourceId
    ) {
        service.removeStartingResource(scenarioId, resourceId);
        return scenarioPanel(scenarioId);
    }

    @PostMapping(value = "/scenarios/{scenarioId}/exclusions", produces = MediaType.TEXT_HTML_VALUE)
    @ResponseBody
    public String excludeResource(
            @PathVariable String scenarioId,
            @RequestParam String resourceId,
            @RequestParam(required = false) String q
    ) {
        service.excludeResource(scenarioId, resourceId);
        return view.scenarioPanel(
                service.snapshot(scenarioId),
                q,
                service.searchExclusionCandidates(scenarioId, q)
        ).render();
    }

    @DeleteMapping(
            value = "/scenarios/{scenarioId}/exclusions",
            produces = MediaType.TEXT_HTML_VALUE
    )
    @ResponseBody
    public String includeResource(
            @PathVariable String scenarioId,
            @RequestParam String resourceId
    ) {
        service.includeResource(scenarioId, resourceId);
        return scenarioPanel(scenarioId);
    }

    @ExceptionHandler(ScenarioNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    @ResponseBody
    public String notFound(ScenarioNotFoundException exception) {
        return exception.getMessage();
    }

    @ExceptionHandler(ScenarioConflictException.class)
    @ResponseStatus(HttpStatus.CONFLICT)
    @ResponseBody
    public String conflict(ScenarioConflictException exception) {
        return exception.getMessage();
    }

    private String scenarioPanel(String scenarioId) {
        return view.scenarioPanel(service.snapshot(scenarioId)).render();
    }
}
