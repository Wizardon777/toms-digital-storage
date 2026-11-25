package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public class ModRecipes {
    public static final DeferredRegister<RecipeSerializer<?>> RECIPE_SERIALIZERS =
        DeferredRegister.create(Registries.RECIPE_SERIALIZER, TomsDigitalStorageAddon.MOD_ID);

    public static final DeferredHolder<RecipeSerializer<?>, RecipeSerializer<DiskDisassemblyRecipe>> DISK_DISASSEMBLY =
        RECIPE_SERIALIZERS.register("disk_disassembly", () -> new RecipeSerializer<>(
            MapCodec.unit(DiskDisassemblyRecipe::new),
            StreamCodec.of((buf, val) -> {}, buf -> new DiskDisassemblyRecipe())
        ));
}
