package com.dreamworld.chunker;

import java.io.File;

import net.minecraftforge.common.config.Configuration;

import com.dreamworld.chunker.util.LoaderVariant;

public final class Config {

    public static int offlineHours = 72;
    public static int inactiveDays = 30;
    public static int maxChunksPerPlayer = 0;
    public static int maxChunksTotal = 0;
    public static int[] dimensionBlacklist = new int[0];
    public static final int[] variantChunks = new int[] { 1, 9, 25, 49 };

    private Config() {}

    public static void synchronizeConfiguration(File configFile) {
        Configuration configuration = new Configuration(configFile);
        configuration.load();

        offlineHours = configuration.getInt(
            "offlineHours",
            "chunkloaders",
            offlineHours,
            -1,
            Integer.MAX_VALUE,
            "Hours a loader keeps working after its owner goes offline. 0 = only while online, -1 = forever.");
        inactiveDays = configuration.getInt(
            "inactiveDays",
            "chunkloaders",
            inactiveDays,
            0,
            Integer.MAX_VALUE,
            "Disable all loaders of a player who has not logged in for this many days. 0 = disabled.");
        maxChunksPerPlayer = configuration.getInt(
            "maxChunksPerPlayer",
            "chunkloaders",
            maxChunksPerPlayer,
            0,
            Integer.MAX_VALUE,
            "Safety ceiling of loaded chunks per player. 0 = no limit.");
        maxChunksTotal = configuration.getInt(
            "maxChunksTotal",
            "chunkloaders",
            maxChunksTotal,
            0,
            Integer.MAX_VALUE,
            "Safety ceiling of loaded chunks on the whole server. 0 = no limit.");
        String[] blacklist = configuration.getStringList(
            "dimensionBlacklist",
            "chunkloaders",
            new String[0],
            "Dimensions where chunk loaders do not work (one id per line).");
        dimensionBlacklist = new int[blacklist.length];
        for (int i = 0; i < blacklist.length; i++) {
            try {
                dimensionBlacklist[i] = Integer.parseInt(blacklist[i].trim());
            } catch (NumberFormatException ignored) {
                dimensionBlacklist[i] = Integer.MIN_VALUE;
            }
        }

        for (int i = 0; i < LoaderVariant.values().length; i++) {
            LoaderVariant variant = LoaderVariant.values()[i];
            variantChunks[i] = configuration.getInt(
                "chunks" + variant.getLabel(),
                "chunkloaders.variants",
                LoaderVariant.defaultChunks(i),
                1,
                Integer.MAX_VALUE,
                "Number of chunks loaded by the " + variant.getLabel() + " variant (must be an odd square).");
        }

        if (configuration.hasChanged()) {
            configuration.save();
        }
    }
}
