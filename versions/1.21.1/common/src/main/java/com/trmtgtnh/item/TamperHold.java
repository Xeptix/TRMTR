package com.trmtgtnh.item;

/**
 * A held tamper is one left-click, to the server and to every mod that listens for one (1.0.2).
 *
 * <p>
 * <strong>Why this exists.</strong> A tamper refuses the dig its left-click would begin, on the client as on the server
 * ({@code TamperEvents}), and the client refuses it before the game marks the block as being dug. While the attack key
 * is held the game asks {@code MultiPlayerGameMode.continueDestroyBlock} each tick (1.12.2's
 * {@code PlayerControllerMP.onPlayerDamageBlock}), which, finding nothing being dug, starts the dig again
 * ({@code startDestroyBlock}, 1.12.2's {@code clickBlock}): a fresh {@code START_DESTROY_BLOCK} to the server every tick
 * held, and two on the tick the key goes down, one from the press and one from the hold. Read in each edition's own
 * game classes. So the matched part's forty ticks held were heard as 41 left-clicks by any other mod's listener, where
 * 1.7.10's client, which marks the block as being hit before anything refuses it, sends one. This mod's own server
 * already took them as one press ({@code ReinforceGestures}' rule), and still does for a client without this class.
 *
 * <p>
 * So the client keeps the block of the tamper's refused left-click while the press lasts, and the game's continue is
 * answered at its head, before it can start the dig again, while it is asked about that block with a tamper in the hand
 * (the mixin {@code MixinTamperHoldsItsPress}). It answers as the refused start did, that the block was hit, so the arm
 * still swings and the block still shows its hit for every tick held, as in 1.7.10; only the repeated start, and the
 * left-click every listener hears in it, is gone. The press ends as 1.7.10's client lets a block go
 * ({@code resetBlockRemoving}): on a client tick that ends with the attack key up or the crosshair on no block. The
 * crosshair moved onto another block while held is not the press's block, so the game starts there, the tamper refuses
 * that, and the press moves to it: a held button dragged along a path still reaches every square of it, one left-click
 * each, as in 1.7.10.
 *
 * <p>
 * Client side, and on the client's one game thread: written by the refusal and the end of each tick, read by the
 * continue, all on that thread. Nothing from the game is named here, so its rule is tested without one and the file is
 * the same in every edition that carries it.
 */
public final class TamperHold {

    /** The block of the press held: x, y, z, or null where none is. */
    private static int[] held;

    private TamperHold() {}

    /** Client side: a tamper's left-click on x, y, z was refused as a dig. The press is now on that block. */
    public static void refused(int x, int y, int z) {
        held = new int[] { x, y, z };
    }

    /**
     * Client side, at the end of every client tick: whether the attack key is held as the game reads it for digging,
     * and whether the crosshair is on a block. The press is let go on a tick with either missing.
     */
    public static void ticked(boolean attackHeld, boolean onABlock) {
        held = after(held, attackHeld, onABlock);
    }

    /**
     * Client side, at the head of the game's continue of a dig at x, y, z: whether this is the tamper's refused press
     * still held, which the game must not start again. {@code tamperInHand} is whether the main hand holds a tamper now.
     */
    public static boolean holds(int x, int y, int z, boolean tamperInHand) {
        return holds(held, x, y, z, tamperInHand);
    }

    /** The press after a client tick: kept while the key is held on a block, otherwise let go. */
    static int[] after(int[] held, boolean attackHeld, boolean onABlock) {
        return held != null && attackHeld && onABlock ? held : null;
    }

    /** Whether a continue at x, y, z is the press {@code held}, with a tamper in the hand. */
    static boolean holds(int[] held, int x, int y, int z, boolean tamperInHand) {
        return tamperInHand && held != null && held[0] == x && held[1] == y && held[2] == z;
    }

    /** Lets any press go, as a client tick with the key up does; for a test that begins with none. */
    static void forget() {
        held = null;
    }
}
