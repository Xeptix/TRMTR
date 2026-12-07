package com.trmtgtnh.client;

import java.util.function.BiFunction;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.Strategy;

import com.trmtgtnh.block.GhostFamily;
import com.trmtgtnh.block.GhostInherit;
import com.trmtgtnh.block.ModBlocks;
import com.trmtgtnh.surface.SurfaceFamily;

/**
 * A chunk section as a level-of-detail mod that keeps its own block table should see it: every ghost replaced by the
 * block it covers (1.0.2: "Fix it in 1.0.2").
 *
 * <p>
 * <strong>Why.</strong> Voxy reads this client's chunks and writes every block state it meets into a table of its own,
 * saved with the world's far terrain by the state's codec. A worn square here is a ghost on the client alone, so the
 * table took {@code trmtgtnh:ghost} states, and once this mod is removed Voxy can no longer read its own save. So the
 * section it is handed has each ghost put back as the block under it, which is also what the square is: the ghost is
 * this mod's picture of worn ground, not a block of the world. Distant Horizons saves its states by name the same way,
 * and since 1.0.2 its plugin hands it this same covered block in place of every ghost it meets
 * ({@link DistantColors#coveredBy}, through {@link #coveredOrStandIn}), coloring the wear through its API instead.
 *
 * <p>
 * <strong>Per square, not per palette entry.</strong> One ghost state stands over many different blocks, so a
 * palette entry cannot be swapped: a section that may hold a ghost is rebuilt square by square into a new container,
 * each ghost square as its own covered block. Not copied: Voxy registers every entry of the palette it is handed, used
 * or not, and a copy keeps the ghost's entry after every ghost square in it is set over (found in game by the harness's
 * voxy part, 1.0.2). A section with no ghost in its palette is handed back as it came, the same object, at the cost of
 * one look at the palette. The section given is never changed: it is the client's own chunk.
 *
 * <p>
 * <strong>Off the game's thread.</strong> Voxy converts on its own worker threads. The covered block is read through
 * {@link GhostInherit#coveredAt} and the family through {@link GhostFamily#familyAt} with no world, both of which go to
 * {@code ClientOverlay}'s reads of the client's wear cache that answer "nothing recorded" where a read races a chunk
 * being dropped, as the mesher threads already ask them. Where nothing is recorded under a square the family's
 * stand-in is given ({@link GhostFamily#standIn}, as {@code GhostInherit.answeringFor} does), and with no family either,
 * dirt: never the ghost, and never another ghost.
 *
 * <p>
 * The callers are each loader's Voxy hook ({@code MixinVoxyIngestCovered} on Fabric, the one loader Voxy has), which
 * {@code VoxyIsHandedTheCoveredBlockTest} holds both halves of, and {@link DistantColors#coveredBy} for Distant
 * Horizons' plugin.
 */
public final class LodBlocks {

    private LodBlocks() {}

    /** What is given where a ghost square has neither a covered block nor a family recorded. */
    static final BlockState NOTHING_RECORDED = Blocks.DIRT.defaultBlockState();

    /**
     * The section at section coordinates ({@code sectionX}, {@code sectionY}, {@code sectionZ}) with every ghost
     * replaced by the block this client records under it: the same container where it holds no ghost, otherwise a copy.
     */
    public static PalettedContainer<BlockState> covered(PalettedContainer<BlockState> states, int sectionX,
        int sectionY, int sectionZ) {
        return covered(states, sectionX, sectionY, sectionZ, GhostInherit::coveredAt);
    }

    /**
     * As {@link #covered(PalettedContainer, int, int, int)}, asking {@code lookup} for the block under each ghost
     * square (given the ghost's block and the square; null where nothing is known).
     */
    public static PalettedContainer<BlockState> covered(PalettedContainer<BlockState> states, int sectionX,
        int sectionY, int sectionZ, BiFunction<Block, BlockPos, BlockState> lookup) {
        if (states == null || !states.maybeHas(LodBlocks::isGhost)) return states;
        // Built afresh, never copied: Voxy registers every entry of the palette it is handed, used or not
        // (WorldConversionFactory.setupLocalPalette), and a copy keeps the ghost's entry after its last cell is set over.
        // A new container's palette holds air and what is set into it, and nothing else.
        PalettedContainer<BlockState> rebuilt = new PalettedContainer<BlockState>(AIR,
            Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY));
        BlockPos.MutableBlockPos square = new BlockPos.MutableBlockPos();
        int baseX = sectionX << 4;
        int baseY = sectionY << 4;
        int baseZ = sectionZ << 4;
        for (int y = 0; y < 16; y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    BlockState here = states.get(x, y, z);
                    if (isGhost(here)) {
                        square.set(baseX + x, baseY + y, baseZ + z);
                        here = coveredOrStandIn(here.getBlock(), square, lookup);
                    }
                    if (here != AIR) rebuilt.getAndSetUnchecked(x, y, z, here);
                }
            }
        }
        return rebuilt;
    }

    /** What a rebuilt section starts as everywhere. */
    private static final BlockState AIR = Blocks.AIR.defaultBlockState();

    /** The block under a ghost square: the one recorded, else its family's stand-in, else dirt; never a ghost. */
    static BlockState coveredOrStandIn(Block ghost, BlockPos square, BiFunction<Block, BlockPos, BlockState> lookup) {
        BlockState covered;
        try {
            covered = lookup.apply(ghost, square);
        } catch (RuntimeException racingAnUnload) {
            covered = null;
        }
        if (covered != null && !isGhost(covered)) return covered;
        SurfaceFamily family = GhostFamily.familyAt(null, square);
        BlockState standIn = family == null ? NOTHING_RECORDED : GhostFamily.standIn(family);
        return standIn == null || isGhost(standIn) ? NOTHING_RECORDED : standIn;
    }

    private static boolean isGhost(BlockState state) {
        return state != null && ModBlocks.isGhost(state.getBlock());
    }
}
