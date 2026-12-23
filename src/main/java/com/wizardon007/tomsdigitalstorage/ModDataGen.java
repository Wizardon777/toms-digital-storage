package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.data.models.BlockModelGenerators;
import net.minecraft.client.data.models.ItemModelGenerators;
import net.minecraft.client.data.models.ModelProvider;
import net.minecraft.client.data.models.model.ModelTemplates;
import net.minecraft.client.data.models.model.TextureMapping;
import net.minecraft.client.data.models.model.TextureSlot;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.data.DataGenerator;
import net.minecraft.data.PackOutput;
import net.minecraft.data.loot.BlockLootSubProvider;
import net.minecraft.data.loot.LootTableProvider;
import net.minecraft.data.recipes.RecipeCategory;
import net.minecraft.data.recipes.RecipeOutput;
import net.minecraft.data.recipes.RecipeProvider;
import net.minecraft.data.recipes.SimpleCookingRecipeBuilder;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.CookingBookCategory;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.common.data.BlockTagsProvider;
import net.neoforged.neoforge.common.data.LanguageProvider;
import net.neoforged.neoforge.data.event.GatherDataEvent;
import net.minecraft.advancements.Advancement;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.AdvancementType;
import net.minecraft.advancements.criterion.InventoryChangeTrigger;
import net.minecraft.data.advancements.AdvancementProvider;
import net.minecraft.data.advancements.AdvancementSubProvider;
import net.minecraft.network.chat.Component;
import java.util.function.Consumer;
import net.minecraft.data.tags.FluidTagsProvider;
import net.minecraft.tags.ItemTags;
import net.neoforged.neoforge.common.data.ItemTagsProvider;

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.Direction;

public class ModDataGen {

    @SubscribeEvent
    public static void gatherClientData(GatherDataEvent.Client event) {
        DataGenerator generator = event.getGenerator();
        PackOutput output = generator.getPackOutput();
        CompletableFuture<HolderLookup.Provider> lookupProvider = event.getLookupProvider();

        // Client assets (models, blockstates, language)
        generator.addProvider(true, new ModModelProvider(output));
        generator.addProvider(true, new ModLanguageProvider(output));

        // Server data (recipes, loot tables, block tags)
        generator.addProvider(true, new ModBlockTagsProvider(output, lookupProvider));
        generator.addProvider(true, new ModRecipeProvider.Runner(output, lookupProvider));
        generator.addProvider(true, new LootTableProvider(output, Set.of(), List.of(
            new LootTableProvider.SubProviderEntry(ModBlockLootSubProvider::new, LootContextParamSets.BLOCK)
        ), lookupProvider));
        generator.addProvider(true, new AdvancementProvider(output, lookupProvider, List.of(new ModAdvancements())));
        event.createProvider(ModItemTagProvider::new);
        generator.addProvider(true, new ModFluidTagsProvider(output, lookupProvider));
    }

    static class ModRecipeProvider extends RecipeProvider {
        public ModRecipeProvider(HolderLookup.Provider registries, RecipeOutput output) {
            super(registries, output);
        }

        @Override
        protected void buildRecipes() {
            // Smelt & Blast Quartz -> Silicon
            SimpleCookingRecipeBuilder.smelting(
                    Ingredient.of(Items.QUARTZ),
                    RecipeCategory.MISC,
                    CookingBookCategory.MISC,
                    ModItems.SILICON.get(),
                    0.35f,
                    200
                )
                .unlockedBy("has_quartz", has(Items.QUARTZ))
                .save(output, "silicon_from_smelting");

            SimpleCookingRecipeBuilder.blasting(
                    Ingredient.of(Items.QUARTZ),
                    RecipeCategory.MISC,
                    CookingBookCategory.MISC,
                    ModItems.SILICON.get(),
                    0.35f,
                    100
                )
                .unlockedBy("has_quartz", has(Items.QUARTZ))
                .save(output, "silicon_from_blasting");

            // Storage Housing
            shaped(RecipeCategory.MISC, ModItems.STORAGE_HOUSING.get())
                .pattern("GRG").pattern("R R").pattern("III")
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('R', Items.REDSTONE)
                .define('I', Items.IRON_INGOT)
                .unlockedBy("has_redstone", has(Items.REDSTONE))
                .save(output);

            // 1k Storage Part
            shaped(RecipeCategory.MISC, ModItems.PART_1K.get())
                .pattern("SGS").pattern("GRG").pattern("SGS")
                .define('S', ModItems.SILICON.get())
                .define('G', Tags.Items.GLASS_BLOCKS)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_silicon", has(ModItems.SILICON.get()))
                .save(output);

            // Tiered Storage Parts (4k, 16k, 64k)
            registerTieredPart(ModItems.PART_4K.get(), ModItems.PART_1K.get(), Items.GOLD_INGOT);
            registerTieredPart(ModItems.PART_16K.get(), ModItems.PART_4K.get(), Items.DIAMOND);
            registerTieredPart(ModItems.PART_64K.get(), ModItems.PART_16K.get(), Items.ENDER_PEARL);
            registerTieredPart(ModItems.PART_256K.get(), ModItems.PART_64K.get(), Items.EMERALD);
            registerTieredPart(ModItems.PART_1024K.get(), ModItems.PART_256K.get(), Items.NETHERITE_INGOT);

            // Storage Disks
            registerDisk(ModItems.DISK_1K.get(), ModItems.PART_1K.get());
            registerDisk(ModItems.DISK_4K.get(), ModItems.PART_4K.get());
            registerDisk(ModItems.DISK_16K.get(), ModItems.PART_16K.get());
            registerDisk(ModItems.DISK_64K.get(), ModItems.PART_64K.get());
            registerDisk(ModItems.DISK_256K.get(), ModItems.PART_256K.get());
            registerDisk(ModItems.DISK_1024K.get(), ModItems.PART_1024K.get());

            // Disassemble Empty Disk -> Storage Part (+ leaves Storage Housing in crafting grid)
            registerDiskDisassembly(ModItems.PART_1K.get(), ModItems.DISK_1K.get(), "disassemble_1k_disk");
            registerDiskDisassembly(ModItems.PART_4K.get(), ModItems.DISK_4K.get(), "disassemble_4k_disk");
            registerDiskDisassembly(ModItems.PART_16K.get(), ModItems.DISK_16K.get(), "disassemble_16k_disk");
            registerDiskDisassembly(ModItems.PART_64K.get(), ModItems.DISK_64K.get(), "disassemble_64k_disk");
            registerDiskDisassembly(ModItems.PART_256K.get(), ModItems.DISK_256K.get(), "disassemble_256k_disk");
            registerDiskDisassembly(ModItems.PART_1024K.get(), ModItems.DISK_1024K.get(), "disassemble_1024k_disk");

            // Disk Drive Block
            shaped(RecipeCategory.MISC, ModBlocks.DISK_DRIVE.get())
                .pattern("ISI").pattern("CRC").pattern("ISI")
                .define('I', Items.IRON_INGOT)
                .define('S', ModItems.SILICON.get())
                .define('C', Tags.Items.CHESTS_WOODEN)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_housing", has(ModItems.STORAGE_HOUSING.get()))
                .save(output);

            // Disk Workbench Block
            shaped(RecipeCategory.MISC, ModBlocks.DISK_WORKBENCH.get())
                .pattern("ISI").pattern("CWC").pattern("IHI")
                .define('I', Items.IRON_INGOT)
                .define('S', ModItems.SILICON.get())
                .define('C', Items.CRAFTING_TABLE)
                .define('W', Tags.Items.CHESTS_WOODEN)
                .define('H', ModItems.STORAGE_HOUSING.get())
                .unlockedBy("has_housing", has(ModItems.STORAGE_HOUSING.get()))
                .save(output);

            shaped(RecipeCategory.MISC, ModBlocks.DISK_MANAGER.get())
            .pattern("ISI").pattern("HRH").pattern("ISI")
            .define('I', Items.IRON_INGOT)
            .define('S', ModItems.SILICON.get())
            .define('H', ModItems.STORAGE_HOUSING.get())
            .define('R', Items.REDSTONE)
            .unlockedBy("has_housing", has(ModItems.STORAGE_HOUSING.get()))
            .save(output);
            
            shaped(RecipeCategory.TOOLS, ModItems.PORTABLE_TERMINAL.get())
            .pattern("GSG")
            .pattern("ITI")
            .pattern("IRI")
            .define('G', Items.GLASS_PANE)
            .define('S', ModItems.SILICON.get())
            .define('I', Items.IRON_INGOT)
            .define('T', Items.ENDER_PEARL)
            .define('R', Items.REDSTONE)
            .unlockedBy("has_silicon", has(ModItems.SILICON.get()))
            .save(output);
            
            shaped(RecipeCategory.MISC, ModItems.AUTO_PICKUP_UPGRADE.get())
            .pattern("IHI")
            .pattern("RPR")
            .pattern("GEG")
            .define('I', Items.IRON_INGOT)
            .define('H', Items.HOPPER)
            .define('R', Items.REDSTONE)
            .define('P', Items.ENDER_PEARL)
            .define('G', Items.GOLD_NUGGET)
            .define('E', Items.EMERALD)
            .unlockedBy("has_portable_terminal", has(ModItems.PORTABLE_TERMINAL.get()))
            .save(output);

            var osmiumIngotTag = ItemTags.create(Identifier.fromNamespaceAndPath("c", "ingots/osmium"));
            shaped(RecipeCategory.MISC, ModItems.CHEMICAL_STORAGE_HOUSING.get())
            .pattern("GRG")
            .pattern("R R")
            .pattern("OOO")
            .define('G', Tags.Items.GLASS_BLOCKS)
            .define('R', Items.REDSTONE)
            .define('O', osmiumIngotTag)
            .unlockedBy("has_osmium", has(osmiumIngotTag))
            .save(output);

            if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                var mekOut = output.withConditions(new net.neoforged.neoforge.common.conditions.ModLoadedCondition("mekanism"));
                shaped(RecipeCategory.MISC, com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_HOPPER.get())
                    .pattern("EHE")
                    .pattern("EGE")
                    .pattern(" R ")
                    .define('E', osmiumIngotTag)
                    .define('H', com.tom.storagemod.Content.basicInvHopper.get())
                    .define('G', Tags.Items.GLASS_BLOCKS)
                    .define('R', Items.REDSTONE)
                    .unlockedBy("has_chemical_housing", has(ModItems.CHEMICAL_STORAGE_HOUSING.get()))
                    .save(mekOut);

                shaped(RecipeCategory.MISC, com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CONNECTOR.get())
                    .pattern("PEP").pattern("EGE").pattern("PRP")
                    .define('P', ItemTags.PLANKS).define('E', osmiumIngotTag).define('G', Tags.Items.GLASS_BLOCKS).define('R', Items.REDSTONE)
                    .unlockedBy("has_chemical_housing", has(ModItems.CHEMICAL_STORAGE_HOUSING.get())).save(mekOut);
                shaped(RecipeCategory.MISC, com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CABLE_CONNECTOR.get())
                    .pattern(" C ").pattern("PEP").pattern(" R ")
                    .define('C', com.tom.storagemod.Content.invCable.get()).define('P', ItemTags.PLANKS).define('E', osmiumIngotTag).define('R', Items.REDSTONE)
                    .unlockedBy("has_chemical_housing", has(ModItems.CHEMICAL_STORAGE_HOUSING.get())).save(mekOut);
                shaped(RecipeCategory.MISC, com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_SIGN.get())
                    .pattern("PGP").pattern("ECE").pattern("PRP")
                    .define('P', ItemTags.PLANKS).define('G', Tags.Items.GLASS_PANES).define('E', osmiumIngotTag).define('C', com.tom.storagemod.Content.invCable.get()).define('R', Items.REDSTONE)
                    .unlockedBy("has_chemical_housing", has(ModItems.CHEMICAL_STORAGE_HOUSING.get())).save(mekOut);
            }

            shapeless(RecipeCategory.MISC, ModItems.CHEMICAL_DISK_1K.get()).requires(ModItems.CHEMICAL_STORAGE_HOUSING.get()).requires(ModItems.PART_1K.get()).unlockedBy("has_chemical_housing", has(ModItems.CHEMICAL_STORAGE_HOUSING.get())).save(output);
            shapeless(RecipeCategory.MISC, ModItems.CHEMICAL_DISK_4K.get()).requires(ModItems.CHEMICAL_STORAGE_HOUSING.get()).requires(ModItems.PART_4K.get()).unlockedBy("has_chemical_housing", has(ModItems.CHEMICAL_STORAGE_HOUSING.get())).save(output);
            shapeless(RecipeCategory.MISC, ModItems.CHEMICAL_DISK_16K.get()).requires(ModItems.CHEMICAL_STORAGE_HOUSING.get()).requires(ModItems.PART_16K.get()).unlockedBy("has_chemical_housing", has(ModItems.CHEMICAL_STORAGE_HOUSING.get())).save(output);
            shapeless(RecipeCategory.MISC, ModItems.CHEMICAL_DISK_64K.get()).requires(ModItems.CHEMICAL_STORAGE_HOUSING.get()).requires(ModItems.PART_64K.get()).unlockedBy("has_chemical_housing", has(ModItems.CHEMICAL_STORAGE_HOUSING.get())).save(output);
            shapeless(RecipeCategory.MISC, ModItems.CHEMICAL_DISK_256K.get()).requires(ModItems.CHEMICAL_STORAGE_HOUSING.get()).requires(ModItems.PART_256K.get()).unlockedBy("has_chemical_housing", has(ModItems.CHEMICAL_STORAGE_HOUSING.get())).save(output);
            shapeless(RecipeCategory.MISC, ModItems.CHEMICAL_DISK_1024K.get()).requires(ModItems.CHEMICAL_STORAGE_HOUSING.get()).requires(ModItems.PART_1024K.get()).unlockedBy("has_chemical_housing", has(ModItems.CHEMICAL_STORAGE_HOUSING.get())).save(output);

            shapeless(RecipeCategory.MISC, ModItems.PART_1K.get()).requires(ModItems.CHEMICAL_DISK_1K.get()).unlockedBy("has_chem_1k", has(ModItems.CHEMICAL_DISK_1K.get())).save(output, "disassemble_1k_chemical_storage_disk");
            shapeless(RecipeCategory.MISC, ModItems.PART_4K.get()).requires(ModItems.CHEMICAL_DISK_4K.get()).unlockedBy("has_chem_4k", has(ModItems.CHEMICAL_DISK_4K.get())).save(output, "disassemble_4k_chemical_storage_disk");
            shapeless(RecipeCategory.MISC, ModItems.PART_16K.get()).requires(ModItems.CHEMICAL_DISK_16K.get()).unlockedBy("has_chem_16k", has(ModItems.CHEMICAL_DISK_16K.get())).save(output, "disassemble_16k_chemical_storage_disk");
            shapeless(RecipeCategory.MISC, ModItems.PART_64K.get()).requires(ModItems.CHEMICAL_DISK_64K.get()).unlockedBy("has_chem_64k", has(ModItems.CHEMICAL_DISK_64K.get())).save(output, "disassemble_64k_chemical_storage_disk");
            shapeless(RecipeCategory.MISC, ModItems.PART_256K.get()).requires(ModItems.CHEMICAL_DISK_256K.get()).unlockedBy("has_chem_256k", has(ModItems.CHEMICAL_DISK_256K.get())).save(output, "disassemble_256k_chemical_storage_disk");
            shapeless(RecipeCategory.MISC, ModItems.PART_1024K.get()).requires(ModItems.CHEMICAL_DISK_1024K.get()).unlockedBy("has_chem_1024k", has(ModItems.CHEMICAL_DISK_1024K.get())).save(output, "disassemble_1024k_chemical_storage_disk");

            shaped(RecipeCategory.MISC, ModItems.FLUID_STORAGE_HOUSING.get())
            .pattern("GRG")
            .pattern("R R")
            .pattern("CCC")
            .define('G', Items.GLASS)
            .define('R', Items.REDSTONE)
            .define('C', Items.COPPER_INGOT)
            .unlockedBy("has_copper", has(Items.COPPER_INGOT))
            .save(output);

            // Fluid Inventory Hopper
            shaped(RecipeCategory.MISC, ModBlocks.FLUID_HOPPER.get())
                .pattern("CHC")
                .pattern("CBC")
                .pattern(" R ")
                .define('C', Items.COPPER_INGOT)
                .define('H', com.tom.storagemod.Content.basicInvHopper.get())
                .define('B', Items.BUCKET)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_fluid_housing", has(ModItems.FLUID_STORAGE_HOUSING.get()))
                .save(output);

            // Advanced Inventory Hopper
            shaped(RecipeCategory.MISC, ModBlocks.ADVANCED_HOPPER.get())
                .pattern("IHI")
                .pattern("SCS")
                .pattern(" R ")
                .define('I', Items.IRON_INGOT)
                .define('H', com.tom.storagemod.Content.basicInvHopper.get())
                .define('S', ModItems.SILICON.get())
                .define('C', Tags.Items.CHESTS_WOODEN)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_silicon", has(ModItems.SILICON.get()))
                .save(output);

            shaped(RecipeCategory.MISC, ModBlocks.STOCK_KEEPER.get())
            	.pattern("ICI")
            	.pattern("SWS")
            	.pattern("IRI")
            	.define('I', Items.IRON_INGOT)
            	.define('C', Items.CRAFTING_TABLE)
            	.define('S', ModItems.SILICON.get())
            	.define('W', ModItems.PART_1K.get())
            	.define('R', Items.REDSTONE)
            	.unlockedBy("has_silicon", has(ModItems.SILICON.get()))
            	.save(output);

            shapeless(RecipeCategory.MISC, ModItems.FLUID_DISK_1K.get())
            .requires(ModItems.FLUID_STORAGE_HOUSING.get())
            .requires(ModItems.PART_1K.get())
            .unlockedBy("has_fluid_housing", has(ModItems.FLUID_STORAGE_HOUSING.get()))
            .save(output);

        shapeless(RecipeCategory.MISC, ModItems.FLUID_DISK_4K.get())
            .requires(ModItems.FLUID_STORAGE_HOUSING.get())
            .requires(ModItems.PART_4K.get())
            .unlockedBy("has_fluid_housing", has(ModItems.FLUID_STORAGE_HOUSING.get()))
            .save(output);

        shapeless(RecipeCategory.MISC, ModItems.FLUID_DISK_16K.get())
            .requires(ModItems.FLUID_STORAGE_HOUSING.get())
            .requires(ModItems.PART_16K.get())
            .unlockedBy("has_fluid_housing", has(ModItems.FLUID_STORAGE_HOUSING.get()))
            .save(output);

        shapeless(RecipeCategory.MISC, ModItems.FLUID_DISK_64K.get())
            .requires(ModItems.FLUID_STORAGE_HOUSING.get())
            .requires(ModItems.PART_64K.get())
            .unlockedBy("has_fluid_housing", has(ModItems.FLUID_STORAGE_HOUSING.get()))
            .save(output);

        shapeless(RecipeCategory.MISC, ModItems.FLUID_DISK_256K.get())
            .requires(ModItems.FLUID_STORAGE_HOUSING.get())
            .requires(ModItems.PART_256K.get())
            .unlockedBy("has_fluid_housing", has(ModItems.FLUID_STORAGE_HOUSING.get()))
            .save(output);

        shapeless(RecipeCategory.MISC, ModItems.FLUID_DISK_1024K.get())
            .requires(ModItems.FLUID_STORAGE_HOUSING.get())
            .requires(ModItems.PART_1024K.get())
            .unlockedBy("has_fluid_housing", has(ModItems.FLUID_STORAGE_HOUSING.get()))
            .save(output);

        // Fluid Storage Disk Disassembly (returns Storage Part + leaves Fluid Storage Housing in grid)
        shapeless(RecipeCategory.MISC, ModItems.PART_1K.get())
            .requires(ModItems.FLUID_DISK_1K.get())
            .unlockedBy("has_fluid_disk_1k", has(ModItems.FLUID_DISK_1K.get()))
            .save(output, "disassemble_1k_fluid_storage_disk");

        shapeless(RecipeCategory.MISC, ModItems.PART_4K.get())
            .requires(ModItems.FLUID_DISK_4K.get())
            .unlockedBy("has_fluid_disk_4k", has(ModItems.FLUID_DISK_4K.get()))
            .save(output, "disassemble_4k_fluid_storage_disk");

        shapeless(RecipeCategory.MISC, ModItems.PART_16K.get())
            .requires(ModItems.FLUID_DISK_16K.get())
            .unlockedBy("has_fluid_disk_16k", has(ModItems.FLUID_DISK_16K.get()))
            .save(output, "disassemble_16k_fluid_storage_disk");

        shapeless(RecipeCategory.MISC, ModItems.PART_64K.get())
            .requires(ModItems.FLUID_DISK_64K.get())
            .unlockedBy("has_fluid_disk_64k", has(ModItems.FLUID_DISK_64K.get()))
            .save(output, "disassemble_64k_fluid_storage_disk");

        shapeless(RecipeCategory.MISC, ModItems.PART_256K.get())
            .requires(ModItems.FLUID_DISK_256K.get())
            .unlockedBy("has_fluid_disk_256k", has(ModItems.FLUID_DISK_256K.get()))
            .save(output, "disassemble_256k_fluid_storage_disk");

        shapeless(RecipeCategory.MISC, ModItems.PART_1024K.get())
            .requires(ModItems.FLUID_DISK_1024K.get())
            .unlockedBy("has_fluid_disk_1024k", has(ModItems.FLUID_DISK_1024K.get()))
            .save(output, "disassemble_1024k_fluid_storage_disk");

        // Fluid Storage Terminal Block

        // Fluid Inventory Connector
        shaped(RecipeCategory.MISC, ModBlocks.FLUID_CONNECTOR.get())
            .pattern("PCP")
            .pattern("CBC")
            .pattern("PRP")
            .define('P', ItemTags.PLANKS)
            .define('C', Items.COPPER_INGOT)
            .define('B', Items.BUCKET)
            .define('R', Items.REDSTONE)
            .unlockedBy("has_fluid_housing", has(ModItems.FLUID_STORAGE_HOUSING.get()))
            .save(output);
        
        // Processing Hopper
        shaped(RecipeCategory.MISC, ModBlocks.PROCESSING_HOPPER.get())
            .pattern(" C ")
            .pattern("PHP")
            .pattern(" R ")
            .define('C', com.tom.storagemod.Content.invCableConnector.get())
            .define('P', ItemTags.PLANKS)
            .define('H', Items.HOPPER)
            .define('R', Items.COMPARATOR)
            .unlockedBy("has_hopper", has(Items.HOPPER))
            .save(output);

        // Fluid Inventory Cable Connector
        shaped(RecipeCategory.MISC, ModBlocks.FLUID_CABLE_CONNECTOR.get())
            .pattern(" C ")
            .pattern("PBP")
            .pattern(" R ")
            .define('C', com.tom.storagemod.Content.invCable.get())
            .define('P', ItemTags.PLANKS)
            .define('B', Items.BUCKET)
            .define('R', Items.REDSTONE)
            .unlockedBy("has_fluid_housing", has(ModItems.FLUID_STORAGE_HOUSING.get()))
            .save(output);

        shaped(RecipeCategory.MISC, ModBlocks.CHUNK_LOADER.get())
        .pattern(" E ")
        .pattern(" W ")
        .pattern("ORO")
        .define('E', Items.ENDER_PEARL)
        .define('W', ModBlocks.WIRELESS_CONNECTOR.get())
        .define('O', Items.OBSIDIAN)
        .define('R', Items.REDSTONE)
        .unlockedBy("has_wireless_connector", has(ModBlocks.WIRELESS_CONNECTOR.get()))
        .save(output);

        shaped(RecipeCategory.MISC, ModBlocks.WIRELESS_CONNECTOR.get())
        .pattern("IEI")
        .pattern("SWS")
        .pattern("IRI")
        .define('I', Items.IRON_INGOT)
        .define('E', Items.ENDER_PEARL)
        .define('S', ModItems.SILICON.get())
        .define('W', ModItems.PART_16K.get())
        .define('R', Items.REDSTONE)
        .unlockedBy("has_silicon", has(ModItems.SILICON.get()))
        .save(output);

        shaped(RecipeCategory.MISC, ModBlocks.ITEM_SIGN.get())
        .pattern("GGG")
        .pattern("ISI")
        .pattern("IRI")
        .define('G', Items.GLASS_PANE)
        .define('I', Items.IRON_INGOT)
        .define('S', ModItems.SILICON.get())
        .define('R', Items.REDSTONE)
        .unlockedBy("has_silicon", has(ModItems.SILICON.get()))
        .save(output);

        shaped(RecipeCategory.MISC, ModBlocks.FLUID_LEVEL_EMITTER.get())
        .pattern(" C ")
        .pattern("CSC")
        .pattern(" T ")
        .define('C', Items.COPPER_INGOT)
        .define('S', ModItems.SILICON.get())
        .define('T', Items.REDSTONE_TORCH)
        .unlockedBy("has_silicon", has(ModItems.SILICON.get()))
        .save(output);

        shaped(RecipeCategory.MISC, ModBlocks.FLUID_SIGN.get())
        .pattern("GGG")
        .pattern("CSC")
        .pattern("CRC")
        .define('G', Items.GLASS_PANE)
        .define('C', Items.COPPER_INGOT)
        .define('S', ModItems.SILICON.get())
        .define('R', Items.REDSTONE)
        .unlockedBy("has_silicon", has(ModItems.SILICON.get()))
        .save(output);

        shaped(RecipeCategory.MISC, ModItems.PUNCH_CARD.get(), 4)
        .pattern("PPP")
        .pattern("PRP")
        .pattern("PPP")
        .define('P', Items.PAPER)
        .define('R', Items.REDSTONE)
        .unlockedBy("has_redstone", has(Items.REDSTONE))
        .save(output);

        shaped(RecipeCategory.MISC, ModItems.OVERCLOCK_UPGRADE.get())
        .pattern("GRG")
        .pattern("ISI")
        .pattern("GRG")
        .define('G', Items.GOLD_INGOT)
        .define('R', Items.REDSTONE)
        .define('I', Items.IRON_INGOT)
        .define('S', ModItems.SILICON.get())
        .unlockedBy("has_silicon", has(ModItems.SILICON.get()))
        .save(output);

        shaped(RecipeCategory.MISC, ModItems.PARALLEL_UPGRADE.get())
        .pattern("SDS")
        .pattern("DPD")
        .pattern("SRS")
        .define('S', ModItems.SILICON.get())
        .define('D', Items.DIAMOND)
        .define('P', ModItems.OVERCLOCK_UPGRADE.get())
        .define('R', Items.REDSTONE_BLOCK)
        .unlockedBy("has_overclock_upgrade", has(ModItems.OVERCLOCK_UPGRADE.get()))
        .save(output);

        shaped(RecipeCategory.MISC, ModItems.PROGRAMMER.get())
        .pattern("IGI")
        .pattern("RSR")
        .pattern("ICI")
        .define('I', Items.IRON_INGOT)
        .define('G', Items.GLASS_PANE)
        .define('R', Items.REDSTONE)
        .define('S', ModItems.SILICON.get())
        .define('C', ModItems.PUNCH_CARD.get())
        .unlockedBy("has_punch_card", has(ModItems.PUNCH_CARD.get()))
        .save(output);

        shaped(RecipeCategory.MISC, ModBlocks.XP_STORAGE_UNIT.get())
            .pattern("IEI")
            .pattern("GBG")
            .pattern("IQI")
            .define('I', Items.IRON_INGOT)
            .define('E', Items.EMERALD)
            .define('G', Tags.Items.GLASS_BLOCKS)
            .define('B', Items.EXPERIENCE_BOTTLE)
            .define('Q', Items.QUARTZ)
            .unlockedBy("has_experience_bottle", has(Items.EXPERIENCE_BOTTLE))
            .save(output);

        shaped(RecipeCategory.MISC, ModBlocks.PROCESSOR.get())
        .pattern("ICI")
        .pattern("SPS")
        .pattern("IRI")
        .define('I', Items.IRON_INGOT)
        .define('C', ModItems.PUNCH_CARD.get())
        .define('S', ModItems.SILICON.get())
        .define('P', Items.PISTON)
        .define('R', Items.REDSTONE_BLOCK)
        .unlockedBy("has_punch_card", has(ModItems.PUNCH_CARD.get()))
        .save(output);

        shaped(RecipeCategory.MISC, ModBlocks.ADVANCED_PROCESSOR.get())
        .pattern("DSD")
        .pattern("PGP")
        .pattern("DSD")
        .define('D', Items.DIAMOND)
        .define('S', ModItems.SILICON.get())
        .define('P', ModBlocks.PROCESSOR.get())
        .define('G', Items.GOLD_INGOT)
        .unlockedBy("has_processor", has(ModBlocks.PROCESSOR.get()))
        .save(output);


        
        }

        private void registerTieredPart(Item result, Item prevPart, Item catalyst) {
            shaped(RecipeCategory.MISC, result)
                .pattern("SCS").pattern("PMP").pattern("RPR")
                .define('S', ModItems.SILICON.get())
                .define('C', catalyst)
                .define('P', prevPart)
                .define('M', Items.REDSTONE_BLOCK)
                .define('R', Items.REDSTONE)
                .unlockedBy("has_prev_part", has(prevPart))
                .save(output);
        }

        private void registerDisk(Item disk, Item part) {
            shapeless(RecipeCategory.MISC, disk)
                .requires(ModItems.STORAGE_HOUSING.get())
                .requires(part)
                .unlockedBy("has_part", has(part))
                .save(output);
        }

        private void registerDiskDisassembly(Item part, Item disk, String recipeName) {
            shapeless(RecipeCategory.MISC, part)
                .requires(disk)
                .unlockedBy("has_disk", has(disk))
                .save(output, recipeName);
        }

        static class Runner extends RecipeProvider.Runner {
            public Runner(PackOutput output, CompletableFuture<HolderLookup.Provider> registries) {
                super(output, registries);
            }

            @Override
            protected RecipeProvider createRecipeProvider(HolderLookup.Provider registries, RecipeOutput output) {
                return new ModRecipeProvider(registries, output);
            }

            @Override
            public String getName() {
                return "Tom's Digital Storage Recipes";
            }
        }
    }

    static class ModModelProvider extends ModelProvider {
        public ModModelProvider(PackOutput output) {
            super(output, TomsDigitalStorageAddon.MOD_ID);
        }

        @Override
        protected void registerModels(BlockModelGenerators blockModels, ItemModelGenerators itemModels) {
            itemModels.generateFlatItem(ModItems.SILICON.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.STORAGE_HOUSING.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.PART_1K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.PART_4K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.PART_16K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.PART_64K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.PART_256K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.PART_1024K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_1K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_4K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_16K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_64K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_256K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_1024K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_CREATIVE.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.PORTABLE_TERMINAL.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.AUTO_PICKUP_UPGRADE.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.FLUID_STORAGE_HOUSING.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.FLUID_DISK_1K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.FLUID_DISK_4K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.FLUID_DISK_16K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.FLUID_DISK_64K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.FLUID_DISK_256K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.FLUID_DISK_1024K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.CREATIVE_FLUID_DISK.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.CHEMICAL_STORAGE_HOUSING.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.CHEMICAL_DISK_1K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.CHEMICAL_DISK_4K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.CHEMICAL_DISK_16K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.CHEMICAL_DISK_64K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.CHEMICAL_DISK_256K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.CHEMICAL_DISK_1024K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.CREATIVE_CHEMICAL_DISK.get(), ModelTemplates.FLAT_ITEM);
            if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                blockModels.createTrivialCube(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CONNECTOR.get());
                Identifier chemHopperModel = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/chemical_inventory_hopper");
                blockModels.blockStateOutput.accept(
                    BlockModelGenerators.createSimpleBlock(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_HOPPER.get(), BlockModelGenerators.plainVariant(chemHopperModel))
                        .with(BlockModelGenerators.ROTATION_FACING)
                );
                itemModels.itemModelOutput.accept(
                    com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_HOPPER_ITEM.get(),
                    net.minecraft.client.data.models.model.ItemModelUtils.plainModel(chemHopperModel)
                );
                Identifier chemSignModel = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/chemical_sign");
                blockModels.blockStateOutput.accept(net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(
                    com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_SIGN.get(), BlockModelGenerators.plainVariant(chemSignModel)).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING));
                itemModels.itemModelOutput.accept(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_SIGN_ITEM.get(),
                    net.minecraft.client.data.models.model.ItemModelUtils.plainModel(chemSignModel));
                var cBase = Identifier.fromNamespaceAndPath("toms_storage", "block/cable_base");
                var cClosed = Identifier.fromNamespaceAndPath("toms_storage", "block/cable_closed");
                var cOpen = Identifier.fromNamespaceAndPath("toms_storage", "block/cable_open");
                var ccBase = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/chemical_cable_connector/base");
                var ccExt = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/chemical_cable_connector/ext");
                var rX90 = net.minecraft.client.renderer.block.dispatch.VariantMutator.X_ROT.withValue(com.mojang.math.Quadrant.R90);
                var rX270 = net.minecraft.client.renderer.block.dispatch.VariantMutator.X_ROT.withValue(com.mojang.math.Quadrant.R270);
                var rY90 = net.minecraft.client.renderer.block.dispatch.VariantMutator.Y_ROT.withValue(com.mojang.math.Quadrant.R90);
                var rY180 = net.minecraft.client.renderer.block.dispatch.VariantMutator.Y_ROT.withValue(com.mojang.math.Quadrant.R180);
                var rY270 = net.minecraft.client.renderer.block.dispatch.VariantMutator.Y_ROT.withValue(com.mojang.math.Quadrant.R270);
                var uvl = net.minecraft.client.renderer.block.dispatch.VariantMutator.UV_LOCK.withValue(true);
                var ccBlock = com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CABLE_CONNECTOR.get();
                blockModels.blockStateOutput.accept(net.minecraft.client.data.models.blockstates.MultiPartGenerator.multiPart(ccBlock)
                    .with(BlockModelGenerators.plainVariant(cBase))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.DOWN, false), BlockModelGenerators.plainVariant(cClosed).with(rX90).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.DOWN, true), BlockModelGenerators.plainVariant(cOpen).with(rX90).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.UP, false), BlockModelGenerators.plainVariant(cClosed).with(rX270).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.UP, true), BlockModelGenerators.plainVariant(cOpen).with(rX270).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.NORTH, false), BlockModelGenerators.plainVariant(cClosed).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.NORTH, true), BlockModelGenerators.plainVariant(cOpen).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.SOUTH, false), BlockModelGenerators.plainVariant(cClosed).with(rY180).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.SOUTH, true), BlockModelGenerators.plainVariant(cOpen).with(rY180).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.WEST, false), BlockModelGenerators.plainVariant(cClosed).with(rY270).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.WEST, true), BlockModelGenerators.plainVariant(cOpen).with(rY270).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.EAST, false), BlockModelGenerators.plainVariant(cClosed).with(rY90).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.EAST, true), BlockModelGenerators.plainVariant(cOpen).with(rY90).with(uvl))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.DOWN), BlockModelGenerators.plainVariant(ccBase).with(rX90))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.DOWN).term(FluidCableConnectorBlock.DOWN, true), BlockModelGenerators.plainVariant(ccExt).with(rX90))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.UP), BlockModelGenerators.plainVariant(ccBase).with(rX270))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.UP).term(FluidCableConnectorBlock.UP, true), BlockModelGenerators.plainVariant(ccExt).with(rX270))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.NORTH), BlockModelGenerators.plainVariant(ccBase))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.NORTH).term(FluidCableConnectorBlock.NORTH, true), BlockModelGenerators.plainVariant(ccExt))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.SOUTH), BlockModelGenerators.plainVariant(ccBase).with(rY180))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.SOUTH).term(FluidCableConnectorBlock.SOUTH, true), BlockModelGenerators.plainVariant(ccExt).with(rY180))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.WEST), BlockModelGenerators.plainVariant(ccBase).with(rY270))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.WEST).term(FluidCableConnectorBlock.WEST, true), BlockModelGenerators.plainVariant(ccExt).with(rY270))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.EAST), BlockModelGenerators.plainVariant(ccBase).with(rY90))
                    .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.EAST).term(FluidCableConnectorBlock.EAST, true), BlockModelGenerators.plainVariant(ccExt).with(rY90)));
                itemModels.itemModelOutput.accept(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CABLE_CONNECTOR_ITEM.get(),
                    net.minecraft.client.data.models.model.ItemModelUtils.plainModel(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "item/chemical_inventory_cable_connector")));
            }
            Identifier punchCardFlatModel = ModelTemplates.FLAT_ITEM.create(
                net.minecraft.client.data.models.model.ModelLocationUtils.getModelLocation(ModItems.PUNCH_CARD.get()),
                net.minecraft.client.data.models.model.TextureMapping.layer0(ModItems.PUNCH_CARD.get()),
                itemModels.modelOutput
            );
            itemModels.itemModelOutput.accept(
                ModItems.PUNCH_CARD.get(),
                new PunchCardItemModel.Unbaked(net.minecraft.client.data.models.model.ItemModelUtils.plainModel(punchCardFlatModel))
            );
            itemModels.generateFlatItem(ModItems.OVERCLOCK_UPGRADE.get(), ModelTemplates.FLAT_ITEM);
        itemModels.generateFlatItem(ModItems.PARALLEL_UPGRADE.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.PROGRAMMER.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModFluids.LIQUID_XP_BUCKET.get(), ModelTemplates.FLAT_ITEM);

            TextureMapping xpUnitTex = new TextureMapping()
                .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(ModBlocks.XP_STORAGE_UNIT.get(), "_front"))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(ModBlocks.XP_STORAGE_UNIT.get(), "_side"))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(ModBlocks.XP_STORAGE_UNIT.get(), "_top"));
            Identifier xpUnitModel = ModelTemplates.CUBE_ORIENTABLE.create(
                ModBlocks.XP_STORAGE_UNIT.get(), xpUnitTex, blockModels.modelOutput
            );
            blockModels.blockStateOutput.accept(
                BlockModelGenerators.createSimpleBlock(ModBlocks.XP_STORAGE_UNIT.get(), BlockModelGenerators.plainVariant(xpUnitModel))
                    .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
            );
            blockModels.blockStateOutput.accept(
                BlockModelGenerators.createSimpleBlock(
                    ModFluids.LIQUID_XP_BLOCK.get(),
                    BlockModelGenerators.plainVariant(Identifier.withDefaultNamespace("block/water"))
                )
            );

            Identifier itemSignModel = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/item_sign");
            blockModels.blockStateOutput.accept(
                net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(
                    ModBlocks.ITEM_SIGN.get(),
                    BlockModelGenerators.plainVariant(itemSignModel)
                ).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
            );
            itemModels.itemModelOutput.accept(
                ModItems.ITEM_SIGN_ITEM.get(),
                net.minecraft.client.data.models.model.ItemModelUtils.plainModel(itemSignModel)
            );
            blockModels.createTrivialCube(ModBlocks.FLUID_CONNECTOR.get());
            
            TextureMapping driveTextures = new TextureMapping()
                .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(ModBlocks.DISK_DRIVE.get(), "_front"))
                .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(ModBlocks.DISK_DRIVE.get(), "_side"))
                .put(TextureSlot.TOP, TextureMapping.getBlockTexture(ModBlocks.DISK_DRIVE.get(), "_top"));

            TextureMapping managerTextures = new TextureMapping()
            	    .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(ModBlocks.DISK_MANAGER.get(), "_front"))
            	    .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(ModBlocks.DISK_MANAGER.get(), "_side"))
            	    .put(TextureSlot.TOP, TextureMapping.getBlockTexture(ModBlocks.DISK_MANAGER.get(), "_top"));

            TextureMapping wbTextures = new TextureMapping()
                    .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(ModBlocks.DISK_WORKBENCH.get(), "_front"))
                    .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(ModBlocks.DISK_WORKBENCH.get(), "_side"))
                    .put(TextureSlot.TOP, TextureMapping.getBlockTexture(ModBlocks.DISK_WORKBENCH.get(), "_top"));

            TextureMapping stockKeeperTex = new TextureMapping()
                    .put(TextureSlot.FRONT, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/stock_keeper_front")))
                    .put(TextureSlot.SIDE, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/stock_keeper_side")))
                    .put(TextureSlot.TOP, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/stock_keeper_top")));

                TextureMapping stockKeeperActiveTex = new TextureMapping()
                    .put(TextureSlot.FRONT, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/stock_keeper_front_active")))
                    .put(TextureSlot.SIDE, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/stock_keeper_side")))
                    .put(TextureSlot.TOP, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/stock_keeper_top")));

                TextureMapping wcTex = new TextureMapping()
                	     .put(TextureSlot.FRONT, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/wireless_connector_front")))
                	     .put(TextureSlot.SIDE, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/wireless_connector_side")))
                	     .put(TextureSlot.TOP, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/wireless_connector_top")));

                	 TextureMapping wcActiveTex = new TextureMapping()
                	     .put(TextureSlot.FRONT, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/wireless_connector_front_active")))
                	     .put(TextureSlot.SIDE, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/wireless_connector_side")))
                	     .put(TextureSlot.TOP, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/wireless_connector_top")));

                	 Identifier wcModel = ModelTemplates.CUBE_ORIENTABLE.create(
                	     ModBlocks.WIRELESS_CONNECTOR.get(), wcTex, blockModels.modelOutput
                	 );
                	 Identifier wcActiveModel = ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(
                	     ModBlocks.WIRELESS_CONNECTOR.get(), "_active", wcActiveTex, blockModels.modelOutput
                	 );
                	 TextureMapping processorTex = new TextureMapping()
    .put(TextureSlot.NORTH, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_front")))
    .put(TextureSlot.SOUTH, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_top")))
    .put(TextureSlot.UP, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_top_arrow")))
    .put(TextureSlot.DOWN, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_bottom_arrow")))
    .put(TextureSlot.WEST, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_side_w")))
    .put(TextureSlot.EAST, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_side_e")))
    .put(TextureSlot.PARTICLE, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_top")));

TextureMapping processorActiveTex = new TextureMapping()
    .put(TextureSlot.NORTH, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_front_active")))
    .put(TextureSlot.SOUTH, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_top")))
    .put(TextureSlot.UP, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_top_arrow")))
    .put(TextureSlot.DOWN, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_bottom_arrow")))
    .put(TextureSlot.WEST, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_side_w")))
    .put(TextureSlot.EAST, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_side_e")))
    .put(TextureSlot.PARTICLE, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processor_top")));

Identifier processorModel = ModelTemplates.CUBE.create(
    ModBlocks.PROCESSOR.get(), processorTex, blockModels.modelOutput
);
Identifier processorActiveModel = ModelTemplates.CUBE.createWithSuffix(
    ModBlocks.PROCESSOR.get(), "_active", processorActiveTex, blockModels.modelOutput
);
                			blockModels.blockStateOutput.accept(
                			    net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(ModBlocks.PROCESSOR.get())
                			        .with(net.minecraft.client.data.models.blockstates.PropertyDispatch.initial(ProcessorBlock.ACTIVE)
                			            .select(false, BlockModelGenerators.plainVariant(processorModel))
                			            .select(true, BlockModelGenerators.plainVariant(processorActiveModel)))
                			        .with(BlockModelGenerators.ROTATION_FACING)
                			);
                			itemModels.itemModelOutput.accept(
                			    ModBlocks.PROCESSOR.asItem(),
                			    net.minecraft.client.data.models.model.ItemModelUtils.plainModel(processorModel)
                			);
                        TextureMapping advProcessorTex = new TextureMapping()
                            .put(TextureSlot.NORTH, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_front")))
                            .put(TextureSlot.SOUTH, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_top")))
                            .put(TextureSlot.UP, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_top_arrow")))
                            .put(TextureSlot.DOWN, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_bottom_arrow")))
                            .put(TextureSlot.WEST, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_side_w")))
                            .put(TextureSlot.EAST, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_side_e")))
                            .put(TextureSlot.PARTICLE, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_top")));
                        TextureMapping advProcessorActiveTex = new TextureMapping()
                            .put(TextureSlot.NORTH, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_front_active")))
                            .put(TextureSlot.SOUTH, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_top")))
                            .put(TextureSlot.UP, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_top_arrow")))
                            .put(TextureSlot.DOWN, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_bottom_arrow")))
                            .put(TextureSlot.WEST, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_side_w")))
                            .put(TextureSlot.EAST, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_side_e")))
                            .put(TextureSlot.PARTICLE, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/advanced_processor_top")));
                        Identifier advProcessorModel = ModelTemplates.CUBE.create(ModBlocks.ADVANCED_PROCESSOR.get(), advProcessorTex, blockModels.modelOutput);
                        Identifier advProcessorActiveModel = ModelTemplates.CUBE.createWithSuffix(ModBlocks.ADVANCED_PROCESSOR.get(), "_active", advProcessorActiveTex, blockModels.modelOutput);
                        blockModels.blockStateOutput.accept(
                            net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(ModBlocks.ADVANCED_PROCESSOR.get())
                                .with(net.minecraft.client.data.models.blockstates.PropertyDispatch.initial(ProcessorBlock.ACTIVE)
                                    .select(false, BlockModelGenerators.plainVariant(advProcessorModel))
                                    .select(true, BlockModelGenerators.plainVariant(advProcessorActiveModel)))
                                .with(BlockModelGenerators.ROTATION_FACING)
                        );
                        itemModels.itemModelOutput.accept(ModBlocks.ADVANCED_PROCESSOR.asItem(), net.minecraft.client.data.models.model.ItemModelUtils.plainModel(advProcessorModel));                	 blockModels.blockStateOutput.accept(
                	     net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(ModBlocks.WIRELESS_CONNECTOR.get())
                	         .with(net.minecraft.client.data.models.blockstates.PropertyDispatch.initial(WirelessConnectorBlock.ACTIVE)
                	             .select(false, BlockModelGenerators.plainVariant(wcModel))
                	             .select(true, BlockModelGenerators.plainVariant(wcActiveModel)))
                	         .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
                	 );
                	 itemModels.itemModelOutput.accept(
                	     ModItems.WIRELESS_CONNECTOR_ITEM.get(),
                	     net.minecraft.client.data.models.model.ItemModelUtils.plainModel(wcModel)
                	 );

                	 Identifier clModel = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/chunk_loader");
                         Identifier clActiveModel = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/chunk_loader_active");
                         blockModels.blockStateOutput.accept(
                             net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(ModBlocks.CHUNK_LOADER.get())
                                 .with(net.minecraft.client.data.models.blockstates.PropertyDispatch.initial(ChunkLoaderBlock.ACTIVE)
                                     .select(false, BlockModelGenerators.plainVariant(clModel))
                                     .select(true, BlockModelGenerators.plainVariant(clActiveModel)))
                         );
                         itemModels.itemModelOutput.accept(
                             ModItems.CHUNK_LOADER_ITEM.get(),
                             net.minecraft.client.data.models.model.ItemModelUtils.plainModel(clModel)
                         );

                         Identifier emitterOff = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_level_emitter_on");
                     Identifier emitterOn = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_level_emitter_on");
                     blockModels.blockStateOutput.accept(
                         net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(ModBlocks.FLUID_LEVEL_EMITTER.get())
                             .with(net.minecraft.client.data.models.blockstates.PropertyDispatch.initial(FluidLevelEmitterBlock.POWERED)
                                 .select(false, BlockModelGenerators.plainVariant(emitterOff))
                                 .select(true, BlockModelGenerators.plainVariant(emitterOn)))
                             .with(net.minecraft.client.data.models.blockstates.PropertyDispatch.modify(FluidLevelEmitterBlock.FACING)
                                 .select(net.minecraft.core.Direction.DOWN,  BlockModelGenerators.NOP)
                                 .select(net.minecraft.core.Direction.UP,    BlockModelGenerators.X_ROT_180)
                                 .select(net.minecraft.core.Direction.NORTH, BlockModelGenerators.X_ROT_90.then(BlockModelGenerators.Y_ROT_180))
                                 .select(net.minecraft.core.Direction.SOUTH, BlockModelGenerators.X_ROT_90)
                                 .select(net.minecraft.core.Direction.EAST,  BlockModelGenerators.Y_ROT_270.then(BlockModelGenerators.X_ROT_90))
                                 .select(net.minecraft.core.Direction.WEST,  BlockModelGenerators.Y_ROT_90.then(BlockModelGenerators.X_ROT_90)))
                     );
                     Identifier fluidSignModel = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_sign");
                	 blockModels.blockStateOutput.accept(
                	     net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(
                	         ModBlocks.FLUID_SIGN.get(),
                	         BlockModelGenerators.plainVariant(fluidSignModel)
                	     ).with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
                	 );
                	 itemModels.itemModelOutput.accept(
                	     ModItems.FLUID_LEVEL_EMITTER_ITEM.get(),
                         net.minecraft.client.data.models.model.ItemModelUtils.plainModel(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_level_emitter_on"))
                     );
                     itemModels.itemModelOutput.accept(
                         ModItems.FLUID_SIGN_ITEM.get(),
                	     net.minecraft.client.data.models.model.ItemModelUtils.plainModel(fluidSignModel)
                	 );

                	 Identifier stockKeeperModel = ModelTemplates.CUBE_ORIENTABLE.create(
                             ModBlocks.STOCK_KEEPER.get(), stockKeeperTex, blockModels.modelOutput
                         );
                         Identifier stockKeeperActiveModel = ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(
                             ModBlocks.STOCK_KEEPER.get(), "_active", stockKeeperActiveTex, blockModels.modelOutput
                         );
                         blockModels.blockStateOutput.accept(
                             net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(ModBlocks.STOCK_KEEPER.get())
                                 .with(net.minecraft.client.data.models.blockstates.PropertyDispatch.initial(StockKeeperBlock.ACTIVE)
                                     .select(false, BlockModelGenerators.plainVariant(stockKeeperModel))
                                     .select(true, BlockModelGenerators.plainVariant(stockKeeperActiveModel)))
                                 .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
                         );
                         itemModels.itemModelOutput.accept(
                             ModItems.STOCK_KEEPER_ITEM.get(),
                             net.minecraft.client.data.models.model.ItemModelUtils.plainModel(stockKeeperModel)
                         );
                
            	Identifier wbModel = ModelTemplates.CUBE_ORIENTABLE.create(
                    ModBlocks.DISK_WORKBENCH.get(), wbTextures, blockModels.modelOutput
                );
                blockModels.blockStateOutput.accept(
                    BlockModelGenerators.createSimpleBlock(ModBlocks.DISK_WORKBENCH.get(), BlockModelGenerators.plainVariant(wbModel))
                        .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
                );

                TextureMapping managerActiveTextures = new TextureMapping()
                    .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(ModBlocks.DISK_MANAGER.get(), "_front_active"))
                    .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(ModBlocks.DISK_MANAGER.get(), "_side"))
                    .put(TextureSlot.TOP, TextureMapping.getBlockTexture(ModBlocks.DISK_MANAGER.get(), "_top"));
                TextureMapping managerErrorTextures = new TextureMapping()
                    .put(TextureSlot.FRONT, TextureMapping.getBlockTexture(ModBlocks.DISK_MANAGER.get(), "_front_error"))
                    .put(TextureSlot.SIDE, TextureMapping.getBlockTexture(ModBlocks.DISK_MANAGER.get(), "_side"))
                    .put(TextureSlot.TOP, TextureMapping.getBlockTexture(ModBlocks.DISK_MANAGER.get(), "_top"));
                Identifier managerModel = ModelTemplates.CUBE_ORIENTABLE.create(ModBlocks.DISK_MANAGER.get(), managerTextures, blockModels.modelOutput);
                Identifier managerActiveModel = ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(ModBlocks.DISK_MANAGER.get(), "_active", managerActiveTextures, blockModels.modelOutput);
                Identifier managerErrorModel = ModelTemplates.CUBE_ORIENTABLE.createWithSuffix(ModBlocks.DISK_MANAGER.get(), "_error", managerErrorTextures, blockModels.modelOutput);
                blockModels.blockStateOutput.accept(
                    net.minecraft.client.data.models.blockstates.MultiVariantGenerator.dispatch(ModBlocks.DISK_MANAGER.get())
                        .with(net.minecraft.client.data.models.blockstates.PropertyDispatch.initial(DiskManagerBlock.STATUS)
                            .select(DiskManagerBlock.Status.IDLE, BlockModelGenerators.plainVariant(managerModel))
                            .select(DiskManagerBlock.Status.ACTIVE, BlockModelGenerators.plainVariant(managerActiveModel))
                            .select(DiskManagerBlock.Status.ERROR, BlockModelGenerators.plainVariant(managerErrorModel)))
                        .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
                );
                Identifier cableBase = Identifier.fromNamespaceAndPath("toms_storage", "block/cable_base");
                Identifier cableClosed = Identifier.fromNamespaceAndPath("toms_storage", "block/cable_closed");
                Identifier cableOpen = Identifier.fromNamespaceAndPath("toms_storage", "block/cable_open");
                Identifier connBase = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_cable_connector/base");
                Identifier connExt = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_cable_connector/ext");

                var rotX90 = net.minecraft.client.renderer.block.dispatch.VariantMutator.X_ROT.withValue(com.mojang.math.Quadrant.R90);
                var rotX270 = net.minecraft.client.renderer.block.dispatch.VariantMutator.X_ROT.withValue(com.mojang.math.Quadrant.R270);
                var rotY90 = net.minecraft.client.renderer.block.dispatch.VariantMutator.Y_ROT.withValue(com.mojang.math.Quadrant.R90);
                var rotY180 = net.minecraft.client.renderer.block.dispatch.VariantMutator.Y_ROT.withValue(com.mojang.math.Quadrant.R180);
                var rotY270 = net.minecraft.client.renderer.block.dispatch.VariantMutator.Y_ROT.withValue(com.mojang.math.Quadrant.R270);
                var uvLock = net.minecraft.client.renderer.block.dispatch.VariantMutator.UV_LOCK.withValue(true);

                blockModels.blockStateOutput.accept(
                    net.minecraft.client.data.models.blockstates.MultiPartGenerator.multiPart(ModBlocks.FLUID_CABLE_CONNECTOR.get())
                        .with(BlockModelGenerators.plainVariant(cableBase))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.DOWN, false), BlockModelGenerators.plainVariant(cableClosed).with(rotX90).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.DOWN, true),  BlockModelGenerators.plainVariant(cableOpen).with(rotX90).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.UP, false),   BlockModelGenerators.plainVariant(cableClosed).with(rotX270).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.UP, true),    BlockModelGenerators.plainVariant(cableOpen).with(rotX270).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.NORTH, false),BlockModelGenerators.plainVariant(cableClosed).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.NORTH, true), BlockModelGenerators.plainVariant(cableOpen).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.SOUTH, false),BlockModelGenerators.plainVariant(cableClosed).with(rotY180).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.SOUTH, true), BlockModelGenerators.plainVariant(cableOpen).with(rotY180).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.WEST, false), BlockModelGenerators.plainVariant(cableClosed).with(rotY270).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.WEST, true),  BlockModelGenerators.plainVariant(cableOpen).with(rotY270).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.EAST, false), BlockModelGenerators.plainVariant(cableClosed).with(rotY90).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.EAST, true),  BlockModelGenerators.plainVariant(cableOpen).with(rotY90).with(uvLock))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.DOWN),  BlockModelGenerators.plainVariant(connBase).with(rotX90))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.DOWN).term(FluidCableConnectorBlock.DOWN, true),  BlockModelGenerators.plainVariant(connExt).with(rotX90))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.UP),    BlockModelGenerators.plainVariant(connBase).with(rotX270))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.UP).term(FluidCableConnectorBlock.UP, true),      BlockModelGenerators.plainVariant(connExt).with(rotX270))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.NORTH), BlockModelGenerators.plainVariant(connBase))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.NORTH).term(FluidCableConnectorBlock.NORTH, true),BlockModelGenerators.plainVariant(connExt))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.SOUTH), BlockModelGenerators.plainVariant(connBase).with(rotY180))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.SOUTH).term(FluidCableConnectorBlock.SOUTH, true),BlockModelGenerators.plainVariant(connExt).with(rotY180))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.WEST),  BlockModelGenerators.plainVariant(connBase).with(rotY270))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.WEST).term(FluidCableConnectorBlock.WEST, true),  BlockModelGenerators.plainVariant(connExt).with(rotY270))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.EAST),  BlockModelGenerators.plainVariant(connBase).with(rotY90))
                        .with(BlockModelGenerators.condition().term(FluidCableConnectorBlock.FACING, Direction.EAST).term(FluidCableConnectorBlock.EAST, true),  BlockModelGenerators.plainVariant(connExt).with(rotY90))
                );
                itemModels.itemModelOutput.accept(
                    ModItems.FLUID_CABLE_CONNECTOR_ITEM.get(),
                    net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "item/fluid_inventory_cable_connector")
                    )
                );
                Identifier procHopperModel = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/processing_hopper");
        blockModels.blockStateOutput.accept(
            BlockModelGenerators.createSimpleBlock(ModBlocks.PROCESSING_HOPPER.get(), BlockModelGenerators.plainVariant(procHopperModel))
                .with(BlockModelGenerators.ROTATION_FACING)
        );
        itemModels.itemModelOutput.accept(
            ModItems.PROCESSING_HOPPER_ITEM.get(),
            net.minecraft.client.data.models.model.ItemModelUtils.plainModel(procHopperModel)
        );
                itemModels.itemModelOutput.accept(
                    ModItems.PROCESSING_HOPPER_ITEM.get(),
                    net.minecraft.client.data.models.model.ItemModelUtils.plainModel(
                        Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "item/processing_hopper")
                    )
                );

            TextureMapping fluidTermTextures = new TextureMapping()
                    .put(TextureSlot.FRONT, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_terminal_front")))
                    .put(TextureSlot.SIDE, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_terminal_side")))
                    .put(TextureSlot.TOP, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_terminal_side")));

            Identifier driveModel = ModelTemplates.CUBE_ORIENTABLE.create(
                    ModBlocks.DISK_DRIVE.get(), driveTextures, blockModels.modelOutput
                );
                blockModels.blockStateOutput.accept(
                    BlockModelGenerators.createSimpleBlock(ModBlocks.DISK_DRIVE.get(), BlockModelGenerators.plainVariant(driveModel))
                        .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
                );
                TextureMapping fluidHopperTextures = new TextureMapping()
                        .put(TextureSlot.FRONT, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_hopper_front")))
                        .put(TextureSlot.SIDE, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_hopper_side")))
                        .put(TextureSlot.TOP, new net.minecraft.client.resources.model.sprite.Material(Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "block/fluid_hopper_side")));

                Identifier fluidHopperModel = Identifier.fromNamespaceAndPath(
                        TomsDigitalStorageAddon.MOD_ID, "block/fluid_inventory_hopper"
                    );
                    blockModels.blockStateOutput.accept(
                        BlockModelGenerators.createSimpleBlock(ModBlocks.FLUID_HOPPER.get(), BlockModelGenerators.plainVariant(fluidHopperModel))
                            .with(BlockModelGenerators.ROTATION_FACING)
                    );
                    itemModels.itemModelOutput.accept(
                        ModItems.FLUID_HOPPER_ITEM.get(),
                        net.minecraft.client.data.models.model.ItemModelUtils.plainModel(fluidHopperModel)
                    );

                    Identifier advancedHopperModel = Identifier.fromNamespaceAndPath(
                        TomsDigitalStorageAddon.MOD_ID, "block/advanced_inventory_hopper"
                    );
                    blockModels.blockStateOutput.accept(
                        BlockModelGenerators.createSimpleBlock(ModBlocks.ADVANCED_HOPPER.get(), BlockModelGenerators.plainVariant(advancedHopperModel))
                            .with(BlockModelGenerators.ROTATION_FACING)
                    );
                    itemModels.itemModelOutput.accept(
                        ModItems.ADVANCED_HOPPER_ITEM.get(),
                        net.minecraft.client.data.models.model.ItemModelUtils.plainModel(advancedHopperModel)
                    );
            		}
            		}
            		static class ModLanguageProvider extends LanguageProvider {
            		public ModLanguageProvider(PackOutput output) {
            		super(output, TomsDigitalStorageAddon.MOD_ID, "en_us");
            		}
            		@Override
            		protected void addTranslations() {
            		addBlock(ModBlocks.DISK_DRIVE, "Disk Drive");
            		addBlock(ModBlocks.DISK_MANAGER, "Disk Manager");
                    addBlock(ModBlocks.DISK_WORKBENCH, "Disk Workbench");
                    add("gui.tomsdigitalstorage.source", "Input");
                    add("gui.tomsdigitalstorage.dest", "Output");
            		addItem(ModItems.SILICON, "Silicon");
            		addItem(ModItems.STORAGE_HOUSING, "Storage Housing");
            		addItem(ModItems.PART_1K, "1k Storage Part");
            		addItem(ModItems.PART_4K, "4k Storage Part");
            		addItem(ModItems.PART_16K, "16k Storage Part");
            		addItem(ModItems.PART_64K, "64k Storage Part");
               		addItem(ModItems.PART_256K, "256k Storage Part");
            		addItem(ModItems.PART_1024K, "1024k Storage Part");
            		addItem(ModItems.DISK_1K, "1k Storage Disk");
            		addItem(ModItems.DISK_4K, "4k Storage Disk");
            		addItem(ModItems.DISK_16K, "16k Storage Disk");
            		addItem(ModItems.DISK_64K, "64k Storage Disk");
             		addItem(ModItems.DISK_256K, "256k Storage Disk");
            		addItem(ModItems.DISK_1024K, "1024k Storage Disk");
            		add("advancement.tomsdigitalstorage.disk_1024k.title", "Gigabyte Overlord");
            		add("advancement.tomsdigitalstorage.disk_1024k.desc", "Craft an end-game 1024k Storage Disk");
            		addItem(ModItems.DISK_CREATIVE, "Creative Storage Disk");
            		add("itemGroup." + TomsDigitalStorageAddon.MOD_ID + ".digital_storage", "Tom's Digital Storage");
            		add("tooltip.tomsdigitalstorage.stored", "Stored: %s / %s");
            		add("tooltip.tomsdigitalstorage.drive_capacity", "Drive Storage");
            		add("tooltip.tomsdigitalstorage.jade.disks", "Disks: %s / %s");
            		add("tooltip.tomsdigitalstorage.jade.stored", "Stored: %s / %s (%s%%)");
            		add("advancement.tomsdigitalstorage.root.title", "Tom's Digital Storage");
            		add("advancement.tomsdigitalstorage.root.desc", "Obtain Nether Quartz to begin digitizing your storage");
            		add("advancement.tomsdigitalstorage.silicon.title", "Digital Foundation");
            		add("advancement.tomsdigitalstorage.silicon.desc", "Smelt Nether Quartz into refined Silicon");
            		add("advancement.tomsdigitalstorage.disk_1k.title", "Byte-Sized Storage");
            		add("advancement.tomsdigitalstorage.disk_1k.desc", "Craft your first 1k Storage Disk");
            		add("advancement.tomsdigitalstorage.disk_64k.title", "Megabyte Mastery");
            		add("advancement.tomsdigitalstorage.disk_64k.desc", "Craft a high-capacity 64k Storage Disk");
            		add("advancement.tomsdigitalstorage.disk_drive.title", "Drive Bay Online");
            		add("advancement.tomsdigitalstorage.disk_drive.desc", "Craft a Disk Drive to house up to 8 Storage Disks");
            		add("advancement.tomsdigitalstorage.disk_manager.title", "Data Migration");
            		add("advancement.tomsdigitalstorage.disk_manager.desc", "Craft a Disk Manager to transfer items between disks");
            		add("advancement.tomsdigitalstorage.disk_workbench.title", "Partitioned Perfection");
            		add("advancement.tomsdigitalstorage.disk_workbench.desc", "Craft a Disk Workbench to filter and partition disks");
                    add("advancement.tomsdigitalstorage.stock_keeper.title", "Automated Stock Control");
                    add("advancement.tomsdigitalstorage.stock_keeper.desc", "Craft a Stock Keeper to automatically maintain item and fluid levels across your network");
                    add("advancement.tomsdigitalstorage.wireless_connector.title", "Remote Storage Link");
                    add("advancement.tomsdigitalstorage.wireless_connector.desc", "Craft a Wireless Connector to link remote machines to your storage network");
                    add("advancement.tomsdigitalstorage.item_sign.title", "Live Inventory Monitor");
                    add("advancement.tomsdigitalstorage.item_sign.desc", "Craft an Item Sign Link to display live network stock counts in the world");
                    add("advancement.tomsdigitalstorage.fluid_disk_1k.title", "Liquid Bytes");
                    add("advancement.tomsdigitalstorage.fluid_disk_1k.desc", "Craft a 1k Fluid Storage Disk to digitize liquids");
                    add("advancement.tomsdigitalstorage.fluid_disk_64k.title", "Digital Aquifer");
                    add("advancement.tomsdigitalstorage.fluid_disk_64k.desc", "Craft a 64k Fluid Storage Disk");
                    add("advancement.tomsdigitalstorage.fluid_disk_1024k.title", "Abyssal Archive");
                    add("advancement.tomsdigitalstorage.fluid_disk_1024k.desc", "Craft a massive 1024k Fluid Storage Disk");
            		add("config.jade.plugin_tomsdigitalstorage.disk_drive", "Disk Drive Info");
            		add("config.jade.plugin_tomsdigitalstorage.disk_manager", "Disk Manager Info");
            		addItem(ModItems.PORTABLE_TERMINAL, "Portable Storage Disk Terminal");
            		add("key.tomsdigitalstorage.open_terminal", "Open Portable Disk Terminal");
            		add(ModItems.AUTO_PICKUP_UPGRADE.get(), "Auto-Pickup Upgrade");
            		add(ModItems.FLUID_STORAGE_HOUSING.get(), "Fluid Storage Housing");
            		add(ModItems.FLUID_DISK_1K.get(), "1k Fluid Storage Disk");
            		add(ModItems.FLUID_DISK_4K.get(), "4k Fluid Storage Disk");
            		add(ModItems.FLUID_DISK_16K.get(), "16k Fluid Storage Disk");
            		add(ModItems.FLUID_DISK_64K.get(), "64k Fluid Storage Disk");
            		add(ModItems.FLUID_DISK_256K.get(), "256k Fluid Storage Disk");
            		add(ModItems.FLUID_DISK_1024K.get(), "1024k Fluid Storage Disk");
            		add(ModItems.CREATIVE_FLUID_DISK.get(), "Creative Fluid Storage Disk");
                            add(ModItems.CHEMICAL_STORAGE_HOUSING.get(), "Chemical Storage Housing");
                            add(ModItems.CHEMICAL_DISK_1K.get(), "1k Chemical Storage Disk");
                            add(ModItems.CHEMICAL_DISK_4K.get(), "4k Chemical Storage Disk");
                            add(ModItems.CHEMICAL_DISK_16K.get(), "16k Chemical Storage Disk");
                            add(ModItems.CHEMICAL_DISK_64K.get(), "64k Chemical Storage Disk");
                            add(ModItems.CHEMICAL_DISK_256K.get(), "256k Chemical Storage Disk");
                            add(ModItems.CHEMICAL_DISK_1024K.get(), "1024k Chemical Storage Disk");
                            add(ModItems.CREATIVE_CHEMICAL_DISK.get(), "Creative Chemical Storage Disk");
                            add("block.tomsdigitalstorage.chemical_inventory_hopper", "Chemical Inventory Hopper");
                            add("block.tomsdigitalstorage.chemical_inventory_connector", "Chemical Inventory Connector");
                            add("block.tomsdigitalstorage.chemical_inventory_cable_connector", "Chemical Inventory Cable Connector");
                            add("block.tomsdigitalstorage.chemical_sign", "Chemical Sign Link");
                    addBlock(ModBlocks.FLUID_HOPPER, "Fluid Inventory Hopper");
                    addBlock(ModBlocks.ADVANCED_HOPPER, "Advanced Inventory Hopper");
                    addBlock(ModBlocks.PROCESSING_HOPPER, "Processing Hopper");
                    add("config.jade.plugin_tomsdigitalstorage.processing_hopper", "Processing Hopper");
                    addBlock(ModBlocks.FLUID_CONNECTOR, "Fluid Inventory Connector");
                    addBlock(ModBlocks.FLUID_CABLE_CONNECTOR, "Fluid Inventory Cable Connector");
                    addBlock(ModBlocks.STOCK_KEEPER, "Stock Keeper");
                    add("config.jade.plugin_tomsdigitalstorage.stock_keeper", "Stock Keeper");
                    add("config.jade.plugin_tomsdigitalstorage.processor", "Processor");
                    addBlock(ModBlocks.WIRELESS_CONNECTOR, "Wireless Connector");
                    addBlock(ModBlocks.CHUNK_LOADER, "Chunk Loader");
                    add("config.jade.plugin_tomsdigitalstorage.chunk_loader", "Chunk Loader");
                    add("config.jade.plugin_tomsdigitalstorage.wireless_connector", "Wireless Connector");
                    addBlock(ModBlocks.ITEM_SIGN, "Item Sign Link");
                    add("config.jade.plugin_tomsdigitalstorage.item_sign", "Item Sign Link");
                    addBlock(ModBlocks.FLUID_SIGN, "Fluid Sign Link");
                    addBlock(ModBlocks.FLUID_LEVEL_EMITTER, "Fluid Level Emitter");
                    add("config.jade.plugin_tomsdigitalstorage.fluid_sign", "Fluid Sign Link");
                    add("advancement.tomsdigitalstorage.fluid_sign.title", "Live Fluid Monitor");
                    add("advancement.tomsdigitalstorage.fluid_sign.desc", "Craft a Fluid Sign Link to display live network fluid volumes in the world");
                    addItem(ModItems.PUNCH_CARD, "Punch Card");
                    addItem(ModItems.OVERCLOCK_UPGRADE, "Overclock Upgrade");
                    addItem(ModItems.PARALLEL_UPGRADE, "Parallel Co-Processor Upgrade");
                    addItem(ModItems.PROGRAMMER, "Programmer");
                    addBlock(ModBlocks.PROCESSOR, "Processor");
                    addBlock(ModBlocks.ADVANCED_PROCESSOR, "Advanced Processor");
                    addBlock(ModBlocks.XP_STORAGE_UNIT, "XP Storage Unit");
                    addItem(ModFluids.LIQUID_XP_BUCKET, "Liquid XP Bucket");
                    add("fluid.tomsdigitalstorage.liquid_xp", "Liquid XP");
                    add("fluid_type.tomsdigitalstorage.liquid_xp", "Liquid XP");

                    }
            		}
            		static class ModBlockLootSubProvider extends BlockLootSubProvider {
            		protected ModBlockLootSubProvider(HolderLookup.Provider registries) {
            		super(Set.of(), FeatureFlags.REGISTRY.allFlags(), registries);
            		}
            		@Override
            		protected void generate() {
            		dropSelf(ModBlocks.DISK_DRIVE.get());
            		dropSelf(ModBlocks.DISK_MANAGER.get());
                    dropSelf(ModBlocks.DISK_WORKBENCH.get());
                    dropSelf(ModBlocks.FLUID_HOPPER.get());
                    dropSelf(ModBlocks.ADVANCED_HOPPER.get());
                    dropSelf(ModBlocks.PROCESSING_HOPPER.get());
            		dropSelf(ModBlocks.FLUID_CONNECTOR.get());
                           if (net.neoforged.fml.ModList.get().isLoaded("mekanism")) {
                               dropSelf(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CONNECTOR.get());
                               dropSelf(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_HOPPER.get());
                               dropSelf(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CABLE_CONNECTOR.get());
                               dropSelf(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_SIGN.get());
                           }
            		dropSelf(ModBlocks.FLUID_CABLE_CONNECTOR.get());
            		dropSelf(ModBlocks.STOCK_KEEPER.get());
            		dropSelf(ModBlocks.WIRELESS_CONNECTOR.get());
                            dropSelf(ModBlocks.CHUNK_LOADER.get());
            		dropSelf(ModBlocks.ITEM_SIGN.get());
            		dropSelf(ModBlocks.FLUID_SIGN.get());
                            dropSelf(ModBlocks.FLUID_LEVEL_EMITTER.get());
            		dropSelf(ModBlocks.PROCESSOR.get());
                           dropSelf(ModBlocks.ADVANCED_PROCESSOR.get());
            		add(ModBlocks.XP_STORAGE_UNIT.get(), block -> net.minecraft.world.level.storage.loot.LootTable.lootTable().withPool(
            		    this.applyExplosionCondition(block, net.minecraft.world.level.storage.loot.LootPool.lootPool()
            		        .setRolls(net.minecraft.world.level.storage.loot.providers.number.ConstantValue.exactly(1.0F))
            		        .add(net.minecraft.world.level.storage.loot.entries.LootItem.lootTableItem(block)
            		            .apply(net.minecraft.world.level.storage.loot.functions.CopyComponentsFunction.copyComponentsFromBlockEntity(net.minecraft.world.level.storage.loot.parameters.LootContextParams.BLOCK_ENTITY)
            		                .include(ModDataComponents.STORED_XP.get()))))));
           		}
            		@Override
            		protected Iterable<Block> getKnownBlocks() {
            		return ModBlocks.BLOCKS.getEntries().stream().map(Holder::value).filter(b -> b != ModFluids.LIQUID_XP_BLOCK.get())::iterator;
            		}
            		}
            	    static class ModBlockTagsProvider extends BlockTagsProvider {
            	        public ModBlockTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
            	            super(output, lookupProvider, TomsDigitalStorageAddon.MOD_ID);
            	        }

            	        @Override
            	        protected void addTags(HolderLookup.Provider provider) {
            	            tag(BlockTags.MINEABLE_WITH_PICKAXE)
            	            .add(ModBlocks.DISK_DRIVE.get())
            	            .add(ModBlocks.DISK_MANAGER.get())
            	            .add(ModBlocks.DISK_WORKBENCH.get())
            	            .add(ModBlocks.FLUID_HOPPER.get())
            .add(ModBlocks.ADVANCED_HOPPER.get())
            .add(ModBlocks.PROCESSING_HOPPER.get())
            	            .add(ModBlocks.FLUID_CONNECTOR.get())
                               .add(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CONNECTOR.get())
                               .add(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_HOPPER.get())
                               .add(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CABLE_CONNECTOR.get())
                               .add(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_SIGN.get())
            	            .add(ModBlocks.FLUID_CABLE_CONNECTOR.get())
            	            .add(ModBlocks.STOCK_KEEPER.get())
            	            .add(ModBlocks.WIRELESS_CONNECTOR.get())
                                .add(ModBlocks.CHUNK_LOADER.get())
            	            .add(ModBlocks.ITEM_SIGN.get())
            	            .add(ModBlocks.FLUID_SIGN.get())
                                .add(ModBlocks.FLUID_LEVEL_EMITTER.get())
            	            .add(ModBlocks.PROCESSOR.get())
                               .add(ModBlocks.ADVANCED_PROCESSOR.get())
            	            .add(ModBlocks.XP_STORAGE_UNIT.get())
            	        ;

            	        tag(BlockTags.NEEDS_STONE_TOOL)
            	            .add(ModBlocks.DISK_DRIVE.get())
            	            .add(ModBlocks.DISK_MANAGER.get())
            	            .add(ModBlocks.DISK_WORKBENCH.get())
            	            .add(ModBlocks.FLUID_HOPPER.get())
            .add(ModBlocks.ADVANCED_HOPPER.get())
            .add(ModBlocks.PROCESSING_HOPPER.get())
            	            .add(ModBlocks.FLUID_CONNECTOR.get())
                               .add(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CONNECTOR.get())
                               .add(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_HOPPER.get())
                               .add(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_CABLE_CONNECTOR.get())
                               .add(com.wizardon007.tomsdigitalstorage.mekanism.MekanismCompat.CHEMICAL_SIGN.get())
            	            .add(ModBlocks.FLUID_CABLE_CONNECTOR.get())       
            	            .add(ModBlocks.STOCK_KEEPER.get())
            	            .add(ModBlocks.WIRELESS_CONNECTOR.get())
                                .add(ModBlocks.CHUNK_LOADER.get())
            	            .add(ModBlocks.ITEM_SIGN.get())
            	            .add(ModBlocks.FLUID_SIGN.get())
                                .add(ModBlocks.FLUID_LEVEL_EMITTER.get())
            	            .add(ModBlocks.PROCESSOR.get())
                               .add(ModBlocks.ADVANCED_PROCESSOR.get())
            	            .add(ModBlocks.XP_STORAGE_UNIT.get())
           	        ;
           	        }
            	    }

            	    static class ModAdvancements implements AdvancementSubProvider {
            	        @Override
            	        public void generate(HolderLookup.Provider registries, Consumer<AdvancementHolder> saver) {
            	            AdvancementHolder root = Advancement.Builder.advancement()
            	                .display(
            	                    ModBlocks.DISK_DRIVE.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.root.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.root.desc"),
            	                    Identifier.withDefaultNamespace("gui/advancements/backgrounds/stone"),
            	                    AdvancementType.TASK,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_quartz", InventoryChangeTrigger.TriggerInstance.hasItems(Items.QUARTZ))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "root"));

            	            AdvancementHolder silicon = Advancement.Builder.advancement()
            	                .parent(root)
            	                .display(
            	                    ModItems.SILICON.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.silicon.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.silicon.desc"),
            	                    null,
            	                    AdvancementType.TASK,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_silicon", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.SILICON.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "silicon"));

            	            // Branch 1: Item Storage Disks (1k -> 64k -> 1024k)
            	            AdvancementHolder disk1k = Advancement.Builder.advancement()
            	                .parent(silicon)
            	                .display(
            	                    ModItems.DISK_1K.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_1k.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_1k.desc"),
            	                    null,
            	                    AdvancementType.TASK,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_disk_1k", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.DISK_1K.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_1k"));

            	            AdvancementHolder disk64k = Advancement.Builder.advancement()
            	                .parent(disk1k)
            	                .display(
            	                    ModItems.DISK_64K.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_64k.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_64k.desc"),
            	                    null,
            	                    AdvancementType.GOAL,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_disk_64k", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.DISK_64K.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_64k"));

            	            Advancement.Builder.advancement()
            	                .parent(disk64k)
            	                .display(
            	                    ModItems.DISK_1024K.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_1024k.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_1024k.desc"),
            	                    null,
            	                    AdvancementType.CHALLENGE,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_disk_1024k", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.DISK_1024K.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_1024k"));

            	            // Branch 2: Fluid Storage Disks (1k -> 64k -> 1024k)
            	            AdvancementHolder fluidDisk1k = Advancement.Builder.advancement()
            	                .parent(silicon)
            	                .display(
            	                    ModItems.FLUID_DISK_1K.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.fluid_disk_1k.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.fluid_disk_1k.desc"),
            	                    null,
            	                    AdvancementType.TASK,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_fluid_disk_1k", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.FLUID_DISK_1K.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "fluid_disk_1k"));

            	            AdvancementHolder fluidDisk64k = Advancement.Builder.advancement()
            	                .parent(fluidDisk1k)
            	                .display(
            	                    ModItems.FLUID_DISK_64K.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.fluid_disk_64k.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.fluid_disk_64k.desc"),
            	                    null,
            	                    AdvancementType.GOAL,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_fluid_disk_64k", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.FLUID_DISK_64K.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "fluid_disk_64k"));

            	            Advancement.Builder.advancement()
            	                .parent(fluidDisk64k)
            	                .display(
            	                    ModItems.FLUID_DISK_1024K.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.fluid_disk_1024k.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.fluid_disk_1024k.desc"),
            	                    null,
            	                    AdvancementType.CHALLENGE,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_fluid_disk_1024k", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.FLUID_DISK_1024K.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "fluid_disk_1024k"));

            	            // Branch 3: Disk Drive & Network Machinery
            	            AdvancementHolder drive = Advancement.Builder.advancement()
            	                .parent(silicon)
            	                .display(
            	                    ModBlocks.DISK_DRIVE.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_drive.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_drive.desc"),
            	                    null,
            	                    AdvancementType.GOAL,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_disk_drive", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.DISK_DRIVE.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_drive"));

            	            Advancement.Builder.advancement()
            	                .parent(drive)
            	                .display(
            	                    ModBlocks.DISK_MANAGER.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_manager.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_manager.desc"),
            	                    null,
            	                    AdvancementType.TASK,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_disk_manager", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.DISK_MANAGER.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_manager"));

            	            Advancement.Builder.advancement()
            	                .parent(drive)
            	                .display(
            	                    ModBlocks.DISK_WORKBENCH.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_workbench.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_workbench.desc"),
            	                    null,
            	                    AdvancementType.TASK,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_disk_workbench", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.DISK_WORKBENCH.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_workbench"));

            	            Advancement.Builder.advancement()
            	                .parent(drive)
            	                .display(
            	                    ModBlocks.STOCK_KEEPER.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.autocrafter.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.autocrafter.desc"),
            	                    null,
            	                    AdvancementType.TASK,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_autocrafter", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.STOCK_KEEPER.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "autocrafter"));

            	            Advancement.Builder.advancement()
            	                .parent(drive)
            	                .display(
            	                    ModBlocks.ITEM_SIGN.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.item_sign.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.item_sign.desc"),
            	                    null,
            	                    AdvancementType.TASK,
            	                    true,
            	                    true,
            	                    false
            	                		)
            	                		.addCriterion("has_item_sign", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.ITEM_SIGN.get()))
            	                		.save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "item_sign"));
            	                		AdvancementHolder wirelessConnector = Advancement.Builder.advancement()
            	                		.parent(drive)
            	                		.display(
            	                		ModBlocks.WIRELESS_CONNECTOR.get(),
            	                		Component.translatable("advancement.tomsdigitalstorage.wireless_connector.title"),
            	                		Component.translatable("advancement.tomsdigitalstorage.wireless_connector.desc"),
            	                		null,
            	                		AdvancementType.TASK,
            	                		true,
            	                		true,
            	                		false
            	                		)
            	                		.addCriterion("has_wireless_connector", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.WIRELESS_CONNECTOR.get()))
            	                		.save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "wireless_connector"));
            	                		Advancement.Builder.advancement()
            	                	    .parent(drive)
            	                	    .display(
            	                	        ModBlocks.FLUID_SIGN.get(),
            	                	        Component.translatable("advancement.tomsdigitalstorage.fluid_sign.title"),
            	                	        Component.translatable("advancement.tomsdigitalstorage.fluid_sign.desc"),
            	                	        null,
            	                	        AdvancementType.TASK,
            	                	        true,
            	                	        true,
            	                	        false
            	                	    )
            	                	    .addCriterion("has_fluid_sign", InventoryChangeTrigger.TriggerInstance.hasItems(ModBlocks.FLUID_SIGN.get()))
            	                	    .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "fluid_sign"));            	                		
            	                		}
            	                		}            	    public static class ModItemTagProvider extends ItemTagsProvider {
            	        public ModItemTagProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
            	            super(output, lookupProvider, TomsDigitalStorageAddon.MOD_ID);
            	        }

            	        @Override
            	        protected void addTags(HolderLookup.Provider provider) {
            	            tag(ItemTags.create(Identifier.fromNamespaceAndPath("curios", "back")))
            	                .add(ModItems.PORTABLE_TERMINAL.get());
            	            tag(ItemTags.create(Identifier.fromNamespaceAndPath("curios", "charm")))
            	                .add(ModItems.PORTABLE_TERMINAL.get());
            	            tag(ItemTags.create(Identifier.fromNamespaceAndPath("c", "silicon")))
            	                .add(ModItems.SILICON.get());
            	        }
            	    }

            	    public static class ModFluidTagsProvider extends FluidTagsProvider {
            	        public ModFluidTagsProvider(PackOutput output, CompletableFuture<HolderLookup.Provider> lookupProvider) {
            	            super(output, lookupProvider);
            	        }

            	        @Override
            	        protected void addTags(HolderLookup.Provider provider) {
            	            tag(Tags.Fluids.EXPERIENCE)
            	                .add(ModFluids.LIQUID_XP_SOURCE.get())
            	                .add(ModFluids.LIQUID_XP_FLOWING.get());
            	        }
            	    }

}
