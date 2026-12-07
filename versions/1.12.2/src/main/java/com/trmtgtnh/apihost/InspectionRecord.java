package com.trmtgtnh.apihost;

import com.trmtgtnh.api.Inspection;
import com.trmtgtnh.api.Wear;

/**
 * What {@code Queries.inspect} hands a mod (trmtr-api 1.1): a snapshot of one position, never the live record. Each
 * edition's adapter reads the figures from the server's record or the client's caches and makes one of these; the
 * shape of the answer, and what a figure that is not told reads as, are here. Portable: the same file in all eight
 * trees.
 */
public final class InspectionRecord implements Inspection {

    /** What a count or a time that is not told reads as ({@code RecordReadout.WITHHELD}). */
    public static final int UNTOLD = -1;

    /** Bit 0 of a ward: hostile mobs are kept from spawning. Bit 1: passive ones. As every edition's store keeps it. */
    public static final int WARD_HOSTILE = 0x1;

    public static final int WARD_PASSIVE = 0x2;

    private final boolean told;
    private final float towardNext;
    private final int recoversIn;
    private final int lastStep;
    private final int reinforcement;
    private final int ward;
    private final int light;
    private final int lightColor;
    private final boolean drawn;
    private final Wear wear;

    /**
     * @param told          whether the server's figures are here
     * @param towardNext    the share of the way to the next step, 0 to 1, or -1 where not told
     * @param recoversIn    in-game seconds until a step heals, 0 healing now, -1 never or not told
     * @param lastStep      in-game seconds since the last wear, -1 not told
     * @param reinforcement the reinforcement level, 0 to 3
     * @param ward          the ward's flags, {@link #WARD_HOSTILE} and {@link #WARD_PASSIVE}
     * @param light         the path light's level, 0 to 15
     * @param lightColor    the path light's color, 0 to 15
     * @param drawn         whether a worn square is drawn there
     * @param wear          the record there, or null
     */
    public InspectionRecord(boolean told, float towardNext, int recoversIn, int lastStep, int reinforcement, int ward,
        int light, int lightColor, boolean drawn, Wear wear) {
        this.told = told;
        this.towardNext = told && towardNext >= 0f ? Math.min(towardNext, 1f) : UNTOLD;
        this.recoversIn = told && recoversIn >= 0 ? recoversIn : UNTOLD;
        this.lastStep = told && lastStep >= 0 ? lastStep : UNTOLD;
        this.reinforcement = Math.max(0, Math.min(reinforcement, 3));
        this.ward = told ? ward & (WARD_HOSTILE | WARD_PASSIVE) : 0;
        this.light = light & 0xF;
        this.lightColor = this.light == 0 ? 0 : lightColor & 0xF;
        this.drawn = drawn;
        this.wear = wear;
    }

    @Override
    public boolean told() {
        return told;
    }

    @Override
    public float towardNext() {
        return towardNext;
    }

    @Override
    public int recoversInSeconds() {
        return recoversIn;
    }

    @Override
    public int lastStepSeconds() {
        return lastStep;
    }

    @Override
    public int reinforcement() {
        return reinforcement;
    }

    @Override
    public boolean wardsHostile() {
        return (ward & WARD_HOSTILE) != 0;
    }

    @Override
    public boolean wardsPassive() {
        return (ward & WARD_PASSIVE) != 0;
    }

    @Override
    public int pathLight() {
        return light;
    }

    @Override
    public int pathLightColor() {
        return lightColor;
    }

    @Override
    public boolean drawn() {
        return drawn;
    }

    @Override
    public Wear wear() {
        return wear;
    }

    /**
     * The share of the way to the next step that a reply's wear and threshold tell, or -1 where the threshold tells
     * none: a server withholds it for a record with nothing drawn ({@code RecordReadout.progress} and
     * {@code tellsProgress}, which this is held to by a test in every tree).
     */
    public static float towardNext(float wear, float threshold) {
        if (!(threshold > 0f)) return UNTOLD;
        if (!(wear > 0f)) return 0f;
        float share = wear / threshold;
        return share >= 1f ? 1f : share;
    }

    @Override
    public String toString() {
        return "inspection told=" + told
            + " toward="
            + towardNext
            + " recovers="
            + recoversIn
            + " last="
            + lastStep
            + " reinforced="
            + reinforcement
            + " ward="
            + ward
            + " light="
            + light
            + "/"
            + lightColor
            + " drawn="
            + drawn
            + " wear="
            + wear;
    }
}
