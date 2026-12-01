package com.dreamworld.chunker.block;

import java.util.ArrayList;
import java.util.Random;

import net.minecraft.block.BlockContainer;
import net.minecraft.block.material.Material;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.IIcon;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.util.FakePlayer;

import com.dreamworld.chunker.DreamWorldMod;
import com.dreamworld.chunker.chunk.ChunkLoaderManager;
import com.dreamworld.chunker.util.LoaderVariant;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class BlockChunkLoader extends BlockContainer {

    public static BlockChunkLoader INSTANCE;

    @SideOnly(Side.CLIENT)
    private IIcon[] icons;

    public BlockChunkLoader() {
        super(Material.rock);
        INSTANCE = this;
        setBlockName("dreamworld.chunk_loader");
        setCreativeTab(CreativeTabs.tabMisc);
        setHardness(-1.0F);
        setResistance(6000000.0F);
        setStepSound(soundTypeStone);
        setLightLevel(0.0F);
    }

    @Override
    public TileEntity createNewTileEntity(World world, int meta) {
        return new TileChunkLoader();
    }

    @Override
    public boolean isOpaqueCube() {
        return true;
    }

    @Override
    public boolean renderAsNormalBlock() {
        return true;
    }

    @Override
    public float getBlockHardness(World world, int x, int y, int z) {
        // Machines and tools that respect block hardness see an unbreakable block.
        return -1.0F;
    }

    @Override
    public float getPlayerRelativeBlockHardness(EntityPlayer player, World world, int x, int y, int z) {
        // Players may still break the loader by hand; ownership only controls the GUI.
        return 0.05F;
    }

    @Override
    public boolean canEntityDestroy(IBlockAccess world, int x, int y, int z, Entity entity) {
        // Dragons, withers and modded block breakers must not remove the loader.
        return entity instanceof EntityPlayer && !(entity instanceof FakePlayer);
    }

    @Override
    public int getMobilityFlag() {
        // Pistons and similar vanilla mechanisms cannot move the block.
        return 2;
    }

    @Override
    public void onBlockPlacedBy(World world, int x, int y, int z, EntityLivingBase placer, ItemStack stack) {
        if (world.isRemote) {
            return;
        }
        TileEntity tileEntity = world.getTileEntity(x, y, z);
        if (!(tileEntity instanceof TileChunkLoader)) {
            return;
        }
        TileChunkLoader tile = (TileChunkLoader) tileEntity;
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        long serial = tag == null ? 0L : tag.getLong("serial");
        tile.owner = placer instanceof EntityPlayer ? ((EntityPlayer) placer).getUniqueID() : null;
        tile.ownerName = placer == null ? "" : placer.getCommandSenderName();
        tile.variant = world.getBlockMetadata(x, y, z) & 3;
        tile.enabled = true;
        tile.adminDisabled = false;
        tile.removed = false;
        tile.duplicate = false;
        tile.placedAt = System.currentTimeMillis();
        tile.active = false;
        tile.reason = "";

        ChunkLoaderManager manager = ChunkLoaderManager.get();
        if (manager != null) {
            manager.onBlockPlaced(tile, serial, tag);
        }
    }

    @Override
    public boolean onBlockActivated(World world, int x, int y, int z, EntityPlayer player, int side, float hitX,
        float hitY, float hitZ) {
        if (world.isRemote) {
            return true;
        }
        TileEntity tileEntity = world.getTileEntity(x, y, z);
        if (!(tileEntity instanceof TileChunkLoader)) {
            return false;
        }
        TileChunkLoader tile = (TileChunkLoader) tileEntity;
        if (!tile.canManage(player)) {
            player.addChatMessage(
                new net.minecraft.util.ChatComponentText(
                    EnumChatFormatting.RED + "This chunk loader belongs to " + tile.getOwnerDisplayName()));
            return true;
        }
        tile.sync();
        player.openGui(DreamWorldMod.instance, 0, world, x, y, z);
        return true;
    }

    @Override
    public boolean removedByPlayer(World world, EntityPlayer player, int x, int y, int z, boolean willHarvest) {
        if (world.isRemote) {
            return world.setBlockToAir(x, y, z);
        }
        TileEntity tileEntity = world.getTileEntity(x, y, z);
        TileChunkLoader tile = tileEntity instanceof TileChunkLoader ? (TileChunkLoader) tileEntity : null;
        boolean removed = world.setBlockToAir(x, y, z);
        if (removed && tile != null) {
            ChunkLoaderManager manager = ChunkLoaderManager.get();
            if (manager != null) {
                manager.onBlockBroken(tile);
            }
            if (player == null || !player.capabilities.isCreativeMode) {
                dropBlockAsItem(world, x, y, z, tile.createDrop());
            }
        }
        return removed;
    }

    @Override
    public void harvestBlock(World world, EntityPlayer player, int x, int y, int z, int meta) {
        // The custom drop is spawned in removedByPlayer.
    }

    @Override
    public ArrayList<ItemStack> getDrops(World world, int x, int y, int z, int meta, int fortune) {
        return new ArrayList<>();
    }

    @Override
    public int damageDropped(int meta) {
        return meta & 3;
    }

    @Override
    public int quantityDropped(Random random) {
        return 0;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public void registerBlockIcons(IIconRegister register) {
        icons = new IIcon[LoaderVariant.values().length];
        for (LoaderVariant variant : LoaderVariant.values()) {
            icons[variant.getMeta()] = register.registerIcon("dreamworld:chunk_loader_" + variant.getLabel());
        }
    }

    @SideOnly(Side.CLIENT)
    @Override
    public IIcon getIcon(int side, int meta) {
        if (icons == null) {
            return null;
        }
        return icons[LoaderVariant.byMeta(meta)
            .getMeta()];
    }

    @SuppressWarnings("unchecked")
    @Override
    public void getSubBlocks(net.minecraft.item.Item item, CreativeTabs tab, java.util.List list) {
        for (LoaderVariant variant : LoaderVariant.values()) {
            list.add(new ItemStack(item, 1, variant.getMeta()));
        }
    }
}
