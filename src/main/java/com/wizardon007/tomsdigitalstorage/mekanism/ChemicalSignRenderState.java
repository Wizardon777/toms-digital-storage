package com.wizardon007.tomsdigitalstorage.mekanism;
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Direction;
import net.minecraft.resources.Identifier;
import org.jetbrains.annotations.Nullable;
public class ChemicalSignRenderState extends BlockEntityRenderState {
    public Direction facing = Direction.NORTH;
    public @Nullable Identifier displayChemicalId = null;
    public long chemicalAmountMb = 0L;
    public boolean online = false;
}