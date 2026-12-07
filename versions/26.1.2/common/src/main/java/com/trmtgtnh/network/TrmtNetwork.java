package com.trmtgtnh.network;

import java.util.Collections;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.entity.player.Player;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.erosion.ChunkErosionData;

/**
 * The channel between the server's erosion data and each client's overlay.
 *
 * <p>
 * Nothing is sent to a player until their client announces itself with a
 * {@link PacketHello}, so a client that has not asked is sent nothing, and a server that has
 * not been asked sends nothing. It is not what makes the mod optional - a client without it
 * cannot join a server that has it at all, since a loader refuses a client missing a server's
 * blocks and items - but it doubles as the per-client opt-out: a player who has switched the overlay off simply
 * stops being a subscriber, and the server stops spending bandwidth on them while carrying
 * on tracking for everyone else.
 *
 * <p>
 * Which messages exist, and in what order, is {@link Packets} rather than a list in this class.
 * Forge needs a number per message and Fabric needs a name per message, so the list is kept once in
 * terms this mod owns and each loader turns it into what it needs. <strong>That order is a wire
 * format</strong> - Forge's ids come from it - which is why it lives in a class of its own with a
 * test on it rather than in the middle of this one.
 *
 * <p>
 * <strong>Every send is here.</strong> {@code sendAirSwingIfMissed} was the last and waited on the
 * asking rather than on the answering: both older editions notice an air swing from an item method
 * Forge adds, and the other loader has nothing of the sort. What asks now is the client's own attack
 * handling, which is vanilla's and the same on both - see {@code AirSwing}.
 *
 */
public final class TrmtNetwork {

    /**
     * What a loader module supplies once it has a channel: two ways to send, and nothing else.
     *
     * <p>
     * Forge has one channel carrying numerically-identified messages and Fabric has a
     * {@code Identifier} per message type with no channel object at all, so the two share no
     * shape worth pretending about. What they do share is these two verbs, and every one of the
     * twenty sends in this class is one of them.
     */
    public interface Channel {

        /** To one player, who is on the other end of a connection this server owns. */
        void sendTo(Message message, ServerPlayer player);

        /** From a client to the server it is connected to. */
        void sendToServer(Message message);
    }

    private static volatile Channel channel;

    private static volatile boolean complained;

    /** Tells this how to send. Called by each loader module once its channel exists. */
    public static void use(Channel loaders) {
        channel = loaders;
    }

    /** Forgets it again. For tests, which must not leak a channel into the next one. */
    public static void forget() {
        channel = null;
        complained = false;
        serverProtocol = -1;
    }

    /** Whether a loader has given this a way to send yet. */
    public static boolean wired() {
        return channel != null;
    }

    /**
     * Client side: the protocol the server this client is on named in its rules, or -1 until they name one and again
     * once the client leaves it (0.9.229). A client joins servers of other builds, and a server disconnects a
     * client for a message it never registered: 1.7.10's channel for a number it does not know, the other loaders for
     * a payload. So a message newer than a server's protocol is not sent to it. A server before 0.9.228 sends no
     * server tail and names none, which leaves this -1. Volatile: a loader may read it on a thread other than the
     * one that heard the rules.
     */
    private static volatile int serverProtocol = -1;

    /** Client side: the server's rules named its protocol, or -1 where they carried no server tail. */
    public static void heardServerProtocol(int protocol) {
        serverProtocol = protocol;
    }

    /** Client side: this client left its server, whose protocol says nothing of the next one's, nor its clears. */
    public static void leftServer() {
        serverProtocol = -1;
        owesNoClear();
    }

    /**
     * Client side: the clears owed to this client's own hellos saying the overlay is off (0.9.229, the review of far
     * terrain following the switch). A server answers such a hello with a clear-all ({@link #answerHello}), which is no
     * heal, so Distant Horizons' far terrain keeps what it remembers across that clear and no other
     * ({@code DistantColors.forgetAll}): a server unsubscribing this client after its mod or rules changed
     * ({@link #reconcileNow}), or refusing it, has it forget everything, switched off or not. Counted rather than
     * flagged, since each hello saying off is answered by a clear of its own. Let go of wherever no such answer will
     * come: a hello saying on, answered with the ground; a server whose rules hold the overlay on, which answers no
     * hello with a clear ({@code ServerRules.hold}); this client leaving the server ({@link #leftServer}); and far
     * terrain asking of another world ({@code DistantColors}), whose remembered colors are forgotten anyway.
     */
    private static final AtomicInteger owedClears = new AtomicInteger();

    /** Client side: takes one clear owed to a hello saying the overlay is off; true where one was owed. */
    public static boolean takeClearOwed() {
        for (;;) {
            int owed = owedClears.get();
            if (owed <= 0) return false;
            if (owedClears.compareAndSet(owed, owed - 1)) return true;
        }
    }

    /** Client side: how many such clears are still owed, for the harness's line. */
    public static int clearsOwed() {
        return owedClears.get();
    }

    /** Client side: no such clear will come (see {@link #owedClears}). */
    public static void owesNoClear() {
        owedClears.set(0);
    }

    /**
     * Client side: this client joined a server, or was moved to another (review , 0.9.229). Leaving forgets the
     * last server's protocol only on a client tick with no world, and a proxy moving a client between its servers
     * (Velocity, BungeeCord) or a transfer can bring it to the next one with no such tick: it went on naming the last
     * server's protocol, and sent the press to a server that may never have registered it. So each loader's login
     * hook calls this as the game handles the server's login: the protocol is forgotten at once, and again behind
     * whatever the last server sent that still waits in this mod's queue, its rules among them, so they do not name
     * it to the next server. The next server's own rules name its own.
     */
    public static void joinedServer() {
        serverProtocol = -1;
        com.trmtgtnh.util.MainThread.onClient(TrmtNetwork::leftServer);
    }

    /**
     * Sends one message to one player.
     *
     * <p>
     * The argument order is 1.12.2's and is kept on purpose: twenty call sites in this file read
     * {@code channel.sendTo(packet, player)}, and keeping the order means none of them was rewritten
     * to get here. The same goes for the name.
     */
    public static void sendTo(Message message, ServerPlayer player) {
        Channel on = reaching();
        if (on != null && message != null && player != null) on.sendTo(message, player);
    }

    /** Sends one message from this client to its server. */
    public static void sendToServer(Message message) {
        Channel on = reaching();
        if (on != null && message != null) on.sendToServer(message);
    }

    /**
     * The channel, or null having said so once.
     *
     * <p>
     * Once, because the busiest caller is a delta sent as ground wears under somebody walking, and a
     * line per step would be the kind of log nobody reads.
     */
    private static Channel reaching() {
        Channel on = channel;
        if (on == null && !complained) {
            complained = true;
            Trmt.LOG.warn(
                "Nothing has given this edition a way to send, so no client will be told what the "
                    + "erosion engine changes. The ground still wears and heals; nobody is watching. "
                    + "The loader module should call TrmtNetwork.use() as it starts; this is said "
                    + "once.");
        }
        return on;
    }

    /**
     * Players who want overlay updates. Keyed by UUID so it survives dimension changes and
     * respawns.
     *
     * <p>
     * Concurrent of need here, where the other edition had it as insurance. It wrote that a concurrent set
     * costs nothing over a plain one and stays sound for anything reaching it from another thread, as
     * packet handlers do from 1.8 to 1.12.2. This is that version: a hello arrives on the network thread
     * and writes this set while the server thread is reading it to decide who to send a delta to.
     */
    private static final Set<UUID> subscribers = Collections.newSetFromMap(new ConcurrentHashMap<UUID, Boolean>());

    /**
     * What each player asked for when its client said hello, kept whether or not it was granted.
     *
     * <p>
     * The subscriber set above records the answer, and the answer rests on things that change while
     * players stay connected: whether the mod is enabled, and whether ruts are real. A player whose
     * hello arrived while the mod was off was refused, and with the question thrown away there was
     * nothing to ask again when it came back on - they saw no wear at all until they reconnected.
     * Present only for a client that has said hello, which is how a player still part way through
     * joining is told apart from one that said no.
     */
    private static final java.util.Map<UUID, Boolean> wanted = new ConcurrentHashMap<UUID, Boolean>();

    /**
     * The protocol this build speaks on the wire: what a client and a server must agree on to read each other. 1 is
     * every build before 0.9.223, whose hello says nothing of it; 2 from 0.9.223 - the 1.16.5 surface table carries a
     * doubled slab in its spare nibble, and the rules carry {@code settleOnWornGround} and the chunk tamper's limits
     *; 3 from 0.9.229, taken once in
     * every edition and shared by the rules' Faithful Mode tail and the surface table's shapes. Moved only with a coordinated change across all editions.
     */
    public static final int PROTOCOL = 3;

    /** The protocol each player's hello said, 1 for a hello that said none. Forgotten with the player. */
    private static final java.util.Map<UUID, Integer> protocols = new ConcurrentHashMap<UUID, Integer>();

    /** The players already told this visit that their build is older than the server's. */
    private static final java.util.Set<UUID> toldToUpdate = ConcurrentHashMap.newKeySet();

    private TrmtNetwork() {}

    // ------------------------------------------------------------------
    /** Shows one player a wear-pattern preview. Their client only; nothing is written anywhere. */
    public static void sendDevPreview(ServerPlayer player, int mode) {
        if (wired() && player != null) sendTo(new PacketDevPreview(mode), player);
    }

    /** Tells one player's snapshot screen which slots hold something. */
    public static void sendSnapshotState(ServerPlayer player, int flags) {
        if (wired() && player != null) sendTo(new PacketSnapshotState(flags), player);
    }

    /** Client side: ask the server for the exact wear numbers at one position. */
    public static void requestInspection(int x, int y, int z) {
        if (wired()) sendToServer(new PacketInspect(x, y, z));
    }

    /**
     * Client side: a press of the attack key began on this block, with a chunk tamper in reinforce mode. Sent
     * only to a server whose rules named a protocol that carries it, since an older server would disconnect the player
     * for using a tamper; a server that hears no press from this client keeps the two-tick rule for it.
     */
    public static void sendTamperPress(int x, int y, int z) {
        if (wired() && serverProtocol >= PacketTamperPress.SINCE_PROTOCOL) sendToServer(new PacketTamperPress(x, y, z));
    }

    /** Client side: the modifier key went down or came up, which the tools read. */
    public static void sendModifier(boolean down) {
        if (wired()) sendToServer(new PacketModifier(down));
    }

    /** Sends a tamper's settings to the server, which applies them to the held item. */
    public static void sendTamperSettings(int reach, int steps, int mode, int reinforceLevel) {
        if (wired()) sendToServer(new PacketTamperSettings(reach, steps, mode, reinforceLevel));
    }

    /** Client side: a button on the snapshot screen. */
    public static void sendSnapshotAction(int action) {
        if (wired()) sendToServer(new PacketSnapshotAction(action));
    }

    /** Client side: a whole config, pushed from the editor to the server that will keep it. */
    public static void pushConfig(java.util.List<String> lines) {
        if (wired()) sendToServer(new PacketPushConfig(lines));
    }

    /** Asks the server to change what a mob does to the ground. Refused there unless allowed. */
    public static void editMob(int action, String entity) {
        if (wired()) sendToServer(new PacketEditMob(action, entity));
    }

    /**
     * Client side: a tool was swung, and if it was swung at nothing the server is told.
     *
     * <p>
     * The checks that decide whether there is anything to tell live in {@code AirSwing}, which is
     * where the question is asked from; this is only the sending. Both older editions put the whole
     * test in this method because the question is asked from an item method there and the item has
     * nowhere better to put it.
     */
    public static void sendAirSwingIfMissed(net.minecraft.world.entity.player.Player swinger) {
        if (wired() && swinger != null) sendToServer(new PacketAirSwing());
    }

    /** Asks the server to file a block under a surface family, or to stop it wearing at all. */
    public static void editFamily(int action, String block, int family) {
        if (wired()) sendToServer(new PacketEditFamily(action, block, family));
    }

    /**
     * Client side: move a golem's home to a place somebody typed rather than walked to.
     *
     * <p>
     * The screen's "here" button goes through the container's own button channel, because that is a
     * press on a window the server already has open. A typed coordinate cannot go that way - a
     * button press carries one number and this carries three - so it is a message of its own, and
     * the only one the golem needs.
     *
     * <p>
     * Unchecked here on purpose. The screen bounds-checks before sending, so a place the server
     * would refuse is one it never claims to have sent; and {@link PacketGolemHome} checks again on
     * arrival, because the first check is on the far side of a connection.
     */
    public static void setGolemHome(int entityId, int x, int y, int z) {
        if (wired()) sendToServer(new PacketGolemHome(entityId, x, y, z));
    }

    // ------------------------------------------------------------------
    // Subscriptions
    // ------------------------------------------------------------------

    public static void setSubscribed(ServerPlayer player, boolean subscribed) {
        if (player == null) return;
        UUID id = player.getUUID();
        if (id == null) return;
        if (subscribed) {
            subscribers.add(id);
        } else {
            subscribers.remove(id);
        }
    }

    public static boolean isSubscribed(Player player) {
        UUID id = player == null ? null : player.getUUID();
        return id != null && subscribers.contains(id);
    }

    public static void forget(ServerPlayer player) {
        if (player == null || player.getUUID() == null) return;
        subscribers.remove(player.getUUID());
        wanted.remove(player.getUUID());
        protocols.remove(player.getUUID());
        probeLines.remove(player.getUUID());
        toldToUpdate.remove(player.getUUID());
        tableSent.remove(player.getUUID());
        clientRuleFormats.remove(player.getUUID());
        patternFormats.remove(player.getUUID());
        settingsAsks.remove(player.getUUID());
    }

    /**
     * Answers a player's hello, on the server thread, by the same rule a reconciliation uses.
     *
     * <p>
     * Handed to the end of the tick by the hello's handler rather than decided in it, and here that is
     * load-bearing rather than tidy. In 1.7.10 the handler already runs on the server thread and the move
     * bought no safety; the other edition kept it anyway, against the version this one is. Deciding in the
     * handler on 1.12.2 means deciding on the network thread, which could read the mod as off a moment
     * before an enable switched it on and write that stale answer over the enable's, leaving a player who
     * had asked for wear unsubscribed while the mod was on. And sending the surroundings walks the loaded
     * chunks, which only the server thread may do at all - so on this version the queue is not a
     * precaution against a throw but the only correct place for this work. A refusal still sends the rules, which a
     * client needs whether or not it is
     * shown any ground, and a clear, so nothing left from a previous server is drawn.
     */
    public static void answerHello(ServerPlayer player) {
        UUID id = player == null ? null : player.getUUID();
        Boolean asked = id == null ? null : wanted.get(id);
        // Gone again before the answer, and forgotten on the way out.
        if (asked == null) return;
        boolean should = shouldReceive(asked.booleanValue());
        setSubscribed(player, should);
        PacketServerRules.sendTo(player);
        tellToUpdateIfOlder(player);
        // The server's wear patterns travel with its rules (trmtr-api 1.1.0).
        sendPatterns(player);
        if (should) {
            sendSurroundings(player);
        } else {
            sendClearAll(player);
        }
    }

    /**
     * Which surface table each player was last sent, by fingerprint, since the rules last named one to
     * them. So an ask that crossed with a table already on its way costs nothing.
     */
    private static final java.util.Map<UUID, Long> tableSent = new ConcurrentHashMap<UUID, Long>();

    /** Client side: asks the server for the surface table it named in its rules. */
    public static void requestSurfaceTable(long fingerprint) {
        if (wired()) sendToServer(new PacketSurfaceTableRequest(fingerprint));
    }

    /**
     * Forgets which table a player was sent, because the rules are about to name one to them again.
     *
     * <p>
     * A client stops using a server's table without a word to the server: it hands the table back the
     * moment the rules name one that matches its own file. A record kept past that point answered the
     * client's next ask for the table it had handed back - an operator undoing a family edit and then
     * making it again is all it took - with silence, and a client asks only once for each table, so it
     * wore its own for the rest of the visit while the server wore another. Forgotten on every
     * announcement rather than only a different one, so no record outlives the rules it answered: the
     * next ask is always for a table the client has just been told about.
     */
    public static void tableAnnounced(ServerPlayer player) {
        if (player != null && player.getUUID() != null) tableSent.remove(player.getUUID());
    }

    /**
     * Sends a player the surface table in use. Server thread.
     *
     * <p>
     * Skipped for a player already sent this very table since the rules last named one to them, which
     * is all a repeated ask can be. Refused,
     * and said once, for a table too large to send whole: the client then keeps its own, which is
     * the behaviour every version before this had.
     */
    public static void sendSurfaceTable(ServerPlayer player) {
        if (!wired() || player == null || player.getUUID() == null) return;
        // A client older than this protocol reads a table's keys as block ids, and this one's carry a slab's form
        // in their low four bits: it keeps its own table rather than misread this one, and has been
        // told to update (tellToUpdateIfOlder).
        if (protocolOf(player) < PROTOCOL) return;
        long fingerprint = com.trmtgtnh.surface.SurfaceRegistry.fingerprint();
        Long already = tableSent.get(player.getUUID());
        if (already != null && already.longValue() == fingerprint) return;
        byte[] bytes;
        try {
            bytes = com.trmtgtnh.surface.SurfaceRegistry.encodedTable();
        } catch (RuntimeException unpackable) {
            Trmt.LOG.warn("Could not pack the surface table for {}; they keep their own", player.getGameProfile().name(), unpackable);
            return;
        }
        if (bytes.length > com.trmtgtnh.surface.SurfaceTableCodec.MAX_COMPRESSED) {
            if (!tableTooLargeSaid) {
                tableTooLargeSaid = true;
                Trmt.LOG.warn(
                    "The surface table is {} bytes compressed, too large to send; clients keep their own",
                    Integer.valueOf(bytes.length));
            }
            return;
        }
        tableSent.put(player.getUUID(), Long.valueOf(fingerprint));
        sendTo(
            new PacketSurfaceTable(fingerprint, com.trmtgtnh.surface.SurfaceRegistry.groundCoverHoldsOn(), bytes),
            player);
    }

    private static volatile boolean tableTooLargeSaid;

    /**
     * Records what a client asked for in its hello, from the hello's handler: the server thread in 1.7.10,
     * like every other touch of this map. Concurrent anyway, for the reason the subscriber set gives.
     */
    public static void rememberWanted(ServerPlayer player, boolean wants) {
        UUID id = player == null ? null : player.getUUID();
        if (id != null) wanted.put(id, Boolean.valueOf(wants));
    }

    /**
     * Whether a player who asked this should be receiving wear under the rules as they stand.
     *
     * <p>
     * The one rule, asked by a hello and by every later reconciliation alike, so the two cannot come
     * to disagree. Real ruts subscribe a client whatever it asked, because it will be walking down
     * into hollows and had better be able to see them; nothing is sent while the mod is off.
     */
    /**
     * Whether each player's client wants The One Probe to show this mod's lines, as its hello last said (0.9.224).
     * Forgotten with the player.
     */
    private static final java.util.Map<UUID, Boolean> probeLines = new ConcurrentHashMap<UUID, Boolean>();

    /** Records what a player's hello said of The One Probe's lines. Network thread; read on the server thread. */
    public static void rememberProbeLines(ServerPlayer player, boolean shown) {
        UUID id = player == null ? null : player.getUUID();
        if (id != null) probeLines.put(id, Boolean.valueOf(shown));
    }

    /**
     * Whether The One Probe shows this mod's lines to this player: what their client's hello said, or this machine's
     * own setting for a player whose client has said nothing yet - which on a single-player world is the same client.
     */
    public static boolean probeLinesFor(Player player) {
        UUID id = player == null ? null : player.getUUID();
        Boolean said = id == null ? null : probeLines.get(id);
        return said == null ? TrmtConfig.probeLines : said.booleanValue();
    }

    /**
     * Whether this player's client is drawing worn ground: the overlay it asked for in its hello, or held on by real
     * ruts - what the server's rules tell that client to do - and the mod on. For a player whose client has said
     * nothing yet, this machine's own answer. So The One Probe, whose lines are written here, says of a square what
     * that player sees, as Hwyla and Jade say what their client draws.
     */
    public static boolean drawsWearFor(Player player) {
        UUID id = player == null ? null : player.getUUID();
        Boolean asked = id == null ? null : wanted.get(id);
        if (asked == null) return TrmtConfig.enabled && TrmtConfig.overlayVisible();
        return shouldReceive(asked.booleanValue());
    }

    /** Records the protocol a player's hello said. Network thread; read on the server thread. */
    public static void rememberProtocol(ServerPlayer player, int protocol) {
        UUID id = player == null ? null : player.getUUID();
        if (id != null) protocols.put(id, Integer.valueOf(protocol));
    }

    // ------------------------------------------------------------------
    // A server's rules for its players' settings (0.9.229)
    // ------------------------------------------------------------------

    /** The client rules format each player's hello said it reads, 0 for none. Forgotten with the player. */
    private static final java.util.Map<UUID, Integer> clientRuleFormats = new ConcurrentHashMap<UUID, Integer>();

    /** The copy each operator asked for and has not been answered: the ask's number and the strength. */
    private static final java.util.Map<UUID, int[]> settingsAsks = new ConcurrentHashMap<UUID, int[]>();

    private static final AtomicInteger asks = new AtomicInteger((int) (System.nanoTime() & 0x7FFFFFFF));

    private static volatile boolean unreadableRulesSaid;

    /** Records the client rules format a player's hello said. */
    public static void rememberClientRules(ServerPlayer player, int format) {
        UUID id = player == null ? null : player.getUUID();
        if (id != null) clientRuleFormats.put(id, Integer.valueOf(format));
    }

    /**
     * Whether a player's game reads this server's client rules, and so can answer the copy command's ask. A client too
     * old to say so has no type for the ask, so it is never sent one. NeoForge would refuse the send anyway (read from
     * 26.1.2.122's NetworkRegistry: checkPacket throws for a payload the other end did not negotiate, and the channel
     * asks hasChannel first), and refuses to decode a payload it has no registration for; on Forge and Fabric this
     * test is the whole guard.
     */
    public static boolean readsClientRules(ServerPlayer player) {
        UUID id = player == null ? null : player.getUUID();
        Integer format = id == null ? null : clientRuleFormats.get(id);
        return format != null && format.intValue() >= com.trmtgtnh.util.ClientSettingRules.FORMAT;
    }

    /**
     * Client side: the rules a server's packet carried, or none. None for an older server, which sent no tail, and for
     * bytes this build cannot read, which it says once and leaves alone rather than half applying.
     */
    public static java.util.List<com.trmtgtnh.util.ClientSettingRules.Rule> clientRulesIn(byte[] bytes) {
        if (bytes == null) return java.util.Collections.emptyList();
        java.util.List<com.trmtgtnh.util.ClientSettingRules.Rule> rules = com.trmtgtnh.util.ClientSettingRules
            .decode(bytes);
        if (rules != null) return rules;
        if (!unreadableRulesSaid) {
            unreadableRulesSaid = true;
            Trmt.LOG.info(
                "This server sets some of your TRMT settings in a form this build cannot read; your own settings stand");
        }
        return java.util.Collections.emptyList();
    }

    /**
     * Server side: asks an operator's game for its settings, for /trmt clientrules copy. Whether it was asked: not
     * where the player's game cannot answer.
     */
    public static boolean askForSettings(ServerPlayer player, com.trmtgtnh.util.ClientSettingRules.Strength strength) {
        if (!wired() || player == null || player.getUUID() == null || !readsClientRules(player)) return false;
        int ask = asks.incrementAndGet();
        settingsAsks.put(player.getUUID(), new int[] { ask, strength.ordinal() });
        sendTo(new PacketClientSettingsAsk(ask), player);
        return true;
    }

    /** Client side: answers a server's ask with this game's current settings. */
    public static void answerSettingsAsk(int ask) {
        if (!wired()) return;
        java.util.List<com.trmtgtnh.util.ClientSettingRules.Rule> mine = com.trmtgtnh.util.ClientSettingRules
            .answer(com.trmtgtnh.config.ClientSettingsHeld.current());
        sendToServer(new PacketClientSettingsCopy(ask, com.trmtgtnh.util.ClientSettingRules.encode(mine)));
    }

    /**
     * Server side: an operator's game answered. Taken only for the ask this server sent that player and has not seen
     * answered, only while they are still an operator, and every setting checked against this server's own.
     */
    public static void takeSettingsCopy(ServerPlayer player, int ask, byte[] bytes) {
        UUID id = player == null ? null : player.getUUID();
        int[] asked = id == null ? null : settingsAsks.get(id);
        if (asked == null || asked[0] != ask) {
            Trmt.LOG.info(
                "Ignored settings sent by {} that this server did not ask for",
                player == null ? "?" : player.getGameProfile().name());
            return;
        }
        settingsAsks.remove(id);
        // Level 2, which from 1.21.11 is the game master's permission rather than a number; the same operators.
        if (!player.permissions().hasPermission(net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)) {
            tellCopy(player, net.minecraft.ChatFormatting.RED, com.trmtgtnh.util.ClientSettingRules.COPY_NEEDS_AN_OPERATOR);
            return;
        }
        java.util.List<com.trmtgtnh.util.ClientSettingRules.Rule> sent = com.trmtgtnh.util.ClientSettingRules
            .decode(bytes);
        if (sent == null) {
            tellCopy(player, net.minecraft.ChatFormatting.RED, com.trmtgtnh.util.ClientSettingRules.COPY_UNREADABLE);
            return;
        }
        java.util.Map<String, String> values = new java.util.LinkedHashMap<String, String>();
        for (com.trmtgtnh.util.ClientSettingRules.Rule each : sent) {
            values.put(each.id, each.value);
        }
        com.trmtgtnh.util.ClientSettingRules.Strength strength = com.trmtgtnh.util.ClientSettingRules.Strength
            .values()[asked[1]];
        java.util.List<String> problems = com.trmtgtnh.config.ClientSettingsBook.copy(values, strength);
        tellCopy(
            player,
            net.minecraft.ChatFormatting.GREEN,
            com.trmtgtnh.util.ClientSettingRules.copiedWords(com.trmtgtnh.config.ClientSettingsBook.size(), strength));
        for (String problem : problems) {
            tellCopy(player, net.minecraft.ChatFormatting.GRAY, "Left out: " + problem);
        }
        Trmt.LOG.info(
            "{} copied their settings to this server's client rules: {} rule(s), {} left out",
            player.getGameProfile().name(),
            Integer.valueOf(com.trmtgtnh.config.ClientSettingsBook.size()),
            Integer.valueOf(problems.size()));
    }

    private static void tellCopy(ServerPlayer player, net.minecraft.ChatFormatting color, String words) {
        player.sendSystemMessage(Component.literal(words)
            .withStyle(color));
    }

    /** The protocol a player's hello said, or 1 - every build before 0.9.223 - for one that has said none. */
    public static int protocolOf(ServerPlayer player) {
        UUID id = player == null ? null : player.getUUID();
        Integer said = id == null ? null : protocols.get(id);
        return said == null ? 1 : said.intValue();
    }

    /**
     * Tells a player whose build speaks an older protocol than this server's to update, once a visit (0.9.223). In
     * plain words rather than a translation key, because an older build has no key for it.
     */
    static void tellToUpdateIfOlder(ServerPlayer player) {
        if (player == null || protocolOf(player) >= PROTOCOL) return;
        UUID id = player.getUUID();
        if (id == null || !toldToUpdate.add(id)) return;
        player.sendSystemMessage(net.minecraft.network.chat.Component.literal(updateWords())
                .withStyle(net.minecraft.ChatFormatting.YELLOW));
    }

    /** What a player whose build is older than this server's is told. */
    static String updateWords() {
        return "[TRMT: Reimagined] This server runs " + com.trmtgtnh.Trmt.version()
            + ", which shares worn ground in a newer form than your copy of the mod reads. Update TRMT: Reimagined"
            + " to " + com.trmtgtnh.Trmt.version() + " or newer to see worn ground as this server has it.";
    }

    public static boolean shouldReceive(boolean wants) {
        return (wants || TrmtConfig.physicalDecayCollides()) && TrmtConfig.enabled;
    }

    /**
     * Brings every connected player's subscription into line with the rules as they now stand.
     *
     * <p>
     * A hello is answered once, when a player joins, and until this existed nothing asked the
     * question again. So the two changes that should start wear flowing to a player already
     * connected - the mod being enabled, and ruts becoming real - started nothing: whoever they newly
     * applied to saw no wear until they rejoined, and re-enabling after a disable left every player
     * looking at the empty overlay the disable had cleared. Anybody who should now receive wear is
     * subscribed and sent the rules and what is loaded around them, exactly as a join does; anybody
     * who should not is let go and sent a clear. The clear is not a courtesy: a client that stops
     * receiving updates but keeps its cache holds wear that goes on changing without it, and paints
     * every bit of that stale picture straight back the moment it is subscribed again.
     *
     * <p>
     * Server thread only, and a no-op without a running server - which is what makes it safe to call
     * from a reload that, on a client connected to somebody else's server, runs on the client thread.
     * Idempotent: a player whose subscription is already right is not touched, so calling it after
     * every reload costs a walk over the player list and nothing else.
     */
    public static void reconcileSubscriptions() {
        if (Trmt.runningServer() == null) return;
        // Every caller today is already on the server thread, or on a client with no server of its own and
        // so gone at the line above: CommandTrmt hands a command from any other thread over whole, and a
        // config screen's reload is queued. This walks the player list and the loaded chunks, which only
        // the server thread may touch, so anything that does arrive from elsewhere is queued there
        // instead, once.
        if (!Trmt.onServerThread()) {
            com.trmtgtnh.util.MainThread.onServer(new Runnable() {

                @Override
                public void run() {
                    reconcileNow();
                }
            });
            return;
        }
        reconcileNow();
    }

    private static void reconcileNow() {
        net.minecraft.server.MinecraftServer server = Trmt.runningServer();
        if (!wired() || server == null || server.getPlayerList() == null) return;
        int joined = 0;
        for (Object candidate : server.getPlayerList()
            .getPlayers()) {
            if (!(candidate instanceof ServerPlayer)) continue;
            ServerPlayer player = (ServerPlayer) candidate;
            UUID id = player.getUUID();
            Boolean asked = id == null ? null : wanted.get(id);
            // No hello yet, so no client of this mod to send anything to.
            if (asked == null) continue;
            boolean should = shouldReceive(asked.booleanValue());
            if (should == isSubscribed(player)) continue;
            setSubscribed(player, should);
            if (!should) {
                sendClearAll(player);
                continue;
            }
            PacketServerRules.sendTo(player);
            sendSurroundings(player);
            joined++;
        }
        if (joined > 0) {
            Trmt.LOG.info(
                "Sent the surrounding wear to {} player(s) the changed rules now subscribe",
                Integer.valueOf(joined));
        }
    }

    /**
     * Sends every chunk a player is already watching. Chunks they start watching later arrive
     * through the normal chunk-watch path.
     *
     * <p>
     * Here rather than inside the hello's handler, because a join is no longer the only moment a
     * player starts receiving wear.
     */
    public static void sendSurroundings(ServerPlayer player) {
        if (player == null || player.level() == null) return;
        int dimension = com.trmtgtnh.erosion.ErosionStore.get()
            .indexOf(player.level());
        int centreX = ((int) Math.floor(player.getX())) >> 4;
        int centreZ = ((int) Math.floor(player.getZ())) >> 4;
        // Only what this player has actually been sent: the same rule every later update follows, so the
        // two cannot disagree about which chunks a client should hold. Walked over a square a chunk wider
        // than the one the server watches, because that square is not quite the one its setting names:
        // the radius is held between three and thirty-two here - this version's own chunk map's limit, where
        // 1.7.10's is twenty, and the number copied from it left chunks 22 to 32 out with no wear - and the square is centred where the player last
        // moved a whole chunk rather than where they stand now, which can be a chunk behind. Walked from
        // the setting and the standing position, a ring of watched chunks was sent no wear at all -
        // after /trmt enable, a reload, or a player switching wear back on - and nothing sent it later,
        // because each of those chunks had already had its watch event while the player was not
        // subscribed. The test inside trims the square to what was really sent.
        net.minecraft.server.MinecraftServer server = Trmt.runningServer();
        int range = server == null || server.getPlayerList() == null ? TrmtConfig.overlayDistanceChunks
            : net.minecraft.util.Mth.clamp(
                server.getPlayerList()
                    .getViewDistance(),
                3,
                32) + 1;

        for (int dx = -range; dx <= range; dx++) {
            for (int dz = -range; dz <= range; dz++) {
                if (!watching(player.level(), player, centreX + dx, centreZ + dz)) continue;
                ChunkErosionData data = com.trmtgtnh.erosion.ErosionStore.get()
                    .getChunk(dimension, centreX + dx, centreZ + dz);
                if (data != null && !data.isEmpty()) {
                    sendChunkTo(player, centreX + dx, centreZ + dz, data);
                }
            }
        }
    }

    public static int subscriberCount() {
        return subscribers.size();
    }

    // ------------------------------------------------------------------
    // Sending
    // ------------------------------------------------------------------

    /** Sends one position's new appearance to everyone near enough to see it. */
    public static void sendDelta(Level world, int x, int y, int z, short state) {
        // Nothing goes out while the mod is disabled, here or in the three below. Switching it off
        // clears every client once, and a chunk loading afterwards used to send its wear straight
        // back - so paths reappeared under anybody who moved, while the server said disabled.
        if (world == null || world.isClientSide() || !wired() || !TrmtConfig.enabled) return;
        PacketErosionDelta packet = new PacketErosionDelta(x, y, z, state);
        for (Object candidate : world.players()) {
            if (!(candidate instanceof ServerPlayer)) continue;
            ServerPlayer player = (ServerPlayer) candidate;
            if (!isSubscribed(player)) continue;
            if (!watching(world, player, x >> 4, z >> 4)) continue;
            sendTo(packet, player);
        }
    }

    /** Sends one position's new glow to everyone near enough to see it. */
    public static void sendLightDelta(Level world, int x, int y, int z, int packed) {
        if (world == null || world.isClientSide() || !wired() || !TrmtConfig.enabled) return;
        PacketLightDelta packet = new PacketLightDelta(x, y, z, packed);
        for (Object candidate : world.players()) {
            if (!(candidate instanceof ServerPlayer)) continue;
            ServerPlayer player = (ServerPlayer) candidate;
            if (!isSubscribed(player)) continue;
            if (!watching(world, player, x >> 4, z >> 4)) continue;
            sendTo(packet, player);
        }
    }

    /**
     * Sends a chunk's lit positions to one player, if any of them are lit.
     *
     * <p>
     * Always paired with the wear packet rather than sent on its own schedule, so a client cannot
     * end up believing in a glow on a chunk whose ground it has not been told about.
     */
    private static void sendLightTo(ServerPlayer player, int chunkX, int chunkZ, ChunkErosionData data) {
        if (player == null || !wired()) return;
        PacketChunkLight light = PacketChunkLight.of(chunkX, chunkZ, data);
        if (light != null) sendTo(light, player);
    }

    /** Sends a whole chunk's worth of overlay to everyone watching it. */
    public static void sendChunkToWatchers(Level world, int chunkX, int chunkZ, ChunkErosionData data) {
        sendChunkToWatchers(world, chunkX, chunkZ, data, false);
    }

    /**
     * As above, and willing to say that a chunk has nothing left in it.
     *
     * <p>
     * A gesture that removed the last of a chunk's wear has to send that, because the client
     * lifts a ghost when a packet stops listing its position and a packet that is never sent
     * lists nothing at all. Callers that are only reporting what they found pass false, so a
     * chunk load over untouched ground still costs nothing.
     */
    public static void sendChunkToWatchers(Level world, int chunkX, int chunkZ, ChunkErosionData data,
        boolean evenIfEmpty) {
        if (world == null || world.isClientSide() || !wired() || !TrmtConfig.enabled) return;
        if (data == null) return;
        if (data.isEmpty() && !evenIfEmpty) return;

        PacketChunkErosion packet = PacketChunkErosion.of(chunkX, chunkZ, data, evenIfEmpty);
        if (packet == null) return;

        for (Object candidate : world.players()) {
            if (!(candidate instanceof ServerPlayer)) continue;
            ServerPlayer player = (ServerPlayer) candidate;
            if (!isSubscribed(player)) continue;
            if (!watching(world, player, chunkX, chunkZ)) continue;
            sendTo(packet, player);
            sendLightTo(player, chunkX, chunkZ, data);
        }
    }

    /** Sends one chunk to one player, used when that player starts watching it. */
    public static void sendChunkTo(ServerPlayer player, int chunkX, int chunkZ, ChunkErosionData data) {
        if (player == null || !wired() || data == null || data.isEmpty()) return;
        if (!TrmtConfig.enabled || !isSubscribed(player)) return;
        PacketChunkErosion packet = PacketChunkErosion.of(chunkX, chunkZ, data);
        if (packet != null) sendTo(packet, player);
        sendLightTo(player, chunkX, chunkZ, data);
    }

    /** Tells every subscriber to drop its overlays, for the server-side kill switch. */
    public static void broadcastClearAll() {
        if (!wired()) return;
        // The running server rather than the last one seen. A reload that turns the mod off runs
        // on the client thread whenever this machine has no server of its own, and a client that
        // opened a single-player world earlier in the session would otherwise walk the stale
        // MinecraftServer that world left behind.
        net.minecraft.server.MinecraftServer server = Trmt.runningServer();
        if (server == null || server.getPlayerList() == null) return;
        for (Object candidate : server.getPlayerList()
            .getPlayers()) {
            if (candidate instanceof ServerPlayer && isSubscribed((ServerPlayer) candidate)) {
                sendTo(new PacketClearAll(), (ServerPlayer) candidate);
            }
        }
    }

    /** Re-sends the rules to everyone, after a config reload changes them. */
    public static void broadcastRules() {
        // The running server, for the reason broadcastClearAll gives: a reload on a client with no
        // server of its own would otherwise walk one a single-player world left behind.
        net.minecraft.server.MinecraftServer server = Trmt.runningServer();
        if (!wired() || server == null || server.getPlayerList() == null) return;
        for (Object candidate : server.getPlayerList()
            .getPlayers()) {
            if (candidate instanceof ServerPlayer) {
                PacketServerRules.sendTo((ServerPlayer) candidate);
                sendPatterns((ServerPlayer) candidate);
            }
        }
    }

    // ------------------------------------------------------------------
    // A server's wear patterns (trmtr-api 1.1.0)
    // ------------------------------------------------------------------

    /** The wear patterns format each player's hello said it reads, 0 for none. Forgotten with the player. */
    private static final java.util.Map<UUID, Integer> patternFormats = new ConcurrentHashMap<UUID, Integer>();

    private static volatile boolean patternsTooLargeSaid;

    /** Records the wear patterns format a player's hello said. */
    public static void rememberPatterns(ServerPlayer player, int format) {
        UUID id = player == null ? null : player.getUUID();
        if (id != null) patternFormats.put(id, Integer.valueOf(format));
    }

    /**
     * Sends a player every wear pattern this server's data files define ("Server sends it"), an empty set for a
     * server with none, so a visitor who was sent another set before a reload lets it go. Not to a client whose hello
     * said nothing of patterns, which draws with its own, and which on NeoForge never negotiated the payload. Server
     * thread.
     */
    public static void sendPatterns(ServerPlayer player) {
        if (!wired() || player == null || player.getUUID() == null) return;
        Integer format = patternFormats.get(player.getUUID());
        if (format == null || format.intValue() < com.trmtgtnh.client.texture.PatternSet.FORMAT) return;
        com.trmtgtnh.client.texture.PatternSet set = com.trmtgtnh.client.texture.PatternSet
            .of(com.trmtgtnh.dataload.DataLoad.table());
        byte[] bytes = set.isEmpty() ? new byte[0] : set.encode();
        if (bytes.length > com.trmtgtnh.client.texture.PatternSet.MAX_COMPRESSED) {
            if (!patternsTooLargeSaid) {
                patternsTooLargeSaid = true;
                Trmt.LOG.warn(
                    "TRMTR data: this server's {} wear patterns are {} bytes compressed, too large to send; visitors draw with their own",
                    Integer.valueOf(set.all()
                        .size()),
                    Integer.valueOf(bytes.length));
            }
            return;
        }
        sendTo(new PacketPatterns(bytes), player);
    }

    /** Tells one player to drop its overlays and re-request, e.g. after a purge. */
    public static void sendClearAll(ServerPlayer player) {
        if (wired() && player != null) sendTo(new PacketClearAll(), player);
    }

    /**
     * Whether a player has actually been sent this chunk, which is exactly when an update to it is any use.
     *
     * <p>
     * Asked of the server's own chunk bookkeeping rather than of a distance. The distance used here
     * was the server's copy of a client setting, the overlay distance, and it did not match the rule
     * the first send follows: a chunk arrives whole when a player starts watching it, at whatever
     * range that is, and every later change to it was then dropped for being too far away. A player
     * who stood beyond it while somebody wore or mended a road came back to the picture as it was
     * when the chunk was first sent - on real ruts, to a floor the server no longer agreed with. Vanilla
     * sends a chunk's block changes to exactly the players this answers yes for, and Forge's watch
     * event, which carries the whole chunk, fires at the moment it starts to.
     */
    private static boolean watching(Level world, ServerPlayer player, int chunkX, int chunkZ) {
        if (!(world instanceof net.minecraft.server.level.ServerLevel)) return false;
        // getPlayers rather than isPlayerWatchingChunk, which is no longer a question anything can
        // ask. The boolean asks for the chunk's boundary only; false means everyone it is sent to.
        return ((net.minecraft.server.level.ServerLevel) world).getChunkSource().chunkMap
            .getPlayers(new net.minecraft.world.level.ChunkPos(chunkX, chunkZ), false)
            .contains(player);
    }

    /** Client side: announce this client and whether it wants overlays at all. */
    public static void sendHello(boolean wantsOverlays) {
        // Owed before it is sent, so its answer is never heard first (see owedClears). A client is wired long before
        // it says hello; where one is not, nothing answers, and the next hello saying on or the next server lets it go.
        if (wantsOverlays) {
            owesNoClear();
        } else {
            owedClears.incrementAndGet();
        }
        if (wired()) sendToServer(new PacketHello(wantsOverlays));
    }

    /** Convenience for logging. */
    public static List<String> describe() {
        return Collections.singletonList("subscribers=" + subscribers.size());
    }
}
