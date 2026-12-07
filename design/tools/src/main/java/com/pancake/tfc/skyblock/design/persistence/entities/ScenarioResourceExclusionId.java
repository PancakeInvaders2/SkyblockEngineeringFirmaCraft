package com.pancake.tfc.skyblock.design.persistence.entities;

import jakarta.persistence.Embeddable;

@Embeddable
public record ScenarioResourceExclusionId(
        String scenarioId,
        String resourceId
) {
}
