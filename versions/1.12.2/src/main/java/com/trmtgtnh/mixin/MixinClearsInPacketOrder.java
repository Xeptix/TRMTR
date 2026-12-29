package com.trmtgtnh.mixin;

import java.nio.charset.StandardCharsets;

import net.minecraft.client.Minecraft;
import net.minecraft.client.entity.EntityPlayerSP;
import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.SPacketCustomPayload;
import net.minecraft.network.play.server.SPacketJoinGame;
import net.minecraft.network.play.server.SPacketRespawn;
import net.minecraft.network.play.server.SPacketUnloadChunk;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.trmtgtnh.client.ClearsInPacketOrder;
import com.trmtgtnh.client.ClientProxy;

/**
 * The client's clears of its wear and lights, queued as their packets arrive so they keep their place among this mod's
 * own packets (0.9.222).
 *
 * <p>
 * See {@link ClearsInPacketOrder}, which holds what this does and why. At the head, so the run on the network thread
 * is seen - the one that arrives in order with this mod's packets - before vanilla hands the packet on to the client
 * thread and returns by throwing; the second run, on the client thread, is told so and queues nothing.
 *
 * <p>
 * <strong>{@code require = 1}.</strong> Nothing stands behind these: Forge's unload events no longer clear anything,
 * because a clear from there lands out of order with the wear. Without a hook the client keeps a healed chunk's old
 * record and paints it again when the chunk comes back, and paints one dimension's paths onto the next one's chunks
 * at the same coordinates, until the player leaves the server - wrong ground the player cannot correct, which is worse
 * than being told at once. The head of a vanilla packet handler is missing only if the handler itself is, which is a
 * different game from the one this was built for.
 */
@Mixin(NetHandlerPlayClient.class)
public class MixinClearsInPacketOrder {

    /**
     * A join, which also forgets the server's protocol: a join is a new server, or a proxy's move to another without
     * leaving this one, which reaches no tick without a world, so the last server's protocol is forgotten before this
     * one's rules name its own (0.9.229, TrmtNetwork.joinedServer). On both runs a join has: each comes before the
     * hello this world's first tick sends, and so before the rules that answer it. And a login during a visit is a
     * proxy's move to another server, so the last visit is handed back ({@code ClientProxy.joinedServer}, 1.0.2), on
     * the client thread's run alone, so it is asked once.
     */
    @Inject(method = "handleJoinGame", at = @At("HEAD"), require = 1)
    private void trmt$joined(SPacketJoinGame packet, CallbackInfo ci) {
        ClearsInPacketOrder.joined(
            Minecraft.getMinecraft()
                .isCallingFromMinecraftThread(),
            packet.getDimension(),
            ClientProxy::forgetWorld);
        com.trmtgtnh.network.TrmtNetwork.joinedServer();
        if (Minecraft.getMinecraft()
            .isCallingFromMinecraftThread()) ClientProxy.joinedServer();
    }

    /**
     * A server's brand heard, so a proxy that moves this client by a respawn alone (BungeeCord) is a new visit (1.0.2;
     * {@link ClientProxy#heardBrand}). At the tail, which only the client thread's run reaches: the handler hands
     * itself on and returns by throwing first. Optional, unlike the clears above: without it only that switch goes
     * unheard, as before. The brand's words are handed on for the seam's trace (1.0.3, SwitchTrace): at the tail, as
     * the handler has just read them into the player.
     */
    @Inject(method = "handleCustomPayload", at = @At("TAIL"), require = 0)
    private void trmt$brandHeard(SPacketCustomPayload packet, CallbackInfo ci) {
        if ("MC|Brand".equals(packet.getChannelName())) ClientProxy.heardBrand(trmt$brandRead());
    }

    /** The brand's words as the handler read them into the player, as UTF-8, or null when there are none to read. */
    @Unique
    private static byte[] trmt$brandRead() {
        EntityPlayerSP player = Minecraft.getMinecraft().player;
        String brand = player == null ? null : player.getServerBrand();
        return brand == null ? null : brand.getBytes(StandardCharsets.UTF_8);
    }

    /**
     * A respawn, heard only for the seam's trace (1.0.3, SwitchTrace): it starts no visit. At the head, so the player's
     * dimension is still the one the respawn leaves, and on the client thread's run alone, so it is heard once.
     */
    @Inject(method = "handleRespawn", at = @At("HEAD"), require = 0)
    private void trmt$respawnHeard(SPacketRespawn packet, CallbackInfo ci) {
        if (Minecraft.getMinecraft()
            .isCallingFromMinecraftThread()) ClientProxy.heardRespawn(packet.getDimensionID());
    }

    @Inject(method = "handleRespawn", at = @At("HEAD"), require = 1)
    private void trmt$respawned(SPacketRespawn packet, CallbackInfo ci) {
        ClearsInPacketOrder.respawned(
            Minecraft.getMinecraft()
                .isCallingFromMinecraftThread(),
            packet.getDimensionID(),
            ClientProxy::forgetWorld);
    }

    @Inject(method = "processChunkUnload", at = @At("HEAD"), require = 1)
    private void trmt$chunkUnloaded(SPacketUnloadChunk packet, CallbackInfo ci) {
        ClearsInPacketOrder.chunkUnloaded(
            Minecraft.getMinecraft()
                .isCallingFromMinecraftThread(),
            packet.getX(),
            packet.getZ(),
            ClientProxy::forgetChunk);
    }
}
