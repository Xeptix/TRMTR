package com.trmtgtnh.client;

import com.trmtgtnh.Trmt;

/**
 * The seam's own trace of a proxy's move (1.0.3, a BungeeCord switch): one line for each login, respawn and brand this
 * client hears, and for each hello it sends, so the test harness can read, in order, the first server's brand, the
 * death respawn that must not start a second visit, the second server's brand reaching {@link ClientProxy#heardBrand}
 * after the proxy's respawns, the hello it caused and that server's rules. A chat line and the second server's wear
 * prove a new visit, but only the ordered seam says the early brand made it, and not a login.
 *
 * <p>
 * Only in a harness run (trmt.spike.walk, the harness's own property): a player's game says none of it. The counts
 * are kept in every game, as four numbers, so the harness can tell a respawn from a move without the trace.
 */
public final class SwitchTrace {

    /** Whether the trace is said: the walk harness is on, and nothing else turns it on. */
    static final boolean ON = Boolean.getBoolean("trmt.spike.walk");

    /** Every trace line starts so, beside the harness's own lines in the mod's log. */
    public static final String PREFIX = "Spike walk: switch trace - ";

    private static volatile int logins;

    private static volatile int respawns;

    private static volatile int brands;

    private static volatile int hellos;

    /** Respawns since the last login, for the brand's line: a proxy's move comes as respawns, then the brand. */
    private static volatile int respawnsSinceLogin;

    private SwitchTrace() {}

    /** How many logins, respawns, brands and hellos this game has had, in that order. */
    public static int[] counts() {
        return new int[] { logins, respawns, brands, hellos };
    }

    static void login(boolean announced) {
        logins++;
        respawnsSinceLogin = 0;
        if (ON) Trmt.LOG.info(loginLine(announced));
    }

    static void respawn(int dimension, int playerDimension, boolean announced) {
        respawns++;
        respawnsSinceLogin++;
        if (ON) Trmt.LOG.info(respawnLine(dimension, playerDimension, announced));
    }

    static void brand(byte[] brand, boolean heard, boolean announced, boolean worldReady) {
        brands++;
        if (ON) Trmt.LOG.info(brandLine(brandOf(brand), heard, announced, respawnsSinceLogin, worldReady));
    }

    static void hello() {
        hellos++;
        if (ON) Trmt.LOG.info(helloLine(hellos));
    }

    /** A brand's words as this game's own handler reads them: the payload's bytes as UTF-8, or unread. */
    static String brandOf(byte[] brand) {
        return brand == null ? "unread" : new String(brand, java.nio.charset.StandardCharsets.UTF_8);
    }

    static String loginLine(boolean announced) {
        return PREFIX + "login heard; the last visit announced then: " + announced;
    }

    static String respawnLine(int dimension, int playerDimension, boolean announced) {
        return PREFIX + "respawn heard to dimension "
            + dimension
            + (dimension == playerDimension ? " (the same, so the same world)" : " (another, so a new world)")
            + "; the last visit announced then: "
            + announced;
    }

    /**
     * A brand's line: what was heard, whether a brand had already been heard since the login, whether the last visit
     * had been announced, and so whether this brand starts a new visit, as {@link ClientProxy#heardBrand} decides it.
     */
    static String brandLine(String brand, boolean heard, boolean announced, int respawnsSince, boolean worldReady) {
        return PREFIX + "brand \""
            + brand
            + "\" heard; a brand already heard since the login: "
            + heard
            + "; the last visit announced then: "
            + announced
            + "; a new visit: "
            + (heard && announced)
            + "; respawns since the login: "
            + respawnsSince
            + "; the world ready: "
            + worldReady;
    }

    static String helloLine(int visit) {
        return PREFIX + "hello sent, visit " + visit + " announced";
    }
}
