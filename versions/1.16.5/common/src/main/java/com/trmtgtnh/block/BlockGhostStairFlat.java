package com.trmtgtnh.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * The worn stair's ghost over a square a plugin draws, where nothing lights the square: the worn stair's
 * occlusion and light figures, with the one state of {@link BlockGhostFlat} and for the same reasons. Forge only.
 */
public class BlockGhostStairFlat extends BlockGhostStair implements BlockGhost.FlatGhost {

    /** No {@link BlockGhost#LIGHT}: one state, lit by nothing of its own. */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {}
}
