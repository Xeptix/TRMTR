package com.trmtgtnh.client.texture;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.ResourceLocation;

import com.trmtgtnh.Trmt;

/**
 * Reads milkucha's authored wear art and hands it to {@link WearCompositor} as patterns that
 * can be re-applied to any block.
 *
 * <p>
 * Upstream ships one finished texture per stage, drawn against vanilla grass, dirt and sand.
 * That is exactly right for vanilla and exactly wrong for a pack with a dozen kinds of each,
 * so the art is decomposed rather than used directly: the grass art becomes a coverage
 * sequence, and the opaque dirt and sand art becomes a per-pixel ratio against the vanilla
 * texture it was drawn on.
 *
 * <p>
 * Only the first of those two is wired today. Every look a family can be set to works off
 * the block's own pixels - see {@link WearSprite#wearPass} and {@link WearSprite#grassPass} - and
 * of the art only the coverage sequence is still read, by the look that takes a cover off. The
 * ratio-transfer half is kept because it is the thing to reach for if a look ever wants authored
 * art again, and because it is what proves the decomposition works; nothing in the live pipeline
 * calls it.
 *
 * <p>
 * Everything is read through the resource manager, so a resource pack that retextures dirt
 * changes what worn ground looks like, and no Mojang art is ever redistributed.
 */
public final class WearPatterns {

    /** Authored art resolution. Patterns are scaled from here to whatever the block uses. */
    public static final int ART_SIZE = 16;

    /**
     * How much grass survives, as a curve the stage count is interpolated along.
     *
     * <p>
     * Upstream's own five stages ran 0.91, 0.76, 0.63, 0.41, 0.23. Two things were wrong with
     * borrowing them directly. The fall is steepest at the end, so most of the turf went in the
     * last couple of gradations and the earlier ones barely read as wear at all. And it stopped
     * at 0.23 - nearly a quarter of the face still green - immediately before the chain hands
     * over to bare earth, so the handover was a step rather than an arrival.
     *
     * <p>
     * This curve holds more grass through the early run, where the wear anyone actually watches
     * happens, gives up the middle steadily rather than all at once, and finishes close enough
     * to bare that the first earth gradation is the next thing you would have expected to see.
     */
    private static final float[] GRASS_COVERAGE = { 0.95f, 0.88f, 0.78f, 0.64f, 0.47f, 0.29f, 0.12f };

    /**
     * How much of a grass block's side fringe survives, as a curve the side's wear is sampled
     * along.
     *
     * <p>
     * Steeper than the top's own grass curve and reaching nothing, because the fringe is the one
     * green thing left on a side that is otherwise already earth: a residue of it hanging on while
     * the top has gone bald is what reads as wrong, so it is made to clear before the block's
     * appearance hands over to bare earth rather than after. The side's wear already lags the
     * floor by {@code sideWearFraction}, which is what keeps a barely-trodden block's fringe from
     * vanishing the moment a single footstep lands.
     */
    private static final float[] FRINGE_COVERAGE = { 1.0f, 0.9f, 0.72f, 0.52f, 0.34f, 0.18f, 0.06f, 0.0f };

    private static final int GRASS_ART_STAGES = 5;
    private static final int DIRT_ART_STAGES = 3;
    private static final int SAND_ART_STAGES = 5;

    public static final String PATTERN_GRASS = "grass";
    public static final String PATTERN_DIRT = "dirt";
    public static final String PATTERN_SAND = "sand";
    public static final String PATTERN_POLISH = "polish";

    /** Reuses the order cache; rotations are small non-negative ints, so this cannot collide. */
    private static final Integer POLISH_CACHE_KEY = Integer.valueOf(-1);

    /**
     * Decoded images and derived patterns, held only for the duration of one stitch.
     *
     * <p>
     * Several hundred sprites are generated per stitch and they all draw on the same handful
     * of PNGs, so without this the atlas would decode the same grass art a couple of thousand
     * times. Cleared when a stitch begins.
     *
     * <p>
     * The images are read and written under their own map's lock, and that is not caution. This said they were
     * single-threaded because the atlas builds sprites on the client thread, which is not so here: the atlas loads
     * from six threads of vanilla's background executor, every grass-side fringe reads its overlay through
     * {@link #readIcon} from whichever of them loads it, and the sprite pass's harvests read their faces through it at
     * the same moment. The orders are primed before any sprite loads, and the pass's pool touches none of the three:
     * its workers are handed the orders a harvest read, as arrays.
     */
    private static final Map<String, BufferedImage> IMAGE_CACHE = new HashMap<String, BufferedImage>();
    private static final Map<Integer, float[]> ORDER_CACHE = new HashMap<Integer, float[]>();
    private static final Map<String, float[]> MODULATION_CACHE = new HashMap<String, float[]>();

    private WearPatterns() {}

    /** Drops everything cached for a stitch. */
    public static void clearCaches() {
        synchronized (IMAGE_CACHE) {
            IMAGE_CACHE.clear();
        }
        ORDER_CACHE.clear();
        MODULATION_CACHE.clear();
    }

    // ------------------------------------------------------------------
    // Patterns
    // ------------------------------------------------------------------

    /** Per-pixel wear order for one rotation of the grass art: lower values wear away first. */
    /**
     * Fills the wear-order cache for every rotation, so nothing has to fill it later.
     *
     * <p>
     * Called on the render thread before any sprite is composed, because the map below is a plain
     * one and the composing now happens on several threads at once. Priming rather than locking:
     * there are four entries, they never change within a stitch, and a cache that is finished being
     * written before anybody reads it needs no synchronisation at all - the submit that hands work
     * to a worker publishes everything written before it.
     */
    public static void primeOrders(ResourceManager resources, int rotations) {
        for (int rotation = 0; rotation < Math.max(1, rotations); rotation++) {
            grassWearOrder(resources, rotation);
        }
    }

    /**
     * The primed orders, one per rotation, for handing to a worker.
     *
     * <p>
     * Read out here rather than looked up inside the composing, so that what crosses to another
     * thread is an array rather than a map somebody might extend.
     */
    public static float[][] orders(int rotations) {
        int turns = Math.max(1, rotations);
        float[][] out = new float[turns][];
        for (int rotation = 0; rotation < turns; rotation++) {
            out[rotation] = ORDER_CACHE.get(Integer.valueOf(rotation));
        }
        return out;
    }

    /** Whether the missing-art warning has been given this session. Once is enough to find it. */
    private static volatile boolean artMissingSaid;

    public static float[] grassWearOrder(ResourceManager resources, int rotation) {
        Integer cacheKey = Integer.valueOf(rotation);
        float[] cached = ORDER_CACHE.get(cacheKey);
        if (cached != null) return cached;

        int[][] masks = new int[GRASS_ART_STAGES][];
        for (int stage = 0; stage < GRASS_ART_STAGES; stage++) {
            BufferedImage art = read(resources, "grass_top_" + stage + "_r" + rotation);
            if (art == null) continue;
            int[] alpha = new int[ART_SIZE * ART_SIZE];
            for (int y = 0; y < ART_SIZE; y++) {
                for (int x = 0; x < ART_SIZE; x++) {
                    alpha[y * ART_SIZE + x] = (sample(art, x, y, ART_SIZE) >>> 24) & 0xFF;
                }
            }
            masks[stage] = alpha;
        }

        int missing = 0;
        for (int[] mask : masks) {
            if (mask == null) missing++;
        }
        if (missing > 0 && !artMissingSaid) {
            artMissingSaid = true;
            Trmt.LOG.warn(
                "{} of the {} grass wear pattern masks for turn {} could not be read (trmtgtnh:textures/block/grass_top_<stage>_r<turn>.png), so worn grass is drawn with a random pattern in their place; a jar or resource pack without them will look like this",
                Integer.valueOf(missing),
                Integer.valueOf(GRASS_ART_STAGES),
                Integer.valueOf(rotation));
        }

        float[] order = WearCompositor.wearOrder(masks, ART_SIZE, rotation);
        ORDER_CACHE.put(cacheKey, order);
        return order;
    }

    /** Target grass coverage for a stage, interpolated along upstream's curve. */
    public static float grassCoverage(int stage, int count) {
        return WearCompositor.alongCurve(GRASS_COVERAGE, stage, count);
    }

    /** How much of a grass side's fringe survives at a stage, interpolated along its own curve. */
    public static float fringeCoverage(int stage, int count) {
        return WearCompositor.alongCurve(FRINGE_COVERAGE, stage, count);
    }

    /**
     * Per-pixel channel ratios describing how one authored stage wore the surface it was drawn
     * against, or null when the art or its reference texture is unreadable.
     *
     * @param pattern {@code dirt} or {@code sand}, choosing both art set and reference texture
     * @param stage   index into that pattern's authored stages; below zero means "unworn"
     */
    public static float[] modulation(ResourceManager resources, String pattern, int stage, int rotation) {
        if (stage < 0) return null; // unworn: identity, so the caller skips the multiply

        String cacheKey = pattern + stage + "_" + rotation;
        if (MODULATION_CACHE.containsKey(cacheKey)) return MODULATION_CACHE.get(cacheKey);

        boolean sand = PATTERN_SAND.equals(pattern);
        int stages = sand ? SAND_ART_STAGES : DIRT_ART_STAGES;
        if (stage >= stages) stage = stages - 1;

        BufferedImage art = read(resources, (sand ? "sand_top_" : "dirt_all_") + stage + "_r" + rotation);
        BufferedImage reference = readVanilla(resources, sand ? "sand" : "dirt");
        if (art == null || reference == null) {
            MODULATION_CACHE.put(cacheKey, null);
            return null;
        }

        float[] ratio = WearCompositor
            .modulationRatio(toPixels(art, ART_SIZE), toPixels(reference, ART_SIZE), ART_SIZE);
        MODULATION_CACHE.put(cacheKey, ratio);
        return ratio;
    }

    /**
     * The original mod's five sand pictures at one rotation, each as the ratio it holds to vanilla sand, or null
     * when any of them will not read (0.9.229). {@code sand_top_0} to {@code _4} are the original's {@code
     * eroded_sand_0} to {@code _4} pixel for pixel at rotation 0, and turned at the other three. Render thread, as
     * {@link #modulation} is.
     */
    public static float[][] originalSandRatios(ResourceManager resources, int rotation) {
        float[][] out = new float[SAND_ART_STAGES][];
        for (int stage = 0; stage < SAND_ART_STAGES; stage++) {
            out[stage] = modulation(resources, PATTERN_SAND, stage, rotation);
            if (out[stage] == null) return null;
        }
        return out;
    }

    /**
     * One gradation of Faithful Mode's sand: the original's picture its place in the run falls on, multiplied into
     * the block's own face, so vanilla sand shows the original's picture exactly and a resource pack's sand wears
     * as the original wore vanilla's. The gradations spread across the pictures as a looks file's authored
     * pictures do ({@code BlockLooks.stagePicture}, which arrived with and replaced this edition's own copy of the
     * arithmetic), so Faithful's stage k, drawn at k/4 of the run, lands on picture k. Pure: safe on any thread.
     */
    public static int[] originalSand(int[] top, int size, float[][] ratios, int stage, int stageCount) {
        float[] ratio = ratios[com.trmtgtnh.dataload.BlockLooks.stagePicture(stage, stageCount, ratios.length)];
        return WearCompositor.applyModulation(top, size, ratio, ART_SIZE, 1f);
    }

    /** How many stages a pattern was drawn with, for interpolating an arbitrary stage count. */
    public static int artStageCount(String pattern) {
        if (PATTERN_SAND.equals(pattern) || PATTERN_POLISH.equals(pattern)) return SAND_ART_STAGES;
        if (PATTERN_GRASS.equals(pattern)) return GRASS_ART_STAGES;
        return DIRT_ART_STAGES;
    }

    /**
     * How much each authored sand stage flattened and darkened the sand it was drawn on.
     *
     * <p>
     * This is the wear curve for surfaces nobody drew art for. Sand is the right source for it
     * because its stages are a genuine modulation of the vanilla texture, going from speckled
     * to smooth and progressively darker; the dirt art, by contrast, is a rearrangement at
     * almost identical brightness and says nothing transferable about wearing down.
     *
     * @return one {@code {contrast, luma}} pair per authored stage
     */
    public static float[][] polishCurve(ResourceManager resources) {
        float[] cached = ORDER_CACHE.get(POLISH_CACHE_KEY);
        if (cached != null) return unflatten(cached);

        // Authored rather than measured. This curve used to be read off the sand artwork, on the
        // reasoning that whatever wear looks like on sand should transfer. It does not: the
        // artwork's total contrast rises over its first four stages, because it trades fine
        // speckle for broader blotches, so stone came out noisier than clean stone for most of
        // its chain and only settled at the very end. Stone that is being walked smooth should
        // get flatter and darker at every step, without exception, and it should be visible from
        // the first one - a couple of percent, which is what the measured curve gave, is not.
        float[] flat = { 0.92f, 0.93f, 0.82f, 0.86f, 0.70f, 0.79f, 0.58f, 0.72f, 0.45f, 0.66f };
        ORDER_CACHE.put(POLISH_CACHE_KEY, flat);
        return unflatten(flat);
    }

    private static float[][] unflatten(float[] flat) {
        float[][] out = new float[flat.length / 2][];
        for (int i = 0; i < out.length; i++) {
            out[i] = new float[] { flat[i * 2], flat[i * 2 + 1] };
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Resource access
    // ------------------------------------------------------------------

    /**
     * One of this mod's authored wear masks.
     *
     * <p>
     * Through {@link #blockTextureFile} rather than by building the path here, and that is not tidying.
     * The other editions keep block textures in {@code textures/blocks}; this version renamed the
     * folder to {@code textures/block}, and these two readers were the last places still spelling it
     * the old way. Nothing failed loudly: every mask came back null, {@code modulation} returned null
     * for every stage, and worn ground was drawn with the random fallback pattern - the whole authored
     * look silently replaced by the thing it exists instead of. One rule, in one place, is what stops
     * that happening to the next folder rename.
     */
    private static BufferedImage read(ResourceManager resources, String name) {
        return readLocation(resources, blockTextureFile(Trmt.MODID + ":" + name));
    }

    /** One of vanilla's own, for the surface a mask was drawn against. */
    private static BufferedImage readVanilla(ResourceManager resources, String name) {
        return readLocation(resources, blockTextureFile("minecraft:" + name));
    }

    /**
     * Reads any block texture by its icon name, from the file the block atlas itself loads for that name.
     *
     * <p>
     * This used to split the name at its colon by hand and keep the domain as written. Resource packs only
     * ever hold lower-case domains and the resource manager looks them up by exact case, so a face
     * registered as MyMod:turf_bottom read nothing here while its header was read, and priced, from
     * mymod's file; the sprite then fell back to vanilla dirt at the resource pack's size, far past the
     * price. Reading through {@link #blockTextureFile} keeps the price and the pixels on the same file.
     */
    public static BufferedImage readIcon(ResourceManager resources, String iconName) {
        if (iconName == null) return null;
        ResourceLocation file;
        try {
            file = blockTextureFile(iconName);
        } catch (RuntimeException unnamable) {
            return null;
        }
        return readLocation(resources, file);
    }

    /**
     * The file the block atlas loads for a registered sprite name, built the way 1.12.2's TextureMap builds
     * it: {@code textures/} and the name's own path. A 1.12.2 name carries its folder - {@code
     * minecraft:blocks/dirt} - and is taken as it is. A bare name in the other edition's form - {@code
     * dirt}, which is what FaceRules still hands out - is a block texture and gets the folder added.
     * Shared by readIcon and headerWidth, so that what a sprite is built from and what it is priced from
     * cannot drift apart again.
     */
    public static ResourceLocation blockTextureFile(String iconName) {
        ResourceLocation named = ResourceLocation.parse(VanillaNames.current(iconName));
        String path = named.getPath();
        // "block", not "blocks": the folder was renamed at 1.13, along with three of the textures in
        // it. Translated here rather than where the names are written, because the file that writes
        // them is shared byte for byte with the other editions. See VanillaNames.
        if (path.indexOf('/') < 0) path = "block/" + path;
        return ResourceLocation.fromNamespaceAndPath(named.getNamespace(), "textures/" + path + ".png");
    }

    private static BufferedImage readLocation(ResourceManager resources, ResourceLocation location) {
        String key = location.toString();
        // Held across the read, so two threads asking for one file decode it once; see IMAGE_CACHE.
        synchronized (IMAGE_CACHE) {
            if (IMAGE_CACHE.containsKey(key)) return IMAGE_CACHE.get(key);
            BufferedImage image = decode(resources, location);
            IMAGE_CACHE.put(key, image);
            return image;
        }
    }

    private static BufferedImage decode(ResourceManager resources, ResourceLocation location) {
        InputStream stream = null;
        try {
            Resource resource = resources.getResource(location)
                .orElseThrow(() -> new java.io.FileNotFoundException(location.toString()));
            stream = resource.open();
            // Through memory, not ImageIO's own cache: read(InputStream) copies every picture into a temporary file
            // first, and with the drive busy that copy held a stitch's readying for seconds (1.0.2). A grey picture as
            // stored, as the game reads it (1.0.3).
            return asStored(ImageIO.read(new MemoryCacheImageInputStream(stream)));
        } catch (IOException missing) {
            return null;
        } catch (RuntimeException broken) {
            Trmt.LOG.debug("Could not read {} for wear textures", location, broken);
            return null;
        } finally {
            if (stream != null) {
                try {
                    stream.close();
                } catch (IOException ignored) {
                    // The image was either read or it was not; nothing useful to do here.
                }
            }
        }
    }

    /**
     * A picture as the game reads it: a grey picture's stored values as its colors (1.0.3, carried from the 26.x
     * editions).
     *
     * <p>
     * The game decodes a texture's stored values as they are. ImageIO hands a grey PNG (color type 0) back in its
     * linear grey color space, and {@code getRGB} carries that into sRGB, so a stored grey of 169 reads as 213: a worn
     * picture thinned or composed from such a file drew a third brighter and flatter than the game's own. This
     * version's vanilla files are RGBA, but a pack's need not be, and from 26.1 vanilla's grass side overlay is grey. A
     * grey picture is copied here into ARGB from its raster, each sample scaled to eight bits, its alpha band where it
     * has one; any other picture is handed back as it is.
     */
    public static BufferedImage asStored(BufferedImage image) {
        if (image == null) return null;
        java.awt.image.ColorModel model = image.getColorModel();
        if (model.getColorSpace()
            .getType() != java.awt.color.ColorSpace.TYPE_GRAY) return image;
        java.awt.image.Raster raster = image.getRaster();
        int bands = raster.getNumBands();
        boolean alpha = model.hasAlpha() && bands > 1;
        int greyTop = (1 << model.getComponentSize(0)) - 1;
        int alphaTop = alpha ? (1 << model.getComponentSize(bands - 1)) - 1 : 1;
        int width = image.getWidth();
        int height = image.getHeight();
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                int grey = (raster.getSample(x, y, 0) * 255 + greyTop / 2) / greyTop;
                int clear = alpha ? (raster.getSample(x, y, bands - 1) * 255 + alphaTop / 2) / alphaTop : 255;
                out.setRGB(x, y, clear << 24 | grey << 16 | grey << 8 | grey);
            }
        }
        return out;
    }

    /**
     * The widths read from the headers of the block atlas's files this stitch, by the location the atlas loads each
     * from.
     *
     * <p>
     * Kept apart from the caches above, and not dropped by clearCaches, because it is filled before the stitch event
     * that clears those: the measuring injection reads every texture the atlas has gathered, and the planner then
     * prices every face from the same table. Dropped when the stitch reports on itself, and at the start of a stitch
     * the measure never reached.
     */
    private static final Map<String, Integer> HEADER_WIDTHS = new HashMap<String, Integer>();

    /** Drops every width read from a header. */
    public static void clearHeaderWidths() {
        HEADER_WIDTHS.clear();
    }

    /**
     * The width of the texture the block atlas loads for a registered icon name, read from the header of its file
     * without decoding a pixel, or nought where it cannot be read.
     *
     * <p>
     * The location is the one TextureMap loads, from blockTextureFile, which readIcon reads through as well: the
     * atlas lower-cases the domain and takes a name whose colon comes first or second as vanilla's, so a sprite
     * registered under a domain in capitals is loaded, priced and built from the lower-case domain's file. A PNG's
     * width comes from its first twenty-four bytes; anything else is asked of the image reader vanilla would load it
     * with, because vanilla chooses that reader by the file's content rather than its name. Nought covers a file
     * that is missing, one no image reader recognises, and a name whose sprite is read by a loader of its own and
     * has no file; the caller decides what each of those is priced at.
     *
     * <p>
     * Where the texture has a metadata file, the resource manager has already opened it along with the image, and
     * only reading that metadata closes it again, so it is read here for that reason alone. Left open, a pack in a
     * folder would hold a file handle for every animated texture until the collector came round.
     */
    public static int headerWidth(ResourceManager resources, String iconName) {
        if (resources == null || iconName == null) return 0;
        ResourceLocation file;
        try {
            file = blockTextureFile(iconName);
        } catch (RuntimeException unnamable) {
            return 0;
        }
        String key = file.toString();
        Integer known = HEADER_WIDTHS.get(key);
        if (known != null) return known.intValue();
        int width = readHeaderWidth(resources, file);
        HEADER_WIDTHS.put(key, Integer.valueOf(width));
        return width;
    }

    private static int readHeaderWidth(ResourceManager resources, ResourceLocation location) {
        InputStream stream = null;
        try {
            Resource resource = resources.getResource(location)
                .orElseThrow(() -> new java.io.FileNotFoundException(location.toString()));
            stream = resource.open();
            // No hasMetadata to ask any more - getMetadata simply answers null when there is
            // none - so the guard around this is gone and the call is not. The call is the point:
            // it is what makes a broken metadata file fail here, where this method can shrug at it,
            // rather than later inside the atlas where it cannot.
            try {
                resource.metadata()
                    .getSection(net.minecraft.client.resources.metadata.animation.AnimationMetadataSection.SERIALIZER);
            } catch (RuntimeException unparsable) {
                // Closed either way; a broken metadata file is vanilla's to report when it loads the sprite.
            }
            return AtlasPlan.fileWidth(stream);
        } catch (IOException missing) {
            return 0;
        } catch (RuntimeException broken) {
            return 0;
        } finally {
            if (stream != null) {
                try {
                    stream.close();
                } catch (IOException ignored) {
                    // The width was either read or it was not; nothing useful to do here.
                }
            }
        }
    }

    // ------------------------------------------------------------------
    // Sampling
    // ------------------------------------------------------------------

    /**
     * How many frames a vertical strip holds.
     *
     * <p>
     * The declared frame height wins where a pack gives one, because a frame is allowed not to be
     * square and a pack using one would otherwise be counted as having several times too many
     * frames. Where nothing is declared a frame is as tall as the image is wide, which is the rule
     * the game falls back on itself.
     */
    public static int frameCount(BufferedImage image, int declaredFrameHeight) {
        if (image == null) return 0;
        int frameHeight = declaredFrameHeight > 0 ? declaredFrameHeight : image.getWidth();
        if (frameHeight <= 0) return 0;
        return Math.max(1, image.getHeight() / frameHeight);
    }

    /**
     * One frame of a vertical strip, flattened to a square of the given edge.
     *
     * <p>
     * Deliberately not {@link #sample}, which clamps height to width so that an animated texture
     * reads as its first frame. That is what every other caller wants; this is the one caller that
     * wants the rest of them.
     */
    public static int[] framePixels(BufferedImage image, int frameIndex, int declaredFrameHeight, int size) {
        if (image == null || size <= 0) return null;
        int frameHeight = declaredFrameHeight > 0 ? declaredFrameHeight : image.getWidth();
        if (frameHeight <= 0) return null;
        int width = image.getWidth();
        int top = frameIndex * frameHeight;
        int[] out = new int[size * size];
        for (int y = 0; y < size; y++) {
            int sy = top + (size == frameHeight ? y : y * frameHeight / size);
            if (sy >= image.getHeight()) sy = image.getHeight() - 1;
            for (int x = 0; x < size; x++) {
                int sx = size == width ? x : x * width / size;
                out[y * size + x] = image.getRGB(Math.min(sx, width - 1), sy);
            }
        }
        return out;
    }

    /** Flattens an image into a square ARGB array of the given edge length. */
    public static int[] toPixels(BufferedImage image, int size) {
        int[] out = new int[size * size];
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                out[y * size + x] = sample(image, x, y, size);
            }
        }
        return out;
    }

    /**
     * Samples an image at a given output resolution, scaling by nearest neighbour.
     *
     * <p>
     * Height is clamped to width because animated textures are vertical strips of frames; only
     * the first frame is wanted, and a worn path does not need to animate.
     */
    public static int sample(BufferedImage image, int x, int y, int size) {
        int width = image.getWidth();
        int height = Math.min(image.getHeight(), width);
        int sx = size == width ? x : x * width / size;
        int sy = size == height ? y : y * height / size;
        return image.getRGB(Math.min(sx, width - 1), Math.min(sy, height - 1));
    }

    /** Edge length to generate at: the block's own resolution, so HD packs stay sharp. */
    public static int squareSize(BufferedImage image) {
        return image == null ? ART_SIZE : image.getWidth();
    }
}
