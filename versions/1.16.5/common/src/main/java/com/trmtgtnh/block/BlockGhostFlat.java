package com.trmtgtnh.block;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;

/**
 * The ghost painted over a square a plugin draws, where nothing lights the square (1.0.2: "squares a plugin draws
 * use a separate stand-in block state"). Forge only; every answer but its states is the ghost's.
 *
 * <p>
 * A block a trmtr-api render hook draws is drawn with no smooth lighting, as 1.7.10 draws it (ApiDraw, "Light").
 * Embeddium 0.3.18 on 1.16.5 Forge chooses smooth or flat once a block, before it asks the model anything at the square:
 * {@code BlockRenderer.getLightingMode} is smooth only where smooth lighting is on, the model's
 * {@code isAmbientOcclusion(BlockState)} says yes and the state's {@code getLightValue(world, pos)} is nought; it asks
 * the model for its data after that (javap, embeddium-0.3.18+mc1.16.5.jar). So the one word that reaches it in time is
 * the state, and this block is that state: the ghost's model says no to smooth lighting for it ({@code
 * GhostModelForge}). A square that glows is already flat there, its light value being more than nought, so this block
 * needs no light of its own and has one state.
 *
 * <p>
 * One state rather than sixteen, and a block of its own rather than a property of the ghost, because of what a client
 * on another build's server does with a state count. Forge numbers block states in block id order from each side's own
 * blocks ({@code GameData$BlockCallbacks.onBake}), and chunks arrive as the server's state ids. A property on the ghost
 * would give a client and a server of different builds different counts for it, and every block numbered after it would
 * be read as another. A block of one state leaves every count as it was: a client of this build on an older server is
 * not handed it, Forge leaving a block only the client has out of that session's registry, so the square keeps the
 * plain ghost ({@link ModBlocks#flatHere}); and an older client on a server of this build stands one of Forge's network
 * dummies in for it, an air block of one state. Never written into a world, as no ghost is: a save holds its name in
 * the registry and nothing else.
 */
public class BlockGhostFlat extends BlockGhost implements BlockGhost.FlatGhost {

    public BlockGhostFlat() {
        super(false);
    }

    /** No {@link BlockGhost#LIGHT}: one state, lit by nothing of its own. */
    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {}
}
