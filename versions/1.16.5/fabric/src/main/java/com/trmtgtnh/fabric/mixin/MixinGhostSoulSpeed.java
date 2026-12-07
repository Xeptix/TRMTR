package com.trmtgtnh.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;

import com.trmtgtnh.block.GhostFamily;

/**
 * Soul Speed counts worn soul sand as soul sand (1.0.2: "Fix both"). {@code LivingEntity.onSoulSpeedBlock} asks
 * the block below for the soul speed tag, which a ghost is never in, so a player wearing Soul Speed lost it on worn
 * soul sand on their own machine, which works out their steps. Taken after the call and changed only where the square
 * below is worn ({@link GhostFamily#soulSpeedUnder}). On the client alone: a server holds no ghost.
 */
@Mixin(LivingEntity.class)
public abstract class MixinGhostSoulSpeed {

    @Inject(method = "onSoulSpeedBlock", at = @At("RETURN"), cancellable = true)
    private void trmt$soulSpeedOfTheSquare(CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity) (Object) this;
        cir.setReturnValue(GhostFamily.soulSpeedUnder(cir.getReturnValueZ(), self.level, new BlockPos(self.getX(), self.getBoundingBox().minY - 0.5000001D, self.getZ())));
    }
}
