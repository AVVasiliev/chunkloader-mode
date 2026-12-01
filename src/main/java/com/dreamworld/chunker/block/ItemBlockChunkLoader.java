package com.dreamworld.chunker.block;

import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.creativetab.CreativeTabs;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemBlock;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.IIcon;
import net.minecraft.util.StatCollector;

import com.dreamworld.chunker.util.LoaderVariant;

import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

public class ItemBlockChunkLoader extends ItemBlock {

    public ItemBlockChunkLoader(Block block) {
        super(block);
        setHasSubtypes(true);
        setMaxDamage(0);
    }

    @Override
    public int getMetadata(int damage) {
        return damage & 3;
    }

    @SideOnly(Side.CLIENT)
    @Override
    public IIcon getIconFromDamage(int damage) {
        return BlockChunkLoader.INSTANCE.getIcon(0, damage);
    }

    @Override
    public String getUnlocalizedName(ItemStack stack) {
        return "tile.dreamworld.chunk_loader." + LoaderVariant.byMeta(stack.getItemDamage())
            .getLabel();
    }

    @Override
    public int getItemStackLimit(ItemStack stack) {
        return 1;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    @Override
    public void addInformation(ItemStack stack, EntityPlayer player, List list, boolean advanced) {
        NBTTagCompound tag = stack.getTagCompound();
        if (tag != null && tag.hasKey("serial")) {
            list.add(
                StatCollector.translateToLocalFormatted("item.dreamworld.chunk_loader.serial", tag.getLong("serial")));
            String ownerName = tag.getString("ownerName");
            if (!ownerName.isEmpty()) {
                list.add(StatCollector.translateToLocalFormatted("item.dreamworld.chunk_loader.owner", ownerName));
            }
        }
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    @Override
    public void getSubItems(Item item, CreativeTabs tab, List list) {
        for (LoaderVariant variant : LoaderVariant.values()) {
            list.add(new ItemStack(item, 1, variant.getMeta()));
        }
    }
}
