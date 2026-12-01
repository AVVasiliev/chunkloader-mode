package com.dreamworld.chunker.registry;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.WorldSavedData;
import net.minecraft.world.storage.MapStorage;

public class LoaderRegistry extends WorldSavedData {

    public static final String DATA_NAME = "dreamworld_loaders";

    private final Map<Long, LoaderRecord> records = new HashMap<>();
    private final Map<UUID, Long> lastSeen = new HashMap<>();
    private long nextSerial = 1;

    public LoaderRegistry() {
        super(DATA_NAME);
    }

    public LoaderRegistry(String name) {
        super(name);
    }

    public static LoaderRegistry get(MinecraftServer server) {
        if (server == null) {
            return null;
        }
        MapStorage storage = server.worldServerForDimension(0).mapStorage;
        LoaderRegistry data = (LoaderRegistry) storage.loadData(LoaderRegistry.class, DATA_NAME);
        if (data == null) {
            data = new LoaderRegistry(DATA_NAME);
            storage.setData(DATA_NAME, data);
        }
        return data;
    }

    public long allocateSerial() {
        long serial = nextSerial++;
        if (serial <= 0) {
            serial = nextSerial++;
        }
        markDirty();
        return serial;
    }

    public void ensureSerialAbove(long serial) {
        if (serial >= nextSerial) {
            nextSerial = serial + 1;
            markDirty();
        }
    }

    public LoaderRecord get(long serial) {
        return records.get(serial);
    }

    public void put(LoaderRecord record) {
        if (record == null || record.serial <= 0) {
            return;
        }
        records.put(record.serial, record);
        ensureSerialAbove(record.serial);
        markDirty();
    }

    public void remove(long serial) {
        if (records.remove(serial) != null) {
            markDirty();
        }
    }

    public Collection<LoaderRecord> getRecords() {
        return records.values();
    }

    public List<LoaderRecord> getSortedRecords() {
        List<LoaderRecord> list = new ArrayList<>(records.values());
        list.sort(Comparator.comparingLong(record -> record.serial));
        return list;
    }

    public void markSeen(UUID player, long time) {
        if (player == null) {
            return;
        }
        Long previous = lastSeen.put(player, time);
        if (previous == null || time - previous > 60000L) {
            markDirty();
        }
    }

    public long getLastSeen(UUID player) {
        Long value = lastSeen.get(player);
        return value == null ? 0L : value;
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        records.clear();
        lastSeen.clear();
        nextSerial = Math.max(1L, tag.getLong("nextSerial"));

        NBTTagList list = tag.getTagList("loaders", 10);
        for (int i = 0; i < list.tagCount(); i++) {
            LoaderRecord record = new LoaderRecord();
            record.readFromNBT(list.getCompoundTagAt(i));
            if (record.serial > 0) {
                records.put(record.serial, record);
                nextSerial = Math.max(nextSerial, record.serial + 1L);
            }
        }

        NBTTagList seen = tag.getTagList("lastSeen", 10);
        for (int i = 0; i < seen.tagCount(); i++) {
            NBTTagCompound entry = seen.getCompoundTagAt(i);
            UUID uuid = LoaderRecord.parseUuid(entry.getString("uuid"));
            if (uuid != null) {
                lastSeen.put(uuid, entry.getLong("time"));
            }
        }
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        tag.setLong("nextSerial", nextSerial);

        NBTTagList list = new NBTTagList();
        for (LoaderRecord record : records.values()) {
            NBTTagCompound entry = new NBTTagCompound();
            record.writeToNBT(entry);
            list.appendTag(entry);
        }
        tag.setTag("loaders", list);

        NBTTagList seen = new NBTTagList();
        for (Map.Entry<UUID, Long> entry : lastSeen.entrySet()) {
            NBTTagCompound item = new NBTTagCompound();
            item.setString(
                "uuid",
                entry.getKey()
                    .toString());
            item.setLong("time", entry.getValue());
            seen.appendTag(item);
        }
        tag.setTag("lastSeen", seen);
    }
}
