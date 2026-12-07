package com.trmtgtnh.block;

import java.util.Queue;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Which squares a plugin draws, as the chunk builds found them, and which squares stand on the wrong ghost for it
 * (1.0.2, see {@link BlockGhostFlat}).
 *
 * <p>
 * Whether a plugin draws a square is the plugin's answer, given only when the square is built: its render hook is asked
 * with the square's record and what it covers, and may answer differently for the same square from one build to the
 * next. So the build is where it is heard. {@link #built} is told the answer by every build of a ghost, on the builder's
 * own thread, and the square is owed a repaint where the ghost standing there is not the one that answer wants: the
 * flat ghost where the plugin draws and nothing lights the square, the plain ghost anywhere else. The painter pays what
 * is owed on the client tick ({@code OverlayPainter.tick}), through {@code relight}, which asks {@link
 * BlockGhost#litState} again, and that reads {@link #drawnAt}. A square a plugin starts to draw is built smooth once,
 * then flat; one it stops drawing is built flat once, then smooth.
 *
 * <p>
 * Nothing here is heard on Fabric, which never registers the flat ghosts, nor in a session whose registry lacks them
 * ({@link ModBlocks#flatHere}). Forgotten whole when the client leaves its world.
 */
public final class FlatGhosts {

    /** At most this many owed squares are repainted in one client tick. */
    static final int REPAINTS_PER_TICK = 256;

    /** Every square whose last build found a plugin drawing it, by {@code BlockPos.asLong}. */
    private static final Set<Long> DRAWN = ConcurrentHashMap.newKeySet();

    /** The squares owed a repaint, in the order they were found, each once. */
    private static final Queue<Long> OWED = new ConcurrentLinkedQueue<Long>();

    private static final Set<Long> QUEUED = ConcurrentHashMap.newKeySet();

    private FlatGhosts() {}

    /** Whether the last build of this square found a plugin drawing it. */
    public static boolean drawnAt(int x, int y, int z) {
        return !DRAWN.isEmpty() && DRAWN.contains(Long.valueOf(BlockPos.asLong(x, y, z)));
    }

    /**
     * One build of a ghost has heard whether a plugin draws it. Any thread; the view is the build's own, so the state
     * read is the one being built.
     */
    public static void built(BlockGetter view, BlockPos pos, boolean drawn) {
        if (view == null || pos == null || !ModBlocks.flatHere()) return;
        BlockState standing;
        try {
            standing = view.getBlockState(pos);
        } catch (RuntimeException awkward) {
            return;
        }
        heard(pos.asLong(), drawn, standing);
    }

    /** {@link #built}'s rule, with the state in hand: whether the square is owed a repaint. */
    static boolean heard(long at, boolean drawn, BlockState standing) {
        Long key = Long.valueOf(at);
        if (drawn) DRAWN.add(key);
        else DRAWN.remove(key);
        if (standing == null || !(standing.getBlock() instanceof BlockGhost)) return false;
        if (owes(drawn, standing) && QUEUED.add(key)) {
            OWED.add(key);
            return true;
        }
        return false;
    }

    /**
     * Whether the ghost standing on a square is not the one its build's answer wants: the flat ghost where a plugin draws
     * and nothing lights the square, the plain ghost anywhere else. A square that glows is flat under Embeddium already.
     */
    static boolean owes(boolean drawn, BlockState standing) {
        boolean flat = BlockGhost.isFlat(standing);
        boolean wanted = drawn && BlockGhost.lightOf(standing) == 0;
        return flat != wanted;
    }

    /**
     * Repaints what is owed, at most {@link #REPAINTS_PER_TICK} squares, each through the painter's relight, which is
     * handed the square's three coordinates and answers whether it wrote. The client tick, on the client's thread.
     */
    public static int pay(Repainter repainter) {
        int paid = 0;
        for (int i = 0; i < REPAINTS_PER_TICK; i++) {
            Long key = OWED.poll();
            if (key == null) break;
            QUEUED.remove(key);
            long at = key.longValue();
            if (repainter.repaint(BlockPos.getX(at), BlockPos.getY(at), BlockPos.getZ(at))) paid++;
        }
        return paid;
    }

    /** How a square is repainted: the painter's relight. */
    public interface Repainter {

        boolean repaint(int x, int y, int z);
    }

    /** How many squares are owed a repaint. */
    public static int owed() {
        return OWED.size();
    }

    /** Forgets everything, as the client leaves its world. */
    public static void clear() {
        DRAWN.clear();
        OWED.clear();
        QUEUED.clear();
    }
}
