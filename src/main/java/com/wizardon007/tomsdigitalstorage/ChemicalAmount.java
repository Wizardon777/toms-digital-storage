package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;
import net.neoforged.fml.ModList;
import org.jetbrains.annotations.Nullable;

public record ChemicalAmount(String chemicalId, long amount) {
    public static final ChemicalAmount EMPTY = new ChemicalAmount("", 0L);

    public static final Codec<ChemicalAmount> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Codec.STRING.fieldOf("chemical").forGetter(ChemicalAmount::chemicalId),
        Codec.LONG.fieldOf("amount").forGetter(ChemicalAmount::amount)
    ).apply(instance, ChemicalAmount::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, ChemicalAmount> STREAM_CODEC = StreamCodec.composite(
        ByteBufCodecs.STRING_UTF8, ChemicalAmount::chemicalId,
        ByteBufCodecs.VAR_LONG, ChemicalAmount::amount,
        ChemicalAmount::new
    );

    public boolean isEmpty() {
        return chemicalId == null || chemicalId.isEmpty() || amount <= 0L;
    }

    public ChemicalAmount copy() {
        return isEmpty() ? EMPTY : new ChemicalAmount(chemicalId, amount);
    }

    public ChemicalAmount copyWithAmount(long newAmount) {
        return (isEmpty() || newAmount <= 0L) ? EMPTY : new ChemicalAmount(chemicalId, newAmount);
    }

    public @Nullable Identifier getIdentifier() {
        return isEmpty() ? null : Identifier.tryParse(chemicalId);
    }

    public Component getDisplayName() {
        Identifier id = getIdentifier();
        if (id == null) return Component.empty();
        if (ModList.get().isLoaded("mekanism")) {
            return com.wizardon007.tomsdigitalstorage.mekanism.MekanismClientHelper.getChemicalName(id);
        }
        return Component.literal(id.getPath());
    }
}
