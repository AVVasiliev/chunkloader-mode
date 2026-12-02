package com.dreamworld.chunker.gui;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;

import com.dreamworld.chunker.block.TileChunkLoader;

public class ContainerChunkLoader extends Container {

    private final TileChunkLoader tile;

    public ContainerChunkLoader(TileChunkLoader tile) {
        this.tile = tile;
    }

    public TileChunkLoader getTile() {
        return tile;
    }

    @Override
    public boolean canInteractWith(EntityPlayer player) {
        if (tile == null || tile.getWorldObj() == null) {
            return false;
        }
        if (tile.getWorldObj()
            .getTileEntity(tile.xCoord, tile.yCoord, tile.zCoord) != tile) {
            return false;
        }
        return player.getDistanceSq(tile.xCoord + 0.5D, tile.yCoord + 0.5D, tile.zCoord + 0.5D) <= 64.0D;
    }
}
