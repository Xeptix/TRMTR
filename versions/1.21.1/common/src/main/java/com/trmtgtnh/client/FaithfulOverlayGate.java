package com.trmtgtnh.client;

/** Count the screenshot beats spent behind Minecraft's resource-reload overlay. */
public final class FaithfulOverlayGate {
    public static final int LIMIT = 60;

    private FaithfulOverlayGate() {}

    /** Zero when clear, a positive waited-beat count, or minus one when the overlay outlasts the cap. */
    public static int next(int waited, boolean covered) {
        if (!covered) return 0;
        return waited >= LIMIT ? -1 : waited + 1;
    }
}
