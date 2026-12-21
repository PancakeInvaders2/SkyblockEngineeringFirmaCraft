package com.pancake.tfc.skyblock.design.scenariobuilder.web;

import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import com.pancake.tfc.skyblock.design.persistence.entities.Scenario;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioBuilderService;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioConflictException;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioNotFoundException;
import com.pancake.tfc.skyblock.design.scenariobuilder.application.ScenarioSnapshot;
import com.pancake.tfc.skyblock.design.scenariobuilder.graph.ScenarioGraph;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/scenarios")
public class ScenarioBuilderController {

    private final ScenarioBuilderService service;

    public ScenarioBuilderController(ScenarioBuilderService service) {
        this.service = service;
    }

    @GetMapping
    public List<ScenarioSummary> scenarios() {
        return service.scenarios().stream()
                .map(scenario -> new ScenarioSummary(scenario.getId(), scenario.getName()))
                .toList();
    }

    @GetMapping("/{scenarioId}")
    public ScenarioSnapshot scenario(@PathVariable String scenarioId) {
        return service.snapshot(scenarioId);
    }

    @GetMapping("/{scenarioId}/resource-search")
    public List<String> searchResources(
            @PathVariable String scenarioId,
            @RequestParam(required = false) String q
    ) {
        return resourceIds(service.searchResources(scenarioId, q));
    }

    @GetMapping("/{scenarioId}/starting-resource-search")
    public List<ScenarioSnapshot.StartingResource> searchStartingResources(
            @PathVariable String scenarioId,
            @RequestParam(required = false) String q
    ) {
        return service.searchStartingResources(scenarioId, q);
    }

    @GetMapping("/{scenarioId}/exclusion-search")
    public List<String> searchExclusionCandidates(
            @PathVariable String scenarioId,
            @RequestParam(required = false) String q
    ) {
        return resourceIds(service.searchExclusionCandidates(scenarioId, q));
    }

    @GetMapping("/{scenarioId}/excluded-resource-search")
    public List<String> searchExcludedResources(
            @PathVariable String scenarioId,
            @RequestParam(required = false) String q
    ) {
        return service.searchExcludedResources(scenarioId, q);
    }

    @GetMapping("/{scenarioId}/graph")
    public ScenarioGraph scenarioGraph(
            @PathVariable String scenarioId,
            @RequestParam(required = false) String focusId
    ) {
        String requestedFocus = focusId == null || focusId.isBlank() ? null : focusId;
        return service.snapshot(scenarioId, requestedFocus).graph();
    }

    @PostMapping("/{scenarioId}/resources")
    public ScenarioSnapshot addResource(
            @PathVariable String scenarioId,
            @RequestBody ResourceRequest request
    ) {
        service.addStartingResource(scenarioId, request.resourceId(), request.infinite());
        return service.snapshot(scenarioId);
    }

    @PostMapping("/{scenarioId}/resources/infinite")
    public ScenarioSnapshot setInfinite(
            @PathVariable String scenarioId,
            @RequestBody ResourceRequest request
    ) {
        service.setInfinite(scenarioId, request.resourceId(), request.infinite());
        return service.snapshot(scenarioId);
    }

    @DeleteMapping("/{scenarioId}/resources")
    public ScenarioSnapshot removeResource(
            @PathVariable String scenarioId,
            @RequestParam String resourceId
    ) {
        service.removeStartingResource(scenarioId, resourceId);
        return service.snapshot(scenarioId);
    }

    @PostMapping("/{scenarioId}/exclusions")
    public ScenarioSnapshot excludeResource(
            @PathVariable String scenarioId,
            @RequestBody ResourceIdRequest request
    ) {
        service.excludeResource(scenarioId, request.resourceId());
        return service.snapshot(scenarioId);
    }

    @DeleteMapping("/{scenarioId}/exclusions")
    public ScenarioSnapshot includeResource(
            @PathVariable String scenarioId,
            @RequestParam String resourceId
    ) {
        service.includeResource(scenarioId, resourceId);
        return service.snapshot(scenarioId);
    }

    @ExceptionHandler(ScenarioNotFoundException.class)
    public ResponseEntity<ApiError> notFound(ScenarioNotFoundException exception) {
        return ResponseEntity.status(HttpStatus.NOT_FOUND)
                .body(new ApiError(exception.getMessage()));
    }

    @ExceptionHandler(ScenarioConflictException.class)
    public ResponseEntity<ApiError> conflict(ScenarioConflictException exception) {
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .body(new ApiError(exception.getMessage()));
    }

    private List<String> resourceIds(List<Resource> resources) {
        return resources.stream().map(Resource::getId).toList();
    }

    public record ScenarioSummary(String id, String name) {
    }

    public record ResourceRequest(String resourceId, boolean infinite) {
    }

    public record ResourceIdRequest(String resourceId) {
    }

    public record ApiError(String message) {
    }
}
