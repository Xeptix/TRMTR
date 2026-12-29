package com.trmtgtnh.client.gui;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import com.trmtgtnh.entity.ContainerGolem;
import com.trmtgtnh.entity.EntityGolemOfWays;
import com.trmtgtnh.entity.GolemStorageWindow;
import com.trmtgtnh.network.PacketGolemHome;
import com.trmtgtnh.network.TrmtNetwork;
import com.trmtgtnh.surface.SurfaceFamily;

/**
 * The golem's orders, its tools, and its upgrade, on one screen.
 *
 * <p>
 * Drawn rather than skinned - the panel is rectangles in the mod's own colors, which saves an
 * asset and lets the screen be exactly as tall as whatever the golem is carrying. A plain golem
 * holds sixteen tools and a wide one sixty-four, and the screen grows to fit, as far as the screen it is on has room:
 * the storage rows past that are paged (1.0.3), so the window never runs off the top or bottom of a short screen.
 *
 * <p>
 * The families are paged four at a time because there are ten of them and only so much room. Each
 * row is one order: what wear that ground is held at, or nothing at all, which is where they all
 * start.
 *
 * <p>
 * Two coordinate frames meet here and must not be confused. {@link #init} places buttons in
 * screen coordinates, so every button x and y is offset by {@code leftPos}/{@code topPos};
 * {@link #extractLabels} is called inside a translate by those same amounts, so
 * every string there is in panel coordinates and must not add them again. The vertical
 * measurements the two frames share live in {@link ContainerGolem}, because the container places
 * the slots from the same numbers and the two cannot be allowed to drift apart.
 */
public class GuiGolem extends AbstractContainerScreen<ContainerGolem> {

    private static final int ID_RADIUS_DOWN = 1;
    private static final int ID_RADIUS_UP = 2;
    private static final int ID_PAGE_PREV = 3;
    private static final int ID_PAGE_NEXT = 4;
    private static final int ID_STORAGE_PREV = 5;
    private static final int ID_STORAGE_NEXT = 6;
    private static final int ID_FAMILY_BASE = 20;
    private static final int ID_HELD_BASE = 60;
    private static final int ID_HOME_HERE = 70;

    /** Panel coordinates: the left margin, and the right edge everything stops at. */
    private static final int MARGIN = ContainerGolem.MARGIN;
    private static final int RIGHT = 168;

    /** Buttons are twelve tall on a fourteen pitch, which is what leaves room for the inventory. */
    private static final int BUTTON_H = 12;
    private static final int ROW_PITCH = 14;
    private static final int W_STEP = 12;
    private static final int W_WORD = 20;

    /** The four button columns every order row shares, and the edge its value is set against. */
    private static final int COL_MINUS = 98;
    private static final int COL_PLUS = 112;
    private static final int COL_OFF = 126;
    private static final int COL_LAST = 148;
    private static final int VALUE_RIGHT = 96;

    /** How wide a family name and a value may be before they are trimmed to fit their column. */
    private static final int NAME_WIDTH = 36;
    private static final int VALUE_WIDTH = 49;

    /** The status line, between the title bar and the first row of storage. */
    private static final int STATUS_DY = 19;

    /**
     * The storage's page arrows, on the status line's right, in the orders' own page columns (1.0.3): there only
     * while the screen is too short for every storage row, so a golem whose rows all fit looks as it always has.
     */
    private static final int STORAGE_ARROWS_DY = 17;

    /** Rows within the orders block, measured from its top. */
    private static final int HEADER_DY = 0;
    private static final int FAMILY_DY = 15;
    private static final int HELD_NAME_DY = 58;
    private static final int HELD_ROW_DY = 68;
    private static final int HOME_DY = 82;

    /** The radius controls and the page arrows, on the header row. */
    private static final int COL_RADIUS_UP = 84;
    private static final int COL_PAGE_PREV = 104;
    private static final int COL_PAGE_NEXT = 156;
    private static final int RADIUS_TEXT_X = 24;
    private static final int PAGE_TEXT_MID = 136;

    private final EntityGolemOfWays golem;

    private final SurfaceFamily[] families;

    /**
     * How many rows of storage the screen is currently drawn for.
     *
     * <p>
     * Not final, because the storage upgrade changes it: the panel grows from two rows to eight
     * while the window is open, and the orders and the player's inventory move down with it.
     */
    private int storageRows;

    /**
     * How tall the panel is drawn and clicked, which follows the storage rows.
     *
     * <p>
     * 1.21.1 wrote this into the container screen's own {@code imageHeight}, which the screen centred itself and
     * judged a click outside the panel by. From 26.1 that field is final, given once to the constructor, so the
     * height that moves is kept here and the two places the base class read it are answered from it - the
     * centring in {@link #init} and the outside click in {@link #hasClickedOutside} - with 1.21.1's arithmetic.
     */
    private int panelHeight;

    private int page;

    /**
     * The field open over the home readout, or null while it is only a readout.
     *
     * <p>
     * One field rather than three, because three numbers typed one box at a time is three times
     * the tabbing for a thing somebody is going to paste in from the debug screen anyway.
     */
    private EditBox typing;

    private ContainerGolem orders() {
        // No cast: a screen names its own menu type here, so the base class already holds one.
        return menu;
    }

    public GuiGolem(ContainerGolem orders, Inventory playerInventory,
        net.minecraft.network.chat.Component title) {
        // The width and the opening height go to the base class, which takes them only here from 26.1.
        super(orders, playerInventory, title, 176, ContainerGolem.panelHeight(orders.shownRows()));
        this.golem = orders.golem();
        this.storageRows = orders().shownRows();
        this.families = stagedFamilies();
        this.panelHeight = ContainerGolem.panelHeight(storageRows);
    }

    /**
     * Re-measures the panel for however wide the golem has just become and lays it out again.
     *
     * <p>
     * The container has already moved its slots; this moves everything drawn around them. Both are
     * driven from the golem's own watched upgrade, so the screen follows the slot the moment the
     * upgrade lands in it rather than the next time the window is opened.
     */
    private void resize() {
        // The field remembers where it was put and nothing moves it, so a panel that has just
        // grown or shrunk under it leaves it floating over the wrong row. Dropped rather than
        // moved: whatever was half typed into it was about a screen that no longer exists.
        closeHomeField();
        this.storageRows = orders().shownRows();
        this.panelHeight = ContainerGolem.panelHeight(storageRows);
        init();
    }

    private static SurfaceFamily[] stagedFamilies() {
        int count = 0;
        for (SurfaceFamily family : SurfaceFamily.values()) {
            if (family.staged) count++;
        }
        SurfaceFamily[] out = new SurfaceFamily[count];
        int at = 0;
        for (SurfaceFamily family : SurfaceFamily.values()) {
            if (family.staged) out[at++] = family;
        }
        return out;
    }

    private int pages() {
        return Math.max(1, (families.length + ContainerGolem.ROWS_PER_PAGE - 1) / ContainerGolem.ROWS_PER_PAGE);
    }

    /** The top of the orders block, in panel coordinates. */
    private int ordersTop() {
        return ContainerGolem.ordersTop(storageRows);
    }

    /**
     * Places the storage rows the screen has room for, and measures the panel from them (1.0.3).
     *
     * <p>
     * Before the panel is centred, so it is centred at the height it will be drawn. A 1080p screen at the automatic
     * scale is 270 tall: room for three rows, where a golem with the storage upgrade has eight, whose window was 357
     * tall and ran off the top and bottom of the screen.
     */
    private void fitStorage() {
        int room = GolemStorageWindow.rowsThatFit(orders().storageRows(), height, ContainerGolem.panelHeight(0));
        orders().fitStorageTo(room);
        this.storageRows = orders().shownRows();
        this.panelHeight = ContainerGolem.panelHeight(storageRows);
    }

    /** Whether the storage rows are paged on this screen. */
    private boolean storagePaged() {
        return orders().storagePages() > 1;
    }

    /** What the harness reads: the panel's height and the screen's, and which storage rows of how many are shown. */
    public String storageWindowSaid() {
        ContainerGolem window = orders();
        return "panel " + panelHeight
            + " tall on a screen "
            + height
            + " tall, storage rows "
            + (window.firstShownRow() + 1)
            + "-"
            + (window.firstShownRow() + window.shownRows())
            + " of "
            + window.storageRows()
            + ", page "
            + (window.storagePage() + 1)
            + "/"
            + window.storagePages();
    }

    /** Whether the panel fits its screen and shows as many storage rows as there is room for. */
    public boolean storageWindowFits() {
        ContainerGolem window = orders();
        int room = GolemStorageWindow.rowsThatFit(window.storageRows(), height, ContainerGolem.panelHeight(0));
        return window.shownRows() == room && (panelHeight <= height || window.shownRows() == 1);
    }

    @SuppressWarnings({ "rawtypes", "unchecked" })
    @Override
    public void init() {
        fitStorage();
        super.init();
        // Centred on the panel as it is now drawn, which is what the base class did with imageHeight in 1.21.1;
        // see panelHeight.
        topPos = (height - panelHeight) / 2;
        // Every widget, drawn or clicked. The superclass clears them before it calls this, so on the
        // ordinary path this does nothing - but this screen calls init() again itself when the page or
        // the storage width changes, and a stale widget left among the screen's children still takes
        // clicks from a button that is no longer drawn. One call from 1.17, where it was two lists.
        clearWidgets();

        int left = leftPos;
        int ordersTop = topPos + ordersTop();
        String off = com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.off");

        if (storagePaged()) {
            int y = topPos + STORAGE_ARROWS_DY;
            addRenderableWidget(new Flat(this, ID_STORAGE_PREV, left + COL_PAGE_PREV, y, W_STEP, BUTTON_H, "<"));
            addRenderableWidget(new Flat(this, ID_STORAGE_NEXT, left + COL_PAGE_NEXT, y, W_STEP, BUTTON_H, ">"));
        }

        // Header: the radius on the left, the page arrows on the right.
        addRenderableWidget(new Flat(this, ID_RADIUS_DOWN, left + MARGIN, ordersTop + HEADER_DY, W_STEP, BUTTON_H, "-"));
        addRenderableWidget(new Flat(this, ID_RADIUS_UP, left + COL_RADIUS_UP, ordersTop + HEADER_DY, W_STEP, BUTTON_H, "+"));
        addRenderableWidget(new Flat(this, ID_PAGE_PREV, left + COL_PAGE_PREV, ordersTop + HEADER_DY, W_STEP, BUTTON_H, "<"));
        addRenderableWidget(new Flat(this, ID_PAGE_NEXT, left + COL_PAGE_NEXT, ordersTop + HEADER_DY, W_STEP, BUTTON_H, ">"));

        for (int row = 0; row < ContainerGolem.ROWS_PER_PAGE; row++) {
            int index = page * ContainerGolem.ROWS_PER_PAGE + row;
            if (index >= families.length) break;
            int y = ordersTop + FAMILY_DY + row * ROW_PITCH;
            addRenderableWidget(new Flat(this, ID_FAMILY_BASE + row * 4, left + COL_MINUS, y, W_STEP, BUTTON_H, "-"));
            addRenderableWidget(new Flat(this, ID_FAMILY_BASE + row * 4 + 1, left + COL_PLUS, y, W_STEP, BUTTON_H, "+"));
            addRenderableWidget(new Flat(this, ID_FAMILY_BASE + row * 4 + 2, left + COL_OFF, y, W_WORD, BUTTON_H, off));
            addRenderableWidget(new Flat(this, ID_FAMILY_BASE + row * 4 + 3, left + COL_LAST, y, W_WORD, BUTTON_H, "0%"));
        }

        // The held-block row, whose name has the line above to itself so a long one has room.
        int heldY = ordersTop + HELD_ROW_DY;
        addRenderableWidget(new Flat(this, ID_HELD_BASE, left + COL_MINUS, heldY, W_STEP, BUTTON_H, "-"));
        addRenderableWidget(new Flat(this, ID_HELD_BASE + 1, left + COL_PLUS, heldY, W_STEP, BUTTON_H, "+"));
        addRenderableWidget(new Flat(this, ID_HELD_BASE + 2, left + COL_OFF, heldY, W_WORD, BUTTON_H, off));
        addRenderableWidget(
            new Flat(this, 
                ID_HELD_BASE + 3,
                left + COL_LAST,
                heldY,
                W_WORD,
                BUTTON_H,
                com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.any")));

        addRenderableWidget(
            new Flat(this, 
                ID_HOME_HERE,
                left + COL_OFF,
                ordersTop + HOME_DY,
                RIGHT - COL_OFF,
                BUTTON_H,
                com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.here")));

        greyHeldRow();
    }

    /**
     * Greys the held-block buttons out when nothing orderable is in hand.
     *
     * <p>
     * Kept enabled-or-not rather than added-and-removed, so the row does not appear and vanish
     * under the cursor as the player scrolls the hotbar.
     */
    @Override
    protected void containerTick() {
        // From 1.20 a container screen ticks here; tick() is the screen's own and final.
        // The client's own copy of the golem learns about the upgrade through its watched value,
        // so this is where the change is noticed - there is no packet of the screen's own and none
        // is wanted.
        if (orders().relayout()) resize();
        // The typing box is not ticked: from 1.20.2 its cursor blinks by the clock and it has no tick of its own.
        greyHeldRow();
    }

    private void greyHeldRow() {
        boolean holding = orders().shownHeldTarget() != ContainerGolem.HELD_NONE;
        for (net.minecraft.client.gui.components.events.GuiEventListener each : children()) {
            if (!(each instanceof Flat)) continue;
            int id = ((Flat) each).id;
            if (id >= ID_HELD_BASE && id < ID_HELD_BASE + 4) ((Flat) each).active = holding;
        }
    }

    void actionPerformed(int id) {
        if (id == ID_STORAGE_PREV || id == ID_STORAGE_NEXT) {
            orders().turnStoragePage(id == ID_STORAGE_NEXT ? 1 : -1);
            return;
        }
        if (id == ID_PAGE_PREV) {
            page = (page - 1 + pages()) % pages();
            init();
            return;
        }
        if (id == ID_PAGE_NEXT) {
            page = (page + 1) % pages();
            init();
            return;
        }
        if (id == ID_RADIUS_DOWN) {
            send(ContainerGolem.BUTTON_RADIUS_DOWN);
            return;
        }
        if (id == ID_RADIUS_UP) {
            send(ContainerGolem.BUTTON_RADIUS_UP);
            return;
        }
        if (id == ID_HOME_HERE) {
            closeHomeField();
            send(ContainerGolem.BUTTON_HOME_HERE);
            return;
        }
        if (id >= ID_HELD_BASE && id < ID_HELD_BASE + 4) {
            send(ContainerGolem.HELD_BASE + (id - ID_HELD_BASE));
            return;
        }
        if (id >= ID_FAMILY_BASE) {
            int offset = id - ID_FAMILY_BASE;
            int row = offset / 4;
            int action = offset % 4;
            int index = page * ContainerGolem.ROWS_PER_PAGE + row;
            if (index >= families.length) return;
            send(ContainerGolem.FAMILY_BASE + families[index].ordinal() * ContainerGolem.FAMILY_STRIDE + action);
        }
    }

    /**
     * Turns the readout into a field, pre-filled with what it was showing.
     *
     * <p>
     * Made on demand and thrown away on the first Enter or Escape, because a field that is always
     * there is a field that swallows every key the screen has - and this screen closes on E like
     * every other container.
     */
    private void openHomeField() {
        // Clear of the word "home" on its left and of the button on its right, both measured
        // rather than guessed: the label runs to thirty-two and the button starts at COL_OFF.
        typing = new EditBox(
            font,
            leftPos + 34,
            topPos + ordersTop() + HOME_DY,
            88,
            12,
            net.minecraft.network.chat.Component.empty());
        typing.setMaxLength(40);
        // Held keys repeat in every screen from 1.19, so the field no longer has to ask for it; a
        // coordinate is the one thing on this screen anybody ever holds backspace through.
        typing.setValue(homeText());
        typing.setFocused(true);
        typing.moveCursorToEnd(false);
        // So the field takes keys and clicks at all. 1.12.2 asks a screen's text fields one at a
        // time from keyTyped; here a widget has to be a child of the screen to be offered anything,
        // and this one is made on demand rather than in init, so it says so itself.
        addWidget(typing);
    }

    /**
     * Puts the field away.
     *
     * <p>
     * Unfocused first: from 26.3 a focused EditBox has the game start SDL's text input (setFocused, through
     * Minecraft.onTextInputFocusChange), and only its losing the focus, or the screen closing, stops it - so a field
     * taken away while it held the focus would leave the keyboard composing text for nothing.
     */
    private void closeHomeField() {
        if (typing != null) {
            typing.setFocused(false);
            removeWidget(typing);
        }
        typing = null;
    }

    /**
     * Reads a typed home and sends it, or says nothing and closes.
     *
     * <p>
     * Three numbers separated by whatever somebody felt like typing - spaces, commas, or both -
     * because a coordinate copied out of the debug screen has commas in it and one read off a sign
     * does not. The word "here" is taken as well, for the same reason the command has one: it is
     * the shortest way to say the thing people mean most often.
     */
    private void commitHomeField() {
        if (typing == null) return;
        String typed = typing.getValue()
            .trim();
        closeHomeField();
        if (typed.isEmpty()) return;

        if (typed.equalsIgnoreCase(com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.here"))
            || "here".equalsIgnoreCase(typed)) {
            send(ContainerGolem.BUTTON_HOME_HERE);
            return;
        }

        String[] parts = typed.replace(',', ' ')
            .trim()
            .split("\\s+");
        if (parts.length != 3) return;
        try {
            int x = Integer.parseInt(parts[0]);
            int y = Integer.parseInt(parts[1]);
            int z = Integer.parseInt(parts[2]);
            // The same bounds the server keeps, asked here as well so a place it would refuse is
            // one the screen never claims to have sent.
            if (!com.trmtgtnh.util.Heights.holds(golem.level(), y)) return;
            if (Math.abs(x - Math.floor(golem.getX())) > PacketGolemHome.MAX_MOVE) return;
            if (Math.abs(z - Math.floor(golem.getZ())) > PacketGolemHome.MAX_MOVE) return;
            TrmtNetwork.setGolemHome(golem.getId(), x, y, z);
        } catch (NumberFormatException notAPlace) {
            // Silently, and the row goes back to what it was showing. A screen that scolded
            // somebody for mistyping would be a screen that had to find somewhere to scold them.
        }
    }

    /** Buttons ride the container's own channel; see {@link ContainerGolem#enchantItem}. */
    private void send(int id) {
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id);
    }

    /**
     * The readout is its own click target, which is what makes typing a home discoverable.
     *
     * <p>
     * A field beside the button would say what it was for and cost a row nobody needs most of the
     * time. A readout that turns into a field costs nothing, and the thing it turns into is
     * pre-filled with the thing it was showing - so the gesture reads as editing what is there
     * rather than as answering a question.
     */
    @SuppressWarnings({ "rawtypes", "unchecked" })
    @Override
    public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        // From 26.1 the base class's render is steps - the panel's contents, the carried stack, the slot's tooltip,
        // and until 26.2 the stack springing back after a touchscreen drop, which 26.2 took out of the game with
        // its SnapbackData (AbstractContainerScreen, 26.2's merged jar) - and they are called here one by one, so
        // that each lands where it did in 1.21.1. The field is drawn after the contents and under the carried stack,
        // which 1.21.1 drew in front of everything. And the hovered slot's tooltip, as 1.7.10's GuiContainer draws it
        // (0.9.227): every port before this one left it out, and they gain it in the same build.
        extractContents(graphics, mouseX, mouseY, partial);
        // After the panel and in screen coordinates, which is where the box was placed.
        if (typing != null) {
            // Three lines gone, and they were a workaround rather than a drawing. The other
            // edition's container draw leaves the fixed-function item lighting on for the stack
            // under the cursor, so a flat box drawn afterwards came out tinted and depth-tested
            // against nothing, and it had to put all of that back by hand. There is no global
            // lighting state to be left on here: a box is drawn through the buffer with its own
            // render type, so it is drawn and that is all.
            typing.extractRenderState(graphics, mouseX, mouseY, partial);
        }
        extractCarriedItem(graphics, mouseX, mouseY);
        extractTooltip(graphics, mouseX, mouseY);
        if (typing != null) return;
        // A readout that can be typed into looks exactly like one that cannot, so the only thing
        // standing between the feature and nobody finding it is this line.
        if (!overHome(mouseX, mouseY)) return;
        // From 26.1 a tooltip is set for the end of the frame rather than drawn at once; it lands on top as 1.21.1's did.
        graphics.setComponentTooltipForNextFrame(this.font, java.util.Collections.<net.minecraft.network.chat.Component>singletonList(
                net.minecraft.network.chat.Component.literal(
                    com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.homeHint"))),
            mouseX,
            mouseY);
    }

    /** Whether the pointer is inside the open field, which decides whose click it is. */
    private boolean withinField(double mouseX, double mouseY) {
        if (typing == null) return false;
        int y = topPos + ordersTop() + HOME_DY;
        return mouseX >= leftPos + 34 && mouseX < leftPos + 34 + 88 && mouseY >= y && mouseY < y + 12;
    }

    /** Whether the pointer is over the home readout, which is both a click target and a tooltip. */
    private boolean overHome(double mouseX, double mouseY) {
        int y = topPos + ordersTop() + HOME_DY;
        return mouseX >= leftPos + MARGIN && mouseX <= leftPos + COL_OFF - 2 && mouseY >= y && mouseY <= y + BUTTON_H;
    }

    /**
     * The panel's own height decides what is outside it, as the base class's imageHeight did in 1.21.1; see
     * panelHeight.
     */
    @Override
    protected boolean hasClickedOutside(double mouseX, double mouseY, int left, int top) {
        return mouseX < left || mouseY < top || mouseX >= left + imageWidth || mouseY >= top + panelHeight;
    }

    /** From 1.21.9 a click arrives as one event; where it is and which button are read from it as before. */
    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x();
        double mouseY = event.y();
        int button = event.button();
        if (typing != null) {
            // Inside the box the click is the box's: it moves the cursor, and a right click
            // empties it, which is what every other field in the game does. Anywhere else the
            // click was meant for the screen, so the field is put away and the click goes on to
            // whatever it was aimed at - a slot, a button, or nothing.
            if (withinField(mouseX, mouseY)) {
                typing.mouseClicked(event, doubleClick);
                if (button == 1) typing.setValue("");
                return true;
            }
            closeHomeField();
        }
        if (overHome(mouseX, mouseY)) {
            openHomeField();
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void removed() {
        super.removed();
        closeHomeField();
    }

    /**
     * From 1.21.9 a key press arrives as one event; the key is read from it as before. From 26.3 it is SDL's scancode,
     * and escape, return and the keypad's enter are InputConstants' names for it (KEY_RETURN where GLFW said ENTER).
     */
    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        int key = event.key();
        if (typing == null) return super.keyPressed(event);
        // Escape closes the field rather than the screen, which is what every other field in the
        // game does and what somebody halfway through a coordinate expects.
        if (key == com.mojang.blaze3d.platform.InputConstants.KEY_ESCAPE) {
            closeHomeField();
            return true;
        }
        if (key == com.mojang.blaze3d.platform.InputConstants.KEY_RETURN || key == com.mojang.blaze3d.platform.InputConstants.KEY_NUMPADENTER) {
            commitHomeField();
            return true;
        }
        // Before the screen, so the field gets its own backspace and arrows rather than the screen
        // closing on whatever key happens to be bound to the inventory.
        if (typing.keyPressed(event)) return true;
        return super.keyPressed(event);
    }

    /** Everything typed, as text, which is the half of the old hook that was about characters. */
    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        // From 1.21.9 the character arrives as an event, handed on whole.
        if (typing != null && typing.charTyped(event)) return true;
        return super.charTyped(event);
    }

    /**
     * The panel. 1.21.1's renderBg, which its container screen called straight after the dimmed backdrop; from 26.1
     * the backdrop is the base class's extractBackground, so it is asked first and the panel drawn over it.
     */
    @Override
    public void extractBackground(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int mouseX, int mouseY,
        float partial) {
        super.extractBackground(graphics, mouseX, mouseY, partial);
        int left = leftPos;
        int top = topPos;
        int ordersTop = ordersTop();
        int inventoryTop = ContainerGolem.playerTop(storageRows);

        graphics.fill(left - 1, top - 1, left + imageWidth + 1, top + panelHeight + 1, 0xFF3A2E1E);
        graphics.fill(left, top, left + imageWidth, top + panelHeight, 0xF2D9CDB2);
        graphics.fillGradient(left, top, left + imageWidth, top + 16, 0xFF6B5433, 0xFF54401F);

        // Slot wells, so the storage reads as slots even without a skin.
        for (int row = 0; row < storageRows; row++) {
            for (int column = 0; column < ContainerGolem.STORAGE_COLUMNS; column++) {
                well(graphics, left + MARGIN + column * 18, top + ContainerGolem.STORAGE_TOP + row * 18);
            }
        }
        if (golem.upgradesAllowed()) {
            // A rule between the storage and the upgrade, so the gap reads as a division rather
            // than as a missing slot.
            int railTop = top + ContainerGolem.STORAGE_TOP;
            int railBottom = railTop + storageRows * 18 - 2;
            graphics.fill(left + 148, railTop, left + 149, railBottom, 0xFF8B7B5E);
            upgradeWell(graphics, left + ContainerGolem.UPGRADE_X, top + ContainerGolem.upgradeSlotY(storageRows));
        }

        // The orders sit in a panel of their own, so the block reads as one thing.
        int panelTop = top + ordersTop - 3;
        int panelBottom = top + ordersTop + ContainerGolem.ORDERS_HEIGHT + 3;
        graphics.fill(left + 5, panelTop, left + imageWidth - 5, panelBottom, 0xFF8B7B5E);
        graphics.fill(left + 6, panelTop + 1, left + imageWidth - 6, panelBottom - 1, 0xFFCFC2A6);

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                well(graphics, left + MARGIN + column * 18, top + inventoryTop + row * 18);
            }
        }
        for (int column = 0; column < 9; column++) {
            well(graphics, left + MARGIN + column * 18, top + inventoryTop + 58);
        }
    }

    /**
     * The upgrade's own well: the same size, in warmer metal, with a second frame around it.
     *
     * <p>
     * One slot among sixteen identical ones is invisible however it is placed, so this one is not
     * identical. The extra ring costs two rectangles and is the difference between a slot somebody
     * finds and a slot somebody asks about.
     */
    private void upgradeWell(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x - 3, y - 3, x + 19, y + 19, 0xFF6B5433);
        graphics.fill(x - 2, y - 2, x + 18, y + 18, 0xFFA98A55);
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF6B5433);
        graphics.fill(x, y, x + 16, y + 16, 0xFFC7B48D);
    }

    private void well(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int x, int y) {
        graphics.fill(x - 1, y - 1, x + 17, y + 17, 0xFF8B7B5E);
        graphics.fill(x, y, x + 16, y + 16, 0xFFBFB197);
    }

    /** 1.21.1's renderLabels, renamed in 26.1 and still called inside the translate to the panel's corner. */
    @Override
    protected void extractLabels(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int mouseX, int mouseY) {
        int ordersTop = ordersTop();

        String name = golem.getName()
            .getString();
        graphics.text(font, name, MARGIN, 4, GuiText.argb(0xFFE9C9), false);

        // Whose golem this is, in the title bar, where it costs the orders no room. The watched
        // copy rather than the field: the field is only ever written on the server, and this screen
        // is looking at the client's own copy of the entity, whose field has never been anything
        // but empty - so the line reserved room for here was never once drawn. The WAILA tooltip
        // beside it always read the watched copy and always worked, which is what made this look
        // like the screen had lost the line rather than never having had it.
        String builder = golem.watchedSummoner();
        if (builder != null && !builder.isEmpty()) {
            String built = com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.built") + " " + builder;
            int width = font.width(built);
            if (RIGHT - width > MARGIN + font.width(name) + 6) {
                graphics.text(font, built, RIGHT - width, 4, GuiText.argb(0xC9B48D), false);
            }
        }

        // What it is holding, or why it is holding nothing - which is the one fact that explains
        // every other thing a golem is or is not doing. With no tamper it works at nothing, mends
        // nothing and runs from everything, and until this line existed the only way to find that
        // out was to notice it doing nothing and go and read WAILA.
        //
        // Two independent channels are consulted, not one. The watched armed bit is the golem's
        // own account of its slots; the equipment slot is what the renderer actually draws from.
        // In ordinary running they agree, and if they ever do not, that is worth seeing rather
        // than averaging into a single cheerful answer.
        String note;
        int color;
        ItemStack tool = golem.getMainHandItem();
        if (!golem.isArmed()) {
            note = com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.noTamper");
            color = 0xB03A2A;
        } else if (tool == null || tool.isEmpty()) {
            note = com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.toolMissing");
            color = 0xB03A2A;
        } else if (!golem.hasMendingStock()) {
            note = com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.noStock");
            color = 0x8A6A2A;
        } else if (!golem.watchedOrders()) {
            note = com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.noOrders");
            color = 0x8A7A5E;
        } else {
            note = tool.getHoverName()
                .getString();
            color = 0x3A5A2A;
        }
        if (storagePaged()) {
            // The status line gives the storage's arrows its right end, and their page between them.
            graphics.text(font, trim(note, COL_PAGE_PREV - 2 - MARGIN), MARGIN, STATUS_DY, GuiText.argb(color), false);
            String storagePage = (orders().storagePage() + 1) + "/" + orders().storagePages();
            graphics.text(font, storagePage, PAGE_TEXT_MID - font.width(storagePage) / 2, STATUS_DY,
                GuiText.argb(0x3A2A14), false);
        } else {
            graphics.text(font, trim(note, RIGHT - MARGIN), MARGIN, STATUS_DY, GuiText.argb(color), false);
        }

        int headerY = ordersTop + HEADER_DY + 2;
        graphics.text(font, com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.radius") + " " + golem.watchedRadius(),
            RADIUS_TEXT_X,
            headerY,
            GuiText.argb(0x3A2A14), false);

        String pageLabel = (page + 1) + "/" + pages();
        graphics.text(font, pageLabel, PAGE_TEXT_MID - font.width(pageLabel) / 2, headerY, GuiText.argb(0x3A2A14), false);

        for (int row = 0; row < ContainerGolem.ROWS_PER_PAGE; row++) {
            int index = page * ContainerGolem.ROWS_PER_PAGE + row;
            if (index >= families.length) break;
            SurfaceFamily family = families[index];
            int y = ordersTop + FAMILY_DY + row * ROW_PITCH + 2;

            graphics.text(font, trim(family.key(), NAME_WIDTH), MARGIN, y, GuiText.argb(0x3A2A14), false);

            int target = orders().shownTargetFor(family);
            String shown = target < 0 ? com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.ignored") : target + "%";
            value(graphics, trim(shown, VALUE_WIDTH), y, target < 0 ? 0x8A7A5E : 0x2A5A2A);
        }

        drawHeldRow(graphics, ordersTop);
        drawHomeRow(graphics, ordersTop);
    }

    /**
     * The home row: where the golem walks back to, and the two ways of moving it.
     *
     * <p>
     * A golem's home is the one thing about it with no visible answer anywhere. It is set when the
     * shape is built and never again unless somebody knows there is a command for it, and every
     * boundary the golem has - what it works, how far it fights, where it wanders, what it walks
     * back to - is measured from it. A number nothing shows and everything depends on is the kind
     * of thing people file bugs about.
     *
     * <p>
     * Two ways of moving it because they answer different questions. The button is for "here, where
     * I am standing", which is what somebody looking at a road wants; typing is for a place you can
     * read off a map or a sign but cannot conveniently walk to.
     */
    private void drawHomeRow(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int ordersTop) {
        int y = ordersTop + HOME_DY + 2;
        graphics.text(font, trim(com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.home"), NAME_WIDTH), MARGIN, y,
            GuiText.argb(0x3A2A14), false);

        // Nothing where the readout was while the field is open: the field itself is drawn in
        // screen coordinates from drawScreen, because this method runs inside a translate by the
        // panel's corner and a box placed at a screen position would land at twice it.
        if (typing != null) return;
        value(graphics, trim(homeText(), VALUE_WIDTH + 24), y, 0x3A2A14);
    }

    /** The home as it reads on the row, and as it is pre-filled into the field. */
    private String homeText() {
        int[] home = golem.watchedHome();
        return home[0] + " " + home[1] + " " + home[2];
    }

    /**
     * One row for the block in hand, whose order beats its family's.
     *
     * <p>
     * The block being configured is simply the one held, which needs no list to scroll and no
     * picker: point the golem at a stack and the row is about that stack. When nothing orderable is
     * in hand the row says so rather than disappearing, so its buttons keep their place. The name
     * has the line above to itself, because an item name is as long as whichever mod named it
     * decided it was.
     */
    private void drawHeldRow(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int ordersTop) {
        int nameY = ordersTop + HELD_NAME_DY;
        int rowY = ordersTop + HELD_ROW_DY + 2;
        int shown = orders().shownHeldTarget();

        if (shown == ContainerGolem.HELD_NONE) {
            graphics.text(font, trim(com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.holdBlock"), RIGHT - MARGIN),
                MARGIN,
                nameY,
                GuiText.argb(0x8A7A5E), false);
            return;
        }

        ItemStack held = minecraft.player.getMainHandItem();
        String name = held == null ? "?"
            : held.getHoverName()
                .getString();
        graphics.text(font, trim(name, RIGHT - MARGIN), MARGIN, nameY, GuiText.argb(0x3A2A14), false);

        String text;
        int color;
        if (shown == EntityGolemOfWays.NO_BLOCK_TARGET) {
            text = com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.asFamily");
            color = 0x8A7A5E;
        } else if (shown < 0) {
            text = com.trmtgtnh.util.Translate.get("trmtgtnh.golem.gui.ignored");
            color = 0x8A7A5E;
        } else {
            text = shown + "%";
            color = 0x2A5A2A;
        }
        value(graphics, trim(text, VALUE_RIGHT - MARGIN), rowY, color);
    }

    /** Sets a value against the right edge of the value column, clear of the first button. */
    private void value(net.minecraft.client.gui.GuiGraphicsExtractor graphics, String text, int y, int color) {
        graphics.text(font, text, VALUE_RIGHT - font.width(text), y, GuiText.argb(color), false);
    }

    /** Keeps a string inside its column, whatever a translation or another mod called the thing. */
    private String trim(String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, width - 6) + "...";
    }

    /**
     * A small flat button in the panel's own colors.
     *
     * <p>
     * Vanilla's widget texture is twenty pixels tall and is blitted at whatever height the button
     * was given, so a fourteen-pixel button loses the bottom of its own frame and a column of them
     * looks smeared. Four rows of proper twenty-pixel buttons will not fit above the inventory, so
     * these are drawn instead - which the rest of this screen already is.
     */
    private static final class Flat extends Button {

        /**
         * Which button this is.
         *
         * <p>
         * Vanilla's own id is gone - a button carries a callback instead - and the screen's dispatch
         * is a switch over twenty-six of them that is worth keeping exactly as it was. So the id is
         * kept here and handed back, which turns the callback into the dispatch rather than
         * replacing it.
         */
        private final int id;

        private static final int BORDER = 0xFF6B5433;
        private static final int FACE = 0xFFB5A487;
        private static final int FACE_OVER = 0xFFD8C9AA;
        private static final int FACE_OFF = 0xFFBCB4A2;
        private static final int LABEL = 0xFF2A1E0E;
        private static final int LABEL_OFF = 0xFF8A8272;

        Flat(GuiGolem screen, int id, int x, int y, int width, int height, String label) {
            // The screen arrives as a parameter rather than as an enclosing instance, because
            // `this` - outer or otherwise - may not be named in a super() argument, and an inner
            // class does not get round that.
            super(
                x,
                y,
                width,
                height,
                net.minecraft.network.chat.Component.literal(label),
                ignored -> screen.actionPerformed(id),
                DEFAULT_NARRATION);
            this.id = id;
        }

        /** 1.21.1's renderWidget: from 26.1 a button draws itself in extractContents. */
        @Override
        protected void extractContents(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int mouseX, int mouseY,
            float partialTicks) {
            if (!visible) return;

            boolean over = active && mouseX >= getX() && mouseY >= getY() && mouseX < getX() + width && mouseY < getY() + height;

            int face = !active ? FACE_OFF : over ? FACE_OVER : FACE;
            graphics.fill(getX(), getY(), getX() + width, getY() + height, BORDER);
            graphics.fill(getX() + 1, getY() + 1, getX() + width - 1, getY() + height - 1, face);

            Font font = Minecraft.getInstance().font;
            String label = getMessage().getString();
            graphics.text(font, label,
                getX() + (width - font.width(label)) / 2,
                getY() + (height - 8) / 2 + 1,
                GuiText.argb(active ? LABEL : LABEL_OFF), false);
        }
    }
}
