package com.pancake.tfc.skyblock.design.persistence.entities;

import jakarta.persistence.EmbeddedId;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.MapsId;
import jakarta.persistence.Table;

@Entity
@Table(name = "scenario_resource_exclusion")
public class ScenarioResourceExclusion {

    @EmbeddedId
    private ScenarioResourceExclusionId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("scenarioId")
    @JoinColumn(name = "scenario_id")
    private Scenario scenario;

    @ManyToOne(fetch = FetchType.EAGER)
    @MapsId("resourceId")
    @JoinColumn(name = "resource_id")
    private Resource resource;

    public ScenarioResourceExclusion() {
    }

    public ScenarioResourceExclusion(Scenario scenario, Resource resource) {
        this.scenario = scenario;
        this.resource = resource;
        this.id = new ScenarioResourceExclusionId(scenario.getId(), resource.getId());
    }

    public ScenarioResourceExclusionId getId() {
        return id;
    }

    public Scenario getScenario() {
        return scenario;
    }

    public Resource getResource() {
        return resource;
    }
}
