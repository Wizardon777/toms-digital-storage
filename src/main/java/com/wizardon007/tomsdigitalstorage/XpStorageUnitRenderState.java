package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Direction;

public class XpStorageUnitRenderState extends BlockEntityRenderState {
    public Direction facing = Direction.NORTH;
    public long storedXp = 0L;
}
