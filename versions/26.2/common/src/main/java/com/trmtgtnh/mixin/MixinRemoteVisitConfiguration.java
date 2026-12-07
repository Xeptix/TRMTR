package com.trmtgtnh.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.trmtgtnh.client.ClientSide;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientConfigurationPacketListenerImpl;
import net.minecraft.client.multiplayer.CommonListenerCookie;
import net.minecraft.network.Connection;

/** Arms a remote visit before configuration packets can move block ids or bind tags. */
@Mixin(ClientConfigurationPacketListenerImpl.class)
public abstract class MixinRemoteVisitConfiguration {

    @Inject(method = "<init>", at = @At("TAIL"))
    private void trmt$beginRemoteVisit(Minecraft client, Connection connection, CommonListenerCookie cookie,
        CallbackInfo callback) {
        if (!connection.isMemoryConnection() && client.getSingleplayerServer() == null)
            ClientSide.trackRemoteConnection(connection);
    }
}
