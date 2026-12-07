package com.trmtgtnh.client;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The overlay's own traffic: what arrives from the server, and what a ghost asks back.
 *
 * <p>
 * Every packet that carries wear ends here, and so does every question the ghost's model asks about
 * the square it is drawing. Keeping both in one class is deliberate - what arrives and what is asked
 * are two views of the same cache, and a change to one is almost always a change to the other.
 *
 * <p>
 * Carried from the 1.12.2 edition's client proxy, which has no counterpart here.
 */
public final class ClientOverlay {

    private static final ClientOverlay INSTANCE = new ClientOverlay();

    private ClientOverlay() {}

    public static ClientOverlay get() {
        return INSTANCE;
    }

    public void handleChunkErosion(int chunkX, int chunkZ, int[] keys, short[] states) {
        ClientErosionCache cache = ClientErosionCache.get();
        ClientErosionCache.ChunkOverlay previous = cache.overlay(chunkX, chunkZ);
        // Before the overlay is replaced, because it is the only record of what each ghost was
        // covering. See OverlayPainter.restoreVanished.
        OverlayPainter.get()
            .restoreVanished(Minecraft.getInstance().level, previous, keys);
        cache.put(chunkX, chunkZ, ClientErosionCache.build(chunkX, chunkZ, keys, states, previous));
        // Distant Horizons' far terrain told of every square this statement no longer lists, healed while away or just
        // lifted above, so it stops drawing them worn (DistantColors). Nothing where it is not loaded.
        if (DistantColors.pluginRegistered()) {
            net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
            DistantColors.restated(level, heldChunk(level, chunkX, chunkZ), chunkX, chunkZ, keys, previous);
        }
        // Any square already painted whose record has just crossed into or out of sunk. See relightIfMoved.
        if (keys != null && states != null) {
            for (int i = 0; i < keys.length && i < states.length; i++) {
                short before = previous == null ? com.trmtgtnh.erosion.ErosionState.NONE : previous.stateAt(keys[i]);
                relightIfMoved(
                    before,
                    states[i],
                    (chunkX << 4) + com.trmtgtnh.erosion.ErosionKey.localX(keys[i]),
                    com.trmtgtnh.erosion.ErosionKey.y(keys[i]),
                    (chunkZ << 4) + com.trmtgtnh.erosion.ErosionKey.localZ(keys[i]));
            }
        }
        OverlayPainter.get()
            .queueChunk(chunkX, chunkZ);
        redrawColumn(chunkX, chunkZ, keys);
    }

    /**
     * Re-lights a painted square whose record has just crossed into or out of sunk.
     *
     * <p>
     * A ghost stops all light until its ground sinks and none once it has ({@code
     * BlockGhost.getLightBlock}), and that answer is read from the record rather than from the block.
     * The 1.7.10 edition gets the re-light for nothing: sinking swaps a ghost for its separate sunken
     * variant, and a block that changes is always re-lit. One ghost standing in for both never changes
     * block when it sinks, so the change has to be told - or the cell keeps the darkness it had while it
     * was a whole block. Vanilla's renderer never reads that cell for a sunken top; the Sodium family
     * does, and the demonstration yard showed darker shading at greater wear depths under Rubidium.
     *
     * <p>
     * Only a square already painted is told. One about to be painted is re-lit by the paint itself,
     * because its answer differs from the block it replaces, and a chunk arriving whole would otherwise
     * re-light every square in it for nothing.
     */
    private static void relightIfMoved(short before, short after, int x, int y, int z) {
        if (!lightAnswerMoved(before, after)) return;
        net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        BlockPos pos = new BlockPos(x, y, z);
        if (!(level.getBlockState(pos)
            .getBlock() instanceof com.trmtgtnh.block.BlockGhost)) return;
        // Told to the light engine rather than to the world: this version keeps lighting in an engine of
        // its own, and the engine marks the sections it relights for rebuilding itself.
        tellLight(level, pos);
    }

    /**
     * Tells this client's light that a painted square answers it differently now: its column first, then the engine.
     *
     * <p>
     * <strong>The column too, from 0.9.225.</strong> From 1.18 each chunk keeps, column by column, the height the sky
     * falls straight down to ({@code ChunkSkyLightSources}), and the engine lights a cell at or above it at full sky
     * and every other cell from its neighbours, a level less. A block that is set tells its column; a ghost already
     * standing whose answer moves - a square sinking under somebody's feet, its record arriving after its paint - is
     * not set again, and the engine alone re-lit the cell against the column as it was: the 1.20.1 yard measurement found
     * worn squares and stairs a level darker than the air above them.
     */
    static void tellLight(net.minecraft.client.multiplayer.ClientLevel level, BlockPos pos) {
        net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource()
            .getChunk(pos.getX() >> 4, pos.getZ() >> 4, false);
        if (chunk != null && !(chunk instanceof net.minecraft.world.level.chunk.EmptyLevelChunk)) {
            tellColumn(chunk, pos.getX() & 15, pos.getY(), pos.getZ() & 15);
        }
        level.getLightEngine()
            .checkBlock(pos);
    }

    /**
     * Tells a chunk's sky column that the cell at x, y, z (x and z within the chunk) answers the light differently.
     *
     * <p>
     * A chunk the client holds can have no column (GitHub issue #4, 1.0.2: 26.3 Fabric with ScalableLux, whose light
     * engine leaves a client chunk's {@code ChunkSkyLightSources} unmade), and asking it crashed the game. Such a
     * chunk is skipped: the light engine is still told, and a column made later is built from the chunk's blocks
     * as they are.
     */
    static void tellColumn(net.minecraft.world.level.chunk.LevelChunk chunk, int x, int y, int z) {
        net.minecraft.world.level.lighting.ChunkSkyLightSources sources = chunk.getSkyLightSources();
        if (sources != null) {
            sources.update(chunk, x, y, z);
        }
    }

    /** Whether a record moving from one state to the other changes the square's answer to the light engine. */
    static boolean lightAnswerMoved(short before, short after) {
        return (com.trmtgtnh.erosion.ErosionState.sinkOf(before) > 0)
            != (com.trmtgtnh.erosion.ErosionState.sinkOf(after) > 0);
    }

    /**
     * The server's own light for one chunk column has just been queued over this client's, and it is
     * wrong at every painted square that answers the light engine differently from a whole block.
     *
     * <p>
     * The server lights the real block standing there, which stops all light and glows with none. A
     * sunk ghost stops none and a lit one glows, and this client worked that out for itself when it
     * painted them. But this version sends light in packets of its own, apart from the blocks, and a
     * packet replaces each section's light whole - so the moment the server's light for a column
     * arrives, every sunk square in it goes back to the darkness of a whole block of earth, and
     * nothing lights it again, because the ghost standing there never changed. The 1.7.10 and 1.12.2
     * editions never meet this: their light arrives with their blocks, which puts the real block back
     * and has the square painted, and lit, again.
     *
     * <p>
     * Measured in the test yard, after re-lighting a square as its record sank
     * had cured Rubidium in one run and not in the next. 302 of 328 sunk squares in the second yard
     * were dark in their own cell under Rubidium and Embeddium, all 328 under Canvas - which light a
     * sunk top from that cell, so the yard drew darker the deeper it was worn. Vanilla and OptiFine
     * light a top from the cell above it and drew it right, while anything standing in a sunk square
     * was still lit by the dark cell under every renderer.
     *
     * <p>
     * <strong>The server's light is let in first and the squares told after.</strong> The packet only
     * queues it, for the light engine's next pass; told before that pass, the engine weighs each square
     * against the light that is about to be replaced, finds nothing to do, and the server's darkness
     * lands on top of it. Only when a square here needs it, so a column with no painted path costs
     * nothing.
     */
    public static void serverLightArrived(int chunkX, int chunkZ) {
        relightPainted(chunkX, chunkZ);
    }

    /**
     * Re-lights every painted square in one column that answers the light engine its own way, after letting
     * in whatever light is queued for it - the work {@link #serverLightArrived} exists for, asked from both
     * ends.
     *
     * <p>
     * <strong>From the painter too, from 0.9.219.</strong> The server sends a chunk's light just ahead of the
     * chunk and its wear just after, so a column is often painted while the server's light for it is still
     * queued: the light packet arrived first and found nothing painted to re-light, and the paint's own
     * re-light was weighed against the light about to be replaced. Found by the yard measurement on a dev run of
     * the first yard alone - 142 of 213 sunk squares dark, own light 0 under full sky - where every full run
     * that day had come back clean, because the walk before the yard had given the light time to land.
     */
    static void relightPainted(int chunkX, int chunkZ) {
        net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        ClientErosionCache.ChunkOverlay overlay = ClientErosionCache.get()
            .overlay(chunkX, chunkZ);
        if (overlay == null || overlay.isEmpty()) return;
        java.util.List<BlockPos> told = null;
        for (int i = 0; i < overlay.size(); i++) {
            int key = overlay.keyAt(i);
            BlockPos pos = new BlockPos(
                (chunkX << 4) + com.trmtgtnh.erosion.ErosionKey.localX(key),
                com.trmtgtnh.erosion.ErosionKey.y(key),
                (chunkZ << 4) + com.trmtgtnh.erosion.ErosionKey.localZ(key));
            BlockState standing = level.getBlockState(pos);
            if (!(standing.getBlock() instanceof com.trmtgtnh.block.BlockGhost)) continue;
            if (!answersLightOwnWay(
                overlay.stateAtIndex(i),
                standing.getValue(com.trmtgtnh.block.BlockGhost.LIGHT)
                    .intValue(),
                overlay.originAtIndex(i))) continue;
            if (told == null) told = new java.util.ArrayList<>();
            told.add(pos);
        }
        if (told == null) return;
        net.minecraft.world.level.lighting.LevelLightEngine engine = level.getLightEngine();
        // The server's sections in now, as the next frame would let them in, so each square is weighed
        // against the light it actually has.
        engine.runLightUpdates();
        net.minecraft.world.level.chunk.LevelChunk chunk = level.getChunkSource().getChunk(chunkX, chunkZ, false);
        relightPainted(chunk, told, engine::checkBlock);
    }

    /** The restore path's column and engine work, with its chunk handed in for a missing-column check. */
    static void relightPainted(net.minecraft.world.level.chunk.LevelChunk chunk, java.util.List<BlockPos> told,
        java.util.function.Consumer<BlockPos> check) {
        for (BlockPos pos : told) {
            if (chunk != null && !(chunk instanceof net.minecraft.world.level.chunk.EmptyLevelChunk)) {
                tellColumn(chunk, pos.getX() & 15, pos.getY(), pos.getZ() & 15);
            }
            check.accept(pos);
        }
    }

    /**
     * Whether a painted square answers the light engine other than as the whole block the server lit:
     * sunk, so it stops no light, or glowing.
     */
    static boolean answersLightOwnWay(short record, int glow) {
        return com.trmtgtnh.erosion.ErosionState.sinkOf(record) > 0 || glow > 0;
    }

    /**
     * The same, knowing what the square covers: a worn stair is always re-lit once the square is painted, whatever
     * depth
     * its record carries (0.9.223).
     *
     * <p>
     * A worn stair answers light as the stair the server lit does - light into its cell and on through its open half -
     * so it was thought to need nothing here, and this said so. But the light engine is told of a ghost as it is set,
     * and a check that runs before the painter has filed what the square covers asks a stair ghost with no stair behind
     * it, which answers as the whole block of earth and stops all light. Nothing asked again, and the full photograph
     * pass found the cell left dark - five worn stairs of 189 in the second yard, own light 0 under open sky - and
     * their
     * risers, lit from the cell, drawn black under Forge's renderer, OptiFine and Canvas. Re-lit here, after the
     * origins
     * are filed, the cell is weighed as the stair it is.
     */
    static boolean answersLightOwnWay(short record, int glow, int origin) {
        if (com.trmtgtnh.block.BlockGhost.lightStair(origin) != null) return true;
        // Nor is a stair the only block that lets light into its cell: a slab does, and so does anything else short of a
        // whole opaque block. The engine's check of the ghost's own write asked it with no block behind it, took the
        // light out of the cell, and nothing asked again - worn slabs read sky 14, 12, 11 and 10 under open sky where
        // the slab they replace reads 15 (found by the light probe in the mods scene).
        if (com.trmtgtnh.block.BlockGhost.litUnlikeEarth(origin)) return true;
        return answersLightOwnWay(record, glow);
    }

    /**
     * Re-lights one painted square if it answers the light engine its own way, once the painter has filed what it
     * covers: the single-square counterpart of {@link #relightPainted}, for a square the painter put back alone.
     */
    static void relightIfOwnWay(int x, int y, int z) {
        net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return;
        BlockPos pos = new BlockPos(x, y, z);
        BlockState standing = level.getBlockState(pos);
        if (!(standing.getBlock() instanceof com.trmtgtnh.block.BlockGhost)) return;
        ClientErosionCache.ChunkOverlay overlay = ClientErosionCache.get()
            .overlay(x >> 4, z >> 4);
        if (overlay == null) return;
        int index = overlay.indexOf(com.trmtgtnh.erosion.ErosionKey.packWorld(x, y, z));
        if (index < 0) return;
        if (!answersLightOwnWay(
            overlay.stateAtIndex(index),
            standing.getValue(com.trmtgtnh.block.BlockGhost.LIGHT)
                .intValue(),
            overlay.originAtIndex(index))) return;
        level.getLightEngine()
            .checkBlock(pos);
    }

    public void handleDelta(int x, int y, int z, short state) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        ClientErosionCache cache = ClientErosionCache.get();
        ClientErosionCache.ChunkOverlay previous = cache.overlay(chunkX, chunkZ);
        int key = com.trmtgtnh.erosion.ErosionKey.packWorld(x, y, z);
        if (state == com.trmtgtnh.erosion.ErosionState.NONE && previous != null) {
            // A cleared position has to be put back before its record is dropped, or the ghost
            // would be stranded with nothing left to say what it was covering.
            OverlayPainter.get()
                .restoreSingle(Minecraft.getInstance().level, chunkX, chunkZ, key, previous.originAt(key), previous.stateAt(key));
        }
        cache.put(chunkX, chunkZ, ClientErosionCache.withSingle(previous, chunkX, chunkZ, key, state));
        // Distant Horizons' far terrain told the square has healed, so it stops drawing it worn (0.9.229 ; see DistantColors). Nothing where it is not loaded.
        if (state == com.trmtgtnh.erosion.ErosionState.NONE && DistantColors.pluginRegistered()) {
            net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
            DistantColors.cleared(level, heldChunk(level, chunkX, chunkZ), x, y, z, previous != null && previous.indexOf(key) >= 0);
        }
        relightIfMoved(
            previous == null ? com.trmtgtnh.erosion.ErosionState.NONE : previous.stateAt(key),
            state,
            x,
            y,
            z);
        OverlayPainter.get()
            .queueChunk(chunkX, chunkZ);
        // And the mesh asked for directly, because the painter cannot always tell that anything
        // happened. A square already painted stays painted - a ghost is a ghost - and what it draws
        // is worked out from the record at every rebuild, so a record moving along its chain changes
        // the picture without the painter touching a block. Nothing else would ask for the rebuild.
        redrawAt(x, y, z);
        // And a minimap that reads the world, which is told by nothing else: this mod never sends a
        // block packet, so a map keeping what it drew keeps it for ever (0.9.222).
        com.trmtgtnh.client.xaero.XaeroMinimap.chunkChanged(Minecraft.getInstance().level, x, z);
    }

    public void handleClearAll() {
        // The chunks that held wear, for Distant Horizons' far terrain below: taken before the caches go.
        java.util.List<long[]> held = new java.util.ArrayList<long[]>();
        if (DistantColors.pluginRegistered()) {
            for (ClientErosionCache.ChunkOverlay overlay : ClientErosionCache.get()
                .overlays()) held.add(new long[] { overlay.chunkX, overlay.chunkZ });
        }
        // Put back before the caches go, since the caches are the only record of what to put back.
        OverlayPainter.get()
            .restoreAll();
        ClientErosionCache.get()
            .clear();
        ClientLightCache.get()
            .clear();
        // Distant Horizons' far terrain: nothing remembered stands, and each chunk whose ghosts were just lifted is
        // handed to it again (DistantColors).
        DistantColors.forgetAll();
        net.minecraft.client.multiplayer.ClientLevel level = Minecraft.getInstance().level;
        for (long[] chunk : held) {
            DistantColors.painted(level, heldChunk(level, (int) chunk[0], (int) chunk[1]), (int) chunk[0], (int) chunk[1]);
        }
    }

    /**
     * A chunk of the client's world as it holds it, or null where it holds none - for Distant Horizons to read again,
     * which must never be handed the empty stand-in the client gives for a chunk it has not got (0.9.229). Asked
     * of DistantColors.heldChunk and never of hasChunk, which this level answers true for every chunk, so before the reload fix
     * a chunk not held was handed over as that stand-in.
     */
    static Object heldChunk(net.minecraft.client.multiplayer.ClientLevel level, int chunkX, int chunkZ) {
        return DistantColors.heldChunk(level, chunkX, chunkZ);
    }

    public void handleChunkLight(int chunkX, int chunkZ, int[] keys, byte[] values) {
        ClientLightCache.get()
            .put(chunkX, chunkZ, keys, values);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level != null && keys != null) {
            // The client keeps a block-light map of its own and works it out itself, so a glow that has
            // just arrived is propagated here before anything is redrawn - or the mesh is rebuilt against
            // the old light and the square stays dark until something else disturbs it.
            for (int key : keys) {
                int x = (chunkX << 4) + com.trmtgtnh.erosion.ErosionKey.localX(key);
                int y = com.trmtgtnh.erosion.ErosionKey.y(key);
                int z = (chunkZ << 4) + com.trmtgtnh.erosion.ErosionKey.localZ(key);
                // The ghost's own state is repainted before the engine is told, because the engine
                // reads the state: what a square glows is a property of it at this version rather
                // than an answer to a per-position question. See BlockGhost.LIGHT.
                OverlayPainter.get()
                    .relight(x, y, z);
                // Told to the light engine rather than to the world: this version keeps lighting in an
                // engine of its own and the world has no opinion about it. Same job, same moment.
                mc.level.getLightEngine()
                    .checkBlock(new net.minecraft.core.BlockPos(x, y, z));
            }
        }
        redrawColumn(chunkX, chunkZ, keys);
    }

    public void handleLightDelta(int x, int y, int z, int packed) {
        ClientLightCache.get()
            .set(x, y, z, packed);
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        // Propagate first, then redraw - the other order rebuilds the mesh against the old light. And
        // as far as the glow can reach rather than one square, because a light's whole point is the
        // ground around it.
        // Repainted first, for the reason in handleChunkLight: the engine reads the state.
        OverlayPainter.get()
            .relight(x, y, z);
        mc.level.getLightEngine()
            .checkBlock(new net.minecraft.core.BlockPos(x, y, z));
        int reach = 16;
        redraw(
            x - reach,
            Math.max(com.trmtgtnh.util.Heights.bottom(mc.level), y - reach),
            z - reach,
            x + reach,
            Math.min(com.trmtgtnh.util.Heights.top(mc.level), y + reach),
            z + reach);
    }

    /**
     * A square's glow as this client holds it.
     *
     * <p>
     * Asked from mesher threads as well as this one, through the ghost's light value and its tint. The
     * cache is written as immutable snapshots so those reads need no lock; a read that races a chunk
     * going away is still possible, and dark is the least-wrong answer to it.
     */
    public int clientLightLevel(int x, int y, int z) {
        try {
            return ClientLightCache.get()
                .levelAt(x, y, z);
        } catch (RuntimeException racingAnUnload) {
            return 0;
        }
    }

    /**
     * The whole packed byte, and nothing here asks for it.
     *
     * <p>
     * 1.12.2 reaches the packed light through its proxy, because its {@code GhostLight} is handed a
     * world it cannot ask which side it is on. This version's is handed a {@code BlockGetter}, asks it,
     * and reads the store on the server and the cache on the client itself - so the packed byte never
     * comes through here. Kept because the pair reads as a pair, and named in {@code tools/unwired.py}
     * sweeps as deliberate rather than missed.
     */
    public int clientLightPacked(int x, int y, int z) {
        try {
            return ClientLightCache.get()
                .at(x, y, z);
        } catch (RuntimeException racingAnUnload) {
            return 0;
        }
    }

    /**
     * Asks for the meshes a chunk packet's squares sit in to be rebuilt, and no more.
     *
     * <p>
     * Over the heights the packet names rather than the whole column, because a chunk is sixteen
     * sections tall and a road occupies one or two of them: marking all sixteen would rebuild
     * fourteen meshes of sky and bedrock for every chunk that arrived.
     */
    private static void redrawColumn(int chunkX, int chunkZ, int[] keys) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || keys == null || keys.length == 0) return;
        int minY = Integer.MAX_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int key : keys) {
            int y = com.trmtgtnh.erosion.ErosionKey.y(key);
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
        }
        redraw(chunkX << 4, minY, chunkZ << 4, (chunkX << 4) + 15, maxY, (chunkZ << 4) + 15);
    }

    /**
     * Asks the renderer to build the chunks holding this box again.
     *
     * <p>
     * Said to the renderer rather than to the world, which has no such method here: a level knows what
     * blocks it holds and nothing about who is drawing them. OverlayPainter's, widened by a block on every side
     * because Sodium does not widen it (0.9.229; see OverlayPainter.redraw).
     */
    private static void redraw(int x0, int y0, int z0, int x1, int y1, int z1) {
        OverlayPainter.redraw(x0, y0, z0, x1, y1, z1);
    }

    /** Asks for the mesh around one square to be rebuilt. The game widens it by a block itself. */
    private static void redrawAt(int x, int y, int z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        redraw(x, y, z, x, y, z);
    }

    // -- what a ghost asks about itself --

    /**
     * The record a ghost should draw and stand on: what the server sent, as the world around the
     * square now changes it.
     *
     * <p>
     * Two things change it, and both are about the block above. Something planted there holds the
     * ground at the end of the run it takes on the face it still has - as worn as this ground can
     * look while still being this ground - and what it has actually taken goes on being counted and
     * is simply not shown: break the plant and the square catches up at once. And a block built on
     * top, where the setting says so, keeps the wear drawn but fills the square's cube again: what a
     * block on top spoils is the dip, not the path.
     *
     * <p>
     * The other edition works both out in the painter and bakes the answer into which ghost it
     * writes. Here they are worked out wherever a ghost is asked, from whichever view of the world
     * the asker was handed - on a mesher thread, the snapshot the game built for that thread - so a
     * plant set down re-meshes the square beneath it through vanilla's own neighbour update and
     * the picture follows without the painter being told.
     */
    public short ghostRecordAt(net.minecraft.world.level.BlockGetter world, int x, int y, int z) {
        short record;
        int packedOrigin;
        try {
            ClientErosionCache cache = ClientErosionCache.get();
            record = cache.stateAt(x, y, z);
            packedOrigin = cache.originAt(x, y, z);
        } catch (RuntimeException racingAnUnload) {
            // A read that raced a chunk going away. Untouched is the least-wrong answer.
            return com.trmtgtnh.erosion.ErosionState.NONE;
        }
        // A record dropped while its ghost still stands, kept for the tick the ghost outlives it: the ghost is
        // drawn from it, as the 1.7.10 edition's stand-in goes on being drawn as its own family and stage.
        if (record == com.trmtgtnh.erosion.ErosionState.NONE && world != null) {
            short kept = ClientErosionCache.get()
                .keptAt(x, y, z);
            if (kept != com.trmtgtnh.erosion.ErosionState.NONE && world.getBlockState(new net.minecraft.core.BlockPos(x, y, z))
                .getBlock() instanceof com.trmtgtnh.block.BlockGhost) record = kept;
        }
        if (!com.trmtgtnh.block.BlockGhost.shows(record) || world == null) return record;

        com.trmtgtnh.surface.SurfaceFamily appearance = com.trmtgtnh.erosion.ErosionState.familyOf(record);
        int layer = com.trmtgtnh.erosion.ErosionState.layerOf(record);
        int sink = com.trmtgtnh.erosion.ErosionState.sinkOf(record);
        boolean changed = false;

        if (packedOrigin >= 0 && com.trmtgtnh.erosion.GroundCover.holdsAt(world, x, y, z)) {
            BlockState under = net.minecraft.world.level.block.Block.stateById(packedOrigin);
            // The chain the block underneath follows: its own, where a data file gives it one.
            com.trmtgtnh.erosion.ErosionChain.Chain chain = com.trmtgtnh.surface.SurfaceRegistry.chainOf(under);
            int flat = chain.base == null ? -1 : chain.lastFlatIndex();
            if (flat >= 0) {
                int at = chain.indexOf(appearance, layer, sink);
                if (at < 0 || at > flat) {
                    com.trmtgtnh.surface.SurfaceFamily held = chain.familyAt(flat);
                    int heldLayer = chain.stageAt(flat);
                    if (held != null && heldLayer >= 0) {
                        appearance = held;
                        layer = heldLayer;
                        sink = 0;
                        changed = true;
                    }
                }
            }
        }

        // A solid block standing on it holds it full on both sides whatever this player's settings say (0.9.229): see
        // GroundCover.roofedAt. Under a full drift the settings decide, as they always have.
        if (sink > 0 && (com.trmtgtnh.erosion.GroundCover.roofedAt(world, x, y, z)
            || com.trmtgtnh.config.TrmtConfig.flattenWearUnderBlocks && OverlayPainter.covered(world, x, y, z))) {
            sink = 0;
            changed = true;
        }

        if (!changed) return record;
        return com.trmtgtnh.erosion.ErosionState.pack(
            appearance,
            layer,
            sink,
            com.trmtgtnh.erosion.ErosionState.frozenOf(record),
            com.trmtgtnh.erosion.ErosionState.reinforceOf(record));
    }

    public int ghostOriginAt(int x, int y, int z) {
        try {
            return ClientErosionCache.get()
                .originAt(x, y, z);
        } catch (RuntimeException racingAnUnload) {
            return -1;
        }
    }

    /**
     * How far the ground under a block has dropped, as this client's ghost there stands - the very figure the
     * renderer moved the block resting on it by (Settling.dropFor), as the 1.7.10 edition's proxy answers it.
     */
    public double settledDropUnder(int x, int y, int z) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return 0.0D;
        return com.trmtgtnh.client.render.Settling.dropFor(mc.level, new BlockPos(x, y + 1, z));
    }
}
