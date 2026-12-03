package com.wizardon007.tomsdigitalstorage;

import net.neoforged.neoforge.client.fluid.FluidTintSource;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.Fluid;
import net.neoforged.neoforge.client.extensions.common.IClientFluidTypeExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.joml.Vector4f;

public class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
        DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, TomsDigitalStorageAddon.MOD_ID);
    public static final DeferredRegister<Fluid> FLUIDS =
        DeferredRegister.create(Registries.FLUID, TomsDigitalStorageAddon.MOD_ID);

    public static final DeferredHolder<FluidType, FluidType> LIQUID_XP_TYPE = FLUID_TYPES.register("liquid_xp",
        () -> new FluidType(FluidType.Properties.create()
            .descriptionId("fluid.tomsdigitalstorage.liquid_xp")
            .lightLevel(8)
            .density(1000)
            .viscosity(1000)
            .canExtinguish(true)
            .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
            .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)
        ));

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_XP_SOURCE = FLUIDS.register("liquid_xp",
        () -> new BaseFlowingFluid.Source(liquidXpProperties()));

    public static final DeferredHolder<Fluid, BaseFlowingFluid> LIQUID_XP_FLOWING = FLUIDS.register("flowing_liquid_xp",
        () -> new BaseFlowingFluid.Flowing(liquidXpProperties()));

    public static final DeferredBlock<LiquidBlock> LIQUID_XP_BLOCK = ModBlocks.BLOCKS.registerBlock("liquid_xp",
        props -> new LiquidBlock(LIQUID_XP_SOURCE.get(), props),
        () -> BlockBehaviour.Properties.ofFullCopy(Blocks.WATER).lightLevel(_ -> 8));

    public static final DeferredItem<BucketItem> LIQUID_XP_BUCKET = ModItems.ITEMS.registerItem("liquid_xp_bucket",
        props -> new BucketItem(LIQUID_XP_SOURCE.get(), props.craftRemainder(Items.BUCKET).stacksTo(1)));

    private static BaseFlowingFluid.Properties liquidXpProperties() {
        return new BaseFlowingFluid.Properties(LIQUID_XP_TYPE, LIQUID_XP_SOURCE, LIQUID_XP_FLOWING)
            .slopeFindDistance(4)
            .levelDecreasePerBlock(1)
            .block(LIQUID_XP_BLOCK)
            .bucket(LIQUID_XP_BUCKET);
    }

    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerFluidType(new IClientFluidTypeExtensions() {
            @Override
            public void modifyFogColor(net.minecraft.client.Camera camera, float partialTick, net.minecraft.client.multiplayer.ClientLevel level, int renderDistance, float darkenWorldAmount, Vector4f fluidFogColor) {
                fluidFogColor.set(0.32f, 0.85f, 0.18f, 1.0f);
            }
        }, LIQUID_XP_TYPE.get());
    }

    public static void registerFluidModels(RegisterFluidModelsEvent event) {
        event.register(
            new FluidModel.Unbaked(
                new Material(Identifier.withDefaultNamespace("block/water_still")),
                new Material(Identifier.withDefaultNamespace("block/water_flow")),
                new Material(Identifier.withDefaultNamespace("block/water_overlay")),
                (FluidTintSource) _ -> 0xFF66FF2A
            ),
            LIQUID_XP_SOURCE,
            LIQUID_XP_FLOWING
        );
    }
}
