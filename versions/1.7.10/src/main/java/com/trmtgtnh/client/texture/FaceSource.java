package com.trmtgtnh.client.texture;

import java.awt.image.BufferedImage;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.IResourceManager;
import net.minecraft.init.Blocks;
import net.minecraft.util.IIcon;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.config.FamilySettings;
import com.trmtgtnh.dataload.BlockLooks;
import com.trmtgtnh.mixin.MixinSpriteFiltering;
import com.trmtgtnh.surface.SurfaceFamily;
import com.trmtgtnh.surface.SurfaceRegistry;
import com.trmtgtnh.surface.SurfaceShape;

/**
 * Where a wear sprite's faces come from, for the plan that prices them and the pass that builds them.
 *
 * <p>
 * One chain of names, followed the same way by both, to its end. A block's face is the icon its getIcon names; where it
 * names none, the file named after its registry name with _top, _bottom or _side added, or bare; and past those, the
 * vanilla texture of what the sprite is made of. The plan reads the widths of those files from their headers, before
 * anything has loaded. The pass reads pixels, taking them from the sprite the block already draws with wherever the
 * atlas has loaded it, with any filtering border taken off, and from the file otherwise. Until 0.9.212 the plan knew
 * only the icon's name and priced a block that named none at dirt and stone's edge, while the build found the file
 * after its registry name at whatever size that was.
 *
 * <p>
 * Render thread only: a block's getIcon is a mod's code and the resource manager reads zip files. One is made for each
 * sprite pass and dropped when it ends, and every face read is held until then, so a face a block shares across its
 * appearances, its wall and its mended side is read once. What it hands out is never written to, which is what lets
 * one array stand in several sources.
 */
public final class FaceSource {

    /** One face as the sprite pass read it. */
    static final class Face {

        /**
         * The face's pixels, square, or null where nothing could be read. Shared between sources, and never written to.
         */
        final int[] pixels;

        /** Whether they were copied out of the sprite the block already draws with, rather than read from a file. */
        final boolean fromAtlas;

        Face(int[] pixels, boolean fromAtlas) {
            this.pixels = pixels;
            this.fromAtlas = fromAtlas;
        }
    }

    private final IResourceManager manager;

    /** Faces copied out of the atlas this pass, by the sprite they came from, null where one had nothing to copy. */
    private final Map<TextureAtlasSprite, int[]> atlas = new IdentityHashMap<TextureAtlasSprite, int[]>();

    /** Faces read from files this pass, by the name read, null where the file gave nothing. */
    private final Map<String, int[]> files = new HashMap<String, int[]>();

    private int atlasFaces;

    private int croppedFaces;

    private int unborderedFaces;

    private int fileFaces;

    FaceSource(IResourceManager manager) {
        this.manager = manager;
    }

    /** Whether a family's look is the one that takes a cover off rather than wearing the face. */
    static boolean coverLook(FamilySettings look) {
        return look != null && FamilySettings.PATTERN_GRASS.equals(look.wearPattern);
    }

    /**
     * Whether a block's own look takes a cover off: a looks file's {@code look} for this very block where it gives one
     * Else its family's. Asked by the plan, which keys and prices the block's set by it, and by the sprite
     * that draws it, so both answer alike.
     */
    static boolean coverLook(FamilySettings look, Block block, int meta) {
        String pattern = drawnPattern(lookOf(block, meta), look == null ? null : look.wearPattern);
        return FamilySettings.PATTERN_GRASS.equals(pattern);
    }

    /**
     * The pattern a block's own look names (trmtr-api 1.1.0), from the set in use - this game's own patterns with a
     * visited server's laid over them - or null where the look names none, or names one no side defines.
     */
    static CustomPattern customOf(BlockLooks.Look own) {
        if (own == null || own.custom == null) return null;
        try {
            return PatternSet.inUse(com.trmtgtnh.dataload.DataLoad.table())
                .get(own.custom);
        } catch (RuntimeException unexpected) {
            return null;
        }
    }

    /**
     * The built-in look a block's face is worked by: where its look names a pattern in use, that pattern's base (or,
     * for a pattern this TRMTR cannot read, its fallback); else the look's own {@code look}, else the family's. The
     * plan and the sprite both ask here, so the cover a set is planned with is the cover its pictures draw.
     */
    static String drawnPattern(BlockLooks.Look own, String family) {
        CustomPattern custom = customOf(own);
        if (custom != null) return custom.drawn();
        return own == null ? family : own.patternOr(family);
    }

    /**
     * The look a block's own glow is asked of: none for a pattern drawn as a pattern, whose region holds only part of
     * its base and none of a glow the base would light (WearSprite.composeGlow); otherwise the look drawn.
     */
    static String glowPatternOf(BlockLooks.Look own) {
        CustomPattern custom = customOf(own);
        if (custom != null && custom.readable) return null;
        return drawnPattern(own, null);
    }

    /** What the looks files say of a block state, or none. Never throws. */
    static BlockLooks.Look lookOf(Block block, int meta) {
        if (block == null) return BlockLooks.Look.NONE;
        try {
            String name = SurfaceRegistry.registryName(block);
            return name == null ? BlockLooks.Look.NONE : BlockLooks.of(name, meta);
        } catch (RuntimeException unregistrable) {
            return BlockLooks.Look.NONE;
        }
    }

    /**
     * What a block draws on one side, as a name, or null when it will not say. Asked of the top to tell subtypes apart,
     * and by the plan for every face it prices. Says nothing when a block refuses, because the survey and the planner's
     * own walk both ask every block, and one refusal is worth no more than the line the build writes for it.
     */
    static String iconName(Block block, int meta, int side) {
        if (block == null) return null;
        try {
            IIcon icon = faceIcon(block, meta, side);
            return icon == null ? null : icon.getIconName();
        } catch (RuntimeException | LinkageError awkwardBlock) {
            // A LinkageError too: a mod's getIcon reaching for a class an absent or mismatched companion mod would hold
            // is one block that will not say, not the end of the stitch (1.0.2). Any other Error is the game's.
            return null;
        }
    }

    /**
     * The icon a covered block shows on a face: its own, except that a lawn drawing its top on that face keeps a lawn's
     * face, so everything downstream treats it as the lawn it is - see {@link FaceRules#lawnFace}, and the same read in
     * each port's ModelFaces ( S2). Vanilla's own icons, as the fringe and the mended side reach for them. Never a
     * stair: its stand-in is never grass's and takes the covered block's tint on every face, where the top is green and
     * vanilla's flank would not be. Asked where a covered block's icon is asked for what the ghost draws, and in the
     * block's own terms, so a block that throws on the metadata form of getIcon throws here as it did there.
     */
    public static IIcon faceIcon(Block block, int meta, int side) {
        IIcon icon = block.getIcon(side, meta);
        if (icon == null || side == 1) return icon;
        IIcon top = block.getIcon(1, meta);
        // One string compare for every other block's face, which is what hasOwnSides has always cost.
        if (top == null || !top.getIconName()
            .equals(icon.getIconName())) return icon;
        String lawn = FaceRules.lawnFace(top.getIconName(), icon.getIconName(), side);
        if (lawn == null || SurfaceShape.of(block, meta) == SurfaceShape.STAIR) return icon;
        return side == 0 ? Blocks.dirt.getIcon(0, 0) : Blocks.grass.getIcon(2, 0);
    }

    /**
     * The file named after a block's registry name, with the suffix its face conventionally carries or bare, where the
     * header of either can be read, or null.
     *
     * <p>
     * Chosen by the header rather than by decoding the image, so that the plan, which reads headers, and the pass
     * choose the same file. A header that reads over an image that will not decode is chosen all the same and yields
     * nothing at build time, where a decode would have gone on to the bare name.
     */
    static String suffixedName(IResourceManager manager, Block block, int side) {
        if (block == null) return null;
        // The registry name, because a block's texture name belongs to its own mod and cannot be asked for, and the two
        // agree by convention anyway: a block registered as modid:thing draws modid:thing.
        String base;
        try {
            Object registered = Block.blockRegistry.getNameForObject(block);
            if (registered == null) return null;
            base = registered.toString();
        } catch (RuntimeException unregistrable) {
            // A registry lookup should not throw, but the plan now asks this of every block while the stitch is
            // planned, and a block that makes it throw is better read by the vanilla name than allowed to stop the
            // stitch.
            return null;
        }
        if (base == null || base.isEmpty()) return null;

        String suffix = side == 1 ? "_top" : side == 0 ? "_bottom" : "_side";
        if (WearPatterns.headerWidth(manager, base + suffix) > 0) return base + suffix;
        if (WearPatterns.headerWidth(manager, base) > 0) return base;
        return null;
    }

    /**
     * The name a face is read from, as the plan and the pass both follow it: the icon, the file after the registry
     * name, then the vanilla texture of what the sprite is made of. Asked by the plan, so it says nothing when a block
     * refuses.
     */
    static String faceName(IResourceManager manager, Block block, int meta, int side, SurfaceFamily made) {
        if (block != null) {
            // A looks file's face, worn in place of the block's own top: priced and read as the top.
            String authored = side == 1 ? lookOf(block, meta).face : null;
            if (authored != null && WearPatterns.headerWidth(manager, authored) > 0) return authored;
            String icon = iconName(block, meta, side);
            if (icon != null) return icon;
            String suffixed = suffixedName(manager, block, side);
            if (suffixed != null) return suffixed;
        }
        return readable(manager, FaceRules.vanillaName(made, side));
    }

    /**
     * A vanilla name as it can be read here: the name itself where its file can be, else its second choice where that
     * one can (sculk's obsidian, deepslate's stone: FaceRules.secondChoice, 0.9.229), else the name, which reads as
     * nothing, as it always did. The plan prices the file the pass then reads.
     */
    static String readable(IResourceManager manager, String name) {
        if (name == null || WearPatterns.headerWidth(manager, name) > 0) return name;
        String second = FaceRules.secondChoice(name);
        return second != null && WearPatterns.headerWidth(manager, second) > 0 ? second : name;
    }

    /** The width of the file a face is read from, from its header, or nought where it cannot be read. */
    static int pricedWidth(IResourceManager manager, Block block, int meta, int side, SurfaceFamily made) {
        return WearPatterns.headerWidth(manager, faceName(manager, block, meta, side, made));
    }

    /**
     * The width of the vanilla file a fallback sprite reads for one side: the material it is made of (sculk worn into
     * stone, deepslate: FaceRules.fallbackName), each with its second choice, then, where none of that can be read, the
     * family's own. The same reads {@link #read} makes for a sprite with no block.
     */
    static int vanillaWidth(IResourceManager manager, SurfaceFamily family, SurfaceFamily appearance, int side) {
        int width = WearPatterns
            .headerWidth(manager, readable(manager, FaceRules.fallbackName(family, appearance, side)));
        if (width <= 0 && appearance != family) {
            width = WearPatterns.headerWidth(manager, readable(manager, FaceRules.vanillaName(family, side)));
        }
        return width;
    }

    /**
     * One face's pixels, for the sprite pass, following the chain faceName follows.
     *
     * <p>
     * Taken from the sprite the block is already drawing with, wherever that is loaded. That is the only source that is
     * always right: it is the pixels the game will actually put on screen, so it works for a block whose texture lives
     * somewhere the naming convention does not predict, for one assembled at runtime, and for a resource pack that
     * replaced it. Modded stone and chiselled blocks were coming out as vanilla stone and vanilla dirt precisely
     * because reading a file by name could not find them. The file is the fallback, for a sprite that holds no frames
     * at the pass: a connected-texture tile Chisel cuts only after stitching, or a loader that keeps none.
     */
    Face read(Block origin, int meta, int side, SurfaceFamily originFamily, SurfaceFamily appearance) {
        String name = null;
        if (origin != null && side == 1) {
            // A looks file's face in place of the block's own top. Its own pixels by the file's choice, so not
            // counted as improvised; a face that will not read falls through to the block's own.
            String authored = lookOf(origin, meta).face;
            int[] pixels = authored == null ? null : fileFace(authored);
            if (pixels != null) return new Face(pixels, true);
        }
        if (origin != null) {
            try {
                IIcon icon = faceIcon(origin, meta, side);
                if (icon instanceof TextureAtlasSprite) {
                    int[] loaded = atlasFace((TextureAtlasSprite) icon);
                    if (loaded != null) return new Face(loaded, true);
                }
                if (icon != null) name = icon.getIconName();
            } catch (RuntimeException | LinkageError awkwardBlock) {
                // Some blocks assume a world context even in the metadata form of getIcon. Falling back keeps one bad
                // actor from failing the whole stitch. A LinkageError as well, a mod's getIcon reaching for a class its
                // absent companion would hold (1.0.2).
                Trmt.LOG.debug(
                    "Block {} refused a plain getIcon; reading its face from a file instead",
                    origin,
                    awkwardBlock);
            }
            // Nothing came back, so try the convention instead. A block whose faces differ names them after its own
            // texture with a suffix - grass does it, mycelium does it, and so does the grass path, which is why a worn
            // path was coming out as vanilla dirt: the lookup failed and the only remaining answer was the family's
            // stock texture.
            if (name == null) name = suffixedName(manager, origin, side);
        }
        // Sculk worn into stone reads deepslate (FaceRules.fallbackName, 0.9.229), and a vanilla name whose file is
        // not here its second choice: sculk's obsidian before 1.19, and in the 1.7.10 edition without Et Futurum.
        if (name == null) name = FaceRules.fallbackName(originFamily, appearance, side);
        int[] pixels = fileFace(name);
        if (pixels == null) pixels = fileFace(FaceRules.secondChoice(name));
        if (pixels == null && appearance != originFamily && originFamily != null) {
            // A sprite drawn as a surface this one wears THROUGH into is made of that surface's material, which is why
            // the name above is the appearance's. If the pack cannot produce that material's texture, the honest second
            // choice is the material this block actually is - worn stone put through cobble's pattern is a poor cobble
            // and still an enormous improvement on nothing at all, which is what an unusable sprite leaves on the
            // ground.
            String familyName = FaceRules.vanillaName(originFamily, side);
            pixels = fileFace(familyName);
            if (pixels == null) pixels = fileFace(FaceRules.secondChoice(familyName));
        }
        return new Face(pixels, false);
    }

    /** Distinct sprites whose pixels were copied out of the atlas this pass. */
    int atlasFaces() {
        return atlasFaces;
    }

    /** Of those, how many were marked as loaded with the filtering border, carried it, and had it taken off. */
    int croppedFaces() {
        return croppedFaces;
    }

    /**
     * Of those, how many were marked as loaded with the border and did not carry it: cropped to the middle all the
     * same, or used as loaded where no wider than the border's sixteen pixels.
     */
    int unborderedFaces() {
        return unborderedFaces;
    }

    /** Distinct names read from a file that decoded this pass. */
    int fileFaces() {
        return fileFaces;
    }

    /** A loaded sprite's face, once per sprite a pass. */
    private int[] atlasFace(TextureAtlasSprite sprite) {
        if (atlas.containsKey(sprite)) return atlas.get(sprite);
        int[] face = copyFace(sprite);
        atlas.put(sprite, face);
        return face;
    }

    /**
     * A loaded sprite's face: the middle the game draws where it marked the sprite as loaded with the filtering border,
     * and the whole frame otherwise.
     *
     * <p>
     * Cropped on the mark rather than on the pixels, because the game draws by the mark: initSprite pulls a marked
     * sprite's texture coordinates in by the border whatever its frames hold. A marked frame that is not the face
     * wrapped as the game wraps it, from a loader that painted over the wrap or a mark left by an earlier load, which
     * only loadSprite clears, is cropped all the same and counted apart for the log; one no wider than the sixteen
     * pixels the border adds has no middle, and is used as it was loaded. A sprite class of a mod's own that draws its
     * whole frame despite the mark would be cropped wrongly, and none is known to. A sprite with no mark is copied as
     * it is, and no sprite the game loads from its file while filtering is off has one.
     */
    private int[] copyFace(TextureAtlasSprite sprite) {
        try {
            if (sprite.getFrameCount() <= 0) return null;
            int[][] frames = sprite.getFrameTextureData(0);
            if (frames == null || frames.length == 0 || frames[0] == null) return null;

            int width = sprite.getIconWidth();
            if (width <= 0 || width != sprite.getIconHeight()) return null;
            if (frames[0].length < (long) width * width) return null;

            atlasFaces++;
            if (((MixinSpriteFiltering) (Object) sprite).trmt$usesAnisotropicFiltering()) {
                if (AnisotropicBorder.bordered(frames[0], width)) {
                    croppedFaces++;
                } else {
                    unborderedFaces++;
                }
                int[] middle = AnisotropicBorder.crop(frames[0], width);
                if (middle != null) return middle;
            }
            return Arrays.copyOf(frames[0], width * width);
        } catch (RuntimeException awkwardSprite) {
            return null;
        }
    }

    /** A face read from its file at the file's own width, once per name a pass. */
    private int[] fileFace(String name) {
        if (name == null) return null;
        if (files.containsKey(name)) return files.get(name);
        BufferedImage image = WearPatterns.readIcon(manager, name);
        int[] pixels = image == null ? null : WearPatterns.toPixels(image, WearPatterns.squareSize(image));
        if (pixels != null) fileFaces++;
        files.put(name, pixels);
        return pixels;
    }
}
