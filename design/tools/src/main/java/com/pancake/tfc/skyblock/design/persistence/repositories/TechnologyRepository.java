package com.pancake.tfc.skyblock.design.persistence.repositories;

import com.pancake.tfc.skyblock.design.persistence.entities.Technology;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface TechnologyRepository
        extends JpaRepository<Technology, String> {

    @Query("""
            select distinct t
            from Technology t
            left join fetch t.resourceRequirements requirement
            left join fetch requirement.resource
            """)
    List<Technology> findAllForReachability();
}