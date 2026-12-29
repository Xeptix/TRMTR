package com.trmtgtnh.client.gui;

import java.awt.image.BufferedImage;
import java.io.InputStream;
import java.util.Arrays;
import java.util.Comparator;

import javax.imageio.ImageIO;
import javax.imageio.stream.MemoryCacheImageInputStream;

import com.mojang.blaze3d.platform.NativeImage;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.ReloadableResourceManager;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.server.packs.resources.ResourceManagerReloadListener;
import net.minecraft.world.level.GrassColor;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.client.settings.Canvas;
import com.trmtgtnh.client.settings.SettingsGeometry;

/**
 * The pictures the mod's own settings screen is drawn with: a lawn with a path worn across it, a heading laid on a
 * strip of path, a bar that wears from grass to dirt, the screen's dark dirt, the wordmark and the screen's icons
 * (0.9.228).
 *
 * <p>
 * The built-in screen uses worn dirt and grass behind it, headers on a path strip, sliders that wear grass to dirt, the mod's icon in
 * the title. <strong>The lawn is composed as 1.7.10 composes it</strong> (1.0.3): the game's own grass top, tinted
 * with the default grass color since the file is grey, over the game's own dirt, with {@code n} quarters of the grass
 * taken away at wear {@code n} of four by a fixed per-pixel hash, in four turns, so wear nought is all grass and wear
 * four the dirt itself. Until 1.0.3 the lawn was the worn ground's own pictures, {@code grass_top_<n>_r<k>} over
 * {@code dirt_all_0_r<k>}, which keep grass at every wear (232 of 256 pixels at nought, 59 at four), so the header
 * never faded to bare earth as 1.7.10's does and the mob picker's taller band read as unworn along its bottom (round
 * 2's R2-2 and R2-3).
 *
 * <p>
 * <strong>The screen's dark dirt is composed from the pack's own dirt</strong> (1.3), as in every edition:
 * the game's {@code textures/block/dirt.png} with each channel times {@code DIRT_BG} or {@code DIRT_PANEL}, made into
 * a texture of the screen's own the first time it is drawn and again after the resources reload, so it follows
 * whatever resource pack is loaded.
 *
 * <p>
 * Drawn with 26.x's {@code GuiGraphicsExtractor}: each picture blitted by its location through the GUI's textured
 * pipeline, which blends, a picture multiplied by a color as the blit's own color - 26.x has no shader color to set
 * and put back, so a tint is never left over for the next picture.
 */
public final class WornPathArt {

    /** The most worn square of lawn there is: every pixel of grass taken away. */
    static final int MOST_WORN = 4;

    /** The size a square of lawn is drawn at behind the screen: twice the picture's own sixteen. */
    static final int LAWN_SQUARE = 32;

    /** Every picture is sixteen by sixteen. */
    private static final int PICTURE = 16;

    /** What the screen's title is drawn beside: the tamper, the first tool the mod gives a player. */
    static final Identifier ICON = Identifier.fromNamespaceAndPath(Trmt.MODID, "textures/item/tamper.png");

    /** The game's own dirt, which the screen's dark dirt and the lawn's earth are composed from. */
    static final Identifier DIRT = Identifier.parse("textures/block/dirt.png");

    /** The game's own grass top, grey as the file holds it, which the lawn's grass is composed from (1.0.3). */
    static final Identifier GRASS = Identifier.parse("textures/block/grass_block_top.png");

    /** How many turns each square of lawn comes in. */
    static final int TURNS = 4;

    /** The composed squares of lawn, by wear then turn; null until first drawn and after a reload. */
    private static Identifier[][] lawn;

    /** The wordmark, regular and compact, and the settings screen's icons (1.3), shipped in the jar. */
    static final Identifier WORDMARK = Identifier.fromNamespaceAndPath(Trmt.MODID, "textures/gui/wordmark.png");

    static final Identifier WORDMARK_SMALL = Identifier.fromNamespaceAndPath(Trmt.MODID, "textures/gui/wordmark_small.png");

    static final Identifier ICONS = Identifier.fromNamespaceAndPath(Trmt.MODID, "textures/gui/settings_icons.png");

    /** The size the dark dirt is tiled at: the pack's sixteen pixels to sixteen GUI pixels. */
    static final int DIRT_TILE = 16;

    /** The settings screen's two dark dirts, composed from the pack; null until first drawn and after a reload. */
    private static Identifier dirtBg;

    private static Identifier dirtPanel;

    private static boolean listening;

    private WornPathArt() {}

    // ------------------------------------------------------------------
    // Composing - plain, so a test can ask it
    // ------------------------------------------------------------------

    /**
     * Which quarter of the grass each pixel of a {@code size} square is taken away in, nought to three: a fixed hash of
     * where it is, ranked, so each quarter holds exactly a quarter of the pixels and the answer never changes. 1.7.10's
     * arithmetic, line for line, so the lawns are the same lawn (1.0.3).
     */
    static int[] quarters(int size) {
        final int count = size * size;
        Integer[] order = new Integer[count];
        final int[] hashed = new int[count];
        for (int at = 0; at < count; at++) {
            order[at] = Integer.valueOf(at);
            hashed[at] = mix(at % size, at / size);
        }
        Arrays.sort(order, new Comparator<Integer>() {

            @Override
            public int compare(Integer a, Integer b) {
                int byHash = Integer.compare(hashed[a.intValue()], hashed[b.intValue()]);
                return byHash != 0 ? byHash : Integer.compare(a.intValue(), b.intValue());
            }
        });
        int[] quarter = new int[count];
        for (int rank = 0; rank < count; rank++) {
            quarter[order[rank].intValue()] = (int) ((long) rank * 4 / count);
        }
        return quarter;
    }

    /** A well-mixed number for a pixel, the same for the same place every time. */
    static int mix(int x, int y) {
        int h = x * 73856093 ^ y * 19349663;
        h ^= h >>> 16;
        h *= 0x85EBCA6B;
        h ^= h >>> 13;
        h *= 0xC2B2AE35;
        h ^= h >>> 16;
        return h;
    }

    /** A color multiplied by a tint, as the game tints grass; the alpha is the color's own. */
    static int tint(int argb, int tint) {
        int r = ((argb >> 16) & 0xFF) * ((tint >> 16) & 0xFF) / 255;
        int g = ((argb >> 8) & 0xFF) * ((tint >> 8) & 0xFF) / 255;
        int b = (argb & 0xFF) * (tint & 0xFF) / 255;
        return (argb & 0xFF000000) | r << 16 | g << 8 | b;
    }

    /**
     * One square of lawn, {@code size} by {@code size}: the dirt, and the tinted grass over it with {@code wear}
     * quarters of its pixels taken away, the whole turned a quarter turn clockwise {@code turn} times. Wear nought is
     * all grass and wear four the dirt itself, as 1.7.10 draws it; the worn ground's own pictures keep grass at every
     * wear, so a lawn of them never wore to bare earth (1.0.3, R2-2 and R2-3).
     *
     * @param grass the grass top's pixels, {@code size} square, as the file holds them
     * @param dirt  the dirt's pixels, {@code size} square
     */
    static int[] square(int[] grass, int[] dirt, int size, int wear, int turn, int tintColor) {
        int[] quarter = quarters(size);
        int[] out = new int[size * size];
        int worn = clampWear(wear);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                int from = unturned(x, y, size, turn & 3);
                int pixel = quarter[from] < worn ? dirt[from] : tint(grass[from], tintColor);
                out[y * size + x] = 0xFF000000 | pixel;
            }
        }
        return out;
    }

    /** Where the pixel drawn at {@code x, y} of a square turned {@code turn} times comes from, as an index. */
    static int unturned(int x, int y, int size, int turn) {
        int last = size - 1;
        switch (turn & 3) {
            case 1:
                return (last - x) * size + y;
            case 2:
                return (last - y) * size + (last - x);
            case 3:
                return x * size + (last - y);
            default:
                return y * size + x;
        }
    }

    /**
     * The game's default grass color, opaque.
     */
    static int grassColor() {
        return 0xFF000000 | GrassColor.getDefaultColor();
    }

    /** The tan a path top is drawn toward: the newer games' own path top, read by eye, as one color. */
    static final int PATH_TONE = 0x947A50;

    /**
     * A path top made from a pixel of dirt, as the 1.7.10 edition makes its Options button's path from the pack's dirt:
     * drawn most of the way toward a path's tan - lighter, warmer and flatter, as trodden earth is. The depth preset's
     * picture draws its rut's floor in it ({@code ChooserPictures.Depth}), the same color in every edition.
     */
    static int pathTop(int argb) {
        int out = 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int dirt = argb >> shift & 0xFF;
            int tone = PATH_TONE >> shift & 0xFF;
            out |= (dirt * 45 + tone * 55) / 100 << shift;
        }
        return out;
    }

    /**
     * The settings screen's dark dirt (1.3): the pack's own dirt with each channel times {@code factor},
     * opaque - {@code DIRT_BG} at 0.22 behind the panel, {@code DIRT_PANEL} at 0.16 inside it. Composed from the pack,
     * as the 1.7.10 edition's is, so it follows the resource pack.
     */
    static int[] darkened(int[] dirt, float factor) {
        int[] out = new int[dirt.length];
        for (int i = 0; i < dirt.length; i++) {
            out[i] = Canvas.darken(dirt[i] & 0xFFFFFF, factor);
        }
        return out;
    }

    /** How worn the lawn is at a point: four on the path's middle line, nought two squares and more from it. */
    static int wearOnThePath(int x, int y, int width, int height) {
        double across = width <= 0 ? 0D : x / (double) width;
        double line = height * 0.62D + Math.sin(across * Math.PI * 1.6D + 0.6D) * height * 0.14D;
        double squares = Math.abs(y - line) / LAWN_SQUARE;
        if (squares < 0.5D) return 4;
        if (squares < 1.0D) return 3;
        if (squares < 1.5D) return 2;
        if (squares < 2.0D) return 1;
        return 0;
    }

    /** A fixed turn for a square, from where it is. */
    static int turnAt(int column, int row) {
        int mixed = column * 73856093 ^ row * 19349663;
        return (mixed >>> 7) & 3;
    }

    private static int clampWear(int wear) {
        return wear < 0 ? 0 : wear > MOST_WORN ? MOST_WORN : wear;
    }

    // ------------------------------------------------------------------
    // The pack's dirt, read and made into textures of the screen's own
    // ------------------------------------------------------------------

    /**
     * How long composing took in the frame the settingsperf part is reading (0.9.228): reset at each frame's start by
     * {@code SettingsPictures.frame}, and nought in every frame but the one that composed.
     */
    static long composeNanos;

    /** The two dark dirts, composed from what the resource pack holds now, once until the pack changes. */
    private static void compose() {
        if (dirtBg != null && lawn != null) return;
        long started = System.nanoTime();
        try {
            composeNow();
        } finally {
            composeNanos += System.nanoTime() - started;
        }
    }

    private static void composeNow() {
        Minecraft mc = Minecraft.getInstance();
        listen(mc);
        BufferedImage grassImage = read(mc.getResourceManager(), GRASS);
        BufferedImage dirtImage = read(mc.getResourceManager(), DIRT);
        // The picture's own resolution, so a 32-pixel pack's lawn and dirt are drawn at 32 pixels; sixteen when it
        // cannot be read.
        int size = grassImage != null ? Math.min(grassImage.getWidth(), grassImage.getHeight())
            : dirtImage != null ? Math.min(dirtImage.getWidth(), dirtImage.getHeight()) : 16;
        size = Math.max(1, Math.min(size, 256));
        int[] grass = pixels(grassImage, size, 0xFF9E9E9E);
        int[] dirt = pixels(dirtImage, size, 0xFF866043);
        int tintColor = grassColor();
        TextureManager textures = mc.getTextureManager();
        Identifier[][] made = new Identifier[MOST_WORN + 1][TURNS];
        for (int wear = 0; wear <= MOST_WORN; wear++) {
            for (int turn = 0; turn < TURNS; turn++) {
                made[wear][turn] = upload(
                    textures,
                    "trmtgtnh_lawn_" + wear + "_r" + turn,
                    square(grass, dirt, size, wear, turn, tintColor),
                    size);
            }
        }
        lawn = made;
        dirtBg = upload(textures, "trmtgtnh_settings_dirt_bg", darkened(dirt, Canvas.DIRT_BG_FACTOR), size);
        dirtPanel = upload(textures, "trmtgtnh_settings_dirt_panel", darkened(dirt, Canvas.DIRT_PANEL_FACTOR), size);
    }

    /**
     * The pixels as a texture of the screen's own. 26.x's image takes a pixel as ARGB itself ({@code setPixel}), where
     * 1.21.1's took it with red and blue swapped, and a texture is registered under a name of this mod's choosing.
     */
    private static Identifier upload(TextureManager textures, String name, int[] argb, int size) {
        NativeImage image = new NativeImage(size, size, false);
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                image.setPixel(x, y, argb[y * size + x]);
            }
        }
        Identifier at = Identifier.fromNamespaceAndPath(Trmt.MODID, "dynamic/" + name);
        textures.register(at, new DynamicTexture(() -> name, image));
        dirtSize = size;
        return at;
    }

    /** The composed dirt's own size, in its pixels: the pack's dirt's. */
    private static int dirtSize = 16;

    /** Composed again, from the new pack, the next time anything is drawn after the resources reload. */
    private static void listen(Minecraft mc) {
        if (listening || !(mc.getResourceManager() instanceof ReloadableResourceManager)) return;
        listening = true;
        ((ReloadableResourceManager) mc.getResourceManager())
            .registerReloadListener((ResourceManagerReloadListener) resources -> forget());
    }

    private static void forget() {
        TextureManager textures = Minecraft.getInstance()
            .getTextureManager();
        if (dirtBg != null && textures != null) textures.release(dirtBg);
        if (dirtPanel != null && textures != null) textures.release(dirtPanel);
        if (lawn != null && textures != null) {
            for (Identifier[] turns : lawn) {
                for (Identifier one : turns) textures.release(one);
            }
        }
        dirtBg = null;
        dirtPanel = null;
        lawn = null;
    }

    private static BufferedImage read(ResourceManager resources, Identifier location) {
        try (InputStream stream = resources.open(location)) {
            // Through memory, not ImageIO's own cache: read(InputStream) copies every picture into a temporary file
            // first, and with the drive busy that copy held a stitch's readying for seconds (1.0.2). A grey picture as
            // stored, as the game reads it (1.0.3, WearPatterns.asStored).
            return com.trmtgtnh.client.texture.WearPatterns.asStored(ImageIO.read(new MemoryCacheImageInputStream(stream)));
        } catch (Exception unreadable) {
            Trmt.LOG.debug("The settings screen could not read {}; drawing it plain", location, unreadable);
            return null;
        }
    }

    /**
     * A picture's first frame as {@code size} by {@code size} pixels, by nearest pixel: an animated file is a column
     * of frames, so only its top square is the picture. A picture that could not be read is one color.
     */
    private static int[] pixels(BufferedImage image, int size, int fallback) {
        int[] out = new int[size * size];
        if (image == null) {
            Arrays.fill(out, fallback);
            return out;
        }
        int side = Math.max(1, Math.min(image.getWidth(), image.getHeight()));
        for (int y = 0; y < size; y++) {
            for (int x = 0; x < size; x++) {
                out[y * size + x] = image.getRGB(x * side / size, y * side / size);
            }
        }
        return out;
    }

    // ------------------------------------------------------------------
    // Drawing
    // ------------------------------------------------------------------

    /** Opaque white: a picture drawn as it is. */
    static final int WHITE = 0xFFFFFFFF;

    /**
     * One picture, blitted through the GUI's textured pipeline - which blends, so a thinned grass's transparent pixels
     * show what is under them - and multiplied by {@code color}, the blit's own color in 26.x: {@code w} by {@code h}
     * GUI pixels from {@code uw} by {@code vh} of its pixels at {@code u, v}.
     */
    static void blit(GuiGraphicsExtractor graphics, Identifier picture, int x, int y, int w, int h, float u, float v,
        int uw, int vh, int textureW, int textureH, int color) {
        graphics.blit(RenderPipelines.GUI_TEXTURED, picture, x, y, u, v, w, h, uw, vh, textureW, textureH, color);
    }

    /** One whole picture, drawn at any size. */
    static void picture(GuiGraphicsExtractor graphics, Identifier picture, int x, int y, int size) {
        picture(graphics, picture, x, y, size, WHITE);
    }

    /** One whole picture, drawn at any size and multiplied by an opaque color. */
    static void picture(GuiGraphicsExtractor graphics, Identifier picture, int x, int y, int size, int color) {
        blit(graphics, picture, x, y, size, size, 0F, 0F, PICTURE, PICTURE, PICTURE, PICTURE, color);
    }

    /**
     * One square of ground: earth, and grass over it worn as far as {@code wear} says. Drawn at any size and cut to
     * {@code width} from the left, so a row of squares can end part way through one.
     */
    static void square(GuiGraphicsExtractor graphics, int x, int y, int size, int width, int wear, int turn) {
        squareCut(graphics, x, y, size, width, size, wear, turn);
    }

    /** A square of ground cut to {@code width} across and {@code shownHeight} down from its top. */
    private static void squareCut(GuiGraphicsExtractor graphics, int x, int y, int size, int width, int shownHeight,
        int wear, int turn) {
        if (width <= 0 || size <= 0 || shownHeight <= 0) return;
        int shown = Math.min(width, size);
        int down = Math.min(shownHeight, size);
        int sourceW = Math.max(1, Math.round(PICTURE * (shown / (float) size)));
        int sourceH = Math.max(1, Math.round(PICTURE * (down / (float) size)));
        compose();
        blit(graphics, lawn[clampWear(wear)][turn & 3], x, y, shown, down, 0F, 0F, sourceW, sourceH, PICTURE, PICTURE,
            WHITE);
    }

    /**
     * The whole screen's lawn, with one path worn across it from left to right.
     *
     * <p>
     * The path is a gentle curve, worn deepest along its middle and less the further a square lies from it, the way
     * a real path wears: four in the middle, then three, two and one, and untouched grass beyond. Each square's turn
     * is fixed by where it is, so the lawn does not shimmer from frame to frame.
     */
    static void lawn(GuiGraphicsExtractor graphics, int width, int height) {
        for (int top = 0, row = 0; top < height; top += LAWN_SQUARE, row++) {
            for (int left = 0, column = 0; left < width; left += LAWN_SQUARE, column++) {
                int middleX = left + LAWN_SQUARE / 2;
                int middleY = top + LAWN_SQUARE / 2;
                square(graphics, left, top, LAWN_SQUARE, LAWN_SQUARE, wearOnThePath(middleX, middleY, width, height),
                    turnAt(column, row));
            }
        }
    }

    /**
     * How much of each half of the header's band, from its end, is untouched grass, and how much of its middle bare.
     */
    static final double BAND_GRASS = 0.15D;

    static final double BAND_DIRT = 0.15D;

    /**
     * How worn the header's band is at a square (1.0.3): grass at both ends, the most worn picture across the middle,
     * and every wear between
     * shown on the way, mixed square by square so it reads as a gradient. It does not change down the band. The path
     * it replaces ran below the band, so a taller band's bottom row was always the most worn: the mob picker's dirt
     * strip.
     */
    static int bandWear(int column, int row, int columns) {
        if (columns <= 1) return MOST_WORN;
        double across = (column + 0.5D) / columns;
        double fromMiddle = Math.abs(across * 2D - 1D);
        double worn = (1D - BAND_GRASS - fromMiddle) / (1D - BAND_GRASS - BAND_DIRT);
        worn = Math.max(0D, Math.min(1D, worn)) * MOST_WORN;
        double dither = (((mix(column, row) >>> 8) & 0xFF) + 0.5D) / 256D;
        return clampWear((int) Math.floor(worn + dither));
    }

    /**
     * The header's lawn band: squares of lawn across the full width, worn from grass at the ends to dirt in the
     * middle, cut to the band.
     */
    static void lawnBand(GuiGraphicsExtractor graphics, int width, int height) {
        int[][] wears = bandWears(width, height);
        for (int top = 0, row = 0; top < height; top += LAWN_SQUARE, row++) {
            for (int left = 0, column = 0; left < width; left += LAWN_SQUARE, column++) {
                int shown = Math.min(LAWN_SQUARE, height - top);
                squareCut(graphics, left, top, LAWN_SQUARE, LAWN_SQUARE, shown, wears[row][column], turnAt(column, row));
            }
        }
    }

    /** The wear of every square of a band {@code width} by {@code height}, by row then column, as it is drawn. */
    static int[][] bandWears(int width, int height) {
        int columns = Math.max(0, (width + LAWN_SQUARE - 1) / LAWN_SQUARE);
        int rows = Math.max(0, (height + LAWN_SQUARE - 1) / LAWN_SQUARE);
        int[][] out = new int[rows][columns];
        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < columns; column++) {
                out[row][column] = bandWear(column, row, columns);
            }
        }
        return out;
    }

    /**
     * A heading on a strip of path: worn deepest under the words and less towards each end, the strip's own height
     * square by square.
     */
    static void pathStrip(GuiGraphicsExtractor graphics, int x, int y, int width, int height) {
        int squares = Math.max(1, (width + height - 1) / height);
        for (int at = 0; at < squares; at++) {
            int left = x + at * height;
            int fromEnd = Math.min(at, squares - 1 - at);
            int wear = fromEnd == 0 ? 2 : fromEnd == 1 ? 3 : MOST_WORN;
            square(graphics, left, y, height, x + width - left, wear, turnAt(at, y));
        }
        outline(graphics, x - 1, y - 1, width + 2, height + 2, 0x80000000);
    }

    /**
     * A slider's track, worn grass (the grass top progresses from unworn to fully worn): a row of cells, one a stage of the track
     * ({@code Slider.stagesFor}), each this game's own grass top drawn as the ground draws a step of grass's wear
     * chain, from untouched grass to the last step before the ground sinks. Cells behind the handle fully worn, cells
     * ahead untouched, and the cell under it worn as far as the handle has come into it ({@code Slider.cellWear}). A
     * cell wider than the bar is high is laid square by square. 1.7.10's.
     */
    static void wornBar(GuiGraphicsExtractor graphics, int x, int y, int width, int height, double fraction, int stages) {
        int[] edges = cellEdges(width, stages);
        double[] wear = com.trmtgtnh.client.settings.Slider.cellWear(edges.length - 1, fraction);
        int last = com.trmtgtnh.erosion.ErosionChain.lastFlatIndex(com.trmtgtnh.surface.SurfaceFamily.GRASS);
        for (int at = 0; at + 1 < edges.length; at++) {
            int left = edges[at];
            int right = edges[at + 1];
            for (int from = left; from < right; from += height) {
                grassAt(graphics, x + from, y, height, Math.min(height, right - from), wear[at], last, at);
            }
        }
    }

    /**
     * The step of grass's wear chain a cell worn {@code wear} of the way is drawn as: -1, the game's own grass top, for
     * an untouched cell, else step {@code round(wear * last)}, where {@code last} is the chain's last step before the
     * ground sinks.
     */
    static int pictureFor(double wear, int last) {
        if (wear <= 0D || last < 0) return -1;
        int placed = (int) Math.round(Math.min(1D, wear) * last);
        return placed < 0 ? 0 : placed;
    }

    /**
     * One square of grass worn {@code wear} of the way, cut to {@code width}, drawn as the ground draws that step of
     * grass's wear chain: from the block atlas, the grass top or this mod's own worn picture for the step's appearance
     * and gradation ({@code WearSteps.chainPicture}), in the game's default grass color - as an item of grass is -
     * while the step still shows grass, and untinted once it has worn to another appearance, as the ground stops
     * tinting it. Cut by a scissor, since a sprite is drawn whole. Before the pictures are stitched, the screen's own
     * composed squares stand in. 1.7.10's.
     */
    private static void grassAt(GuiGraphicsExtractor graphics, int x, int y, int size, int width, double wear,
        int last, int turn) {
        if (width <= 0 || size <= 0) return;
        com.trmtgtnh.surface.SurfaceFamily grass = com.trmtgtnh.surface.SurfaceFamily.GRASS;
        int step = pictureFor(wear, last);
        com.trmtgtnh.surface.SurfaceFamily appearance = step < 0 ? grass
            : com.trmtgtnh.erosion.ErosionChain.familyAt(grass, step);
        int picture = step < 0 ? -1 : com.trmtgtnh.client.model.WearSteps.chainPicture(grass, step);
        net.minecraft.client.renderer.texture.TextureAtlasSprite icon = step < 0 ? grassTop()
            : appearance == null || picture < 0 ? null
                : com.trmtgtnh.client.texture.WearTextures
                    .icon(net.minecraft.world.level.block.Blocks.GRASS_BLOCK, 0, grass, appearance, picture, turn);
        if (icon == null) {
            square(graphics, x, y, size, width, (int) Math.round(Math.max(0D, wear) * MOST_WORN), turn);
            return;
        }
        int shown = Math.min(width, size);
        graphics.enableScissor(x, y, x + shown, y + size);
        graphics.blitSprite(
            RenderPipelines.GUI_TEXTURED,
            icon,
            x,
            y,
            size,
            size,
            appearance == grass ? grassColor() : 0xFFFFFFFF);
        graphics.disableScissor();
    }

    /** The game's own grass top on the block atlas, or null where the atlas has none of that name. */
    private static net.minecraft.client.renderer.texture.TextureAtlasSprite grassTop() {
        net.minecraft.client.renderer.texture.TextureAtlasSprite top = Minecraft.getInstance()
            .getAtlasManager()
            .getAtlasOrThrow(net.minecraft.data.AtlasIds.BLOCKS)
            .getSprite(Identifier.fromNamespaceAndPath("minecraft", "block/grass_block_top"));
        return top == null || net.minecraft.client.renderer.texture.MissingTextureAtlasSprite.getLocation()
            .equals(
                top.contents()
                    .name()) ? null : top;
    }

    /** The track's cells as {@code stages + 1} edges from 0 to {@code width}, as even as whole pixels allow. */
    static int[] cellEdges(int width, int stages) {
        int cells = Math.max(1, Math.min(stages, Math.max(1, width)));
        int[] edges = new int[cells + 1];
        for (int at = 0; at <= cells; at++) edges[at] = at * width / cells;
        return edges;
    }

    /**
     * A box of the screen's dark dirt: {@code DIRT_BG}, or {@code DIRT_PANEL} inside the list panel, sixteen GUI pixels
     * a tile. Laid tile by tile: 1.21.1 drew it as one quad over a repeating texture, and a 26.x texture's sampler is
     * the game's to choose, so the tiling is done here, each tile cut where the box ends. The tiles keep to the screen's
     * own grid, as the one quad's texture did, so the panel's dirt lines up with the background's.
     */
    static void dirt(GuiGraphicsExtractor graphics, int x0, int y0, int x1, int y1, boolean panel) {
        if (x1 <= x0 || y1 <= y0) return;
        compose();
        Identifier dirt = panel ? dirtPanel : dirtBg;
        int size = dirtSize;
        for (int top = Math.floorDiv(y0, DIRT_TILE) * DIRT_TILE; top < y1; top += DIRT_TILE) {
            int from = Math.max(top, y0);
            int to = Math.min(top + DIRT_TILE, y1);
            for (int left = Math.floorDiv(x0, DIRT_TILE) * DIRT_TILE; left < x1; left += DIRT_TILE) {
                int start = Math.max(left, x0);
                int end = Math.min(left + DIRT_TILE, x1);
                blit(
                    graphics,
                    dirt,
                    start,
                    from,
                    end - start,
                    to - from,
                    (start - left) * size / (float) DIRT_TILE,
                    (from - top) * size / (float) DIRT_TILE,
                    Math.max(1, (end - start) * size / DIRT_TILE),
                    Math.max(1, (to - from) * size / DIRT_TILE),
                    size,
                    size,
                    WHITE);
            }
        }
    }

    /**
     * The compact header's wordmark on one line, TRMT then REIMAGINED (use the full title where it fits and TRMT in narrow windows). Both halves are cut from the two shipped wordmarks, so it is the V2 artwork's own lettering:
     * the compact TRMT, and the REIMAGINED line from under the regular one, set on TRMT's baseline. The 1.7.10
     * edition's cut, pixel for pixel, the textures being the same bytes in every tree.
     */
    static final int LINE_TRMT_U = 8;

    static final int LINE_TRMT_WIDTH = 32;

    static final int LINE_GAP = 3;

    static final int LINE_WORD_U = 10;

    static final int LINE_WORD_V = 20;

    static final int LINE_WORD_WIDTH = 58;

    static final int LINE_WORD_HEIGHT = 9;

    /** Where REIMAGINED stands below the top of the compact TRMT, so the two share a baseline. */
    static final int LINE_WORD_DROP = 6;

    static final int LINE_WIDTH = LINE_TRMT_WIDTH + LINE_GAP + LINE_WORD_WIDTH;

    /** The space kept between the line and the help button or the header's icon buttons either side of it. */
    static final int LINE_CLEAR = 4;

    /**
     * Where the one-line wordmark starts in a compact header, centred, or -1 where it does not fit between the help
     * button and the leftmost of the header's three icon slots - a narrow window, where TRMT alone is drawn.
     */
    static int lineLeft(SettingsGeometry.Frame frame) {
        if (!frame.compact) return -1;
        int x = (frame.width - LINE_WIDTH) / 2;
        boolean fits = x >= frame.help.x1 + LINE_CLEAR && x + LINE_WIDTH <= frame.headerSlots[2].x0 - LINE_CLEAR;
        return fits ? x : -1;
    }

    /** The header's wordmark: the regular one, or in a compact header the one-line name where it fits, else TRMT. */
    static void wordmark(GuiGraphicsExtractor graphics, SettingsGeometry.Frame frame) {
        int line = lineLeft(frame);
        if (line < 0) {
            wordmark(graphics, frame.wordmark.x0, frame.wordmark.y0, frame.compact);
            return;
        }
        int y = frame.wordmark.y0;
        blit(graphics, WORDMARK_SMALL, line, y, LINE_TRMT_WIDTH, SettingsGeometry.WORDMARK_SMALL_HEIGHT, LINE_TRMT_U, 0F,
            LINE_TRMT_WIDTH, SettingsGeometry.WORDMARK_SMALL_HEIGHT, SettingsGeometry.WORDMARK_SMALL_WIDTH,
            SettingsGeometry.WORDMARK_SMALL_HEIGHT, WHITE);
        blit(graphics, WORDMARK, line + LINE_TRMT_WIDTH + LINE_GAP, y + LINE_WORD_DROP, LINE_WORD_WIDTH, LINE_WORD_HEIGHT,
            LINE_WORD_U, LINE_WORD_V, LINE_WORD_WIDTH, LINE_WORD_HEIGHT, SettingsGeometry.WORDMARK_WIDTH,
            SettingsGeometry.WORDMARK_HEIGHT, WHITE);
    }

    /** The wordmark, at one texture pixel to one GUI pixel. */
    static void wordmark(GuiGraphicsExtractor graphics, int x, int y, boolean compact) {
        int w = compact ? SettingsGeometry.WORDMARK_SMALL_WIDTH : SettingsGeometry.WORDMARK_WIDTH;
        int h = compact ? SettingsGeometry.WORDMARK_SMALL_HEIGHT : SettingsGeometry.WORDMARK_HEIGHT;
        blit(graphics, compact ? WORDMARK_SMALL : WORDMARK, x, y, w, h, 0F, 0F, w, h, w, h, WHITE);
    }

    /** One of the settings screen's icons, by its cell in the atlas. */
    static void settingsIcon(GuiGraphicsExtractor graphics, int cell, int x, int y) {
        if (cell < 0) return;
        int cells = Canvas.ICON_ATLAS_WIDTH / Canvas.ICON_CELL;
        int size = Canvas.ICON_CELL;
        blit(
            graphics,
            ICONS,
            x,
            y,
            size,
            size,
            (cell % cells) * size,
            (cell / cells) * size,
            size,
            size,
            Canvas.ICON_ATLAS_WIDTH,
            Canvas.ICON_ATLAS_HEIGHT,
            WHITE);
    }

    /** The title's tamper, sixteen pixels square. */
    static void tamper(GuiGraphicsExtractor graphics, int x, int y) {
        blit(graphics, ICON, x, y, 16, 16, 0F, 0F, 16, 16, 16, 16, WHITE);
    }

    /**
     * A one-pixel frame inside {@code x, y, width, height}: {@code GuiGraphicsExtractor.outline}.
     */
    static void outline(GuiGraphicsExtractor graphics, int x, int y, int width, int height, int color) {
        graphics.outline(x, y, width, height, color);
    }
}
