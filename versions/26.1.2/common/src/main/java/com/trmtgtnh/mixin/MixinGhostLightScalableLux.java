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
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.trmtgtnh.block.BlockGhost;
import com.trmtgtnh.block.BlockGhostStair;

/**
 * Light spreading through a worn square under ScalableLux is asked of that square, as under the game's own engines (1.0.2, 's open question after GitHub issue #4).
 *
 * <p>
 * <strong>Why this exists.</strong> ScalableLux replaces the game's light engines with Starlight's
 * ({@code ca.spottedleaf.starlight.common.light}), so {@link MixinGhostBlockLight}, {@link MixinGhostSkyLight} and
 * {@link MixinGhostSkySources} never run under it, and from 1.21.2 its engines ask a state's light dampening alone
 * ({@code BlockState.getLightDampening()}). A ghost's state answers fifteen, the whole block of earth, so a sunk square -
 * which stops no light - held none, and the Sodium family and Indigo, which light a sunk top from its own cell, drew it
 * dark. Read from every ScalableLux build for 26.1.2, 26.2 and 26.3, Fabric and NeoForge (tools/fetch_scalablelux.py , read): the same class, the same two methods and the same call in each. Its 1.21.1 builds ask the game's
 * positional {@code getLightBlock(level, pos)}, which a ghost answers for its square, and need nothing.
 *
 * <p>
 * The square is the engine's own {@code mutablePos1}, which both methods set to the cell they have just read the state
 * from, the line before they ask (javap, StarLightEngine.performLightIncrease and performLightDecrease); the getter is the
 * engine's {@code world}. {@link BlockGhost#dampeningAt} answers: a ghost by its per-square rule, anything else by its
 * own state, untouched. Named by string, {@code @Pseudo} and gated by {@link OculusGate} on ScalableLux's engine being
 * there, so a client without it never sees this; {@code require = 0}, so a ScalableLux that has moved the call cannot
 * stop the game: the harness logs how many worn squares its engines asked, and fails a run that sank squares under it
 * where the answer is nought.
 *
 * <p>
 * <strong>And the faces a worn stair turns to the light.</strong> Where a state occludes and lights by its shape, the
 * engines read the face of its occlusion shape of the state too ({@code getFaceOcclusionShape(Direction)}), which for a
 * worn stair is the whole block of earth's, so no light came into a worn stair's cell and every riser and lower tread
 * drew dark: the 26.3 Fabric dev run with ScalableLux found 87 of 87 worn stairs darker than the air above them with
 * the dampening alone answered. {@link BlockGhost#faceShapeAt} answers a worn stair's face at its square, as
 * MixinGhostBlockLight's faces are. Each method reads three: the cell the light goes into, in two branches (ordinals 0
 * and 2, the square in {@code mutablePos1}), and the cell it comes from (ordinal 1, its {@code fromBlock} at the
 * method's own {@code posX}, {@code posY}, {@code posZ}, read by name from its local variable table, which every 26.x
 * build carries).
 */
@Pseudo
@Mixin(targets = OculusGate.SCALABLELUX_ENGINE, remap = false)
public abstract class MixinGhostLightScalableLux {

    @Shadow(remap = false)
    @Final
    protected BlockPos.MutableBlockPos mutablePos1;

    @Shadow(remap = false)
    @Final
    protected Level world;

    @WrapOperation(
        method = { "performLightIncrease", "performLightDecrease" },
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getLightDampening()I",
            remap = false),
        require = 0,
        remap = false)
    private int trmt$dampeningAtTheSquare(BlockState state, Operation<Integer> original) {
        if (!(state.getBlock() instanceof BlockGhost)) return original.call(state);
        return BlockGhost.dampeningAt(state, this.world, this.mutablePos1);
    }

    @WrapOperation(
        method = { "performLightIncrease", "performLightDecrease" },
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFaceOcclusionShape(Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            ordinal = 0,
            remap = false),
        require = 0,
        remap = false)
    private VoxelShape trmt$faceIntoTheSquare(BlockState state, Direction face, Operation<VoxelShape> original) {
        if (!(state.getBlock() instanceof BlockGhostStair)) return original.call(state, face);
        return BlockGhost.faceShapeAt(state, this.world, this.mutablePos1, face);
    }

    @WrapOperation(
        method = { "performLightIncrease", "performLightDecrease" },
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFaceOcclusionShape(Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            ordinal = 2,
            remap = false),
        require = 0,
        remap = false)
    private VoxelShape trmt$faceIntoTheSquareAgain(BlockState state, Direction face, Operation<VoxelShape> original) {
        if (!(state.getBlock() instanceof BlockGhostStair)) return original.call(state, face);
        return BlockGhost.faceShapeAt(state, this.world, this.mutablePos1, face);
    }

    @WrapOperation(
        method = { "performLightIncrease", "performLightDecrease" },
        at = @At(
            value = "INVOKE",
            target = "Lnet/minecraft/world/level/block/state/BlockState;getFaceOcclusionShape(Lnet/minecraft/core/Direction;)Lnet/minecraft/world/phys/shapes/VoxelShape;",
            ordinal = 1,
            remap = false),
        require = 0,
        remap = false)
    private VoxelShape trmt$faceOutOfTheSquare(BlockState state, Direction face, Operation<VoxelShape> original,
        @Local(name = "posX") int x, @Local(name = "posY") int y, @Local(name = "posZ") int z) {
        if (!(state.getBlock() instanceof BlockGhostStair)) return original.call(state, face);
        return BlockGhost.faceShapeAt(state, this.world, new BlockPos(x, y, z), face);
    }
}
