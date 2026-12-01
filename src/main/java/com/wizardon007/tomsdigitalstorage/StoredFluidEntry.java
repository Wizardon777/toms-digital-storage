package com.wizardon007.tomsdigitalstorage;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.transfer.fluid.FluidResource;

public class StoredFluidEntry {
    public static final Codec<StoredFluidEntry> CODEC = RecordCodecBuilder.create(instance -> instance.group(
        FluidStack.CODEC.fieldOf("fluid").forGetter(e -> e.template),
        Codec.LONG.fieldOf("amount").forGetter(e -> e.amount)
    ).apply(instance, StoredFluidEntry::new));

    private final FluidStack template;
    private long amount;

    public StoredFluidEntry(FluidStack template, long amount) {
        this.template = template.copyWithAmount(1);
        this.amount = amount;
    }

    public FluidStack getTemplate() {
        return template;
    }

    public long getAmount() {
        return amount;
    }

    public void grow(long delta) {
        this.amount += delta;
    }

    public void shrink(long delta) {
        this.amount = Math.max(0L, this.amount - delta);
    }

    public boolean matches(FluidResource resource) {
        return !resource.isEmpty() && resource.matches(template);
    }

    public boolean matches(FluidStack other) {
        return !other.isEmpty() && FluidStack.isSameFluidSameComponents(template, other);
    }
}
