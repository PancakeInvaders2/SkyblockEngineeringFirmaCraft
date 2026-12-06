package com.pancake.tfc.skyblock.design.scenariobuilder;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.persistence.autoconfigure.EntityScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.data.jpa.repository.config.EnableJpaRepositories;

@SpringBootApplication(scanBasePackages = {
        "com.pancake.tfc.skyblock.design.persistence",
        "com.pancake.tfc.skyblock.design.reachability.services",
        "com.pancake.tfc.skyblock.design.scenariobuilder"
})
@EnableCaching
@EntityScan(basePackages = "com.pancake.tfc.skyblock.design.persistence.entities")
@EnableJpaRepositories(
        basePackages = "com.pancake.tfc.skyblock.design.persistence.repositories"
)
public class ScenarioBuilderApplication {

    public static void main(String[] args) {
        SpringApplication.run(ScenarioBuilderApplication.class, args);
    }
}
