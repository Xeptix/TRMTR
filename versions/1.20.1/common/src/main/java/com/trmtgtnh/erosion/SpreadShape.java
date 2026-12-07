package com.trmtgtnh.erosion;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import com.trmtgtnh.data.DataTable;

/**
 * Where a step, a mount or a blast spreads wear, as a {@code spreads/} file gives it for a mover (trmtr-api
 * 1.1.0): picked by the mover, by its entity and what it is doing.
 *
 * <p>
 * <strong>A step and a mount.</strong> Without a file, a step wears its own square, {@code bleedFront} of it on the
 * square ahead and {@code bleedSide} on each side; a mount the same, from the mount. A file's {@code step} (picked by
 * the walker) or {@code mount} (picked by the thing ridden) replaces those squares with its own: each
 * {@code [right, ahead, share]}, whole blocks across and along the way the mover heads and the share of the step that
 * square takes. The mover's own square always takes the whole step.
 *
 * <p>
 * <strong>A blast</strong> is picked by the creature that set it off - a creeper, the player who lit the TNT - as every
 * edition names it ({@code getExplosivePlacedBy}, {@code getSourceMob}, {@code getIndirectSourceEntity}), and none
 * where nothing did. Its {@code blastReach} scales how far the blast's wear reaches, {@code blastFalloff} shapes how
 * it fades (1 linear as without a file, above 1 sooner, below 1 later) and {@code blastRagged} whether each square's
 * share is roughed by a roll.
 *
 * <p>
 * <strong>The server's own settings win where they were changed</strong> ("(iii)"), as the player's own lists
 * beat data files: with {@code bleedFront} or {@code bleedSide} set away from its default, every step and mount
 * spreads by those settings and no file's squares; with {@code explosionReach} set away from its default, a file's
 * {@code blastReach} is not read. Left at their defaults, the files decide.
 *
 * <p>
 * A player is named {@code minecraft:player} in every edition. Portable: the same file in all eight trees.
 */
public final class SpreadShape {

    /** The shipped defaults of the three settings a file's shape meets. */
    public static final float BLEED_FRONT_DEFAULT = 0.2f;
    public static final float BLEED_SIDE_DEFAULT = 0.5f;
    public static final float EXPLOSION_REACH_DEFAULT = 2.0f;

    /** What a spreads file calls a player, in every edition. */
    public static final String PLAYER = "minecraft:player";

    /** One square of a step's or a mount's spread. */
    public static final class Square {

        public final int right;
        public final int ahead;
        public final float share;

        Square(int right, int ahead, float share) {
            this.right = right;
            this.ahead = ahead;
            this.share = share;
        }

        /**
         * This square's offset in the world, {x, z}, for a mover heading along {@code (dx, dz)}, one of the four ways:
         * ahead is along the heading, and right is a quarter turn clockwise of it seen from above.
         */
        public int[] offset(int dx, int dz) {
            return new int[] { ahead * dx - right * dz, ahead * dz + right * dx };
        }
    }

    /** A blast's shape. */
    public static final class Blast {

        /** How far the blast's wear reaches, as a share of the reach the server's settings give it. */
        public final float reach;
        /** How the wear fades from the middle to the reach. */
        public final float falloff;
        /** Whether each square's share is roughed by a roll; null where the file does not say, and a blast's is. */
        public final Boolean ragged;

        Blast(float reach, float falloff, Boolean ragged) {
            this.reach = reach;
            this.falloff = falloff;
            this.ragged = ragged;
        }

        /**
         * A square's share of the blast's middle at a share {@code linear} of the linear fade, shaped by the falloff.
         */
        public float shaped(float linear) {
            if (linear <= 0f) return 0f;
            if (falloff == 1f || linear >= 1f) return linear;
            return (float) Math.pow(linear, falloff);
        }

        public boolean ragged(boolean otherwise) {
            return ragged == null ? otherwise : ragged.booleanValue();
        }
    }

    private SpreadShape() {}

    /** Whether the files may shape steps and mounts under these settings: both left at their defaults. */
    public static boolean filesShapeSteps(float bleedFront, float bleedSide) {
        return bleedFront == BLEED_FRONT_DEFAULT && bleedSide == BLEED_SIDE_DEFAULT;
    }

    /**
     * The squares a mover's step ({@code mounted} false, by the walker) or mount ({@code mounted} true, by the thing
     * ridden) spreads on, or null where no file gives any or the server's settings were changed, and the built-in
     * spread applies. Never throws.
     */
    public static List<Square> squaresOf(DataTable table, String moverId, boolean mounted, float bleedFront,
        float bleedSide) {
        if (!filesShapeSteps(bleedFront, bleedSide)) return null;
        Kept here = kept(table);
        if (here == null || moverId == null) return null;
        String key = (mounted ? "mount|" : "step|") + moverId;
        Object known = here.answers.get(key);
        if (known == null) {
            known = readSquares(table, moverId, mounted ? "mount" : "step");
            here.answers.put(key, known);
        }
        return known == NONE ? null : castSquares(known);
    }

    /**
     * A blast's shape, by the creature that set it off, or null where no file gives one. With the server's
     * {@code explosionReach} changed from its default, the file's reach is not read. Never throws.
     */
    public static Blast blastOf(DataTable table, String sourceId, float explosionReach) {
        Kept here = kept(table);
        if (here == null || sourceId == null) return null;
        String key = "blast|" + sourceId;
        Object known = here.answers.get(key);
        if (known == null) {
            known = readBlast(table, sourceId);
            here.answers.put(key, known);
        }
        if (known == NONE) return null;
        Blast blast = (Blast) known;
        if (explosionReach != EXPLOSION_REACH_DEFAULT && blast.reach != 1f) {
            return new Blast(1f, blast.falloff, blast.ragged);
        }
        return blast;
    }

    @SuppressWarnings("unchecked")
    private static List<Square> castSquares(Object known) {
        return (List<Square>) known;
    }

    private static final Object NONE = new Object();

    private static Object readSquares(DataTable table, String moverId, String key) {
        try {
            Object value = table.spread(moverId, null)
                .value(key);
            if (!(value instanceof List)) return NONE;
            List<Square> out = new ArrayList<Square>();
            for (Object each : (List<?>) value) {
                if (!(each instanceof float[])) continue;
                float[] square = (float[]) each;
                out.add(new Square(Math.round(square[0]), Math.round(square[1]), square[2]));
            }
            return out.isEmpty() ? NONE : Collections.unmodifiableList(out);
        } catch (RuntimeException unexpected) {
            return NONE;
        }
    }

    private static Object readBlast(DataTable table, String sourceId) {
        try {
            DataTable.Facts facts = table.spread(sourceId, null);
            Object reach = facts.value("blastReach");
            Object falloff = facts.value("blastFalloff");
            Object ragged = facts.value("blastRagged");
            if (reach == null && falloff == null && ragged == null) return NONE;
            return new Blast(
                reach instanceof Number ? ((Number) reach).floatValue() : 1f,
                falloff instanceof Number ? ((Number) falloff).floatValue() : 1f,
                ragged instanceof Boolean ? (Boolean) ragged : null);
        } catch (RuntimeException unexpected) {
            return NONE;
        }
    }

    /** The answers kept for one table, replaced as one. */
    private static final class Kept {

        final DataTable table;
        final Map<String, Object> answers = new ConcurrentHashMap<String, Object>();

        Kept(DataTable table) {
            this.table = table;
        }
    }

    private static volatile Kept kept = new Kept(null);

    private static Kept kept(DataTable table) {
        if (table == null) return null;
        Kept here = kept;
        if (here.table != table) {
            here = new Kept(table);
            kept = here;
        }
        return here;
    }
}
