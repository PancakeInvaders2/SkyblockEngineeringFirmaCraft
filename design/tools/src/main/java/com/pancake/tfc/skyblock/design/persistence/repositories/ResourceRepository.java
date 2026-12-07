package com.pancake.tfc.skyblock.design.persistence.repositories;

import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

public interface ResourceRepository
        extends JpaRepository<Resource, String> {

    @Query("""
            select r
            from Resource r
            where lower(r.id) like lower(concat('%', :query, '%'))
              and not exists (
                  select sr
                  from ScenarioResource sr
                  where sr.scenario.id = :scenarioId
                    and sr.resource.id = r.id
              )
              and not exists (
                  select sre
                  from ScenarioResourceExclusion sre
                  where sre.scenario.id = :scenarioId
                    and sre.resource.id = r.id
              )
            order by r.id
            """)
    List<Resource> findAvailableForScenario(
            @Param("scenarioId") String scenarioId,
            @Param("query") String query,
            Pageable pageable
    );

    @Query("""
            select r
            from Resource r
            where lower(r.id) like lower(concat('%', :query, '%'))
              and not exists (
                  select sre
                  from ScenarioResourceExclusion sre
                  where sre.scenario.id = :scenarioId
                    and sre.resource.id = r.id
              )
            order by r.id
            """)
    List<Resource> findNotExcludedForScenario(
            @Param("scenarioId") String scenarioId,
            @Param("query") String query,
            Pageable pageable
    );
}