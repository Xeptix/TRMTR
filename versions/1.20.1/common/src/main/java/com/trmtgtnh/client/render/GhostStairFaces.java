package com.trmtgtnh.client.render;

import java.util.function.BooleanSupplier;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.trmtgtnh.block.BlockGhostStair;

/**
 * The positional face answer beside a worn stair. The game caches by owner state, neighbour state and direction,
 * but worn stairs share one ghost state while the shape of the covered stair depends on the square.
 */
public final class GhostStairFaces {

    private GhostStairFaces() {}

    /** Null leaves ordinary neighbours to the game's cached face test. */
    public static Boolean answer(BlockState owner, BlockGetter level, BlockPos pos, Direction face, BlockPos neighbour) {
        return answer(owner, level, pos, face, neighbour, level.getBlockState(neighbour), () -> false);
    }

    /** Forge supplies its external face test, which runs between skipRendering and canOcclude. */
    public static Boolean answer(BlockState owner, BlockGetter level, BlockPos pos, Direction face, BlockPos neighbour,
        BlockState beside, BooleanSupplier externalHide) {
        if (!(beside.getBlock() instanceof BlockGhostStair)) return null;
        if (owner.skipRendering(beside, face) || externalHide.getAsBoolean()) return Boolean.FALSE;
        if (!beside.canOcclude()) return Boolean.TRUE;
        VoxelShape ownFace = owner.getFaceOcclusionShape(level, pos, face);
        if (ownFace.isEmpty()) return Boolean.TRUE;
        VoxelShape stairFace = beside.getFaceOcclusionShape(level, neighbour, face.getOpposite());
        return Shapes.joinIsNotEmpty(ownFace, stairFace, BooleanOp.ONLY_FIRST);
    }
}
