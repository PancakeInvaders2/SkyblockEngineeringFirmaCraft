package com.pancake.tfc.skyblock.design.dataimport.services.process.loottable;

import com.pancake.tfc.skyblock.design.dataimport.services.GameData;
import com.pancake.tfc.skyblock.design.dataimport.services.process.ParsedProcess;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class EntityLootTableParserTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final EntityLootTableParser parser = new EntityLootTableParser();

    @Test
    void extractsNestedItemOutputs() throws Exception {
        JsonNode lootTable = objectMapper.readTree("""
                {
                  "lootType": "minecraft:entity",
                  "pools": [{
                    "entries": [
                    {"type": "minecraft:item", "item": "minecraft:bone"},
                      {"type": "minecraft:item", "item": "minecraft:rotten_flesh"}
                    ]
                  }]
                }
                """);

        ParsedProcess process = parser.parse(
                "minecraft:zombie",
                lootTable,
                new GameData(Map.of(), Map.of(), Map.of(), Map.of())
        );

        assertEquals(
                Set.of("minecraft:bone", "minecraft:rotten_flesh"),
                process.outputs()
        );
    }

    @Test
    void creeperOutputMatchesTheKubeJsModifiedLootTable() throws Exception {
        try (var input = getClass().getResourceAsStream(
                "/extracted_json_data/loot_tables/minecraft/entities/creeper.json"
        )) {
            assertNotNull(input);
            JsonNode lootTable = objectMapper.readTree(input);
            ParsedProcess process = parser.parse(
                    "minecraft:entities/creeper",
                    lootTable,
                    new GameData(Map.of(), Map.of(), Map.of(), Map.of())
            );

            assertEquals(Set.of("tfc:ore/sulfur"), process.outputs());
            assertFalse(process.outputs().contains("minecraft:gunpowder"));
        }
    }
}
