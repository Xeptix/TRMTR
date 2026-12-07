package com.trmtgtnh.apihost;

/**
 * The one position a client's mods ask the server about through {@code Queries.inspect} (trmtr-api 1.1), when to ask
 * again, and the server's last answer for it.
 *
 * <p>
 * Kept apart from the crosshair's own slot ({@code InspectionCache}), so a mod asking about one block and the
 * player's tooltip about another never take each other's answers; a reply is offered to both, and each keeps only one
 * for the position it holds. The rules are the crosshair's ({@code InspectionSlot}): a new position is asked about at
 * once and a held one every {@link #REFRESH_TICKS}; the server answers only where it holds a record, so an answer is
 * believed while at most the request just sent is outstanding, and one that stops coming is dropped. What differs is
 * the clock: a mod may ask many times in one tick, or stop asking for a while, so the refresh is counted in the
 * client's ticks rather than in calls, and a position asked about again after a pause is asked about afresh before
 * its old answer is believed.
 *
 * <p>
 * Client thread only, as {@code inspect} is answered there and the reply is handed there. Nothing here knows the game
 * or the network: the caller sends the request when told to. Portable: the same file in all eight trees.
 */
public final class AskedPosition {

    /** Ticks between repeat requests for the position held: once a second, as the crosshair's. */
    public static final int REFRESH_TICKS = 20;

    private boolean holding;
    private int x;
    private int y;
    private int z;
    private long askedAt;
    private int outstanding;
    private boolean answered;

    private float wear;
    private float threshold;
    private int untouchedSeconds;
    private int recoverySeconds;
    private int reinforce;
    private int ward;

    /**
     * Whether to send the server a request about this position now. A new position is asked about at once; the one
     * held when {@link #REFRESH_TICKS} have passed since it was last asked about, however often it is asked in between.
     *
     * @param tick the client's tick count, which only ever goes up within a world
     */
    public boolean poll(int px, int py, int pz, long tick) {
        if (!holds(px, py, pz)) {
            holding = true;
            x = px;
            y = py;
            z = pz;
            answered = false;
            outstanding = 1;
            askedAt = tick;
            return true;
        }
        if (tick >= askedAt && tick - askedAt < REFRESH_TICKS) return false;
        if (tick < askedAt || tick - askedAt >= 2 * REFRESH_TICKS) {
            // Asked again after a pause: whatever the server said then may have changed since, unseen.
            answered = false;
            outstanding = 1;
        } else if (outstanding < Integer.MAX_VALUE) {
            outstanding++;
        }
        askedAt = tick;
        return true;
    }

    /** Takes the server's reply: true when it is for the position held; one for anywhere else is refused. */
    public boolean accept(int px, int py, int pz, float replyWear, float replyThreshold, int replyUntouched,
        int replyRecovery, int replyReinforce, int replyWard) {
        if (!holds(px, py, pz)) return false;
        answered = true;
        outstanding = 0;
        wear = replyWear;
        threshold = replyThreshold;
        untouchedSeconds = replyUntouched;
        recoverySeconds = replyRecovery;
        reinforce = replyReinforce;
        ward = replyWard;
        return true;
    }

    /** Whether an answer for this position stands: one has arrived, and at most the request just sent is unanswered. */
    public boolean has(int px, int py, int pz) {
        return answered && outstanding <= 1 && holds(px, py, pz);
    }

    /** Forgets the position and its answer: on leaving a world, so no answer from one is read in the next. */
    public void clear() {
        holding = false;
        answered = false;
        outstanding = 0;
        askedAt = 0L;
    }

    /** The reply's wear toward the next step; read only where {@link #has} says an answer stands. */
    public float wear() {
        return wear;
    }

    /** The reply's threshold, 0 where the server withheld it. */
    public float threshold() {
        return threshold;
    }

    /** In-game seconds since the last wear, or -1 withheld. */
    public int untouchedSeconds() {
        return untouchedSeconds;
    }

    /** In-game seconds until a step heals, 0 healing now, or -1 never or withheld. */
    public int recoverySeconds() {
        return recoverySeconds;
    }

    /** The reinforcement level the server told. */
    public int reinforce() {
        return reinforce;
    }

    /** The ward's flags the server told. */
    public int ward() {
        return ward;
    }

    private boolean holds(int px, int py, int pz) {
        return holding && px == x && py == y && pz == z;
    }
}
