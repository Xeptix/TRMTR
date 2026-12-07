package com.trmtgtnh.client.journeymap;

import java.lang.reflect.InvocationHandler;
import java.lang.reflect.Method;
import java.lang.reflect.Proxy;
import java.util.EnumMap;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.client.Minecraft;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.block.GhostBlock;
import com.trmtgtnh.block.GhostRendering;
import com.trmtgtnh.block.ModBlocks;
import com.trmtgtnh.client.ClientErosionCache;
import com.trmtgtnh.erosion.ErosionChain;
import com.trmtgtnh.erosion.ErosionState;
import com.trmtgtnh.surface.SurfaceFamily;
import com.trmtgtnh.surface.SurfaceRegistry;

import cpw.mods.fml.common.Loader;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * Makes JourneyMap draw each worn position in a color taken from the block underneath it.
 *
 * <p>
 * The problem this solves: JourneyMap decides a block's color once per block-and-metadata and
 * caches it, so one ghost block covering a hundred different modded dirts drew all hundred the
 * same brown. An unworn modded block shows its own distinct color on the map - that color is
 * JourneyMap's own average of the block's texture - and the moment it wore, that distinctness
 * was lost. This hands JourneyMap a color handler for the ghost blocks that answers per
 * <em>position</em> instead: it looks up which real block the client is painting over at that
 * spot, asks JourneyMap what color it draws that block unworn, and darkens it for the wear.
 *
 * <p>
 * All of it is reflection, because JourneyMap is a soft dependency and not on the compile path.
 * If it is absent, or its internals have moved, every method here fails quietly behind the
 * {@link Loader#isModLoaded} guard and the ordinary family-generic fallback carries other map
 * mods. Nothing the game needs depends on any of this working.
 *
 * <p>
 * The handler has to be reinstalled from time to time: JourneyMap resets its block descriptors
 * when it reloads colors or changes dimension, which drops our handler back to its own. A cheap
 * watchdog on the client tick puts it back. Reinstalling is idempotent, so a spare pass costs
 * nothing but a few reflective calls over a few dozen blocks.
 */
@SideOnly(Side.CLIENT)
public final class JourneyMapColors {

    private static final int REINSTALL_INTERVAL_TICKS = 100;

    private static boolean resolved;
    private static boolean usable;

    /** {@code static BlockMD BlockMD.get(Block, int)}. */
    private static Method mGet;
    /** {@code void BlockMD.setBlockColorHandler(IModBlockColorHandler)}. */
    private static Method mSetHandler;
    /** {@code int BlockMD.getColor(ChunkMD, int, int, int)} - the origin's own unworn color. */
    private static Method mGetColor;
    private static Class<?> handlerInterface;

    private static final Map<SurfaceFamily, Object> PROXIES = new EnumMap<SurfaceFamily, Object>(SurfaceFamily.class);

    private static int tickCounter;

    private JourneyMapColors() {}

    /** Called from the client tick. Installs the handler, and puts it back if JourneyMap dropped it. */
    public static void tick() {
        if (!Loader.isModLoaded("journeymap")) return;
        if (!resolve()) return;
        if (tickCounter++ % REINSTALL_INTERVAL_TICKS != 0) return;
        install();
        watchdog();
    }

    /** Forgets everything, so a fresh world resolves and installs again. */
    public static void reset() {
        tickCounter = 0;
        // And the proof, so a new world proves the highlight again rather than
        // inheriting the last one's answer.
        answered = false;
        warned = false;
        quiet = 0;
    }

    /** Set the first time JourneyMap actually asked us for a highlighted color. */
    private static volatile boolean answered;

    /** Set once the watchdog has complained, so it complains once rather than every five seconds. */
    private static boolean warned;

    /** Install passes since worn ground existed on this client with nothing asked for. */
    private static int quiet;

    /**
     * Says once, in the log, that the desire-path highlight is genuinely being applied.
     *
     * <p>
     * Six things have to be true before one pixel of this exists - JourneyMap installed, its
     * internals where the resolver expects them, our handler still on the block descriptor,
     * JourneyMap actually calling it, the setting above nought, and the position worn at all - and
     * five of the six fail silently. This is the line that says all of them held. Both colors are
     * printed, so it also proves the blend ran rather than passing its input through.
     */
    private static void announceOnce(int x, int y, int z, int base, int result) {
        if (answered || com.trmtgtnh.config.TrmtConfig.desirePathHighlight <= 0f) return;
        answered = true;
        Trmt.LOG.info(
            "Desire-path highlight is live: JourneyMap asked for {},{},{} and was given #{} where the ground's own color is #{}",
            new Object[] { Integer.valueOf(x), Integer.valueOf(y), Integer.valueOf(z),
                String.format("%06X", Integer.valueOf(result & 0xFFFFFF)),
                String.format("%06X", Integer.valueOf(base & 0xFFFFFF)) });
    }

    /**
     * Says once, in the log, when the highlight is on and nothing has come of it.
     *
     * <p>
     * The piece two past silent failures argue for: a feature that never ran has to say so
     * unprompted rather than waiting to be asked. Held until this client actually holds worn
     * ground, because complaining on a fresh world - where there is simply nothing to highlight
     * yet - would train everybody to ignore the line, which is worse than having no line.
     */
    private static void watchdog() {
        if (com.trmtgtnh.config.TrmtConfig.desirePathHighlight <= 0f || answered || warned) {
            quiet = 0;
            return;
        }
        if (com.trmtgtnh.client.ClientErosionCache.get()
            .chunkCount() == 0) {
            quiet = 0;
            return;
        }
        if (++quiet < 4) return;
        warned = true;
        Trmt.LOG.warn(
            "Desire-path highlight is on and this client has worn ground, but JourneyMap has not asked this mod for a color in twenty seconds. Either JourneyMap is not mapping right now - automap off, or nothing worn within range - or it kept a color handler of its own instead of ours.");
    }

    // ------------------------------------------------------------------
    // Reflection setup
    // ------------------------------------------------------------------

    private static boolean resolve() {
        if (resolved) return usable;
        resolved = true;
        try {
            Class<?> blockMd = Class.forName("journeymap.client.model.BlockMD");
            Class<?> chunkMd = Class.forName("journeymap.client.model.ChunkMD");
            handlerInterface = Class.forName("journeymap.client.model.mod.ModBlockDelegate$IModBlockColorHandler");
            mGet = blockMd.getMethod("get", Block.class, int.class);
            mSetHandler = blockMd.getMethod("setBlockColorHandler", handlerInterface);
            mGetColor = blockMd.getMethod("getColor", chunkMd, int.class, int.class, int.class);
            usable = true;
        } catch (Throwable notThere) {
            // A different JourneyMap, or none. Leave the fallbacks to carry the map.
            Trmt.LOG.info("JourneyMap per-block colors unavailable ({}); using the family fallback", notThere);
            usable = false;
        }
        return usable;
    }

    // ------------------------------------------------------------------
    // Installing the handler
    // ------------------------------------------------------------------

    private static void install() {
        for (Block block : ModBlocks.all()) {
            if (!(block instanceof GhostBlock)) continue;
            Object proxy = proxyFor(((GhostBlock) block).appearance());
            if (proxy == null) continue;
            for (int meta = 0; meta < 16; meta++) {
                try {
                    Object blockMd = mGet.invoke(null, block, Integer.valueOf(meta));
                    if (blockMd != null) mSetHandler.invoke(blockMd, proxy);
                } catch (Throwable awkward) {
                    // One metadata JourneyMap will not describe is not worth stopping the rest.
                }
            }
        }
    }

    private static Object proxyFor(SurfaceFamily appearance) {
        Object proxy = PROXIES.get(appearance);
        if (proxy != null) return proxy;
        try {
            proxy = Proxy.newProxyInstance(
                handlerInterface.getClassLoader(),
                new Class<?>[] { handlerInterface },
                new Handler(appearance));
            PROXIES.put(appearance, proxy);
        } catch (Throwable awkward) {
            return null;
        }
        return proxy;
    }

    // ------------------------------------------------------------------
    // The handler itself
    // ------------------------------------------------------------------

    private static final class Handler implements InvocationHandler {

        private final SurfaceFamily appearance;

        Handler(SurfaceFamily appearance) {
            this.appearance = appearance;
        }

        @Override
        public Object invoke(Object proxy, Method method, Object[] args) {
            String name = method.getName();
            if (method.getDeclaringClass() == Object.class) {
                if ("toString".equals(name)) return "TrmtGhostColor(" + appearance + ")";
                if ("hashCode".equals(name)) return Integer.valueOf(System.identityHashCode(proxy));
                if ("equals".equals(name)) return Boolean.valueOf(proxy == (args == null ? null : args[0]));
                return null;
            }
            try {
                // getBlockColor(ChunkMD, BlockMD, worldX, y, worldZ): the per-position question.
                if ("getBlockColor".equals(name) && args != null && args.length >= 5) {
                    int x = ((Integer) args[2]).intValue();
                    int y = ((Integer) args[3]).intValue();
                    int z = ((Integer) args[4]).intValue();
                    return Integer.valueOf(colorAt(args[0], x, y, z));
                }
                // Anything else JourneyMap asks that wants a color - a palette export, say - gets
                // the family-generic answer. Non-color methods (void, boolean) fall through to null.
                Class<?> returns = method.getReturnType();
                if (returns == Integer.class || returns == int.class) {
                    return Integer.valueOf(GhostRendering.mapFallbackColor(appearance));
                }
            } catch (Throwable awkward) {
                Class<?> returns = method.getReturnType();
                if (returns == Integer.class || returns == int.class) {
                    return Integer.valueOf(GhostRendering.mapFallbackColor(appearance));
                }
            }
            return null;
        }

        /** The color to draw one position: the origin block's own, darkened for the wear. */
        private int colorAt(final Object chunkMd, final int x, final int y, final int z) {
            int wearMeta = 0;
            try {
                Minecraft mc = Minecraft.getMinecraft();
                if (mc.theWorld != null) wearMeta = mc.theWorld.getBlockMetadata(x, y, z);
            } catch (Throwable ignore) {
                // A read racing a chunk unload. Zero is the least-worn stage, which is harmless.
            }

            int packed = -1;
            try {
                packed = ClientErosionCache.get()
                    .originAt(x, y, z);
            } catch (Throwable ignore) {
                // Same race. Fall through to the family color.
            }

            int sink = 0;
            try {
                short state = ClientErosionCache.get()
                    .stateAt(x, y, z);
                if (state != ErosionState.NONE) sink = ErosionState.sinkOf(state);
            } catch (Throwable ignore) {
                // A read racing a chunk unload. No sink is the least-worn answer, and harmless.
            }
            return colorFor(
                appearance,
                wearMeta,
                sink,
                packed,
                (origin, originMeta) -> originColor(chunkMd, origin, originMeta, x, y, z),
                true,
                x,
                y,
                z);
        }

        /**
         * The color JourneyMap draws the origin block unworn - its own texture average, which is the distinct dot
         * each modded block shows - or -1 where it will not answer, for the block's vanilla map color and then the
         * family color to stand in ({@link JourneyMapColors#coveredRgb}).
         */
        private int originColor(Object chunkMd, Block origin, int originMeta, int x, int y, int z) {
            try {
                Object originMd = mGet.invoke(null, origin, Integer.valueOf(originMeta));
                if (originMd != null) {
                    Object color = mGetColor
                        .invoke(originMd, chunkMd, Integer.valueOf(x), Integer.valueOf(y), Integer.valueOf(z));
                    if (color instanceof Integer) return ((Integer) color).intValue() & 0xFFFFFF;
                }
            } catch (Throwable awkward) {
                // JourneyMap could not color the origin. Its own map color is the next best.
            }
            return -1;
        }
    }

    // ------------------------------------------------------------------
    // The color of one square, for JourneyMap and for far terrain
    // ------------------------------------------------------------------

    /** What JourneyMap draws a covered block unworn at the square being colored, or -1 where it will not say. */
    interface JourneyMapsOwn {

        int of(Block origin, int originMeta);
    }

    /**
     * The color Distant Horizons' far terrain draws a worn square in, as 0xRRGGBB, or -1 where nothing is recorded
     * (1.0.2). It is the color this class works out for JourneyMap,
     * square by square, read from this client's record through its proxy as the far terrain reads it: the covered
     * block's own map color, faded along its chain toward what that chain ends in and darkened by how far along it the
     * square is, with no answer of JourneyMap's to start from. The desire-path pull is left off: it is a map's alone,
     * as {@code client.desirePathHighlight} says, and far terrain is the ground itself, seen from further away. Until
     * far terrain took one darker entry of the map palette for the material the square's stand-in answers (1.12.2's
     * {@code GhostMapColor.worn}, carried), the same entry for every square of a material however worn, and an entry
     * this edition's smaller palette put elsewhere (earth's was black here).
     */
    public static int farColor(int x, int y, int z) {
        short state = Trmt.proxy.erosionStateAt(x, y, z);
        if (state == ErosionState.NONE) return -1;
        SurfaceFamily appearance = ErosionState.familyOf(state);
        int layer = ErosionState.layerOf(state);
        if (appearance == null || layer < 0) return -1;
        return colorFor(
            appearance,
            layer,
            ErosionState.sinkOf(state),
            Trmt.proxy.originPackedAt(x, y, z),
            (origin, meta) -> -1,
            false,
            x,
            y,
            z);
    }

    /**
     * The color for one square: the origin block's own, faded along the chain it walks toward what that chain ends in,
     * and darkened for how far along it the square is. Shared by JourneyMap's handler and far terrain ({@link
     * #farColor}), so the two cannot drift; {@code forJourneyMap} is false for far terrain alone, which takes neither
     * the desire-path pull nor the proof that JourneyMap asked.
     *
     * @param appearance the family the square is drawn as (the ghost's, which the painter chose from the record)
     * @param layer      the record's layer, which the ghost's metadata carries
     * @param packed     the covered block, {@code id << 4 | meta}, or -1 where it is not known
     */
    static int colorFor(SurfaceFamily appearance, int layer, int sink, int packed, JourneyMapsOwn journeyMaps,
        boolean forJourneyMap, int x, int y, int z) {
        if (packed >= 0) {
            Block origin = Block.getBlockById(packed >> 4);
            int originMeta = packed & 0xF;
            if (origin != null && !(origin instanceof GhostBlock)) {
                // The chain is the origin block's, not the ghost's - a worn lawn walks into
                // dirt partway down, and it is grass's eighty steps it is walking.
                SurfaceFamily base = SurfaceRegistry.familyOf(origin, originMeta);
                SurfaceFamily walking = base == null ? appearance : base;
                return shaded(
                    forJourneyMap,
                    x,
                    y,
                    z,
                    wornFraction(
                        walking,
                        base == null ? null : SurfaceRegistry.throughOf(origin, originMeta),
                        appearance,
                        layer,
                        sink),
                    coveredRgb(journeyMaps, origin, originMeta, appearance),
                    GhostRendering.mapFallbackColor(endOf(walking)));
            }
        }
        return shaded(
            forJourneyMap,
            x,
            y,
            z,
            wornFraction(appearance, null, appearance, layer, sink),
            GhostRendering.mapFallbackColor(appearance),
            GhostRendering.mapFallbackColor(endOf(appearance)));
    }

    /**
     * The color handed back for a square, and the one place that proves the highlight ran.
     *
     * <p>
     * {@link #announceOnce} had no caller until 0.9.222, so the line saying the highlight is live never
     * printed, and the watchdog - which waits for that line - warned on every world with worn ground and
     * the highlight on, JourneyMap asking or not. Said for a worn square only: an unworn one
     * is given its own color, which proves nothing about the blend. For far terrain ({@code forJourneyMap}
     * false), the material and its darkening alone, and no proof, since JourneyMap asked nothing (1.0.2).
     */
    private static int shaded(boolean forJourneyMap, int x, int y, int z, float worn, int base, int toward) {
        if (!forJourneyMap) return GhostRendering.materialColorFor(worn, base, toward);
        int result = GhostRendering.mapColorFor(worn, base, toward);
        if (worn > 0f) announceOnce(x, y, z, base, result);
        return result;
    }

    /**
     * What this ground turns into by the end of its run, or itself where it turns into nothing.
     *
     * <p>
     * Asked of the chain rather than of a table, so a pack that has pointed turf at its own
     * loam gets that loam and nothing here has to know it exists. A family whose chain never
     * leaves home answers with itself, so its squares fade from the covered block's own color
     * toward their family's map color - not a no-op, since the start is the block's own and the
     * end the family's.
     */
    private static SurfaceFamily endOf(SurfaceFamily base) {
        if (base == null) return null;
        int length = ErosionChain.length(base);
        if (length <= 0) return base;
        SurfaceFamily last = ErosionChain.familyAt(base, length - 1);
        return last == null ? base : last;
    }

    /**
     * How far along its whole run this position is, from nothing to one.
     *
     * <p>
     * The layer alone will not do it, and that is the whole of what was wrong here. A layer is
     * sixteen gradations and the ground sinks a pixel at the end of each one, so a square four
     * layers down reports the same layer number as one that has barely begun - and the map
     * drew them the same shade. The sink is the other half of the answer, cached beside the
     * state the client already draws from, and with both the chain can say exactly which of
     * its eighty steps this is.
     */
    private static float wornFraction(SurfaceFamily base, SurfaceFamily[] through, SurfaceFamily appearance, int layer,
        int sink) {
        if (base == null) return 0f;
        // Along the chain the block follows: its own, where a data file gives it one.
        ErosionChain.Chain chain = ErosionChain.of(base, through);
        int length = chain.length();
        if (length <= 1) return 0f;
        int index = chain.indexOf(appearance, layer, sink);
        if (index < 0) index = 0;
        if (index > length - 1) index = length - 1;
        return index / (float) (length - 1);
    }

    /**
     * The color the origin block starts from: what JourneyMap draws it unworn where it says, else the block's vanilla
     * map color, else the family color.
     */
    private static int coveredRgb(JourneyMapsOwn journeyMaps, Block origin, int originMeta, SurfaceFamily appearance) {
        int theirs = journeyMaps.of(origin, originMeta);
        if (theirs >= 0) return theirs;
        try {
            MapColor own = origin.getMapColor(originMeta);
            if (own != null) return own.colorValue;
        } catch (Throwable awkward) {
            // Fall through.
        }
        return GhostRendering.mapFallbackColor(appearance);
    }
}
