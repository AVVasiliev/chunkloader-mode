package com.dreamworld.chunker.chunk;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentLinkedQueue;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import net.minecraftforge.common.ForgeChunkManager;
import net.minecraftforge.common.ForgeChunkManager.Ticket;

import com.dreamworld.chunker.Config;
import com.dreamworld.chunker.DreamWorldMod;
import com.dreamworld.chunker.block.BlockChunkLoader;
import com.dreamworld.chunker.block.TileChunkLoader;
import com.dreamworld.chunker.export.LoadersJsonExporter;
import com.dreamworld.chunker.registry.LoaderRecord;
import com.dreamworld.chunker.registry.LoaderRegistry;

public class ChunkLoaderManager {

    private static final long HOUR = 60L * 60L * 1000L;
    private static final long DAY = 24L * HOUR;

    private static final ConcurrentLinkedQueue<ToggleRequest> TOGGLE_REQUESTS = new ConcurrentLinkedQueue<>();

    private static ChunkLoaderManager instance;

    private final MinecraftServer server;
    private final LoaderRegistry registry;
    private final Map<Long, Ticket> tickets = new HashMap<>();
    private final Map<Long, TicketInfo> ticketInfo = new HashMap<>();
    private final ConcurrentLinkedQueue<TileChunkLoader> tileLoads = new ConcurrentLinkedQueue<>();
    private int tickCounter;
    private int seenCounter;

    private ChunkLoaderManager(MinecraftServer server) {
        this.server = server;
        this.registry = LoaderRegistry.get(server);
    }

    public static ChunkLoaderManager get() {
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null) {
            return null;
        }
        return get(server);
    }

    public static ChunkLoaderManager get(MinecraftServer server) {
        if (server == null) {
            return null;
        }
        if (instance != null && instance.server != server) {
            // A new server instance means a new world; drop the stale manager and its tickets.
            reset();
        }
        if (instance == null) {
            instance = new ChunkLoaderManager(server);
        }
        return instance;
    }

    /**
     * Drops the manager when the server instance changes. Forge owns the ticket lifecycle: the
     * previous world has already been unloaded, so its tickets must not be released again here.
     */
    public static void reset() {
        TOGGLE_REQUESTS.clear();
        if (instance != null) {
            instance.tickets.clear();
            instance.ticketInfo.clear();
            instance = null;
        }
    }

    /**
     * Network handlers run on the Netty thread, so world access is deferred to the server thread.
     */
    public static void submitToggle(EntityPlayerMP player, int dim, int x, int y, int z) {
        if (player != null) {
            TOGGLE_REQUESTS.add(new ToggleRequest(player, dim, x, y, z));
        }
    }

    public LoaderRegistry getRegistry() {
        return registry;
    }

    public void requestRefresh() {
        tickCounter = 19;
    }

    public void tick() {
        if (server == null || registry == null) {
            return;
        }
        processTileLoads();
        processToggleRequests();
        if (++tickCounter < 20) {
            return;
        }
        tickCounter = 0;

        long now = System.currentTimeMillis();
        if (++seenCounter >= 60) {
            seenCounter = 0;
            markOnlinePlayersSeen(now);
        }

        Map<UUID, Integer> chunksPerPlayer = new HashMap<>();
        int chunksTotal = 0;
        List<LoaderRecord> records = registry.getSortedRecords();
        boolean changed = false;

        for (LoaderRecord record : records) {
            if (record.placed && isBlockMissing(record)) {
                record.placed = false;
                record.active = false;
                release(record.serial);
                log("break", record);
                changed = true;
            }
            String reason = evaluateReason(record, now);
            int chunks = record.getChunks();
            if (reason.isEmpty()) {
                int playerChunks = chunksPerPlayer.getOrDefault(record.owner, 0);
                if (Config.maxChunksPerPlayer > 0 && playerChunks + chunks > Config.maxChunksPerPlayer) {
                    reason = "limit";
                } else if (Config.maxChunksTotal > 0 && chunksTotal + chunks > Config.maxChunksTotal) {
                    reason = "limit";
                }
            }

            boolean active = reason.isEmpty();
            if (active) {
                chunksTotal += chunks;
                chunksPerPlayer.put(record.owner, chunksPerPlayer.getOrDefault(record.owner, 0) + chunks);
                Ticket ticket = ensureTicket(record);
                if (ticket == null) {
                    active = false;
                    reason = "limit";
                }
            }
            if (!active) {
                release(record.serial);
            }

            if (record.active != active || !record.reason.equals(reason)) {
                changed = true;
            }
            record.active = active;
            record.reason = reason;

            TileChunkLoader tile = getTile(record);
            if (tile != null) {
                tile.setStatus(active, reason);
            }
        }

        if (changed) {
            LoadersJsonExporter.markDirty();
        }
        LoadersJsonExporter.tick();
    }

    /**
     * Tile {@code validate()} runs while the chunk is still being loaded, so anything touching
     * blocks or metadata there would recursively load the same chunk. Defer the work to a tick.
     */
    public void queueTileLoaded(TileChunkLoader tile) {
        if (tile != null) {
            tileLoads.add(tile);
        }
    }

    private void processTileLoads() {
        TileChunkLoader tile;
        while ((tile = tileLoads.poll()) != null) {
            if (tile.isInvalid()) {
                continue;
            }
            World world = tile.getWorldObj();
            if (world == null || world.isRemote) {
                continue;
            }
            if (!world.getChunkProvider()
                .chunkExists(tile.xCoord >> 4, tile.zCoord >> 4)) {
                // The chunk unloaded before the queue was drained; its tile will queue again.
                continue;
            }
            onTileLoaded(tile);
        }
    }

    private void processToggleRequests() {
        ToggleRequest request;
        while ((request = TOGGLE_REQUESTS.poll()) != null) {
            EntityPlayerMP player = request.player;
            if (player == null || player.isDead || player.dimension != request.dimension) {
                continue;
            }
            TileEntity tileEntity = player.worldObj.getTileEntity(request.x, request.y, request.z);
            if (tileEntity instanceof TileChunkLoader) {
                toggle((TileChunkLoader) tileEntity, player);
            }
        }
    }

    private String evaluateReason(LoaderRecord record, long now) {
        if (record.removed || record.adminDisabled) {
            return "admin";
        }
        if (!record.placed) {
            return "unplaced";
        }
        if (!record.enabled) {
            return "disabled";
        }
        if (isDimensionBlacklisted(record.dim)) {
            return "dimension";
        }

        EntityPlayerMP online = findOnline(record);
        long lastSeen = registry.getLastSeen(record.owner);
        if (lastSeen <= 0L) {
            lastSeen = record.placedAt > 0L ? record.placedAt : now;
        }
        if (online != null) {
            registry.markSeen(record.owner, now);
            return "";
        }
        if (Config.inactiveDays > 0 && now - lastSeen > Config.inactiveDays * DAY) {
            return "inactive";
        }
        if (Config.offlineHours < 0) {
            return "";
        }
        if (Config.offlineHours == 0) {
            return "offline";
        }
        if (now - lastSeen > Config.offlineHours * HOUR) {
            return "offline";
        }
        return "";
    }

    private boolean isDimensionBlacklisted(int dim) {
        for (int blacklisted : Config.dimensionBlacklist) {
            if (blacklisted == dim) {
                return true;
            }
        }
        return false;
    }

    private EntityPlayerMP findOnline(LoaderRecord record) {
        if (record.owner != null) {
            for (EntityPlayerMP player : server.getConfigurationManager().playerEntityList) {
                if (record.owner.equals(player.getUniqueID())) {
                    return player;
                }
            }
        }
        if (record.ownerName == null || record.ownerName.isEmpty()) {
            return null;
        }
        return server.getConfigurationManager()
            .func_152612_a(record.ownerName);
    }

    private void markOnlinePlayersSeen(long now) {
        for (Object object : server.getConfigurationManager().playerEntityList) {
            if (object instanceof EntityPlayerMP) {
                EntityPlayerMP player = (EntityPlayerMP) object;
                registry.markSeen(player.getUniqueID(), now);
            }
        }
    }

    private Ticket ensureTicket(LoaderRecord record) {
        Ticket ticket = tickets.get(record.serial);
        TicketInfo info = ticketInfo.get(record.serial);
        if (ticket != null && info != null && info.dimension == record.dim && info.variant == record.variant) {
            return ticket;
        }
        if (ticket != null) {
            release(record.serial);
        }

        WorldServer world = server.worldServerForDimension(record.dim);
        if (world == null) {
            return null;
        }
        ticket = ForgeChunkManager.requestTicket(DreamWorldMod.instance, world, ForgeChunkManager.Type.NORMAL);
        if (ticket == null) {
            return null;
        }
        ticket.getModData()
            .setLong("serial", record.serial);
        ticket.getModData()
            .setInteger("dim", record.dim);
        forceChunks(ticket, record);
        tickets.put(record.serial, ticket);
        ticketInfo.put(record.serial, new TicketInfo(record.dim, record.variant));
        return ticket;
    }

    private void forceChunks(Ticket ticket, LoaderRecord record) {
        int centerX = record.x >> 4;
        int centerZ = record.z >> 4;
        int side = record.getVariant()
            .getSide();
        int radius = side / 2;
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                ForgeChunkManager.forceChunk(ticket, new ChunkCoordIntPair(centerX + dx, centerZ + dz));
            }
        }
    }

    private void release(long serial) {
        Ticket ticket = tickets.remove(serial);
        ticketInfo.remove(serial);
        if (ticket != null) {
            ForgeChunkManager.releaseTicket(ticket);
        }
    }

    public void adoptTicket(Ticket ticket, World world) {
        if (ticket == null || registry == null) {
            if (ticket != null) {
                ForgeChunkManager.releaseTicket(ticket);
            }
            return;
        }
        NBTTagCompound data = ticket.getModData();
        long serial = data.getLong("serial");
        LoaderRecord record = registry.get(serial);
        if (serial <= 0 || record == null) {
            ForgeChunkManager.releaseTicket(ticket);
            return;
        }
        if (record.dim != world.provider.dimensionId || !record.placed) {
            ForgeChunkManager.releaseTicket(ticket);
            return;
        }
        tickets.put(serial, ticket);
        ticketInfo.put(serial, new TicketInfo(record.dim, record.variant));
        // Forge creates the restored Ticket with an empty chunk list; the callback is
        // responsible for forcing the chunks again.
        forceChunks(ticket, record);
    }

    public void onTileLoaded(TileChunkLoader tile) {
        if (tile == null || tile.getWorldObj() == null || tile.getWorldObj().isRemote || registry == null) {
            return;
        }
        if (tile.serial <= 0L) {
            // A freshly placed tile is initialized in onBlockPlacedBy.
            return;
        }
        LoaderRecord record = registry.get(tile.serial);
        if (record == null) {
            record = recordFromTile(tile);
            registry.put(record);
            tile.applyRecord(record);
            LoadersJsonExporter.markDirty();
            return;
        }
        int dimension = tile.getWorldObj().provider.dimensionId;
        boolean samePlace = record.dim == dimension && record.x == tile.xCoord
            && record.y == tile.yCoord
            && record.z == tile.zCoord;
        if (record.placed && !samePlace) {
            // If the registered block is gone, a block mover carried the loader here.
            // If it is still there, this tile is a duplicate and must stay inactive.
            if (isBlockMissingForMove(record)) {
                relocate(record, tile, dimension);
            } else {
                tile.duplicate = true;
                record.duplicate = true;
                registry.put(record);
                tile.setStatus(false, "duplicate");
                LoadersJsonExporter.markDirty();
            }
            return;
        }

        record.placed = true;
        record.dim = dimension;
        record.x = tile.xCoord;
        record.y = tile.yCoord;
        record.z = tile.zCoord;
        record.variant = tile.variant;
        if (tile.owner != null) {
            record.owner = tile.owner;
        }
        if (tile.ownerName != null && !tile.ownerName.isEmpty()) {
            record.ownerName = tile.ownerName;
        }
        if (record.placedAt <= 0L && tile.placedAt > 0L) {
            record.placedAt = tile.placedAt;
        }
        registry.put(record);
        tile.applyRecord(record);
    }

    private void relocate(LoaderRecord record, TileChunkLoader tile, int dimension) {
        release(record.serial);
        record.placed = true;
        record.dim = dimension;
        record.x = tile.xCoord;
        record.y = tile.yCoord;
        record.z = tile.zCoord;
        record.variant = tile.variant;
        if (tile.owner != null) {
            record.owner = tile.owner;
        }
        if (tile.ownerName != null && !tile.ownerName.isEmpty()) {
            record.ownerName = tile.ownerName;
        }
        record.duplicate = false;
        registry.put(record);
        tile.duplicate = false;
        tile.applyRecord(record);
        LoadersJsonExporter.markDirty();
        requestRefresh();
    }

    private LoaderRecord recordFromTile(TileChunkLoader tile) {
        LoaderRecord record = new LoaderRecord();
        record.serial = tile.serial;
        record.owner = tile.owner;
        record.ownerName = tile.ownerName;
        record.variant = tile.variant;
        record.dim = tile.getWorldObj().provider.dimensionId;
        record.x = tile.xCoord;
        record.y = tile.yCoord;
        record.z = tile.zCoord;
        record.enabled = tile.enabled;
        record.adminDisabled = tile.adminDisabled;
        record.removed = tile.removed;
        record.duplicate = tile.duplicate;
        record.placed = true;
        record.placedAt = tile.placedAt > 0L ? tile.placedAt : System.currentTimeMillis();
        return record;
    }

    public void onBlockPlaced(TileChunkLoader tile, long serial, NBTTagCompound itemTag) {
        if (tile == null || registry == null) {
            return;
        }
        if (serial <= 0L) {
            serial = registry.allocateSerial();
        }
        registry.ensureSerialAbove(serial);
        tile.serial = serial;

        LoaderRecord record = registry.get(serial);
        if (record != null && record.placed) {
            if (!isBlockMissingForMove(record)) {
                tile.duplicate = true;
                record.duplicate = true;
                registry.put(record);
                tile.setStatus(false, "duplicate");
                LoadersJsonExporter.markDirty();
                return;
            }
            // The old block is gone, so this is a moved loader rather than a duplicate.
            release(serial);
        }
        if (record == null) {
            record = new LoaderRecord();
        }
        record.serial = serial;
        record.owner = tile.owner;
        record.ownerName = tile.ownerName;
        record.variant = tile.variant;
        record.dim = tile.getWorldObj().provider.dimensionId;
        record.x = tile.xCoord;
        record.y = tile.yCoord;
        record.z = tile.zCoord;
        record.enabled = tile.enabled;
        record.placed = true;
        record.placedAt = tile.placedAt;
        record.removed = record.removed || tile.removed;
        if (record.owner != null) {
            registry.markSeen(record.owner, System.currentTimeMillis());
        }
        registry.put(record);
        tile.applyRecord(record);
        log("place", tile);
        LoadersJsonExporter.markDirty();
        requestRefresh();
    }

    public void onBlockBroken(TileChunkLoader tile) {
        if (tile == null || registry == null) {
            return;
        }
        LoaderRecord record = registry.get(tile.serial);
        if (record == null) {
            return;
        }
        if (tile.duplicate) {
            record.duplicate = false;
            registry.put(record);
            LoadersJsonExporter.markDirty();
            requestRefresh();
            return;
        }
        record.placed = false;
        record.active = false;
        record.reason = "";
        release(record.serial);
        registry.put(record);
        log("break", tile);
        LoadersJsonExporter.markDirty();
        requestRefresh();
    }

    public void toggle(TileChunkLoader tile, EntityPlayerMP player) {
        if (tile == null || player == null || registry == null) {
            return;
        }
        if (tile.duplicate) {
            player.addChatMessage(new net.minecraft.util.ChatComponentText("Это копия прогрузчика с тем же serial."));
            return;
        }
        if (!tile.canManage(player)) {
            player.addChatMessage(new net.minecraft.util.ChatComponentText("Этот прогрузчик вам не принадлежит."));
            return;
        }
        if (player.dimension != tile.getWorldObj().provider.dimensionId
            || player.getDistanceSq(tile.xCoord + 0.5D, tile.yCoord + 0.5D, tile.zCoord + 0.5D) > 64.0D) {
            player.addChatMessage(new net.minecraft.util.ChatComponentText("Прогрузчик слишком далеко."));
            return;
        }
        tile.enabled = !tile.enabled;
        tile.sync();
        LoaderRecord record = registry.get(tile.serial);
        if (record != null) {
            record.enabled = tile.enabled;
            registry.put(record);
        }
        log(tile.enabled ? "enable" : "disable", tile);
        LoadersJsonExporter.markDirty();
        requestRefresh();
    }

    public void setAdminDisabled(LoaderRecord record, boolean disabled) {
        if (record == null) {
            return;
        }
        record.adminDisabled = disabled;
        registry.put(record);
        if (disabled) {
            release(record.serial);
        }
        TileChunkLoader tile = getTile(record);
        if (tile != null) {
            tile.adminDisabled = disabled;
            tile.setStatus(false, disabled ? "admin" : "");
        }
        log(disabled ? "disable" : "enable", record);
        LoadersJsonExporter.markDirty();
        requestRefresh();
    }

    public void setRemoved(LoaderRecord record) {
        if (record == null) {
            return;
        }
        record.removed = true;
        record.active = false;
        record.reason = "admin";
        release(record.serial);
        registry.put(record);
        TileChunkLoader tile = getTile(record);
        if (tile != null) {
            tile.removed = true;
            tile.setStatus(false, "admin");
        }
        log("disable", record);
        LoadersJsonExporter.markDirty();
        requestRefresh();
    }

    public void transfer(LoaderRecord record, UUID owner, String ownerName) {
        if (record == null) {
            return;
        }
        record.owner = owner;
        record.ownerName = ownerName;
        registry.put(record);
        TileChunkLoader tile = getTile(record);
        if (tile != null) {
            tile.owner = owner;
            tile.ownerName = ownerName;
            tile.sync();
        }
        LoadersJsonExporter.markDirty();
        requestRefresh();
    }

    private TileChunkLoader getTile(LoaderRecord record) {
        WorldServer world = server.worldServerForDimension(record.dim);
        if (world == null || !world.getChunkProvider()
            .chunkExists(record.x >> 4, record.z >> 4)) {
            return null;
        }
        TileEntity tileEntity = world.getTileEntity(record.x, record.y, record.z);
        return tileEntity instanceof TileChunkLoader ? (TileChunkLoader) tileEntity : null;
    }

    private boolean isBlockMissing(LoaderRecord record) {
        WorldServer world = server.worldServerForDimension(record.dim);
        if (world == null || !world.getChunkProvider()
            .chunkExists(record.x >> 4, record.z >> 4)) {
            return false;
        }
        return world.getBlock(record.x, record.y, record.z) != BlockChunkLoader.INSTANCE;
    }

    /**
     * Same as {@link #isBlockMissing(LoaderRecord)}, but loads the registered chunk when needed.
     * A move/duplicate decision must not depend on which chunks happen to be loaded.
     */
    private boolean isBlockMissingForMove(LoaderRecord record) {
        WorldServer world = server.worldServerForDimension(record.dim);
        if (world == null) {
            // The dimension no longer exists, so the old block cannot be there.
            return true;
        }
        return world.getBlock(record.x, record.y, record.z) != BlockChunkLoader.INSTANCE;
    }

    private void log(String action, TileChunkLoader tile) {
        DreamWorldMod.LOG.info(
            "[dreamworld] loader {} serial={} owner={} dim={} x={} y={} z={} variant={}",
            action,
            tile.serial,
            tile.ownerName,
            tile.getWorldObj().provider.dimensionId,
            tile.xCoord,
            tile.yCoord,
            tile.zCoord,
            tile.getVariant()
                .getLabel());
    }

    private void log(String action, LoaderRecord record) {
        DreamWorldMod.LOG.info(
            "[dreamworld] loader {} serial={} owner={} dim={} x={} y={} z={} variant={}",
            action,
            record.serial,
            record.ownerName,
            record.dim,
            record.x,
            record.y,
            record.z,
            record.getVariant()
                .getLabel());
    }

    private static final class ToggleRequest {

        private final EntityPlayerMP player;
        private final int dimension;
        private final int x;
        private final int y;
        private final int z;

        private ToggleRequest(EntityPlayerMP player, int dimension, int x, int y, int z) {
            this.player = player;
            this.dimension = dimension;
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private static final class TicketInfo {

        private final int dimension;
        private final int variant;

        private TicketInfo(int dimension, int variant) {
            this.dimension = dimension;
            this.variant = variant;
        }
    }
}
