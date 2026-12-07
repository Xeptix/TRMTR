package com.trmtgtnh.client.texture;

import java.util.Locale;

/**
 * Where one stitch's time went, phase by phase, from the moment the atlas begins to be planned to the end of
 * the check against the finished atlas (1.0.2).
 *
 * <p> <strong>Why this exists.</strong> On the test installation’s Prominence II copy every picture of a pack
 * switch came from the cache and the "Composed... in" line still read about ten seconds (1.0.1). That line times
 * the whole stitch from the pass's start to the end of the model bake, the atlas's own loading and the bake
 * included, so it cannot say how much of the ten seconds is this mod's. This can: each phase this mod runs is
 * timed on its own, and the game's own work between them - the atlas listing and loading its sprites, the stitch
 * and the bake, the upload - is timed as the gaps between this mod's calls, so the phases add up to the whole.
 *
 * <p>
 * A phase is either laid end to end with the last ({@link #lap}, from the last mark to now) or taken out of the
 * running interval while it lies inside it ({@link #take}, which moves the mark on by what it took so the next lap
 * does not count it twice). The pass's own phases run on the thread holding the pass's lock and the gaps are marked on
 * the threads the game calls in on, so every method is synchronized; it is asked a few dozen times a stitch.
 *
 * <p>
 * Portable code, the same in every edition: it names nothing from the game. An edition marks the phases it has and
 * the line leaves out every phase that took no time and was never marked.
 */
public final class PassTimes {

    /** The atlas's sources listed once for their names, to measure what the plan has room for. */
    public static final int MEASURING = 0;

    /** The plan: the surfaces surveyed, priced and planned, and every wear sprite registered. */
    public static final int PLANNING = 1;

    /**
     * The last stitch's pass finished first, where its bake never came: said and let go of, under its own lock, which a
     * thread still loading or checking it holds.
     */
    public static final int LAST_STITCH = 2;

    /** The pass readied: pattern orders, fracture fields, the inner-layer table and the moving layers counted. */
    public static final int READYING = 3;

    /** Each surface's source read once, its faces and models asked. */
    public static final int READING = 4;

    /** Every picture's key worked out and the cache asked for it, and what it held installed and filed. */
    public static final int CACHE = 5;

    /** Pictures the cache did not hold, composed on the pool. */
    public static final int COMPOSING = 6;

    /** Composed pictures installed into their sprites. */
    public static final int INSTALLING = 7;

    /** Installed pictures encoded for the pack, on the pool. */
    public static final int ENCODING = 8;

    /** The checks before the stitch: the atlas in force asked, and the pictures offered to the atlas one apiece. */
    public static final int BEFORE_STITCH = 9;

    /** The game's own work: the atlas listing its sources and loading every sprite, this mod's from the pack. */
    public static final int ATLAS_LOADING = 10;

    /**
     * The game's own work: the stitch, and whatever the reload does beside it before the atlas is uploaded - from 1.19.3
     * the model bake on the reload's background threads and the wait for the render thread's turn.
     */
    public static final int STITCHING = 11;

    /** The game's own work: from the atlas's upload to the end of the model manager's reload. */
    public static final int APPLYING = 12;

    /** The check against the finished atlas, after the bake. */
    public static final int AFTER_STITCH = 13;

    static final String[] NAMES = { "measuring the atlas", "planning", "finishing the last stitch", "readying",
        "reading surfaces", "the cache", "composing", "installing", "encoding", "checking before the stitch",
        "the game loading sprites", "the game stitching and baking", "the game uploading", "checking against the atlas" };

    private final long[] nanos = new long[NAMES.length];

    private final boolean[] marked = new boolean[NAMES.length];

    private long last;

    /** Started now: the first lap counts from here. */
    public PassTimes() {
        this(System.nanoTime());
    }

    PassTimes(long startNanos) {
        last = startNanos;
    }

    /** Counts the time from the last mark to now as this phase's, and marks now. */
    public synchronized void lap(int phase) {
        lap(phase, System.nanoTime());
    }

    synchronized void lap(int phase, long nowNanos) {
        long spent = nowNanos - last;
        if (spent > 0L) nanos[phase] += spent;
        marked[phase] = true;
        last = Math.max(last, nowNanos);
    }

    /**
     * Counts time spent inside the running interval as this phase's, and moves the mark on by as much, so the lap that
     * closes the interval counts only what is left of it.
     */
    public synchronized void take(int phase, long spentNanos) {
        if (spentNanos <= 0L) {
            marked[phase] = true;
            return;
        }
        nanos[phase] += spentNanos;
        marked[phase] = true;
        last += spentNanos;
    }

    /** A phase's time so far, in whole milliseconds. */
    public synchronized long millis(int phase) {
        return nanos[phase] / 1000000L;
    }

    /** Every phase's time added up, in whole milliseconds. */
    public synchronized long totalMillis() {
        long sum = 0L;
        for (long each : nanos) sum += each;
        return sum / 1000000L;
    }

    /**
     * The phases as one line: each phase marked, in order, with its milliseconds, and the whole at the end. A phase
     * never marked is left out, so an edition that has no such phase says nothing of it.
     */
    public synchronized String line() {
        StringBuilder out = new StringBuilder();
        long sum = 0L;
        for (int phase = 0; phase < NAMES.length; phase++) {
            sum += nanos[phase];
            if (!marked[phase]) continue;
            if (out.length() > 0) out.append(", ");
            out.append(NAMES[phase])
                .append(' ')
                .append(String.format(Locale.ROOT, "%,d", Long.valueOf(nanos[phase] / 1000000L)))
                .append(" ms");
        }
        out.append("; ")
            .append(String.format(Locale.ROOT, "%,d", Long.valueOf(sum / 1000000L)))
            .append(" ms in all");
        return out.toString();
    }
}
