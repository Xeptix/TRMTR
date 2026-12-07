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
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.trmtgtnh.block.BlockGhost;
import com.trmtgtnh.block.BlockGhostStair;

/**
 * Sky light through a worn square under ScalableLux is asked of that square - {@link MixinGhostLightScalableLux} for the
 * two questions the sky engine asks on its own, where the reasons are written (1.0.2).
 *
 * <p>
 * {@code calculateLightValue(access, x, y, z, expect)} works a cell's light out again after a change, reading the state
 * at the square its arguments name, and each neighbour's at {@code recalcNeighbourPos}, which it sets the line before;
 * {@code tryPropagateSkylight(level, x, y, z, ...)} carries the sky straight down a column, its {@code y} the cell it has
 * reached as it steps down, and reads the cell above it first (javap, SkyStarLightEngine, every 26.x build). So the
 * square is read from the arguments as they stand at the call, or from that field, and the getter is the access's level
 * or the one handed in. A ghost is answered by its per-square rule, a worn stair's faces by its own shape, anything else
 * by its own state.
 */
@Pseudo
@Mixin(targets = OculusGate.SCALABLELUX_SKY, remap = false)
public abstract class MixinGhostSkyLightScalableLux {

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

    @WrapOperation(
        method = "tryPropagateSkylight",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getLightDampening()I",
            remap = false),
        require = 0,
        remap = false)
    private int trmt$dampeningDownTheColumn(BlockState state, Operation<Integer> original,
        @Local(argsOnly = true) BlockGetter level, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        if (!(state.getBlock() instanceof BlockGhost)) return original.call(state);
        return BlockGhost.dampeningAt(state, level, new BlockPos(x, y, z));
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

    /** The face of the cell above, as the sky comes down into the cell: one above the square the arguments name. */
    @WrapOperation(
        method = "tryPropagateSkylight",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFaceOcclusionShape(Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            ordinal = 0,
            remap = false),
        require = 0,
        remap = false)
    private VoxelShape trmt$faceAboveTheColumn(BlockState state, Direction face, Operation<VoxelShape> original,
        @Local(argsOnly = true) BlockGetter level, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        if (!(state.getBlock() instanceof BlockGhostStair)) return original.call(state, face);
        return BlockGhost.faceShapeAt(state, level, new BlockPos(x, y + 1, z), face);
    }

    /** The face of the cell the sky comes down into: the square the arguments name. */
    @WrapOperation(
        method = "tryPropagateSkylight",
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFaceOcclusionShape(Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            ordinal = 1,
            remap = false),
        require = 0,
        remap = false)
    private VoxelShape trmt$faceDownTheColumn(BlockState state, Direction face, Operation<VoxelShape> original,
        @Local(argsOnly = true) BlockGetter level, @Local(argsOnly = true, ordinal = 0) int x,
        @Local(argsOnly = true, ordinal = 1) int y, @Local(argsOnly = true, ordinal = 2) int z) {
        if (!(state.getBlock() instanceof BlockGhostStair)) return original.call(state, face);
        return BlockGhost.faceShapeAt(state, level, new BlockPos(x, y, z), face);
    }
}
