package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.client.renderer.item.ItemStackRenderState;
import net.minecraft.core.Direction;

public class ItemSignRenderState extends BlockEntityRenderState {
    public Direction facing = Direction.NORTH;
    public final ItemStackRenderState itemRenderState = new ItemStackRenderState();
    public boolean hasItem = false;
    public long stockCount = 0L;
    public boolean online = false;
}