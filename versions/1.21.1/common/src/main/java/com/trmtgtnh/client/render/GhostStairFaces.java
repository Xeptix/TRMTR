package com.trmtgtnh.client.render;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.trmtgtnh.block.BlockGhostStair;

/**
 * The positional face answer beside a worn stair. The game caches its answer by owner state, neighbour state and
 * direction, but every worn stair shares one ghost state while its covered stair's shape depends on the square.
 * Answering here, before that cache, keeps one stair's solid side from hiding the open side of another.
 */
public final class GhostStairFaces {

    private GhostStairFaces() {}

    /** Null leaves ordinary neighbours to the game's cached face test. */
    public static Boolean answer(BlockState owner, BlockGetter level, BlockPos pos, Direction face,
        BlockPos neighbour) {
        BlockState neighbourState = level.getBlockState(neighbour);
        if (!(neighbourState.getBlock() instanceof BlockGhostStair)) return null;
        if (owner.skipRendering(neighbourState, face)) return Boolean.FALSE;
        VoxelShape ownFace = owner.getFaceOcclusionShape(level, pos, face);
        if (ownFace.isEmpty()) return Boolean.TRUE;
        VoxelShape stairFace = neighbourState.getFaceOcclusionShape(level, neighbour, face.getOpposite());
        return Boolean.valueOf(Shapes.joinIsNotEmpty(ownFace, stairFace, BooleanOp.ONLY_FIRST));
    }
}
