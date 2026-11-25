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
import net.minecraft.world.level.block.Block;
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

import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;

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

            // Storage Disks
            registerDisk(ModItems.DISK_1K.get(), ModItems.PART_1K.get());
            registerDisk(ModItems.DISK_4K.get(), ModItems.PART_4K.get());
            registerDisk(ModItems.DISK_16K.get(), ModItems.PART_16K.get());
            registerDisk(ModItems.DISK_64K.get(), ModItems.PART_64K.get());

            // Disassemble Empty Disk -> Storage Part (+ leaves Storage Housing in crafting grid)
            registerDiskDisassembly(ModItems.PART_1K.get(), ModItems.DISK_1K.get(), "disassemble_1k_disk");
            registerDiskDisassembly(ModItems.PART_4K.get(), ModItems.DISK_4K.get(), "disassemble_4k_disk");
            registerDiskDisassembly(ModItems.PART_16K.get(), ModItems.DISK_16K.get(), "disassemble_16k_disk");
            registerDiskDisassembly(ModItems.PART_64K.get(), ModItems.DISK_64K.get(), "disassemble_64k_disk");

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
            itemModels.generateFlatItem(ModItems.DISK_1K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_4K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_16K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_64K.get(), ModelTemplates.FLAT_ITEM);
            itemModels.generateFlatItem(ModItems.DISK_CREATIVE.get(), ModelTemplates.FLAT_ITEM);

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

                Identifier wbModel = ModelTemplates.CUBE_ORIENTABLE.create(
                    ModBlocks.DISK_WORKBENCH.get(), wbTextures, blockModels.modelOutput
                );
                blockModels.blockStateOutput.accept(
                    BlockModelGenerators.createSimpleBlock(ModBlocks.DISK_WORKBENCH.get(), BlockModelGenerators.plainVariant(wbModel))
                        .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
                );

                Identifier managerModel = ModelTemplates.CUBE_ORIENTABLE.create(
            	    ModBlocks.DISK_MANAGER.get(), managerTextures, blockModels.modelOutput
            	);
            	blockModels.blockStateOutput.accept(
            	    BlockModelGenerators.createSimpleBlock(ModBlocks.DISK_MANAGER.get(), BlockModelGenerators.plainVariant(managerModel))
            	        .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
            	);

            Identifier driveModel = ModelTemplates.CUBE_ORIENTABLE.create(
                ModBlocks.DISK_DRIVE.get(), driveTextures, blockModels.modelOutput
            );
            blockModels.blockStateOutput.accept(
                BlockModelGenerators.createSimpleBlock(ModBlocks.DISK_DRIVE.get(), BlockModelGenerators.plainVariant(driveModel))
                .with(BlockModelGenerators.ROTATION_HORIZONTAL_FACING)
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
            		addItem(ModItems.DISK_1K, "1k Storage Disk");
            		addItem(ModItems.DISK_4K, "4k Storage Disk");
            		addItem(ModItems.DISK_16K, "16k Storage Disk");
            		addItem(ModItems.DISK_64K, "64k Storage Disk");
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
            		add("config.jade.plugin_tomsdigitalstorage.disk_drive", "Disk Drive Info");
            		add("config.jade.plugin_tomsdigitalstorage.disk_manager", "Disk Manager Info");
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
            		}
            		@Override
            		protected Iterable getKnownBlocks() {
            		return ModBlocks.BLOCKS.getEntries().stream().map(Holder::value)::iterator;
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
            	            .add(ModBlocks.DISK_WORKBENCH.get());

            	        tag(BlockTags.NEEDS_STONE_TOOL)
            	            .add(ModBlocks.DISK_DRIVE.get())
            	            .add(ModBlocks.DISK_MANAGER.get())
            	            .add(ModBlocks.DISK_WORKBENCH.get());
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

            	            Advancement.Builder.advancement()
            	                .parent(disk1k)
            	                .display(
            	                    ModItems.DISK_64K.get(),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_64k.title"),
            	                    Component.translatable("advancement.tomsdigitalstorage.disk_64k.desc"),
            	                    null,
            	                    AdvancementType.CHALLENGE,
            	                    true,
            	                    true,
            	                    false
            	                )
            	                .addCriterion("has_disk_64k", InventoryChangeTrigger.TriggerInstance.hasItems(ModItems.DISK_64K.get()))
            	                .save(saver, Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "disk_64k"));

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
            	        }
            	    }

}