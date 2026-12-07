package com.trmtgtnh.server;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.trmtgtnh.erosion.ErosionEngine;
import com.trmtgtnh.original.FaithfulRecovery;

/**
 * Faithful bone meal checks the nine squares around the target. Eligible worn ground recovers one stage along the
 * healing chain, with each corner recovering on the second use that reaches it.
 *
 * <p>
 * The counts live here, by level and position, rather than in the square's record as the original keeps them in its
 * erosion entry: a count is a moment's state between two applications, and a record written for it would be saved and
 * sent to every client for nothing. Pending uses are discarded when the server stops.
 */
final class FaithfulArea {

    /** Each square's uses so far; server thread only. */
    private static final FaithfulRecovery.Uses<String> USES = new FaithfulRecovery.Uses<String>();

    /** What a tool asks of the area: which ground it acts on, and the one stage it gives a square back. */
    interface Tool {

        /** Whether the tool acts on this ground at all. */
        boolean acts(BlockState ground);

        /** Recovers the square one stage; true when it did. */
        boolean recover(Level level, BlockPos pos);
    }

    private FaithfulArea() {}

    /**
     * Applies a tool to the area around {@code centre}, answering how many squares it recovered. A square outside the
     * loaded world, on ineligible ground or unworn counts nothing.
     */
    static int recover(Level level, BlockPos centre, Tool tool) {
        ErosionEngine engine = ErosionEngine.get();
        int recovered = 0;
        for (int[] square : FaithfulRecovery.area()) {
            BlockPos pos = centre.offset(square[0], 0, square[1]);
            // Asking the world for ground it does not have loaded would generate the chunk, and the area reaches across
            // a chunk's edge.
            if (!com.trmtgtnh.util.Worlds.loaded(level, pos.getX(), pos.getY(), pos.getZ())) continue;
            if (!tool.acts(level.getBlockState(pos))) continue;
            if (!engine.restorable(level, pos.getX(), pos.getY(), pos.getZ())) continue;
            if (!USES.spend(key(level, pos), square[2])) continue;
            if (tool.recover(level, pos)) recovered++;
        }
        return recovered;
    }

    private static String key(Level level, BlockPos pos) {
        return level.dimension()
            .location() + " " + pos.asLong();
    }

    /** Clears pending uses when the server stops. */
    static void forgetAll() {
        USES.clear();
    }
}
