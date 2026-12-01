package com.dreamworld.chunker.debug;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.ChunkCoordinates;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.common.util.FakePlayerFactory;

import com.dreamworld.chunker.block.BlockChunkLoader;
import com.dreamworld.chunker.block.TileChunkLoader;
import com.dreamworld.chunker.chunk.ChunkLoaderManager;
import com.dreamworld.chunker.registry.LoaderRecord;
import com.dreamworld.chunker.registry.LoaderRegistry;

public class SmokeCommand extends CommandBase {

    private static final int X = 1000;
    private static final int Y = 4;
    private static final int Z = 1000;

    @Override
    public String getCommandName() {
        return "dreamworldsmoke";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/dreamworldsmoke <place|status|break>";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        String action = args.length == 0 ? "status" : args[0];
        WorldServer world = MinecraftServer.getServer()
            .worldServerForDimension(0);
        if ("place".equals(action)) {
            place(sender, world);
        }
        if ("break".equals(action)) {
            BlockChunkLoader.INSTANCE.removedByPlayer(world, FakePlayerFactory.getMinecraft(world), X, Y, Z, false);
        }
        status(sender, world);
    }

    private void place(ICommandSender sender, WorldServer world) {
        LoaderRegistry registry = LoaderRegistry.get(MinecraftServer.getServer());
        long serial = registry.allocateSerial();
        ItemStack stack = new ItemStack(BlockChunkLoader.INSTANCE, 1, 1);
        NBTTagCompound tag = new NBTTagCompound();
        tag.setLong("serial", serial);
        tag.setInteger("variant", 1);
        stack.setTagCompound(tag);
        FakePlayer player = FakePlayerFactory.getMinecraft(world);
        world.setBlock(X, Y, Z, BlockChunkLoader.INSTANCE, 1, 3);
        BlockChunkLoader.INSTANCE.onBlockPlacedBy(world, X, Y, Z, player, stack);
        ChunkLoaderManager manager = ChunkLoaderManager.get();
        manager.requestRefresh();
        manager.tick();
        manager.tick();
        message(sender, "placed serial=" + serial);
    }

    private void status(ICommandSender sender, WorldServer world) {
        LoaderRegistry registry = LoaderRegistry.get(MinecraftServer.getServer());
        if (registry.getRecords()
            .isEmpty()) {
            message(sender, "registry empty");
            return;
        }
        for (LoaderRecord record : registry.getSortedRecords()) {
            ChunkCoordIntPair chunk = new ChunkCoordIntPair(record.x >> 4, record.z >> 4);
            int tickets = ForgeChunkManager.getPersistentChunksFor(world)
                .get(chunk)
                .size();
            boolean loaded = world.getChunkProvider()
                .chunkExists(record.x >> 4, record.z >> 4);
            TileChunkLoader tile = null;
            if (loaded) {
                if (world.getTileEntity(record.x, record.y, record.z) instanceof TileChunkLoader) {
                    tile = (TileChunkLoader) world.getTileEntity(record.x, record.y, record.z);
                }
            }
            message(
                sender,
                "serial=" + record.serial
                    + " placed="
                    + record.placed
                    + " active="
                    + record.active
                    + " reason="
                    + record.reason
                    + " dim="
                    + record.dim
                    + " pos="
                    + new ChunkCoordinates(record.x, record.y, record.z)
                    + " chunk="
                    + chunk
                    + " tickets="
                    + tickets
                    + " chunkLoaded="
                    + loaded
                    + " tile="
                    + (tile == null ? "null" : "serial=" + tile.serial + " active=" + tile.active));
        }
    }

    private void message(ICommandSender sender, String text) {
        sender.addChatMessage(new ChatComponentText("[smoke] " + text));
    }
}
