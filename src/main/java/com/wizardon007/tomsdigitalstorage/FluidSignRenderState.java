package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Direction;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

public class FluidSignRenderState extends BlockEntityRenderState {
    public Direction facing = Direction.NORTH;
    public Fluid displayFluid = Fluids.EMPTY;
    public long fluidAmountMb = 0L;
    public boolean online = false;
}