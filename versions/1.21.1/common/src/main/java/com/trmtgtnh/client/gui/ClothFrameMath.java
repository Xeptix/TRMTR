package com.trmtgtnh.client.gui;

/** Screen-space calculations for the Faithful Mode plant-list photograph. */
public final class ClothFrameMath {

    private ClothFrameMath() {}

    public static double scrollForFirstRow(double now, int firstRowTop, int listTop) {
        return Math.max(0D, now + firstRowTop - (listTop + 32D));
    }

    public static boolean firstTwoVisible(int firstRowTop, int firstHeight, int secondHeight,
        int listTop, int listBottom) {
        return firstHeight > 0 && secondHeight > 0 && firstRowTop >= listTop + 4
            && firstRowTop + firstHeight + secondHeight <= listBottom - 4;
    }
}
