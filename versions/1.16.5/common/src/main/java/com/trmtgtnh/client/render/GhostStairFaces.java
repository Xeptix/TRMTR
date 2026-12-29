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
 * Worn stairs share a block state but supply the covered stair's shape at each square.
 * Answering before the state-pair cache keeps one stair's shape from hiding a face beside another.
 */
public final class GhostStairFaces {

    private GhostStairFaces() {}

    /** Null leaves other neighbours to the regular face test. */
    public static Boolean answer(BlockState owner, BlockGetter level, BlockPos pos, Direction face) {
        BlockPos neighbour = pos.relative(face);
        BlockState neighbourState = level.getBlockState(neighbour);
        if (!(neighbourState.getBlock() instanceof BlockGhostStair)) return null;
        if (owner.skipRendering(neighbourState, face)) return Boolean.FALSE;
        if (!neighbourState.canOcclude()) return Boolean.TRUE;
        VoxelShape ownFace = owner.getFaceOcclusionShape(level, pos, face);
        VoxelShape stairFace = neighbourState.getFaceOcclusionShape(level, neighbour, face.getOpposite());
        return Shapes.joinIsNotEmpty(ownFace, stairFace, BooleanOp.ONLY_FIRST);
    }
}
