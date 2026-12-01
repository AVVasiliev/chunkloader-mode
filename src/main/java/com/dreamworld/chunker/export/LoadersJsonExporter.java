package com.dreamworld.chunker.export;

import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.List;

import net.minecraft.server.MinecraftServer;

import com.dreamworld.chunker.DreamWorldMod;
import com.dreamworld.chunker.registry.LoaderRecord;
import com.dreamworld.chunker.registry.LoaderRegistry;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;

public final class LoadersJsonExporter {

    private static final Gson GSON = new GsonBuilder().setPrettyPrinting()
        .create();
    private static final long MIN_INTERVAL = 10000L;

    private static boolean dirty = true;
    private static long lastExport;

    private LoadersJsonExporter() {}

    public static void markDirty() {
        dirty = true;
    }

    public static void reset() {
        dirty = true;
        lastExport = 0L;
    }

    public static void tick() {
        if (!dirty || System.currentTimeMillis() - lastExport < MIN_INTERVAL) {
            return;
        }
        force();
    }

    public static void force() {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) {
            return;
        }
        LoaderRegistry registry = LoaderRegistry.get(server);
        if (registry == null) {
            return;
        }

        JsonArray array = new JsonArray();
        List<LoaderRecord> records = registry.getSortedRecords();
        for (LoaderRecord record : records) {
            JsonObject object = new JsonObject();
            object.addProperty("serial", record.serial);
            object.addProperty("owner", record.owner == null ? "" : record.owner.toString());
            object.addProperty("ownerName", record.ownerName);
            object.addProperty(
                "variant",
                record.getVariant()
                    .getLabel());
            object.addProperty("chunks", record.getChunks());
            object.addProperty("dim", record.dim);
            object.addProperty("x", record.x);
            object.addProperty("y", record.y);
            object.addProperty("z", record.z);
            object.addProperty("enabled", record.enabled);
            object.addProperty("duplicate", record.duplicate);
            object.addProperty("active", record.active);
            object.addProperty("reason", record.reason == null ? "" : record.reason);
            object.addProperty("placedAt", record.placedAt);
            array.add(object);
        }

        File directory = server.getFile("dreamworld");
        if (!directory.exists() && !directory.mkdirs()) {
            DreamWorldMod.LOG.warn("Could not create directory {}", directory.getAbsolutePath());
            return;
        }
        Path target = new File(directory, "loaders.json").toPath();
        Path temporary = target.resolveSibling("loaders.json.tmp");
        try {
            Files.write(
                temporary,
                GSON.toJson(array)
                    .getBytes(StandardCharsets.UTF_8));
            try {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (IOException atomicFailed) {
                Files.move(temporary, target, StandardCopyOption.REPLACE_EXISTING);
            }
            dirty = false;
            lastExport = System.currentTimeMillis();
        } catch (IOException exception) {
            // Do not retry every second; the next attempt happens after the cooldown.
            lastExport = System.currentTimeMillis();
            DreamWorldMod.LOG.error("Could not write {}", target, exception);
        }
    }
}
