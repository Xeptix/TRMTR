package com.trmtgtnh.block;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import javax.annotation.Nullable;

import net.minecraft.block.material.MapColor;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.surface.SurfaceFamily;

/**
 * The one darker color a worn square reports to a map, and how it is chosen.
 *
 * <p>
 * <strong>What this version cannot do, and what it can.</strong> 1.7.10 hands JourneyMap an RGB
 * value per position and darkens a worn square by any fraction of its own color, so a road fades
 * smoothly from fresh to deeply trodden on a minimap. Every map at this version reads one vanilla answer -
 * {@code getMapColor}, handed the position - and that answer is one of sixty-four fixed palette
 * entries. There is no fraction to give and no darker sibling of a color to pick: the palette is
 * what it is.
 *
 * <p>
 * The first answer to that was to give up the darkening entirely, which is what both ports did:
 * a worn square reported the color of whatever it stood in for, so a path showed on a map only once
 * it had worn through into a different material, and the four map settings said so in the log and did
 * nothing. That is honest and it is not good enough - <em>a path you cannot see on the map is the
 * feature missing</em>, and the loss that matters is the road being invisible rather than the shade
 * being approximate.
 *
 * <p>
 * So this settles for one color. A worn square that shows at all reports the palette entry nearest
 * to its own color darkened by {@code surfaces.mapWearDarkening} - the same figure, read the same
 * way, applied once at full strength rather than scaled along the run. A path is visible from the
 * first gradation that shows and does not deepen after it, which is the whole of the compromise and
 * is worth stating plainly: <strong>the road is there, the wear is not readable from it.</strong>
 *
 * <p>
 * <p>
 * Beside the block because it is a block's answer to a question, and because {@code /trmt
 * mapcolor} asks it from a server thread.
 *
 * <p>
 * Chosen rather than listed, because the ground this mod wears is whatever a pack supplies. The
 * nearest entry is taken by squared distance in RGB, among the entries that are actually darker than
 * what they stand in for - without that last condition the nearest entry to a darkened green is often
 * the green it came from, and the answer is no change at all.
 */
public final class GhostMapColor {

    private GhostMapColor() {}

    /** Answers already worked out, by palette id and the darkening they were worked out for. */
    private static final Map<Long, MapColor> CHOSEN = new ConcurrentHashMap<Long, MapColor>();

    /** Said once, naming what a family's worn color came out as. */
    private static final Map<Integer, Boolean> SAID = new ConcurrentHashMap<Integer, Boolean>();

    /**
     * How much darker a square has to be before it counts as darker at all.
     *
     * <p>
     * Four per cent of full brightness. Below that the eye reads two entries as the same color on a
     * map tile a few pixels across, and picking one would spend a color to no effect.
     */
    private static final int ENOUGH = 10;

    /** What a square with no family is given where a color has to be given - the 1.7.10 edition's grey. */
    public static final int NO_FAMILY = 0x7F7F7F;

    /**
     * The color a map draws a family in when it has nothing finer to go on, or null where there is no family.
     *
     * <p>
     * The 1.7.10 edition's {@code GhostLogic.mapColor(SurfaceFamily)}: the map color of the vanilla block the family
     * stands for ({@link GhostFamily#standIn}, that edition's {@code vanillaCounterpart}), except gravel, which reads as
     * stone, and end stone, which reads as sand - there vanilla's own answer names the wrong material, and a map of worn
     * ground must never say the material changed. This version's gravel and end stone already answer so, and the two
     * lines stay so the rule does not hang on that. One rule for every map answer this edition gives: the block's own
     * map color, and JourneyMap's covered, fade and palette answers (0.9.222).
     */
    @Nullable
    public static MapColor ofFamily(@Nullable SurfaceFamily family) {
        if (family == null) return null;
        if (family == SurfaceFamily.GRAVEL) return MapColor.STONE;
        if (family == SurfaceFamily.END) return MapColor.SAND;
        // The two with no vanilla block of their own report what the real block does, read from each jar: flesh's
        // sponge material gives cloth's color, and Thaumcraft builds its taint material on grass's (0.9.229; the
        // 1.7.10 edition's GhostLogic.mapColor).
        if (family == SurfaceFamily.FLESH) return MapColor.CLOTH;
        if (family == SurfaceFamily.TAINT) return MapColor.GRASS;
        // Sculk is black on every map, as vanilla's own from 1.19 is, and fluffy cloud's packed ice gives ice's, as
        // Twilight Forest's own cloud reports (0.9.229; the 1.7.10 edition's GhostLogic.mapColor).
        if (family == SurfaceFamily.SCULK) return MapColor.BLACK;
        if (family == SurfaceFamily.CLOUD) return MapColor.ICE;
        return GhostFamily.standIn(family)
            .getMapColor(null, null);
    }

    /**
     * As {@link #ofFamily(SurfaceFamily)}, told whether the square is drawn untinted: grass drawn untinted is bare
     * earth, and reads as dirt - the 1.7.10 edition's {@code GhostLogic.mapColor(appearance, untinted)}, which says
     * reporting turf for it was the map calling a dirt path a lawn (0.9.222).
     */
    @Nullable
    public static MapColor ofFamily(@Nullable SurfaceFamily family, boolean untinted) {
        if (untinted && family == SurfaceFamily.GRASS) return ofFamily(SurfaceFamily.DIRT);
        return ofFamily(family);
    }

    /**
     * A lawn still drawn with its own top paints as the block it covers: the covered block's own map color, or its
     * family's where there is no covered block or it will not say (1.0.2,: worn mycelium's map color).
     *
     * <p>
     * A lawn's look is the covered block's own top taken away in patches over its earth, so until it wears past its
     * turf it is that block on a map. The 1.7.10 edition answers its lawn stand-in's color, grass's, which is what every
     * block that wears as a lawn there reports of itself - mycelium and podzol are grass's material on 1.7.10. From
     * 1.9 the game paints mycelium purple and podzol its own brown, so the family's answer painted a worn mycelium
     * field as a green one; the block's own answer is the rule both editions keep. Vanilla grass answers grass's color
     * either way. Asked through a view that shows the covered block at its square, as {@link #coveredRgb} asks it.
     */
    @Nullable
    public static MapColor lawnOf(@Nullable IBlockState covered, @Nullable IBlockAccess world, BlockPos pos) {
        if (covered == null || covered.getBlock() instanceof BlockGhost) return ofFamily(SurfaceFamily.GRASS);
        try {
            MapColor own = covered.getBlock()
                .getMapColor(covered, world == null ? null : new OriginView(world, pos, covered), pos);
            if (own != null) return own;
        } catch (RuntimeException awkwardBlock) {
            // A block of somebody else's that will not say. Its family's color is the next answer.
        }
        return ofFamily(SurfaceFamily.GRASS);
    }

    /**
     * The family's map color as a plain 0xRRGGBB, grey only where there is no family - the 1.7.10 edition's
     * {@code GhostLogic.fallbackMapColor}, the form JourneyMap is handed (0.9.222).
     */
    public static int rgbOf(@Nullable SurfaceFamily family) {
        MapColor color = ofFamily(family);
        return color == null ? NO_FAMILY : color.colorValue;
    }

    /**
     * The covered block's own vanilla map color as 0xRRGGBB, or its family's where it will not say - the second and
     * third answers of the 1.7.10 edition's {@code JourneyMapColors.originColor}, after JourneyMap's own (0.9.222).
     * Asked through a view that shows the covered block at its square, as every other question this edition puts to a
     * covered block is, so a block that looks at its own square sees itself rather than the ghost.
     */
    public static int coveredRgb(IBlockState covered, @Nullable IBlockAccess world, BlockPos pos,
        @Nullable SurfaceFamily family) {
        try {
            MapColor own = covered.getBlock()
                .getMapColor(covered, world == null ? null : new OriginView(world, pos, covered), pos);
            if (own != null) return own.colorValue;
        } catch (RuntimeException awkwardBlock) {
            // A block of somebody else's that will not say. Its family's color is the next answer.
        }
        return rgbOf(family);
    }

    /**
     * The color a worn square should report, given the color of what it stands in for.
     *
     * <p>
     * The covered color itself where the setting is off, where nothing in the palette is darker, or
     * where what came back is not a color at all.
     */
    public static MapColor worn(MapColor covered) {
        if (covered == null || covered == MapColor.AIR) return covered;
        if (!TrmtConfig.mapTracksWear) return covered;

        float darkening = Math.min(Math.max(TrmtConfig.mapWearDarkening, 0f), 0.9f);
        if (darkening <= 0f) return covered;

        // Read without a lock, because this is asked for every square a map draws and a minimap
        // redrawing a region asks it thousands of times in a frame, off the main thread. The work
        // behind a miss is a sweep of sixty-four entries and is done at most twice for a color if
        // two threads miss at once - which costs nothing and saves a lock on every hit.
        Long key = Long.valueOf(((long) covered.colorIndex << 32) | Float.floatToIntBits(darkening));
        MapColor held = CHOSEN.get(key);
        if (held != null) return held;

        MapColor picked = pick(covered, darkening);
        CHOSEN.put(key, picked);
        say(covered, picked);
        return picked;
    }

    /** The palette entry nearest the darkened color, among those that are darker than it. */
    private static MapColor pick(MapColor covered, float darkening) {
        int base = covered.colorValue;
        float keep = 1f - darkening;
        int wantRed = Math.round(red(base) * keep);
        int wantGreen = Math.round(green(base) * keep);
        int wantBlue = Math.round(blue(base) * keep);
        int baseLuma = luma(base);

        MapColor best = covered;
        long nearest = Long.MAX_VALUE;
        for (MapColor each : MapColor.COLORS) {
            if (each == null || each == MapColor.AIR || each.colorValue == 0) continue;
            // Darker than what it stands in for, by enough to be seen. Without this the nearest
            // entry to a darkened color is very often the color itself.
            if (luma(each.colorValue) > baseLuma - ENOUGH) continue;

            long away = distance(each.colorValue, wantRed, wantGreen, wantBlue);
            if (away < nearest) {
                nearest = away;
                best = each;
            }
        }
        return best;
    }

    private static long distance(int color, int red, int green, int blue) {
        long dr = red(color) - red;
        long dg = green(color) - green;
        long db = blue(color) - blue;
        return dr * dr + dg * dg + db * db;
    }

    private static int red(int color) {
        return (color >> 16) & 0xFF;
    }

    private static int green(int color) {
        return (color >> 8) & 0xFF;
    }

    private static int blue(int color) {
        return color & 0xFF;
    }

    /** Rough and good enough for "is this darker": the usual weights, in integers. */
    private static int luma(int color) {
        return (red(color) * 299 + green(color) * 587 + blue(color) * 114) / 1000;
    }

    /**
     * Says what each color came out as, once each.
     *
     * <p>
     * Worth a line because it is the one thing about this that a packmaker cannot find out by
     * reading the settings: how much of a path they will see depends on what the palette happened to
     * hold near the darkened color of their ground.
     */
    private static void say(MapColor covered, MapColor picked) {
        if (SAID.put(Integer.valueOf(covered.colorIndex), Boolean.TRUE) != null) return;
        if (picked == covered) {
            Trmt.LOG.info(
                "Worn ground standing on color {} keeps it on maps: nothing in the palette is darker "
                    + "than #{} by enough to be worth spending. A path there shows only once it has worn "
                    + "through into another material.",
                Integer.valueOf(covered.colorIndex),
                Integer.toHexString(covered.colorValue));
            return;
        }
        Trmt.LOG.info(
            "Worn ground standing on color {} (#{}) is drawn on maps as color {} (#{}), which is the "
                + "nearest the palette has to that color darkened by surfaces.mapWearDarkening.",
            new Object[] { Integer.valueOf(covered.colorIndex), Integer.toHexString(covered.colorValue),
                Integer.valueOf(picked.colorIndex), Integer.toHexString(picked.colorValue) });
    }
}
