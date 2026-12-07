package com.pancake.tfc.skyblock.design.persistence.repositories;

import com.pancake.tfc.skyblock.design.persistence.entities.ScenarioResourceExclusion;
import com.pancake.tfc.skyblock.design.persistence.entities.ScenarioResourceExclusionId;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ScenarioResourceExclusionRepository
        extends JpaRepository<ScenarioResourceExclusion, ScenarioResourceExclusionId> {

    List<ScenarioResourceExclusion> findAllByScenario_IdOrderByResource_Id(String scenarioId);

    List<ScenarioResourceExclusion> findByScenario_IdAndResource_IdContainingIgnoreCaseOrderByResource_Id(
            String scenarioId,
            String resourceId,
            Pageable pageable
    );
}
