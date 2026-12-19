package com.pancake.tfc.skyblock.design.dataimport.services;

import com.pancake.tfc.skyblock.design.dataimport.services.scenario.ScenarioResourceAssigner;
import com.pancake.tfc.skyblock.design.persistence.entities.Process;
import com.pancake.tfc.skyblock.design.persistence.entities.Resource;
import com.pancake.tfc.skyblock.design.persistence.entities.ScenarioResource;
import com.pancake.tfc.skyblock.design.persistence.entities.ScenarioResourceExclusion;
import com.pancake.tfc.skyblock.design.persistence.entities.Technology;
import com.pancake.tfc.skyblock.design.persistence.repositories.ProcessRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.ResourceRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.ScenarioResourceExclusionRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.ScenarioResourceRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.ScenarioRepository;
import com.pancake.tfc.skyblock.design.persistence.repositories.TechnologyRepository;
import jakarta.transaction.Transactional;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

@Component
public class DataImporter {


    private static final Logger LOG =
            LogManager.getLogger(DataImporter.class);

    private final ProcessRepository processRepo;
    private final ResourceRepository resourceRepo;
    private final ScenarioRepository scenarioRepo;
    private final ScenarioResourceRepository scenarioResourceRepo;
    private final ScenarioResourceExclusionRepository scenarioResourceExclusionRepo;
    private final TechnologyRepository technologyRepo;
    private final ScenarioResourceAssigner scenarioResourceAssigner;

    public DataImporter(
            ProcessRepository processRepo,
            ResourceRepository resourceRepo,
            ScenarioRepository scenarioRepo,
            ScenarioResourceRepository scenarioResourceRepo,
            ScenarioResourceExclusionRepository scenarioResourceExclusionRepo,
            TechnologyRepository technologyRepo,
            ScenarioResourceAssigner scenarioResourceAssigner){
        this.processRepo = processRepo;
        this.resourceRepo = resourceRepo;
        this.scenarioRepo = scenarioRepo;
        this.scenarioResourceRepo = scenarioResourceRepo;
        this.scenarioResourceExclusionRepo = scenarioResourceExclusionRepo;
        this.technologyRepo = technologyRepo;
        this.scenarioResourceAssigner = scenarioResourceAssigner;

    }

    @Transactional
    public void importData(Map<String, Resource> resources, List<Process> processes, Map<String, Technology> technologies) {
        LOG.info("#################################");

        // An empty scenario after the first import may be intentional; seed defaults only once.
        boolean isFirstImport = resourceRepo.count() == 0;
        List<StartingResource> startingResources = scenarioResourceRepo.findAll().stream()
                .map(row -> new StartingResource(
                        row.getScenario().getId(),
                        row.getResource().getId(),
                        row.isInfinite()
                ))
                .toList();
        List<ResourceExclusion> exclusions = scenarioResourceExclusionRepo.findAll().stream()
                .map(row -> new ResourceExclusion(
                        row.getScenario().getId(),
                        row.getResource().getId()
                ))
                .toList();

        LOG.info("Deleting the existing data");
        scenarioResourceExclusionRepo.deleteAll();
        scenarioResourceRepo.deleteAll();
        technologyRepo.deleteAll();
        processRepo.deleteAll();
        resourceRepo.deleteAll();

        LOG.info("Populating with the parsed data");
        resourceRepo.saveAll(resources.values());
        processRepo.saveAll(processes);
        technologyRepo.saveAll(technologies.values());

        if (isFirstImport) {
            LOG.info("Assigning initial vanilla TFC scenario resources");
            scenarioResourceAssigner.assignVanillaTfcResources();
        } else {
            LOG.info("Restoring scenario resources that still exist");
            restoreScenarioResources(startingResources, resources);
            restoreScenarioExclusions(exclusions, resources);
        }

        LOG.info("DONE");
    }

    private void restoreScenarioResources(
            List<StartingResource> startingResources,
            Map<String, Resource> importedResources
    ) {
        List<ScenarioResource> retained = startingResources.stream()
                .filter(row -> importedResources.containsKey(row.resourceId()))
                .map(row -> new ScenarioResource(
                        scenarioRepo.getReferenceById(row.scenarioId()),
                        importedResources.get(row.resourceId()),
                        row.infinite()
                ))
                .toList();
        scenarioResourceRepo.saveAll(retained);
    }

    private void restoreScenarioExclusions(
            List<ResourceExclusion> exclusions,
            Map<String, Resource> importedResources
    ) {
        List<ScenarioResourceExclusion> retained = exclusions.stream()
                .filter(row -> importedResources.containsKey(row.resourceId()))
                .map(row -> new ScenarioResourceExclusion(
                        scenarioRepo.getReferenceById(row.scenarioId()),
                        importedResources.get(row.resourceId())
                ))
                .toList();
        scenarioResourceExclusionRepo.saveAll(retained);
    }

    private record StartingResource(String scenarioId, String resourceId, boolean infinite) {}

    private record ResourceExclusion(String scenarioId, String resourceId) {}
}
