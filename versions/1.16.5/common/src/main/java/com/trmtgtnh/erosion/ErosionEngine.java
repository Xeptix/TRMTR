package com.trmtgtnh.erosion;

import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.WeakHashMap;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;

import com.trmtgtnh.api.Wear;
import com.trmtgtnh.api.WearContext;
import com.trmtgtnh.apihost.RuledWearers;
import com.trmtgtnh.apiload.ApiHooks;
import com.trmtgtnh.config.FaithfulProfile;
import com.trmtgtnh.config.FamilySettings;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.network.TrmtNetwork;
import com.trmtgtnh.original.FaithfulHeal;
import com.trmtgtnh.original.FaithfulWear;
import com.trmtgtnh.surface.SurfaceFamily;
import com.trmtgtnh.surface.SurfaceRegistry;

/**
 * Where wear is accumulated, advanced and healed. Server side only.
 *
 * <p>
 * Two things happen here that upstream does not do. First, no block is ever written: wear
 * lives in {@link ErosionStore} and the client is told to paint over what is already there.
 * Second, healing is <em>lazy</em>. Every entry records the absolute world time of its last
 * step, so recovery is a function of elapsed time rather than of ticks spent loaded. A chunk
 * nobody has visited for two in-game months catches up in a single pass the moment it loads,
 * and costs nothing at all in the meantime. That is what makes healing affordable on a world
 * where the great majority of explored chunks are unloaded at any given moment.
 */
public final class ErosionEngine {

    /** 24000 ticks per Minecraft day at 20 ticks per second. The bank's own day, so the two cannot drift apart. */
    private static final int SECONDS_PER_DAY = HealBank.SECONDS_PER_DAY;

    private static final ErosionEngine INSTANCE = new ErosionEngine();

    /**
     * Last ground block each mover stood on. Weak so a despawned mob or a disconnected
     * player drops out without any bookkeeping; the server tick is single-threaded, so an
     * unsynchronised map is correct here.
     */
    private final WeakHashMap<Entity, long[]> lastGround = new WeakHashMap<Entity, long[]>();

    /**
     * Blocks each mover has worn lately, and when. A mover cannot wear a block already in its
     * own set - see {@link #onMoverTick}. Weak on the entity for the same reason lastGround is:
     * a despawned mob drops out with no bookkeeping. Entries inside leave by distance or by age,
     * so the set stays about as large as the ground within reach of where the mover has been.
     */
    private final WeakHashMap<Entity, java.util.HashMap<Long, Integer>> recentlyWorn = new WeakHashMap<Entity, java.util.HashMap<Long, Integer>>();

    /**
     * Players just put somewhere by the server, whose first square is not to be counted, each with that square once it has been seen - {@link #NOT_YET} until then. Weak for the same
     * reason lastGround is. Filled by {@link #arrived} and emptied by {@link #steppedOnto}.
     */
    private final WeakHashMap<Entity, long[]> arriving = new WeakHashMap<Entity, long[]>();

    /** An arrival whose first square has not been seen yet. Never written to: an arrival's square is a new array. */
    private static final long[] NOT_YET = new long[0];

    /**
     * How long an arrival lasts once its first square is seen: long
     * past the client's answer to the teleport, a few ticks, and short enough that a jump on the spot after it counts.
     */
    static final long ARRIVAL_MILLIS = 2000L;

    private final Random random = new Random();

    private int tickCounter;

    private ErosionEngine() {}

    public static ErosionEngine get() {
        return INSTANCE;
    }

    public void reset() {
        lastGround.clear();
        arriving.clear();
        // A blast held over a server's last tick belongs to a world that is gone.
        heldBlasts.clear();
        tickCounter = 0;
        healPause = 0;
    }

    /**
     * In-game seconds the clock has been held back by, because nobody was connected for them.
     *
     * <p>
     * Cached here rather than looked up, because this is read once per entry per sweep and the
     * lookup is a map hit through the world's map storage. Written once a second by the server
     * tick from {@link com.trmtgtnh.server.HealClockData}, which is where it is worked out and
     * where it is saved.
     */
    private static volatile int healPause;

    /** Told by the server tick. Zero on a client, which heals nothing and needs no clock. */
    public static void setHealPause(int seconds) {
        healPause = Math.max(0, seconds);
    }

    public static int healPause() {
        return healPause;
    }

    /**
     * Absolute world clock in seconds. In-game time, so a stopped server heals nothing.
     *
     * <p>
     * Less whatever time went by with nobody connected, which is the other half of the same idea:
     * a server sitting empty is not a server whose roads should be growing back. Taking it off the
     * clock rather than skipping the sweep is what makes that true for chunks nobody visits -
     * a skipped sweep is a sweep that catches up the moment somebody walks past.
     */
    public static int nowSeconds(Level world) {
        return (int) (world.getGameTime() / 20L) - healPause;
    }

    // ------------------------------------------------------------------
    // Movement
    // ------------------------------------------------------------------

    /**
     * The server has just put this player somewhere - joining a world, respawning, changing dimension or teleported -
     * so the first square they are seen standing on is recorded and not counted.
     *
     * <p>
     * Without it, the square a player appears on is a step: a joining player is a new entity with no last square, so
     * the square they stand on was worn; and a teleport lands on a square whose key differs from the last one, which
     * counts as entered. So a player who logs out standing on a path wore it again on every visit - found by the reload
     * test on 1.21.1 NeoForge in 0.9.227. A landing is not an arrival and still counts: only what the server moved is
     * skipped, and a player put down in the air skips the square they land on, the first one they are seen on. The
     * settle back onto that first square is not a step either; {@link #steppedOnto} says why.
     *
     * <p>
     * Called from the one place every vanilla way of moving a player passes through at this version, the server's
     * {@code ServerGamePacketListenerImpl.teleport} (each loader's MixinPlayerArrives) - a join, a respawn, the /tp
     * command, an ender pearl, a ride and a bed - and from each loader's change-of-dimension event, because this
     * version's {@code ServerPlayer.changeDimension} does not pass through it (read in both loaders' jars). A dismount,
     * a bed and the server's own movement correction pass the seam too, so the first square after each is skipped as
     * well: one step, never more. Mobs are not asked, and a fall's own landing wear is not this method's.
     */
    public void arrived(net.minecraft.world.entity.player.Player player) {
        if (player == null) return;
        arrive(arriving, lastGround, player);
    }

    /**
     * What {@link #arrived} does, on the two maps it is handed, so a test can drive it without a world: the mover is
     * noted as arriving with no square seen yet, and their last square is forgotten.
     */
    static <K> void arrive(java.util.Map<K, long[]> arriving, java.util.Map<K, long[]> lastGround, K mover) {
        arriving.put(mover, NOT_YET);
        lastGround.remove(mover);
    }

    /**
     * Whether a mover on the ground on the square {@code packed} has just stepped onto it, and so may wear it - the
     * last square and an arrival decide, and both are brought up to date. On the two maps it is handed, so a test can
     * drive it without a world; the airborne branch of onMoverTick, which only forgets the last square, is the rest.
     *
     * <p>
     * An arrival is not over at its first square: the settle back onto that square is not a new step either (0.9.228,
     * found by the reload part on 26.2 and 26.3 Fabric, about one run in three). The server knows a player is on the
     * ground only from what it was last told - a rejoined player is loaded with the saved flag, a teleported one keeps
     * the one from before - until the client answers the teleport, and every edition's client answers it with a
     * position that says "not on the ground". So a sampled tick before the answer sees the player grounded and spends
     * the arrival there, the answer reads as a tick in the air, which forgets the last square, and the next packet
     * reads as a landing on the same square, which counted. Whether a sample falls before the answer is timing, which
     * is why it failed in some runs and not others. A body set down a hair above a sunk square's top settles the
     * same way.
     *
     * <p>
     * So the arrival keeps its first square, and coming down onto that same square again ends the arrival without
     * wearing it. Anything else ends it and counts exactly as before: a step to a different square on the ground, or
     * a landing on a different one. Standing on the square is the same block as ever. The price, accepted: a jump on
     * the spot within two seconds of arriving is not counted, once. Mobs never arrive, so nothing here changes for them.
     *
     * <p>
     * <strong>And none of it until the client has answered</strong> (0.9.229; the reload part on 26.3 Fabric Sodium,: 8,8 from wear 0.0 to 0.5 across a rejoin, with five other games loading the machine). The two
     * seconds were counted from the first sampled tick on the ground, and on a rejoin that tick reads the saved flag
     * while the client is still on its loading screen - which on a busy machine, a large pack or a slow connection
     * outlasts two seconds. The settle then came after the arrival was over and counted as a step. So while
     * {@code heard} is false - the server still waits for the client to confirm where it was put, or, where the game
     * has it, to say its world has loaded - an arriving mover neither spends its arrival nor wears: the first square
     * and the two seconds start from the first tick the server has the client's own word for.
     */
    static <K> boolean steppedOnto(java.util.Map<K, long[]> arriving, java.util.Map<K, long[]> lastGround, K mover,
        long packed, long now, boolean heard) {
        long[] arrival = arriving.get(mover);
        // Nothing while the client has not answered where it was put (0.9.229): see above.
        if (arrival != null && !heard) return false;
        if (arrival != null && arrival.length == 2 && now > arrival[1]) {
            // Two seconds since its first square (ARRIVAL_MILLIS): the arrival is over, so a jump on the spot from here
            // counts as any other.
            arriving.remove(mover);
            arrival = null;
        }
        if (arrival != null) {
            if (arrival.length == 0) {
                // The first square seen since arriving: recorded as the last square and as the arrival's own, with the
                // time the arrival lasts to.
                arriving.put(mover, new long[] { packed, now + ARRIVAL_MILLIS });
                lastGround.put(mover, new long[] { packed });
                return false;
            }
            if (arrival[0] == packed) {
                // Back on the arrival's own square after a tick or more off the ground: the settle, which ends it.
                if (lastGround.get(mover) == null) {
                    arriving.remove(mover);
                    lastGround.put(mover, new long[] { packed });
                }
                return false;
            }
            // A different square, on foot or landing: the arrival is over and this counts as it always has.
            arriving.remove(mover);
        }
        long[] previous = lastGround.get(mover);
        if (previous != null && previous[0] == packed) return false; // still on the same block
        if (previous == null) {
            lastGround.put(mover, new long[] { packed });
        } else {
            previous[0] = packed;
        }
        return true;
    }

    /**
     * Whether the server has heard from this player's client since it last put the player somewhere (0.9.229; the
     * 26.3 Fabric Sodium reload): asked of the player's connection, which MixinPlayerArrives makes a
     * {@link ClientAnswered}. A mob, or a player whose connection is not the game's own (a loader's fake player), has
     * no client to wait for. See {@link #steppedOnto}.
     */
    private static boolean heard(LivingEntity walker) {
        if (!(walker instanceof ServerPlayer)) return true;
        Object connection = ((ServerPlayer) walker).connection;
        return !(connection instanceof ClientAnswered) || ((ClientAnswered) connection).trmtAnswered();
    }

    /**
     * Called once per sampled tick for anything that can wear the ground down.
     *
     * @param walker     the entity being tracked; its vehicle, if any, is what actually
     *                   touches the ground
     * @param multiplier family-independent scaling for what kind of mover this is
     */
    public void onMoverTick(LivingEntity walker, float multiplier) {
        Level world = walker.level;
        if (world == null || world.isClientSide()) return;
        if (!TrmtConfig.enabled) return;
        if (!Dimensions.allowed(world)) return;

        Entity vehicle = walker.getVehicle();
        boolean mounted = vehicle != null;
        Entity mover = mounted ? vehicle : walker;

        if (!mover.isOnGround()) {
            // Airborne: forget where they were so the next landing registers as a fresh step.
            lastGround.remove(walker);
            return;
        }

        int x = Mth.floor(mover.getX());
        // The bottom of the collision box, not the entity's position. They differ exactly when
        // it matters: once ground has sunk, its collision top is below the block boundary, so
        // "position minus one" names the block underneath instead - and that one is covered, so
        // it is rejected. Wear stopped accumulating the moment a rut started to form, which is
        // the opposite of what should happen.
        int y = Mth.floor(mover.getBoundingBox().minY - 0.001D);
        int z = Mth.floor(mover.getZ());

        long packed = ((long) x << 48) ^ ((long) (y & 0xFFFF) << 32) ^ (z & 0xFFFFFFFFL);
        // Whether the mover has stepped onto a new square - an arrival's own square is not one (see arrived). After
        // the airborne branch, so an arrival in the air waits for the landing, and before anything wears.
        if (!steppedOnto(arriving, lastGround, walker, packed, System.currentTimeMillis(), heard(walker))) return;

        if (TrmtConfig.sneakSuppresses && walker.isShiftKeyDown()) return;
        // The same class of suppression as sneaking, so it sits in the same place - after the
        // bookkeeping above rather than before it. That ordering is load-bearing: leaving the
        // record of which block was last stood on intact is what makes the first step after a
        // draught runs out register as a fresh one instead of being swallowed as "still here".
        if (com.trmtgtnh.item.ModPotions.treadsLightly(walker, vehicle)) return;

        float amount = TrmtConfig.multiplierPlayer * multiplier;
        if (mounted) amount *= TrmtConfig.multiplierMounted;
        // Before the guard below rather than after it, so that a factor somebody has set to nought
        // is caught by a check that already exists instead of producing wear of the wrong sign.
        // Applied to this figure rather than inside step, which means it reaches the blocks a pass
        // bleeds onto and the crop overhead as well: a heavy walker widens a track, not only sinks
        // it. That is intended, and it is written down because the setting's name does not say it.
        float factor = com.trmtgtnh.item.ModPotions.wearFactor(walker, vehicle);
        amount *= factor;
        // Faithful Mode's five families wear by the original's own rules: its multipliers, only
        // players and leashed mobs, a leashed mob on its own square alone. The same as amount while it is off.
        FaithfulWear.Mover kind = FaithfulProfile.moverOf(walker);
        float faithful = FaithfulProfile.underfoot(kind, mounted, factor, amount);
        if (amount <= 0f && faithful <= 0f) return;

        // The cooldown holds back everything this mover would count - the ground, a plant in the
        // way and a leaf underfoot alike. Plants used to be let through, when their tally was wiped
        // every ten seconds and nothing could come of it; a tally that lasts would let a creature
        // milling about in one place mow every plant it stands among, which is exactly what the
        // cooldown exists to stop. The original has none, so under Faithful Mode it holds back only
        // the seven families that are this mod's own.
        if (cooldownApplies(walker) && recentlyWorn(walker, world, mover, x, y, z)) {
            if (!FaithfulProfile.on() || faithful <= 0f) return;
            amount = 0f;
        }

        // trmtr-api: every step below is a walk, or a ride, by the thing touching the ground.
        ApiHooks.enter(mounted ? WearContext.Cause.MOUNT : WearContext.Cause.STEP, mover);
        try {
            step(world, x, y, z, amount, faithful, true);
            // Headed by the mount where the mount is a creature, and by the rider otherwise. The
            // position above comes from the mover because that is the thing in contact with the
            // ground - but a boat and a minecart keep no look yaw at all, only an atan2 of their own
            // displacement, a quarter turn out of phase with the decoding below and flipped a half
            // turn when they run in reverse. Neither can reach here in vanilla anyway, water and
            // rails being nothing this mod wears, so this is a guard against the modded case rather
            // than a fix for a visible one.
            bleedToNeighbours(
                world,
                mover instanceof LivingEntity ? mover : walker,
                x,
                y,
                z,
                amount,
                kind,
                faithful);
            tryTrample(
                world,
                x,
                y + 1,
                z,
                FaithfulProfile.amountFor(SurfaceFamily.VEGETATION, amount, faithful),
                SurfaceFamily.VEGETATION);
            // Last, because it can take the floor out from under the walker.
            int leafY = leafUnderfoot(world, x, y, z);
            if (leafY >= 0) tryTrample(
                world,
                x,
                leafY,
                z,
                FaithfulProfile.amountFor(SurfaceFamily.LEAVES, amount, faithful),
                SurfaceFamily.LEAVES);
        } finally {
            ApiHooks.leave();
        }
    }

    /** Whether the re-trigger cooldown is imposed on this mover at all. */
    private static boolean cooldownApplies(LivingEntity walker) {
        if (!TrmtConfig.retriggerCooldown) return false;
        if (TrmtConfig.retriggerSeconds <= 0 && TrmtConfig.retriggerBlocks <= 0f) return false;
        boolean player = walker instanceof net.minecraft.world.entity.player.Player;
        return player ? TrmtConfig.retriggerCooldownPlayers : true;
    }

    /**
     * Whether this block is still locked for this mover, and books it if it is not.
     *
     * <p>
     * Returning true means "leave it alone" - the mover wore this block lately and has neither
     * walked far enough from it nor waited long enough. Returning false books the block as worn
     * now, so the next pass over it is the one that is throttled.
     *
     * <p>
     * Stale bookings are released first, on every call, so the set never holds a block the mover
     * has since walked away from. The release is what keeps this cheap: a mover crossing open
     * ground carries only the handful of blocks within {@code retriggerBlocks} of where it is.
     */
    private boolean recentlyWorn(LivingEntity walker, Level world, Entity mover, int x, int y, int z) {
        java.util.HashMap<Long, Integer> recent = recentlyWorn.get(walker);
        if (recent == null) {
            recent = new java.util.HashMap<Long, Integer>();
            recentlyWorn.put(walker, recent);
        }
        int now = nowSeconds(world);
        releaseWorn(recent, now, mover.getX(), mover.getZ());

        long here = packPosition(x, y, z);
        if (recent.containsKey(here)) return true;

        // A ceiling far above what the release ever leaves in here, tripped only by something
        // pathological. Clearing then rather than evicting one at a time costs at worst a single
        // unthrottled pass, which is harmless.
        if (recent.size() > 1024) recent.clear();
        recent.put(here, Integer.valueOf(now));
        return false;
    }

    /** Drops every block this mover has waited out or walked far enough from. */
    private static void releaseWorn(java.util.HashMap<Long, Integer> recent, int now, double px, double pz) {
        if (recent.isEmpty()) return;
        boolean byTime = TrmtConfig.retriggerSeconds > 0;
        double maxSq = TrmtConfig.retriggerBlocks * TrmtConfig.retriggerBlocks;
        boolean byDist = TrmtConfig.retriggerBlocks > 0f;
        java.util.Iterator<java.util.Map.Entry<Long, Integer>> it = recent.entrySet()
            .iterator();
        while (it.hasNext()) {
            java.util.Map.Entry<Long, Integer> entry = it.next();
            if (byTime && now - entry.getValue()
                .intValue() >= TrmtConfig.retriggerSeconds) {
                it.remove();
                continue;
            }
            if (byDist) {
                long packed = entry.getKey()
                    .longValue();
                double dx = unpackX(packed) + 0.5D - px;
                double dz = unpackZ(packed) + 0.5D - pz;
                // Flat distance: jumping straight up is not walking away from the block.
                if (dx * dx + dz * dz >= maxSq) it.remove();
            }
        }
    }

    private static int unpackX(long packed) {
        return (int) (packed >> 38);
    }

    private static int unpackZ(long packed) {
        return (int) (packed << 26 >> 38);
    }

    /**
     * Wear spreads sideways more than forwards, which is what turns a line of footsteps into
     * something with width. Upstream's ratios: a fifth ahead, half to each side, nothing
     * behind.
     *
     * <p>
     * Headed by whatever is actually going somewhere, which is the mount where there is one and
     * the mount is a creature. The position this is handed comes from the mover for the same
     * reason - the thing in contact with the ground is what drags across it - and a rider
     * glancing over their shoulder has not changed which way that is happening. It matters more
     * than a blurred shape would: the two bleeds are perpendicular, so the wrong yaw widens a
     * path along the line of travel and softens its flanks, which is the right shape turned
     * ninety degrees. Nothing changes for a vanilla mount, since horse and pig copy their
     * rider's yaw; a modded mount that steers itself is the case this was drawn for.
     */
    private void bleedToNeighbours(Level world, Entity mover, int x, int y, int z, float amount,
        FaithfulWear.Mover kind, float faithful) {
        int facing = Mth.floor(mover.yRot * 4.0F / 360.0F + 0.5D) & 3;
        int dx = facing == 3 ? 1 : facing == 1 ? -1 : 0;
        int dz = facing == 0 ? 1 : facing == 2 ? -1 : 0;

        // Faithful Mode's shares are the original's, a fifth ahead and half aside, from a player only; the
        // same as this mod's while it is off.
        float front = amount * TrmtConfig.bleedFront;
        float side = amount * TrmtConfig.bleedSide;
        float faithfulFront = FaithfulProfile.ahead(kind, faithful, front);
        float faithfulSide = FaithfulProfile.aside(kind, faithful, side);
        // A spreads file's squares for this mover, by its entity and whether it carries a rider, where the
        // server left bleedFront and bleedSide at their defaults; null keeps the shape below.
        java.util.List<SpreadShape.Square> squares = SpreadShape.squaresOf(
            com.trmtgtnh.dataload.DataLoad.table(),
            spreadName(mover),
            mover.isVehicle(),
            TrmtConfig.bleedFront,
            TrmtConfig.bleedSide);
        if (squares != null) {
            for (SpreadShape.Square square : squares) {
                int[] at = square.offset(dx, dz);
                float share = amount * square.share;
                // This mod's own families only: Faithful Mode's five keep the original's ahead and aside below.
                if (share > 0f) step(world, x + at[0], y, z + at[1], share, 0f, true);
            }
            if (faithfulFront > 0f) step(world, x + dx, y, z + dz, 0f, faithfulFront, true);
            if (faithfulSide > 0f) {
                step(world, x + dz, y, z - dx, 0f, faithfulSide, true);
                step(world, x - dz, y, z + dx, 0f, faithfulSide, true);
            }
        } else {
            if (front > 0f || faithfulFront > 0f) {
                step(world, x + dx, y, z + dz, front, faithfulFront, true);
            }
            if (side > 0f || faithfulSide > 0f) {
                // Perpendicular to travel, both ways.
                step(world, x + dz, y, z - dx, side, faithfulSide, true);
                step(world, x - dz, y, z + dx, side, faithfulSide, true);
            }
        }
        // The original's leaves take the spread as its ground does (original, section 7); this mod's never have.
        if (FaithfulProfile.owns(SurfaceFamily.LEAVES)) {
            bleedToLeaf(world, x + dx, y, z + dz, faithfulFront);
            bleedToLeaf(world, x + dz, y, z - dx, faithfulSide);
            bleedToLeaf(world, x - dz, y, z + dx, faithfulSide);
        }
    }

    /** A Faithful step's share counted against the leaf underfoot at a square beside or ahead, if there is one. */
    private void bleedToLeaf(Level world, int x, int y, int z, float share) {
        if (share <= 0f) return;
        int leafY = leafUnderfoot(world, x, y, z);
        if (leafY >= 0) tryTrample(world, x, leafY, z, share, SurfaceFamily.LEAVES);
    }

    // ------------------------------------------------------------------
    // Wear
    // ------------------------------------------------------------------

    /**
     * Scuffs the ground around a blast, hardest at the middle.
     *
     * <p>
     * Everything an explosion did not destroy outright it still scoured, and that is the part
     * worth showing: a crater with clean grass to its lip looks like a hole somebody cut rather
     * than something that went off. Wear falls away with distance so the ground reads as having
     * been pushed outward from a point.
     *
     * <p>
     * Every position goes through the ordinary step, which is what makes this cheap to trust:
     * pinned ground is still pinned, ground under a solid block is still sheltered, the
     * per-chunk entry cap still holds and an unloaded chunk is still left alone. This method
     * only decides where to knock and how hard, and {@link com.trmtgtnh.util.BlastWear} - the same
     * file in every edition - says how far and how hard.
     *
     * <p>
     * Run once the blast has taken its blocks, never while they stand: see {@link #blastLater}.
     * The crater's floor and walls are then open ground, and wear like any other.
     */
    public void blast(Level world, double centreX, double centreY, double centreZ, float radius) {
        if (world == null || world.isClientSide() || radius <= 0f) return;
        if (!TrmtConfig.explosionWear || TrmtConfig.explosionStrength <= 0f) return;
        // Wearing asks the dimension list, as walking and the tamper do: the setting's own words put the test before
        // anything is worn, and a dimension it rules out was being scoured by blasts and landings.
        if (!com.trmtgtnh.erosion.Dimensions.allowed(world)) return;

        // The ground a charge scours is wider than the hole it digs, so the reach runs past the
        // blast's own radius, bounded by distance and by work (BlastWear.reach).
        float reachF = com.trmtgtnh.util.BlastWear
            .reach(
                radius,
                TrmtConfig.explosionReach * (blasting == null ? 1f : blasting.reach),
                TrmtConfig.explosionMaxRadius,
                TrmtConfig.explosionMaxPositions);
        if ((int) Math.ceil(reachF) <= 0) return;

        // Strength scales with the charge, quoted against vanilla TNT: a creeper scuffs less
        // than a stick of dynamite and a mining charge leaves a mark you can find later.
        float centre = com.trmtgtnh.util.BlastWear
            .centre(radius, TrmtConfig.explosionStrength, TrmtConfig.REFERENCE_BLAST);
        if (centre <= 0f) return;

        ApiHooks.enter(WearContext.Cause.BLAST, null);
        try {
            scour(world, centreX, centreY, centreZ, reachF, centre, true);
        } finally {
            ApiHooks.leave();
        }
    }

    /** A blast heard as it went off, scoured at the end of the tick once its blocks are gone. */
    private static final class HeldBlast {

        final Level world;

        final double x;

        final double y;

        final double z;

        final float radius;

        /** The spreads file's shape for the creature that set the blast off, or null. */
        SpreadShape.Blast shape;

        HeldBlast(Level world, double x, double y, double z, float radius) {
            this.world = world;
            this.x = x;
            this.y = y;
            this.z = z;
            this.radius = radius;
        }
    }

    /** The blasts heard this tick, in the order they went off (0.9.228). */
    private final java.util.List<HeldBlast> heldBlasts = new java.util.ArrayList<HeldBlast>();

    /**
     * Remembers a blast as it goes off, to be scoured at the end of this server tick (0.9.228).
     *
     * <p>
     * Forge fires the detonate event while every block the blast takes is still standing, and
     * until 0.9.228 the scouring ran there: it skipped the doomed positions, and every block under
     * them was still covered and sheltered by its step, so the crater's floor and walls came out
     * unworn - a clean pit in scuffed ground. By the end of the tick the explosion has taken its blocks, so the bared
     * ground is open and wears through the ordinary step like the ring around it, and nothing
     * needs to know which blocks went. Every other rule the step holds - pins, shelter, the
     * per-chunk cap, unloaded chunks, the dimension list, reinforcement - holds as it did.
     */
    /**
     * The same, with the creature that set the blast off: its spreads file's blast shape, read now, goes with the
     * blast to the end of the tick.
     */
    public void blastLater(Level world, double centreX, double centreY, double centreZ, float radius, Entity source) {
        int before = heldBlasts.size();
        blastLater(world, centreX, centreY, centreZ, radius);
        if (source == null || heldBlasts.size() <= before) return;
        heldBlasts.get(heldBlasts.size() - 1).shape = SpreadShape
            .blastOf(com.trmtgtnh.dataload.DataLoad.table(), spreadName(source), TrmtConfig.explosionReach);
    }

    /** The shape of the blast being scoured, set by settleBlasts for the length of one blast; null otherwise. */
    private SpreadShape.Blast blasting;

    public void blastLater(Level world, double centreX, double centreY, double centreZ, float radius) {
        if (world == null || world.isClientSide() || radius <= 0f) return;
        heldBlasts.add(new HeldBlast(world, centreX, centreY, centreZ, radius));
    }

    /** Scours every blast heard since the last call, oldest first. Called at the end of each server tick. */
    public void settleBlasts() {
        if (heldBlasts.isEmpty()) return;
        java.util.List<HeldBlast> due = new java.util.ArrayList<HeldBlast>(heldBlasts);
        heldBlasts.clear();
        for (HeldBlast held : due) {
            blasting = held.shape;
            try {
                blast(held.world, held.x, held.y, held.z, held.radius);
            } finally {
                blasting = null;
            }
        }
    }

    /**
     * Scuffs the ground where something landed hard, hardest where it struck.
     *
     * <p>
     * The same shape as a blast and a much smaller one. Something coming down from a height
     * puts its whole momentum through a patch of ground the size of itself, which marks that
     * patch and very little around it - so the reach grows slowly with the drop where a
     * charge's grows with its whole radius.
     *
     * @param drop       how far it fell, in blocks
     * @param multiplier what this particular thing is worth, from {@link #multiplierFor}
     */
    public void impact(Level world, double centreX, double centreY, double centreZ, float drop, float multiplier) {
        if (world == null || world.isClientSide() || multiplier <= 0f) return;
        if (!TrmtConfig.fallWear || TrmtConfig.fallStrength <= 0f) return;
        // The same for a landing.
        if (!com.trmtgtnh.erosion.Dimensions.allowed(world)) return;
        // Below this a landing is one somebody walked into rather than fell, and it is already
        // counted as a step. It is also where vanilla stops doing damage.
        if (drop < TrmtConfig.fallMinDistance) return;

        // Quoted against a fall that hurts: at the reference drop a landing is worth the
        // configured strength, and everything else is in proportion to how far it came. Speed
        // is what does the marking and speed goes as the square root of the drop, so the wear
        // follows that rather than the distance itself - twice the height is not twice the blow.
        float reference = Math.max(0.1f, TrmtConfig.fallReferenceDistance);
        float force = (float) Math.sqrt(drop / reference);
        float centre = TrmtConfig.fallStrength * force * multiplier;
        if (centre <= 0f) return;

        float reachF = Math.min(TrmtConfig.fallMaxRadius, 1f + drop / reference);
        scour(world, centreX, centreY, centreZ, reachF, centre, false);
    }

    /**
     * Lays wear over a sphere, hardest in the middle and fading to nothing at the edge.
     *
     * <p>
     * Every position goes through the ordinary step, which is what makes this cheap to trust
     * rather than a second path to keep honest: pinned ground stays pinned, ground under a
     * solid block stays sheltered, the per-chunk entry cap holds and an unloaded chunk is left
     * alone. Callers decide only where to knock and how hard.
     *
     * @param ragged whether each position's share is roughed by a roll of the world's random, as a
     *               blast's is so its worn edge is not a circle; a landing's is not
     */
    private void scour(Level world, double centreX, double centreY, double centreZ, float reachF, float centre,
        boolean ragged) {
        int reach = (int) Math.ceil(reachF);
        if (reach <= 0 || centre <= 0f) return;

        int baseX = Mth.floor(centreX);
        int baseY = Mth.floor(centreY);
        int baseZ = Mth.floor(centreZ);

        for (int dx = -reach; dx <= reach; dx++) {
            for (int dy = -reach; dy <= reach; dy++) {
                for (int dz = -reach; dz <= reach; dz++) {
                    double distance = Math.sqrt((double) dx * dx + (double) dy * dy + (double) dz * dz);
                    if (distance > reachF) continue;
                    // Linear rather than square-law, from the middle to nothing at the reach
                    // (BlastWear.share), and for a blast roughed by the world's own random.
                    // A blast's spreads shape: whether it is roughed, and how its share fades; a landing has none.
                    SpreadShape.Blast shape = ragged ? blasting : null;
                    boolean rough = shape == null ? ragged : shape.ragged(ragged);
                    float linear = com.trmtgtnh.util.BlastWear.share(distance, reachF);
                    float amount = rough
                        ? com.trmtgtnh.util.BlastWear.amount(centre, distance, reachF, world.getRandom().nextFloat())
                        : centre * linear;
                    if (shape != null && linear > 0f) amount *= shape.shaped(linear) / linear;
                    if (amount <= 0f) continue;
                    step(world, baseX + dx, baseY + dy, baseZ + dz, amount);
                }
            }
        }
    }

    /** One world position in a single long. */
    public static long packPosition(int x, int y, int z) {
        return ((long) (x & 0x3FFFFFF) << 38) | ((long) (z & 0x3FFFFFF) << 12) | (y & 0xFFF);
    }

    /**
     * Whether a block is a carpet: carpet's material at this version, the material settling asks after too
     * ({@code PhysicalDecay.restsOnTheGround}), so a mod's carpet is one as well.
     */
    static boolean isCarpet(BlockState state) {
        return state != null && state.getMaterial() == net.minecraft.world.level.material.Material.CLOTH_DECORATION;
    }

    /**
     * Records wear at one position and advances its appearance if the threshold is met: {@code amount} on this mod's
     * own families and {@code faithful} on Faithful Mode's five while it is on ({@link FaithfulProfile#amountFor}). A
     * walker's step is the one caller to tell them apart, and the one that is {@code walked}; everything else wears by
     * one figure, through the overload after this one. First in the file, so a source test asking for {@code step}
     * reads this body.
     */
    private void step(Level world, int x, int y, int z, float amount, float faithful, boolean walked) {
        if (y < TrmtConfig.minY || y > TrmtConfig.maxY) return;
        if (!com.trmtgtnh.util.Worlds.loaded(world, x, y, z)) return;

        BlockState ground = com.trmtgtnh.util.Worlds.stateAt(world, x, y, z);

        // Snow more than one layer deep holds the feet up inside its own cell, so the step arrives
        // addressed to the snow rather than to the ground beneath - and a step addressed to snow is
        // dropped two lines below, because snow layers are not a wearing surface. That is why deep
        // snow has always been shelter, and why it was permanent and free. Step down one and let
        // the ground answer for itself. A single layer needs none of this: its collision box is of
        // no height at all, so the feet were already standing on the ground.
        if (TrmtConfig.snowCovers && y - 1 >= TrmtConfig.minY && SnowCover.isSnowLayer(ground)) {
            y--;
            ground = com.trmtgtnh.util.Worlds.stateAt(world, x, y, z);
        }

        // A carpet the same way, and always. It collides a sixteenth up at this version, so the
        // feet stand in its cell and the step arrived addressed to the carpet and was dropped: ground under a carpet
        // never wore from being walked on. 1.7.10's carpet has a collision box of no height, so the feet are on the
        // ground and the ground wears, the carpet sheltering nothing - only an opaque cube does, just below.
        if (y - 1 >= TrmtConfig.minY && isCarpet(ground)) {
            y--;
            ground = com.trmtgtnh.util.Worlds.stateAt(world, x, y, z);
        }

        SurfaceFamily base = SurfaceRegistry.familyOf(ground);
        if (base == null || !base.staged) return;
        amount = FaithfulProfile.amountFor(base, amount, faithful);
        if (amount <= 0f) return;

        // Something solid resting on top means this is not exposed ground any more.
        if (com.trmtgtnh.util.Worlds.isOpaque(world, x, y + 1, z)) return;

        // trmtr-api: the plugins' ground rules, then their listeners, once the ground here is known to wear and
        // to be open, and before anything is banked - the snow above included, so a refused square treads no snow.
        if (ApiHooks.asks()) {
            amount = ApiHooks.beforeWear(world, x, y, z, ground, amount);
            if (!(amount > 0f)) return;
            // A hook may have changed the ground; this step was for the block it was asked about.
            // The record is read below, after the hook, so one it forgot or pinned is seen as it is now.
            if (com.trmtgtnh.util.Worlds.stateAt(world, x, y, z) != ground) return;
        }
        boolean told = ApiHooks.listening();
        Wear wasWorn = told ? ApiHooks.wearAt(world, x, y, z) : null;

        // And snow lying on it takes the step in the ground's place, until it has been trodden
        // through. Above the store entirely, so a square under snow spends no record at all and a
        // snowfield cannot eat the budget a road across it will want.
        if (SnowCover.covers(world, x, y, z) && SnowCover.takes(world, x, y, z, amount)) return;

        ChunkErosionData data = ErosionStore.get()
            .getOrCreateChunk(ErosionStore.get().indexOf(world), x >> 4, z >> 4);
        int key = ErosionKey.packWorld(x, y, z);
        int now = nowSeconds(world);

        float resistance = SurfaceRegistry.resistanceOf(ground);
        // The chain this block's ground follows: its family's, or its own where a data file gives it one.
        ErosionChain.Chain chain = SurfaceRegistry.chainOf(ground);

        ErosionEntry entry = data.get(key);
        // Pinned ground takes no wear, however much is walked over it. Checked before the wear
        // is banked rather than before it is spent, so a pin does not quietly accumulate a debt
        // that lands the moment it is lifted.
        if (entry != null && entry.isFrozen()) return;
        if (entry == null) {
            if (data.size() >= TrmtConfig.maxEntriesPerChunk) return;
            entry = new ErosionEntry(base, drawThreshold(base, 0) * resistance, now);
            data.put(key, entry);
        } else {
            short before = entry.isVisible() ? entry.packState() : ErosionState.NONE;
            if (reseat(entry, chain)) {
                // Only moved because the chain moved. Tell the clients where it landed, or they
                // go on drawing a step this world no longer has.
                if (entry.packState() != before) TrmtNetwork.sendDelta(world, x, y, z, entry.packState());
                // A record made by a reinforcement, a ward or a demonstration holds a stand-in threshold,
                // because none of them can draw one, and one the heal sweep kept only for its protection
                // holds nought. Drawn here, the first time the square is walked on and before this step is
                // counted, with any wear it carries kept - and a record an earlier version saved that way is
                // put right the same way.
                if (entry.awaitsDraw()) {
                    float carried = entry.getWear();
                    entry.setAppearance(base, -1, drawThreshold(base, 0) * resistance);
                    entry.setWear(carried);
                }
            } else {
                // The block underneath changed into something from a different family. Whatever
                // wear it had described a surface that is no longer there.
                entry.retarget(base, drawThreshold(base, 0) * resistance, now);
                if (before != ErosionState.NONE) TrmtNetwork.sendDelta(world, x, y, z, ErosionState.NONE);
            }
        }

        entry.recordStep(amount, now);
        data.markDirty();
        ErosionStore.get()
            .markModified(world, x >> 4, z >> 4);

        // Carried rather than discarded, and looped rather than taken one gradation at a time.
        //
        // A footstep barely clears its threshold, so for traffic this is the same behaviour with
        // the rounding error taken out. For a single hard blow it is the difference between the
        // strength figure meaning something and meaning nothing: a charge worth twenty crossings
        // used to advance exactly one gradation out of sixteen and throw the other nineteen
        // crossings away, which is why a stick of dynamite left ground that looked untouched.
        // Kept so the plants standing here can be told a change of shade from the ground going out
        // from under them. The stored depth, not the drawn one: what is drawn depends on settings
        // this side of the question has no business reading.
        int sankFrom = entry.getSink();
        boolean moved = settle(chain, entry, resistance, FaithfulProfile.carriesSurplus(base, walked));
        if (moved) {
            TrmtNetwork.sendDelta(world, x, y, z, entry.packState());
            WearDrops.roll(world, x, y, z, base);
            // Last, and after the packet has gone. This is one of the few lines in the engine that edit
            // the world - ground wearing away and trampling are the others, and each is likewise done
            // last - and breaking a block runs neighbour updates through arbitrary mod code, so
            // everything this position needed of the engine is already done before that starts.
            // Outside the loop above rather than inside it, so a charge worth twenty crossings
            // knocks the plant down once rather than asking twenty times.
            GroundCover.breakAbove(world, x, y, z, true, entry.getSink() > sankFrom);
        } else if (GroundGivesWay.dueToGo(world, x, y, z, chain, entry)) {
            // Only on a tick that moved nothing. A single charge can carry a whole chain, and a
            // rule that fired in the same call would turn ground the blast deliberately spared
            // into a hole with no worn stage in between. Because the refusal above pins the wear
            // just past the end, the next call finds the same position with nothing left to
            // advance to and gives way then - one tick later, and visibly worn out first.
            GroundGivesWay.take(world, x, y, z, ground, data, key);
        }
        if (told) ApiHooks.changed(world, x, y, z, wasWorn, ApiHooks.wearAt(world, x, y, z));
    }

    /** Records wear at one position and advances its appearance if the threshold is met. */
    public void step(Level world, int x, int y, int z, float amount) {
        step(world, x, y, z, amount, amount, false);
    }

    /**
     * Takes every step along the chain the banked wear pays for, and answers whether any was taken. World-free, so it
     * is tried without a game.
     *
     * @param carry whether wear past a threshold goes on toward the next step. It does everywhere but on a walker's
     *              step over one of Faithful Mode's families, where the original's counter starts again from nought
     * at every stage change, so its passes round up stage by stage (0.9.229;
     *              {@link FaithfulProfile#carriesSurplus})
     */
    boolean settle(SurfaceFamily base, ErosionEntry entry, float resistance, boolean carry) {
        return settle(ErosionChain.of(base), entry, resistance, carry);
    }

    /** As above, along the chain the block follows: its family's, or its own. */
    boolean settle(ErosionChain.Chain chain, ErosionEntry entry, float resistance, boolean carry) {
        boolean moved = false;
        int guard = chain.length() + 1;
        while (entry.thresholdReached() && guard-- > 0) {
            float surplus = entry.getWear() - entry.effectiveThreshold();
            // False means the chain is finished; advance has already pinned the wear at the
            // threshold, and looping again would spin on a position that cannot move.
            if (!advance(chain, entry, resistance)) break;
            entry.setWear(carry ? surplus : 0f);
            moved = true;
        }
        return moved;
    }

    /**
     * Places every record of a chunk whose records sit on the other chains - Faithful Mode was switched while it was
     * loaded, or while it was saved - on the chains in force, each at the same fraction of its run as on the chain it
     * was placed on ({@link ErosionChain#placeAcross}), then records that the chunk is placed. A state
     * both chains hold is read on the chain it was earned on, so it keeps its fraction rather than its layer. A record
     * whose state was not on the chain it was placed on is left to {@link #reseat}, as before. Called by the store
     * before anything reads the chunk, so it is placed once, whole. Server only. The chunk in hand, never asked of the
     * level, as the catch-up reads it ({@code ErosionStore.chunkLoaded}): a chunk being loaded is not one the level
     * answers for yet.
     */
    public void placeChunk(Level world, LevelChunk chunk, ChunkErosionData data) {
        if (world == null || chunk == null || data == null) return;
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;
        byte from = data.placedOn();
        // First, so a read made while placing (a packet's own lookup) finds the chunk already placed.
        data.setPlacedOn(ErosionChain.placing());
        if (data.isEmpty()) return;
        boolean moved = false;
        for (int key : data.keys()) {
            ErosionEntry entry = data.get(key);
            if (entry == null || !entry.isVisible()) continue;
            int localX = ErosionKey.localX(key);
            int localZ = ErosionKey.localZ(key);
            int y = ErosionKey.y(key);
            ErosionChain.Chain chain = SurfaceRegistry.chainOf(com.trmtgtnh.util.Worlds.stateAt(chunk, localX, y, localZ));
            int at = chain.placeAcross(from, entry.getFamily(), entry.getStage(), entry.getSink());
            if (at < 0) continue;
            int capped = chain.cappedLength();
            if (capped > 0 && at >= capped) at = capped - 1;
            SurfaceFamily appearance = chain.familyAt(at);
            int stage = chain.stageAt(at);
            if (appearance == null || stage < 0) continue;
            short before = entry.packState();
            float carried = entry.getWear();
            entry.setAppearance(appearance, stage, entry.getThreshold());
            entry.setSink(chain.sinkAt(at));
            entry.setWear(carried);
            if (entry.packState() != before) {
                moved = true;
                TrmtNetwork.sendDelta(world, (chunkX << 4) + localX, y, (chunkZ << 4) + localZ, entry.packState());
            }
        }
        data.markDirty();
        // The game's own chunk as well: the store writes a chunk's records when the game saves the
        // chunk, and a chunk nothing else changed is skipped by an autosave and at shutdown, so a placement made only
        // by switching Faithful Mode was lost on a restart and the records came back on the chains they had left.
        // The chunk in hand, never asked of the level: see ErosionStore.markModified.
        if (moved) chunk.setUnsaved(true);
    }

    /**
     * The store's way in ({@link ErosionStore.Placing}): a loaded chunk's records found on the other chains when they
     * are next asked for, placed if the server holds the chunk whole. Asked of the chunk source without waiting
     * ({@code getChunkNow}), so a chunk still being made is left to be placed as it arrives.
     */
    public void placeChunk(long key, ChunkErosionData data) {
        net.minecraft.server.MinecraftServer server = com.trmtgtnh.Trmt.runningServer();
        if (server == null) return;
        net.minecraft.resources.ResourceLocation name = ErosionStore.get()
            .levelNameOf(ErosionStore.levelIndexOf(key));
        if (name == null) return;
        Level world = server.getLevel(
            net.minecraft.resources.ResourceKey.create(net.minecraft.core.Registry.DIMENSION_REGISTRY, name));
        if (world == null || world.isClientSide()) return;
        LevelChunk chunk = world.getChunkSource()
            .getChunkNow(ErosionStore.chunkXOf(key), ErosionStore.chunkZOf(key));
        if (chunk != null) placeChunk(world, chunk, data);
    }

    /**
     * Puts an entry back on its chain when the chain has moved under it.
     *
     * <p>
     * Two things can make a stored appearance stop being a step on the ground's chain, and they
     * want opposite treatment. The ground may genuinely have become something else - vanilla
     * spreading grass over dirt - in which case the wear described a surface that is not there and
     * has to go. Or the chain may have been rebuilt from changed settings, in which case the wear
     * is perfectly real and only its address has gone stale. Telling them apart is what
     * {@link ErosionChain#nearestIndex} is for: it will only place a record among steps drawn as
     * the same appearance, so the first case still finds nothing.
     *
     * <p>
     * Progress toward the next step is carried across rather than reset. It was earned under the
     * old numbers and the new threshold is the only thing that has changed about what it buys.
     *
     * <p>
     * The chain is the block's own where a data file gives it one, so a record on a block whose list changed -
     * given one, changed, or taken away - is placed on the chain it follows now by the same rules: at its own depth and
     * the nearest layer, showing what that chain shows there.
     *
     * @return false when this entry does not belong to this surface at all and should be dropped
     */
    static boolean reseat(ErosionEntry entry, ErosionChain.Chain chain) {
        if (!entry.isVisible()) return entry.getFamily() == chain.base;
        if (chain.indexOf(entry.getFamily(), entry.getStage(), entry.getSink()) >= 0) return true;

        // Asked in this order deliberately. A record showing a surface this one is configured to
        // wear through into is answered at its own depth first, because that is the case where the
        // chain has been reshaped under ground that is otherwise exactly what it says it is -
        // switching the successor runs on or off, or changing what a family becomes. Only when
        // there is no step at that depth at all does the coarser search run, and only when the
        // appearance has never belonged to this base is the record given up as somebody else's.
        int near = chain.reseatIndex(entry.getFamily(), entry.getStage(), entry.getSink());
        if (near < 0) near = chain.nearestIndex(entry.getFamily(), entry.getStage(), entry.getSink());
        if (near < 0) return false;
        // Held to what this world currently lets ground reach, so a lowered ceiling brings deep
        // ground up to the new limit instead of leaving it past a line nothing can cross.
        int capped = chain.cappedLength();
        if (capped > 0 && near >= capped) near = capped - 1;

        SurfaceFamily appearance = chain.familyAt(near);
        int stage = chain.stageAt(near);
        if (appearance == null || stage < 0) return false;

        float carried = entry.getWear();
        entry.setAppearance(appearance, stage, entry.getThreshold());
        entry.setSink(chain.sinkAt(near));
        entry.setWear(carried);
        return true;
    }

    /** True when this entry's appearance is still a position on the chain the block follows. */
    private static boolean belongsTo(ErosionEntry entry, ErosionChain.Chain chain) {
        if (!entry.isVisible()) return entry.getFamily() == chain.base;
        return chain.indexOf(entry.getFamily(), entry.getStage(), entry.getSink()) >= 0;
    }

    /**
     * Moves one step along the chain. Returns true when the visible appearance changed and
     * clients need telling.
     */
    private boolean advance(ErosionChain.Chain chain, ErosionEntry entry, float resistance) {
        int index = entry.isVisible() ? chain.indexOf(entry.getFamily(), entry.getStage(), entry.getSink()) : -1;
        int next = index + 1;
        if (next >= chain.cappedLength()) {
            // As worn as this world lets it get. Hold wear at the threshold rather than letting
            // it run away, so the moment traffic stops the healing clock starts from a known
            // point - and so lowering the ceiling later does not hand back a banked debt.
            //
            // One threshold further when ground is allowed to wear away entirely, because that is
            // the margin the rule is built on: a square has to be worn a whole phase past the end
            // of its run before it goes, which is both the grace an older save needs and what
            // stops one hard blow taking untouched ground to a hole inside a single tick. Still
            // bounded, so the debt cannot run away either way.
            float ceiling = TrmtConfig.groundWearsAway ? entry.effectiveThreshold() * 2f : entry.effectiveThreshold();
            if (entry.getWear() > ceiling) entry.setWear(ceiling);
            return false;
        }
        SurfaceFamily appearance = chain.familyAt(next);
        int stage = chain.stageAt(next);
        if (appearance == null) return false;
        entry.setAppearance(appearance, stage, drawThreshold(chain.pace(appearance), next) * resistance);
        entry.setSink(chain.sinkAt(next));
        return true;
    }

    /**
     * Draws a fresh threshold, unscaled, for a gradation at this point along its run.
     *
     * <p>
     * A per-position random draw, which is what keeps path edges ragged rather than geometric,
     * times whatever the family's curve asks for at that point. The speed multiplier is applied
     * where the threshold is compared against rather than here, so that changing the speed moves
     * ground that already exists; the curve is applied here for the opposite reason, because it
     * belongs to the gradation being priced and not to the moment somebody walks on it.
     *
     * <p>
     * Measured against the whole chain rather than against what a wear ceiling allows. A ceiling
     * shortens what ground can reach and must not reshape what the reachable part costs, or
     * lowering it would silently make the early gradations dearer.
     *
     * @param index which gradation this threshold is for, nought being ground nobody has touched
     */
    private float drawThreshold(SurfaceFamily family, int index) {
        FamilySettings settings = TrmtConfig.family(family);
        if (settings == null) return 1f;
        float min = settings.scaledMin();
        float max = settings.scaledMax();
        float drawn = max <= min ? Math.max(min, 0.01f) : min + random.nextFloat() * (max - min);
        float shaped = drawn * settings.costCurve.at(index, ErosionChain.length(family));
        return shaped < 0.01f ? 0.01f : shaped;
    }

    // ------------------------------------------------------------------
    // Healing
    // ------------------------------------------------------------------

    /**
     * Applies everything a chunk missed while it was unloaded, then tells any watching clients what the
     * chunk looks like now - at the end of the tick.
     *
     * <p>
     * At the end of the tick rather than here, because here is too early to know who is watching. A
     * chunk loaded from disk in the background is announced while the players waiting for it already
     * count as watching it and have not been sent it; later in the same tick they are queued for it,
     * and stop counting until it goes out. Sent from here, the wear reached a client with no chunk to
     * put it on, and every change made before the chunk itself arrived - a square healing, a block
     * broken, somebody mending - was refused for that player as not watched. The client painted the
     * wear it had been handed first, a rut the server no longer had, for as long as it kept the chunk.
     * By the end of the tick those players are queued, so they are left to the watch event, which sends
     * the chunk as it stands when it actually arrives.
     */
    public void catchUpChunk(final Level world, LevelChunk arriving, ChunkErosionData data) {
        final int chunkX = arriving.getPos().x;
        final int chunkZ = arriving.getPos().z;
        // trmtr-api: this runs inside the chunk's load, so a change made here is held for the server's next tick, when
        // the chunk is whole, and no rule is asked (API.md, "Chunk loading"). Told here, a listener reading the block
        // it was told about waited for ever on the thread that was to finish the chunk.
        ApiHooks.enterLoad();
        try {
            // Placed on the chains in force before anything else reads it: a chunk saved before Faithful Mode was
            // switched comes back on the chains it was saved on. The chunk as it arrived, as below.
            if (world != null && !world.isClientSide() && data.placedOn() != ErosionChain.placing()) {
                placeChunk(world, arriving, data);
            }
            // No per-position deltas here: the whole chunk goes out afterwards, and for a chunk that has been
            // away for months that is one packet instead of hundreds. The chunk as it arrived, never asked of the
            // level: see ErosionStore.chunkLoaded.
            healChunk(world, arriving, data, false);
        } finally {
            ApiHooks.leaveLoad();
        }
        if (world == null || world.isClientSide()) return;
        final int dimension = ErosionStore.get().indexOf(world);
        com.trmtgtnh.util.MainThread.onServer(new Runnable() {

            @Override
            public void run() {
                // Looked up again rather than carried, so what goes out is the chunk as it stands then.
                ChunkErosionData now = ErosionStore.get()
                    .getChunk(dimension, chunkX, chunkZ);
                if (now != null) TrmtNetwork.sendChunkToWatchers(world, chunkX, chunkZ, now);
            }
        });
    }

    /**
     * Walks a chunk's entries and heals each by the elapsed world time.
     *
     * <p>
     * Reads block state from the {@link LevelChunk} directly rather than through the world,
     * because this runs during chunk load, when the world may not yet answer for these
     * coordinates.
     */
    public void healChunk(Level world, int chunkX, int chunkZ, ChunkErosionData data, boolean notifyClients) {
        // The master switch as well: off, every record is kept as it stands, and a chunk arriving was being caught up
        // while the loaded ones stood still. Its time is not lost - the records keep their clocks,
        // and the first sweep once the switch is on again heals what they are owed.
        if (!TrmtConfig.enabled || !TrmtConfig.healingEnabled || data.isEmpty()) return;
        // The sweep's path: a chunk it has already found loaded and full, so the level answers at once.
        healChunk(world, world.getChunk(chunkX, chunkZ), data, notifyClients);
    }

    /** The same, for a chunk in hand - the one arriving, during its load, when the level must not be asked for it. */
    private void healChunk(Level world, LevelChunk chunk, ChunkErosionData data, boolean notifyClients) {
        if (!TrmtConfig.enabled || !TrmtConfig.healingEnabled || data.isEmpty()) return;
        if (chunk == null) return;
        int chunkX = chunk.getPos().x;
        int chunkZ = chunk.getPos().z;

        int now = nowSeconds(world);
        // Read once for the whole chunk, because rain falls on all of it at once. A position the
        // rain cannot actually reach is refused separately, below.
        int wetAllowance = Weather
            .allowance(world, ErosionStore.chunkKey(ErosionStore.get().indexOf(world), chunkX, chunkZ));
        // Asked once for the whole chunk as well, because a discount nobody in it can earn
        // is not worth asking about per position: the per-position test costs a sky lookup
        // and a biome lookup, and a chunk can hold three thousand records.
        boolean maybeRaining = world.isRaining() && world.dimensionType()
            .hasSkyLight();
        // trmtr-api: the listeners are told once the sweep is done with the chunk's records, never in the middle of
        // it, because a listener may forget, pin or wear any of them.
        ApiHooks.Changes changes = ApiHooks.listening() ? new ApiHooks.Changes() : null;
        int[] keys = data.keys();
        for (int key : keys) {
            ErosionEntry entry = data.get(key);
            if (entry == null) continue;

            int elapsed = now - entry.getLastTouchedSeconds();
            if (elapsed <= 0) continue;

            int localX = ErosionKey.localX(key);
            int localZ = ErosionKey.localZ(key);
            int y = ErosionKey.y(key);

            int x = (chunkX << 4) + localX;
            int z = (chunkZ << 4) + localZ;

            BlockState ground = com.trmtgtnh.util.Worlds.stateAt(chunk, localX, y, localZ);
            // A block in a piston's grip, its record already carried onto the square it is landing on (PistonWear):
            // left alone until it lands, a moment later, or the test below would read it as ground that had gone.
            if (ground.is(Blocks.MOVING_PISTON)) continue;
            SurfaceFamily base = SurfaceRegistry.familyOf(ground);
            // Its own chain where a data file gives the block one: a record on a block whose list changed since
            // it was made is placed on the chain it follows now, here at the load and at every sweep.
            ErosionChain.Chain chain = SurfaceRegistry.chainOf(ground);

            // A record whose step the chain no longer has is put back on the nearest one it does
            // have before any of this, because a rebuilt chain is not a changed surface and used
            // to be read as one - which made every edit to the wear settings a silent deletion of
            // every worn path in the world at the next chunk load.
            if (base != null && base.staged && entry.isVisible()) {
                short seated = entry.packState();
                if (reseat(entry, chain) && entry.packState() != seated) {
                    data.markDirty();
                    if (notifyClients) TrmtNetwork.sendDelta(world, x, y, z, entry.packState());
                }
            }

            // A plant's or a leaf's trample tally, still on the block it was counted against. Taken
            // out ahead of the test below, which reads every family without gradations as a surface
            // that has gone: that test used to delete each tally at the first sweep after it was
            // counted, so nothing short of a stampede inside ten seconds ever broke anything.
            // A plant Faithful Mode tramples by its list stands as a plant here, whatever family it otherwise has.
            if (isTally(entry, base)
                || base == null && isTally(entry, trampledAs(ground, SurfaceFamily.VEGETATION))) {
                // Faded without marking the chunk for saving: the fade is a straight line from the last
                // crossing, so one that is never written is worked out again, to the same figure, next
                // time. Marking it would rewrite every chunk holding a tally on every autosave for as
                // long as the tally lasted, meadows and forests with no worn ground in them included.
                if (TrampleTally.fade(entry, now, FaithfulProfile.wearDecayPerDay(base))) data.markDirty();
                if (entry.isPrunable()) data.remove(key);
                // No packet: invisible before and after. And no weather lookups, which a tally never reads.
                continue;
            }

            if (base == null || !base.staged || !belongsTo(entry, chain)) {
                // The ground is no longer the surface this entry described. Drop it, and tell
                // anyone still showing it so the overlay comes off now rather than on reload.
                boolean wasVisible = entry.isVisible();
                // trmtr-api: the record as it was, for the listeners, before it is stripped or dropped.
                Wear dropped = wasVisible && changes != null ? ApiHooks.wearOf(entry, chain) : null;
                if (entry.getReinforce() > 0 || entry.getWard() != 0) {
                    // Except what it carries for the position rather than for the surface: a
                    // reinforcement or a spawn ward. Strip the stale wear so no ghost is drawn, and
                    // keep the rest. A ward was missing from this test, and a ward is exactly what
                    // somebody puts on a floor that is not a wearing surface at all - brick, planks,
                    // a stone slab - so every ward of that kind was deleted by the first sweep after
                    // it was paid for. Marked dirty only when something was actually stripped, or a
                    // record with nothing left to strip is rewritten on every sweep for ever.
                    boolean stale = wasVisible || entry.getWear() > 0f || entry.getSink() != 0;
                    entry.setAppearance(entry.getFamily(), -1, 0f);
                    entry.setSink(0);
                    entry.setWear(0f);
                    if (stale) {
                        data.markDirty();
                        // And the game's chunk, or no save but the unload one writes it: leaving the world kept the
                        // stripped wear on disk, and the reopened world had it back.
                        chunk.setUnsaved(true);
                    }
                    if (wasVisible && notifyClients) TrmtNetwork.sendDelta(world, x, y, z, ErosionState.NONE);
                    if (dropped != null) changes.add(x, y, z, dropped, null);
                    continue;
                }
                data.remove(key);
                // The game's chunk marked for saving as well, or the drop lives only in memory: every save but the
                // unload one asks the chunk's own flag, so leaving the world skipped the chunk and the record came
                // back with it. The chunk in hand, as the load's sweep has no other.
                chunk.setUnsaved(true);
                if (wasVisible && notifyClients) TrmtNetwork.sendDelta(world, x, y, z, ErosionState.NONE);
                if (notifyClients) dropLight(world, x, y, z, entry);
                if (dropped != null) changes.add(x, y, z, dropped, null);
                continue;
            }

            // Deliberately below the mismatch drop above: a pin holds a position against time,
            // not against its own surface being replaced by something the chain no longer has a
            // step for, which nothing else would ever clean up.
            if (entry.isFrozen()) continue;

            // Minus one is "as many as the days can afford", which is what every family that
            // is not waiting for weather has always had.
            int cap = -1;
            if (Weather.waitsForWeather(base, world)) {
                cap = Weather.fallingOn(world, x, y, z, base) ? wetAllowance : 0;
            }

            // A discount on the price, for a family that is not already being paid by the rain
            // through the meter above. Cheapening a gated family as well would be paying for one
            // storm twice. Note that with the whole weather mechanism switched off nothing is
            // gated, so everything becomes eligible - which is right, and looks enough like an
            // oversight to be worth saying.
            boolean wet = maybeRaining && cap < 0 && Weather.fallingOn(world, x, y, z, base);

            short before = entry.isVisible() ? entry.packState() : ErosionState.NONE;
            Wear wasWorn = changes != null ? ApiHooks.wearOf(entry, chain) : null;
            // What Faithful Mode's three ask of the world as the original asked it, asked here so heal reads
            // no block: whether nothing worn is around, whether something that occludes stands on the square, and
            // whether a block may be written - only by the sweep, over plain dirt that is still plain dirt.
            HealWork work = new HealWork(
                notifyClients && (base != SurfaceFamily.DIRT || plainDirt(ground)),
                FaithfulProfile.healsFasterAlone(base) && isolated(world, x, y, z),
                FaithfulProfile.healsWhenCovered(base) && occluded(chunk, localX, y, localZ),
                random,
                ground.getBlock() == Blocks.GRASS_BLOCK);
            if (!heal(entry, chain, elapsed, now, cap, wet, SurfaceRegistry.resistanceOf(ground), work)) continue;
            // Worn plain dirt healed into grass is a grass square from here on: the record is on grass's chain.
            if (work.toGrass) {
                base = SurfaceFamily.GRASS;
                chain = ErosionChain.of(base);
            }
            // Covered grass worn to earth went back to dirt: a dirt square from here on, and told of as one.
            if (work.toDirt) {
                base = SurfaceFamily.DIRT;
                chain = ErosionChain.of(base);
            }

            data.markDirty();
            // The chunk in hand, never asked of the level: see ErosionStore.markModified.
            chunk.setUnsaved(true);
            short after = entry.isVisible() ? entry.packState() : ErosionState.NONE;
            if (entry.isPrunable()) data.remove(key);
            // Healing that only bled off partial wear changes nothing anyone can see, so the
            // packet is sent on a change of appearance rather than on any change at all.
            if (notifyClients && after != before) TrmtNetwork.sendDelta(world, x, y, z, after);
            if (changes != null) changes.add(x, y, z, wasWorn, ApiHooks.wearOf(entry, chain));
            // The world last, once the record is settled, because a block written runs neighbour updates through
            // other mods' code. The dirt becomes the grass its record now belongs to; short grass on turf that healed.
            if (work.toGrass) world.setBlock(new BlockPos(x, y, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            if (work.toDirt) world.setBlock(new BlockPos(x, y, z), Blocks.DIRT.defaultBlockState(), 3);
            if (work.sprout) sprout(world, x, y, z);
        }
        if (changes != null) changes.tell(world);
    }

    /**
     * Puts a record of worn plain dirt's first stage on grass's chain at its bare earth: the one step by which Faithful
     * Mode's dirt becomes grass. Shared by the heal and by Faithful bone meal, so a mend and a heal of the
     * same square land on the same stage; the caller makes the block a grass block once the record is settled.
     */
    void intoGrass(ErosionEntry entry, float resistance) {
        int earth = FaithfulHeal.bareEarth();
        SurfaceFamily appearance = ErosionChain.familyAt(SurfaceFamily.GRASS, earth);
        entry.setAppearance(
            appearance,
            ErosionChain.stageAt(SurfaceFamily.GRASS, earth),
            drawThreshold(ErosionChain.pace(SurfaceFamily.GRASS, appearance), earth) * resistance);
        entry.setSink(ErosionChain.sinkAt(SurfaceFamily.GRASS, earth));
    }

    /**
     * Whether a mend that walks the healing chain takes this square into grass: worn plain dirt's first stage, where
     * Faithful Mode's heal goes on into grass ({@link FaithfulProfile#healsIntoGrass}), on a block that is still plain
     * dirt, as the sweep asks before it writes one. Package-visible so the rule is tried without a world.
     */
    static boolean mendsIntoGrass(boolean healChain, SurfaceFamily base, int index, boolean plainDirt) {
        return healChain && plainDirt && FaithfulProfile.healsIntoGrass(base, index);
    }

    /** Plain dirt: the block worn plain dirt healing into grass must still be, to be made grass. */
    private static boolean plainDirt(BlockState state) {
        return state != null && state.getBlock() == Blocks.DIRT;
    }

    /**
     * Whether no worn ground is on any of the twelve squares around this one (the original's isolation),
     * read from the store's loaded chunks alone: a chunk the store does not hold counts as nothing worn, and nothing is
     * ever loaded or generated to ask.
     */
    public static boolean isolated(final Level world, final int x, final int y, final int z) {
        final int dimension = ErosionStore.get().indexOf(world);
        return FaithfulHeal.isolated((dx, dy, dz) -> {
            int up = y + dy;
            if (!com.trmtgtnh.util.Heights.holds(world, up)) return false;
            ChunkErosionData data = ErosionStore.get()
                .getChunk(dimension, (x + dx) >> 4, (z + dz) >> 4);
            if (data == null) return false;
            ErosionEntry held = data.get(ErosionKey.packWorld(x + dx, up, z + dz));
            return held != null && held.isVisible();
        });
    }

    /**
     * Whether the block on this square occludes, which heals Faithful Mode's ground at once (the original's
     * {@code canOcclude}), asked the same way: {@code BlockState.canOcclude()}, which this edition's blocks answer from
     * their own properties on a server and a client alike, so glass, leaves, a plant or water never cover, while a
     * carpet or a snow layer, built without noOcclusion(), does. Read from the chunk, as the rest of the sweep reads
     * it.
     */
    private static boolean occluded(LevelChunk chunk, int localX, int y, int localZ) {
        if (y >= com.trmtgtnh.util.Heights.top(chunk)) return false;
        return com.trmtgtnh.util.Worlds.stateAt(chunk, localX, y + 1, localZ)
            .canOcclude();
    }

    /**
     * Short grass on a square whose worn turf healed a stage (the original's 5%), where the square above is
     * air and short grass could stand there; the original's {@code grass} of this edition.
     */
    private static void sprout(Level world, int x, int y, int z) {
        BlockPos above = new BlockPos(x, y + 1, z);
        if (y >= com.trmtgtnh.util.Heights.top(world) || !world.isEmptyBlock(above)) return;
        BlockState shortGrass = Blocks.GRASS.defaultBlockState();
        if (!shortGrass.canSurvive(world, above)) return;
        world.setBlock(above, shortGrass, 3);
    }

    /**
     * Rolls one entry back by however much time has passed.
     *
     * <p>
     * Partial wear bleeds off first, then whole stages, and whatever time is left over is
     * banked into the entry's clock so healing is continuous rather than resetting on every
     * check. Returns true when anything changed.
     */
    /**
     * @param stageCap   how many gradations this entry may be given back on this pass, or -1 for as
     *                   many as its banked days can afford. Nought means nothing at all is paid and,
     *                   crucially, nothing is spent either - the clock is left exactly where it was,
     *                   so a dry spell delays recovery instead of consuming it.
     * @param wet        whether rain is falling on this square, which buys a discount on the price of
     *                   a gradation and on the rate partial wear bleeds away. Applied to the price
     *                   and never to the clock: the leftover days are banked back into the record in
     *                   the units they were counted in, so cheapening those instead would write
     *                   in-game time that never elapsed into the position every time it rained.
     * @param resistance the square's block resistance, which every threshold written here is multiplied
     *                   by exactly as wearing multiplies its own. Left out, a square healed back to
     *                   pristine and kept for a reinforcement or a ward held an unscaled draw that was
     *                   never drawn again, so on a resistant block - a grass path at eight - the paid-for
     *                   protection wore into its first gradation about eight times sooner than the
     *                   unprotected square beside it; and a partial heal left every resistant square
     *                   wearing back up at the unscaled price.
     * @param work       what the sweep read of the world for Faithful Mode's healing, and where heal leaves it the
     *                   blocks to write: package-visible, with this, so the rules are tried without a world.
     */
    boolean heal(ErosionEntry entry, ErosionChain.Chain chain, int elapsedSeconds, int now, int stageCap, boolean wet,
        float resistance, HealWork work) {
        // Back down the chain the block follows: its family's, or its own where a data file gives it one.
        SurfaceFamily base = chain.base;
        // Faithful Mode's covered ground, back at once, ahead of the weather and the heal switches: the original turned
        // an eroded block into its vanilla block the moment anything that occludes stood on it. The sweep
        // asks the world whether it is covered and whether the base heals so; heal only acts on the answer.
        if (work.covered && entry.isVisible()) {
            // Grass worn to earth goes back to the dirt it shows, as the original's covered eroded_dirt became dirt
            // (the director's reading of 's departure 2): the record says dirt and the sweep makes the block
            // dirt, so it is done by the sweep alone; at a chunk's catch-up it waits, as it was.
            boolean toDirt = work.grassBlock && FaithfulProfile.coveredToDirt(
                base,
                chain.indexOf(entry.getFamily(), entry.getStage(), entry.getSink()));
            if (toDirt && !work.mayWrite) return false;
            SurfaceFamily ground = toDirt ? SurfaceFamily.DIRT : base;
            entry.setAppearance(ground, -1, drawThreshold(ground, 0) * resistance);
            entry.setWear(0f);
            entry.setSink(0);
            entry.setLastTouchedSeconds(now);
            work.toDirt = toDirt;
            return true;
        }
        if (stageCap == 0) return false;

        double daysLeft = elapsedSeconds / (double) SECONDS_PER_DAY;
        if (daysLeft <= 0) return false;

        boolean changed = false;

        // 1. Bleed off progress toward the next stage.
        double decayPerDay = FaithfulProfile.wearDecayPerDay(base) * entry.effectiveThreshold();
        // The partial bleed as well as the whole gradations, or rain would visibly do
        // nothing to a lightly used path, which is most of what anybody is looking at.
        if (wet) decayPerDay *= wetFactor(base, entry.getFamily());
        if (decayPerDay > 0 && entry.getWear() > 0f) {
            double daysToZero = entry.getWear() / decayPerDay;
            if (daysLeft < daysToZero) {
                entry.setWear((float) (entry.getWear() - decayPerDay * daysLeft));
                entry.setLastTouchedSeconds(now);
                return true;
            }
            entry.setWear(0f);
            daysLeft -= daysToZero;
            changed = true;
        }

        // 2. Step whole stages back down the chain.
        int given = 0;
        while (entry.isVisible()) {
            if (stageCap >= 0 && given >= stageCap) break;
            // One of Faithful Mode's three with its healing switched off stays as it is, as the original's
            // deErosion toggles leave it. Asked each step, because plain dirt healed into grass heals on as grass.
            if (!FaithfulProfile.heals(base)) break;
            int index = chain.indexOf(entry.getFamily(), entry.getStage(), entry.getSink());
            // Priced by the ground rather than by the picture, the same way wearing is. A stone
            // road showing the grit it shed would otherwise recover at grit's rate, which turns
            // the hundred and forty-four in-game days an abandoned one takes into about sixty.
            FamilySettings settings = TrmtConfig.family(chain.pace(entry.getFamily()));
            // Faithful Mode's three by the stage's own days, as the original read them, half when nothing worn is
            // around; every other family by its one figure.
            double cost = FaithfulProfile
                .healDays(base, index, work.isolated, settings == null ? Double.MAX_VALUE : settings.scaledHealDays());
            if (wet && settings != null && FaithfulProfile.rainMends(base)) cost /= atLeastOne(settings.wetRecoverySpeed);
            // Asked of HealBank rather than compared here, so a remainder the arithmetic has left a hair
            // short of the price pays for it. Compared exactly, a catch-up owing four gradations of snow was
            // refused the fourth, and ground waiting on the weather then waited for the next metered one.
            if (!HealBank.affords(daysLeft, cost)) break;

            if (FaithfulProfile.healsIntoGrass(base, index)) {
                // Worn plain dirt heals into grass, as the original's 0.5.1 did: the block becomes a grass block
                // and the record goes on from grass's bare earth, at grass's days. A block written, so only by the
                // sweep over a loaded chunk; at a chunk's catch-up it waits, its days kept, for the sweep.
                if (!work.mayWrite) break;
                daysLeft -= cost;
                base = SurfaceFamily.GRASS;
                chain = ErosionChain.of(base);
                intoGrass(entry, resistance);
                work.toGrass = true;
                given++;
                changed = true;
                continue;
            }

            daysLeft -= cost;
            // Short grass on worn turf going back a stage, at the original's 5%; planted by the sweep, which alone
            // may write a block.
            if (work.mayWrite && FaithfulProfile.sprouts(base, index, work.dice.nextDouble())) work.sprout = true;
            if (index <= 0) {
                // Back to pristine. Leaving the entry empty lets the store prune it, which is
                // how a healed chunk sheds its NBT tag entirely. Drawn with the resistance, because a
                // record kept for its protection holds this draw as real and is never drawn for again.
                entry.setAppearance(base, -1, drawThreshold(base, 0) * resistance);
                entry.setWear(0f);
                entry.setSink(0);
            } else {
                SurfaceFamily appearance = chain.familyAt(index - 1);
                int stage = chain.stageAt(index - 1);
                if (appearance == null) break;
                entry.setAppearance(
                    appearance,
                    stage,
                    drawThreshold(chain.pace(appearance), index - 1) * resistance);
                // Recovering fills a rut back in as well as growing its cover back.
                entry.setSink(chain.sinkAt(index - 1));
            }
            given++;
            changed = true;
        }

        // 3. Bank the remainder so no partial progress is lost between checks. Whatever the meter
        // would not let this pass hand over stays here, which is what makes the debt survive a
        // drought rather than evaporate during one. Rounded in HealBank rather than cast here: the
        // division and subtractions above leave a remainder that should be whole a hair short of it,
        // and a cast dropped the second, most often over ground that had paid for nothing at all.
        entry.setLastTouchedSeconds(now - HealBank.bankedSeconds(daysLeft, elapsedSeconds));
        return changed;
    }

    /** The heal above, back down the family's chain. */
    boolean heal(ErosionEntry entry, SurfaceFamily base, int elapsedSeconds, int now, int stageCap, boolean wet,
        float resistance, HealWork work) {
        return heal(entry, ErosionChain.of(base), elapsedSeconds, now, stageCap, wet, resistance, work);
    }

    /**
     * What one record's heal may do beyond the record, and what it leaves the sweep to do to the world (Faithful Mode's
     * healing). Asked of the world by {@link #healChunk} before {@link #heal}, so {@code heal} itself never
     * reads a block and is tried without a world.
     */
    static final class HealWork {

        /**
         * Whether this pass may change blocks: the sweep, over a chunk the server holds loaded. Never a chunk's
         * catch-up as it loads, when the world may not answer for it yet; a step that needs a block changed waits,
         * banked, for the sweep.
         */
        final boolean mayWrite;

        /** Whether no worn ground is around the square (the original's isolation), which halves Faithful days. */
        final boolean isolated;

        /** Whether something that occludes stands on the square, which heals Faithful ground at once. */
        final boolean covered;

        /** The roll for short grass. */
        final Random dice;

        /** Set when worn plain dirt healed into grass: the sweep makes the block a grass block. */
        boolean toGrass;

        /** Set when a step back from worn turf rolled short grass: the sweep plants it if the square above is air. */
        boolean sprout;

        /**
         * Whether the square's block is this edition's own grass block, so covered grass worn to earth may be made
         * its dirt. Another mod's grass has no dirt of this edition's to go back to, and goes back to its own grass.
         */
        final boolean grassBlock;

        /** Set when covered grass worn to earth went back to dirt, as the original's did: the sweep makes it dirt. */
        boolean toDirt;

        HealWork(boolean mayWrite, boolean isolated, boolean covered, Random dice) {
            this(mayWrite, isolated, covered, dice, true);
        }

        HealWork(boolean mayWrite, boolean isolated, boolean covered, Random dice, boolean grassBlock) {
            this.mayWrite = mayWrite;
            this.isolated = isolated;
            this.covered = covered;
            this.dice = dice;
            this.grassBlock = grassBlock;
        }
    }

    /**
     * A recovery multiplier that can only ever help.
     *
     * <p>
     * Its own guard rather than the config's package-private one, and the floor is one rather than
     * anything above nought: a discount that could slow recovery would be a gate wearing a
     * discount's name, which is the whole distinction this feature turns on.
     */
    private static double atLeastOne(float rate) {
        return rate < 1f ? 1d : rate;
    }

    /**
     * How much faster rain mends this position, priced by the ground rather than by the picture.
     *
     * <p>
     * The same rule the cost beside it follows: a stone road showing the grit it shed recovers at
     * stone's rate, so it takes stone's view of the weather too.
     */
    private static double wetFactor(SurfaceFamily base, SurfaceFamily appearance) {
        FamilySettings paced = TrmtConfig.family(ErosionChain.pace(base, appearance));
        return paced == null ? 1.0d : atLeastOne(paced.wetRecoverySpeed);
    }

    /**
     * Periodic healing pass over chunks that have stayed loaded long enough to need one.
     *
     * <p>
     * One slice for the whole server, each chunk healed in its own world. The slice used to be
     * taken once per world and filtered down to that world, which moved one shared cursor on as
     * many times as there are dimensions and handed each world a window mostly made of other
     * worlds' chunks. Once more chunks were loaded than one pass takes, some of them fell into
     * the wrong world's window every single time and never healed for as long as they stayed
     * loaded - which is precisely the ground around a base.
     */
    public void sweep() {
        List<Long> slice = ErosionStore.get()
            .nextSweepSlice(TrmtConfig.sweepChunksPerPass);
        for (Long boxed : slice) {
            long chunkKey = boxed.longValue();
            Level world = Levels.byKey(chunkKey);
            if (world == null) continue;
            ChunkErosionData data = ErosionStore.get()
                .getChunk(chunkKey);
            if (data == null || data.isEmpty()) continue;

            int chunkX = ErosionStore.chunkXOf(chunkKey);
            int chunkZ = ErosionStore.chunkZOf(chunkKey);
            if (!com.trmtgtnh.util.Worlds.chunkLoaded(world, chunkX, chunkZ)) continue;
            healChunk(world, chunkX, chunkZ, data, true);
        }
    }

    public void onServerTick() {
        // First, and ahead of the healing switch, which has nothing to say about blasts: every blast
        // heard this tick has taken its blocks by now, so its crater is open ground (blastLater).
        settleBlasts();
        if (!TrmtConfig.enabled || !TrmtConfig.healingEnabled) return;

        // Counted every tick rather than every sweep, because it is a clock: a sweep that runs once
        // in two hundred ticks cannot tell how much of that was weather, and the whole point of the
        // meter is that it knows.
        if (TrmtConfig.wetHealingEnabled) {
            net.minecraft.server.MinecraftServer counting = com.trmtgtnh.Trmt.runningServer();
            if (counting != null) {
                // getAllLevels rather than a field, and no null test: both older editions read a
                // public array that can be null before the server has finished starting, and this
                // returns a collection that is empty instead.
                for (Level world : counting.getAllLevels()) Weather.tick(world);
            }
        }

        if (++tickCounter < TrmtConfig.sweepIntervalTicks) return;
        tickCounter = 0;

        net.minecraft.server.MinecraftServer server = com.trmtgtnh.Trmt.runningServer();
        if (server == null) return;
        sweep();
    }

    // ------------------------------------------------------------------
    // Trampling
    // ------------------------------------------------------------------

    /**
     * Counts one crossing against a plant in the way or a leaf underfoot, and breaks the block when
     * its tally runs out, when the matching switch is on. The tally is an ordinary invisible record at
     * the block's own position, faded at the ground's partial decay before each crossing and on every
     * sweep. Snow on a leaf takes the crossing first, as it does on ground. Reinforcement, a ward, a
     * glow or a pin then refuses it outright, the rule groundWearsAway follows, and a plant in tilled
     * soil is spared unless groundCoverOnTilled says otherwise. The drop is asked for while the block
     * still stands, because a tile-entity block can only say what it drops while its tile entity
     * exists, and removing the block is the last thing done.
     *
     * @param target the family being looked for at this position: a plant in the cell the feet are in,
     *               or the leaf {@link #leafUnderfoot} found. Whatever else stands there is left alone,
     *               so the call made for plants can never break a leaf, nor the one made for leaves a
     *               plant.
     */
    private void tryTrample(Level world, int x, int y, int z, float amount, SurfaceFamily target) {
        if (amount <= 0f || !tramples(target)) return;
        if (y < Math.max(0, TrmtConfig.minY) || y > Math.min(255, TrmtConfig.maxY)) return;
        if (!com.trmtgtnh.util.Worlds.loaded(world, x, y, z)) return;

        BlockState ground = com.trmtgtnh.util.Worlds.stateAt(world, x, y, z);
        if (trampledAs(ground, target) != target) return;

        // A farm. GroundCover's own test, asked the same way, because tilled soil is the one honest
        // signal that somebody planted this. Without it, tallies that last would bring down a village's
        // fields and a player's own crops at the pace of the harvesting.
        if (target == SurfaceFamily.VEGETATION && !TrmtConfig.groundCoverOnTilled
            && y > com.trmtgtnh.util.Heights.bottom(world)
            && com.trmtgtnh.util.Worlds.blockAt(world, x, y - 1, z) == Blocks.FARMLAND) return;

        // Snow lying on a leaf takes the crossing in the leaf's place until it has been trodden through,
        // as it does on ground. Above the store, so a snowed-over canopy spends no record, and above the
        // protections, so snow on a warded leaf is trodden away exactly as snow on warded ground is.
        if (target == SurfaceFamily.LEAVES && SnowCover.covers(world, x, y, z)
            && SnowCover.takes(world, x, y, z, amount)) return;

        // Refused outright rather than made dearer, which is how groundWearsAway treats a spent tamper
        // charge. Asked before anything is counted or retargeted: a reinforcement or a ward put on a leaf
        // or a plant is kept in a record of the ground's families, and this used to retarget that record
        // and then delete it with the block, taking the protection somebody paid for along with it. A
        // glow and a pin can only sit on a visible record, so those two are asked for completeness.
        ErosionEntry entry = ErosionStore.get()
            .getEntry(world, x, y, z);
        if (entry != null && (entry.getReinforce() > 0 || entry.getWard() != 0 || entry.isLit() || entry.isFrozen()))
            return;

        ChunkErosionData data = ErosionStore.get()
            .getOrCreateChunk(ErosionStore.get().indexOf(world), x >> 4, z >> 4);
        int key = ErosionKey.packWorld(x, y, z);
        FamilySettings settings = TrmtConfig.family(target);
        // At face value. The speeds are applied where the tally is compared, in
        // ErosionEntry.effectiveThreshold, and applying them here as well used to divide the draw by
        // the square of the speed, so at an erosionSpeed of 8 a single crossing broke a leaf.
        float min = settings == null ? 16f : settings.thresholdMin;
        float max = settings == null ? 24f : settings.thresholdMax;
        int now = nowSeconds(world);

        if (entry == null) {
            if (data.size() >= TrmtConfig.maxEntriesPerChunk) return;
            entry = TrampleTally.start(target, min, max, random.nextFloat(), now);
            data.put(key, entry);
        } else if (entry.getFamily() != target || entry.isVisible()) {
            // Something else was tracked here, most often worn ground a plant or a leaf has since taken
            // the place of. Its wear described a surface that is no longer there. The depth goes too,
            // because an invisible record still packs it and a tally has no business carrying a rut.
            boolean wasVisible = entry.isVisible();
            entry.retarget(target, TrampleTally.draw(min, max, random.nextFloat()), now);
            entry.setSink(0);
            if (wasVisible) TrmtNetwork.sendDelta(world, x, y, z, ErosionState.NONE);
        } else if (!TrampleTally.isFaceValue(entry.getThreshold(), min, max)) {
            // Saved by an older version: drawn already divided by the speeds, or zeroed by the sweep that
            // stripped a protected record. Redrawn with its wear kept, and ahead of the fade below so the
            // fade is priced by the threshold the tally will actually be held to.
            float carried = entry.getWear();
            entry.setAppearance(target, -1, TrampleTally.draw(min, max, random.nextFloat()));
            entry.setWear(carried);
        }

        // Faded first, then counted. The crossing restamps the clock, so without the fade whatever decay
        // the sweep had not reached yet would be thrown away with the old stamp, and a plant crossed a
        // little more often than the sweep comes round would never recover at all. With healing off
        // nothing fades here, as nothing fades on the sweep.
        boolean due = TrampleTally
            .cross(entry, amount, now, FaithfulProfile.wearDecayPerDay(target), TrmtConfig.healingEnabled);
        data.markDirty();
        ErosionStore.get()
            .markModified(world, x >> 4, z >> 4);
        if (!due) return;

        // The record first and the world last. Breaking the block runs neighbour updates through
        // arbitrary mod code - a broken leaf sets every leaf around it checking whether to decay - so
        // everything this position needed of the engine is finished before any of that starts.
        data.remove(key);
        data.markDirty();
        ErosionStore.get()
            .markModified(world, x >> 4, z >> 4);
        dropLight(world, x, y, z, entry);

        // Sound and particles as though it had been broken. Spelled out rather than calling the world's
        // own destroy helper, which is unmapped here.
        com.trmtgtnh.util.Worlds.playBreakEffect(world, x, y, z, ground);

        // Faithful Mode: tall grass trodden down becomes short grass and stops there, with nothing dropped, as the
        // original's did (2.13: tall_grass to grass). The upper half first, without drops or neighbour
        // updates, so the lower half's change finds nothing left to pop.
        if (FaithfulProfile.shortensTallGrass(target) && ground.getBlock() == Blocks.TALL_GRASS
            && ground.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.LOWER) {
            BlockPos upper = new BlockPos(x, y + 1, z);
            if (y < com.trmtgtnh.util.Heights.top(world) && world.getBlockState(upper)
                .getBlock() == Blocks.TALL_GRASS) world.setBlock(upper, Blocks.AIR.defaultBlockState(), 2);
            world.setBlock(new BlockPos(x, y, z), Blocks.GRASS.defaultBlockState(), 3);
            return;
        }

        // Asked for while the block still stands, and that order is load-bearing: a leaf or a plant kept
        // in a tile entity - Forestry's leaves are one - can only say what it drops while its tile entity
        // exists, so removing the block first would quietly turn every such drop into nothing.
        float dropChance = target == SurfaceFamily.LEAVES ? TrmtConfig.leavesDropChance
            : TrmtConfig.vegetationDropChance;
        if (dropChance >= 1.0f || (dropChance > 0.0f && random.nextFloat() < dropChance)) {
            com.trmtgtnh.util.Worlds.dropAsItem(world, ground, x, y, z);
        }

        // Checked again rather than trusted, as GroundGivesWay.take checks, because the drop ran mod code
        // too. Whatever stands here now, if it is not the block this tally was counted against, it is not
        // this rule's to remove.
        if (com.trmtgtnh.util.Worlds.blockAt(world, x, y, z) == ground.getBlock())
            com.trmtgtnh.util.Worlds.setToAir(world, x, y, z);
    }

    /**
     * The height of the leaf a walker's crossing counts against, or -1 when there is none.
     *
     * <p>
     * A leaf has a collision box of its own, so for anyone walking across it the leaf is the cell
     * underfoot and the cell the feet are in is the air above. Plants are looked for in that upper
     * cell, which is why the leaves switch, looked for in the same place, could never fire. Snow two
     * layers deep or more holds the feet up inside its own cell; with weather.snowCovers on, the leaf
     * beneath is found by stepping down one, the same test step makes for ground. With it off, that
     * snow shelters the leaf for as long as it lies.
     */
    private static int leafUnderfoot(Level world, int x, int y, int z) {
        if (!TrmtConfig.trampleLeaves) return -1;
        if (!com.trmtgtnh.util.Heights.holds(world, y)) return -1;
        if (!com.trmtgtnh.util.Worlds.loaded(world, x, y, z)) return -1;

        BlockState ground = com.trmtgtnh.util.Worlds.stateAt(world, x, y, z);
        if (TrmtConfig.snowCovers && y - 1 >= Math.max(0, TrmtConfig.minY) && SnowCover.isSnowLayer(ground)) {
            y--;
            ground = com.trmtgtnh.util.Worlds.stateAt(world, x, y, z);
        }
        if (SurfaceRegistry.familyOf(ground) != SurfaceFamily.LEAVES) return -1;
        return covered(world, x, y, z) ? -1 : y;
    }

    /**
     * Whether something laid on this leaf takes the traffic in its place, so the leaf keeps no tally.
     *
     * <p>
     * Anything at all but air, a snow layer or a plant. A carpet is the case this exists for: its
     * collision box has no height, so the walker's feet still come down on the leaf's own cell and
     * nothing else would ever notice the carpet was there. Snow is left to SnowCover, which treads it
     * away first, and a vine hanging into the space above shelters nothing.
     *
     * <p>
     * Never asks isOpaqueCube. For a leaf its answer is a client's graphics setting rather than
     * anything about the leaf, so a dedicated server and a single-player world would disagree.
     */
    private static boolean covered(Level world, int x, int y, int z) {
        if (y >= com.trmtgtnh.util.Heights.top(world)) return false;
        BlockState above = com.trmtgtnh.util.Worlds.stateAt(world, x, y + 1, z);
        if (above == null || com.trmtgtnh.util.Worlds.isAir(world, x, y + 1, z)) return false;
        if (SnowCover.isSnowLayer(above)) return false;
        return SurfaceRegistry.familyOf(above) != SurfaceFamily.VEGETATION;
    }

    /**
     * The family a block is trampled as, looked for as {@code target}: its own, but for a plant while Faithful Mode runs
     * plants, which is trampled as one when {@code faithful.vegetation.blocks} names it and not otherwise, as the
     * original tramples its {@code erodableVegetation} and nothing else. So a plant of the list this mod
     * would give no family is trampled, and one it calls vegetation that the list leaves out is not.
     */
    static SurfaceFamily trampledAs(BlockState ground, SurfaceFamily target) {
        if (target == SurfaceFamily.VEGETATION && FaithfulProfile.owns(SurfaceFamily.VEGETATION)) {
            return FaithfulProfile.tramplesPlant(SurfaceRegistry.registryName(ground.getBlock()))
                ? SurfaceFamily.VEGETATION : null;
        }
        return SurfaceRegistry.familyOf(ground);
    }

    /** Whether the trampling switch for this family is on. Only plants and leaves have one. */
    private static boolean tramples(SurfaceFamily family) {
        if (family == SurfaceFamily.VEGETATION) return TrmtConfig.trampleVegetation;
        if (family == SurfaceFamily.LEAVES) return TrmtConfig.trampleLeaves;
        return false;
    }

    /**
     * Whether this record is a trample tally still standing on its own block.
     *
     * <p>
     * Deliberately does not ask whether the family's switch is on. A tally is progress that was earned,
     * and switching trampling off, or a typo caught by a reload, should leave it to fade like any other
     * rather than delete it, so that turning the switch back on inside the window carries on where it
     * left off. Asking the switch would also send a switched-off family's tallies into the test that
     * follows in the sweep, which deletes them outright, or zeroes the threshold of one that carries a
     * reinforcement or a ward.
     */
    private static boolean isTally(ErosionEntry entry, SurfaceFamily base) {
        return base != null && !base.staged && !entry.isVisible() && entry.getFamily() == base;
    }

    // ------------------------------------------------------------------
    // External edits
    // ------------------------------------------------------------------

    // ------------------------------------------------------------------
    // The grace period
    // ------------------------------------------------------------------

    /**
     * A record set aside when its block was broken, waiting to see whether that block comes back.
     *
     * <p>
     * It holds the whole entry - wear, reinforcement, ward and all - together with which block was
     * standing there and when it went. Kept in memory rather than written down: the window is
     * fifteen real minutes, which a chunk almost always outlives, and a record that survived a
     * restart to reattach itself to a block somebody replaced hours later would be a surprise
     * rather than a kindness.
     */
    private static final class Orphan {

        final ErosionEntry entry;
        final int blockId;
        final int meta;
        final long brokenAtMs;

        Orphan(ErosionEntry entry, int blockId, int meta, long brokenAtMs) {
            this.entry = entry;
            this.blockId = blockId;
            this.meta = meta;
            this.brokenAtMs = brokenAtMs;
        }
    }

    private final java.util.Map<String, Orphan> orphans = new java.util.HashMap<String, Orphan>();

    private static String orphanKey(int dimension, int x, int y, int z) {
        return dimension + ":" + x + ":" + y + ":" + z;
    }

    private static long graceMillis() {
        return (long) Math.max(0, TrmtConfig.graceSeconds) * 1000L;
    }

    /**
     * A block was broken: set its record aside instead of dropping it.
     *
     * <p>
     * The ghost goes at once - the block it was covering is gone - but what the position carried
     * is kept, so putting the same block back inside the window brings all of it home. With the
     * grace period switched off this is exactly {@link #forget}.
     */
    public void breakBlock(Level world, int x, int y, int z, Block block, int meta) {
        if (world == null || world.isClientSide()) return;
        if (graceMillis() <= 0 || block == null) {
            forget(world, x, y, z);
            return;
        }

        ChunkErosionData data = ErosionStore.get()
            .getChunk(ErosionStore.get().indexOf(world), x >> 4, z >> 4);
        if (data == null) return;
        int key = ErosionKey.packWorld(x, y, z);
        ErosionEntry entry = data.get(key);
        if (entry == null) return;

        boolean wasVisible = entry.isVisible();
        data.remove(key);
        data.markDirty();
        ErosionStore.get()
            .markModified(world, x >> 4, z >> 4);
        if (wasVisible) TrmtNetwork.sendDelta(world, x, y, z, ErosionState.NONE);
        dropLight(world, x, y, z, entry);

        orphans.put(
            orphanKey(ErosionStore.get().indexOf(world), x, y, z),
            new Orphan(entry, net.minecraft.core.Registry.BLOCK.getId(block), meta, System.currentTimeMillis()));
    }

    /**
     * A block was placed: put the record back if this is the same block returning in time.
     *
     * <p>
     * The exact block, not merely one of its family - a dirt path is not the grass that was
     * there. A different block put down meanwhile neither takes the record nor cancels it: it
     * simply waits, so pulling a block out, standing something else there, and swapping the
     * original back still works. Anything else falls through to forgetting whatever the position
     * held, which is what keeps a paved-over path from lingering.
     */
    public void placeBlock(Level world, int x, int y, int z, Block block, int meta) {
        if (world == null || world.isClientSide()) return;

        String key = orphanKey(ErosionStore.get().indexOf(world), x, y, z);
        Orphan orphan = orphans.get(key);
        if (orphan != null) {
            long age = System.currentTimeMillis() - orphan.brokenAtMs;
            if (age > graceMillis()) {
                orphans.remove(key);
            } else if (block != null && net.minecraft.core.Registry.BLOCK.getId(block) == orphan.blockId && meta == orphan.meta) {
                int chunkX = x >> 4;
                int chunkZ = z >> 4;
                ChunkErosionData data = ErosionStore.get()
                    .getOrCreateChunk(ErosionStore.get().indexOf(world), chunkX, chunkZ);
                data.put(ErosionKey.packWorld(x, y, z), orphan.entry);
                data.markDirty();
                ErosionStore.get()
                    .markModified(world, chunkX, chunkZ);
                orphans.remove(key);
                if (orphan.entry.isVisible()) TrmtNetwork.sendDelta(world, x, y, z, orphan.entry.packState());
                if (orphan.entry.getLight() != 0) TrmtNetwork.sendLightDelta(world, x, y, z, orphan.entry.getLight());
                return;
            }
            // A different block inside the window: the record keeps waiting for the original.
        }
        forget(world, x, y, z);
    }

    /**
     * A record gone, or set aside, with a glow on it: the clients are told it is out, as putting it out tells them.
     *
     * <p>
     * Their light caches are filled by chunk and corrected by this one packet alone - a chunk with nothing lit in
     * it sends no light packet to say so - so until 0.9.222 a glow lost to the sweep, a break or a trample stayed on
     * every client that had seen it until the chunk unloaded, and came back drawn the moment new wear was painted
     * on that square. The server's world has no light to put right: its block never glowed.
     */
    private static void dropLight(Level world, int x, int y, int z, ErosionEntry entry) {
        if (entry != null && entry.getLight() != 0) TrmtNetwork.sendLightDelta(world, x, y, z, 0);
    }

    /** Drops the records whose block never came back. Cheap, and usually over an empty map. */
    public void sweepOrphans() {
        if (orphans.isEmpty()) return;
        long window = graceMillis();
        long now = System.currentTimeMillis();
        java.util.Iterator<java.util.Map.Entry<String, Orphan>> each = orphans.entrySet()
            .iterator();
        while (each.hasNext()) {
            if (now - each.next()
                .getValue().brokenAtMs > window) {
                each.remove();
            }
        }
    }

    /** Forgets every held record, for a disconnect or a world change. */
    public void clearOrphans() {
        orphans.clear();
    }

    /**
     * Forgets a position outright. Called when a block is broken, placed or otherwise
     * replaced, so a path does not linger on ground that no longer exists.
     */
    public void forget(Level world, int x, int y, int z) {
        if (world == null || world.isClientSide()) return;
        ChunkErosionData data = ErosionStore.get()
            .getChunk(ErosionStore.get().indexOf(world), x >> 4, z >> 4);
        if (data == null) return;
        int key = ErosionKey.packWorld(x, y, z);
        ErosionEntry entry = data.get(key);
        if (entry == null) return;
        boolean wasVisible = entry.isVisible();
        Wear wasWorn = wasVisible && ApiHooks.listening() ? ApiHooks.wearOf(world, x, y, z, entry) : null;
        data.remove(key);
        if (wasVisible) TrmtNetwork.sendDelta(world, x, y, z, ErosionState.NONE);
        dropLight(world, x, y, z, entry);
        if (wasWorn != null) ApiHooks.changed(world, x, y, z, wasWorn, null);
    }

    /**
     * Whether {@link #restoreOneStage} would put a gradation back here now, asked without changing
     * anything.
     *
     * <p>
     * A caller that pays for mending needs to know a square is worth pricing before it prices it,
     * so that a pinned square, an unworn one or one whose block is no longer a surface is never
     * charged for, counted as short or named in chat. Both methods answer from the same lookup, so
     * the question and the work cannot disagree about a square. Like the work, it asks the world
     * for the block, so a caller that may reach into an unloaded chunk should ask
     * {@code blockExists} first.
     */
    public boolean restorable(Level world, int x, int y, int z) {
        return restoreTarget(world, x, y, z) != null;
    }

    /**
     * Steps a position back one stage, as bone meal does. Returns true if anything changed,
     * so the caller knows whether to consume the item.
     */
    public boolean restoreOneStage(Level world, int x, int y, int z) {
        return restoreOneStage(world, x, y, z, true);
    }

    /**
     * As above, but able to hold its tongue.
     *
     * <p>
     * An area gesture touches thousands of positions, and a delta each would have the client
     * rebuild its whole overlay for every one of them - the cost {@code catchUpChunk} already
     * exists to avoid. The caller sends one packet per chunk when it is done.
     */
    public boolean restoreOneStage(Level world, int x, int y, int z, boolean notifyClients) {
        return restoreOneStage(world, x, y, z, notifyClients, false);
    }

    /**
     * As above, and with {@code healChain} the step is the one Faithful Mode's heal would take: worn plain dirt's
     * first stage goes on into grass at grass's bare earth, the block made a grass block, exactly where the
     * sweep's heal of the same square lands, while {@code plainDirtHealsToGrass} is on. With it off, the default, or
     * Faithful Mode off, it is the plain step back.
     */
    public boolean restoreOneStage(Level world, int x, int y, int z, boolean notifyClients, boolean healChain) {
        RestoreTarget target = restoreTarget(world, x, y, z);
        if (target == null) return false;
        boolean told = ApiHooks.listening();
        Wear wasWorn = told ? ApiHooks.wearOf(target.entry, target.chain) : null;

        ChunkErosionData data = target.data;
        int key = target.key;
        ErosionEntry entry = target.entry;
        SurfaceFamily base = target.base;
        ErosionChain.Chain chain = target.chain;
        int index = target.index;
        int now = nowSeconds(world);
        boolean toGrass = mendsIntoGrass(
            healChain,
            base,
            index,
            plainDirt(com.trmtgtnh.util.Worlds.stateAt(world, x, y, z)));
        if (toGrass) {
            // Worn plain dirt mended into grass, as the heal takes it: the record goes on from grass's bare earth.
            base = SurfaceFamily.GRASS;
            chain = ErosionChain.of(base);
            intoGrass(entry, target.resistance);
            entry.setLastTouchedSeconds(now);
            if (notifyClients) TrmtNetwork.sendDelta(world, x, y, z, entry.packState());
        } else if (index <= 0) {
            // Back to pristine, the way healing does it: the wear goes and the record stays for
            // whatever else it carries. Removing it outright took a reinforcement, a spawn ward and
            // a glow with it - things somebody paid for, deleted by tidying the first gradation with
            // bone meal or a tamper - and a record with nothing left in it is pruned here anyway. Both
            // draws below carry the block's resistance for the reason healing's do: a kept record never
            // draws again, and a resistant floor mended without it wore back at the unscaled price.
            entry.setAppearance(base, -1, drawThreshold(base, 0) * target.resistance);
            entry.setWear(0f);
            entry.setSink(0);
            entry.setLastTouchedSeconds(now);
            if (entry.isPrunable()) data.remove(key);
            if (notifyClients) TrmtNetwork.sendDelta(world, x, y, z, ErosionState.NONE);
        } else {
            SurfaceFamily appearance = target.appearance;
            entry.setAppearance(
                appearance,
                target.stage,
                drawThreshold(chain.pace(appearance), index - 1) * target.resistance);
            entry.setSink(chain.sinkAt(index - 1));
            entry.setLastTouchedSeconds(now);
            if (notifyClients) TrmtNetwork.sendDelta(world, x, y, z, entry.packState());
        }
        data.markDirty();
        ErosionStore.get()
            .markModified(world, x >> 4, z >> 4);
        if (told) ApiHooks.changed(world, x, y, z, wasWorn, ApiHooks.wearOf(entry, chain));
        // The world last, once the record is settled, as the sweep writes it.
        if (toGrass) world.setBlock(new BlockPos(x, y, z), Blocks.GRASS_BLOCK.defaultBlockState(), 3);
        return true;
    }

    /**
     * Everything {@link #restoreOneStage} needs to put a gradation back here, or null when it would
     * refuse.
     *
     * <p>
     * The one place the refusals live - a remote world, no record, nothing showing, a pin, ground
     * that is no longer a surface, a chain position with no appearance behind it - so that
     * {@link #restorable} can ask exactly what the work would, without doing it.
     */
    private RestoreTarget restoreTarget(Level world, int x, int y, int z) {
        if (world == null || world.isClientSide()) return null;
        ChunkErosionData data = ErosionStore.get()
            .getChunk(ErosionStore.get().indexOf(world), x >> 4, z >> 4);
        if (data == null) return null;

        int key = ErosionKey.packWorld(x, y, z);
        ErosionEntry entry = data.get(key);
        if (entry == null || !entry.isVisible()) return null;
        // Pinned ground does not recover either. Refusing leaves the bone meal in hand, unless
        // something else in the same patch did repair - that decision is the caller's.
        if (entry.isFrozen()) return null;

        BlockState ground = com.trmtgtnh.util.Worlds.stateAt(world, x, y, z);
        SurfaceFamily base = SurfaceRegistry.familyOf(ground);
        if (base == null) return null;
        ErosionChain.Chain chain = SurfaceRegistry.chainOf(ground);

        int index = chain.indexOf(entry.getFamily(), entry.getStage(), entry.getSink());
        SurfaceFamily appearance = null;
        int stage = 0;
        if (index > 0) {
            appearance = chain.familyAt(index - 1);
            stage = chain.stageAt(index - 1);
            if (appearance == null) return null;
        }
        return new RestoreTarget(
            data,
            key,
            entry,
            base,
            chain,
            index,
            appearance,
            stage,
            SurfaceRegistry.resistanceOf(ground));
    }

    /** What {@link #restoreTarget} found, handed over in one piece. */
    private static final class RestoreTarget {

        final ChunkErosionData data;
        final int key;
        final ErosionEntry entry;
        final SurfaceFamily base;

        /** The chain the block follows, its own where a data file gives it one. */
        final ErosionChain.Chain chain;

        final int index;

        /** What the position will show one gradation back; null when that is pristine ground. */
        final SurfaceFamily appearance;

        final int stage;

        /**
         * The block's resistance, read with the block rather than asked of the world a second time, so
         * the draws the work writes are priced against the same block the refusals were decided on.
         */
        final float resistance;

        RestoreTarget(ChunkErosionData data, int key, ErosionEntry entry, SurfaceFamily base, ErosionChain.Chain chain,
            int index, SurfaceFamily appearance, int stage, float resistance) {
            this.data = data;
            this.key = key;
            this.entry = entry;
            this.base = base;
            this.chain = chain;
            this.index = index;
            this.appearance = appearance;
            this.stage = stage;
            this.resistance = resistance;
        }
    }

    /**
     * One square's worth of a mending patch.
     *
     * <p>
     * The engine hands over a position and how deep the patch reaches there, and the work puts back
     * what it can pay for. That split is the point: the patch's shape and depth are the engine's,
     * and what a square costs is not.
     */
    public interface PatchWork {

        /**
         * Puts back up to {@code steps} gradations at one position.
         *
         * @return how many went back
         */
        int apply(Level world, int x, int y, int z, int steps);
    }

    /**
     * Mends a scattered patch around one position. Returns how many gradations were actually
     * put back, as the work reports them, so the caller knows whether anything happened and what
     * it was worth.
     *
     * <p>
     * Deliberately uneven. A fixed one-block, one-step repair meant filling in a track was a
     * chore of standing on each square in turn, and the result was as square as the effort. A
     * patch of random size, healed by a random amount, mends a path the way grass actually comes
     * back - in blotches, some of them further along than others - and a few handfuls tidy a
     * junction without anyone counting blocks.
     *
     * <p>
     * The reach is the caller's because the two things that use this disagree about it: a
     * handful of bone meal reaches as far as the config says, and a tamper as far as its tier
     * does. Everything else about the patch is the same, which is the whole reason this is one
     * method rather than two that drift apart.
     *
     * <p>
     * The engine decides the shape of the patch and how deep each square of it is mended; what a
     * square costs, and whether it can be paid for, is the work's business. The engine has never
     * looked at a player or an inventory, and this keeps it that way while letting every square of
     * a patch be paid for by what that square would take.
     */
    public int mendPatch(Level world, int x, int y, int z, int radius, PatchWork work) {
        if (world == null || world.isClientSide() || work == null) return 0;
        if (radius < 0) radius = 0;
        int reach = radius <= 0 ? 0 : world.random.nextInt(radius + 1);

        int repaired = 0;
        for (int dx = -reach; dx <= reach; dx++) {
            for (int dz = -reach; dz <= reach; dz++) {
                // A square patch would be obvious. Dropping the corners as the patch grows keeps
                // the mended area roughly round, which is what a scattered handful looks like.
                if (reach > 1 && Math.abs(dx) == reach && Math.abs(dz) == reach) continue;

                int steps = 1 + world.random.nextInt(Math.max(1, TrmtConfig.bonemealMaxSteps));
                // Rolled before the chunk is asked about, so a square at an unloaded edge draws the
                // same numbers it always did and the rest of the patch keeps the shape it had.
                // Asking the world for ground it does not have loaded would generate the chunk.
                if (!com.trmtgtnh.util.Worlds.loaded(world, x + dx, y, z + dz)) continue;
                repaired += work.apply(world, x + dx, y, z + dz, steps);
            }
        }
        return repaired;
    }

    /**
     * Sets a position straight to a given point on its wear chain.
     *
     * <p>
     * {@code /trmt showcase} and {@code /trmt demonstrate} use this to lay out every gradation
     * side by side for inspection. It writes an ordinary entry through the ordinary path, so
     * what it produces is exactly what traffic produces, and it heals and purges like anything
     * else.
     *
     * @param chainIndex how far along the base surface's chain to jump, clamped to its length
     * @return true when an entry was written
     */
    public boolean forceStage(Level world, int x, int y, int z, SurfaceFamily base, int chainIndex) {
        return forceStage(world, x, y, z, base, chainIndex, false, true);
    }

    /**
     * As above, but says outright whether the position should be pinned and whether to tell
     * clients now.
     *
     * <p>
     * The pin is written rather than inherited. Left to carry over, a position frozen by one
     * demonstration would stay frozen under the next one that did not ask for it, and under
     * {@code /trmt showcase} too - producing ground that never wears and never heals, with a
     * tooltip line as the only clue.
     *
     * <p>
     * Passing {@code notifyClients} false leaves the caller to send one packet for the whole
     * chunk afterwards. Laying out thousands of positions one delta at a time makes the client
     * rebuild its overlay arrays once per position, which is the cost {@code catchUpChunk}
     * already exists to avoid.
     */
    public boolean forceStage(Level world, int x, int y, int z, SurfaceFamily base, int chainIndex, boolean frozen,
        boolean notifyClients) {
        if (world == null || world.isClientSide() || base == null || chainIndex < 0) return false;
        // The index is on the chain the block there follows when it wears as this family - its own where a data file
        // gives it one - and on the family's chain where it does not.
        ErosionChain.Chain chain = chainFor(world, x, y, z, base);
        int length = chain.length();
        if (length == 0) return false;
        if (chainIndex >= length) chainIndex = length - 1;

        SurfaceFamily appearance = chain.familyAt(chainIndex);
        int stage = chain.stageAt(chainIndex);
        if (appearance == null || stage < 0) return false;

        // trmtr-api: a golem or a command working ground deeper asks the plugins' rules and listeners first. A
        // hook may forget, pin or wear this very record, so nothing read before it is used after it: the record is
        // marked before the call and read again after, and a record the hook moved is not forced over.
        if (ApiHooks.asks()) {
            ErosionEntry asked = ErosionStore.get()
                .getEntry(world, x, y, z);
            String seen = ApiHooks.mark(asked);
            if (!ApiHooks.mayForce(world, x, y, z, asked, chain, chainIndex)) return false;
            ErosionEntry after = ErosionStore.get()
                .getEntry(world, x, y, z);
            if (!seen.equals(ApiHooks.mark(after))) return false;
        }

        ChunkErosionData data = ErosionStore.get()
            .getOrCreateChunk(ErosionStore.get().indexOf(world), x >> 4, z >> 4);
        int key = ErosionKey.packWorld(x, y, z);
        int now = nowSeconds(world);

        // The block's resistance is paid on every draw here as step pays it, so a square a showcase or
        // demonstration lays out and leaves unfrozen wears on at the price its settings give it.
        float resistance = SurfaceRegistry
            .resistanceOf(com.trmtgtnh.util.Worlds.stateAt(world, x, y, z));
        ErosionEntry entry = data.get(key);
        boolean told = ApiHooks.listening();
        Wear wasWorn = told ? ApiHooks.wearOf(entry, chain) : null;
        if (entry == null) {
            entry = new ErosionEntry(base, drawThreshold(base, 0) * resistance, now);
            data.put(key, entry);
        }
        entry.setAppearance(appearance, stage, drawThreshold(chain.pace(appearance), chainIndex) * resistance);
        entry.setSink(chain.sinkAt(chainIndex));
        entry.setLastTouchedSeconds(now);
        entry.setFrozen(frozen);
        data.markDirty();
        ErosionStore.get()
            .markModified(world, x >> 4, z >> 4);

        if (notifyClients) TrmtNetwork.sendDelta(world, x, y, z, entry.packState());
        if (told) ApiHooks.changed(world, x, y, z, wasWorn, ApiHooks.wearOf(entry, chain));
        return true;
    }

    /**
     * The chain a position's ground follows when it is asked to wear as this family: the block's own, where the block
     * there wears as that family and a data file gives it a list, and the family's otherwise. What the callers
     * that work a position by an index along its chain - a golem, the showcase, the API - read their index from.
     */
    public static ErosionChain.Chain chainFor(Level world, int x, int y, int z, SurfaceFamily base) {
        if (world == null || base == null) return ErosionChain.of(base);
        BlockState ground = com.trmtgtnh.util.Worlds.stateAt(world, x, y, z);
        if (SurfaceRegistry.familyOf(ground) != base) return ErosionChain.of(base);
        return SurfaceRegistry.chainOf(ground);
    }

    /**
     * Walks a cube and hands every position in it to one operation, then tells the clients once
     * per chunk rather than once per position.
     *
     * <p>
     * The cube is walked in full but nothing is generated: a position in a chunk that is not
     * loaded is skipped exactly as the wear path skips it, because a gesture should not decide
     * to load half the map.
     *
     * @param budget the most positions this gesture may change. Every caller in the mod now passes
     *               {@link Integer#MAX_VALUE} and pays for each square inside its work as the sweep
     *               reaches it, so this is only a ceiling, for a caller that wants one
     * @return how many positions actually changed
     */
    public int sweepArea(Level world, int x, int y, int z, int reach, AreaWork work, int budget) {
        return sweepArea(world, x, y, z, reach, reach, work, budget);
    }

    /**
     * The same sweep, over a box that need not be a cube.
     *
     * <p>
     * A separate vertical reach, because the golem is the one caller that wants a flat one. It keeps a
     * surface rather than a volume, and every column it touches finds its own exposed ground - so
     * sweeping a cube would only ask again about columns it had already answered for, once per layer.
     */
    public int sweepArea(Level world, int x, int y, int z, int reach, int reachY, AreaWork work, int budget) {
        if (world == null || world.isClientSide() || work == null || reach < 0 || reachY < 0 || budget <= 0) return 0;

        int changed = 0;
        Set<Long> touched = new HashSet<Long>();
        for (int dx = -reach; dx <= reach && changed < budget; dx++) {
            for (int dy = -reachY; dy <= reachY && changed < budget; dy++) {
                for (int dz = -reach; dz <= reach && changed < budget; dz++) {
                    int at = x + dx;
                    int up = y + dy;
                    int over = z + dz;
                    if (!com.trmtgtnh.util.Heights.holds(world, up)) continue;
                    if (!com.trmtgtnh.util.Worlds.loaded(world, at, up, over)) continue;
                    if (!work.apply(world, at, up, over)) continue;
                    changed++;
                    touched.add(Long.valueOf(((long) (at >> 4) << 32) | ((over >> 4) & 0xFFFFFFFFL)));
                }
            }
        }

        for (Long key : touched) {
            int chunkX = (int) (key.longValue() >> 32);
            int chunkZ = (int) key.longValue();
            ChunkErosionData data = ErosionStore.get()
                .getChunk(ErosionStore.get().indexOf(world), chunkX, chunkZ);
            // Willing to send an empty one, because an area mend is the one gesture that can
            // take the last of a chunk's wear away, and silence would leave the client holding
            // ghosts with nothing left to tell it otherwise.
            if (data != null) TrmtNetwork.sendChunkToWatchers(world, chunkX, chunkZ, data, true);
        }
        return changed;
    }

    /** One position's worth of an area gesture. Returns true when it changed something. */
    public interface AreaWork {

        boolean apply(Level world, int x, int y, int z);
    }

    /**
     * Pins or releases one position, and returns true when that changed anything.
     *
     * <p>
     * The one way a pin should ever be lifted. A frozen position's inactivity clock stops
     * advancing, because every path that would move it is skipped - so a demo pinned for a
     * fortnight and then released hands healing a fortnight of arrears and collapses to bare
     * ground in a single sweep. Restamping the clock on release is what makes a pin hand back
     * the position it was given.
     */
    public boolean setFrozen(Level world, int x, int y, int z, boolean frozen) {
        return setFrozen(world, x, y, z, frozen, true);
    }

    /** As above, without telling the clients; an area gesture reports per chunk instead. */
    public boolean setFrozen(Level world, int x, int y, int z, boolean frozen, boolean notifyClients) {
        if (world == null || world.isClientSide()) return false;
        ChunkErosionData data = ErosionStore.get()
            .getChunk(ErosionStore.get().indexOf(world), x >> 4, z >> 4);
        if (data == null) return false;

        int key = ErosionKey.packWorld(x, y, z);
        ErosionEntry entry = data.get(key);
        if (entry == null || !entry.isVisible()) return false;
        if (entry.isFrozen() == frozen) return false;

        boolean told = ApiHooks.listening();
        Wear wasWorn = told ? ApiHooks.wearOf(world, x, y, z, entry) : null;
        entry.setFrozen(frozen);
        if (!frozen) entry.setLastTouchedSeconds(nowSeconds(world));
        data.markDirty();
        ErosionStore.get()
            .markModified(world, x >> 4, z >> 4);
        if (notifyClients) TrmtNetwork.sendDelta(world, x, y, z, entry.packState());
        if (told) ApiHooks.changed(world, x, y, z, wasWorn, ApiHooks.wearOf(world, x, y, z, entry));
        return true;
    }

    /** How hard this particular mover wears the ground, or 0 when it should not be tracked. */
    public static float multiplierFor(LivingEntity entity) {
        if (entity instanceof ServerPlayer) {
            return TrmtConfig.erodeFromPlayers ? 1.0f : 0f;
        }
        if (entity instanceof Player) return 0f;
        // This mod's own Golem of Ways never wears the ground, on a lead or loose: it is a creature, so the passive group or a lead would otherwise count it, and it
        // works the roads it walks. Asked before the lead, which the first draft of 0.9.228 asked first.
        if (entity instanceof com.trmtgtnh.entity.EntityGolemOfWays) return 0f;
        // A mob carrying a player does not wear by itself: the rider's mounted step is what counts, where a horse under its rider wore the ground twice.
        if (entity.getPassengers().stream().anyMatch(p -> p instanceof Player)) return 0f;
        if (entity instanceof Mob && TrmtConfig.erodeFromLeashedMobs && ((Mob) entity).isLeashed()) {
            // Being led counts whatever the mob is: somebody is walking it somewhere. A mod's wearer rule is asked of
            // it too (trmtr-api); the player's list has never applied to a led mob, so the rule's answer stands.
            return ApiHooks.wearer(entity, TrmtConfig.multiplierLeashed);
        }
        if (!(entity instanceof Mob)) return 0f;
        // What the wearers files say of this mob: its multiplier and its group, under the player's mob list,
        // which still wins, and a nought there still holds (PlayerLayer.multiplier). A file names a mob by its
        // registry id, as the list does at this version, or by an entity tag it is in.
        String name = nameOf(entity);
        com.trmtgtnh.dataload.DataWearers.Wearer data = com.trmtgtnh.dataload.DataWearers.of(entity.getType());
        if (ApiHooks.rulesWearers()) {
            // trmtr-api: a mod's wearer rule is asked after TRMTR's own figure from the mob's group (and the
            // files) and before the player's mob list, which still wins (RuledWearers).
            float ruled = ApiHooks.wearer(entity, data.own(groupOf(entity), TrmtConfig.mobSwitches));
            return RuledWearers.overList(ruled, name, TrmtConfig.mobSwitches, TrmtConfig.mobMultipliers);
        }
        // Otherwise the mob's group and the list weigh it (0.9.228), as MobWear says, with the files under the list.
        // Looking the name up costs one map lookup, and this already only runs on a sampled tick.
        return data.multiplier(groupOf(entity), name, TrmtConfig.mobSwitches, TrmtConfig.mobMultipliers);
    }

    /**
     * A mob's id as a data file and a mod's wearer rule spell it ("Entity selectors"): its registry id,
     * {@code ns:name}, or null for one the game has no id for. The same as {@link #nameOf} at this version.
     */
    public static String dataIdOf(Entity entity) {
        return nameOf(entity);
    }

    /** The kind a per-chunk cap counts this mob as (0.9.228): its group's, or the list's where a line names it. */
    public static int kindOf(LivingEntity entity) {
        // Counted in the group a wearers file gives it, where one does.
        return TrmtConfig.mobKind(
            com.trmtgtnh.dataload.DataWearers.of(entity == null ? null : entity.getType())
                .counted(groupOf(entity)),
            nameOf(entity));
    }

    /**
     * The name the list looks a mob up by: its registry name. The registry answers this now; an entity no longer
     * carries its own name. Null is passed through rather than turned into a default, which is what both older editions
     * do with an entity that is not registered - the settings lookup already knows what to do with it, and inventing a
     * name here would quietly give an unregistered mob somebody else's multiplier.
     */
    public static String nameOf(Entity entity) {
        if (entity == null) return null;
        net.minecraft.resources.ResourceLocation named = net.minecraft.core.Registry.ENTITY_TYPE
            .getKey(entity.getType());
        return named == null ? null : named.toString();
    }

    /**
     * Which group a loose mob is in (0.9.228), or null for anything that is not a mob: by its class, and hostile where
     * the game marks it a boss whatever it extends, as 1.7.10's {@code IBossDisplayData} and 1.12.2's
     * {@code isNonBoss} make it. See {@link #groupOf(Class, boolean)} and {@link #isBoss}.
     */
    public static com.trmtgtnh.util.MobWear.Group groupOf(Entity entity) {
        return entity instanceof Mob ? groupOf(entity.getClass(), isBoss(entity)) : null;
    }

    /**
     * Whether the game marks this entity a boss: it may not change dimensions. That is 1.12.2's boss mark,
     * {@code !isNonBoss()}, under the official names - one method, searge {@code func_184222_aU}, which MCP's notes
     * say returns false for a boss. Every entity answers it true, and of the game's mobs only the wither and the
     * dragon answer false, as a mod's boss does to keep out of portals. 1.16.5 has no boss tag: neither Forge 36 nor
     * Fabric API 0.30 ships one.
     */
    static boolean isBoss(Entity entity) {
        return !entity.canChangeDimensions();
    }

    /**
     * Which group a mob of this class is in, by this version's own names:
     * hostile is every {@code Enemy} - every monster, the game's two bosses among them (the ender dragon is an
     * {@code Enemy} itself, the wither a {@code Monster}); a mod's boss that is none is hostile too, but only the mob
     * itself can say it is a boss ({@link #groupOf(Entity)}); villager is every {@code AbstractVillager},
     * which at this version holds the villager and the wandering trader and nothing else; passive is every other
     * {@code Mob} - animals, iron and snow golems, water and ambient mobs. Asked of the class so a test can ask it
     * without a world to make a mob in. Null for a class that is not a mob.
     */
    public static com.trmtgtnh.util.MobWear.Group groupOf(Class<?> type) {
        return groupOf(type, false);
    }

    /** {@link #groupOf(Class)}, and hostile for a boss whatever it extends - a mob, as in 1.7.10. */
    public static com.trmtgtnh.util.MobWear.Group groupOf(Class<?> type, boolean boss) {
        if (type == null || !Mob.class.isAssignableFrom(type)) return null;
        if (boss || net.minecraft.world.entity.monster.Enemy.class.isAssignableFrom(type)) {
            return com.trmtgtnh.util.MobWear.Group.HOSTILE;
        }
        if (net.minecraft.world.entity.npc.AbstractVillager.class.isAssignableFrom(type)) {
            return com.trmtgtnh.util.MobWear.Group.VILLAGER;
        }
        return com.trmtgtnh.util.MobWear.Group.PASSIVE;
    }

    /**
     * What a spreads file calls a mover: its entity id in this edition's spelling, and a player
     * {@code minecraft:player} in every edition.
     */
    static String spreadName(Entity entity) {
        if (entity == null) return null;
        // A player's type is minecraft:player, as SpreadShape.PLAYER names it.
        return net.minecraft.world.entity.EntityType.getKey(entity.getType())
            .toString();
    }
}
