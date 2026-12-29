package com.trmtgtnh.entity;

/**
 * Which of a golem's storage rows its window shows, when the screen is not tall enough for all of them.
 *
 * <p>
 * A golem with the storage upgrade carries eight rows, and its window is the storage, the orders and the player's
 * inventory stacked: 213 pixels and eighteen a row. A 1080p screen at the automatic interface scale is 270 tall, so
 * from four rows on the window ran off the top and the bottom of the screen, its title, its first rows and the
 * hotbar with it (1.0.3). The window now shows the rows that fit and pages through the
 * rest, as the orders already page through the families; a golem whose rows all fit looks exactly as it did.
 *
 * <p>
 * Plain arithmetic with no game in it, so the same numbers decide the slots in {@link ContainerGolem} and the panel in
 * the screen, and a test can hold them without a game running.
 */
public final class GolemStorageWindow {

    /** One storage row, a slot and its frame. */
    public static final int ROW = 18;

    private GolemStorageWindow() {}

    /**
     * How many of {@code rows} storage rows fit a screen {@code screenHeight} tall, when the rest of the window is
     * {@code panelWithoutStorage} tall. Never fewer than one, so a screen too short for even that still shows a row
     * to page through, and never more than the golem has.
     */
    public static int rowsThatFit(int rows, int screenHeight, int panelWithoutStorage) {
        int fit = (screenHeight - panelWithoutStorage) / ROW;
        return Math.max(1, Math.min(Math.max(1, rows), fit));
    }

    /** How many pages {@code rows} rows make, {@code shown} at a time. */
    public static int pages(int rows, int shown) {
        if (shown <= 0 || shown >= rows) return 1;
        return (rows + shown - 1) / shown;
    }

    /** A page number brought back inside {@code 0 .. pages - 1}, so turning past either end wraps round. */
    public static int wrap(int page, int pages) {
        if (pages <= 1) return 0;
        return ((page % pages) + pages) % pages;
    }

    /**
     * The first row a page shows. The last page is pulled back so it is full rather than half empty: with eight rows
     * shown three at a time the pages start at rows 0, 3 and 5.
     */
    public static int firstRow(int page, int rows, int shown) {
        if (shown <= 0 || shown >= rows) return 0;
        return Math.min(wrap(page, pages(rows, shown)) * shown, rows - shown);
    }
}
