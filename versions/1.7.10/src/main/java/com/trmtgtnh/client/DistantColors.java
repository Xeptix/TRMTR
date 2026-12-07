package com.trmtgtnh.client;

import java.lang.ref.WeakReference;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.LongSupplier;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.block.GhostBlock;
import com.trmtgtnh.block.ModBlocks;
import com.trmtgtnh.command.CommandTrmt;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.erosion.ErosionKey;
import com.trmtgtnh.erosion.ErosionState;
import com.trmtgtnh.network.TrmtNetwork;
import com.trmtgtnh.surface.SurfaceFamily;
import com.trmtgtnh.surface.SurfaceRegistry;

/**
 * What a worn square is in Distant Horizons' far terrain, and the one door between that mod's plugin and the rest
 * of this one. The 1.0.2 implementation follows the corresponding class from the 1.12.2 edition.
 *
 * <p>
 * <strong>Which Distant Horizons.</strong> GT New Horizons' {@code distanthorizons-alpha20.jar} lets no mod color
 * far blocks. Its {@code allowApiColorOverride} answers false, and nothing in
 * it fires either color event (0.9.229 phase 2). Distant Horizons Retro 1.5.0 (CurseForge, DarkShadow44's
 * standalone port) and GT New Horizons' own {@code upstream-preview8}, and its
 * upstream-preview-2 to -5 read beside them, do: their {@code BlockStateWrapper} fires the wrapped event and keeps
 * the flag, and their {@code ClientBlockStateColorCache} fires the color event with the square's position (javap of
 * each, 1.0.2). So this edition carries 1.12.2's plugin for those
 * builds, and on a build that never opts a state in the plugin colors nothing ({@link #ghostOptedIn}), though it
 * still hands that mod no ghost (below).
 *
 * <p>
 * <strong>Nothing here names Distant Horizons</strong>, so this class loads in every game. The plugin ({@code
 * com.trmtgtnh.client.dh.DhPlugin}, the only code that does) is registered only where that mod is loaded, asks this
 * class which blocks to opt in, which squares are worn and what color each is, and hands back the counts the
 * harness reads and the two things the harness may ask of that mod: what it holds at a square, and its settings
 * pinned for a photograph. {@code DistantHorizonsIsTouchedOnlyThroughThePluginTest} holds the line.
 *
 * <p>
 * <strong>A block state, in this edition, is a block and its metadata.</strong> That mod's 1.7.10 builds wrap
 * {@code Object[] { Block, Integer }} ({@code BlockStateWrapper.getWrappedMcObject}, javap of Retro 1.5.0 and
 * upstream-preview8), and every state is known here by its block's id and its metadata ({@link #stateKey}), since
 * that mod hands back its own array and never the one asked with.
 *
 * <p>
 * <strong>That mod is given the covered block, never a ghost (1.0.2).</strong> That mod saves every block
 * state it holds in its far terrain by name, and until 1.0.2 the plugin put this mod's ghost on every worn square it
 * built from, so its saves held {@code trmtgtnh:ghost} states; with this mod removed it reads each as air, one
 * warning line, and a worn square becomes a one-block dip in the far view until it is built again near (measured on
 * 1.21.1). So that mod is given the original block and recolored: wherever that mod
 * builds from a square holding a ghost (a client chunk the painter has painted), the plugin hands it the block that
 * ghost covers ({@link #coveredBy}), or the family's plain block where this client does not know it, and every
 * wearable block state ({@link #wearable}) is opted in to its color question instead of the ghost alone, so far
 * paths still draw worn. The ghosts stay opted in, for far terrain saved before 1.0.2. The price is that the color
 * question is asked of every far square of grass, earth, sand, stone and the rest, so {@link #colorAt} reads
 * nothing for a chunk this client has no record of and remembers nothing in.
 *
 * <p>
 * <strong>Why the plugin is told of chunks to read again.</strong> An early test on 1.20.1 drew no wear at all:
 * that mod reads a client chunk once, as it arrives, before this mod's painter has painted it, and in a world of the
 * client's own it also reads the server's chunks. So a chunk is handed to it again each time the painter has painted
 * it ({@link #painted}), and as it builds its data from any chunk the plugin has this class remember every square it
 * says is worn ({@link #wornAt}), so the color outlives the record.
 *
 * <p>
 * <strong>The color is the one a map mod is given (1.0.2).</strong> A worn square's color is the one this mod
 * works out for JourneyMap square by square ({@code JourneyMapColors.farColor}): the covered block's own map color,
 * faded along its chain toward what that chain ends in and darkened by how far along it the square is, without the
 * desire-path pull, which is a map's alone. So far terrain draws a path graded as it wears, each block it crosses in
 * its own color, and an untouched lawn beside it in that mod's own color for grass. Previously it took 1.12.2's rule,
 * the stand-in's map color one palette step darker, which this edition's smaller palette put elsewhere (worn earth
 * was black here) and which was the same for every square of a material however worn.
 *
 * <p>
 * <strong>And it is remembered, until this client learns otherwise.</strong> The color is read from this client's
 * record at the square, and the client holds records only for the chunks the server is sending it; far terrain is
 * drawn exactly where those are not. So the color each square was given while its record was here is kept, and
 * given again once the record has gone. It is dropped the moment this client learns the square is no longer worn,
 * which is each of the ways the server tells it: the square cleared while the chunk is held ({@link #cleared}), the
 * chunk's whole statement no longer listing it ({@link #restated}), the chunk arriving again with no record in it
 * at all and no statement following it ({@link #arrivedBare}, since the server sends nothing for a chunk with no
 * wear), and everything cleared ({@link #forgetAll}); and, whenever that mod asks of a square in a chunk this
 * client holds, the record there is the whole answer. Each time a square is forgotten, or a ghost the far terrain
 * read is lifted, the chunk is handed to that mod again so its own picture loses the wear too. What healed while the
 * chunk was never sent again is not known to this client, and stays as it was last seen.
 *
 * <p>
 * <strong>Nothing is left to the order things happen in.</strong> Played on ten copies of 1.20.1 and later,
 * 26.2 NeoForge opted in no ghost: that mod opts a state in only as it first wraps it, it had met no ghost, and it
 * had built nothing from the band's chunks since they were worn, though it answered every hand-over as taken. Retro
 * and upstream-preview8 keep every wrapper they make the same way ({@code WRAPPER_BY_BLOCK_ID_AND_META}, javap). So
 * the plugin has every ghost state and every wearable state wrapped as each of that mod's levels loads ({@link
 * #levelLoaded}), and a chunk
 * handed over is owed until that mod is seen building from it ({@link #processing}), handed over again until then
 * ({@link #handAgain}). What the harness asks of that mod is asked on a thread of its own ({@link #ask}).
 *
 * <p>
 * <strong>And nothing is forgotten that did not heal (0.9.229).</strong> This edition's client provider
 * hands a blank stand-in for a chunk it has not got ({@code ChunkProviderClient.provideChunk}, javap of 1.7.10's
 * own), and it is refused as no chunk held ({@link #heldChunk}), as the painter's own {@code isChunkLoaded} refuses
 * it, so a square that mod asks of from far away is never forgotten as healed. And a chunk arriving with no record
 * is forgotten as bare only once its statement has had time to follow it ({@link #BARE_AFTER_MS}); each way of
 * forgetting is counted on its own in the harness's line.
 *
 * <p>
 * <strong>And far terrain follows the overlay's switch (0.9.229).</strong>
 * Switched off ({@link #overlayShown}), no square is given a color or remembered as worn, and nothing remembered is
 * forgotten: the server's answer to the hello that says so clears this client's records and sends no more, which is
 * no heal. That mod builds a square's picture once and keeps it, so a switch either way, seen at its next frame,
 * has it build its far terrain again from the data it holds ({@link #followTheSwitch}); and each chunk whose ghosts
 * were lifted is handed to it again (ClientProxy's clear-all). A clear keeps what is remembered only where one is
 * owed to a hello saying off (TrmtNetwork.takeClearOwed), one clear a hello; any other forgets everything ({@link
 * #forgetAll}).
 */
public final class DistantColors {

    private DistantColors() {}

    /** The answer for "leave that mod's own color". */
    public static final int OWN = -1;

    /** The metadata a ghost is drawn at: its stage, every value a block's four bits hold. */
    static final int METAS = 16;

    /**
     * The most squares remembered. Far past any road network a player walks - each is one map entry - and a world
     * that reaches it starts again empty rather than growing without end.
     */
    static final int REMEMBERED_MOST = 1 << 18;

    /**
     * The color each worn square was last given, filed by its chunk and then by its key in the chunk (ErosionKey):
     * the color in the low 32 bits, and in the high 32 the stateKey of the block that mod was handed there ({@link
     * #handedKey}), so a run of another block under the square is never colored for it.
     */
    private static final Map<Long, Map<Integer, Long>> REMEMBERED = new ConcurrentHashMap<Long, Map<Integer, Long>>();

    /** How many squares REMEMBERED holds, across every chunk. */
    private static final AtomicInteger REMEMBERED_COUNT = new AtomicInteger();

    /** The world those colors were given in: a different one forgets them all. */
    private static volatile WeakReference<Object> rememberedIn = new WeakReference<Object>(null);

    /** What the plugin did, for the harness's lines. */
    private static final AtomicInteger WRAPPED = new AtomicInteger();

    private static final AtomicInteger OPTED_IN = new AtomicInteger();

    private static final AtomicInteger FROM_RECORD = new AtomicInteger();

    private static final AtomicInteger FROM_MEMORY = new AtomicInteger();

    private static final AtomicInteger LEFT_OWN = new AtomicInteger();

    private static final AtomicInteger FRAMES = new AtomicInteger();

    private static final AtomicInteger PUSHED = new AtomicInteger();

    private static final AtomicInteger PUT_ON = new AtomicInteger();

    /** Ghosts that mod met as it built, handed back as the block each covers. */
    private static final AtomicInteger COVERED = new AtomicInteger();

    private static final AtomicInteger FORGOTTEN = new AtomicInteger();

    /**
     * What was forgotten, each way on its own : the five ways this client learns of a heal - a square
     * cleared, a chunk stated again without it, a chunk back with no statement at all, everything cleared, a chunk
     * held with no record in the run - and the two that are no heal at all, another world and the most remembered
     * reached.
     */
    private static final AtomicInteger BY_CLEARED = new AtomicInteger();

    private static final AtomicInteger BY_RESTATED = new AtomicInteger();

    private static final AtomicInteger BY_BARE = new AtomicInteger();

    private static final AtomicInteger BY_ALL = new AtomicInteger();

    private static final AtomicInteger BY_HELD = new AtomicInteger();

    private static final AtomicInteger BY_WORLD = new AtomicInteger();

    private static final AtomicInteger BY_MOST = new AtomicInteger();

    /**
     * Every state opted in so far, ghost or wearable, and those that mod had wrapped before the plugin bound, by
     * stateKey.
     */
    private static final Set<Integer> OPTED_STATES = ConcurrentHashMap.newKeySet();

    private static final Set<Integer> WRAPPED_EARLY = ConcurrentHashMap.newKeySet();

    /** Whether the states wrapped early have been said in the log: once a game, with their count (1.0.2). */
    private static volatile boolean earlySaid;

    /** The first reason that mod would not wrap a state, said once in the harness's line. */
    private static final AtomicReference<String> WRAP_REFUSED = new AtomicReference<String>();

    /** The first reason a painted chunk could not be handed over, said once in the harness's line. */
    private static final AtomicReference<String> PUSH_REFUSED = new AtomicReference<String>();

    /** What the harness may ask of Distant Horizons, through the plugin; null until the plugin is registered. */
    private static volatile Plugin plugin;

    /**
     * The plugin's half of the door: what only code that names Distant Horizons can answer. Implemented by the
     * plugin alone, and handed here once it has registered its events.
     */
    public interface Plugin {

        /** The block Distant Horizons holds at a square, as its own serial string, or why it could not say. */
        String heldAt(int x, int y, int z);

        /**
         * Pins its settings for a far photograph - its far distance in chunks, no fog of its own, its finest detail
         * - or puts its own settings back with nought.
         */
        void pinForPhotograph(int chunks);

        /** Hands it a chunk of this client's world to read again; null where it took it, or why it did not. */
        String reread(Object world, Object chunk);

        /**
         * Has it wrap a block state, {Block, Integer metadata}, now, in one of its own levels (as handed to {@link
         * #levelLoaded}), as it would on first meeting that state in a chunk: firing its wrapped event, which is
         * where a ghost is opted in, if it has not wrapped that state before. Null where it wrapped it, or why it
         * did not.
         */
        String wrap(Object state, Object level);

        /**
         * Has it build its far terrain's picture again from the data it holds, asking every opted-in square's color
         * again, as it does when its own color settings change; null where it took it, or why it did not.
         */
        String redraw();
    }

    /** Called by the plugin once its events are bound. */
    public static void registered(Plugin which) {
        plugin = which;
    }

    /** Whether the plugin is registered in this game: Distant Horizons is loaded and its events took. */
    public static boolean pluginRegistered() {
        return plugin != null;
    }

    /**
     * Whether that mod has opted in one of the states this mod asks it to color - a wearable block or a ghost
     * ({@link #optsIn}) - so it asks this mod a worn square's color. Until it has, the plugin remembers nothing and
     * hands no chunk back: a build that lets no mod color far blocks, GT New Horizons' alpha20 among them, draws far
     * terrain in its own colors whatever this mod does. The name is kept from when only ghosts were opted in.
     */
    public static boolean ghostOptedIn() {
        return OPTED_IN.get() > 0;
    }

    // ------------------------------------------------------------------ The overlay's switch (0.9.229)
    // ------------------------------------------------------------------

    /**
     * Whether this client draws worn ground: the mod on, and the overlay shown by the player's own switch or held
     * on by a server's real ruts - the painter's own question before it puts a ghost down. Switched off, far
     * terrain draws no recorded wear, the same as near terrain.
     */
    static boolean overlayShown() {
        return TrmtConfig.enabled && TrmtConfig.overlayVisible();
    }

    /** Whether the overlay was shown at the last frame that mod drew; null before its first. */
    private static volatile Boolean shownAtLastFrame;

    private static final AtomicInteger SWITCHED = new AtomicInteger();

    private static final AtomicInteger REDRAWN = new AtomicInteger();

    private static final AtomicInteger WITHHELD = new AtomicInteger();

    /** The first reason that mod would not build its far terrain again, said once in the harness's line. */
    private static final AtomicReference<String> REDRAW_REFUSED = new AtomicReference<String>();

    /**
     * Called at each frame that mod draws: where the overlay has been switched either way since the last, that mod
     * is asked to build its far terrain again from the data it holds ({@link Plugin#redraw}). It works out a
     * square's color once, as it builds that part of its picture, and keeps it; built again, it asks every opted-in
     * square again, and {@link #colorAt} answers by the switch - its own color switched off, the wear switched on -
     * for terrain it built long before, whose chunks this client will never be sent again. Retro 1.5.0 and
     * upstream-preview8 (javap) keep 3.3.3's {@code DhApiRenderProxy.clearRenderDataCache}, which has every client
     * level's {@code ClientLevelModule.clearRenderCache} clear its block color cache and build its picture again.
     */
    static void followTheSwitch() {
        boolean now = overlayShown();
        Boolean before = shownAtLastFrame;
        shownAtLastFrame = Boolean.valueOf(now);
        if (before == null || before.booleanValue() == now) return;
        SWITCHED.incrementAndGet();
        Plugin asked = plugin;
        if (asked == null) return;
        String refused;
        try {
            refused = asked.redraw();
        } catch (RuntimeException | LinkageError awkward) {
            refused = awkward.toString();
        }
        if (refused == null) {
            REDRAWN.incrementAndGet();
        } else {
            REDRAW_REFUSED.compareAndSet(null, refused);
        }
    }

    // ------------------------------------------------------------------ The ghost opted in whatever the order
    // (the Far cell on ten copies) ------------------------------------------------------------------

    /**
     * Called by the plugin as each of Distant Horizons' levels loads: every state of every one of this mod's ghosts,
     * and every wearable state ({@link #wearable}), is wrapped there and then, while the plugin is bound, so each is
     * opted in by the plugin's own call (see {@link #optInEveryGhost}). Since 1.0.2 the wearable states are what that
     * mod holds at a worn square, so they are the ones whose color question has to be asked; the ghosts stay for far
     * terrain saved before it.
     */
    public static void levelLoaded(Object level) {
        optInEveryGhost(level, ghosts());
        optInEveryOriginal(level, wearable());
    }

    /** Every ghost this mod registered, in registration order. */
    static Block[] ghosts() {
        List<Block> all = ModBlocks.all();
        return all.toArray(new Block[all.size()]);
    }

    /**
     * Every block state a ghost can cover, as {Block, Integer metadata}: each state of a block in the game's registry
     * that the family table in force stages ({@code SurfaceRegistry.isStaged}, the same question the painter asks
     * before it puts a ghost down), this mod's ghosts left out. Read as each level loads, from the table then in
     * force; a state a server's table adds afterwards is opted in as that mod first wraps it ({@link #optsIn}).
     */
    static List<Object[]> wearable() {
        List<Object[]> states = new java.util.ArrayList<Object[]>();
        for (Object candidate : Block.blockRegistry) {
            if (!(candidate instanceof Block) || ModBlocks.isGhost((Block) candidate)) continue;
            Block block = (Block) candidate;
            for (int meta = 0; meta < METAS; meta++) {
                if (SurfaceRegistry.isStaged(block, meta)) states.add(new Object[] { block, Integer.valueOf(meta) });
            }
        }
        return states;
    }

    /** Has that mod wrap each of these states in this level, as {@link #optInEveryGhost} does every ghost's. */
    static void optInEveryOriginal(Object level, List<Object[]> states) {
        Plugin asked = plugin;
        if (asked == null || level == null || states == null) return;
        for (Object[] state : states) {
            if (state != null) wrapOne(asked, state, level);
        }
        sayWrappedEarly();
    }

    /**
     * Has that mod wrap every state of these ghosts in this level, so the event that opts a ghost in fires now,
     * while the plugin is bound, and not whenever that mod first meets a ghost in a chunk - which on 26.2 NeoForge
     * and on 26.1.2 Fabric's first run was never, though the band was worn under it. That mod wraps a state once
     * and keeps it, and its API has no way to wrap one again; ghost states it had wrapped before the plugin bound
     * are counted and said once, with their number, since this edition has some hundreds of ghost states and far
     * terrain then draws those in that mod's own color. A build that fires no wrapped event at all, alpha20, is
     * said the same way.
     */
    static void optInEveryGhost(Object level, Block... ghosts) {
        Plugin asked = plugin;
        if (asked == null || level == null || ghosts == null) return;
        for (Block ghost : ghosts) {
            if (ghost == null) continue;
            for (int meta = 0; meta < METAS; meta++) {
                wrapOne(asked, new Object[] { ghost, Integer.valueOf(meta) }, level);
            }
        }
        sayWrappedEarly();
    }

    /** Has that mod wrap one state; a refusal kept, and a state it wrapped without opting it in counted early. */
    private static void wrapOne(Plugin asked, Object[] state, Object level) {
        String refused;
        try {
            refused = asked.wrap(state, level);
        } catch (RuntimeException | LinkageError awkward) {
            refused = awkward.toString();
        }
        Integer key = stateKey(state);
        if (refused != null) {
            WRAP_REFUSED.compareAndSet(null, refused);
        } else if (key != null && !OPTED_STATES.contains(key)) {
            WRAPPED_EARLY.add(key);
        }
    }

    /** The states wrapped early, said once a game with their count. */
    private static void sayWrappedEarly() {
        if (!WRAPPED_EARLY.isEmpty() && !earlySaid) {
            earlySaid = true;
            Trmt.LOG.warn(
                "Distant Horizons opted in {} of the block states this mod asks it to color and not {} more as the plugin wrapped them: it wrapped those before the plugin bound its events, or it lets no mod color its far terrain (GT New Horizons' alpha20 is such a build). Far terrain draws those in its own color",
                Integer.valueOf(OPTED_STATES.size()),
                Integer.valueOf(WRAPPED_EARLY.size()));
        }
    }

    /**
     * A block state as this class knows it: its block's id and its metadata, packed as the game packs them, or null
     * for anything that is not {Block, Integer}. That mod's wrapper hands back an array of its own, never the one
     * the plugin asked with, so a state is one state however it comes.
     */
    static Integer stateKey(Object state) {
        if (!(state instanceof Object[])) return null;
        Object[] held = (Object[]) state;
        if (held.length < 2 || !(held[0] instanceof Block) || !(held[1] instanceof Integer)) return null;
        return Integer.valueOf((Block.getIdFromBlock((Block) held[0]) << 4) | (((Integer) held[1]).intValue() & 0xF));
    }

    // ------------------------------------------------------------------ What the harness asks, never on the game's
    // own thread ------------------------------------------------------------------

    /** What Distant Horizons holds at a square, as {@link #ask} reads it: null until that mod has answered. */
    public static final class Reading {

        private volatile String answer;

        /** That mod's answer, as {@link #heldAt} words it, or null while it has not given one. */
        public String answer() {
            return answer;
        }
    }

    /**
     * Asks Distant Horizons what it holds at a square on a thread of its own, and returns at once. That mod reads
     * its own data to answer and waits for the read without a bound; asked on the game's own thread, 1.21.1
     * NeoForge's answer never came and the game sat 645 seconds after the far set's band was laid. A reading that
     * never answers leaves a daemon thread waiting, which ends with the game.
     */
    public static Reading ask(final int x, final int y, final int z) {
        final Reading reading = new Reading();
        Thread asker = new Thread(() -> reading.answer = heldAt(x, y, z), "TRMT Distant Horizons reading");
        asker.setDaemon(true);
        asker.start();
        return reading;
    }

    /**
     * What Distant Horizons holds at a square, or a line saying it is not there to ask. It waits on that mod's own
     * read of its data, so the harness asks through {@link #ask}, never on the game's own thread.
     */
    public static String heldAt(int x, int y, int z) {
        Plugin asked = plugin;
        if (asked == null) return "no Distant Horizons plugin registered";
        try {
            return asked.heldAt(x, y, z);
        } catch (RuntimeException | LinkageError awkward) {
            return "Distant Horizons could not say: " + awkward;
        }
    }

    /**
     * Pins Distant Horizons' settings for a far photograph, or puts them back with nought; nothing where it is not
     * loaded.
     */
    public static void pinForPhotograph(int chunks) {
        Plugin asked = plugin;
        if (asked != null) asked.pinForPhotograph(chunks);
    }

    /**
     * Called by the painter after it has painted a chunk of this client's world: where Distant Horizons is loaded,
     * the chunk is handed to it to read again, now that it holds the ghosts (each handed over as the block it
     * covers), and is owed until that mod is seen
     * building from it ({@link #processing}). Nothing at all where it is not.
     */
    public static void painted(Object world, Object chunk, int chunkX, int chunkZ) {
        if (plugin == null || world == null || chunk == null) return;
        handOver(world, chunk);
        OWED.put(Long.valueOf(chunkKey(chunkX, chunkZ)), new Owed(world, chunk, chunkX, chunkZ, clock.getAsLong()));
    }

    /** Hands a chunk to that mod to read again, counted, or its first refusal kept. */
    private static void handOver(Object world, Object chunk) {
        Plugin asked = plugin;
        if (asked == null) return;
        String refused;
        try {
            refused = asked.reread(world, chunk);
        } catch (RuntimeException | LinkageError awkward) {
            refused = awkward.toString();
        }
        if (refused == null) {
            PUSHED.incrementAndGet();
        } else {
            PUSH_REFUSED.compareAndSet(null, refused);
        }
    }

    // ------------------------------------------------------------------ A hand-over that mod never built from,
    // handed over again ------------------------------------------------------------------

    /**
     * How long a chunk handed over may go without that mod building from it before it is handed over again, how
     * often the owed chunks are looked at, and how many times one is handed over again before it is given up. That
     * mod answers every hand-over as taken, and drops one without a word when it already has that chunk waiting in
     * its queue, or is generating it, or has no queue for the level yet (DH 3.3.3's SharedApi.applyChunkUpdate,
     * read): on 26.2 NeoForge it built nothing from the band's chunks after they were worn, and far terrain held
     * plain grass there.
     */
    static final long HAND_AGAIN_AFTER_MS = 3000L;

    static final long HAND_AGAIN_EVERY_MS = 1000L;

    static final int HAND_AGAIN_MOST = 10;

    /** The time, in milliseconds; a test's own clock in a test. */
    static volatile LongSupplier clock = System::currentTimeMillis;

    /** When the owed chunks were last looked at. */
    private static volatile long lastHandAgain;

    /** A chunk handed to that mod and not yet seen built from since, by its chunk key. */
    private static final Map<Long, Owed> OWED = new ConcurrentHashMap<Long, Owed>();

    private static final AtomicInteger HANDED_AGAIN = new AtomicInteger();

    private static final AtomicInteger GIVEN_UP = new AtomicInteger();

    /**
     * One owed chunk: the world and chunk as this client held them, held weakly so a chunk let go is let go here
     * too.
     */
    private static final class Owed {

        final WeakReference<Object> world;

        final WeakReference<Object> chunk;

        final int chunkX;

        final int chunkZ;

        volatile long handedAt;

        volatile int tries;

        Owed(Object world, Object chunk, int chunkX, int chunkZ, long handedAt) {
            this.world = new WeakReference<Object>(world);
            this.chunk = new WeakReference<Object>(chunk);
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.handedAt = handedAt;
        }
    }

    /**
     * Called by the plugin as that mod builds its data from a chunk, on that mod's own threads: whatever chunk of
     * this client's it was handed there is taken, since the plugin hands over the block each ghost covers and
     * remembers every worn square as that mod builds.
     */
    public static void processing(int chunkX, int chunkZ) {
        if (OWED.isEmpty()) return;
        OWED.remove(Long.valueOf(chunkKey(chunkX, chunkZ)));
    }

    /**
     * Every owed chunk handed over long enough ago is handed over again, while this client still holds it, to
     * {@link #HAND_AGAIN_MOST} times; then it is given up and counted.
     */
    static void handAgain(long now) {
        if (plugin == null || OWED.isEmpty()) return;
        for (Iterator<Owed> each = OWED.values()
            .iterator(); each.hasNext();) {
            Owed owed = each.next();
            if (now - owed.handedAt < HAND_AGAIN_AFTER_MS) continue;
            Object world = owed.world.get();
            Object chunk = owed.chunk.get();
            if (!(world instanceof IBlockAccess) || chunk == null
                || !holds((IBlockAccess) world, owed.chunkX, owed.chunkZ)) {
                each.remove();
                continue;
            }
            if (owed.tries >= HAND_AGAIN_MOST) {
                each.remove();
                GIVEN_UP.incrementAndGet();
                continue;
            }
            owed.tries++;
            owed.handedAt = now;
            HANDED_AGAIN.incrementAndGet();
            handOver(world, chunk);
        }
    }

    // ------------------------------------------------------------------ What this client learns of a heal
    // ------------------------------------------------------------------

    /**
     * The server has cleared a square while this client holds its chunk (ClientProxy.handleDelta): its remembered
     * color is dropped, and where it was recorded worn - so its ghost has just been lifted - the chunk is handed to
     * that mod again.
     *
     * @param chunk the chunk as this client holds it, or null where it holds none (then nothing is handed over)
     */
    public static void cleared(Object world, Object chunk, int x, int y, int z, boolean wasRecorded) {
        if (plugin == null) return;
        boolean forgot = forget(chunkKey(x >> 4, z >> 4), ErosionKey.packWorld(x, y, z), BY_CLEARED);
        if (forgot || wasRecorded) painted(world, chunk, x >> 4, z >> 4);
    }

    /**
     * The server has stated a chunk's wear again, whole (ClientProxy.handleChunkErosion): every remembered square
     * it no longer lists is dropped, and where one was dropped, or the last statement listed a square this one does
     * not, the chunk is handed to that mod again.
     *
     * @param chunk    the chunk as this client holds it, or null where its blocks have not arrived (nothing handed
     *                 over)
     * @param previous the chunk's last statement, or null
     */
    public static void restated(Object world, Object chunk, int chunkX, int chunkZ, int[] keys,
        ClientErosionCache.ChunkOverlay previous) {
        if (plugin == null) return;
        Set<Integer> listed = new HashSet<Integer>();
        if (keys != null) {
            for (int key : keys) listed.add(Integer.valueOf(key));
        }
        // A statement came: whether the chunk is bare is answered (see arrivedBare).
        BARE.remove(Long.valueOf(chunkKey(chunkX, chunkZ)));
        boolean changed = forgetAllBut(chunkKey(chunkX, chunkZ), listed, BY_RESTATED) > 0;
        if (!changed && previous != null) {
            for (int i = 0; i < previous.size() && !changed; i++) {
                if (!listed.contains(Integer.valueOf(previous.keyAt(i)))) changed = true;
            }
        }
        if (changed) painted(world, chunk, chunkX, chunkZ);
    }

    /**
     * How long a chunk that arrived with no record waits for its statement before what it remembers is forgotten as
     * healed. The server sends a chunk's wear just after the chunk itself, so this client's chunk load always comes
     * first and finds no record, worn or not. Looked at with the owed chunks, once a second ({@link #drawn}).
     */
    static final long BARE_AFTER_MS = 3000L;

    /** A chunk that arrived with no record and has had no statement since, by its chunk key. */
    private static final Map<Long, Bare> BARE = new ConcurrentHashMap<Long, Bare>();

    /** One such chunk: the world it arrived in, held weakly, and when. */
    private static final class Bare {

        final WeakReference<Object> world;

        final int chunkX;

        final int chunkZ;

        final long arrivedAt;

        Bare(Object world, int chunkX, int chunkZ, long arrivedAt) {
            this.world = new WeakReference<Object>(world);
            this.chunkX = chunkX;
            this.chunkZ = chunkZ;
            this.arrivedAt = arrivedAt;
        }
    }

    /**
     * A chunk has arrived in this client's world with no record held for it (ClientProxy.onChunkLoad). The server
     * sends no statement for a chunk with no wear, so where none follows by {@link #BARE_AFTER_MS}, every square
     * remembered in it healed while it was away: each is dropped then, and where any was, the chunk is handed to
     * that mod again ({@link #settleBare}). A statement that follows decides instead ({@link #restated}).
     *
     * @param chunk unused: this edition's chunk load comes before the chunk's blocks are read
     *              (NetHandlerPlayClient's handleChunkData loads the chunk and then fills it), so the chunk handed over
     *              is the
     *              one this client holds once the wait is over
     */
    public static void arrivedBare(Object world, Object chunk, int chunkX, int chunkZ) {
        // Switched off, the server sends this client no wear at all: a chunk with none says nothing of a heal.
        if (plugin == null || !overlayShown()) return;
        Long key = Long.valueOf(chunkKey(chunkX, chunkZ));
        if (!REMEMBERED.containsKey(key)) return;
        BARE.put(key, new Bare(world, chunkX, chunkZ, clock.getAsLong()));
    }

    /**
     * Every chunk that arrived with no record long enough ago, and has had no statement since: where this client
     * still holds it and still has no record in it, what it remembers there is forgotten as healed and the chunk
     * handed over.
     */
    static void settleBare(long now) {
        if (BARE.isEmpty()) return;
        if (!overlayShown()) {
            // Switched off before its statement came: none will now, and that is no heal (see arrivedBare).
            BARE.clear();
            return;
        }
        for (Iterator<Bare> each = BARE.values()
            .iterator(); each.hasNext();) {
            Bare bare = each.next();
            if (now - bare.arrivedAt < BARE_AFTER_MS) continue;
            each.remove();
            if (ClientErosionCache.get()
                .overlay(bare.chunkX, bare.chunkZ) != null) continue;
            Object world = bare.world.get();
            Object chunk = world instanceof IBlockAccess ? heldChunk((IBlockAccess) world, bare.chunkX, bare.chunkZ)
                : null;
            if (chunk == null) continue;
            if (forgetAllBut(chunkKey(bare.chunkX, bare.chunkZ), null, BY_BARE) > 0) {
                painted(world, chunk, bare.chunkX, bare.chunkZ);
            }
        }
    }

    /**
     * The server has cleared every record (ClientProxy.handleClearAll): nothing remembered stands. Unless the
     * overlay is switched off and the clear is the server's answer to this client's own hello saying so
     * (TrmtNetwork.answerHello), owed to it and taken here (TrmtNetwork.takeClearOwed): that is no heal, and
     * everything remembered is kept for the overlay switched on again. Any other clear, a server unsubscribing this
     * client after its mod or rules changed or refusing it, forgets everything, switched off or not; and one owed
     * is taken whether or not it keeps anything.
     */
    public static void forgetAll() {
        if (TrmtNetwork.takeClearOwed() && !overlayShown()) {
            KEPT_AS_ANSWER.incrementAndGet();
            return;
        }
        forgetAll(BY_ALL);
    }

    /** Clears kept as the answer to this client's own hello saying the overlay is off, for the harness's line. */
    private static final AtomicInteger KEPT_AS_ANSWER = new AtomicInteger();

    /** Everything remembered forgotten, counted the way it went. */
    private static void forgetAll(AtomicInteger why) {
        int had = REMEMBERED_COUNT.getAndSet(0);
        REMEMBERED.clear();
        BARE.clear();
        if (had > 0) {
            FORGOTTEN.addAndGet(had);
            why.addAndGet(had);
        }
    }

    // ------------------------------------------------------------------ What the plugin asks
    // ------------------------------------------------------------------

    /**
     * Whether a block state, {Block, Integer metadata}, is opted in to have its color asked: every state a ghost can
     * cover, which is what that mod holds at a worn square since 1.0.2 ({@link #coveredBy}), and this mod's ghosts,
     * which far terrain saved before it still holds. Every other block keeps that mod's own color and is never asked
     * about. Every state asked about is counted, so the harness can say whether that mod wrapped any state at all.
     */
    public static boolean optsIn(Object state) {
        WRAPPED.incrementAndGet();
        Integer key = stateKey(state);
        if (key == null) return false;
        Block block = (Block) ((Object[]) state)[0];
        if (!ModBlocks.isGhost(block) && !SurfaceRegistry.isStaged(block, key.intValue() & 0xF)) return false;
        OPTED_IN.incrementAndGet();
        OPTED_STATES.add(key);
        return true;
    }

    /** Whether a block state, {Block, Integer metadata}, is one of this mod's ghosts. */
    static boolean isGhostState(Object state) {
        return stateKey(state) != null && ModBlocks.isGhost((Block) ((Object[]) state)[0]);
    }

    /**
     * The block state that mod is handed in place of a ghost it meets as it builds, {Block, Integer
     * metadata}, never a ghost: the block this client's record says the ghost covers, or where it says none (or a
     * ghost, or a block no longer in the game), the plain block of the square's family ({@link #standIn}), its
     * family read from the record and else from the ghost itself. Counted, for the harness's line.
     *
     * @param ghostState the state that mod met, {Block, Integer metadata}: one of this mod's ghosts
     */
    public static Object[] coveredBy(Object ghostState, int x, int y, int z) {
        COVERED.incrementAndGet();
        SurfaceFamily family = recordedFamily(x, y, z);
        if (family == null && stateKey(ghostState) != null) {
            Object held = ((Object[]) ghostState)[0];
            if (held instanceof GhostBlock) family = ((GhostBlock) held).appearance();
        }
        return covered(family, x, y, z);
    }

    /** The covered block at a square, or the family's plain block where it is not known: never a ghost. */
    private static Object[] covered(SurfaceFamily family, int x, int y, int z) {
        int packed = Trmt.proxy.originPackedAt(x, y, z);
        Block origin = packed < 0 ? null : Block.getBlockById(packed >> 4);
        if (origin != null && origin != Blocks.air && !ModBlocks.isGhost(origin)) {
            return new Object[] { origin, Integer.valueOf(packed & 0xF) };
        }
        return new Object[] { standIn(family), Integer.valueOf(0) };
    }

    /**
     * The block that mod is handed for a worn square whose covered block this client does not know: the family's
     * plainest block, the one its demonstration roads are laid in ({@code CommandTrmt.roadBlock}), and earth for a
     * family that is no vanilla block of this game, or none.
     */
    static Block standIn(SurfaceFamily family) {
        Block road = family == null ? null : CommandTrmt.roadBlock(family);
        return road == null ? Blocks.dirt : road;
    }

    /** The family this client's record wears a square as, or null where nothing is recorded. */
    private static SurfaceFamily recordedFamily(int x, int y, int z) {
        short state = Trmt.proxy.erosionStateAt(x, y, z);
        return state == ErosionState.NONE ? null : ErosionState.familyOf(state);
    }

    /** The stateKey of the block that mod was handed at a worn square: {@link #coveredBy}'s answer there. */
    static int handedKey(int x, int y, int z) {
        return stateKey(covered(recordedFamily(x, y, z), x, y, z)).intValue();
    }

    /**
     * Whether a square is worn, for the far terrain to remember its color whatever chunk it was read from: worn in
     * this client's record (and its color remembered), or remembered from one. A square in a chunk this client
     * holds, with no record there, is not worn, and anything remembered of it is forgotten.
     */
    public static boolean wornAt(IBlockAccess world, int x, int y, int z) {
        // Switched off, no square is worn, so nothing is remembered or forgotten.
        if (!overlayShown()) return false;
        forgetIfAnotherWorld(world);
        int given = wornColor(x, y, z);
        if (given != OWN) {
            remember(x, y, z, given, handedKey(x, y, z));
            PUT_ON.incrementAndGet();
            return true;
        }
        if (holds(world, x >> 4, z >> 4)) {
            forget(chunkKey(x >> 4, z >> 4), ErosionKey.packWorld(x, y, z), BY_HELD);
            return false;
        }
        if (remembered(x, y, z) == null) return false;
        PUT_ON.incrementAndGet();
        return true;
    }

    /**
     * This version's build height: the first y above the highest a block can stand at ({@code World.getHeight()}),
     * and so the end of any column read upward.
     */
    static final int COLUMN_TOP = 256;

    /**
     * The color of a run of that mod's data, asked at its foot, as 0xRRGGBB, or {@link #OWN} to leave that mod's
     * own.
     *
     * <p>
     * <strong>Asked at the foot, answered from the top (the Far cell played on 1.12.2).</strong> That mod
     * keeps a column as runs of one block, each a bottom and a height, and asks a run's color at its bottom; the
     * ghost's run at a worn square reaches down through the ground under it, so asked at that y alone the band
     * found no record and was drawn in that mod's own color for the ghost. So the square a run stands for is the
     * nearest at or above its foot that this client's record says is worn, read up the run while this client holds
     * the chunk (to the first air, where the ground ends) and up the column where it does not; and the color
     * remembered for it likewise.
     *
     * <p>
     * <strong>Asked of every wearable block, and answered for the worn square's own run.</strong> Since that
     * mod holds the covered block at a worn square, its color is asked of every far square of every wearable block,
     * nearly all of them never worn: so where this client has no record in the chunk and remembers nothing of it,
     * nothing more is read ({@link #nothingIn}), and the record is read up the column only where there is one. And a
     * run of a wearable block is colored only where the square it stands for was handed to that mod as that same
     * block ({@link #handedKey}): the earth under a worn lawn is its own run, asked at its own foot, and reads the
     * lawn's square above it, which is grass, so it keeps that mod's own color; a run of earth under a worn earth
     * square is that square's. A ghost's run, in far terrain saved before 1.0.2, is colored as before.
     *
     * @param world the world the square is in, as this client holds it, or null where it holds none
     * @param state the block state that mod asks of, {Block, Integer metadata}: an opted-in wearable block or ghost
     */
    public static int colorAt(IBlockAccess world, Object state, int x, int y, int z) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        boolean recorded = Trmt.proxy.wearRecordedIn(chunkX, chunkZ);
        if (!recorded && nothingIn(chunkX, chunkZ)) return OWN;
        // Switched off, that mod's own color, and nothing remembered or forgotten (see followTheSwitch).
        if (!overlayShown()) {
            WITHHELD.incrementAndGet();
            return OWN;
        }
        forgetIfAnotherWorld(world);
        // Null for a ghost, whose run is colored from any worn square in it, as before 1.0.2.
        Integer asked = isGhostState(state) ? null : stateKey(state);
        boolean held = holds(world, chunkX, chunkZ);
        int top = held ? runTop(world, x, y, z) : COLUMN_TOP - 1;
        for (int at = y; recorded && at <= top; at++) {
            int given = wornColor(x, at, z);
            if (given == OWN) continue;
            int handed = handedKey(x, at, z);
            remember(x, at, z, given, handed);
            if (asked != null && asked.intValue() != handed) {
                LEFT_OWN.incrementAndGet();
                return OWN;
            }
            FROM_RECORD.incrementAndGet();
            return given;
        }
        if (held) {
            forgetRun(x, y, top, z, BY_HELD);
            LEFT_OWN.incrementAndGet();
            return OWN;
        }
        Long kept = rememberedInRun(x, y, top, z);
        if (kept != null && (asked == null || asked.intValue() == handedOf(kept))) {
            FROM_MEMORY.incrementAndGet();
            return keptColor(kept);
        }
        LEFT_OWN.incrementAndGet();
        return OWN;
    }

    /**
     * Whether nothing is remembered in a chunk: with no record there either, {@link #colorAt} answers that mod's own
     * color without reading anything more, which is the answer for nearly every far square it is asked of.
     */
    static boolean nothingIn(int chunkX, int chunkZ) {
        return REMEMBERED.isEmpty() || !REMEMBERED.containsKey(Long.valueOf(chunkKey(chunkX, chunkZ)));
    }

    /**
     * The color a map gives the square from this client's record, as 0xRRGGBB, or {@link #OWN} where nothing is
     * recorded: what a run standing for the square is drawn in. Read for the harness, which holds the far
     * photograph to it, and counted nowhere.
     */
    public static int wornColorAt(IBlockAccess world, int x, int y, int z) {
        return wornColor(x, y, z);
    }

    /**
     * The highest y of the ground this client holds that rises unbroken from y: the top of the run asked at its
     * foot.
     */
    private static int runTop(IBlockAccess world, int x, int y, int z) {
        int top = y;
        while (top + 1 < COLUMN_TOP && !world.isAirBlock(x, top + 1, z)) top++;
        return top;
    }

    /**
     * What is remembered for the lowest square of this column from y to top (its color and the block handed there),
     * or null where none is remembered.
     */
    private static Long rememberedInRun(int x, int from, int to, int z) {
        Map<Integer, Long> chunk = REMEMBERED.get(Long.valueOf(chunkKey(x >> 4, z >> 4)));
        if (chunk == null) return null;
        Long found = null;
        int lowest = Integer.MAX_VALUE;
        for (Map.Entry<Integer, Long> each : chunk.entrySet()) {
            int key = each.getKey()
                .intValue();
            int at = ErosionKey.y(key);
            if (!inColumn(key, x, z) || at < from || at > to || at >= lowest) continue;
            lowest = at;
            found = each.getValue();
        }
        return found;
    }

    /** Forgets every square remembered in this column from y to top, counted the way they went; how many were. */
    private static int forgetRun(int x, int from, int to, int z, AtomicInteger why) {
        long chunkKey = chunkKey(x >> 4, z >> 4);
        Map<Integer, Long> chunk = REMEMBERED.get(Long.valueOf(chunkKey));
        if (chunk == null) return 0;
        int forgot = 0;
        for (Integer key : new java.util.ArrayList<Integer>(chunk.keySet())) {
            int at = ErosionKey.y(key.intValue());
            if (inColumn(key.intValue(), x, z) && at >= from && at <= to && forget(chunkKey, key.intValue(), why))
                forgot++;
        }
        return forgot;
    }

    /** Whether a key of a chunk's squares is in the column at x, z. */
    private static boolean inColumn(int key, int x, int z) {
        return ErosionKey.localX(key) == (x & 0xF) && ErosionKey.localZ(key) == (z & 0xF);
    }

    /**
     * The color far terrain draws a square in from this client's record, as 0xRRGGBB, or {@link #OWN} where nothing is
     * recorded there: the finer per-square color a map mod such as JourneyMap is given (1.0.2;
     * JourneyMapColors.farColor), which previously was one darker entry of the map palette for the material the
     * square's
     * stand-in answers (1.12.2's GhostMapColor.worn, carried). Read from this client's record through its proxy, which
     * answers off the main thread as the ghost's own model reads it.
     */
    private static int wornColor(int x, int y, int z) {
        int given = com.trmtgtnh.client.journeymap.JourneyMapColors.farColor(x, y, z);
        return given < 0 ? OWN : given;
    }

    /**
     * Whether this client holds a chunk, so its record there is the whole answer: it holds the chunk's wear, or the
     * chunk's blocks (a chunk with no wear has no record to hold), as {@link #heldChunk} hands them over.
     */
    static boolean holds(IBlockAccess world, int chunkX, int chunkZ) {
        if (ClientErosionCache.get()
            .overlay(chunkX, chunkZ) != null) return true;
        return heldChunk(world, chunkX, chunkZ) != null;
    }

    /**
     * A chunk of this client's world as it holds it, or null where it holds none: never the blank stand-in this
     * edition's client provider gives for a chunk it has not got ({@code ChunkProviderClient.provideChunk}, behind
     * {@code World.getChunkFromChunkCoords}, javap of 1.7.10's own), which is refused as the painter's own {@code
     * isChunkLoaded} refuses it. So whether a chunk is held ({@link #holds}) and the chunk handed over are one
     * answer, and a remembered square asked of from far away is never forgotten as healed.
     */
    public static Object heldChunk(IBlockAccess world, int chunkX, int chunkZ) {
        if (!(world instanceof World)) return null;
        Chunk chunk = ((World) world).getChunkFromChunkCoords(chunkX, chunkZ);
        return chunk == null || chunk.isEmpty() ? null : chunk;
    }

    private static long chunkKey(int chunkX, int chunkZ) {
        return ClientErosionCache.chunkKey(chunkX, chunkZ);
    }

    private static Long remembered(int x, int y, int z) {
        Map<Integer, Long> chunk = REMEMBERED.get(Long.valueOf(chunkKey(x >> 4, z >> 4)));
        return chunk == null ? null : chunk.get(Integer.valueOf(ErosionKey.packWorld(x, y, z)));
    }

    /** What is remembered at a square, packed: the block handed there above, its color below. */
    private static Long packMemory(int color, int handed) {
        return Long.valueOf(((long) handed << 32) | (color & 0xFFFFFFFFL));
    }

    private static int keptColor(Long kept) {
        return (int) kept.longValue();
    }

    private static int handedOf(Long kept) {
        return (int) (kept.longValue() >>> 32);
    }

    private static void remember(int x, int y, int z, int color, int handed) {
        Integer key = Integer.valueOf(ErosionKey.packWorld(x, y, z));
        Long chunkKey = Long.valueOf(chunkKey(x >> 4, z >> 4));
        if (REMEMBERED_COUNT.get() >= REMEMBERED_MOST && remembered(x, y, z) == null) forgetAll(BY_MOST);
        Map<Integer, Long> chunk = REMEMBERED.get(chunkKey);
        if (chunk == null) {
            Map<Integer, Long> made = new ConcurrentHashMap<Integer, Long>();
            Map<Integer, Long> raced = REMEMBERED.putIfAbsent(chunkKey, made);
            chunk = raced == null ? made : raced;
        }
        if (chunk.put(key, packMemory(color, handed)) == null) REMEMBERED_COUNT.incrementAndGet();
    }

    /** Forgets one square, counted the way it went; whether it was remembered. */
    private static boolean forget(long chunkKey, int key, AtomicInteger why) {
        Map<Integer, Long> chunk = REMEMBERED.get(Long.valueOf(chunkKey));
        if (chunk == null || chunk.remove(Integer.valueOf(key)) == null) return false;
        REMEMBERED_COUNT.decrementAndGet();
        FORGOTTEN.incrementAndGet();
        why.incrementAndGet();
        if (chunk.isEmpty()) REMEMBERED.remove(Long.valueOf(chunkKey), chunk);
        return true;
    }

    /** Forgets every square of a chunk but those kept (null keeps none), counted the way they went; how many. */
    private static int forgetAllBut(long chunkKey, Set<Integer> kept, AtomicInteger why) {
        Map<Integer, Long> chunk = REMEMBERED.get(Long.valueOf(chunkKey));
        if (chunk == null) return 0;
        int forgot = 0;
        for (Iterator<Integer> each = chunk.keySet()
            .iterator(); each.hasNext();) {
            Integer key = each.next();
            if (kept != null && kept.contains(key)) continue;
            each.remove();
            forgot++;
        }
        if (forgot > 0) {
            REMEMBERED_COUNT.addAndGet(-forgot);
            FORGOTTEN.addAndGet(forgot);
            why.addAndGet(forgot);
        }
        if (chunk.isEmpty()) REMEMBERED.remove(Long.valueOf(chunkKey), chunk);
        return forgot;
    }

    /** Every remembered color forgotten when the world asked about is not the one they were given in. */
    private static void forgetIfAnotherWorld(IBlockAccess world) {
        if (world == null || rememberedIn.get() == world) return;
        forgetAll(BY_WORLD);
        // Nothing of the last world is left to keep, so a clear owed to a hello there is owed no more.
        TrmtNetwork.owesNoClear();
        rememberedIn = new WeakReference<Object>(world);
    }

    /**
     * Called by the plugin after each frame that mod draws, on the game's own thread: counted, the overlay's switch
     * followed ({@link #followTheSwitch}), and once a second the owed chunks are looked at ({@link #handAgain}) and
     * the chunks that arrived bare ({@link #settleBare}).
     */
    public static void drawn() {
        FRAMES.incrementAndGet();
        followTheSwitch();
        long now = clock.getAsLong();
        if (now - lastHandAgain < HAND_AGAIN_EVERY_MS) return;
        lastHandAgain = now;
        handAgain(now);
        settleBare(now);
    }

    /** Every square forgotten since this game started, every way, for the harness's far verdict. */
    public static int forgotten() {
        return FORGOTTEN.get();
    }

    /** Frames Distant Horizons has drawn since this game started. */
    public static int frames() {
        return FRAMES.get();
    }

    /** The plugin's counts, for one harness line. */
    public static String counts() {
        String refused = PUSH_REFUSED.get();
        return "states wrapped " + WRAPPED.get()
            + " (states opted in "
            + OPTED_IN.get()
            + "), painted chunks handed over "
            + PUSHED.get()
            + (refused == null ? "" : " (first refusal: " + refused + ")")
            + ", worn squares read as it built "
            + PUT_ON.get()
            + ", ghosts handed back as the block they cover "
            + COVERED.get()
            + ", squares colored from a record "
            + FROM_RECORD.get()
            + ", from memory "
            + FROM_MEMORY.get()
            + ", left to its own color "
            + LEFT_OWN.get()
            + ", remembered "
            + REMEMBERED_COUNT.get()
            + ", forgotten as healed "
            + (BY_CLEARED.get() + BY_RESTATED.get() + BY_BARE.get() + BY_ALL.get() + BY_HELD.get())
            + " (cleared "
            + BY_CLEARED.get()
            + ", restated "
            + BY_RESTATED.get()
            + ", arrived bare "
            + BY_BARE.get()
            + ", all cleared "
            + BY_ALL.get()
            + ", held with no record "
            + BY_HELD.get()
            + "), forgotten otherwise "
            + (BY_WORLD.get() + BY_MOST.get())
            + " (another world "
            + BY_WORLD.get()
            + ", past the most "
            + BY_MOST.get()
            + "), handed again "
            + HANDED_AGAIN.get()
            + " (owed "
            + OWED.size()
            + ", given up "
            + GIVEN_UP.get()
            + "), states wrapped before the plugin bound "
            + WRAPPED_EARLY.size()
            + (WRAP_REFUSED.get() == null ? "" : " (first wrap refused: " + WRAP_REFUSED.get() + ")")
            + ", overlay switched "
            + SWITCHED.get()
            + " (far terrain drawn again "
            + REDRAWN.get()
            + (REDRAW_REFUSED.get() == null ? "" : ", first refusal: " + REDRAW_REFUSED.get())
            + "), colors withheld while switched off "
            + WITHHELD.get()
            + ", clears kept as the switch's answer "
            + KEPT_AS_ANSWER.get()
            + " (still owed "
            + TrmtNetwork.clearsOwed()
            + ")";
    }

    /**
     * What the overlay's switch has done, as the harness's line says it, for the far set played switched off and on
     * again (0.9.229): {overlay switched, far terrain drawn again, clears kept as the switch's answer,
     * forgotten as healed}.
     */
    public static int[] switchCounts() {
        return new int[] { SWITCHED.get(), REDRAWN.get(), KEPT_AS_ANSWER.get(),
            BY_CLEARED.get() + BY_RESTATED.get() + BY_BARE.get() + BY_ALL.get() + BY_HELD.get() };
    }

    /**
     * Why no state has been opted in, where none has, from the counts: states that mod had wrapped before the
     * plugin bound its events (or a build that never fires the event); no state wrapped at all, the event never
     * firing; states wrapped and none this mod asks it to color among them, that mod never reading a chunk that
     * holds a wearable block or a ghost. Null where one has been opted in. The name is kept from when only ghosts
     * were opted in.
     */
    public static String whyNoGhost() {
        if (OPTED_IN.get() > 0) return null;
        if (!WRAPPED_EARLY.isEmpty()) {
            return "Distant Horizons wrapped " + WRAPPED_EARLY.size()
                + " of the block states this mod asks it to color before the plugin bound its"
                + " events, and its API cannot wrap a state again (or this build fires no wrapped event at all)";
        }
        if (WRAPPED.get() == 0)
            return "Distant Horizons fired no block-state-wrapped event at all, so the plugin's binding never ran";
        return "Distant Horizons wrapped " + WRAPPED.get()
            + " block state(s) and none this mod asks it to color among them, so it never read a chunk"
            + " holding one";
    }

    /** Colors given from a record or from memory since this game started. */
    public static int colored() {
        return FROM_RECORD.get() + FROM_MEMORY.get();
    }

    /** Everything remembered and counted forgotten, and the plugin let go, for a test. */
    static void reset() {
        REMEMBERED.clear();
        REMEMBERED_COUNT.set(0);
        rememberedIn = new WeakReference<Object>(null);
        WRAPPED.set(0);
        OPTED_IN.set(0);
        FROM_RECORD.set(0);
        FROM_MEMORY.set(0);
        LEFT_OWN.set(0);
        FRAMES.set(0);
        PUSHED.set(0);
        PUT_ON.set(0);
        COVERED.set(0);
        FORGOTTEN.set(0);
        BY_CLEARED.set(0);
        BY_RESTATED.set(0);
        BY_BARE.set(0);
        BY_ALL.set(0);
        BY_HELD.set(0);
        BY_WORLD.set(0);
        BY_MOST.set(0);
        BARE.clear();
        PUSH_REFUSED.set(null);
        OPTED_STATES.clear();
        WRAPPED_EARLY.clear();
        earlySaid = false;
        WRAP_REFUSED.set(null);
        OWED.clear();
        HANDED_AGAIN.set(0);
        GIVEN_UP.set(0);
        shownAtLastFrame = null;
        SWITCHED.set(0);
        REDRAWN.set(0);
        WITHHELD.set(0);
        REDRAW_REFUSED.set(null);
        KEPT_AS_ANSWER.set(0);
        TrmtNetwork.owesNoClear();
        lastHandAgain = 0L;
        clock = System::currentTimeMillis;
        plugin = null;
    }
}
