package com.trmtgtnh.network;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraftforge.fml.common.network.simpleimpl.IMessage;
import net.minecraftforge.fml.common.network.simpleimpl.IMessageHandler;
import net.minecraftforge.fml.common.network.simpleimpl.MessageContext;

import com.trmtgtnh.util.MainThread;

import io.netty.buffer.ByteBuf;

/**
 * Client to server: "I have the mod, and here is whether I want to see the overlay."
 *
 * <p>
 * The server sends nothing to a player who has not said this, which is what makes the
 * per-client toggle cost the server nothing while it is off. Not what makes the mod optional
 * on a client, though: a client without it cannot join a server that has it at all, because
 * Forge refuses a client missing a server's blocks and items before any of this is sent.
 */
public class PacketHello implements IMessage {

    private boolean wantsOverlays;

    /**
     * The protocol the sender speaks (0.9.223): written after the switch, so an older server reads the switch and
     * leaves this unread, and read as 1 where a hello from an older client ends at the switch. See
     * TrmtNetwork.PROTOCOL.
     */
    private int protocol = 1;

    /**
     * Whether the sender wants The One Probe to show this mod's lines (0.9.224, TrmtConfig.probeLines): written after
     * the protocol as the protocol was written after the switch, so an older server leaves it unread, and read as on
     * where a hello from an older client ends at the protocol. Not a protocol of its own: nothing else is read
     * differently because of it.
     */
    private boolean probeLines = true;

    /**
     * The format of a server's rules for its players' settings this client reads, 0 for a hello that says none
     * (0.9.229). Said rather than assumed from the protocol, so only a client that can answer is asked for its
     * settings by /trmt clientrules copy; a server too old to read it stops before it. Written after The One Probe's
     * switch, as that was written after the protocol.
     */
    private int clientRules;

    /**
     * The format of a server's wear patterns this client reads, 0 for a hello that says none (trmtr-api 1.1.0):
     * after the client rules byte, so a server too old to read it stops before it, and only a client that says it is
     * sent the server's patterns.
     */
    private int patterns;

    public PacketHello() {}

    public PacketHello(boolean wantsOverlays) {
        this.wantsOverlays = wantsOverlays;
        this.protocol = TrmtNetwork.PROTOCOL;
        this.probeLines = com.trmtgtnh.config.TrmtConfig.probeLines;
        this.clientRules = com.trmtgtnh.util.ClientSettingRules.FORMAT;
        this.patterns = com.trmtgtnh.client.texture.PatternSet.FORMAT;
    }

    @Override
    public void fromBytes(ByteBuf buf) {
        wantsOverlays = buf.readBoolean();
        protocol = buf.readableBytes() >= 4 ? buf.readInt() : 1;
        probeLines = buf.readableBytes() >= 1 ? buf.readBoolean() : true;
        clientRules = buf.readableBytes() >= 1 ? buf.readUnsignedByte() : 0;
        patterns = buf.readableBytes() >= 1 ? buf.readUnsignedByte() : 0;
    }

    @Override
    public void toBytes(ByteBuf buf) {
        buf.writeBoolean(wantsOverlays);
        buf.writeInt(protocol);
        buf.writeBoolean(probeLines);
        buf.writeByte(clientRules);
        buf.writeByte(patterns);
    }

    /** What the hello says of The One Probe's lines. */
    boolean probeLines() {
        return probeLines;
    }

    public static class Handler implements IMessageHandler<PacketHello, IMessage> {

        @Override
        public IMessage onMessage(PacketHello message, MessageContext ctx) {
            final EntityPlayerMP player = ctx.getServerHandler().player;
            if (player == null) return null;
            final boolean wants = message.wantsOverlays;

            // Only what was asked is recorded here. In 1.7.10 this handler runs on the server thread,
            // straight from the connection's queue; the answer, and everything sent because of it, is
            // handed to the end of the tick, in the same line as a reload or /trmt enable handed over
            // from another thread. See TrmtNetwork.answerHello for why it is not decided here.
            TrmtNetwork.rememberWanted(player, wants);
            TrmtNetwork.rememberProtocol(player, message.protocol);
            TrmtNetwork.rememberProbeLines(player, message.probeLines);
            TrmtNetwork.rememberClientRules(player, message.clientRules);
            TrmtNetwork.rememberPatterns(player, message.patterns);
            MainThread.onServer(new Runnable() {

                @Override
                public void run() {
                    TrmtNetwork.answerHello(player);
                }
            });
            return null;
        }

    }
}
