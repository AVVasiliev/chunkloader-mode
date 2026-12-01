package com.dreamworld.chunker;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.World;

import com.dreamworld.chunker.block.TileChunkLoader;
import com.dreamworld.chunker.gui.GuiChunkLoader;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class ClientProxy extends CommonProxy {

    @SideOnly(Side.CLIENT)
    @Override
    public Object getClientGuiElement(int id, EntityPlayer player, World world, int x, int y, int z) {
        TileEntity tileEntity = world.getTileEntity(x, y, z);
        if (tileEntity instanceof TileChunkLoader) {
            return new GuiChunkLoader((TileChunkLoader) tileEntity);
        }
        return null;
    }
}
