package com.pancake.tfc.skyblock.design.scenariobuilder.graph;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public record ScenarioGraph(
        String focusResourceId,
        int adjacentProcessCount,
        int displayedProcessCount,
        List<Element> elements
) {
    public record Element(Map<String, String> data, String classes) {
        static Element node(String id, String label, String classes) {
            return new Element(
                    Map.of("id", id, "label", label, "kind", "node"),
                    classes
            );
        }

        static Element edge(
                String id,
                String source,
                String target,
                String label
        ) {
            Map<String, String> data = new LinkedHashMap<>();
            data.put("id", id);
            data.put("source", source);
            data.put("target", target);
            data.put("label", label);
            data.put("kind", "edge");
            return new Element(data, "edge");
        }
    }
}
