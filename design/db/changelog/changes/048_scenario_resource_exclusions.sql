--liquibase formatted sql

--changeset tfc-skyblock:048-scenario-resource-exclusions

-- Scenario-specific resources that are intentionally outside the progression.
-- Kept separate from scenario_resource, which represents starting resources.
CREATE TABLE scenario_resource_exclusion (
    scenario_id TEXT NOT NULL REFERENCES scenario(id),
    resource_id VARCHAR(100) NOT NULL REFERENCES resource(id),
    PRIMARY KEY (scenario_id, resource_id)
);

--rollback DROP TABLE scenario_resource_exclusion;
