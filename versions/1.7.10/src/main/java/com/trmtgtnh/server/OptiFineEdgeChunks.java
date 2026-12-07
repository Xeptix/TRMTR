package com.trmtgtnh.server;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.MathHelper;
import net.minecraft.world.ChunkCoordIntPair;
import net.minecraft.world.WorldServer;
import net.minecraft.world.chunk.Chunk;

import com.trmtgtnh.Trmt;

/**
 * The chunks OptiFine 1.7.10's server would never send, ticked for it (1.0.2; found on the test setup in 0.9.229's
 * turf-optifine work, where the harness did this for itself alone). OptiFine HD U E7's {@code WorldServerOF}, read from
 * its own class, ticks only a square of ten chunks round each player once the view distance is over ten
 * ({@code limitedChunkSet}, in place of vanilla's square of the whole view distance), and a chunk past it is ticked
 * once ({@code addChunkToTickOnce}) on the tick a move first brings it into view. The server sends a chunk only once it
 * is ticked with its terrain and its light populated ({@code Chunk.func_150802_k}), and the light is populated only by
 * a tick, so a chunk at eleven or twelve that was not loaded, or not yet populated, on its one tick is never sent while
 * the player stands still: a hole in the ground at the edge of the view, with or without this mod.
 *
 * <p>
 * Once a second for each player, every chunk the player is still owed ({@code loadedChunks}, the chunks the server has
 * yet to send) that lies past OptiFine's ticked square, is loaded, and is not ready to send is handed to OptiFine's own
 * tick-once set, the call its PlayerManager makes for a chunk a move brings into view. One tick marks it ticked and
 * populates its light, and the server sends it as it sends every other. Nothing is done without OptiFine (a world with
 * no {@code addChunkToTickOnce}), at a view distance of ten or less, or for a chunk the server has not loaded.
 */
public final class OptiFineEdgeChunks {

    /** How far round each player OptiFine 1.7.10's server ticks chunks past a view distance of ten, in chunks. */
    public static final int TICKED_CHUNKS = 10;

    /** How often each player's owed chunks are looked at, in the player's ticks: once a second. */
    static final int EVERY_TICKS = 20;

    /** Each world class's {@code addChunkToTickOnce(int, int)}, or {@link #NONE} for a class without one. */
    private static final Map<Class<?>, Method> TICK_ONCE = new IdentityHashMap<Class<?>, Method>();

    private static final Method NONE;

    static {
        try {
            NONE = Object.class.getMethod("hashCode");
        } catch (NoSuchMethodException impossible) {
            throw new AssertionError(impossible);
        }
    }

    private static boolean said;

    private OptiFineEdgeChunks() {}

    /** What the server holds of a chunk: null when it is not loaded, else whether it is ready to send. */
    interface Held {

        Boolean readyToSend(int chunkX, int chunkZ);
    }

    /**
     * Whether OptiFine 1.7.10's server leaves a chunk this far from the player's own unticked: past its ticked square
     * ({@link #TICKED_CHUNKS}), at a view distance over it.
     */
    public static boolean leftUnticked(int dx, int dz, int viewDistance) {
        return viewDistance > TICKED_CHUNKS && Math.max(Math.abs(dx), Math.abs(dz)) > TICKED_CHUNKS;
    }

    /**
     * The chunks owed to a player in chunk {@code playerX, playerZ} that OptiFine will not tick: past its square,
     * loaded, and not yet ready to send.
     */
    static List<ChunkCoordIntPair> withheld(int playerX, int playerZ, int viewDistance, Iterable<?> owed, Held held) {
        List<ChunkCoordIntPair> found = new ArrayList<ChunkCoordIntPair>();
        if (viewDistance <= TICKED_CHUNKS) return found;
        for (Object each : owed) {
            if (!(each instanceof ChunkCoordIntPair)) continue;
            ChunkCoordIntPair chunk = (ChunkCoordIntPair) each;
            if (!leftUnticked(chunk.chunkXPos - playerX, chunk.chunkZPos - playerZ, viewDistance)) continue;
            Boolean ready = held.readyToSend(chunk.chunkXPos, chunk.chunkZPos);
            if (ready == null || ready.booleanValue()) continue;
            found.add(chunk);
        }
        return found;
    }

    /** OptiFine 1.7.10's {@code WorldServerOF.addChunkToTickOnce(int, int)} on a world's class, or null without it. */
    static Method tickOnceOf(Class<?> world) {
        synchronized (TICK_ONCE) {
            Method known = TICK_ONCE.get(world);
            if (known == null) {
                try {
                    known = world.getMethod("addChunkToTickOnce", int.class, int.class);
                } catch (Throwable none) {
                    known = NONE;
                }
                TICK_ONCE.put(world, known);
            }
            return known == NONE ? null : known;
        }
    }

    /** Hands each chunk to OptiFine's tick-once set on {@code world}; how many it took. */
    static int handOn(Object world, Method tickOnce, List<ChunkCoordIntPair> chunks) {
        int handed = 0;
        for (ChunkCoordIntPair chunk : chunks) {
            try {
                tickOnce.invoke(world, Integer.valueOf(chunk.chunkXPos), Integer.valueOf(chunk.chunkZPos));
                handed++;
            } catch (Throwable refused) {
                Trmt.LOG.warn(
                    "OptiFine's tick-once refused chunk {} {}: {}",
                    Integer.valueOf(chunk.chunkXPos),
                    Integer.valueOf(chunk.chunkZPos),
                    String.valueOf(refused));
                return handed;
            }
        }
        return handed;
    }

    /** A player's server tick: once a second, the chunks OptiFine withholds from it are ticked for it. */
    public static void tick(EntityPlayerMP player) {
        if (player.ticksExisted % EVERY_TICKS != 0) return;
        if (!(player.worldObj instanceof WorldServer)) return;
        final WorldServer world = (WorldServer) player.worldObj;
        Method tickOnce = tickOnceOf(world.getClass());
        if (tickOnce == null) return;
        MinecraftServer server = MinecraftServer.getServer();
        if (server == null || server.getConfigurationManager() == null) return;
        int view = server.getConfigurationManager()
            .getViewDistance();
        List<ChunkCoordIntPair> withheld = withheld(
            MathHelper.floor_double(player.posX) >> 4,
            MathHelper.floor_double(player.posZ) >> 4,
            view,
            player.loadedChunks,
            new Held() {

                @Override
                public Boolean readyToSend(int chunkX, int chunkZ) {
                    if (!world.theChunkProviderServer.chunkExists(chunkX, chunkZ)) return null;
                    Chunk chunk = world.getChunkFromChunkCoords(chunkX, chunkZ);
                    return Boolean.valueOf(chunk.func_150802_k());
                }
            });
        if (withheld.isEmpty()) return;
        int handed = handOn(world, tickOnce, withheld);
        if (!said && handed > 0) {
            said = true;
            Trmt.LOG.info(
                "OptiFine's server ticks only the {} chunks round a player at a view distance of {}, so a chunk past them it has not ticked is never sent; {} such chunk(s) handed to its tick-once (said once)",
                Integer.valueOf(TICKED_CHUNKS),
                Integer.valueOf(view),
                Integer.valueOf(handed));
        }
    }
}
