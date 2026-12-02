package com.dreamworld.chunker.event;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;

import com.dreamworld.chunker.chunk.ChunkLoaderManager;
import com.dreamworld.chunker.registry.LoaderRegistry;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.PlayerEvent;

public class PlayerTracker {

    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.player instanceof EntityPlayerMP && event.player.worldObj != null
            && !event.player.worldObj.isRemote) {
            EntityPlayerMP player = (EntityPlayerMP) event.player;
            LoaderRegistry registry = LoaderRegistry.get(MinecraftServer.getServer());
            if (registry != null) {
                registry.markSeen(player.getUniqueID(), System.currentTimeMillis());
            }
            ChunkLoaderManager manager = ChunkLoaderManager.get();
            if (manager != null) {
                manager.requestRefresh();
            }
        }
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.player instanceof EntityPlayerMP && event.player.worldObj != null
            && !event.player.worldObj.isRemote) {
            EntityPlayerMP player = (EntityPlayerMP) event.player;
            LoaderRegistry registry = LoaderRegistry.get(MinecraftServer.getServer());
            if (registry != null) {
                registry.markSeen(player.getUniqueID(), System.currentTimeMillis());
            }
            ChunkLoaderManager manager = ChunkLoaderManager.get();
            if (manager != null) {
                manager.requestRefresh();
            }
        }
    }
}
