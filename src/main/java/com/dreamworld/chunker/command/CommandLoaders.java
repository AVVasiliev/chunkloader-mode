package com.dreamworld.chunker.command;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

import net.minecraft.command.CommandBase;
import net.minecraft.command.ICommandSender;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.server.MinecraftServer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraft.util.MovingObjectPosition;
import net.minecraft.util.Vec3;

import com.dreamworld.chunker.DreamWorldMod;
import com.dreamworld.chunker.block.TileChunkLoader;
import com.dreamworld.chunker.chunk.ChunkLoaderManager;
import com.dreamworld.chunker.export.LoadersJsonExporter;
import com.dreamworld.chunker.registry.LoaderRecord;
import com.dreamworld.chunker.registry.LoaderRegistry;
import com.dreamworld.chunker.util.LoaderVariant;
import com.mojang.authlib.GameProfile;

public class CommandLoaders extends CommandBase {

    @Override
    public String getCommandName() {
        return "loaders";
    }

    @Override
    public String getCommandUsage(ICommandSender sender) {
        return "/loaders [list|info|give|disable|enable|remove|transfer|tp]";
    }

    @Override
    public int getRequiredPermissionLevel() {
        return 0;
    }

    @Override
    public void processCommand(ICommandSender sender, String[] args) {
        if (args.length == 0) {
            listOwn(sender);
            return;
        }
        String sub = args[0].toLowerCase(Locale.ROOT);
        switch (sub) {
            case "list":
                if (!requireOp(sender)) {
                    return;
                }
                listAll(sender, args.length >= 2 ? args[1] : null);
                return;
            case "info":
                if (!requireOp(sender)) {
                    return;
                }
                showInfo(sender);
                return;
            case "give":
                if (!requireOp(sender)) {
                    return;
                }
                give(sender, args);
                return;
            case "disable":
            case "enable":
                if (!requireOp(sender)) {
                    return;
                }
                setDisabled(sender, args, sub.equals("disable"));
                return;
            case "remove":
                if (!requireOp(sender)) {
                    return;
                }
                remove(sender, args);
                return;
            case "transfer":
                if (!requireOp(sender)) {
                    return;
                }
                transfer(sender, args);
                return;
            case "tp":
                if (!requireOp(sender)) {
                    return;
                }
                teleport(sender, args);
                return;
            default:
                message(sender, EnumChatFormatting.RED + getCommandUsage(sender));
        }
    }

    private boolean requireOp(ICommandSender sender) {
        if (sender.canCommandSenderUseCommand(2, "loaders")) {
            return true;
        }
        message(sender, EnumChatFormatting.RED + "Недостаточно прав.");
        return false;
    }

    private LoaderRegistry getRegistry() {
        return LoaderRegistry.get(MinecraftServer.getServer());
    }

    private void listOwn(ICommandSender sender) {
        if (!(sender instanceof EntityPlayerMP)) {
            message(sender, "Используйте /loaders list.");
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) sender;
        LoaderRegistry registry = getRegistry();
        int count = 0;
        for (LoaderRecord record : registry.getSortedRecords()) {
            if (player.getUniqueID()
                .equals(record.owner)) {
                message(sender, format(record));
                count++;
            }
        }
        if (count == 0) {
            message(sender, "У вас нет прогрузчиков.");
        }
    }

    private void listAll(ICommandSender sender, String playerName) {
        LoaderRegistry registry = getRegistry();
        int count = 0;
        for (LoaderRecord record : registry.getSortedRecords()) {
            if (playerName == null || playerName.equalsIgnoreCase(record.ownerName)) {
                message(sender, format(record));
                count++;
            }
        }
        if (count == 0) {
            message(sender, "Прогрузчики не найдены.");
        }
    }

    private void showInfo(ICommandSender sender) {
        if (!(sender instanceof EntityPlayerMP)) {
            message(sender, "Команда доступна только игроку.");
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) sender;
        Vec3 start = Vec3.createVectorHelper(player.posX, player.posY + player.getEyeHeight(), player.posZ);
        Vec3 look = player.getLookVec();
        Vec3 end = start.addVector(look.xCoord * 8.0D, look.yCoord * 8.0D, look.zCoord * 8.0D);
        MovingObjectPosition hit = player.worldObj.rayTraceBlocks(start, end);
        if (hit == null || hit.typeOfHit != MovingObjectPosition.MovingObjectType.BLOCK) {
            message(sender, "Вы не смотрите на прогрузчик.");
            return;
        }
        TileEntity tileEntity = player.worldObj.getTileEntity(hit.blockX, hit.blockY, hit.blockZ);
        if (!(tileEntity instanceof TileChunkLoader)) {
            message(sender, "Вы не смотрите на прогрузчик.");
            return;
        }
        LoaderRecord record = getRegistry().get(((TileChunkLoader) tileEntity).serial);
        if (record == null) {
            message(sender, "Прогрузчик не найден в реестре.");
            return;
        }
        message(sender, format(record));
    }

    private void give(ICommandSender sender, String[] args) {
        if (args.length < 3) {
            message(sender, "Использование: /loaders give <player> <1x1|3x3|5x5|7x7> [count]");
            return;
        }
        EntityPlayerMP target = MinecraftServer.getServer()
            .getConfigurationManager()
            .func_152612_a(args[1]);
        if (target == null) {
            message(sender, "Игрок должен быть онлайн: " + args[1]);
            return;
        }
        LoaderVariant variant = LoaderVariant.byName(args[2]);
        if (variant == null) {
            message(sender, "Неизвестный вариант: " + args[2]);
            return;
        }
        int count = 1;
        if (args.length >= 4) {
            try {
                count = Integer.parseInt(args[3]);
            } catch (NumberFormatException exception) {
                message(sender, "Количество должно быть числом.");
                return;
            }
        }
        count = Math.max(1, Math.min(count, 64));

        LoaderRegistry registry = getRegistry();
        for (int i = 0; i < count; i++) {
            long serial = registry.allocateSerial();
            ItemStack stack = new ItemStack(DreamWorldMod.chunkLoader, 1, variant.getMeta());
            NBTTagCompound tag = new NBTTagCompound();
            tag.setLong("serial", serial);
            tag.setInteger("variant", variant.getMeta());
            tag.setString(
                "owner",
                target.getUniqueID()
                    .toString());
            tag.setString("ownerName", target.getCommandSenderName());
            stack.setTagCompound(tag);

            if (!target.inventory.addItemStackToInventory(stack)) {
                target.entityDropItem(stack, 0.5F);
            }
            message(
                sender,
                "Выдан прогрузчик serial=" + serial
                    + " ("
                    + variant.getLabel()
                    + ") игроку "
                    + target.getCommandSenderName());
        }
        LoadersJsonExporter.markDirty();
    }

    private void setDisabled(ICommandSender sender, String[] args, boolean disabled) {
        if (args.length < 2) {
            message(sender, "Использование: /loaders " + (disabled ? "disable" : "enable") + " <player|serial>");
            return;
        }
        LoaderRegistry registry = getRegistry();
        ChunkLoaderManager manager = ChunkLoaderManager.get();
        int count = 0;
        Long serial = parseSerial(args[1]);
        if (serial != null) {
            LoaderRecord record = registry.get(serial);
            if (record != null) {
                manager.setAdminDisabled(record, disabled);
                count = 1;
            }
        } else {
            for (LoaderRecord record : registry.getSortedRecords()) {
                if (args[1].equalsIgnoreCase(record.ownerName)) {
                    manager.setAdminDisabled(record, disabled);
                    count++;
                }
            }
        }
        message(sender, "Обновлено прогрузчиков: " + count);
    }

    private void remove(ICommandSender sender, String[] args) {
        if (args.length < 2) {
            message(sender, "Использование: /loaders remove <serial>");
            return;
        }
        Long serial = parseSerial(args[1]);
        if (serial == null) {
            message(sender, "Некорректный serial.");
            return;
        }
        LoaderRecord record = getRegistry().get(serial);
        if (record == null) {
            message(sender, "Прогрузчик не найден.");
            return;
        }
        ChunkLoaderManager.get()
            .setRemoved(record);
        message(sender, "Прогрузчик serial=" + serial + " снят с учёта.");
    }

    private void transfer(ICommandSender sender, String[] args) {
        if (args.length < 3) {
            message(sender, "Использование: /loaders transfer <serial> <player>");
            return;
        }
        Long serial = parseSerial(args[1]);
        if (serial == null) {
            message(sender, "Некорректный serial.");
            return;
        }
        LoaderRecord record = getRegistry().get(serial);
        if (record == null) {
            message(sender, "Прогрузчик не найден.");
            return;
        }
        EntityPlayerMP target = MinecraftServer.getServer()
            .getConfigurationManager()
            .func_152612_a(args[2]);
        UUID owner;
        String ownerName;
        if (target != null) {
            owner = target.getUniqueID();
            ownerName = target.getCommandSenderName();
        } else {
            GameProfile profile = MinecraftServer.getServer()
                .func_152358_ax()
                .func_152655_a(args[2]);
            if (profile != null && profile.getId() != null) {
                owner = profile.getId();
                ownerName = profile.getName();
            } else {
                owner = offlineUuid(args[2]);
                ownerName = args[2];
            }
        }
        ChunkLoaderManager.get()
            .transfer(record, owner, ownerName);
        message(sender, "Прогрузчик serial=" + serial + " передан игроку " + ownerName);
    }

    private void teleport(ICommandSender sender, String[] args) {
        if (!(sender instanceof EntityPlayerMP)) {
            message(sender, "Команда доступна только игроку.");
            return;
        }
        if (args.length < 2) {
            message(sender, "Использование: /loaders tp <serial>");
            return;
        }
        Long serial = parseSerial(args[1]);
        if (serial == null) {
            message(sender, "Некорректный serial.");
            return;
        }
        LoaderRecord record = getRegistry().get(serial);
        if (record == null) {
            message(sender, "Прогрузчик не найден.");
            return;
        }
        EntityPlayerMP player = (EntityPlayerMP) sender;
        if (player.dimension != record.dim) {
            player.travelToDimension(record.dim);
        }
        player.setPositionAndUpdate(record.x + 0.5D, record.y + 1.0D, record.z + 0.5D);
        message(sender, "Телепорт к прогрузчику serial=" + serial);
    }

    private Long parseSerial(String value) {
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            return null;
        }
    }

    private UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    private String format(LoaderRecord record) {
        String status = record.active ? EnumChatFormatting.GREEN + "active"
            : EnumChatFormatting.RED + (record.reason == null || record.reason.isEmpty() ? "inactive" : record.reason);
        return EnumChatFormatting.YELLOW + "#"
            + record.serial
            + EnumChatFormatting.RESET
            + " "
            + record.ownerName
            + " "
            + record.getVariant()
                .getLabel()
            + " ("
            + record.getChunks()
            + " chunks) dim="
            + record.dim
            + " ["
            + record.x
            + ", "
            + record.y
            + ", "
            + record.z
            + "] "
            + status;
    }

    private void message(ICommandSender sender, String text) {
        sender.addChatMessage(new ChatComponentText(text));
    }

    @SuppressWarnings("rawtypes")
    @Override
    public List addTabCompletionOptions(ICommandSender sender, String[] args) {
        if (args.length == 1) {
            return getListOfStringsMatchingLastWord(
                args,
                "list",
                "info",
                "give",
                "disable",
                "enable",
                "remove",
                "transfer",
                "tp");
        }
        if (args.length == 2 && (args[0].equalsIgnoreCase("disable") || args[0].equalsIgnoreCase("enable"))) {
            List<String> players = new ArrayList<>();
            for (Object object : MinecraftServer.getServer()
                .getConfigurationManager().playerEntityList) {
                if (object instanceof EntityPlayerMP) {
                    players.add(((EntityPlayerMP) object).getCommandSenderName());
                }
            }
            return getListOfStringsMatchingLastWord(args, players.toArray(new String[0]));
        }
        if (args.length == 3 && args[0].equalsIgnoreCase("give")) {
            return getListOfStringsMatchingLastWord(args, "1x1", "3x3", "5x5", "7x7");
        }
        return null;
    }
}
