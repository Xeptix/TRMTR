package com.trmtgtnh.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.EnumMap;
import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.block.BlockGhost;
import com.trmtgtnh.block.ModBlocks;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.erosion.ErosionChain;
import com.trmtgtnh.erosion.ErosionEntry;
import com.trmtgtnh.erosion.ErosionKey;
import com.trmtgtnh.surface.SurfaceFamily;
import com.trmtgtnh.surface.SurfaceRegistry;

/**
 * Paints the overlay into the client's own copy of the world, and takes it back out again.
 *
 * <p>
 * This is the only place a ghost block is ever written, and it only ever writes into
 * {@link ClientLevel}. The server's block array is untouched, which is what makes the whole thing
 * removable, per-client switchable and invisible to a player who does not have the mod.
 *
 * <p>
 * Writes go in with no neighbour notification and no per-block render update; each chunk gets a
 * single range invalidation at the end instead. Flying into a well-travelled area can queue thousands
 * of positions at once, so the queue is drained against a per-tick budget rather than in one go.
 *
 * <p>
 * Smaller than the 1.7.10 edition's, and the reason is worth knowing. There, a painted square's
 * appearance lived in which ghost block was written and what metadata it carried, so this class had to
 * choose both - and choose again every time the record moved, or a plant was set on the square, or a
 * wall built over it. Here the ghost's model reads the square's record at every rebuild, on the
 * mesher's own snapshot of the world, and decides all of that for itself. What is left to the painter
 * is the part only it can do: which squares are ghosts at all, and what each one was covering.
 *
 * <p>
 * What it covered is kept as the block state's id, which is the 1.12.2 form of the {@code id << 4 |
 * meta} the other edition packed, and is what puts the ground back when a ghost is lifted.
 */
public final class OverlayPainter {

    /**
     * The flags every write here uses: no neighbour told, no redraw per block, and - this version's own flag - no
     * neighbour reshaped. Without it a write with no other flag still had every stair, fence, wall and pane beside the
     * square recompute its shape against the ghost, which is no stair, fence or wall, so rails broke and stairs turned
     * their corners away from a worn stair; the 1.7.10 edition's neighbours keep the shape the real block gives them (0.9.222, and ghost-faces).
     */
    private static final int KEEP_NEIGHBOUR_SHAPES = 16;

    private static final OverlayPainter INSTANCE = new OverlayPainter();

    /** How often to look for cached chunks that have come back into overlay range. */
    private static final int RESCAN_INTERVAL_TICKS = 40;

    /** Chunks waiting to be painted or repainted, most recent first. */
    private final Deque<Long> pending = new ArrayDeque<Long>();

    private int rescanCounter;

    private OverlayPainter() {}

    public static OverlayPainter get() {
        return INSTANCE;
    }

    public void queueChunk(int chunkX, int chunkZ) {
        Long key = Long.valueOf(ClientErosionCache.chunkKey(chunkX, chunkZ));
        if (!pending.contains(key)) pending.addLast(key);
    }

    public void clearQueue() {
        pending.clear();
    }

    /** Whether the arrival hooks have been seen to run, said once so their absence can be noticed. */
    private boolean arrivalsSaid;

    /**
     * A chunk, or some of one, has just been written over by the server, so worn ground in it may be gone.
     *
     * <p>
     * A server writes a whole section of a chunk back when enough changes in it at once - an explosion,
     * a machine, an edit tool - and a handful of blocks at a time otherwise. Each writes the server's
     * real blocks over whatever was painted there, and neither says so to anything but the world: no
     * chunk load is announced for a partial resend. The overlay still believed every position it had
     * painted was painted, so a road through a blast stayed plain grass until the chunk unloaded.
     * Queued rather than painted here, so a burst of changes costs one pass.
     */
    public void chunkArrived(int chunkX, int chunkZ) {
        if (!TrmtConfig.enabled || !TrmtConfig.overlayVisible()) return;
        if (ClientErosionCache.get()
            .overlay(chunkX, chunkZ) == null) return;
        sayArrivals();
        queueChunk(chunkX, chunkZ);
    }

    /**
     * One block written over by the server: that position repainted at once if the overlay has anything
     * there, and the ground under it looked at again.
     *
     * <p>
     * The ground below as well, because a block arriving on top of worn ground changes how that ground
     * is drawn without touching it: built on, it flattens or hides; cleared, its dip comes back; a plant
     * set down or taken away holds it flat or lets it drop. Another player placing or breaking that one
     * block reaches this client as a single change at the block itself, and the ground under it was
     * never looked at again - drawn sunk under a new wall, or drawn flat where client and server alike
     * now sink a player.
     */
    public void blockArrived(int x, int y, int z) {
        if (!TrmtConfig.enabled || !TrmtConfig.overlayVisible()) return;
        ClientErosionCache.ChunkOverlay overlay = ClientErosionCache.get()
            .overlay(x >> 4, z >> 4);
        if (overlay == null) return;
        boolean here = overlay.indexOf(ErosionKey.packWorld(x, y, z)) >= 0;
        boolean below = y > com.trmtgtnh.util.Heights.bottom(Minecraft.getInstance().level)
            && overlay.indexOf(ErosionKey.packWorld(x, y - 1, z)) >= 0;
        if (!here && !below) return;
        sayArrivals();
        ClientLevel world = Minecraft.getInstance().level;
        if (here) verifyPosition(world, x, y, z);
        if (below) verifyPosition(world, x, y - 1, z);
    }

    private void sayArrivals() {
        if (arrivalsSaid) return;
        arrivalsSaid = true;
        Trmt.LOG.info("Repainting worn ground the server wrote over; the packet hooks are in place");
    }

    /** Whether an orphaned ghost has been said this session, so a world full of them says it once. */
    private static boolean orphanReported;

    private static void warnOrphan(int x, int y, int z) {
        if (orphanReported) return;
        orphanReported = true;
        Trmt.LOG.warn(
            "A ghost at {},{},{} has no recorded origin. It will draw untinted and cannot be lifted; "
                + "this means an overlay lost a position while its block stayed painted.",
            Integer.valueOf(x),
            Integer.valueOf(y),
            Integer.valueOf(z));
    }

    public int queueDepth() {
        return pending.size();
    }

    /** Drains the queue against this tick's budget. Called from the client tick. */
    public void tick() {
        ClientLevel world = Minecraft.getInstance().level;
        // The records kept for the tick a ghost outlives them, let go a tick on: where the ghost still
        // stands, its square is drawn again from what the cache holds now.
        for (int[] at : ClientErosionCache.get()
            .letGo()) {
            if (world == null) continue;
            BlockPos pos = new BlockPos(at[0], at[1], at[2]);
            if (world.getBlockState(pos)
                .getBlock() instanceof BlockGhost) redraw(at[0], at[1], at[2], at[0], at[1], at[2]);
        }
        if (world == null) {
            pending.clear();
            UnbuiltSections.get()
                .clear();
            return;
        }
        // Before the overlay's own switch: a section owed a mark is owed it whether the overlay is shown or not.
        UnbuiltSections.settleTick();
        if (!TrmtConfig.overlayVisible()) return;

        rescanPeriodically();

        int budget = TrmtConfig.overlayApplyBudget;
        while (budget > 0 && !pending.isEmpty()) {
            long key = pending.pollFirst()
                .longValue();
            int chunkX = (int) (key >> 32);
            int chunkZ = (int) key;
            // What a chunk wrote is what it costs, as in the 1.7.10 edition: a chunk with nothing to write - out of
            // range, not loaded, already painted - costs nothing, so a queue of those never holds back the ones
            // behind it. Until 0.9.222 each cost at least one. The queue only shrinks, so this ends.
            budget -= paintChunk(world, chunkX, chunkZ);
        }
        reportDeclined();
    }

    /**
     * Picks up chunks that were cached while out of overlay range and have since come back into it.
     *
     * <p>
     * Overlay range is usually shorter than render distance, so a chunk can sit loaded and cached but
     * unpainted for as long as the player stays away from it. Nothing else would ever queue it again:
     * the chunk never unloads, and the server has no new packet to send. A slow rescan closes that hole
     * without watching player movement.
     */
    private void rescanPeriodically() {
        if (++rescanCounter < RESCAN_INTERVAL_TICKS) return;
        rescanCounter = 0;
        ClientLevel world = Minecraft.getInstance().level;
        for (ClientErosionCache.ChunkOverlay overlay : ClientErosionCache.get()
            .overlays()) {
            if (withinRange(overlay.chunkX, overlay.chunkZ) && needsPainting(world, overlay)) {
                queueChunk(overlay.chunkX, overlay.chunkZ);
            }
        }
    }

    /**
     * True when any position in this overlay is not painted, whatever the overlay remembers.
     *
     * <p>
     * Two ways, and the second is the one this edition has to watch for itself. A position may never
     * have been painted - out of range, or covered - and the overlay says so. Or it was painted and the
     * server has since written its own block over the ghost: it does that whenever a dig is started or
     * given up, and to the block clicked whenever something is placed against it, which reads as a path
     * healing the instant somebody swings at it. Both editions hear those writes arrive through three
     * hooks on the client's packet handler and repaint at once - see {@code MixinBlockArrivals}, which
     * this edition gained after the rescan did.
     *
     * <p>
     * The looking stays, because the hooks are not the whole of it and are not required to load: a
     * chunk cached while out of overlay range and since come back into it is announced by no packet at
     * all, and a pack whose renderer has moved those methods gets the rescan rather than a game that
     * refuses to start. What the hooks buy is the two seconds.
     */
    private static boolean needsPainting(ClientLevel world, ClientErosionCache.ChunkOverlay overlay) {
        for (int i = 0; i < overlay.size(); i++) {
            if (overlay.originAtIndex(i) < 0) return true;
            if (world == null) continue;
            int key = overlay.keyAt(i);
            BlockPos pos = new BlockPos(
                (overlay.chunkX << 4) + ErosionKey.localX(key),
                ErosionKey.y(key),
                (overlay.chunkZ << 4) + ErosionKey.localZ(key));
            if (!(world.getBlockState(pos)
                .getBlock() instanceof BlockGhost)) return true;
        }
        return false;
    }

    // ------------------------------------------------------------------
    // Painting
    // ------------------------------------------------------------------

    /** Paints one chunk. Returns how many positions were touched, for the tick budget. */
    public int paintChunk(ClientLevel world, int chunkX, int chunkZ) {
        ClientErosionCache.ChunkOverlay overlay = ClientErosionCache.get()
            .overlay(chunkX, chunkZ);
        if (overlay == null || overlay.isEmpty()) return 0;
        // The chunk has not arrived yet; it will be queued again when it does.
        if (!isChunkLoaded(world, chunkX, chunkZ)) return 0;
        if (!withinRange(chunkX, chunkZ)) return 0;

        int[] origins = overlay.originsCopy();
        int touched = 0;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;

        for (int i = 0; i < overlay.size(); i++) {
            int key = overlay.keyAt(i);
            short record = overlay.stateAtIndex(i);
            SurfaceFamily appearance = ErosionEntry.familyOf(record);
            if (appearance == null || ErosionEntry.stageOf(record) < 0) continue;

            int x = (chunkX << 4) + ErosionKey.localX(key);
            int z = (chunkZ << 4) + ErosionKey.localZ(key);
            int y = ErosionKey.y(key);

            if (paint(world, x, y, z, appearance, origins, i)) {
                touched++;
                if (y < minY) minY = y;
                if (y > maxY) maxY = y;
            }
        }

        ClientErosionCache.get()
            .put(chunkX, chunkZ, overlay.copyWithOrigins(origins));

        // Told outside any "did anything change" test, deliberately. A position can move along its
        // chain and want the very same ghost at the very same record, so nothing is touched and the
        // color a map works out from it still moves - which is exactly the sub-step this exists to
        // show. See XaeroMinimap for why a map needs telling at all.
        com.trmtgtnh.client.xaero.XaeroMinimap.chunkChangedAt(world, chunkX, chunkZ);

        if (touched > 0) {
            // The server's light for this column may still be queued behind the paint, and it lights the
            // real blocks - see ClientOverlay.relightPainted. Before the redraw, so the mesh is built
            // against the light the squares end up with.
            ClientOverlay.relightPainted(chunkX, chunkZ);
            redraw((chunkX << 4), minY, (chunkZ << 4), (chunkX << 4) + 15, maxY, (chunkZ << 4) + 15);
            // Distant Horizons read this chunk as it arrived, before it was painted: handed to it again now it holds
            // the ghosts, where it is loaded, and nothing at all where it is not (DistantColors).
            if (DistantColors.pluginRegistered()) DistantColors.painted(world, world.getChunk(chunkX, chunkZ), chunkX, chunkZ);
        }
        return touched;
    }

    /**
     * Repaints one position if the overlay says it should be worn and it currently is not.
     *
     * <p>
     * The server resyncs blocks to the client more often than you would think: starting or cancelling
     * a dig sends the dug block back, and placing a block sends back both the block clicked and the one
     * it was placed against. Each of those overwrites a ghost with the plain block the server believes
     * is there, which reads in game as a path healing the instant you swing at it.
     */
    public boolean verifyPosition(ClientLevel world, int x, int y, int z) {
        if (world == null || !TrmtConfig.overlayVisible()) return false;
        if (!com.trmtgtnh.util.Heights.holds(world, y)) return false;
        // A ghost already standing here needs no second look unless something has since covered it;
        // what it draws, it works out for itself.
        if (world.getBlockState(new BlockPos(x, y, z))
            .getBlock() instanceof BlockGhost && !covered(world, x, y, z)) return false;

        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        ClientErosionCache.ChunkOverlay overlay = ClientErosionCache.get()
            .overlay(chunkX, chunkZ);
        if (overlay == null) return false;

        int index = overlay.indexOf(ErosionKey.packWorld(x, y, z));
        if (index < 0) return false;

        short record = overlay.stateAtIndex(index);
        SurfaceFamily appearance = ErosionEntry.familyOf(record);
        if (appearance == null || ErosionEntry.stageOf(record) < 0) return false;

        int[] origins = overlay.originsCopy();
        boolean painted = paint(world, x, y, z, appearance, origins, index);
        // Kept even when nothing was drawn, if what is remembered about the position moved: a ghost the
        // server wrote over that cannot be drawn again is forgotten as painted, and a copy thrown away
        // here would leave it remembered as painted and never tried again.
        if (!painted && origins[index] == overlay.originAtIndex(index)) return false;

        ClientErosionCache.get()
            .put(chunkX, chunkZ, overlay.copyWithOrigins(origins));
        if (!painted) return false;
        // Asked again now the origin is filed: the write's own check asked a ghost with no block behind it.
        ClientOverlay.relightIfOwnWay(x, y, z);
        redraw(x, y, z, x, y, z);
        com.trmtgtnh.client.xaero.XaeroMinimap.chunkChanged(world, x, z);
        return true;
    }

    /** Paints one position. Returns true when the world actually changed. */
    private boolean paint(ClientLevel world, int x, int y, int z, SurfaceFamily appearance, int[] origins, int index) {
        BlockPos pos = new BlockPos(x, y, z);
        BlockState current = world.getBlockState(pos);
        boolean hidden = covered(world, x, y, z);
        // Built on, but the wear still shown: the ground keeps the texture of the wear it has and
        // simply fills its own cube again - which the ghost's model does for itself when it sees the
        // block above. What a block on top actually spoils is the dip, not the path.
        boolean flatten = hidden && TrmtConfig.flattenWearUnderBlocks;

        if (current.getBlock() instanceof BlockGhost) {
            // Something has been built on it since it was painted and the setting says to hide wear
            // under blocks. Put the block back and forget only that it was drawn - the wear itself
            // belongs to the server and is untouched, so lifting the cover off brings the same path back.
            if (hidden && !flatten) return unpaint(world, pos, origins, index);
            // A ghost with no recorded origin cannot be tinted, put back or picked - every one of those keys off this
            // value. It should be unreachable, so rather than guess at what it covers, say so once and carry on
            // drawing what is there, as the 1.7.10 edition does (0.9.222).
            if (origins[index] < 0) warnOrphan(x, y, z);
            // Already painted. Everything about how it looks is the model's to decide.
            return false;
        }

        // No ghost stands here, whatever was remembered: the server has written its own block over one
        // painted earlier, or none was ever painted. Forgotten as painted before anything below can
        // decline to paint it, or a declined position kept its old mark and the rescan, which looks for
        // unpainted positions, never tried it again.
        origins[index] = -1;

        // Nothing is drawn under a block, and nothing is remembered about not drawing it: the position
        // keeps its unpainted marker, so the periodic rescan picks it up the moment the cover comes off.
        if (hidden && !flatten) return false;

        SurfaceFamily family = SurfaceRegistry.familyOf(current);
        if (family == null || !family.staged) {
            // Whatever the server thinks, this client is looking at something that cannot carry a
            // path. Leave it alone; the server drops the entry on its next sweep.
            return false;
        }
        if (!ErosionChain.canEverShow(family, appearance)) {
            // The block here is erodable but not into this appearance - someone has replaced the grass
            // with sand since the server last looked. Painting it would show sand wearing like turf.
            return false;
        }
        // A stair is the one shape this ghost cannot stand in for: it is three boxes, cut four ways and
        // joined at corners, and the other edition draws one by extending vanilla's own stair block. Every
        // other shape is a box, and the ghost takes the outline of whatever it covers - so a slab stays a
        // slab and a path stays a pixel short of its cell.
        // And pictures only for a family that has any: one that is not staged is never worn, and has none.
        if (!appearance.staged) return decline(appearance);

        BlockGhost ghost = ModBlocks.ghost();
        if (ghost == null) return false;

        origins[index] = Block.getId(current);
        // Carrying whatever this square should glow, because the light engine at this version asks a
        // state rather than a position - see BlockGhost.LIGHT.
        world.setBlock(pos, BlockGhost.litState(ghost, world, x, y, z, current), KEEP_NEIGHBOUR_SHAPES);
        return true;
    }

    /**
     * A painted square's glow has changed, so the ghost standing there is painted again.
     *
     * <p>
     * <strong>Needed because the light is in the state now.</strong> Both older editions answer the
     * light engine per position, so a glow that arrives is picked up by the next query with nothing
     * to do; here the state the painter chose is what the engine reads, and a state chosen before
     * the glow arrived says nought. So the arrival puts the square back with the new level, and the
     * engine is told after that rather than before - the other order relights against the old state.
     *
     * <p>
     * Only over a ghost: a position this mod has not painted is not this mod's to touch, and the
     * light that arrived for it belongs to a square whose ghost has since been put back.
     */
    public boolean relight(int x, int y, int z) {
        ClientLevel world = Minecraft.getInstance().level;
        if (world == null) return false;
        BlockGhost ghost = ModBlocks.ghost();
        if (ghost == null) return false;
        BlockPos pos = new BlockPos(x, y, z);
        BlockState standing = world.getBlockState(pos);
        if (!(standing.getBlock() instanceof BlockGhost)) return false;

        int origin = ClientErosionCache.get()
            .originAt(x, y, z);
        BlockState covered = origin < 0 ? null : Block.stateById(origin);
        BlockState want = BlockGhost.litState(ghost, world, x, y, z, covered);
        if (want.equals(standing)) return false;
        world.setBlock(pos, want, KEEP_NEIGHBOUR_SHAPES);
        return true;
    }

    /**
     * Whether something is standing on this position, hiding the face the wear is drawn on.
     *
     * <p>
     * Opaque cubes only. A slab or a fence leaves the ground around it in plain view, and a path that
     * vanished under a fence post would be a stranger sight than one that did not. A sunken ghost is
     * not an opaque cube either, so worn ground under worn ground still shows the dip it has been given.
     * Asked through {@link com.trmtgtnh.util.Worlds#isOpaque}: until 0.9.220 this asked canOcclude, which a snow
     * layer, a carpet, a slab and a fence all answer yes to, so worn ground under any of them was left undrawn.
     */
    static boolean covered(net.minecraft.world.level.BlockGetter world, int x, int y, int z) {
        if (!TrmtConfig.hideWearUnderBlocks || y >= com.trmtgtnh.util.Heights.top(world)) return false;
        // Which blocks cover is GroundCover.roofedAt, the one rule collision asks as well (0.9.229); a full drift's
        // shelter is the picture's own question.
        return com.trmtgtnh.erosion.GroundCover.roofedAt(world, x, y, z)
            || com.trmtgtnh.erosion.SnowCover.isSnowLayer(world.getBlockState(new BlockPos(x, y + 1, z)))
                && com.trmtgtnh.util.Worlds.isOpaque(world, x, y + 1, z);
    }

    /** Puts one painted position back to what it was covering, and marks it undrawn. */
    private static boolean unpaint(ClientLevel world, BlockPos pos, int[] origins, int index) {
        int packedOrigin = origins[index];
        if (packedOrigin < 0) return false;
        world.setBlock(pos, Block.stateById(packedOrigin), KEEP_NEIGHBOUR_SHAPES);
        origins[index] = -1;
        return true;
    }

    // ------------------------------------------------------------------
    // What was not painted, and why
    // ------------------------------------------------------------------

    /**
     * Squares left undrawn because this build has no picture or no shape for them, by appearance.
     *
     * <p>
     * Counted and said, rather than skipped quietly. The other edition twice shipped a feature that
     * never ran and said so only on a debug line nobody read, and the lesson taken from that is that
     * a thing deliberately not done should be visible as not done. So a world with stone roads in it
     * says that its stone roads are waiting for their pictures.
     */
    private final Map<SurfaceFamily, Integer> declined = new EnumMap<SurfaceFamily, Integer>(SurfaceFamily.class);

    private boolean declinedSaid;

    private boolean decline(SurfaceFamily appearance) {
        Integer held = declined.get(appearance);
        declined.put(appearance, Integer.valueOf(held == null ? 1 : held.intValue() + 1));
        return false;
    }

    private void reportDeclined() {
        if (declinedSaid || declined.isEmpty()) return;
        declinedSaid = true;
        // "First pass", said outright: the rescan tries the same squares again every two seconds, so a
        // running total would grow for as long as the game was open and mean nothing.
        Trmt.LOG.info(
            "Some worn ground is not drawn in this build, because its pictures or its shape are still to come (squares, first pass): {}",
            com.trmtgtnh.util.LogSample.of(declined));
    }

    // ------------------------------------------------------------------
    // Removing
    // ------------------------------------------------------------------

    /** Puts every painted position in a chunk back to what it was covering. */
    public void restoreChunk(ClientLevel world, int chunkX, int chunkZ) {
        ClientErosionCache.ChunkOverlay overlay = ClientErosionCache.get()
            .overlay(chunkX, chunkZ);
        if (overlay == null || overlay.isEmpty()) return;
        if (!isChunkLoaded(world, chunkX, chunkZ)) return;

        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        boolean changed = false;

        for (int i = 0; i < overlay.size(); i++) {
            int packedOrigin = overlay.originAtIndex(i);
            if (packedOrigin < 0) continue;

            int key = overlay.keyAt(i);
            int x = (chunkX << 4) + ErosionKey.localX(key);
            int z = (chunkZ << 4) + ErosionKey.localZ(key);
            int y = ErosionKey.y(key);
            BlockPos pos = new BlockPos(x, y, z);

            if (!(world.getBlockState(pos)
                .getBlock() instanceof BlockGhost)) continue;

            world.setBlock(pos, Block.stateById(packedOrigin), KEEP_NEIGHBOUR_SHAPES);
            changed = true;
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
        }

        ClientErosionCache.get()
            .put(chunkX, chunkZ, overlay.withoutOrigins());

        // A lifted path leaves a dark tile behind on a map that keeps what it drew, so the same
        // telling is owed on the way out as on the way in.
        com.trmtgtnh.client.xaero.XaeroMinimap.chunkChangedAt(world, chunkX, chunkZ);

        if (changed) {
            redraw((chunkX << 4), minY, (chunkZ << 4), (chunkX << 4) + 15, maxY, (chunkZ << 4) + 15);
        }
    }

    /**
     * Lifts the ghosts a full chunk packet has stopped listing.
     *
     * <p>
     * A full chunk packet is a complete statement about that chunk, not an addition to what the client
     * already had, and this is the step that makes it one. Anything the server no longer lists has been
     * healed away, and its block has to be put back <em>before</em> the overlay is replaced - because
     * the overlay is the only record of what the ghost was covering, and the replacement drops that
     * record along with the position.
     */
    public void restoreVanished(ClientLevel world, ClientErosionCache.ChunkOverlay previous, int[] keptKeys) {
        if (world == null || previous == null || previous.isEmpty()) return;
        java.util.Set<Integer> kept = new java.util.HashSet<Integer>();
        if (keptKeys != null) {
            for (int key : keptKeys) kept.add(Integer.valueOf(key));
        }
        for (int i = 0; i < previous.size(); i++) {
            int key = previous.keyAt(i);
            if (kept.contains(Integer.valueOf(key))) continue;
            restoreSingle(
                world,
                previous.chunkX,
                previous.chunkZ,
                key,
                previous.originAtIndex(i),
                previous.stateAtIndex(i));
        }
    }

    /** Puts one position back, if a ghost of ours is still standing there. */
    public void restoreSingle(ClientLevel world, int chunkX, int chunkZ, int key, int packedOrigin) {
        restoreSingle(world, chunkX, chunkZ, key, packedOrigin, com.trmtgtnh.erosion.ErosionState.NONE);
    }

    /**
     * Puts one position back, if a ghost of ours is still standing there, and keeps the record it leaves for the
     * tick the ghost outlives it: where it cannot be put back yet, having no block recorded under it, and for
     * a mesher thread whose view of the world was taken while it stood. See ClientErosionCache.keep.
     */
    public void restoreSingle(ClientLevel world, int chunkX, int chunkZ, int key, int packedOrigin, short leaving) {
        if (world == null) return;
        BlockPos pos = new BlockPos(
            (chunkX << 4) + ErosionKey.localX(key),
            ErosionKey.y(key),
            (chunkZ << 4) + ErosionKey.localZ(key));
        if (!(world.getBlockState(pos)
            .getBlock() instanceof BlockGhost)) return;
        ClientErosionCache.get()
            .keep(pos.getX(), pos.getY(), pos.getZ(), leaving);
        if (packedOrigin < 0) return;
        world.setBlock(pos, Block.stateById(packedOrigin), KEEP_NEIGHBOUR_SHAPES);
        redraw(pos.getX(), pos.getY(), pos.getZ(), pos.getX(), pos.getY(), pos.getZ());
    }

    /** Puts everything back, for the client toggle and for leaving a world. */
    public void restoreAll() {
        ClientLevel world = Minecraft.getInstance().level;
        pending.clear();
        if (world == null) return;
        for (ClientErosionCache.ChunkOverlay overlay : ClientErosionCache.get()
            .overlays()) {
            try {
                restoreChunk(world, overlay.chunkX, overlay.chunkZ);
            } catch (RuntimeException failure) {
                Trmt.LOG.warn(
                    "Failed to restore overlay in chunk {},{}",
                    Integer.valueOf(overlay.chunkX),
                    Integer.valueOf(overlay.chunkZ),
                    failure);
            }
        }
    }

    /** Repaints everything, for switching the overlay back on. */
    public void repaintAll() {
        pending.clear();
        for (ClientErosionCache.ChunkOverlay overlay : ClientErosionCache.get()
            .overlays()) {
            queueChunk(overlay.chunkX, overlay.chunkZ);
        }
    }

    // ------------------------------------------------------------------

    /**
     * Whether this chunk is one the client has.
     *
     * <p>
     * The other editions' question: the chunk provider is asked for the chunk, and the empty stand-in it gives for
     * one it has not got means "not really". Here that is {@link DistantColors#heldChunk}, the one answer every part
     * of this mod asks: the client's chunk cache asked not to load. Never the level's {@code hasChunk}, which answers
     * true for every chunk, held or not ({@code ClientLevel.hasChunk} is {@code iconst_1, ireturn} in 1.16.5 and in
     * every edition from 1.20.1 to 26.3, javap): until 0.9.229 a chunk whose record arrived before its blocks was
     * walked square by square against that stand-in, painting nothing, and one the client no longer held was "lifted"
     * the same way, forgetting what its ghosts had covered.
     */
    private static boolean isChunkLoaded(ClientLevel world, int chunkX, int chunkZ) {
        return DistantColors.heldChunk(world, chunkX, chunkZ) != null;
    }

    /**
     * Asks the renderer to build the chunks holding this box again.
     *
     * <p>
     * The other editions say this to the world, which has no such method here - a level knows what
     * blocks it holds and nothing about who is drawing them. The renderer does, and it is reached
     * through the client, which is also why this is the one place in the class that needs the client
     * for something other than the level.
     *
     * <p>
     * A box rather than a block at a time, for the same reason as there: a chunk's worth of painted
     * squares should cost one rebuild and not a thousand.
     *
     * <p>
     * <strong>Widened by a block on every side here, not left to the renderer (0.9.229).</strong> Vanilla's
     * {@code setBlocksDirty} marks the sections from one block outside the box to one block outside it, so a
     * neighbour's face beside a painted square is built again with it. Sodium overwrites that method and shifts the
     * box's own corners to sections, with no block either side (its LevelExtractorMixin hands the box unchanged to
     * {@code SodiumWorldRenderer.scheduleRebuildForBlockArea}, which is {@code >> 4} on each corner - read from
     * sodium-fabric 0.9.2+mc26.2). A chunk's box then rebuilds that chunk alone, and the block across the chunk's
     * edge keeps the mesh it was given while the painted square was still a whole cube: its face toward the square
     * culled, a hole to the sky where the rut is sunk below it. Whether that neighbour happened to be rebuilt after
     * the paint for some other reason decided whether the hole showed, which is why it came and went between runs
     * (the turf rows' east ends, which stand at a chunk's edge). Widening it here gives Sodium the sections it left
     * out; under vanilla a chunk's box reaches the same sections as before, and one square's at most one more.
     * Sodium also drops a mark on a section it has not built yet, so those sections
     * are marked again once it has ({@link UnbuiltSections}, found on 26.3 after the widening).
     */
    static void redraw(int x0, int y0, int z0, int x1, int y1, int z1) {
        Minecraft client = Minecraft.getInstance();
        // 26.2 split the level renderer: what is dirty is now kept by LevelExtractor, whose setBlocksDirty has
        // 26.1.2's LevelRenderer body unchanged (client/renderer/extract/LevelExtractor.java in 26.2's jar).
        if (client.levelExtractor == null) return;
        // Marked, and remembered where Sodium had not built a section yet, which drops the mark (see UnbuiltSections).
        int[] box = widened(x0, y0, z0, x1, y1, z1);
        client.levelExtractor.setBlocksDirty(box[0], box[1], box[2], box[3], box[4], box[5]);
        UnbuiltSections.noteRedraw(box[0], box[1], box[2], box[3], box[4], box[5]);
    }

    /** The box a redraw marks: the one asked for and a block beyond it on every side, as vanilla marks it. */
    static int[] widened(int x0, int y0, int z0, int x1, int y1, int z1) {
        return new int[] { x0 - 1, y0 - 1, z0 - 1, x1 + 1, y1 + 1, z1 + 1 };
    }

    private static boolean withinRange(int chunkX, int chunkZ) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return false;
        int playerX = ((int) Math.floor(mc.player.getX())) >> 4;
        int playerZ = ((int) Math.floor(mc.player.getZ())) >> 4;
        int range = TrmtConfig.overlayDistanceChunks;
        return Math.abs(playerX - chunkX) <= range && Math.abs(playerZ - chunkZ) <= range;
    }
}
