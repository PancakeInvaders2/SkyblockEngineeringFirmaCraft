package com.pancake.tfc.skyblock.design.scenariobuilder.application;

import com.pancake.tfc.skyblock.design.scenariobuilder.graph.ScenarioGraph;

import java.util.List;

public record ScenarioSnapshot(
        String id,
        String name,
        int startingResourceCount,
        List<StartingResource> startingResources,
        int reachableCount,
        int infinitelyReachableCount,
        int unreachableCount,
        List<String> reachableResources,
        List<String> unreachableResources,
        int excludedResourceCount,
        List<String> excludedResources,
        List<String> inconsistencies,
        ScenarioGraph graph
) {
    public record StartingResource(String resourceId, boolean infinite) {
    }
}
