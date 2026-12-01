package com.dreamworld.chunker;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.dreamworld.chunker.block.TileChunkLoader;
import com.dreamworld.chunker.gui.ContainerChunkLoader;

import cpw.mods.fml.common.network.IGuiHandler;

public class ModGuiHandler implements IGuiHandler {

    @Override
    public Object getServerGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        TileEntity tileEntity = world.getTileEntity(x, y, z);
        if (tileEntity instanceof TileChunkLoader) {
            return new ContainerChunkLoader((TileChunkLoader) tileEntity);
        }
        return null;
    }

    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        return DreamWorldMod.proxy.getClientGuiElement(id, player, world, x, y, z);
    }
}
