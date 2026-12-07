package com.trmtgtnh.server;

import java.util.Iterator;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.config.FaithfulProfile;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.erosion.ChunkErosionData;
import com.trmtgtnh.erosion.ErosionEngine;
import com.trmtgtnh.erosion.ErosionEntry;
import com.trmtgtnh.erosion.ErosionStore;
import com.trmtgtnh.erosion.Reinforcement;
import com.trmtgtnh.item.ModPotions;
import com.trmtgtnh.network.TrmtNetwork;
import com.trmtgtnh.util.MainThread;
import com.trmtgtnh.util.MobWear;

/**
 * What the game's own events make this mod do, with no event in sight.
 *
 * <p>
 * This is what drives everything else: the footfalls that wear ground, the tick the sweep runs on,
 * and the news that a block the store was tracking has gone. Both older editions keep it as a class
 * of annotated handlers, and the 1.12.2 one's own javadoc says it was written rather than carried
 * because it names something from nearly every milestone. The same is true here, and there is a
 * second reason besides.
 *
 * <p>
 * <strong>There is no event here at all.</strong> Not one argument names an event class, and that is
 * the whole shape of this file: the two loaders agree on almost nothing about how an event reaches a
 * mod. Forge has one of these as an annotated method; Fabric has an {@code Event} object for some of
 * them, nothing at all for others, and a mixin is the only way in. What they do agree on is what the
 * mod wants to know - that something walked, that a block was broken, that a blast went off - so that
 * is what this class takes, as plain game types, and each loader's module is left with the job of
 * noticing.
 *
 * <p>
 * The reasoning in each method is the other editions', because the reasoning is the part worth
 * having. What changed is said where it changed.
 *
 * <h2>What is not here yet</h2>
 *
 * <p>
 * Three handlers from the 1.12.2 edition are missing, each waiting on a milestone rather than on a
 * decision: crafting an advancement needs the achievements, a first join needs the spawn grants and
 * the items they hand out, and the quest-book notice needs the compat layer. Named in
 * {@code PortProgressTest}.
 */
public final class ServerEvents {

    private ServerEvents() {}

    /**
     * Movement is sampled rather than read every tick, and this is the count it is sampled against.
     *
     * <p>
     * Wear is credited per block entered, not per tick spent standing on one, so sampling costs
     * nothing in accuracy until a sprinting player crosses two block boundaries inside the window.
     */
    private static int sampleCounter;

    /** The per-chunk caps' counts, one set per server (0.9.228). */
    private static MobWear.Caps caps = new MobWear.Caps();

    // ------------------------------------------------------------------
    // Movement
    // ------------------------------------------------------------------

    /** A player has finished a tick on the server. */
    public static void playerTicked(Player player) {
        if (!(player instanceof ServerPlayer)) return;
        if (!dueThisTick()) return;

        float multiplier = ErosionEngine.multiplierFor((ServerPlayer) player);
        if (multiplier > 0f && admitted(player)) ErosionEngine.get()
            .onMoverTick((ServerPlayer) player, multiplier);
    }

    /**
     * Everything else that walks.
     *
     * <p>
     * The lead switch, the mob list and the three groups are the ways in (0.9.228), and {@code multiplierFor} asks each
     * of them properly. Returning on the lead switch alone shut the list off with it, so villagers stopped wearing
     * paths the moment led animals were told not to. Skipped only when none could answer, which keeps this costing
     * nothing on a pack that uses none. A mod's wearer rule (trmtr-api) can answer for any mob, so it is a way in as
     * well.
     */
    public static void livingTicked(LivingEntity entity) {
        if (!mobsCanWear()) return;
        if (entity == null || entity.level() == null || entity.level().isClientSide()) return;
        if (entity instanceof Player) return; // handled above
        if (!dueThisTick()) return;

        float multiplier = ErosionEngine.multiplierFor(entity);
        if (multiplier > 0f && admitted(entity)) ErosionEngine.get()
            .onMoverTick(entity, multiplier);
    }

    /**
     * Whether this mover may wear the ground this round, under its kind's per-chunk cap: asked only of a mover with a weight above nought, on each sampled tick - the round, every mover asked
     * on the same tick - in the chunk it stands in. A kind whose cap is off is always let through. Not asked of a
     * fall, which is one landing rather than a crowd.
     */
    private static boolean admitted(LivingEntity mover) {
        int kind = ErosionEngine.capKindOf(mover);
        return caps.admit(
            sampleCounter,
            MobWear.Caps.chunk(
                com.trmtgtnh.erosion.ErosionStore.get()
                    .indexOf(mover.level()),
                Mth.floor(mover.getX()) >> 4,
                Mth.floor(mover.getZ()) >> 4),
            kind,
            TrmtConfig.capFor(kind));
    }

    private static boolean dueThisTick() {
        return TrmtConfig.movementSampleTicks <= 1 || (sampleCounter % TrmtConfig.movementSampleTicks) == 0;
    }

    /**
     * What lands hard marks where it landed.
     *
     * <p>
     * Weighted by the same figure walking uses, so whatever is allowed to wear a path is allowed to
     * leave a landing mark and nothing else is - a player scuffs the ground, a falling zombie does
     * not, and both answers come from one setting rather than two.
     *
     * <p>
     * The landing half of the two draughts. Walking is guarded inside the engine, where the record of
     * the last block stood on lives; a fall reaches the ground by a different road and has to be
     * guarded on it, or somebody light on their feet would leave no track and still crater on arrival.
     * Scaled here rather than inside impact, which already quotes everything against this figure - so
     * four times the mark needs no second formula.
     */
    public static void fell(LivingEntity entity, float distance) {
        if (!TrmtConfig.enabled || !TrmtConfig.fallWear) return;
        if (entity == null || entity.level() == null || entity.level().isClientSide()) return;

        float multiplier = ErosionEngine.multiplierFor(entity);
        if (multiplier <= 0f) return;

        if (ModPotions.treadsLightly(entity, entity.getVehicle())) return;
        multiplier *= ModPotions.wearFactor(entity, entity.getVehicle());

        // trmtr-api: the landing's wear carries its cause and who landed.
        com.trmtgtnh.apiload.ApiHooks.enter(com.trmtgtnh.api.WearContext.Cause.IMPACT, entity);
        try {
            ErosionEngine.get()
                .impact(entity.level(), entity.getX(), entity.getY() - 1.0D, entity.getZ(), distance, multiplier);
        } finally {
            com.trmtgtnh.apiload.ApiHooks.leave();
        }
    }

    /**
     * Whether any loose or led mob can wear the ground at all (0.9.228): every way {@code multiplierFor} can count one,
     * and a mod's wearer rule (trmtr-api), which can answer for any mob. Skipped only when none could answer.
     */
    static boolean mobsCanWear() {
        return TrmtConfig.erodeFromLeashedMobs || !TrmtConfig.mobMultipliers.isEmpty()
            || TrmtConfig.mobSwitches.hostile
            || TrmtConfig.mobSwitches.passive
            || TrmtConfig.mobSwitches.villagers
            || com.trmtgtnh.apiload.ApiHooks.rulesWearers();
    }

    // ------------------------------------------------------------------
    // Ticking
    // ------------------------------------------------------------------

    /** The server has finished a tick. */
    public static void serverTicked() {
        rebuildRecipesOnce();
        sampleCounter++;
        MainThread.drainServer();
        // trmtr-api: what a chunk's load changed, now the load is over and the chunk whole, after the queue above so a
        // listener hears of a catch-up once its chunk has gone to whoever watches it.
        com.trmtgtnh.apiload.ApiHooks.deliverHeld();
        // Wear backups' schedule, and the mirror's writes handed to their own thread (0.9.229).
        WearBackups.get()
            .tick();
        if ((sampleCounter % 20) == 0) advanceHealClock();
        ErosionEngine.get()
            .onServerTick();
        ErosionEngine.get()
            .sweepOrphans();
        // What the chunk loading threads converted of the original mod's blocks, into the save's record (0.9.229).
        OriginalConversionData.record(Trmt.runningServer());
        // The update notice's round every eight hours (0.9.221), asked once a second.
        if ((sampleCounter % 20) == 0) com.trmtgtnh.server.UpdateNotice.serverTick();
    }

    /** Whether this session's recipes have been rebuilt since the server started. */
    private static boolean recipesRebuilt;

    /**
     * Builds this mod's recipes again, once, on the first tick of a server.
     *
     * <p>
     * <strong>Because every other moment is too early, and that cost this edition every one of its
     * tamper recipes.</strong> A recipe here is built from what the pack contains, and that is read
     * from tags: {@code ingotIron} means {@code forge:ingots/iron}. The mixin that adds them injects
     * at the tail of {@code RecipeManager.apply}, where the tags of this reload are not bound yet -
     * measured, not guessed: the same question asked there reads nought items under
     * {@code ingotIron} and, with the world open, one. So every grade reported that the pack had no
     * metal for it, nought tamper recipes were built, and the mod said so in a line written for a
     * pack that genuinely has no metals.
     *
     * <p>
     * {@code serverStarted} is too early as well, and says so loudly rather than quietly: an
     * ingredient built from a tag there throws {@code IllegalStateException: Unrecognized tag},
     * because the collection the serializer uses is still being swapped in. The first tick is after
     * all of it, on both loaders, and is before any player can have joined - so the recipe book a
     * client is sent is the right one and nobody sees the wrong one.
     */
    private static void rebuildRecipesOnce() {
        if (recipesRebuilt) return;
        net.minecraft.server.MinecraftServer server = Trmt.runningServer();
        if (server == null) return;
        // Waited for rather than timed. Every moment that looked right was wrong - the tail of the
        // reload reads nought items under ingotIron, and both serverStarted and the first tick throw
        // "Unrecognized tag" outright from the ingredient, because the collection the serializer
        // uses is still being swapped in. So this asks on each tick whether the tags have turned up
        // and does the work on the tick they have, which needs no knowledge of when that is.
        if (!com.trmtgtnh.util.OreNames.tagsArrived()) return;
        recipesRebuilt = true;
        if (server.getRecipeManager() instanceof com.trmtgtnh.item.ExtraRecipes.Rebuildable) {
            ((com.trmtgtnh.item.ExtraRecipes.Rebuildable) server.getRecipeManager()).trmt$rebuildTrmtRecipes();
        }
    }

    /**
     * Holds the healing clock still while the server is empty.
     *
     * <p>
     * Once a second is enough: it measures whole seconds of in-game time, and what it feeds is read
     * against stamps that are themselves in seconds. Everything hangs off the overworld, because a
     * saved record is per-save rather than per-dimension.
     *
     * <p>
     * Golems are untouched by this and that is the point of it. They work from their own ticks in
     * whatever chunks are kept loaded, so a golem tending a road overnight goes on tending it - what
     * stops is the clock that would otherwise have undone the work before anybody saw it.
     */
    private static void advanceHealClock() {
        MinecraftServer server = Trmt.runningServer();
        if (server == null) return;
        // The overworld, which this version names rather than finding at index nought.
        ServerLevel overworld = server.overworld();
        if (overworld == null) return;
        HealClockData clock = HealClockData.get(overworld);
        if (clock == null) return;
        // Switching the setting off stops the clock falling further behind; it does not hand back
        // the time already held out. Zeroing the total would age every road on the server by
        // however long it had ever sat empty, the instant somebody flipped a switch, and nothing
        // about that would look like the setting they had just changed.
        boolean counts = server.getPlayerCount() > 0 || !TrmtConfig.pauseHealingWhenEmpty;
        clock.advance(overworld.getGameTime() / 20L, counts);
        ErosionEngine.setHealPause((int) clock.idleSeconds());
    }

    /**
     * Sets the healing clock's pause from the save before any of that world's chunks load.
     *
     * <p>
     * The pause is otherwise first set a second into the server's life, and the chunks loaded at
     * startup - the spawn area, and whatever a chunk loader keeps - load before the first tick. They
     * were caught up against a pause of nought, so every idle second the save had ever held back was
     * paid to them as healing at once, which is precisely what pausing an empty server is for
     * stopping; and a second later the pause arrived and left those same records stamped in the
     * future, healing nothing at all for as long again.
     *
     * <p>
     * Each loader is asked to call this as early as it can be called for that level, and before
     * anything else of this mod's can ask for a chunk in it.
     */
    public static void levelLoaded(ServerLevel level) {
        if (level == null || !Level.OVERWORLD.equals(level.dimension())) return;
        // Wear backups first (0.9.229): a heal clock missing from data/ is put back from the newest backup before it is
        // read below, and the backup before a mod update is queued before anything touches the wear.
        WearBackups.get()
            .worldLoading(level);
        HealClockData clock = HealClockData.get(level);
        if (clock != null) ErosionEngine.setHealPause((int) clock.idleSeconds());
    }

    /**
     * A level has saved, from each loader's own hook into the save (MixinLevelSaved): the overworld's is this mod's
     * last save, and the wear mirror goes to disk (0.9.229).
     */
    public static void levelSaved(ServerLevel level) {
        WearBackups.get()
            .worldSaved(level);
    }

    // ------------------------------------------------------------------
    // Client sync
    // ------------------------------------------------------------------

    /**
     * Sends a client a chunk's wear at the moment it starts watching that chunk.
     *
     * <p>
     * The same moment vanilla starts sending it block changes, which is what makes the two agree: a
     * client that has the chunk has the wear on it, and every later change to it reaches the same
     * players by the same test. Nothing is sent to a player who has not said hello, or who has said
     * they do not want it.
     */
    public static void chunkWatched(ServerPlayer player, int chunkX, int chunkZ) {
        if (!TrmtConfig.enabled) return;
        if (player == null || player.level() == null) return;
        if (!TrmtNetwork.isSubscribed(player)) return;

        ChunkErosionData data = ErosionStore.get()
            .getChunk(
                ErosionStore.get()
                    .indexOf(player.level()),
                chunkX,
                chunkZ);
        if (data == null || data.isEmpty()) return;
        TrmtNetwork.sendChunkTo(player, chunkX, chunkZ, data);
    }

    /**
     * A server is starting, and must work out what erodes before anything asks it.
     *
     * <p>
     * <strong>Without this, nothing on this edition erodes at all.</strong> Detection was reached
     * from two places only: the texture stitcher, which is client-only, and {@code /trmt reload}. So
     * a client worked out its own table while building wear sprites and a server never worked out
     * one at all - and in single player the client then adopts the server's table on joining, which
     * replaced a good table with an empty one. The symptom is a world where no square ever wears and
     * {@code /trmt demonstrate} answers "Nothing is detected as erodable". On a dedicated server
     * nobody would have seen anything wear, ever.
     *
     * <p>
     * It went unseen because every test and every probe run drives a client, and a client resolves
     * on its way to stitching an atlas. The 1.12.2 edition resolves from its own mod lifecycle, in
     * {@code init} and again in {@code postInit}, which is both sides by construction; this edition
     * has no such lifecycle to borrow, so the moment is here - before the world loads, after every
     * registry is frozen, on whichever side is starting a server.
     *
     * <p>
     * The chain is the one {@code /trmt reload} runs and in the same order, minus the parts that
     * belong to a reload: what erodes, then which of it can sink. Tamper grades are decided from
     * tags and are rebuilt on the first tick, which is late enough to be their own problem.
     */
    public static void serverStarting(net.minecraft.server.MinecraftServer server) {
        // Both loaders say this on the server's own thread, as it starts. See Trmt.serverThreadAlive.
        Trmt.serverThreadIs(Thread.currentThread());
        // Every block is registered by now, so the data read's summary can count what its files name.
        com.trmtgtnh.dataload.DataLoad.registered();
        com.trmtgtnh.surface.SurfaceRegistry.resolve();
        com.trmtgtnh.erosion.PhysicalDecay.markSinkableBlocks();
        UpdateNotice.serverStarting();
        // FTB Quests reads its folder as the server has started, so the chapter is written as it starts, before that.
        com.trmtgtnh.compat.FtbQuestsChapter.write();
        // A chunk that arrives holding wear is caught up on the healing it was owed while it was away - the engine's,
        // handed to the store before any world loads. Never handed over until 0.9.222: every chunk waited
        // for the sweep, and a step on one of its squares first restamped the clock and threw that healing away.
        com.trmtgtnh.erosion.ErosionStore.useEngine(com.trmtgtnh.erosion.ErosionEngine.get()::catchUpChunk);
        // And what places a loaded chunk found on the other chains once Faithful Mode is switched.
        com.trmtgtnh.erosion.ErosionStore.usePlacing(com.trmtgtnh.erosion.ErosionEngine.get()::placeChunk);
        // Worn Path wears the same grass and owns no blocks to stand aside on, so the guard is to say so: the log once a game, and this run's first operator or host at join (tellWornPath).
        com.trmtgtnh.compat.WornPath.serverStarting(line -> Trmt.LOG.warn("{}", line));
        // The original installed too: this mod stands aside from its blocks and converts none, and both still wear plain
        // grass, dirt and sand, so the guard says so: the log once a game, and at join
        // (tellOriginalInstalled).
        com.trmtgtnh.compat.OriginalInstalled.serverStarting(line -> Trmt.LOG.warn("{}", line));
    }

    /**
     * A server has started, which is when the two written integrations do their writing.
     *
     * <p>
     * Both offer another mod a file in a folder that mod already reads - see {@code TrophyCompat}
     * and {@code QuestbookCompat}, neither of which names a class of the mod it is for. Here rather
     * than at the end of loading, which is where the 1.12.2 edition puts them: what they describe
     * includes which tamper grades this pack can make, and that is decided by tags, which are not
     * loaded until a server starts.
     *
     * <p>
     * Examining the world is the other half and has always been at this moment, because the answer
     * is about the save and the save is not there to be read any earlier.
     */
    public static void serverStarted(net.minecraft.server.MinecraftServer server) {
        // The recipes want rebuilding once the tags are bound, and this is not yet that moment - a
        // tag ingredient built here throws "Unrecognized tag" outright, which is how far off it is.
        // So it is asked for on the first tick instead; see rebuildRecipesOnce.
        recipesRebuilt = false;

        com.trmtgtnh.compat.TrophyCompat.writeDefinitions();
        com.trmtgtnh.compat.QuestbookCompat.writeQuests();
        com.trmtgtnh.compat.QuestbookCompat.examineWorld(server);
        // Every mod has registered its mobs by now, so a name in the mobs list that answers to none is said once
        // (0.9.228).
        com.trmtgtnh.config.MobNames.sayUnknown();
    }

    /**
     * A server has stopped, and everything that was about that world goes with it.
     *
     * <p>
     * All of it is in-memory state keyed on a world that no longer exists: the wear of the chunks
     * that were loaded, the engine's record of who stood where, each chunk's wet-healing and snow
     * meters, and the work the server thread had queued for itself. A single-player client stops a
     * server every time it leaves a world and starts another for the next one, so anything kept here
     * is handed to the next world rather than being merely stale - which is how one save's roads
     * turn up in another.
     *
     * <p>
     * The pending work is the stopped server's own and only that. The client's queue is its own
     * business and is emptied in {@code ClientSide.leaveWorld}: in single player this runs while
     * that client is still there, and clearing its queue from here could discard a reload it had
     * asked for.
     */
    public static void serverStopped() {
        Trmt.serverThreadIs(null);
        com.trmtgtnh.util.MainThread.clearServer();
        // And the changes a last chunk load left for a tick that will not come: the world they name has gone.
        com.trmtgtnh.apiload.ApiHooks.dropHeld();
        com.trmtgtnh.compat.QuestbookCompat.forgetWorld();
        // The wear mirror's last writes and the backups' record, before the store forgets the world (0.9.229).
        WearBackups.get()
            .serverStopped();
        com.trmtgtnh.erosion.ErosionStore.get()
            .clearMemory();
        com.trmtgtnh.erosion.ErosionEngine.get()
            .clearOrphans();
        com.trmtgtnh.erosion.ErosionEngine.get()
            .reset();
        com.trmtgtnh.erosion.Weather.reset();
        com.trmtgtnh.erosion.SnowCover.reset();
        // Conversions of the original mod's blocks counted and not yet recorded, which belonged to the world that stopped.
        OriginalConversionData.serverStopped();
        // The per-chunk caps' counts go with their server (0.9.228).
        caps = new MobWear.Caps();
    }

    /**
     * Something was crafted, which is how the tool ladder is awarded.
     *
     * <p>
     * The one trigger in {@code ModAchievements} that no loader called here: the method was carried,
     * the advancements were carried, and crafting a tamper awarded nothing. Forge fires an event for
     * it; Fabric has none, so its half is a mixin into the slot the result is taken from - which is
     * the same place vanilla itself hangs its own crafting triggers.
     */
    public static void crafted(Player player, ItemStack stack) {
        if (player == null || player.level() == null || player.level().isClientSide()) return;
        com.trmtgtnh.item.ModAchievements.onCrafted(player, stack);
    }

    /**
     * A player has joined, and if it is their first time they are handed something to start with.
     *
     * <p>
     * Whether it is their first time is {@code SpawnGrants}' business rather than this one's, and it
     * is remembered on the player rather than on the world - so somebody who makes a second world is
     * not handed a second set.
     */
    public static void playerJoined(Player player) {
        // An operator is told of the wear a server put back by itself (wear backups, 0.9.229).
        if (player instanceof ServerPlayer) WearBackups.get()
            .playerJoined((ServerPlayer) player);
        // First of the lines said at join, which Notices holds a second apart: a world converted from the original mod
        // tells an operator so until one has been told (0.9.229).
        OriginalConversionData.tellAtJoin(player);
        tellWornPath(player);
        tellOriginalInstalled(player);
        SpawnGrants.onLogin(player);
        tellAboutQuests(player);
        UpdateNotice.onLogin(player);
    }

    /**
     * Tells this run's first operator, or the host of a world of one's own, that Worn Path is installed too and wears the
     * same grass, with the setting that leaves grass to it (0.9.229, questions 12 and 13). Sent past
     * Notices' quiet second: it is said once a run, and the conversion's line said just before it would otherwise hold it
     * back.
     */
    static void tellWornPath(Player player) {
        if (!(player instanceof ServerPlayer)) return;
        ServerPlayer joined = (ServerPlayer) player;
        // The player's level's server: ServerPlayer#getServer went with Entity's in 1.21.9.
        MinecraftServer server = joined.level()
            .getServer();
        if (server == null || com.trmtgtnh.util.Machines.is(joined)) return;
        // Permission level 2 is the game masters' from 1.21.11, and the host is asked by name and id from 1.21.9.
        boolean operatorOrHost = joined.permissions()
            .hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)
            || server.isSingleplayerOwner(joined.nameAndId());
        com.trmtgtnh.compat.WornPath.tellAtJoin(operatorOrHost, text -> {
            joined.sendSystemMessage(Notices.line(text, net.minecraft.ChatFormatting.GRAY, true));
            return true;
        });
    }

    /**
     * Tells this run's first operator, or the host of a world of one's own, that The Roads More Travelled is installed
     * too: this mod leaves its worn blocks to it, and both still wear plain grass, dirt and sand (0.9.229).
     * Sent past Notices' quiet second, as Worn Path's line is, for the same reason. Here it is the
     * original's 0.5.1 Fabric jar, which asks for "~26.1" and so takes 26.1.2; its NeoForge jar does not load on 26.1.2.
     */
    static void tellOriginalInstalled(Player player) {
        if (!(player instanceof ServerPlayer)) return;
        ServerPlayer joined = (ServerPlayer) player;
        // The player's level's server: ServerPlayer#getServer went with Entity's in 1.21.9.
        MinecraftServer server = joined.level()
            .getServer();
        if (server == null || com.trmtgtnh.util.Machines.is(joined)) return;
        // Permission level 2 is the game masters' from 1.21.11, and the host is asked by name and id from 1.21.9.
        boolean operatorOrHost = joined.permissions()
            .hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)
            || server.isSingleplayerOwner(joined.nameAndId());
        com.trmtgtnh.compat.OriginalInstalled.tellAtJoin(operatorOrHost, text -> {
            joined.sendSystemMessage(Notices.line(text, net.minecraft.ChatFormatting.GRAY, true));
            return true;
        });
    }

    /**
     * Tells somebody who can act on it that this world's questbook has no chapter for this mod.
     *
     * <p>
     * Carried from the other edition, where it is the one handler this edition was first ported
     * without - it wanted the compat layer, which has now landed.
     */
    private static void tellAboutQuests(Player player) {
        if (!(player instanceof ServerPlayer)) return;
        // The questbook's own rule for who may run the command, rather than a stricter one of this
        // mod's invention: a pack that has opened its admin commands to everybody has decided that
        // everybody can act on this, and telling nobody in that case helps no one.
        // Level 2 is the game master's permission from 1.21.11, when a number stopped being one.
        if (!player.permissions()
            .hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)
            && !com.trmtgtnh.compat.QuestbookCompat.bqAdminUnrestricted()) {
            return;
        }
        if (!com.trmtgtnh.compat.QuestbookCompat.shouldTell(
            player.getGameProfile()
                .name())) {
            return;
        }
        Notices.say(
            (ServerPlayer) player,
            Notices.line(
                "This world's questbook has no chapter for this mod yet. When you have a moment, run "
                    + "/bq_admin default load - quest progress is kept, though a quest edited inside the "
                    + "book and never exported is replaced.",
                net.minecraft.ChatFormatting.GRAY,
                true));
    }

    /** A player has left, and whatever was remembered about what they wanted goes with them. */
    public static void playerLeft(Player player) {
        if (player instanceof ServerPlayer) TrmtNetwork.forget((ServerPlayer) player);
        UpdateNotice.onLogout(player);
    }

    // ------------------------------------------------------------------
    // Blocks coming and going
    // ------------------------------------------------------------------

    /**
     * A broken block takes its wear with it. Without this the overlay would linger on whatever is
     * placed there next until the next healing pass noticed the mismatch.
     *
     * <p>
     * The state is handed in rather than read back out of the world: by the time this is called the
     * world may already hold air, and on one of the two loaders it certainly does.
     */
    public static void blockBroken(Level level, BlockPos pos, BlockState state) {
        if (level == null || level.isClientSide() || pos == null || state == null) return;
        // Set aside rather than dropped, in case the same block comes straight back.
        ErosionEngine.get()
            .breakBlock(level, pos.getX(), pos.getY(), pos.getZ(), state.getBlock(), metaOf(state));
    }

    /**
     * The properties a block's neighbours decide, which the 1.7.10 edition's metadata never held: a stair's shape at a
     * corner, a grass block's snow, water standing in it, the sides a fence, pane or wall joins.
     */
    private static final net.minecraft.world.level.block.state.properties.Property<?>[] DECIDED_BY_NEIGHBOURS = {
        net.minecraft.world.level.block.state.properties.BlockStateProperties.STAIRS_SHAPE,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.SNOWY,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.WATERLOGGED,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.UP,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.DOWN,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.NORTH_WALL,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.EAST_WALL,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.SOUTH_WALL,
        net.minecraft.world.level.block.state.properties.BlockStateProperties.WEST_WALL };

    /**
     * A state's metadata as the 1.7.10 edition would have it: which of its block's states it is, once every property a
     * neighbour decides is set back to its default. A block put back inside the window takes its record back only as
     * the exact block with the exact metadata - a top slab is not the bottom slab that wore, a log on its side is not
     * the upright one - and until 0.9.222 both loaders handed over 0 here, so the block alone was compared.
     * What a neighbour decides is left out because the old metadata never held it: a stair put back where it stood is
     * the same stair whatever its corner makes of it.
     */
    static int metaOf(BlockState state) {
        BlockState plain = state;
        for (net.minecraft.world.level.block.state.properties.Property<?> decided : DECIDED_BY_NEIGHBOURS) {
            plain = asDefault(plain, decided);
        }
        return state.getBlock()
            .getStateDefinition()
            .getPossibleStates()
            .indexOf(plain);
    }

    private static <T extends Comparable<T>> BlockState asDefault(BlockState state,
        net.minecraft.world.level.block.state.properties.Property<T> property) {
        if (!state.hasProperty(property)) return state;
        return state.setValue(
            property,
            state.getBlock()
                .defaultBlockState()
                .getValue(property));
    }

    /**
     * Block ids moved under the surface table, so it is rebuilt under the ids now in force.
     *
     * <p>
     * The table is keyed by a block's number, and a number is only good for the registry it was read
     * under: a world from another mod list, or a server with its own history, hands out different ones.
     * Built at start-up and never again, it went on looking up the wrong blocks until a reload - the wrong
     * modded ground wore and real modded paths did not. The 1.7.10 edition's rebuild; this edition heard no
     * such move on either loader until 0.9.219. Forge says so with {@code FMLModIdMappingEvent}, Fabric's
     * registry sync with its remap callback, and both land here.
     *
     * <p>
     * A client takes it on its own terms - on its own thread, with the atlas audit after it; a server with no
     * client in it rebuilds where it stands. {@link SurfaceRegistry#resolve} re-stamps the sinkable and
     * settling blocks as it goes.
     */
    public static void idsMoved() {
        if (com.trmtgtnh.Client.idsMoved()) return;
        Trmt.LOG.info("Block ids changed; rebuilding the surface table under them");
        com.trmtgtnh.surface.SurfaceRegistry.resolve();
    }

    /**
     * A data reload has finished on a running server - {@code /reload}, or a data pack switched on or off - and its
     * new tags are bound (the server's data on every data-pack reload, before {@code resolve}). The data packs' files were read and published as the reload applied
     * ({@code dataload.DataPackListener}); now the surface table is resolved from them, with every block tag a file
     * names, and everything derived from it rebuilt and told to the players, as {@code /trmt reload} does. Forge hears
     * it as the reload's players are synced ({@code OnDatapackSyncEvent} with no player, after the tags are bound;
     * Forge 26.x posts no server-side {@code TagsUpdatedEvent}), Fabric at the reload's end
     * ({@code ServerLifecycleEvents.END_DATA_PACK_RELOAD}). At a world's first load no server is running yet, and the
     * table is resolved as the server starts.
     */
    public static void dataReloaded() {
        // On the server's own thread only: Forge says the same event on a client taking a server's tags, and in single
        // player the running server is found from that client's thread too.
        if (!Trmt.onServerThread()) return;
        com.trmtgtnh.config.ConfigReload.fromDataPacks();
    }

    /**
     * A block was placed, by {@code player} or by nobody in particular.
     *
     * <p>
     * The same block back in the same spot inside the window gets its record back, and a player head
     * set on the right shape stands a Golem of Ways up - the 1.7.10 edition's two handlers of the one
     * event, here one call because each loader hands over the one placement. The second was missing
     * until 0.9.219: the builder was ported whole and nothing called it, so a golem could be had from a
     * loot egg or the demonstrate yard and never from the blocks and a head, which is how the guide
     * says to make one. Any skull here; whether it is a player's on the ground is the builder's
     * question, as it is there.
     */
    public static void blockPlaced(Level level, BlockPos pos, BlockState state, Player player) {
        if (level == null || level.isClientSide() || pos == null || state == null) return;
        ErosionEngine.get()
            .placeBlock(level, pos.getX(), pos.getY(), pos.getZ(), state.getBlock(), metaOf(state));
        if (state.getBlock() instanceof net.minecraft.world.level.block.AbstractSkullBlock) {
            com.trmtgtnh.entity.GolemBuilder.onHeadPlaced(level, pos.getX(), pos.getY(), pos.getZ(), player);
        }
    }

    // ------------------------------------------------------------------
    // Bone meal
    // ------------------------------------------------------------------

    /**
     * Whether the client answers bone meal on this square as used: on the client, over a worn square it holds a record
     * for (0.9.222). Only stops the game going on to the off hand and sending a second use at the same block - the
     * reason is {@link com.trmtgtnh.block.BlockGhost#answersBoneMeal}; the client spends nothing for it, and what is
     * mended and spent is {@link #boneMealed}'s answer on the server, as before. Forge's bone meal event and Fabric's
     * hook on the bone meal item both ask it.
     */
    public static boolean boneMealAnsweredOnTheClient(Level level, BlockPos pos) {
        if (level == null || !level.isClientSide() || pos == null) return false;
        return com.trmtgtnh.block.BlockGhost.answersBoneMeal(
            true,
            level.getBlockState(pos)
                .getBlock() instanceof com.trmtgtnh.block.BlockGhost,
            com.trmtgtnh.Client.ghostRecordAt(level, pos.getX(), pos.getY(), pos.getZ()));
    }

    /**
     * Bone meal repairs a worn patch of ground; true when it mended something, and the handful is then spent and grows
     * nothing.
     *
     * <p>
     * The patch itself is {@code ErosionEngine.mendPatch}, which the tamper's right-click gesture also uses. Bone meal
     * and a tamper differ over how far the patch reaches and over what a handful costs, and over nothing else worth
     * writing twice. The bone meal is only consumed if something was actually repaired, so it still behaves normally on
     * crops and saplings standing on worn ground.
     *
     * <p>
     * When the ground costs material as well, the payment is found before anything is mended and taken only once
     * something has been: a repair cannot be handed back if it turns out there is nothing to pay with. A player who
     * cannot pay is left exactly where they were, with the bone meal still in hand and free to grow whatever it always
     * grew.
     *
     * <p>
     * Experience for a handful that cost no block is paid only when that handful was vanilla bone meal really spent
     * from a player's hand: the player right-clicked this very block holding bone meal, on this tick, which the game
     * announces before it uses the item. Holding bone meal was not proof enough, because other mods apply bone meal for
     * a player holding it while spending their own - a growth charm, a sigil - and some spend nothing when it is
     * allowed. Paying them while the block cost is off would make mending both free and worth experience, which is the
     * round trip that must never be a farm. Creative earns nothing at all, since the game hands the bone meal back.
     *
     * <p>
     * A machine needs no special case to pay. It pays from its own inventory like anyone, and a dispenser's usually
     * carries nothing (a dispenser on Fabric names no player at all), so with the cost on it mends nothing and the bone
     * meal grows whatever it always grew. It never earns experience, and it is never told anything.
     *
     * <p>
     * The 1.7.10 edition's handler, which this edition did not have until 0.9.222: bone meal mended nothing here,
     * though the patch, the purse and the settings were all carried (to). Forge's bone meal event and
     * Fabric's hook on the bone meal item both come here.
     *
     * @param player who applied it, or null when nobody did
     */
    public static boolean boneMealed(Level level, BlockPos pos, Player player) {
        if (level == null || level.isClientSide() || pos == null || !TrmtConfig.enabled) return false;
        com.trmtgtnh.surface.SurfaceFamily aimed = com.trmtgtnh.surface.SurfaceRegistry.familyOf(level.getBlockState(pos));
        if (aimed == null || !aimed.staged) return false;
        // Faithful Mode's sand takes no bone meal, as the original's did not; vanilla does what it does with it.
        if (FaithfulProfile.refusesBoneMeal(aimed)) return false;
        // Faithful Mode's grass and dirt take bone meal as the original's 0.6 does: the aimed square, its four sides
        // and its four corners, a corner on every second handful that reaches it, each one stage back along the
        // healing chain, free of any block, and worth no experience.
        boolean faithful = FaithfulProfile.mendsOneStage(aimed);

        // Creative pays nothing, and has to: the game puts back only the stack in the hand after a
        // right click, so a block taken from any other slot would be gone for good.
        boolean creative = player != null && player.getAbilities().instabuild;
        boolean fromHand = player != null && !isMachine(player)
            && (isBoneMeal(player.getMainHandItem()) || isBoneMeal(player.getOffhandItem()))
            && clickedWithBoneMeal(player, level, pos);
        com.trmtgtnh.erosion.MendLedger ledger = faithful || creative || !TrmtConfig.bonemealCostsABlock
            ? com.trmtgtnh.erosion.MendLedger.free()
            : com.trmtgtnh.erosion.MendLedger.perGesture(1);
        MendPurse purse = new MendPurse(player, ledger, MendPurse.byOwnBlock(player));
        // Asked before the patch is mended, because afterwards the answer is about what is left.
        boolean aimedWorn = ErosionEngine.get()
            .restorable(level, pos.getX(), pos.getY(), pos.getZ());

        // Faithful bone meal does nothing unless the aimed square is worn, as the original asks of the centre before
        // it spends the handful; each square takes the step the heal would take, so worn plain dirt goes on into grass
        // while plainDirtHealsToGrass is on, as 0.5.1's eroded dirt 0 went to eroded grass 4.
        int mended = faithful ? (aimedWorn ? FaithfulArea.recover(level, pos, false, faithfulBoneMeal(purse)) : 0)
            : ErosionEngine.get()
                .mendPatch(level, pos.getX(), pos.getY(), pos.getZ(), TrmtConfig.bonemealRadius, purse.patchWork());
        if (mended <= 0) {
            // Quieter than the tools. A handful on unworn ground is somebody growing grass, and only
            // a worn square under the crosshair is a mend the player was actually trying to make.
            if (aimedWorn) purse.reportNothing(player, 0, true);
            return false;
        }

        // Bone meal has nothing to repair, so every point of this reaches the player. Faithful bone meal pays none:
        // the original's BoneMealItemMixin writes the block and the record, spends the handful and plays the
        // particles, and awards no experience (read from its 0.5.1 bytecode).
        if (!creative && !faithful) {
            HealingXp.award(player, null, ledger.isFree() ? (fromHand ? ledger.gradations() : 0) : ledger.paidGradations());
        }
        purse.reportShort(player, true);
        // The green sparkle everything else gets for the same gesture. Without it the ground
        // simply changes and nobody is sure the bone meal did anything.
        // One block up. Played at the ground itself the particles spawn inside it and most of
        // them are never seen.
        level.levelEvent(2005, pos.above(), 0);
        return true;
    }

    /**
     * Faithful bone meal's ground: worn grass, dirt and coarse dirt while Faithful Mode owns them, never its sand, each
     * square mended one stage along the healing chain from this handful's purse, which Faithful Mode makes free.
     */
    private static FaithfulArea.Tool faithfulBoneMeal(final MendPurse purse) {
        return new FaithfulArea.Tool() {

            @Override
            public boolean acts(BlockState ground) {
                com.trmtgtnh.surface.SurfaceFamily family = com.trmtgtnh.surface.SurfaceRegistry.familyOf(ground);
                return family != null && family.staged
                    && FaithfulProfile.mendsOneStage(family)
                    && !FaithfulProfile.refusesBoneMeal(family);
            }

            @Override
            public boolean recover(Level level, BlockPos pos) {
                return purse.mendSquare(level, pos.getX(), pos.getY(), pos.getZ(), 1, true, true) > 0;
            }
        };
    }

    /**
     * Where each player last right-clicked a block holding bone meal, and on which tick.
     *
     * <p>
     * What applying bone meal cannot prove for itself: whether the handful is the one in the player's hand. A mod that
     * applies it for a player spends whatever it likes. The game announces the right click first, on the same tick and
     * at the same block, and only then uses the item, so a click remembered here and matched there is a handful really
     * thrown. Weakly held, so a player who leaves is not kept; asked on the server thread alone.
     */
    private static final java.util.Map<Player, long[]> BONE_MEAL_CLICKS = new java.util.WeakHashMap<Player, long[]>();

    /** A player right-clicked a block holding this: remembered when it is bone meal. Each loader calls it. */
    public static void rightClickedHolding(Player player, Level level, BlockPos pos, ItemStack held) {
        if (player == null || level == null || level.isClientSide() || pos == null) return;
        if (isMachine(player) || !isBoneMeal(held)) return;
        BONE_MEAL_CLICKS.put(player, new long[] { pos.getX(), pos.getY(), pos.getZ(), level.getGameTime() });
    }

    /** Whether this player's last bone meal click was at this block on this tick. Forgotten once asked. */
    private static boolean clickedWithBoneMeal(Player player, Level level, BlockPos pos) {
        long[] click = BONE_MEAL_CLICKS.remove(player);
        return click != null && click[0] == pos.getX()
            && click[1] == pos.getY()
            && click[2] == pos.getZ()
            && click[3] == level.getGameTime();
    }

    /**
     * Whether a stack is vanilla bone meal.
     *
     * <p>
     * The game takes exactly the stack in hand when bone meal is allowed, so a handful of this in a real player's hand
     * is a handful spent. Anything else applying it may have spent nothing.
     */
    private static boolean isBoneMeal(ItemStack stack) {
        return stack != null && !stack.isEmpty() && stack.getItem() == net.minecraft.world.item.Items.BONE_MEAL;
    }

    /**
     * A machine standing in for a player. Both older editions ask whether the player is Forge's {@code FakePlayer},
     * which the shared module cannot name; a machine's player has no connection, which is how the rest of this edition
     * tells them apart.
     */
    private static boolean isMachine(Player player) {
        return com.trmtgtnh.util.Machines.is(player);
    }

    // ------------------------------------------------------------------
    // Spawning
    // ------------------------------------------------------------------

    /**
     * Whether a warded block bars this mob from spawning here.
     *
     * <p>
     * A mob spawns standing on the block beneath the spawn point, so the ward that matters is the
     * one on that ground block - a floor warded against hostiles keeps them off itself, which is
     * what building a peaceful patch should mean. Only a natural spawn is refused; a spawner or a
     * spawn egg is the player's own doing and is left alone.
     *
     * <p>
     * Answered rather than acted on, because the two loaders cancel a spawn in entirely different
     * ways and neither of them is this class's business.
     *
     * @return true when this spawn should be refused
     */
    public static boolean spawnBarred(Level level, LivingEntity living, double x, double y, double z,
        boolean fromSpawner) {
        if (!TrmtConfig.wardEnabled || fromSpawner) return false;
        if (level == null || level.isClientSide() || living == null) return false;

        boolean hostile = living instanceof Enemy;
        boolean passive = living instanceof Animal;
        if (!hostile && !passive) return false;

        int gx = Mth.floor(x);
        int gy = Mth.floor(y) - 1;
        int gz = Mth.floor(z);
        ErosionEntry entry = ErosionStore.get()
            .getEntry(level, gx, gy, gz);
        if (entry == null) return false;

        return (hostile && entry.wardsHostile()) || (passive && entry.wardsPassive());
    }

    // ------------------------------------------------------------------
    // Explosions
    // ------------------------------------------------------------------

    /** Whether a spared block has been reported yet, so the log says it once a session. */
    private static boolean sparedReported;

    /**
     * The strength the last blast was read at, or -1 before any: what each loader's hook handed over, which the
     * harness's matched part reads back to say it is the explosion's own.
     */
    public static volatile float lastBlastSize = -1f;

    /**
     * A blast that has actually happened, with the list of what it is about to take.
     *
     * <p>
     * After the blast is settled rather than before, because a blast that can still be cancelled
     * should not scour anything. The list is the explosion's own, filled in before this is called and
     * destroyed from afterwards, and the same list is what the server sends a watching client to draw
     * - so taking a position out of it here is the whole of sparing it, on both sides, with nothing
     * else to keep in step.
     *
     * <p>
     * The centre comes in as three numbers rather than off the explosion, and that is the one place
     * this file pays for having two loaders. One of them patches a getter onto the explosion and the
     * other does not; both hooks know where the blast was, so both can say.
     *
     * @param affected the blast's own list, which this removes spared blocks from in place
     */
    public static void exploded(Level level, double centreX, double centreY, double centreZ, float size,
        List<BlockPos> affected) {
        exploded(level, centreX, centreY, centreZ, size, affected, null);
    }

    /**
     * The same, with the creature that set the blast off, whose spreads file shapes its wear: a creeper, the
     * player who lit the TNT, or null where nothing did.
     */
    public static void exploded(Level level, double centreX, double centreY, double centreZ, float size,
        List<BlockPos> affected, net.minecraft.world.entity.Entity source) {
        if (level == null || level.isClientSide()) return;
        lastBlastSize = size;
        // Before the wear switch rather than behind it, and before the list is read below, so a
        // spared block is neither destroyed nor counted as ground about to be.
        spareReinforced(level, affected, size);
        if (!TrmtConfig.enabled || !TrmtConfig.explosionWear || size <= 0f) return;
        // Remembered, not scoured: this is called with every affected block still standing and about
        // to be taken, and ground scoured now is ground under a block that is gone a moment later -
        // sheltered by it, so the crater's floor and walls came out unworn. The engine scours it at
        // the end of this tick, once the blocks have gone (0.9.228; ErosionEngine.blastLater).
        ErosionEngine.get()
            .blastLater(level, centreX, centreY, centreZ, size, source);
    }

    /**
     * Takes every reinforced block that withstands this blast out of the list it is about to destroy.
     *
     * <p>
     * The whole of what makes reinforcement blast-proof, and for as long as reinforcement existed in
     * the 1.7.10 edition it was missing there. The rule was written, both ceilings were configurable,
     * the tooltip said blast-proof and so did the guide, and nothing ever asked: a block reinforced
     * three times went up with the rest of the crater.
     *
     * <p>
     * Not behind the master switch or the blast-wear one. Both keep every record, reinforcement
     * included, and a block that stopped being blast-proof because somebody paused the paths would be
     * an irreversible edit nobody asked for. Only the reinforcement feature's own switch turns this
     * off, and that is asked inside {@link Reinforcement#survives}.
     */
    private static void spareReinforced(Level level, List<BlockPos> affected, float size) {
        if (!TrmtConfig.reinforceEnabled || size <= 0f) return;
        if (affected == null || affected.isEmpty()) return;
        int spared = 0;
        for (Iterator<BlockPos> it = affected.iterator(); it.hasNext();) {
            BlockPos at = it.next();
            if (!Reinforcement.survives(level, at.getX(), at.getY(), at.getZ(), size)) continue;
            it.remove();
            spared++;
        }
        if (spared > 0 && !sparedReported) {
            sparedReported = true;
            Trmt.LOG.info(
                "A blast of size {} left {} reinforced block(s) standing; reinforcement is holding",
                Float.valueOf(size),
                Integer.valueOf(spared));
        }
    }
}
