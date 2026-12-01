package com.dreamworld.chunker;

import net.minecraftforge.common.ForgeChunkManager;

import com.dreamworld.chunker.block.BlockChunkLoader;
import com.dreamworld.chunker.block.ItemBlockChunkLoader;
import com.dreamworld.chunker.block.TileChunkLoader;
import com.dreamworld.chunker.chunk.ChunkLoaderManager;
import com.dreamworld.chunker.chunk.LoaderChunkCallback;
import com.dreamworld.chunker.command.CommandLoaders;
import com.dreamworld.chunker.event.PlayerTracker;
import com.dreamworld.chunker.event.ServerTickHandler;
import com.dreamworld.chunker.export.LoadersJsonExporter;
import com.dreamworld.chunker.network.PacketToggleLoader;
import com.dreamworld.chunker.util.LoaderVariant;

import cpw.mods.fml.common.FMLCommonHandler;
import cpw.mods.fml.common.event.FMLInitializationEvent;
import cpw.mods.fml.common.event.FMLPostInitializationEvent;
import cpw.mods.fml.common.event.FMLPreInitializationEvent;
import cpw.mods.fml.common.event.FMLServerStartingEvent;
import cpw.mods.fml.common.event.FMLServerStoppingEvent;
import cpw.mods.fml.common.network.NetworkRegistry;
import cpw.mods.fml.common.registry.GameRegistry;
import cpw.mods.fml.relauncher.Side;

public class CommonProxy {

    public void preInit(FMLPreInitializationEvent event) {
        Config.synchronizeConfiguration(event.getSuggestedConfigurationFile());

        DreamWorldMod.network = NetworkRegistry.INSTANCE.newSimpleChannel(DreamWorldMod.MODID);
        DreamWorldMod.network
            .registerMessage(PacketToggleLoader.Handler.class, PacketToggleLoader.class, 0, Side.SERVER);

        BlockChunkLoader block = new BlockChunkLoader();
        DreamWorldMod.chunkLoader = block;
        GameRegistry.registerBlock(block, ItemBlockChunkLoader.class, "chunk_loader");
        GameRegistry.registerTileEntity(TileChunkLoader.class, "dreamworld.chunk_loader");
        NetworkRegistry.INSTANCE.registerGuiHandler(DreamWorldMod.instance, new ModGuiHandler());

        ForgeChunkManager.setForcedChunkLoadingCallback(DreamWorldMod.instance, new LoaderChunkCallback());
        FMLCommonHandler.instance()
            .bus()
            .register(new ServerTickHandler());
        FMLCommonHandler.instance()
            .bus()
            .register(new PlayerTracker());

        DreamWorldMod.LOG.info("DreamWorld initialized");
    }

    public void init(FMLInitializationEvent event) {}

    public void postInit(FMLPostInitializationEvent event) {}

    public void serverStarting(FMLServerStartingEvent event) {
        // Keep the tickets already adopted in the WorldEvent.Load callback; resetting here
        // would leak them and exceed Forge's per-mod ticket limit after a restart.
        ChunkLoaderManager manager = ChunkLoaderManager.get(event.getServer());
        if (manager != null) {
            manager.requestRefresh();
        }
        LoadersJsonExporter.reset();
        event.registerServerCommand(new CommandLoaders());
        event.registerServerCommand(new com.dreamworld.chunker.debug.SmokeCommand());

        int maxChunks = 0;
        for (LoaderVariant variant : LoaderVariant.values()) {
            maxChunks = Math.max(maxChunks, variant.getChunks());
        }
        int forgeLimit = ForgeChunkManager.getMaxChunkDepthFor(DreamWorldMod.MODID);
        if (forgeLimit > 0 && maxChunks > forgeLimit) {
            DreamWorldMod.LOG.warn(
                "[dreamworld] The largest loader variant needs {} chunks, but Forge allows only {} per ticket; set \"dreamworld { maximumChunksPerTicket={} }\" in config/forgeChunkLoading.cfg.",
                maxChunks,
                forgeLimit,
                maxChunks);
        }
    }

    public void serverStopping(FMLServerStoppingEvent event) {
        LoadersJsonExporter.force();
        // Do not release the tickets here: Forge saves forcedchunks.dat during stopServer()
        // after this event, and LoadingCallback adopts those tickets on the next start.
    }

    public Object getClientGuiElement(int id, net.minecraft.entity.player.EntityPlayer player,
        net.minecraft.world.World world, int x, int y, int z) {
        return null;
    }
}
