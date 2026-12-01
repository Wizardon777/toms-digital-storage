package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.item.ItemModel;
import net.minecraft.client.renderer.item.ItemModelResolver;
import net.minecraft.client.renderer.item.ItemModels;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.client.resources.model.ResolvableModel;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.ItemOwner;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4fc;

public class PunchCardItemModel implements ItemModel {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(TomsDigitalStorageAddon.MOD_ID, "punch_card");

    private final ItemModel fallback;

    public PunchCardItemModel(ItemModel fallback) {
        this.fallback = fallback;
    }

    @Override
    public void update(
        @NotNull ItemStackRenderState state,
        @NotNull ItemStack stack,
        @NotNull ItemModelResolver resolver,
        @NotNull ItemDisplayContext displayContext,
        ClientLevel level,
        ItemOwner owner,
        int seed
    ) {
        if (displayContext == ItemDisplayContext.GUI && Minecraft.getInstance().hasShiftDown()) {
            PunchCardData data = stack.get(ModDataComponents.PUNCH_CARD_DATA.get());
            if (data != null && data.isEncoded() && !data.output().isEmpty() && !data.output().is(ModItems.PUNCH_CARD.get())) {
                resolver.appendItemLayers(state, data.output(), displayContext, level, owner, seed);
                return;
            }
        }
        this.fallback.update(state, stack, resolver, displayContext, level, owner, seed);
    }

    public record Unbaked(ItemModel.Unbaked fallback) implements ItemModel.Unbaked {
        public static final MapCodec<Unbaked> MAP_CODEC = RecordCodecBuilder.mapCodec(instance ->
            instance.group(
                ItemModels.CODEC.fieldOf("fallback").forGetter(Unbaked::fallback)
            ).apply(instance, Unbaked::new)
        );

        @Override
        public @NotNull MapCodec<? extends ItemModel.Unbaked> type() {
            return MAP_CODEC;
        }

        @Override
        public @NotNull ItemModel bake(@NotNull BakingContext context, @NotNull Matrix4fc transform) {
            return new PunchCardItemModel(this.fallback.bake(context, transform));
        }

        @Override
        public void resolveDependencies(@NotNull ResolvableModel.Resolver resolver) {
            this.fallback.resolveDependencies(resolver);
        }
    }
}
