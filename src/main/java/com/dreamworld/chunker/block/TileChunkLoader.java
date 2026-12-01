package com.dreamworld.chunker.block;

import java.util.UUID;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.Packet;
import net.minecraft.network.play.server.S35PacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.StatCollector;

import com.dreamworld.chunker.chunk.ChunkLoaderManager;
import com.dreamworld.chunker.registry.LoaderRecord;
import com.dreamworld.chunker.util.LoaderVariant;

public class TileChunkLoader extends TileEntity {

    public long serial;
    public UUID owner;
    public String ownerName = "";
    public int variant;
    public boolean enabled = true;
    public boolean adminDisabled;
    public boolean removed;
    public boolean duplicate;
    public long placedAt;
    public boolean active;
    public String reason = "";

    private boolean registered;

    public LoaderVariant getVariant() {
        return LoaderVariant.byMeta(variant);
    }

    public int getChunks() {
        return getVariant().getChunks();
    }

    public boolean isOwner(EntityPlayer player) {
        return player != null && owner != null && owner.equals(player.getUniqueID());
    }

    public boolean canManage(EntityPlayer player) {
        return isOwner(player) || player != null && player.canCommandSenderUseCommand(2, "loaders");
    }

    public void applyRecord(LoaderRecord record) {
        if (record == null) {
            return;
        }
        serial = record.serial;
        owner = record.owner;
        ownerName = record.ownerName;
        variant = record.variant;
        enabled = record.enabled;
        adminDisabled = record.adminDisabled;
        removed = record.removed;
        // A duplicate marker belongs to the unregistered copy, not to this tile.
        duplicate = false;
        placedAt = record.placedAt;
        sync();
    }

    public void sync() {
        if (worldObj == null || worldObj.isRemote) {
            return;
        }
        // During chunk load the chunk is not registered in the provider yet. markDirty()
        // reads the block metadata, which would recursively load the same chunk.
        if (!worldObj.getChunkProvider()
            .chunkExists(xCoord >> 4, zCoord >> 4)) {
            return;
        }
        markDirty();
        worldObj.markBlockForUpdate(xCoord, yCoord, zCoord);
    }

    public void setStatus(boolean active, String reason) {
        String nextReason = reason == null ? "" : reason;
        if (this.active != active || !this.reason.equals(nextReason)) {
            this.active = active;
            this.reason = nextReason;
            sync();
        }
    }

    public ItemStack createDrop() {
        ItemStack stack = new ItemStack(Item.getItemFromBlock(BlockChunkLoader.INSTANCE), 1, variant);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("serial", serial);
        tag.setInteger("variant", variant);
        tag.setString("owner", owner == null ? "" : owner.toString());
        tag.setString("ownerName", ownerName == null ? "" : ownerName);
        stack.setTagCompound(tag);
        return stack;
    }

    public String getStatusText() {
        if (active) {
            return StatCollector.translateToLocal("gui.dreamworld.chunk_loader.active");
        }
        if (reason == null || reason.isEmpty()) {
            return StatCollector.translateToLocal("gui.dreamworld.chunk_loader.inactive");
        }
        return StatCollector.translateToLocal("gui.dreamworld.chunk_loader.reason." + reason);
    }

    public String getOwnerDisplayName() {
        return ownerName == null || ownerName.isEmpty() ? "-" : ownerName;
    }

    @Override
    public void validate() {
        super.validate();
        if (worldObj != null && !worldObj.isRemote && !registered) {
            registered = true;
            ChunkLoaderManager manager = ChunkLoaderManager.get();
            if (manager != null) {
                manager.queueTileLoaded(this);
            }
        }
    }

    @Override
    public void invalidate() {
        registered = false;
        super.invalidate();
    }

    @Override
    public boolean canUpdate() {
        return false;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        serial = tag.getLong("serial");
        owner = parseUuid(tag.getString("owner"));
        ownerName = tag.getString("ownerName");
        variant = tag.getInteger("variant");
        enabled = !tag.hasKey("enabled") || tag.getBoolean("enabled");
        adminDisabled = tag.getBoolean("adminDisabled");
        removed = tag.getBoolean("removed");
        duplicate = tag.getBoolean("duplicate");
        placedAt = tag.getLong("placedAt");
        active = tag.getBoolean("active");
        reason = tag.getString("reason");
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        tag.setLong("serial", serial);
        tag.setString("owner", owner == null ? "" : owner.toString());
        tag.setString("ownerName", ownerName == null ? "" : ownerName);
        tag.setInteger("variant", variant);
        tag.setBoolean("enabled", enabled);
        tag.setBoolean("adminDisabled", adminDisabled);
        tag.setBoolean("removed", removed);
        tag.setBoolean("duplicate", duplicate);
        tag.setLong("placedAt", placedAt);
        tag.setBoolean("active", active);
        tag.setString("reason", reason == null ? "" : reason);
    }

    @Override
    public Packet getDescriptionPacket() {
        NBTTagCompound tag = new NBTTagCompound();
        writeToNBT(tag);
        return new S35PacketUpdateTileEntity(xCoord, yCoord, zCoord, 1, tag);
    }

    @Override
    public void onDataPacket(NetworkManager net, S35PacketUpdateTileEntity packet) {
        readFromNBT(packet.func_148857_g());
    }

    private static UUID parseUuid(String value) {
        if (value == null || value.isEmpty()) {
            return null;
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException ignored) {
            return null;
        }
    }
}
