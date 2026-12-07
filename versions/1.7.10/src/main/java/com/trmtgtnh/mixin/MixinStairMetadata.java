package com.trmtgtnh.mixin;

import net.minecraft.block.BlockStairs;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import com.trmtgtnh.block.GhostStairs;

/**
 * Stops the stair rules reading a wear gradation as a compass bearing.
 *
 * <p>
 * Everything that gives a stair its shape reads metadata, and a worn stair's metadata is its wear
 * gradation rather than its facing. The ghost could answer for itself - and used to, by handing its
 * own three shape methods a wrapped view of the world - but that only ever covered half of it. The
 * other half is the stair <em>next door</em>: an ordinary unworn stair joins into a corner when a
 * neighbour is a stair facing the same way in the same half, and it asks that question itself,
 * through its own copy of the world, about a block it has no reason to think is unusual. A ghost
 * passes the "is it a stair" half, so the comparison came down to a bearing against a gradation and
 * agreed once every four steps of wear. The neighbour rebuilt itself as a corner, lost the quad on
 * the face they share, and got it back four gradations later.
 *
 * <p>
 * Which is why this is a mixin on vanilla's class rather than an override on ours. The block that
 * needs the right answer is not always the block that has been replaced, and nothing on a
 * replacement can reach into a neighbour's reasoning about it.
 *
 * <p>
 * Optional from 1.0.2, each redirect asking for none of its points: it was required, and a mod
 * redirecting the same read stopped the game at its start, where now ours finds no call left to
 * redirect and is skipped. A worn stair then shapes and traces itself through a view that answers
 * its own position with the stair it stands in for ({@code BlockGhostStairs}, {@code
 * GhostStairs.ownView}), so it is never drawn or clicked with the wrong geometry; what only this
 * reaches is the unworn stair next door, which may join a worn one as a corner under such a mod.
 * Each read says it was made ({@code GhostStairs.shapeRead}, {@code traceRead}), which is how the
 * ghost knows the redirect applied and leaves vanilla's answer standing.
 *
 * <p>
 * The redirect form since 1.0.2: where MixinExtras is in the game, as it is in GT New
 * Horizons and wherever UniMixins is, {@link MixinStairMetadataWrapped} wraps the same reads instead,
 * chaining with such a mod rather than giving way to it, so the unworn stair next door is kept right
 * as well. {@link MixinExtrasGate} applies one form or the other, never both. This one stays for a
 * game without MixinExtras, which this mod neither bundles nor requires.
 *
 * <p>
 * The cost outside this mod is a block lookup and a failed type check per metadata read while a
 * stair is being shaped, which happens on the meshing thread during a chunk build. Every stair in
 * the world pays it; none of them notices.
 */
@Mixin(BlockStairs.class)
public class MixinStairMetadata {

    /**
     * The four that decide a stair's shape, all reading through the access they were handed.
     *
     * <p>
     * {@code func_150147_e} sets the base box, {@code func_150145_f} and {@code func_150144_g}
     * decide whether there is a second and a third, and {@code func_150146_f} is the neighbour
     * comparison the other two lean on. Between them they read metadata at the position and at all
     * four horizontal neighbours.
     */
    @Redirect(
        method = { "func_150147_e", "func_150145_f", "func_150144_g", "func_150146_f" },
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/IBlockAccess;getBlockMetadata(III)I"),
        require = 0)
    private int trmt$shapeMetadata(IBlockAccess world, int x, int y, int z) {
        GhostStairs.shapeRead();
        return GhostStairs.metadataAt(world, x, y, z);
    }

    /**
     * And the one that decides what the crosshair is pointing at.
     *
     * <p>
     * Separate because it is handed a {@code World} rather than an {@code IBlockAccess}, which is a
     * different call for the injector even though it is the same method underneath. Left out, a
     * worn stair would be shaped correctly and clicked as though it faced somewhere else: you could
     * break through where there was nothing and miss where there was.
     */
    @Redirect(
        method = "collisionRayTrace",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlockMetadata(III)I"),
        require = 0)
    private int trmt$rayTraceMetadata(World world, int x, int y, int z) {
        GhostStairs.traceRead();
        return GhostStairs.metadataAt(world, x, y, z);
    }
}
