package com.trmtgtnh.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import com.trmtgtnh.block.BlockGhostStair;

/**
 * The centre of a face's smooth light is read past a worn stair as past the real one (1.0.2, "the 26.x centre light").
 *
 * <p>
 * <strong>Why this exists.</strong> The game's smooth lighting takes a face's centre light from the cell the face looks
 * into whenever the face is flush with its block, and, for a face inside its block, only when that cell is not a solid
 * cube: {@code BlockModelLighter.prepareQuadAmbientOcclusion} asks {@code isSolidRender()} of the cell's state once,
 * after the four corners (read from 26.1.2's, 26.2's and 26.3's own jars, the one call in that method). From 1.21.2 a
 * state answers that alone, at no square, and a worn stair's ghost keeps the whole cell there ({@link BlockGhostStair}),
 * so a face inside its block beside a worn stair took its centre light from its own cell where beside the real stair
 * it takes the stair's. 1.21.1 asked {@code isSolidRender(level, pos)}, which the ghost answered at its square, and the
 * corners were mended in 1.0.0 (MixinWornStairAoVanilla on 26.3; 26.1.2 and 26.2 ask the corners
 * {@code isViewBlocking(level, pos)}, which the ghost answers at its square). So this one call is answered for a worn
 * stair by {@link BlockGhostStair#solidRenderAt}: never solid, as no stair is. Every other state keeps the game's
 * answer, untouched.
 *
 * <p>
 * The square is the lighter's own {@code scratchPos}, which it has just set to the cell it read the state from
 * ({@code setWithOffset(pos, direction)}, then {@code getBlockState(scratchPos)}), and the getter the method's own
 * level. {@code require = 0}: a game that has moved the call costs a shade at a worn stair's foot, never the game. The
 * harness counts the answers ({@link BlockGhostStair#noteCentreRead}). NeoForge's own lighter, on by default there, asks
 * no centre question; Fabric's renderer asks its own, mended beside it (MixinWornStairCentreLightIndigo).
 */
@Mixin(net.minecraft.client.renderer.block.BlockModelLighter.class)
public abstract class MixinWornStairCentreLight {

    @Shadow
    @Final
    private BlockPos.MutableBlockPos scratchPos;

    @WrapOperation(
        method = "prepareQuadAmbientOcclusion",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;isSolidRender()Z"),
        require = 0)
    private boolean trmt$wornStairCentreAtItsSquare(BlockState state, Operation<Boolean> original,
        @Local(argsOnly = true) BlockAndTintGetter level) {
        if (!(state.getBlock() instanceof BlockGhostStair)) return original.call(state);
        BlockGhostStair.noteCentreRead();
        return BlockGhostStair.solidRenderAt(state, level, scratchPos);
    }
}
