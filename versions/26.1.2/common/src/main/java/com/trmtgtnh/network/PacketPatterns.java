package com.trmtgtnh.network;

import net.minecraft.server.level.ServerPlayer;

import com.trmtgtnh.Client;
import com.trmtgtnh.Trmt;
import com.trmtgtnh.client.texture.PatternSet;
import com.trmtgtnh.util.MainThread;

import io.netty.buffer.ByteBuf;

/**
 * Server to client: every wear pattern this server's data files define (trmtr-api 1.1.0, "Server sends it"), at
 * join with its other rules and again whenever its data is read again, so every visitor draws the patterns the server
 * knows. Sent only to a client whose hello said it reads them; a set that does not read as a whole one arrives as
 * nothing, and the client keeps drawing with its own.
 */
public class PacketPatterns implements Message {

    private byte[] bytes;

    public PacketPatterns() {}

    public PacketPatterns(byte[] bytes) {
        this.bytes = bytes;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        if (buf.readableBytes() < 4) return;
        int length = buf.readInt();
        if (length < 0 || length > PatternSet.MAX_COMPRESSED || length > buf.readableBytes()) return;
        bytes = new byte[length];
        buf.readBytes(bytes);
    }

    @Override
    public void toBytes(ByteBuf buf) {
        byte[] out = bytes == null ? new byte[0] : bytes;
        buf.writeInt(out.length);
        buf.writeBytes(out);
    }

    /** The set this packet carries, or null for bytes that are not one; an empty set for a server with none. */
    PatternSet set() {
        if (bytes == null) return null;
        if (bytes.length == 0) return PatternSet.EMPTY;
        try {
            return PatternSet.decode(bytes);
        } catch (IllegalArgumentException unreadable) {
            Trmt.LOG.warn("This server's wear patterns could not be read; drawing with your own", unreadable);
            return null;
        }
    }

    public static class Handler implements Receiver<PacketPatterns> {

        @Override
        public void onMessage(final PacketPatterns message, ServerPlayer from) {
            final PatternSet set = message.set();
            if (set == null) return;
            MainThread.onClient(new Runnable() {

                @Override
                public void run() {
                    Client.installServerPatterns(set);
                }
            });
        }
    }
}
