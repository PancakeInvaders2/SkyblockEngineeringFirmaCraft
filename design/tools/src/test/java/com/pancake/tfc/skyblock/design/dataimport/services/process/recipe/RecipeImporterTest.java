package com.pancake.tfc.skyblock.design.dataimport.services.process.recipe;

import com.pancake.tfc.skyblock.design.dataimport.services.GameData;
import com.pancake.tfc.skyblock.design.dataimport.services.process.ParsedProcess;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;

class RecipeImporterTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void excludesCreateRecipesRemovedByPackCuration() throws Exception {
        Map<String, JsonNode> recipes = Map.of(
                "create:crafting/wrench",
                objectMapper.readTree("""
                        {
                          "type": "minecraft:crafting_shaped",
                          "pattern": ["A"],
                          "key": {"A": {"item": "minecraft:stone"}},
                          "result": {"id": "minecraft:dirt"}
                        }
                        """),
                "oritech:splashing/compat/create/redstone",
                objectMapper.readTree("""
                        {
                          "type": "create:splashing",
                          "ingredients": [{"item": "minecraft:stone"}],
                          "results": [{"id": "minecraft:dirt"}]
                        }
                        """)
        );
        GameData gameData = new GameData(
                Map.of(),
                recipes,
                Map.of("c:tools/hammer", Set.of("minecraft:stone")),
                Map.of()
        );

        RecipeImporter importer = new RecipeImporter(List.of(), new RcpParser());
        Map<String, List<ParsedProcess>> processesByType =
                importer.importRecipes(gameData);

        assertFalse(processesByType.containsKey("minecraft:crafting_shaped"));
        assertFalse(processesByType.containsKey("create:splashing"));
    }
}
