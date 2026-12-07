package com.trmtgtnh.mixin;

import net.minecraft.block.BlockStairs;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.trmtgtnh.block.GhostStairs;

/**
 * {@link MixinStairMetadata} wrapped rather than redirected, where MixinExtras is in the game (1.0.2;
 * ).
 *
 * <p>
 * The same five reads in the same methods, answered the same way: the stair rules read a worn stair's metadata as the
 * stair it stands in for, never as its wear gradation, so an unworn stair next door joins it into a corner only as it
 * would join the real stair, and the crosshair meets the stair's own boxes. What the wrap adds is the other mod. A
 * redirect of a read another mod already redirects finds no call left and is skipped ({@code require = 0}), and
 * then only the worn stair itself is kept right, through its own view ({@code GhostStairs.ownView}); the unworn stair
 * next door may join it as a corner. A wrap chains instead: the other mod's hook still makes the read, and its answer
 * is the one kept on every square but a worn stair's ({@code GhostStairs.metadataSeen}). It is how the ports hold the
 * same reads (1.12.2's {@code MixinStairNeighbours}, wrapped on every loader from 1.21.1).
 *
 * <p>
 * Applied only where MixinExtras' classes are in the game, which GT New Horizons and UniMixins carry, and then in place
 * of the redirect form, never beside it ({@link MixinExtrasGate}): both would answer each read twice. Nothing is
 * bundled and nothing new is required; a game without MixinExtras keeps the redirect it had. Each read still says it
 * was made ({@code GhostStairs.shapeRead}, {@code traceRead}), which is how the worn stair knows a hook applied and
 * leaves vanilla's answer standing. Asking for none of its points, as the redirect form does, so a mod that rewrites
 * these methods whole stops nothing at the game's start.
 */
@Mixin(BlockStairs.class)
public class MixinStairMetadataWrapped {

    /** The four reads that decide a stair's shape: {@link MixinStairMetadata}'s, the same methods and call. */
    @WrapOperation(
        method = { "func_150147_e", "func_150145_f", "func_150144_g", "func_150146_f" },
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/IBlockAccess;getBlockMetadata(III)I"),
        require = 0)
    private int trmt$shapeMetadata(IBlockAccess world, int x, int y, int z, Operation<Integer> original) {
        GhostStairs.shapeRead();
        return GhostStairs.metadataSeen(original.call(world, x, y, z), world, x, y, z);
    }

    /** And the ray trace's, handed a {@code World}, which is a different call for the injector. */
    @WrapOperation(
        method = "collisionRayTrace",
        at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlockMetadata(III)I"),
        require = 0)
    private int trmt$rayTraceMetadata(World world, int x, int y, int z, Operation<Integer> original) {
        GhostStairs.traceRead();
        return GhostStairs.metadataSeen(original.call(world, x, y, z), world, x, y, z);
    }
}
