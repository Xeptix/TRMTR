package com.trmtgtnh.api;

/**
 * What TRMTR knows about one position beyond its record (1.1): the figures only the server keeps for worn ground, the
 * reinforcement, ward and path light any block may carry, worn or not, and whether a worn square is drawn there. A
 * snapshot, from {@link Queries#inspect}: it does not change after it is handed over.
 *
 * <p>
 * On a server every figure is the server's own, read as it is asked. A client is told the server's figures for one
 * position at a time, the one a mod last asked about, and only once the server's answer has arrived: until then, and
 * wherever the server holds nothing for the position, {@link #told()} is false and each of those figures reads as
 * nothing. The path light, whether a square is drawn and the record itself are the client's own and need no answer.
 */
@ImplementedByTrmtr
public interface Inspection {

    /**
     * Whether the server's figures are here: always on a server; on a client, once the server has answered for this
     * position and while its answers keep coming.
     */
    boolean told();

    /**
     * How far wear has come toward the next step, 0 to 1. -1 where it is not told: ground with nothing drawn, which
     * counts toward no step a player can see, and on a client before the server has answered.
     */
    float towardNext();

    /**
     * In-game seconds until the ground heals a step; 0 while it is healing now. -1 where it never will by time alone -
     * healing switched off, ground that heals only in the rain, nothing drawn - or where it is not told.
     */
    int recoversInSeconds();

    /** In-game seconds since anything last wore the ground there. -1 where nothing is drawn, or it is not told. */
    int lastStepSeconds();

    /** The reinforcement level there, 0 to 3, on any block, worn or not. 0 where none, or it is not told. */
    int reinforcement();

    /** Whether a ward keeps hostile mobs from spawning there. False where none, or it is not told. */
    boolean wardsHostile();

    /** Whether a ward keeps passive mobs from spawning there. False where none, or it is not told. */
    boolean wardsPassive();

    /**
     * The path light kept there, 0 to 15, 0 where none. It glows only while worn ground is drawn there
     * ({@link #drawn()}): ground healed back to untouched keeps its light for when it wears again.
     */
    int pathLight();

    /** The path light's color, 0 to 15, in the order of the path light's palette; 0 where there is no light. */
    int pathLightColor();

    /**
     * Whether a worn square is drawn there. On a client, as that client draws it: not where its own settings hide wear
     * under a block standing on it, and through the tick in which a square's record has left the client before its
     * square is taken back, where the edition can tell (API.md). On a server, whether the record is one a client is
     * sent to draw.
     */
    boolean drawn();

    /** The record there, as {@link Queries#wearAt} gives it; null where the ground is unworn. */
    Wear wear();
}
