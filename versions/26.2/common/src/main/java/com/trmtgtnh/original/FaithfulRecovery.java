package com.trmtgtnh.original;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The original mod's bone meal and brush recovering an area, as its 0.6 {@code ErosionRecovery.recoverArea} does: the
 * square aimed at, its four sides and its four corners, one stage each. A square at the centre or a side recovers at
 * once; a corner costs two uses, so it recovers on the second application that reaches it, from whichever centre, and
 * its count starts again when it does ({@code USES_FRONT_BACK} 1, {@code USES_CORNER} 2, each square's count kept in
 * its own erosion entry). 0.5.1 recovered the square aimed at alone.
 *
 * <p>
 * Which squares a tool acts on is the edition's to ask: bone meal on worn grass, dirt and coarse dirt; the brush on
 * worn sand alone, skipping a square a living creature stands in or within {@link #OCCUPIED_ABOVE} above. The area is
 * the same whichever way the player faces, so no facing is asked.
 *
 * <p>
 * Pure, so it is the same file in all eight editions and its rules are tried without a game.
 */
public final class FaithfulRecovery {

    /** Uses a centre or a side square costs: the original's {@code USES_TARGET_ROW} and {@code USES_FRONT_BACK}. */
    public static final int USES_SIDE = 1;

    /** Uses a corner square costs: the original's {@code USES_CORNER}. */
    public static final int USES_CORNER = 2;

    /** How far above a square the brush looks for a creature standing on it, in blocks: the original's 0.25. */
    public static final double OCCUPIED_ABOVE = 0.25d;

    /**
     * How many squares' counts are kept at most. A corner reached once and never again would otherwise be held for
     * ever; past this many, the count least recently started is dropped, and that corner waits one use more.
     */
    static final int KEPT = 4096;

    /** The nine squares, each {dx, dz, uses}: the centre first, then the four sides, then the four corners. */
    private static final int[][] AREA = { { 0, 0, USES_SIDE }, { -1, 0, USES_SIDE }, { 1, 0, USES_SIDE },
        { 0, -1, USES_SIDE }, { 0, 1, USES_SIDE }, { -1, -1, USES_CORNER }, { 1, -1, USES_CORNER },
        { -1, 1, USES_CORNER }, { 1, 1, USES_CORNER } };

    private FaithfulRecovery() {}

    /** The nine squares an application reaches, each a fresh {dx, dz, uses}, the centre first. */
    public static int[][] area() {
        int[][] out = new int[AREA.length][];
        for (int i = 0; i < AREA.length; i++) out[i] = AREA[i].clone();
        return out;
    }

    /**
     * Each square's uses so far, by whatever names a square in the edition (its level and its position). Asked on one
     * thread only, the server's.
     */
    public static final class Uses<K> {

        private final Map<K, Integer> held = new LinkedHashMap<K, Integer>() {

            private static final long serialVersionUID = 1L;

            @Override
            protected boolean removeEldestEntry(Map.Entry<K, Integer> eldest) {
                return size() > KEPT;
            }
        };

        /**
         * One use reaching a square that costs {@code uses}: true when it is the one that recovers the square, whose
         * count then starts again; false when it is only counted.
         */
        public boolean spend(K square, int uses) {
            Integer before = held.get(square);
            int now = (before == null ? 0 : before.intValue()) + 1;
            if (now >= uses) {
                held.remove(square);
                return true;
            }
            held.put(square, Integer.valueOf(now));
            return false;
        }

        /** Forgets every square's count: a world unloaded, or a test starting clean. */
        public void clear() {
            held.clear();
        }

        /** How many squares hold a count. */
        public int size() {
            return held.size();
        }
    }
}
