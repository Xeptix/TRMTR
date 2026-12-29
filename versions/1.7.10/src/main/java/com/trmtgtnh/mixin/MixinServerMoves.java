package com.trmtgtnh.mixin;

import net.minecraft.client.network.NetHandlerPlayClient;
import net.minecraft.network.play.server.S01PacketJoinGame;
import net.minecraft.network.play.server.S07PacketRespawn;
import net.minecraft.network.play.server.S3FPacketCustomPayload;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.trmtgtnh.client.ClientProxy;

/**
 * A proxy moving this client to another server is a new visit (1.0.2): the last server's rules and wear handed back
 * and the new one told hello, where until then the visit outlived the switch and the new server sent nothing until the
 * client reconnected. A login during a visit is one such move; a second brand in one connection is the other, a proxy
 * that switches by a respawn alone, as BungeeCord does ({@link ClientProxy#joinedServer},
 * {@link ClientProxy#heardBrand}).
 *
 * <p>
 * At the head: this game handles every packet on the client thread, once. Optional, both: without them only a proxy's
 * switch goes unheard, as before, and a game that cannot take them still starts.
 */
@Mixin(NetHandlerPlayClient.class)
public class MixinServerMoves {

    @Inject(method = "handleJoinGame", at = @At("HEAD"), require = 0)
    private void trmt$joined(S01PacketJoinGame packet, CallbackInfo ci) {
        ClientProxy.joinedServer();
    }

    @Inject(method = "handleCustomPayload", at = @At("HEAD"), require = 0)
    private void trmt$brandHeard(S3FPacketCustomPayload packet, CallbackInfo ci) {
        if ("MC|Brand".equals(packet.func_149169_c())) ClientProxy.heardBrand(packet.func_149168_d());
    }

    /** A respawn, heard only for the seam's trace (1.0.3, SwitchTrace): it starts no visit. */
    @Inject(method = "handleRespawn", at = @At("HEAD"), require = 0)
    private void trmt$respawnHeard(S07PacketRespawn packet, CallbackInfo ci) {
        ClientProxy.heardRespawn(packet.func_149082_c());
    }
}
