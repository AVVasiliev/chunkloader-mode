package com.dreamworld.chunker.registry;

import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;

import com.dreamworld.chunker.util.LoaderVariant;

public class LoaderRecord {

    public long serial;
    public UUID owner;
    public String ownerName = "";
    public int variant;
    public int dim;
    public int x;
    public int y;
    public int z;
    public boolean enabled = true;
    public boolean adminDisabled;
    public boolean removed;
    public boolean duplicate;
    public boolean placed;
    public long placedAt;

    public transient boolean active;
    public transient String reason = "";

    public LoaderVariant getVariant() {
        return LoaderVariant.byMeta(variant);
    }

    public int getChunks() {
        return getVariant().getChunks();
    }

    public void writeToNBT(NBTTagCompound tag) {
        tag.setLong("serial", serial);
        tag.setString("owner", owner == null ? "" : owner.toString());
        tag.setString("ownerName", ownerName == null ? "" : ownerName);
        tag.setInteger("variant", variant);
        tag.setInteger("dim", dim);
        tag.setInteger("x", x);
        tag.setInteger("y", y);
        tag.setInteger("z", z);
        tag.setBoolean("enabled", enabled);
        tag.setBoolean("adminDisabled", adminDisabled);
        tag.setBoolean("removed", removed);
        tag.setBoolean("duplicate", duplicate);
        tag.setBoolean("placed", placed);
        tag.setLong("placedAt", placedAt);
    }

    public void readFromNBT(NBTTagCompound tag) {
        serial = tag.getLong("serial");
        owner = parseUuid(tag.getString("owner"));
        ownerName = tag.getString("ownerName");
        variant = tag.getInteger("variant");
        dim = tag.getInteger("dim");
        x = tag.getInteger("x");
        y = tag.getInteger("y");
        z = tag.getInteger("z");
        enabled = !tag.hasKey("enabled") || tag.getBoolean("enabled");
        adminDisabled = tag.getBoolean("adminDisabled");
        removed = tag.getBoolean("removed");
        duplicate = tag.getBoolean("duplicate");
        placed = tag.getBoolean("placed");
        placedAt = tag.getLong("placedAt");
    }

    public static UUID parseUuid(String value) {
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
