package com.pancake.tfc.skyblock.design.dataimport.services.process.recipe;

import com.pancake.tfc.skyblock.design.dataimport.services.GameData;
import com.pancake.tfc.skyblock.design.dataimport.services.process.ParsedProcess;
import com.pancake.tfc.skyblock.design.dataimport.services.process.ProcessSubtype;
import com.pancake.tfc.skyblock.design.dataimport.services.process.ProcessType;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RcpParserTest {

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RcpParser parser = new RcpParser();

    @Test
    void parsesRefinedStorageRecoloringRecipe() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "refinedstorage:recoloring",
                  "dye": {"tag": "c:dyes/red"},
                  "ingredient": {"tag": "refinedstorage:grids"},
                  "result": "refinedstorage:red_grid"
                }
                """);

        ParsedProcess process = parser.parse(
                "test:recoloring",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.REFINED_STORAGE_RECOLORING, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("minecraft:red_dye")
        ));
        assertTrue(process.inputGroups().contains(Set.of("refinedstorage:grid")));
        assertEquals(
                Set.of("refinedstorage:red_grid"),
                process.outputs()
        );
    }

    @Test
    void parsesMineralMixAsSourceWithNoInputs() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "immersiveengineering:mineral_mix",
                  "biome_predicates": [["minecraft:is_overworld"]],
                  "ores": [
                    {"output": {"tag": "c:gems/emerald"}},
                    {"output": {"id": "minecraft:terracotta"}}
                  ]
                }
                """);

        ParsedProcess process = parser.parse(
                "test:mineral_mix",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.IE_MINERAL_MIX, process.type());
        assertTrue(process.inputGroups().isEmpty());
        assertEquals(
                Set.of("minecraft:emerald", "minecraft:terracotta"),
                process.outputs()
        );
    }

    @Test
    void parsesImmersiveEngineeringBlastFurnaceSlagOutput() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "immersiveengineering:blast_furnace",
                  "input": {"tag": "c:ingots/iron"},
                  "result": {"item": "immersiveengineering:ingot_steel"},
                  "slag": {"basePredicate": {"tag": "c:slag"}, "count": 1},
                  "time": 1200
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of(
                        "c:ingots/iron", Set.of("minecraft:iron_ingot"),
                        "c:slag", Set.of("immersiveengineering:slag")
                ),
                Map.of()
        );

        ParsedProcess process = parser.parse(
                "test:steel",
                recipe,
                gameData
        );

        assertEquals(ProcessType.IE_BLAST_FURNACE, process.type());
        assertTrue(process.inputGroups().contains(Set.of("minecraft:iron_ingot")));
        assertEquals(
                Set.of("immersiveengineering:ingot_steel", "immersiveengineering:slag"),
                process.outputs()
        );
    }

    @Test
    void parsesImmersiveEngineeringHammerCrushingImplicitHammerInput() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "immersiveengineering:hammer_crushing",
                  "input": {"tag": "c:ores/aluminum"},
                  "result": {"item": "immersiveengineering:dust_aluminum"}
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of("c:ores/aluminum", Set.of("tfc:ore/native_aluminum")),
                Map.of()
        );

        ParsedProcess process = parser.parse(
                "test:crush_aluminum",
                recipe,
                gameData
        );

        assertTrue(process.inputGroups().contains(
                Set.of("tfc:ore/native_aluminum")
        ));
        assertTrue(process.inputGroups().contains(
                Set.of("immersiveengineering:hammer")
        ));
        assertEquals(
                Set.of("immersiveengineering:dust_aluminum"),
                process.outputs()
        );
    }

    @Test
    void parsesBarrelInstantFluidRecipeWithPrimaryFluidTag() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "tfc:barrel_instant_fluid",
                  "added_fluid": {"amount": 1, "fluid": "tfc:vinegar"},
                  "output_fluid": {"amount": 10, "id": "tfc:milk_vinegar"},
                  "primary_fluid": {"amount": 9, "tag": "firmalife:milks"}
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of(),
                Map.of(
                        "firmalife:milks",
                        Set.of("tfc:milk", "firmalife:goat_milk")
                )
        );

        ParsedProcess process = parser.parse(
                "test:milk_vinegar",
                recipe,
                gameData
        );

        assertTrue(process.inputGroups().contains(Set.of("tfc:vinegar")));
        assertTrue(process.inputGroups().contains(
                Set.of("tfc:milk", "firmalife:goat_milk")
        ));
        assertEquals(Set.of("tfc:milk_vinegar"), process.outputs());
    }

    @Test
    void parsesPotRecipeWithFluidIngredientTag() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "tfc:pot",
                  "fluid_ingredient": {"amount": 1000, "tag": "firmalife:milks"},
                  "fluid_output": {"amount": 1000, "id": "firmalife:chocolate"},
                  "ingredients": [
                    {"type": "tfc:and", "children": [
                      {"tag": "tfc:foods/sweeteners"},
                      {"type": "tfc:not_rotten"}
                    ]},
                    {"type": "tfc:and", "children": [
                      {"tag": "firmalife:foods/chocolate"},
                      {"type": "tfc:not_rotten"}
                    ]}
                  ],
                  "temperature": 300
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of(
                        "minecraft:logs", Set.of("minecraft:oak_log"),
                        "tfc:foods/sweeteners", Set.of("tfc:food/honey"),
                        "firmalife:foods/chocolate", Set.of("firmalife:food/cocoa_powder")
                ),
                Map.of("firmalife:milks", Set.of("tfc:milk", "firmalife:goat_milk"))
        );

        ParsedProcess process = parser.parse(
                "test:firmalife_chocolate",
                recipe,
                gameData
        );

        assertTrue(process.inputGroups().contains(
                Set.of("tfc:milk", "firmalife:goat_milk")
        ));
        assertTrue(process.inputGroups().contains(Set.of("tfc:food/honey")));
        assertTrue(process.inputGroups().contains(
                Set.of("firmalife:food/cocoa_powder")
        ));
        assertEquals(Set.of("firmalife:chocolate"), process.outputs());
    }

    @Test
    void parsesFirmaLifeBowlPotItemOutput() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "firmalife:bowl_pot",
                  "fluid_ingredient": {"amount": 100, "fluid": "minecraft:water"},
                  "ingredients": [
                    {"type": "tfc:and", "children": [
                      {"item": "firmalife:food/raw_rice_noodles"},
                      {"type": "tfc:not_rotten"}
                    ]}
                  ],
                  "item_output": {"count": 1, "id": "firmalife:food/cooked_rice_noodles"}
                }
                """);

        ParsedProcess process = parser.parse(
                "test:cooked_rice_noodles",
                recipe,
                gameData()
        );

        assertEquals(
                Set.of("firmalife:food/cooked_rice_noodles"),
                process.outputs()
        );
        assertTrue(process.inputGroups().contains(
                Set.of("firmalife:food/raw_rice_noodles")
        ));
        assertTrue(process.inputGroups().contains(Set.of("minecraft:water")));
    }

    @Test
    void parsesFirmaLifeCentrifugeRecipe() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "firmalife:centrifuge",
                  "ingredient": {"item": "firmalife:wild_honeycomb"},
                  "result": {"count": 1, "id": "firmalife:food/raw_honey"}
                }
                """);

        ParsedProcess process = parser.parse(
                "test:raw_honey",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.FIRMALIFE_CENTRIFUGE, process.type());
        assertTrue(process.inputGroups().contains(Set.of("firmalife:wild_honeycomb")));
        assertEquals(Set.of("firmalife:food/raw_honey"), process.outputs());
    }

    @Test
    void parsesSophisticatedBackpacksBasicBackpackRecipe() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "sophisticatedbackpacks:basic_backpack",
                  "key": {
                    "C": {"tag": "c:chests/wooden"},
                    "L": {"tag": "c:leathers"},
                    "S": {"tag": "c:strings"}
                  },
                  "pattern": ["SLS", "SCS", "LLL"],
                  "result": {"count": 1, "id": "sophisticatedbackpacks:backpack"}
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of(
                        "c:chests/wooden", Set.of("minecraft:chest"),
                        "c:leathers", Set.of("tfc:soaked_hide"),
                        "c:strings", Set.of("minecraft:string")
                ),
                Map.of()
        );

        ParsedProcess process = parser.parse(
                "test:backpack",
                recipe,
                gameData
        );

        assertEquals(ProcessType.SOPHISTICATED_BACKPACK_BASIC, process.type());
        assertTrue(process.inputGroups().contains(Set.of("minecraft:chest")));
        assertTrue(process.inputGroups().contains(Set.of("tfc:soaked_hide")));
        assertTrue(process.inputGroups().contains(Set.of("minecraft:string")));
        assertEquals(
                Set.of("sophisticatedbackpacks:backpack"),
                process.outputs()
        );
    }

    @Test
    void parsesFirmaLifeStompingRecipe() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "firmalife:stomping",
                  "ingredient": {
                    "type": "tfc:and",
                    "children": [
                      {"item": "firmalife:food/dehydrated_soybeans"},
                      {"type": "tfc:not_rotten"}
                    ]
                  },
                  "result": {"count": 1, "id": "firmalife:food/soybean_paste"}
                }
                """);

        ParsedProcess process = parser.parse(
                "test:soybean_paste",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.FIRMALIFE_STOMPING, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("firmalife:food/dehydrated_soybeans")
        ));
        assertEquals(
                Set.of("firmalife:food/soybean_paste"),
                process.outputs()
        );
    }

    @Test
    void parsesImmersiveEngineeringFluidStackInCraftingRecipe() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "immersiveengineering:shapeless_fluid",
                  "ingredients": [
                    {"type": "immersiveengineering:fluid_stack", "amount": 1000, "tag": "c:ethanol"},
                    {"item": "minecraft:rotten_flesh"}
                  ],
                  "result": {"id": "minecraft:white_dye"}
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of(),
                Map.of("c:ethanol", Set.of("immersiveengineering:ethanol"))
        );

        ParsedProcess process = parser.parse(
                "test:fluid_crafting",
                recipe,
                gameData
        );

        assertTrue(process.inputGroups().contains(
                Set.of("immersiveengineering:ethanol")
        ));
        assertEquals(Set.of("minecraft:white_dye"), process.outputs());
    }

    @Test
    void parsesCreateEmptyingItemAndFluidOutputs() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "create:emptying",
                  "ingredients": [{"item": "minecraft:honey_bottle"}],
                  "results": [
                    {"id": "minecraft:glass_bottle"},
                    {"amount": 250, "id": "create:honey"}
                  ]
                }
                """);

        ParsedProcess process = parser.parse(
                "test:empty_honey_bottle",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.CREATE_EMPTYING, process.type());
        assertTrue(process.inputGroups().contains(Set.of("minecraft:honey_bottle")));
        assertEquals(
                Set.of("minecraft:glass_bottle", "create:honey"),
                process.outputs()
        );
    }

    @Test
    void parsesCreateSandpaperPolishingRecipe() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "create:sandpaper_polishing",
                  "ingredients": [{"item": "create:rose_quartz"}],
                  "results": [{"id": "create:polished_rose_quartz"}]
                }
                """);

        ParsedProcess process = parser.parse(
                "test:polished_rose_quartz",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.CREATE_SANDPAPER_POLISHING, process.type());
        assertTrue(process.inputGroups().contains(Set.of("create:rose_quartz")));
        assertEquals(Set.of("create:polished_rose_quartz"), process.outputs());
    }

    @Test
    void parsesImmersiveEngineeringTurnAndCopyRecipe() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "immersiveengineering:turn_and_copy",
                  "category": "misc",
                  "copyNBT": [0.0],
                  "eight_turn": true,
                  "key": {
                    "b": {"type": "immersiveengineering:fluid_stack", "amount": 1000, "tag": "minecraft:water"},
                    "c": {"tag": "c:clay"},
                    "s": {"tag": "c:sands"},
                    "t": {"item": "immersiveengineering:hemp_fabric"}
                  },
                  "pattern": ["scs", "tbt", "scs"],
                  "quarter_turn": true,
                  "result": {"count": 8, "id": "immersiveengineering:hempcrete"}
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of(
                        "c:clay", Set.of("minecraft:clay_ball"),
                        "c:sands", Set.of("minecraft:sand")
                ),
                Map.of("minecraft:water", Set.of("minecraft:water"))
        );

        ParsedProcess process = parser.parse(
                "test:hempcrete",
                recipe,
                gameData
        );

        assertEquals(ProcessType.IE_TURN_AND_COPY, process.type());
        assertEquals(ProcessSubtype.CRAFTING_3x3, process.subtype().orElseThrow());
        assertTrue(process.inputGroups().contains(Set.of("minecraft:water")));
        assertTrue(process.inputGroups().contains(Set.of("minecraft:clay_ball")));
        assertTrue(process.inputGroups().contains(Set.of("minecraft:sand")));
        assertTrue(process.inputGroups().contains(
                Set.of("immersiveengineering:hemp_fabric")
        ));
        assertEquals(
                Set.of("immersiveengineering:hempcrete"),
                process.outputs()
        );
    }

    @Test
    void parsesImmersiveEngineeringRevolverAssembly() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "immersiveengineering:revolver_assembly",
                  "copyNBT": [1.0, 4.0, 6.0],
                  "key": {
                    "b": {"item": "immersiveengineering:gunpart_barrel"},
                    "c": {"item": "immersiveengineering:component_steel"},
                    "d": {"item": "immersiveengineering:gunpart_drum"},
                    "g": {"item": "immersiveengineering:wooden_grip"},
                    "h": {"item": "immersiveengineering:gunpart_hammer"}
                  },
                  "pattern": [" hg", " dc", "b  "],
                  "result": {"count": 1, "id": "immersiveengineering:revolver"}
                }
                """);

        ParsedProcess process = parser.parse(
                "test:revolver",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.IE_REVOLVER_ASSEMBLY, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("immersiveengineering:gunpart_barrel")
        ));
        assertTrue(process.inputGroups().contains(
                Set.of("immersiveengineering:gunpart_hammer")
        ));
        assertEquals(
                Set.of("immersiveengineering:revolver"),
                process.outputs()
        );
    }

    @Test
    void parsesImmersiveEngineeringNoContainerCraftingRecipe() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "immersiveengineering:no_container_item",
                  "baseRecipe": {
                    "type": "minecraft:crafting_shaped",
                    "category": "misc",
                    "key": {
                      "c": {"item": "immersiveengineering:wirecutter"},
                      "f": {"tag": "c:fabric_hemp"},
                      "s": {"item": "immersiveengineering:screwdriver"}
                    },
                    "pattern": ["sc ", "fff"],
                    "result": {"count": 1, "id": "immersiveengineering:maintenance_kit"}
                  }
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of("c:fabric_hemp", Set.of("immersiveengineering:hemp_fabric")),
                Map.of()
        );

        ParsedProcess process = parser.parse(
                "test:maintenance_kit",
                recipe,
                gameData
        );

        assertEquals(ProcessType.IE_NO_CONTAINER_ITEM, process.type());
        assertEquals(ProcessSubtype.CRAFTING_3x3, process.subtype().orElseThrow());
        assertTrue(process.inputGroups().contains(
                Set.of("immersiveengineering:wirecutter")
        ));
        assertTrue(process.inputGroups().contains(
                Set.of("immersiveengineering:hemp_fabric")
        ));
        assertTrue(process.inputGroups().contains(
                Set.of("immersiveengineering:screwdriver")
        ));
        assertEquals(
                Set.of("immersiveengineering:maintenance_kit"),
                process.outputs()
        );
    }

    @Test
    void parsesAnvilRecipeWithDataGenerationComment() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "__comment__": "This file was automatically created by mcresources",
                  "type": "tfc:anvil",
                  "ingredient": {"tag": "c:sheets/wrought_iron"},
                  "result": {"count": 1, "id": "waterflasks:unfinished_iron_flask"},
                  "tier": 3,
                  "rules": ["punch_last", "bend_second_last", "bend_third_last"]
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of("c:sheets/wrought_iron", Set.of("tfc:metal/sheet/wrought_iron")),
                Map.of()
        );

        ParsedProcess process = parser.parse(
                "test:unfinished_iron_flask",
                recipe,
                gameData
        );

        assertEquals(ProcessType.ANVIL, process.type());
        assertEquals(ProcessSubtype.ANVIL_3, process.subtype().orElseThrow());
        assertTrue(process.inputGroups().contains(
                Set.of("tfc:metal/sheet/wrought_iron")
        ));
        assertEquals(
                Set.of("waterflasks:unfinished_iron_flask"),
                process.outputs()
        );
    }

    @Test
    void parsesNeoForgeIntersectionAsItemsInAllTags() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "minecraft:crafting_shaped",
                  "key": {
                    "r": {"type": "neoforge:intersection", "children": [
                      {"tag": "c:glass_blocks"},
                      {"tag": "c:dyed/red"}
                    ]}
                  },
                  "pattern": ["r"],
                  "result": {"id": "immersiveengineering:cagelamp"}
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of(
                        "c:glass_blocks", Set.of("minecraft:glass", "minecraft:red_stained_glass"),
                        "c:dyed/red", Set.of("minecraft:red_stained_glass", "minecraft:red_wool")
                ),
                Map.of()
        );

        ParsedProcess process = parser.parse(
                "test:cagelamp",
                recipe,
                gameData
        );

        assertTrue(process.inputGroups().contains(
                Set.of("minecraft:red_stained_glass")
        ));
        assertEquals(
                Set.of("immersiveengineering:cagelamp"),
                process.outputs()
        );
    }

    @Test
    void parsesWaterFlaskRepairRecipe() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "waterflasks:heal_flask",
                  "pattern": ["FB", "CK"],
                  "key": {
                    "K": {"tag": "c:tools/knife"},
                    "F": {"item": "waterflasks:broken_iron_flask"},
                    "C": {"item": "tfc:burlap_cloth"},
                    "B": {"item": "waterflasks:bladder"}
                  },
                  "result": {"count": 1, "id": "waterflasks:iron_flask"}
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of("c:tools/knife", Set.of("tfc:metal/knife/copper")),
                Map.of()
        );

        ParsedProcess process = parser.parse(
                "test:repair_iron_flask",
                recipe,
                gameData
        );

        assertEquals(ProcessType.WATERFLASK_HEAL_FLASK, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("waterflasks:broken_iron_flask")
        ));
        assertTrue(process.inputGroups().contains(
                Set.of("waterflasks:bladder")
        ));
        assertTrue(process.inputGroups().contains(
                Set.of("tfc:burlap_cloth")
        ));
        assertTrue(process.inputGroups().contains(
                Set.of("tfc:metal/knife/copper")
        ));
        assertEquals(Set.of("waterflasks:iron_flask"), process.outputs());
    }

    @Test
    void parsesImmersivePetroleumReservoirAsFluidSource() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "immersivepetroleum:reservoirs",
                  "fluid": "immersivepetroleum:crudeoil",
                  "fluidcapacity": 32500000,
                  "name": "oil"
                }
                """);

        ParsedProcess process = parser.parse(
                "immersivepetroleum:reservoirs/oil",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.IP_RESERVOIRS, process.type());
        assertTrue(process.inputGroups().isEmpty());
        assertEquals(Set.of("immersivepetroleum:crudeoil"), process.outputs());
    }

    @Test
    void parsesImmersivePetroleumDistillationFluidTagInput() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "immersivepetroleum:distillation",
                  "input": {"amount": 60, "tag": "c:crude_oil"},
                  "results": [
                    {"amount": 15, "id": "immersivepetroleum:naphtha"}
                  ]
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of(),
                Map.of("c:crude_oil", Set.of("immersivepetroleum:crudeoil"))
        );

        ParsedProcess process = parser.parse(
                "test:distillation",
                recipe,
                gameData
        );

        assertEquals(ProcessType.IP_DISTILLATION, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("immersivepetroleum:crudeoil")
        ));
        assertEquals(
                Set.of("immersivepetroleum:naphtha"),
                process.outputs()
        );
    }

    @Test
    void parsesSophisticatedBackpackUpgradeRecipe() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "sophisticatedbackpacks:backpack_upgrade",
                  "key": {
                    "B": {"item": "sophisticatedbackpacks:gold_backpack"},
                    "D": {"tag": "c:gems/diamond"}
                  },
                  "pattern": ["DDD", "DBD", "DDD"],
                  "result": {"count": 1, "id": "sophisticatedbackpacks:diamond_backpack"}
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of("c:gems/diamond", Set.of("minecraft:diamond")),
                Map.of()
        );

        ParsedProcess process = parser.parse(
                "test:diamond_backpack",
                recipe,
                gameData
        );

        assertEquals(ProcessType.SOPHISTICATED_BACKPACK_UPGRADE, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("sophisticatedbackpacks:gold_backpack")
        ));
        assertTrue(process.inputGroups().contains(Set.of("minecraft:diamond")));
        assertEquals(
                Set.of("sophisticatedbackpacks:diamond_backpack"),
                process.outputs()
        );
    }

    @Test
    void parsesCreateFillingItemAndFluidInputs() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "create:filling",
                  "ingredients": [
                    {"item": "create:blaze_cake_base"},
                    {"type": "neoforge:single", "amount": 250, "fluid": "minecraft:lava"}
                  ],
                  "results": [{"id": "create:blaze_cake"}]
                }
                """);

        ParsedProcess process = parser.parse(
                "test:blaze_cake",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.CREATE_FILLING, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("create:blaze_cake_base")
        ));
        assertTrue(process.inputGroups().contains(Set.of("minecraft:lava")));
        assertEquals(Set.of("create:blaze_cake"), process.outputs());
    }

    @Test
    void parsesOritechLaserItemTransformation() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "oritech:laser",
                  "ingredients": [{"item": "oritech:uranium_crystal"}],
                  "results": [{"count": 1, "id": "oritech:plutonium_dust"}],
                  "time": 1
                }
                """);

        ParsedProcess process = parser.parse(
                "test:plutonium_dust",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.ORITECH_LASER, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("oritech:uranium_crystal")
        ));
        assertEquals(Set.of("oritech:plutonium_dust"), process.outputs());
    }

    @Test
    void parsesTrihydrateThickenerFluidAndItemOutputs() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "tfc_trihydrate:thickener",
                  "energy": 6400,
                  "result_fluid": {"amount": 125, "id": "tfc:limewater"},
                  "result_item": {"item": "tfc:powder/bismuthinite"},
                  "input_fluid": {"amount": 125, "fluid": "tfc_trihydrate:concentrate_bismuthinite_slurry"}
                }
                """);

        ParsedProcess process = parser.parse(
                "test:bismuthinite_thickening",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.TFC_TRIHYDRATE_THICKENER, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("tfc_trihydrate:concentrate_bismuthinite_slurry")
        ));
        assertEquals(
                Set.of("tfc:limewater", "tfc:powder/bismuthinite"),
                process.outputs()
        );
    }

    @Test
    void parsesOritechCoolerFluidInput() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "oritech:cooler",
                  "fluidInput": {"fluid": "oritech:still_steam"},
                  "ingredients": [],
                  "results": [{"count": 3, "id": "minecraft:snow_block"}],
                  "time": 200
                }
                """);

        ParsedProcess process = parser.parse(
                "test:snow_block",
                recipe,
                gameData()
        );

        assertEquals(ProcessType.ORITECH_COOLER, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("oritech:still_steam")
        ));
        assertEquals(Set.of("minecraft:snow_block"), process.outputs());
    }

    @Test
    void ignoresOutputTraitModifierWithoutConcreteResourceOutput() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "tfc:barrel_sealed",
                  "input_fluid": {"amount": 100, "fluid": "minecraft:water"},
                  "input_item": {"type": "tfc:and", "children": [
                    {"item": "firmalife:food/smashed_red_grapes"},
                    {"type": "tfc:not_rotten"}
                  ]},
                  "output_item": {"modifiers": [
                    {"type": "tfc:copy_input"},
                    {"type": "tfc:add_trait", "trait": "firmalife:fermented"}
                  ]}
                }
                """);

        ParsedProcess process = parser.parse(
                "test:fermented_grapes",
                recipe,
                gameData()
        );

        assertTrue(process.inputGroups().contains(
                Set.of("firmalife:food/smashed_red_grapes")
        ));
        assertTrue(process.outputs().isEmpty());
    }

    @Test
    void parsesResultTraitModifierOnAConcreteOutput() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "tfc:advanced_shaped_crafting",
                  "key": {
                    "X": {"type": "tfc:and", "children": [
                      {"item": "firmalife:food/raw_honey"},
                      {"type": "tfc:not_rotten"}
                    ]},
                    "Y": {"item": "tfc:empty_jar_with_lid"}
                  },
                  "pattern": ["XXX", "XYX", "XXX"],
                  "result": {
                    "modifiers": [
                      {"type": "tfc:add_trait", "trait": "tfc:canned"},
                      {"type": "tfc:meal", "food": {"dairy": 0.5}}
                    ],
                    "stack": {"count": 1, "id": "firmalife:jar/honey"}
                  }
                }
                """);

        ParsedProcess process = parser.parse(
                "test:honey_jar",
                recipe,
                gameData()
        );

        assertTrue(process.inputGroups().contains(
                Set.of("firmalife:food/raw_honey")
        ));
        assertTrue(process.inputGroups().contains(Set.of("tfc:empty_jar_with_lid")));
        assertEquals(Set.of("firmalife:jar/honey"), process.outputs());
    }

    @Test
    void parsesPotRecipeWithTraitOnlyItemOutput() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "tfc:pot",
                  "duration": 300,
                  "fluid_ingredient": {"amount": 100, "fluid": "minecraft:water"},
                  "ingredients": [{"type": "tfc:and", "children": [
                    {"item": "firmalife:jar/pineapple"},
                    {"type": "tfc:not_rotten"},
                    {"type": "tfc:lacks_trait", "trait": "tfc:canned"}
                  ]}],
                  "item_output": [{"modifiers": [
                    {"type": "tfc:copy_input"},
                    {"type": "tfc:add_trait", "trait": "tfc:canned"}
                  ]}],
                  "temperature": 300,
                  "uses_all_fluid": false
                }
                """);

        ParsedProcess process = parser.parse(
                "test:canned_pineapple",
                recipe,
                new GameData(
                        Map.of(),
                        Map.of(),
                        Map.of("minecraft:logs", Set.of("minecraft:oak_log")),
                        Map.of()
                )
        );

        assertTrue(process.inputGroups().contains(Set.of("firmalife:jar/pineapple")));
        assertTrue(process.inputGroups().contains(Set.of("minecraft:water")));
        assertTrue(process.outputs().isEmpty());
    }

    @Test
    void parsesFirmaLifePumpkinKnappingInputTag() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "tfc:knapping",
                  "knapping_type": "firmalife:pumpkin",
                  "pattern": ["#####", "#   #"],
                  "result": {"count": 1, "id": "firmalife:carved_pumpkin/hammer"}
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of("firmalife:pumpkin_knapping", Set.of("tfc:pumpkin")),
                Map.of()
        );

        ParsedProcess process = parser.parse(
                "test:carved_pumpkin",
                recipe,
                gameData
        );

        assertTrue(process.inputGroups().contains(Set.of("tfc:pumpkin")));
        assertEquals(
                Set.of("firmalife:carved_pumpkin/hammer"),
                process.outputs()
        );
    }

    @Test
    void ignoresMirroredCraftingPatternMetadata() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "minecraft:crafting_shaped",
                  "pattern": ["A"],
                  "key": {"A": {"item": "minecraft:stone"}},
                  "result": {"id": "minecraft:stone_button"},
                  "mirrored": true
                }
                """);

        ParsedProcess process = parser.parse(
                "test:mirrored_recipe",
                recipe,
                gameData()
        );

        assertEquals(
                Set.of("minecraft:stone"),
                process.inputGroups().get(0)
        );
        assertEquals(Set.of("minecraft:stone_button"), process.outputs());
    }

    @Test
    void parsesCreateSequencedAssemblyWithoutTreatingIntermediateItemsAsResources() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "create:sequenced_assembly",
                  "ingredient": {"tag": "create:sleepers"},
                  "results": [{"id": "create:track"}],
                  "sequence": [
                    {
                      "type": "create:deploying",
                      "ingredients": [
                        {"item": "create:incomplete_track"},
                        [
                          {"tag": "c:nuggets/iron"},
                          {"tag": "c:nuggets/zinc"}
                        ]
                      ],
                      "results": [{"id": "create:incomplete_track"}]
                    }
                  ],
                  "transitional_item": {"id": "create:incomplete_track"}
                }
                """);

        GameData gameData = new GameData(
                Map.of(),
                Map.of(),
                Map.of(
                        "create:sleepers", Set.of("create:oak_railway_sleeper"),
                        "c:nuggets/iron", Set.of("minecraft:iron_nugget"),
                        "c:nuggets/zinc", Set.of("create:zinc_nugget")
                ),
                Map.of()
        );

        ParsedProcess process = parser.parse(
                "test:track",
                recipe,
                gameData
        );

        assertEquals(ProcessType.CREATE_SEQUENCED_ASSEMBLY, process.type());
        assertTrue(process.inputGroups().contains(
                Set.of("create:oak_railway_sleeper")
        ));
        assertTrue(process.inputGroups().contains(
                Set.of("minecraft:iron_nugget", "create:zinc_nugget")
        ));
        assertEquals(Set.of("create:track"), process.outputs());
        assertTrue(process.outputs().stream()
                .noneMatch("create:incomplete_track"::equals));
    }

    @Test
    void ignoresItemTraitMetadataInCompoundIngredient() throws Exception {
        JsonNode recipe = objectMapper.readTree("""
                {
                  "type": "tfc:advanced_shapeless_crafting",
                  "ingredients": [
                    {"type": "tfc:and", "children": [
                      {"item": "firmalife:food/pineapple"},
                      {"type": "tfc:has_trait", "trait": "firmalife:dried"}
                    ]}
                  ],
                  "result": {
                    "id": "firmalife:pineapple_fiber",
                    "modifiers": [{"type": "tfc:meal", "food": {
                      "fruit": 1.5,
                      "grain": 1
                    }}]
                  }
                }
                """);

        ParsedProcess process = parser.parse(
                "test:pineapple_fiber",
                recipe,
                gameData()
        );

        assertTrue(process.inputGroups().contains(
                Set.of("firmalife:food/pineapple")
        ));
        assertEquals(Set.of("firmalife:pineapple_fiber"), process.outputs());
    }

    private GameData gameData() {
        return new GameData(
                Map.of(),
                Map.of(),
                Map.of(
                        "c:dyes/red", Set.of("minecraft:red_dye"),
                        "refinedstorage:grids", Set.of("refinedstorage:grid"),
                        "c:gems/emerald", Set.of("minecraft:emerald")
                ),
                Map.of()
        );
    }
}
