package com.trmtgtnh.client.dh;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;

import com.seibel.distanthorizons.api.DhApi;
import com.seibel.distanthorizons.api.enums.config.EDhApiHorizontalQuality;
import com.seibel.distanthorizons.api.enums.config.EDhApiMaxHorizontalResolution;
import com.seibel.distanthorizons.api.interfaces.block.IDhApiBlockStateWrapper;
import com.seibel.distanthorizons.api.interfaces.config.IDhApiConfigValue;
import com.seibel.distanthorizons.api.interfaces.config.client.IDhApiGraphicsConfig;
import com.seibel.distanthorizons.api.interfaces.world.IDhApiLevelWrapper;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiAfterRenderEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBlockColorOverrideEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiBlockStateWrapperCreatedEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiChunkProcessingEvent;
import com.seibel.distanthorizons.api.methods.events.abstractEvents.DhApiLevelLoadEvent;
import com.seibel.distanthorizons.api.methods.events.sharedParameterObjects.DhApiEventParam;
import com.seibel.distanthorizons.api.objects.DhApiResult;
import com.seibel.distanthorizons.api.objects.data.DhApiTerrainDataPoint;
import com.trmtgtnh.Trmt;
import com.trmtgtnh.block.ModBlocks;
import com.trmtgtnh.client.DistantColors;

/**
 * Tells Distant Horizons where wear appears and how to color it. This follows the 1.12.2 implementation.
 * <strong>The only class in this mod that names Distant
 * Horizons</strong>, in a package that is the only place one may: it is loaded only where that mod is (the client
 * proxy asks FML's loader first), so a game without it never loads a class of it and starts exactly as before.
 * Compiled against that mod's API 7.2.0 from Modrinth's Maven and never shipped with it (LGPL-3.0);
 * DistantHorizonsIsTouchedOnlyThroughThePluginTest holds all three.
 *
 * <p>
 * <strong>Which builds.</strong> Read with javap from each jar (1.0.2): Distant Horizons Retro 1.5.0 (API 7.2.0,
 * whose public API classes are 7.2.0's but for two event-parameter update methods this plugin never calls and the
 * logging config group) and GT New Horizons' own upstream-preview8 (DH 3.3.5-dev, API 7.3.0, every 7.2.0 signature
 * this plugin uses kept) both fire the two color events from {@code BlockStateWrapper} and {@code
 * ClientBlockStateColorCache}, as 3.3.3 for 1.12.2 does; so do GT New Horizons' upstream-preview-2 to -5, the
 * others read. Its alpha20 (DH 3.0.4-b-dev, API 7.0.0) fires neither. Its {@code
 * allowApiColorOverride} always answers false (0.9.229). There the plugin colors nothing and hands no chunk back,
 * since that mod never opts a state in ({@link DistantColors#ghostOptedIn}); it still hands that mod no ghost.
 *
 * <p>
 * <strong>That mod is never given a ghost (1.0.2).</strong> That mod saves the block states it holds by name;
 * until 1.0.2 this plugin put the ghost on every worn square, so its saves held {@code trmtgtnh:ghost} states, which
 * it reads as air once this mod is removed (one warning line; a worn square a one-block dip in the far view until
 * built again near). So that mod is given the original block and recolored: a ghost that mod meets as
 * it builds is handed over as the block it covers, and the wearable blocks are opted in to the color question, so
 * far paths still draw worn.
 *
 * <p>
 * What it hands back from those jars' own {@code WrapperFactory}: a block state is wrapped from {Block, Integer
 * meta, Integer block id} (upstream-preview8 reads all three into its {@code FakeBlockState}; Retro takes two or
 * three and reads the first two), and a chunk from {Chunk, World}. A state that mod hands back is its own {Block,
 * Integer meta}.
 * <ul>
 * <li>{@code DhApiBlockStateWrapperCreatedEvent}, fired once per block state as that mod first wraps it: every state
 * a ghost can cover, and this mod's ghosts, are opted in with {@code setAllowApiColorOverride(true)} ({@link
 * DistantColors#optsIn}); a ghost is also drawn fully opaque ({@code setOpacity(16)}), and a wearable block keeps its
 * own opacity, so far ice and snow are drawn as that mod draws them. Nothing else is touched.</li>
 * <li>{@code DhApiChunkProcessingEvent}, fired as that mod builds its data from a chunk, once at each change of
 * block down a column ({@code LodDataBuilder}): where the block is one of this mod's ghosts (a client chunk the
 * painter has painted), it is set to the block that ghost covers ({@link DistantColors#coveredBy}), so no ghost
 * reaches that mod's data or its saves; on every build. And once that mod has opted a state in, each square it reads
 * is asked {@link DistantColors#wornAt}, which remembers a worn square's color for when its record has gone.</li>
 * <li>{@code DhApiBlockColorOverrideEvent}, fired as that mod works out a far square's color, for an opted-in state
 * only: {@link DistantColors#colorAt} answers; its alpha is kept. That mod asks at the foot of a run, so the answer
 * is read up the run from there, and a wearable block's run only where the worn square it stands for was handed over
 * as that block.</li>
 * <li>{@code DhApiAfterRenderEvent}, each frame that mod draws: counted, so the harness can wait for a far picture,
 * and the chunks owed to that mod are looked at ({@link DistantColors#drawn}).</li>
 * <li>{@code DhApiLevelLoadEvent}, as each of that mod's levels loads: every state of every ghost, and every
 * wearable state, is wrapped there by the plugin itself, through {@code wrapperFactory.getBlockStateWrapper}, which
 * fires the wrapped event above while the plugin is bound. That mod keeps every wrapper it makes ({@code
 * WRAPPER_BY_BLOCK_ID_AND_META}, never cleared) and its API offers no way to make one again (carried from
 * 1.20.1).</li>
 * </ul>
 * And a chunk the painter has just painted is handed back to it through {@code
 * terrainRepo.overwriteChunkDataAsync}, because it read that chunk once, as it arrived, before the wear was there;
 * each chunk handed over is owed until the processing event names it ({@link DistantColors#processing}) and is
 * handed over again until then. The events run on that mod's own worker threads; what they ask of this mod is the
 * client's record at a square, which the ghost's model already reads off the main thread. And where the overlay is
 * switched either way, {@code renderProxy.clearRenderDataCache} has it build its far terrain again from the data it
 * holds.
 */
public final class DhPlugin implements DistantColors.Plugin {

    /** The name this mod gives that mod as the one setting its options, so a player can see who did. */
    static final String CALLER = "TRMT: Reimagined";

    /** The opacity that mod reads as a whole block. */
    static final int OPAQUE = 16;

    /** Why a chunk is not handed back yet: that mod has opted no state in, so it asks no worn square its color. */
    static final String NO_GHOST_OPTED_IN = "that mod has opted none of the block states this mod asks it to color in, so it colors no far square";

    private DhPlugin() {}

    /** Binds the events and opens the door; said once in the log either way. */
    public static void register() {
        try {
            DhApi.events.bind(DhApiBlockStateWrapperCreatedEvent.class, new OptInTheGhost());
            DhApi.events.bind(DhApiChunkProcessingEvent.class, new PutTheWearOn());
            DhApi.events.bind(DhApiBlockColorOverrideEvent.class, new ColorTheWear());
            DhApi.events.bind(DhApiAfterRenderEvent.class, new CountTheFrames());
            DistantColors.registered(new DhPlugin());
            DhApi.events.bind(DhApiLevelLoadEvent.class, new OptInEveryGhost());
            Trmt.LOG.info(
                "Distant Horizons {} (API {}.{}.{}): worn squares are drawn in far terrain in their map color, once it opts the wearable blocks in",
                DhApi.getModVersion(),
                Integer.valueOf(DhApi.getApiMajorVersion()),
                Integer.valueOf(DhApi.getApiMinorVersion()),
                Integer.valueOf(DhApi.getApiPatchVersion()));
        } catch (RuntimeException | LinkageError refused) {
            // An API this was not compiled against: far terrain keeps that mod's own colors, and the game goes on.
            Trmt.LOG.warn(
                "Distant Horizons is loaded and its API refused this mod's plugin; far terrain keeps its own colors: {}",
                refused.toString());
        }
    }

    /**
     * Every state a ghost can cover, and this mod's ghosts, asked for their color; a ghost drawn as a whole block,
     * a wearable block at its own opacity.
     */
    static final class OptInTheGhost extends DhApiBlockStateWrapperCreatedEvent {

        @Override
        public void blockStateWrapperCreated(DhApiEventParam<DhApiBlockStateWrapperCreatedEvent.EventParam> event) {
            if (event == null || event.value == null) return;
            IDhApiBlockStateWrapper wrapper = event.value.getBlockStateWrapper();
            if (wrapper != null && DistantColors.optsIn(wrapper.getWrappedMcObject())) {
                event.value.setAllowApiColorOverride(true);
                Block block = blockOf(wrapper.getWrappedMcObject());
                if (block != null && ModBlocks.isGhost(block)) event.value.setOpacity(OPAQUE);
            }
        }
    }

    /** Every state of this mod's ghosts, and every wearable state, wrapped as each of that mod's levels loads. */
    static final class OptInEveryGhost extends DhApiLevelLoadEvent {

        @Override
        public void onLevelLoad(DhApiEventParam<DhApiLevelLoadEvent.EventParam> event) {
            if (event == null || event.value == null) return;
            DistantColors.levelLoaded(event.value.levelWrapper);
        }
    }

    /**
     * Each ghost in a chunk that mod builds its data from handed over as the block it covers, never as itself,
     * on every build; and once that mod has opted a state in, each worn square's color remembered.
     */
    static final class PutTheWearOn extends DhApiChunkProcessingEvent {

        @Override
        public void blockOrBiomeChangedDuringChunkProcessing(
            DhApiEventParam<DhApiChunkProcessingEvent.EventParam> event) {
            if (event == null || event.value == null) return;
            DistantColors.processing(event.value.chunkX, event.value.chunkZ);
            DhApiChunkProcessingEvent.EventParam at = event.value;
            IDhApiBlockStateWrapper current = at.currentBlock;
            if (current == null || current.isAir() || current.isLiquid()) return;
            int x = (at.chunkX << 4) + at.relativeBlockPosX;
            int z = (at.chunkZ << 4) + at.relativeBlockPosZ;
            // A build that never opts a state in (alpha20) asks no color, so there is nothing to remember for it.
            if (DistantColors.ghostOptedIn()) {
                IBlockAccess world = clientWorldFor(at.levelWrapper);
                if (world != null) DistantColors.wornAt(world, x, at.blockPosY, z);
            }
            Object state = current.getWrappedMcObject();
            Block block = blockOf(state);
            if (block == null || !ModBlocks.isGhost(block)) return;
            IDhApiBlockStateWrapper covered = wrapped(
                DistantColors.coveredBy(state, x, at.blockPosY, z),
                at.levelWrapper);
            if (covered != null) at.setBlockOverride(covered);
        }
    }

    /** A worn square's color, from this client's record there or remembered from it. */
    static final class ColorTheWear extends DhApiBlockColorOverrideEvent {

        @Override
        public void onBlockColorOverridden(DhApiEventParam<DhApiBlockColorOverrideEvent.EventParam> event) {
            if (event == null || event.value == null) return;
            DhApiBlockColorOverrideEvent.EventParam square = event.value;
            IDhApiBlockStateWrapper wrapper = square.getBlockStateWrapper();
            Object state = wrapper == null ? null : wrapper.getWrappedMcObject();
            if (blockOf(state) == null) return;
            int rgb = DistantColors.colorAt(
                clientWorldFor(square.getLevelWrapper()),
                state,
                square.getBlockPosX(),
                square.getBlockPosY(),
                square.getBlockPosZ());
            if (rgb == DistantColors.OWN) return;
            square.setColor(square.getAlpha(), (rgb >> 16) & 0xFF, (rgb >> 8) & 0xFF, rgb & 0xFF);
        }
    }

    /** Each frame that mod draws, counted for the harness. */
    static final class CountTheFrames extends DhApiAfterRenderEvent {

        @Override
        public void afterRender(DhApiEventParam<Void> event) {
            DistantColors.drawn();
        }
    }

    /** The block of a state as that mod wraps it in this edition, {Block, Integer meta}, or null for anything else. */
    private static Block blockOf(Object state) {
        if (!(state instanceof Object[])) return null;
        Object[] held = (Object[]) state;
        return held.length > 0 && held[0] instanceof Block ? (Block) held[0] : null;
    }

    /**
     * A block and its metadata as that mod's factory takes them: {Block, Integer meta, Integer block id}, the three
     * upstream-preview8 reads into its FakeBlockState and Retro 1.5.0 allows (WrapperFactory.getBlockStateWrapper
     * in each, javap). Null for anything that is not {Block, Integer}.
     */
    private static Object[] wrappable(Object state) {
        Block block = blockOf(state);
        Object[] held = block == null ? null : (Object[]) state;
        if (held == null || held.length < 2 || !(held[1] instanceof Integer)) return null;
        return wrappable(block, ((Integer) held[1]).intValue());
    }

    private static Object[] wrappable(Block block, int meta) {
        return new Object[] { block, Integer.valueOf(meta), Integer.valueOf(Block.getIdFromBlock(block)) };
    }

    /**
     * This client's world, where the level that mod is building is the same dimension: the records are the
     * client's, whether that mod is reading the client's chunk or, in a world of the client's own, the server's.
     * Null for another dimension's level, whose squares this client knows nothing of.
     */
    private static IBlockAccess clientWorldFor(IDhApiLevelWrapper level) {
        Minecraft game = Minecraft.getMinecraft();
        World client = game == null ? null : game.theWorld;
        if (client == null) return null;
        Object wrapped = level == null ? null : level.getWrappedMcObject();
        if (wrapped instanceof World && ((World) wrapped).provider.dimensionId != client.provider.dimensionId)
            return null;
        return client;
    }

    /**
     * A block state, {Block, Integer meta}, as that mod wraps it in this level, or null where it cannot: that mod
     * keeps every wrapper it makes, so a covered block met again is the wrapper it already holds.
     */
    private static IDhApiBlockStateWrapper wrapped(Object state, IDhApiLevelWrapper level) {
        Object[] made = wrappable(state);
        if (made == null || DhApi.Delayed.wrapperFactory == null) return null;
        return DhApi.Delayed.wrapperFactory.getBlockStateWrapper(made, level);
    }

    /** That mod's wrapper of this world, or of its single-player level where it holds none of this one. */
    private static IDhApiLevelWrapper levelOf(Object world) {
        if (DhApi.Delayed.worldProxy == null || !DhApi.Delayed.worldProxy.worldLoaded()) return null;
        for (IDhApiLevelWrapper each : DhApi.Delayed.worldProxy.getAllLoadedLevelWrappers()) {
            if (each != null && each.getWrappedMcObject() == world) return each;
        }
        return DhApi.Delayed.worldProxy.getSinglePlayerLevel();
    }

    @Override
    public String heldAt(int x, int y, int z) {
        IDhApiLevelWrapper level = DhApi.Delayed.worldProxy == null ? null
            : DhApi.Delayed.worldProxy.getSinglePlayerLevel();
        if (level == null || DhApi.Delayed.terrainRepo == null)
            return "no single-player level loaded in Distant Horizons";
        DhApiResult<DhApiTerrainDataPoint> found = DhApi.Delayed.terrainRepo
            .getSingleDataPointAtBlockPos(level, x, y, z, DhApi.Delayed.terrainRepo.createSoftCache());
        if (found == null || !found.success) return "no reading: " + (found == null ? "no answer" : found.message);
        if (found.payload == null) return "nothing";
        DhApiTerrainDataPoint point = found.payload;
        return (point.blockStateWrapper == null ? "no block" : point.blockStateWrapper.getSerialString())
            + " (detail level "
            + point.detailLevel
            + ", y "
            + point.bottomYBlockPos
            + " to "
            + point.topYBlockPos
            + ")";
    }

    @Override
    public String reread(Object world, Object chunk) {
        if (!DistantColors.ghostOptedIn()) return NO_GHOST_OPTED_IN;
        if (DhApi.Delayed.terrainRepo == null) return "no terrain repository yet";
        IDhApiLevelWrapper level = levelOf(world);
        if (level == null) return "no level of this world loaded in Distant Horizons";
        DhApiResult<Void> done = DhApi.Delayed.terrainRepo
            .overwriteChunkDataAsync(level, new Object[] { chunk, world });
        return done != null && done.success ? null : done == null ? "no answer" : done.message;
    }

    @Override
    public String wrap(Object state, Object level) {
        if (DhApi.Delayed.wrapperFactory == null) return "no wrapper factory yet";
        if (!(level instanceof IDhApiLevelWrapper)) return "not a level of Distant Horizons': " + level;
        if (wrappable(state) == null) return "not a block and its metadata: " + state;
        return DhApi.Delayed.wrapperFactory.getBlockStateWrapper(wrappable(state), (IDhApiLevelWrapper) level) == null
            ? "no wrapper made"
            : null;
    }

    @Override
    public String redraw() {
        if (DhApi.Delayed.renderProxy == null) return "no render proxy yet";
        DhApiResult<Boolean> done = DhApi.Delayed.renderProxy.clearRenderDataCache();
        return done != null && done.success ? null : done == null ? "no answer" : done.message;
    }

    @Override
    public void pinForPhotograph(int chunks) {
        if (DhApi.Delayed.configs == null) return;
        IDhApiGraphicsConfig graphics = DhApi.Delayed.configs.graphics();
        if (chunks > 0) {
            set(graphics.chunkRenderDistance(), Integer.valueOf(chunks));
            set(
                graphics.fog()
                    .enableDhFog(),
                Boolean.FALSE);
            set(graphics.horizontalQuality(), EDhApiHorizontalQuality.EXTREME);
            set(graphics.maxHorizontalResolution(), EDhApiMaxHorizontalResolution.BLOCK);
        } else {
            graphics.chunkRenderDistance()
                .clearValue();
            graphics.fog()
                .enableDhFog()
                .clearValue();
            graphics.horizontalQuality()
                .clearValue();
            graphics.maxHorizontalResolution()
                .clearValue();
        }
    }

    /** A setting set with this mod named as the one setting it: the API's own form, not the deprecated one without. */
    private static <T> void set(IDhApiConfigValue<T> setting, T value) {
        setting.setValue(value, CALLER);
    }
}
