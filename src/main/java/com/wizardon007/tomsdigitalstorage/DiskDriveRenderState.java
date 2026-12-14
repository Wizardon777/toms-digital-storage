package com.wizardon007.tomsdigitalstorage;

import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState;
import net.minecraft.core.Direction;

public class DiskDriveRenderState extends BlockEntityRenderState {
    public Direction facing = Direction.NORTH;
    public DiskLedState[] leds = new DiskLedState[] {
        DiskLedState.EMPTY, DiskLedState.EMPTY, DiskLedState.EMPTY, DiskLedState.EMPTY,
        DiskLedState.EMPTY, DiskLedState.EMPTY, DiskLedState.EMPTY, DiskLedState.EMPTY
    };
    public int[] diskTypes = new int[] { 0, 0, 0, 0, 0, 0, 0, 0 };
    public int blinkSlot = -1;
}
