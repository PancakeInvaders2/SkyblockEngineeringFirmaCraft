package com.pancake.tfc.skyblock.design.persistence.entities;

import jakarta.persistence.*;

@Entity
@Table(name = "scenario_resource")
public class ScenarioResource {

    @EmbeddedId
    private ScenarioResourceId id;

    @ManyToOne(fetch = FetchType.LAZY)
    @MapsId("scenarioId")
    @JoinColumn(name = "scenario_id")
    private Scenario scenario;

    @ManyToOne(fetch = FetchType.EAGER)
    @MapsId("resourceId")
    @JoinColumn(name = "resource_id")
    private Resource resource;

    @Column(name = "is_infinite", nullable = false)
    private boolean infinite;

    public ScenarioResource() {
    }

    public ScenarioResource(
            Scenario scenario,
            Resource resource,
            boolean infinite
    ) {
        this.scenario = scenario;
        this.resource = resource;
        this.infinite = infinite;
        this.id = new ScenarioResourceId(scenario.getId(), resource.getId());
    }

    // getters

    public Resource getResource() {
        return resource;
    }

    public Scenario getScenario() {
        return scenario;
    }

    public ScenarioResourceId getId() {
        return id;
    }

    public boolean isInfinite() {
        return infinite;
    }

    public void setInfinite(boolean infinite) {
        this.infinite = infinite;
    }
}