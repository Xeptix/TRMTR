package com.trmtgtnh.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundCustomPayloadPacket;
import net.minecraft.network.protocol.game.ClientboundRespawnPacket;

import com.trmtgtnh.client.ClientSide;

/**
 * A server's brand heard, so a proxy that moves this client by a respawn alone (BungeeCord before 1.20.2) is a
 * new visit (1.0.2): see {@link ClientSide#heardBrand}. At the tail, because the handler first hands itself to
 * the client thread and returns by throwing: only the run on the client thread reaches here. Optional: without
 * it only that switch goes unheard, as before. The Forge module has the same hook - a mixin that names a
 * method is written into a refmap in one loader's names and the other refuses it. The brand's words are handed on
 * as the game's own handler read them, which it keeps on the player, for the seam's trace (1.0.3).
 */
@Mixin(ClientPacketListener.class)
public class MixinServerBrandHeard {

    @Inject(method = "handleCustomPayload", at = @At("TAIL"), require = 0)
    private void trmt$brandHeard(ClientboundCustomPayloadPacket packet, CallbackInfo callback) {
        if (ClientboundCustomPayloadPacket.BRAND.equals(packet.getIdentifier()))
            ClientSide.heardBrand(Minecraft.getInstance().player.getServerBrand());
    }

    /** A respawn, heard only for the seam's trace (1.0.3, SwitchTrace): it starts no visit. */
    @Inject(method = "handleRespawn", at = @At("HEAD"), require = 0)
    private void trmt$respawnHeard(ClientboundRespawnPacket packet, CallbackInfo callback) {
        ClientSide.heardRespawn(packet.getDimension());
    }
}
