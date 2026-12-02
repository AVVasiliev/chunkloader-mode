package com.dreamworld.chunker.event;

import com.dreamworld.chunker.chunk.ChunkLoaderManager;

import cpw.mods.fml.common.eventhandler.SubscribeEvent;
import cpw.mods.fml.common.gameevent.TickEvent;

public class ServerTickHandler {

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END) {
            return;
        }
        ChunkLoaderManager manager = ChunkLoaderManager.get();
        if (manager != null) {
            manager.tick();
        }
    }
}
