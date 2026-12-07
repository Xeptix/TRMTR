package com.trmtgtnh.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;

import com.trmtgtnh.block.GhostFamily;

/**
 * Worn ground slows what crosses it as the block it covers does (1.0.2: "Fix both"): worn soul sand keeps its
 * slow on the machine that works out a player's own steps.
 *
 * <p>
 * {@code Entity.getBlockSpeedFactor} asks the block at the feet, then the one below, for its speed, a property of the
 * block alone and asked with no square, and the one ghost answers 1 for every family. So a player crossed worn soul
 * sand at full speed while every mob on the real block stayed slow, and the server, which holds the real soul sand,
 * moved them back. Taken after the call, whatever made it, and changed only where one of the two squares is worn
 * ({@link GhostFamily#speedFactorUnder}); everywhere else the value passes through. On the client alone: a server
 * holds no ghost.
 */
@Mixin(Entity.class)
public abstract class MixinGhostSpeedFactor {

    @Inject(method = "getBlockSpeedFactor", at = @At("RETURN"), cancellable = true)
    private void trmt$speedOfTheSquare(CallbackInfoReturnable<Float> cir) {
        Entity self = (Entity) (Object) this;
        cir.setReturnValue(
            GhostFamily.speedFactorUnder(cir.getReturnValueF(), self.level, self.blockPosition(), new BlockPos(self.getX(), self.getBoundingBox().minY - 0.5000001D, self.getZ())));
    }
}
