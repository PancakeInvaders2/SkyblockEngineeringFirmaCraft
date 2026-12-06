package com.pancake.tfc.skyblock.design.persistence.repositories;

import com.pancake.tfc.skyblock.design.persistence.entities.Process;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;

public interface ProcessRepository
        extends JpaRepository<Process, String> {

    @Query("""
            select distinct p
            from Process p
            left join fetch p.inputs i
            left join fetch i.resource
            left join fetch p.outputs
            left join fetch p.unlockedBy
            """)
    List<Process> findAllForReachability();
}