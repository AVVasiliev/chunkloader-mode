package com.dreamworld.chunker.network;

import net.minecraft.entity.player.EntityPlayerMP;

import com.dreamworld.chunker.chunk.ChunkLoaderManager;

import cpw.mods.fml.common.network.simpleimpl.IMessage;
import cpw.mods.fml.common.network.simpleimpl.IMessageHandler;
import cpw.mods.fml.common.network.simpleimpl.MessageContext;
import io.netty.buffer.ByteBuf;

public class PacketToggleLoader implements IMessage {

    private int x;
    private int y;
    private int z;

    public PacketToggleLoader() {}

    public PacketToggleLoader(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        x = buf.readInt();
        y = buf.readInt();
        z = buf.readInt();
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeInt(x);
        buf.writeInt(y);
        buf.writeInt(z);
    }

    public static class Handler implements IMessageHandler<PacketToggleLoader, IMessage> {

        @Override
        public IMessage onMessage(PacketToggleLoader message, MessageContext ctx) {
            EntityPlayerMP player = ctx.getServerHandler().playerEntity;
            if (player != null) {
                ChunkLoaderManager.submitToggle(player, player.dimension, message.x, message.y, message.z);
            }
            return null;
        }
    }
}
