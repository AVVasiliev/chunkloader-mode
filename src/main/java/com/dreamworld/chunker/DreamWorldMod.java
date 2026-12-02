package com.dreamworld.chunker;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.dreamworld.chunker.block.BlockChunkLoader;

import cpw.mods.fml.common.Mod;
import cpw.mods.fml.common.SidedProxy;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;
import cpw.mods.fml.common.network.simpleimpl.SimpleNetworkWrapper;

@Mod(
    modid = DreamWorldMod.MODID,
    version = Tags.VERSION,
    name = DreamWorldMod.NAME,
    acceptedMinecraftVersions = "[1.7.10]")
public class DreamWorldMod {

    public static final String MODID = "dreamworld";
    public static final String NAME = "DreamWorld";
    public static final Logger LOG = LogManager.getLogger(MODID);

    public static DreamWorldMod instance;
    public static SimpleNetworkWrapper network;
    public static BlockChunkLoader chunkLoader;

    @SidedProxy(clientSide = "com.dreamworld.chunker.ClientProxy", serverSide = "com.dreamworld.chunker.CommonProxy")
    public static CommonProxy proxy;

    public DreamWorldMod() {
        instance = this;
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        proxy.preInit(event);
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        proxy.init(event);
    }

    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        proxy.postInit(event);
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        proxy.serverStarting(event);
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        proxy.serverStopping(event);
    }
}
