package com.trmtgtnh.client.texture;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import com.trmtgtnh.data.Selector;

/**
 * A wear look of a data file's own (trmtr-api 1.1.0 "Both" "Both"): a {@code patterns/} entry's id and
 * parameters, and the pixel arithmetic that draws it.
 *
 * <p>
 * <strong>What a pattern decides, and what it borrows.</strong> A pattern decides where on a face the wear arrives and
 * in what order: a field of numbers, one per pixel, lower wearing sooner, made from its parameters (noise scale, edge
 * softness, spread direction, falloff, roughness) or read from its mask picture. How a worn pixel looks it borrows from
 * one of the built-in looks, its {@code base}: at each gradation the base look is drawn as it stands at that point of
 * its run, and the pattern shows it only where the wear has reached, blended over the edge softness, so the block's
 * own pixels show everywhere else. Every color a pattern draws is therefore the block's own, worked by a built-in
 * operator, as safe on any block as the built-in looks are. At the last flat gradation, {@code reach} 1 shows the
 * base look over the whole face; a lower reach leaves a share untouched as the ground sinks, drawing a track.
 *
 * <p>
 * <strong>Its fallback.</strong> Every pattern names a built-in look as its fallback, which a TRMTR draws where it
 * cannot draw the pattern itself: a client whose server sent a definition newer than it reads. An older TRMTR
 * never reads a {@code patterns/} file at all; it draws the {@code look} a looks entry gives beside the pattern's id.
 *
 * <p>
 * Portable: the same file in all eight trees ({@code CoreStaysPortableTest}). Pure: safe on any thread.
 */
public final class CustomPattern {

    /** The spread directions a pattern may name. */
    public static final String NONE = "none";
    public static final String CENTRE = "centre";
    public static final String EDGES = "edges";
    public static final String ALONG = "along";
    public static final String ACROSS = "across";

    /** The defaults FORMAT.md gives for every parameter a file leaves out. */
    public static final float NOISE_SCALE = 4f;
    public static final float EDGE_SOFTNESS = 0.25f;
    public static final float FALLOFF = 1f;
    public static final float ROUGHNESS = 0.35f;
    public static final float REACH = 1f;

    /** An order value for a pixel that never wears: one a mask leaves clear. */
    public static final float NEVER = Float.MAX_VALUE;

    /** The look that takes a cover off works from two faces, not one, so it is never a pattern's base. */
    public static final String COVER_LOOK = "grass";

    /** The look a pattern whose fallback takes a cover off is drawn with when it names no base. */
    public static final String DEFAULT_BASE = "dirt";

    public final String id;
    public final String fallback;
    public final String base;
    public final String direction;
    /** The mask picture's texture name, or null for a pattern made from its parameters alone. */
    public final String mask;
    public final float noiseScale;
    public final float edgeSoftness;
    public final float falloff;
    public final float roughness;
    public final float reach;
    /**
     * Whether this TRMTR can draw the pattern at all: false for a definition a server sent in a body format newer than
     * this one reads, which keeps only its id and fallback, so the fallback is drawn ({@link #drawn}).
     */
    public final boolean readable;
    /**
     * The blocks the pattern's own entry gives it to ("C": server data, sent with the pattern to every visitor),
     * as block selectors; empty for a pattern only a looks entry names. A player's own looks file naming a look for a
     * block wins over these.
     */
    public final List<Selector> blocks;

    public CustomPattern(String id, String fallback, String base, String direction, String mask, float noiseScale,
        float edgeSoftness, float falloff, float roughness, float reach) {
        this(id, fallback, base, direction, mask, noiseScale, edgeSoftness, falloff, roughness, reach, null);
    }

    public CustomPattern(String id, String fallback, String base, String direction, String mask, float noiseScale,
        float edgeSoftness, float falloff, float roughness, float reach, List<Selector> blocks) {
        this.blocks = listOf(blocks);
        this.id = id;
        this.fallback = fallback;
        this.base = base != null ? base : baseFor(fallback);
        this.direction = direction == null ? NONE : direction;
        this.mask = mask == null || mask.isEmpty() ? null : mask;
        this.noiseScale = noiseScale;
        this.edgeSoftness = edgeSoftness;
        this.falloff = falloff;
        this.roughness = roughness;
        this.reach = reach;
        this.readable = true;
    }

    private CustomPattern(String id, String fallback, List<Selector> blocks) {
        this.blocks = listOf(blocks);
        this.id = id;
        this.fallback = fallback;
        this.base = baseFor(fallback);
        this.direction = NONE;
        this.mask = null;
        this.noiseScale = NOISE_SCALE;
        this.edgeSoftness = EDGE_SOFTNESS;
        this.falloff = FALLOFF;
        this.roughness = ROUGHNESS;
        this.reach = REACH;
        this.readable = false;
    }

    /** A definition known only by its id and fallback: one this TRMTR cannot read the rest of. */
    public static CustomPattern fallbackOnly(String id, String fallback) {
        return new CustomPattern(id, fallback, null);
    }

    /** The same, with the blocks its entry gives it to, which travel outside its body so they are kept too. */
    public static CustomPattern fallbackOnly(String id, String fallback, List<Selector> blocks) {
        return new CustomPattern(id, fallback, blocks);
    }

    private static List<Selector> listOf(List<Selector> blocks) {
        if (blocks == null || blocks.isEmpty()) return Collections.emptyList();
        return Collections.unmodifiableList(new ArrayList<Selector>(blocks));
    }

    /**
     * Whether the pattern's own entry gives it this block state: by its id, its metadata or properties and its
     * tags, as every block selector matches.
     */
    public boolean givenTo(String blockId, int meta, Map<String, String> state, Collection<String> tags) {
        for (Selector selector : blocks) {
            if (selector.matches(blockId, meta, state, tags)) return true;
        }
        return false;
    }

    /** The base a pattern draws with when it names none: its fallback, unless that takes a cover off. */
    public static String baseFor(String fallback) {
        return fallback == null || COVER_LOOK.equals(fallback) ? DEFAULT_BASE : fallback;
    }

    /**
     * The built-in look a face with this pattern is worked by: its base where it can be drawn, its fallback where it
     * cannot.
     */
    public String drawn() {
        return readable ? base : fallback;
    }

    /**
     * Whether a face drawn with this pattern may be turned a quarter from block to block (WearTurns): not where its
     * wear runs along or across the face, because a turned face would carry a track the other way on every other
     * block.
     */
    public boolean turns() {
        return !readable || !(ALONG.equals(direction) || ACROSS.equals(direction));
    }

    // ------------------------------------------------------------------
    // The order field
    // ------------------------------------------------------------------

    /**
     * Each pixel's place in the wear's order, 0 to 1, lowest first, or {@link #NEVER} for a pixel that never wears; one
     * per pixel of a face {@code size} square.
     *
     * @param seed varies the noise between the wear variations neighbouring blocks share out, as the built-in looks'
     *             rotation does
     * @param mask the mask picture at this size, ARGB, or null for a pattern drawn from its parameters
     */
    public float[] order(int size, int seed, int[] mask) {
        float[] out = new float[size * size];
        if (size <= 0) return out;
        if (mask != null && mask.length == out.length) {
            for (int i = 0; i < out.length; i++) {
                int pixel = mask[i];
                // A clear pixel of the mask never wears; a grey one wears at its brightness, black first.
                out[i] = ((pixel >>> 24) & 0xFF) < 128 ? NEVER : shaped(luma(pixel));
            }
            return out;
        }
        float[] noise = noise(size, seed, noiseScale);
        float least = Float.MAX_VALUE;
        float most = -Float.MAX_VALUE;
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int i = y * size + x;
                float value = NONE.equals(direction) ? noise[i]
                    : distance(x, y, size) * (1f - roughness) + noise[i] * roughness;
                out[i] = value;
                if (value < least) least = value;
                if (value > most) most = value;
            }
        }
        // Stretched over the surface run, so the first gradation past untouched meets the field's lowest pixel and
        // the last flat gradation its highest whatever the noise happened to span; then shaped by the falloff.
        float span = most - least;
        for (int i = 0; i < out.length; i++) {
            out[i] = shaped(span <= 0f ? 0f : (out[i] - least) / span);
        }
        return out;
    }

    /**
     * The falloff's shape on a value of the field: 1 leaves the region growing evenly over the run; above 1 it stays
     * close to where it starts for longer and spreads late; below 1 it spreads early.
     */
    private float shaped(float value) {
        if (value <= 0f) return 0f;
        if (value >= 1f) return 1f;
        float exponent = falloff <= 0f ? 1f : 1f / falloff;
        return (float) Math.pow(value, exponent);
    }

    /** How far a pixel is from where this pattern's wear starts, 0 to 1. */
    private float distance(int x, int y, int size) {
        float u = (x + 0.5f) / size;
        float v = (y + 0.5f) / size;
        if (ALONG.equals(direction)) return Math.min(1f, Math.abs(u - 0.5f) * 2f);
        if (ACROSS.equals(direction)) return Math.min(1f, Math.abs(v - 0.5f) * 2f);
        float du = u - 0.5f;
        float dv = v - 0.5f;
        float centre = Math.min(1f, (float) Math.sqrt(du * du + dv * dv) / 0.70710677f);
        return EDGES.equals(direction) ? 1f - centre : centre;
    }

    /**
     * Value noise that tiles with the face, so worn ground has no seam where one block meets the next: a lattice of
     * cells {@code scale} pixels across on a sixteen-pixel face, at least one to a face, smoothly interpolated.
     */
    static float[] noise(int size, int seed, float scale) {
        float[] out = new float[size * size];
        int cells = Math.max(1, Math.round(16f / Math.max(1f, scale)));
        for (int y = 0; y < size; y++) {
            float fy = (y + 0.5f) * cells / size;
            int cy = (int) Math.floor(fy);
            float ty = smooth(fy - cy);
            for (int x = 0; x < size; x++) {
                float fx = (x + 0.5f) * cells / size;
                int cx = (int) Math.floor(fx);
                float tx = smooth(fx - cx);
                float top = lerp(lattice(cx, cy, cells, seed), lattice(cx + 1, cy, cells, seed), tx);
                float bottom = lerp(lattice(cx, cy + 1, cells, seed), lattice(cx + 1, cy + 1, cells, seed), tx);
                out[y * size + x] = lerp(top, bottom, ty);
            }
        }
        return out;
    }

    private static float lattice(int x, int y, int cells, int seed) {
        int wx = ((x % cells) + cells) % cells;
        int wy = ((y % cells) + cells) % cells;
        int h = wx * 374761393 + wy * 668265263 + seed * 1442695040 + 0x2545F491;
        h = (h ^ (h >>> 13)) * 1274126177;
        return ((h ^ (h >>> 16)) & 0xFFFF) / 65535f;
    }

    private static float smooth(float t) {
        return t * t * (3f - 2f * t);
    }

    private static float lerp(float a, float b, float t) {
        return a + (b - a) * t;
    }

    private static float luma(int pixel) {
        int r = (pixel >>> 16) & 0xFF;
        int g = (pixel >>> 8) & 0xFF;
        int b = pixel & 0xFF;
        return (0.299f * r + 0.587f * g + 0.114f * b) / 255f;
    }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    /**
     * How much of the base look one pixel shows at a point of the run, 0 to 1: nought until the wear reaches its place
     * in the order, all of it once the wear is past it, and a smooth blend over the edge softness between.
     *
     * @param progress how far along the flat surface pictures the face is, 0 to 1, held at 1 as the ground sinks
     */
    public float shown(float order, float progress) {
        if (order == NEVER || progress <= 0f) return 0f;
        float p = progress >= 1f ? 1f : progress;
        float soft = edgeSoftness <= 0f ? 0f : edgeSoftness;
        float front = p * reach * (1f + soft);
        if (soft <= 0f) return order < front || (p >= 1f && reach >= 1f) ? 1f : 0f;
        float t = (front - order) / soft + 0.5f;
        if (t <= 0f) return 0f;
        if (t >= 1f) return 1f;
        return smooth(t);
    }

    /**
     * One worn face: the block's own pixels with the base look's shown where the wear has reached. The alpha is the
     * block's own throughout.
     *
     * @param source  the block's own pixels
     * @param treated the base look drawn over the whole face at the same point of its run
     * @param order   this pattern's {@link #order} at the face's size
     */
    public int[] apply(int[] source, int[] treated, int size, float[] order, float progress) {
        int[] out = new int[size * size];
        for (int i = 0; i < out.length; i++) {
            int own = i < source.length ? source[i] : 0;
            float w = treated == null || i >= treated.length || order == null || i >= order.length ? 0f
                : shown(order[i], progress);
            if (w <= 0f) {
                out[i] = own;
                continue;
            }
            int worn = treated[i];
            int pixel = own & 0xFF000000;
            for (int shift = 0; shift <= 16; shift += 8) {
                int a = (own >>> shift) & 0xFF;
                int b = (worn >>> shift) & 0xFF;
                int c = Math.round(a + (b - a) * w);
                pixel |= (c < 0 ? 0 : c > 255 ? 255 : c) << shift;
            }
            out[i] = pixel;
        }
        return out;
    }

    @Override
    public String toString() {
        return id + " (fallback " + fallback + ", base " + base + ", " + direction + ")";
    }
}
