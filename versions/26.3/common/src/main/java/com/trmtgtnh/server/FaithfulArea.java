package com.trmtgtnh.server;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import com.trmtgtnh.erosion.ErosionEngine;
import com.trmtgtnh.original.FaithfulRecovery;

/**
 * Faithful bone meal and the Faithful brush recovering an area, as the original's 0.6 does: the nine squares of
 * {@link FaithfulRecovery#area}, each the tool acts on and that is worn recovered one stage along the healing chain, a
 * corner only on the second use that reaches it. Shared by {@code ServerEvents.boneMealed} and
 * {@link FaithfulBrush#used}, which say which ground their tool acts on and how a square is mended.
 *
 * <p>
 * The counts live here, by level and position, rather than in the square's record as the original keeps them in its
 * erosion entry: a count is a moment's state between two applications, and a record written for it would be saved and
 * sent to every client for nothing. So a corner reached once before the server stops waits one use more after it.
 */
public final class FaithfulArea {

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
     * loaded world, not the tool's ground or not worn is passed by and counts nothing; with {@code skipOccupied}, as
     * the brush asks, so is a square a living creature stands on.
     */
    static int recover(Level level, BlockPos centre, boolean skipOccupied, Tool tool) {
        ErosionEngine engine = ErosionEngine.get();
        int recovered = 0;
        for (int[] square : FaithfulRecovery.area()) {
            BlockPos pos = centre.offset(square[0], 0, square[1]);
            // Asking the world for ground it does not have loaded would generate the chunk, and the area reaches across
            // a chunk's edge.
            if (!com.trmtgtnh.util.Worlds.loaded(level, pos.getX(), pos.getY(), pos.getZ())) continue;
            if (!tool.acts(level.getBlockState(pos))) continue;
            if (!engine.restorable(level, pos.getX(), pos.getY(), pos.getZ())) continue;
            if (skipOccupied && occupied(level, pos)) continue;
            if (!USES.spend(key(level, pos), square[2])) continue;
            if (tool.recover(level, pos)) recovered++;
        }
        return recovered;
    }

    /**
     * Whether a living creature that is not a spectator is in the square or within {@link
     * FaithfulRecovery#OCCUPIED_ABOVE} above it: the block's box stretched up by that much, as the original's brush
     * asks.
     */
    static boolean occupied(Level level, BlockPos pos) {
        AABB box = new AABB(
            pos.getX(),
            pos.getY(),
            pos.getZ(),
            pos.getX() + 1.0D,
            pos.getY() + 1.0D + FaithfulRecovery.OCCUPIED_ABOVE,
            pos.getZ() + 1.0D);
        return !level.getEntitiesOfClass(LivingEntity.class, box, creature -> !creature.isSpectator())
            .isEmpty();
    }

    private static String key(Level level, BlockPos pos) {
        return level.dimension()
            .identifier() + " " + pos.asLong();
    }

    /** Forgets every square's count: a world unloaded, or a test starting clean. */
    public static void forgetAll() {
        USES.clear();
    }
}
