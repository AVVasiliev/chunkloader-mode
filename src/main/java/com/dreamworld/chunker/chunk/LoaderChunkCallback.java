package com.dreamworld.chunker.chunk;

import java.util.List;

import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager.LoadingCallback;
import net.minecraftforge.common.ForgeChunkManager.Ticket;

public class LoaderChunkCallback implements LoadingCallback {

    @Override
    public void ticketsLoaded(List<Ticket> tickets, World world) {
        if (!(world instanceof WorldServer)) {
            // The client receives a WorldEvent.Load too, but tickets are server-side only.
            return;
        }
        ChunkLoaderManager manager = ChunkLoaderManager.get();
        if (manager == null) {
            for (Ticket ticket : tickets) {
                net.minecraftforge.common.ForgeChunkManager.releaseTicket(ticket);
            }
            return;
        }
        for (Ticket ticket : tickets) {
            manager.adoptTicket(ticket, world);
        }
    }
}
