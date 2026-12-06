package com.pancake.tfc.skyblock.design.reachability.services;

import com.pancake.tfc.skyblock.design.persistence.entities.Process;
import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import com.pancake.tfc.skyblock.design.persistence.entities.Technology;
import com.pancake.tfc.skyblock.design.persistence.repositories.ProcessRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.ResourceRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.TechnologyRepository;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
public class ReachabilityGraphLoader {

    private final ResourceRepository resourceRepository;
    private final ProcessRepository processRepository;
    private final TechnologyRepository technologyRepository;

    public ReachabilityGraphLoader(
            ResourceRepository resourceRepository,
            ProcessRepository processRepository,
            TechnologyRepository technologyRepository
    ) {
        this.resourceRepository = resourceRepository;
        this.processRepository = processRepository;
        this.technologyRepository = technologyRepository;
    }

    @Cacheable("reachabilityGraph")
    @Transactional(readOnly = true)
    public ReachabilityGraphData load() {
        return new ReachabilityGraphData(
                resourceRepository.findAll(),
                processRepository.findAllForReachability(),
                technologyRepository.findAllForReachability()
        );
    }

    public record ReachabilityGraphData(
            List<Resource> resources,
            List<Process> processes,
            List<Technology> technologies
    ) {
    }
}
