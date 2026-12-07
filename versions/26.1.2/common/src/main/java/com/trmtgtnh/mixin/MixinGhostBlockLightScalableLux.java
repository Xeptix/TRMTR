package com.trmtgtnh.mixin;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.trmtgtnh.block.BlockGhost;
import com.trmtgtnh.block.BlockGhostStair;

/**
 * Block light through a worn square under ScalableLux, worked out again after a change, is asked of that square - the
 * block light engine's one question of its own, {@code calculateLightValue(access, x, y, z, expect)}, which reads the
 * state at the square its arguments name and each neighbour's at {@code recalcNeighbourPos}, set the line before (javap,
 * BlockStarLightEngine, every 26.x build). The reasons are {@link MixinGhostLightScalableLux}'s (1.0.2).
 */
@Pseudo
@Mixin(targets = OculusGate.SCALABLELUX_BLOCK, remap = false)
public abstract class MixinGhostBlockLightScalableLux {

    @Shadow(remap = false)
    @Final
    protected BlockPos.MutableBlockPos recalcNeighbourPos;

    @WrapOperation(
        method = "calculateLightValue",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getLightDampening()I",
            remap = false),
        require = 0,
        remap = false)
    private int trmt$dampeningWorkedOutAgain(BlockState state, Operation<Integer> original,
        @Local(argsOnly = true) LightChunkGetter access, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        if (!(state.getBlock() instanceof BlockGhost)) return original.call(state);
        return BlockGhost.dampeningAt(state, access.getLevel(), new BlockPos(x, y, z));
    }

    /** A neighbour's face, worked out again: the neighbour at recalcNeighbourPos. */
    @WrapOperation(
        method = "calculateLightValue",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFaceOcclusionShape(Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            ordinal = 0,
            remap = false),
        require = 0,
        remap = false)
    private VoxelShape trmt$neighbourFace(BlockState state, Direction face, Operation<VoxelShape> original,
        @Local(argsOnly = true) LightChunkGetter access) {
        if (!(state.getBlock() instanceof BlockGhostStair)) return original.call(state, face);
        return BlockGhost.faceShapeAt(state, access.getLevel(), this.recalcNeighbourPos, face);
    }

    /** The cell's own face, worked out again: the square its arguments name. */
    @WrapOperation(
        method = "calculateLightValue",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFaceOcclusionShape(Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            ordinal = 1,
            remap = false),
        require = 0,
        remap = false)
    private VoxelShape trmt$ownFace(BlockState state, Direction face, Operation<VoxelShape> original,
        @Local(argsOnly = true) LightChunkGetter access, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        if (!(state.getBlock() instanceof BlockGhostStair)) return original.call(state, face);
        return BlockGhost.faceShapeAt(state, access.getLevel(), new BlockPos(x, y, z), face);
    }
}
