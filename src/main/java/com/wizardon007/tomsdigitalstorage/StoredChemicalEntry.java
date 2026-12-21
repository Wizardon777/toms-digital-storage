package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.resources.Identifier;

public class StoredChemicalEntry {
    public static final Codec<StoredChemicalEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        Identifier.CODEC.fieldOf("chemical").forGetter(StoredChemicalEntry::getChemicalId),
        Codec.LONG.fieldOf("amount").forGetter(StoredChemicalEntry::getAmount)
    ).apply(instance, StoredChemicalEntry::new));

    private final Identifier chemicalId;
    private long amount;

    public StoredChemicalEntry(Identifier chemicalId, long amount) {
        this.chemicalId = chemicalId;
        this.amount = Math.max(0L, amount);
    }

    public Identifier getChemicalId() {
        return chemicalId;
    }

    public long getAmount() {
        return amount;
    }

    public void setAmount(long amount) {
        this.amount = Math.max(0L, amount);
    }

    public void grow(long delta) {
        this.amount = Math.max(0L, this.amount + delta);
    }

    public void shrink(long delta) {
        this.amount = Math.max(0L, this.amount - delta);
    }

    public boolean matches(Identifier otherId) {
        return this.chemicalId.equals(otherId);
    }
}
