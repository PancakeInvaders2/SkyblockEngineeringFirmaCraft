package com.pancake.tfc.skyblock.design.persistence.repositories;

import com.pancake.tfc.skyblock.design.persistence.entities.Scenario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface ScenarioRepository
        extends JpaRepository<Scenario, String> {

    @Query("""
            select distinct s
            from Scenario s
            left join fetch s.resources scenarioResource
            left join fetch scenarioResource.resource
            where s.id = :scenarioId
            """)
    Optional<Scenario> findByIdWithResources(
            @Param("scenarioId") String scenarioId
    );
}