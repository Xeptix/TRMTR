package com.trmtgtnh.fabric.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

import com.trmtgtnh.block.BlockGhostStair;

/**
 * {@code MixinWornStairCentreLight}'s answer, asked where Fabric API's own renderer asks it (1.0.2, "the 26.x centre light").
 *
 * <p>
 * Under Fabric API a chunk's blocks are lit by Indigo's {@code AoCalculator}, whose own face reading
 * ({@code computeFace}) takes a face's centre light from the cell it looks into only when the face is on its block's
 * side and that cell's state is not {@code isSolidRender()} - one call, after the corners (read from
 * fabric-renderer-indigo 8.1.5, 9.1.4 and 9.1.24, the Fabric API builds of 26.1.2, 26.2 and 26.3). A worn stair's
 * state says it is a solid cube, which no stair is, so a face beside one took its own cell's light where beside the real
 * stair it takes the stair's. Answered for a worn stair at its square by {@link BlockGhostStair#solidRenderAt}; every
 * other state keeps Indigo's answer. The square is the calculator's {@code searchPos}, which it has just set to the cell
 * it read the state from, and the getter its {@code level}. Indigo's vanilla mode asks the game's own lighter, mended
 * there.
 *
 * <p>
 * Named by its class name, as Indigo is Fabric API's implementation and is named nowhere at compile time, and
 * {@code require = 0}: a Fabric API that has moved this costs a shade, never the game. The method is named with its
 * descriptor: Indigo has two {@code computeFace} methods, a bare name selects the first, which asks no
 * {@code isSolidRender()}, and {@code require = 0} hid that: under a bare name the wrap was never asked in a game.
 */
@Mixin(targets = "net.fabricmc.fabric.impl.client.indigo.renderer.aocalc.AoCalculator")
public abstract class MixinWornStairCentreLightIndigo {

    @Shadow
    private BlockAndTintGetter level;

    @Shadow
    @Final
    private BlockPos.MutableBlockPos searchPos;

    @WrapOperation(
        method = "computeFace(Lnet/fabricmc/fabric/impl/client/indigo/renderer/aocalc/AoFaceData;Lnet/minecraft/core/Direction;ZLnet/minecraft/core/Direction;)V",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/block/state/BlockState;isSolidRender()Z"),
        require = 0)
    private boolean trmt$wornStairCentreAtItsSquare(BlockState state, Operation<Boolean> original) {
        if (!(state.getBlock() instanceof BlockGhostStair)) return original.call(state);
        BlockGhostStair.noteCentreRead();
        return BlockGhostStair.solidRenderAt(state, level, searchPos);
    }
}
