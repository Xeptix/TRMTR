package com.trmtgtnh.client.gui;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.Block;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.client.resources.language.I18n;


import com.trmtgtnh.Client;
import com.trmtgtnh.Trmt;
import com.trmtgtnh.erosion.WearMath;
import com.trmtgtnh.surface.SurfaceFamily;
import com.trmtgtnh.surface.SurfaceRegistry;

/**
 * A read-only page that works the wear config out into plain numbers: how many phases each family
 * wears through, how much traffic reaches each quarter of that, and how long it takes to grow
 * back. Where a server has told this client its own numbers, the difference is shown beside each
 * value in green or red, so tuning a setting shows at a glance how it lands against the server.
 *
 * <p>
 * All arithmetic lives in {@link WearMath}; this only lays it out. Two lines per family - crossings
 * on top, heal days below - is what buys room for eight figures and their diffs without the table
 * running off the side of the screen.
 */
public class GuiWearTable extends Screen {

    private static final int ID_BACK = 1;
    private static final int ID_EDIT = 2;

    private static final int ROW_H = WearTableLayout.ROW_H;

    /** Right edges of the four quarter columns, measured from the content left. */
    private static final int[] QX = { 206, 268, 330, 392 };

    private final Screen parent;
    private final Map<SurfaceFamily, List<ItemStack>> icons = new EnumMap<SurfaceFamily, List<ItemStack>>(
        SurfaceFamily.class);
    /**
     * The pose stack for the frame being drawn, held for the length of that frame.
     *
     * <p>
     * Every draw call takes one at this version and none did in either older edition. The rows, the
     * cells and the cost bar are drawn by private helpers reached from {@link #render} and from
     * nothing else, so the frame's pose is held rather than threaded through all of them - which
     * keeps the layout they carry readable beside the other edition's. {@code GuiGolem} threads the
     * parameter and is the shape to copy where a screen has two or three helpers rather than ten.
     */
    private net.minecraft.client.gui.GuiGraphicsExtractor graphics;

    private SurfaceFamily[] rows;

    private int cursor; // which block in each family's cycle is showing
    private int cycleTicks;
    private int scroll; // pixels the body is scrolled down

    private SurfaceFamily photographFamily;

    public GuiWearTable focusForPhotograph(SurfaceFamily family) {
        photographFamily = family;
        return this;
    }

    /**
     * Whether every row shows its family's plain vanilla block, held still: the harness's screens-weartable photograph
     * (1.0.3). Each row's picture steps to its family's next block every WearIcons.CYCLE_TICKS, so which
     * block a photograph caught hung on the tick its frame landed on and on each edition's order of blocks; held on the
     * vanilla block, as the wear editor's hold and reset buttons hold its own, the photograph is the same in every run
     * and every edition. This screen has no such buttons, so only the harness asks it.
     */
    private boolean stockForPhotograph;

    public GuiWearTable showStockForPhotograph() {
        stockForPhotograph = true;
        return this;
    }

    /** The picture a row draws now: its family's vanilla block under the photograph's hold, else its cycle's. */
    private ItemStack pictureShown(SurfaceFamily family) {
        if (stockForPhotograph) return WearIcons.stock(family);
        List<ItemStack> group = icons.get(family);
        return group == null || group.isEmpty() ? null : group.get(cursor % group.size());
    }

    /** The families whose row's picture is not their plain vanilla block now, for the harness to FAIL. */
    public List<String> picturesOffStock() {
        List<String> off = new ArrayList<String>();
        if (rows == null) return off;
        for (SurfaceFamily family : rows) {
            if (!WearIcons.sameItem(pictureShown(family), WearIcons.stock(family))) off.add(family.key());
        }
        return off;
    }

    /** Which block each row's icon shows now, in the table's order, for the harness to say beside its photograph. */
    public String iconsShown() {
        if (rows == null) return "none, the screen not laid out";
        StringBuilder said = new StringBuilder();
        for (SurfaceFamily family : rows) {
            ItemStack shown = pictureShown(family);
            if (said.length() > 0) said.append(", ");
            said.append(family.key())
                .append(' ');
            if (shown == null) {
                said.append("none");
                continue;
            }
            said.append(
                net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(shown.getItem())
                    .toString());
        }
        return said.toString();
    }

    public GuiWearTable(Screen parent) {
        // A screen carries its own name at this version; the heading's key is handed over so the
        // two cannot disagree.
        super(net.minecraft.network.chat.Component.translatable("trmtgtnh.weartable.title"));
        this.parent = parent;
    }

    /**
     * The legend's sentences in the order the band shows them: the column key, the green/red line where a server has
     * sent its numbers, and the bar's explanation.
     */
    private List<String> legend() {
        List<String> sentences = new ArrayList<String>();
        sentences.add(com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.legend"));
        if (Client.serverPricing() != null) {
            sentences.add(com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.legend.diff"));
        }
        sentences.add(com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.legend.shape"));
        return sentences;
    }

    /** Where everything stands on this screen now, with the legend wrapped by the game's own font. */
    private WearTableLayout layout() {
        return WearTableLayout.of(width, height, legend(), font::width);
    }

    /**
     * Null when the legend is shown whole, inside the panel and clear of the table and the buttons, or what does not
     * fit - the harness's screens part reads it at the size it photographs.
     */
    public String legendMisfit() {
        return layout().misfit(legend(), font::width);
    }

    @Override
    public void init() {
        addRenderableWidget(new Tagged(this, ID_BACK, WearTableLayout.panelLeft(width), WearTableLayout.buttonTop(height), 70, WearTableLayout.BUTTON_H, com.trmtgtnh.util.Translate.get("gui.back")));
        addRenderableWidget(
            new Tagged(this, ID_EDIT,
                WearTableLayout.panelLeft(width) + WearTableLayout.panelWidth(width) - 90,
                WearTableLayout.buttonTop(height),
                90,
                WearTableLayout.BUTTON_H,
                com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.edit")));

        // The staged families, in the order the enum declares them, which reads grass-first.
        List<SurfaceFamily> staged = new ArrayList<SurfaceFamily>();
        for (SurfaceFamily family : SurfaceFamily.values()) {
            if (family.staged) staged.add(family);
        }
        rows = staged.toArray(new SurfaceFamily[staged.size()]);

        // One list of example blocks per family, resolved once. A family with nothing detected
        // falls back to its vanilla stand-in so the row is never iconless.
        icons.clear();
        for (SurfaceFamily family : rows) {
            icons.put(family, new ArrayList<ItemStack>());
        }
        for (SurfaceRegistry.SurfaceState state : SurfaceRegistry.texturableStates()) {
            List<ItemStack> list = icons.get(state.family);
            if (list == null) continue;
            // Each block as its picture, asked as the older editions ask it: see WearIcons.pictureOf.
            ItemStack picture = WearIcons.pictureOf(state.block, state.family);
            if (picture != null) list.add(picture);
        }
        for (SurfaceFamily family : rows) {
            List<ItemStack> list = icons.get(family);
            if (list.isEmpty()) {
                Block fallback = vanillaFor(family);
                Item item = heldForm(fallback);
                if (item != null) list.add(new ItemStack(item));
            }
            // Each row opens on its family's road block: see RowOrder. Flesh, taint and cloud have none, and keep the
            // registry's order.
            if (com.trmtgtnh.command.CommandTrmt.roadBlock(family) == null) continue;
            final Item road = heldForm(com.trmtgtnh.command.CommandTrmt.roadBlock(family));
            RowOrder.leadWith(list, stack -> stack.getItem() == road);
        }
    }

    /**
     * A row's pictures in the order it cycles them, or null for a family with no row - the harness reads it to check
     * each row opens on its family's road block.
     */
    public List<ItemStack> rowPictures(SurfaceFamily family) {
        List<ItemStack> list = icons.get(family);
        return list == null ? null : java.util.Collections.unmodifiableList(list);
    }

    @Override
    public void tick() {
        // A harness photograph is taken after the rows would have cycled: hold each on the road block it opens with.
        if (photographFamily != null || stockForPhotograph) return;
        if (++cycleTicks >= WearIcons.CYCLE_TICKS) {
            cycleTicks = 0;
            cursor++;
        }
    }

    /**
     * The wheel, which is handed over rather than read out of a queue.
     *
     * <p>
     * Both older editions override the whole of mouse handling and ask LWJGL what the wheel did
     * since last time. There is a method for exactly this here and the amount arrives with it;
     * positive is up, as it was. The arithmetic below is unchanged.
     */
    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double sideways, double wheel) {
        // From 1.20.2 the wheel comes with a sideways amount beside it, which neither older edition has; only the
        // wheel is read, as before.
        if (wheel == 0) return super.mouseScrolled(mouseX, mouseY, sideways, wheel);
        scroll -= wheel > 0 ? ROW_H : -ROW_H;
        clampScroll(layout());
        return true;
    }

    /** Keeps the body's scroll inside its rows, which the legend band's height can change under it. */
    private void clampScroll(WearTableLayout at) {
        int content = rows.length * ROW_H;
        int viewport = at.bodyBottom - at.bodyTop;
        int max = Math.max(0, content - viewport);
        if (scroll < 0) scroll = 0;
        if (scroll > max) scroll = max;
    }

    void actionPerformed(Button button, int id) {
        if (id == ID_BACK) minecraft.gui.setScreen(parent);
        if (id == ID_EDIT) minecraft.gui.setScreen(new GuiWearEditor(this));
    }

    /**
     * Over the world, the world dimmed as in 1.7.10, not the game's blur and quarter-dark texture (ScreenBackdrop; from 1.0.1, as the other panel screens did from 1.0.0): the background the game draws in its own layer is its
     * gradient for a screen that says it is in-game UI.
     */
    @Override
    public boolean isInGameUi() {
        return ScreenBackdrop.overWorld();
    }

    /**
     * The panel, then the buttons over it. From 26.1 the game draws a screen's background itself, in a layer of its
     * own before this one: the blur and the menu background that 1.21.1 drew by calling {@code super.renderBackground}
     * at the top of {@code render}. So that call is gone, and so is the empty {@code renderBackground} that kept
     * {@code super.render} from drawing the background a second time over the panel. The order is 1.21.1's:
     * background, panel, buttons.
     */
    @Override
    public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int mouseX, int mouseY, float partial) {
        // Held for the length of this frame; see the field.
        this.graphics = graphics;
        WearTableLayout at = layout();
        clampScroll(at);
        int left = at.panelLeft;
        int right = left + at.panelWidth;
        int top = at.panelTop;
        int bottom = at.panelBottom;
        int cx = width / 2;
        int cl = left + 6;

        // Panel chrome, the same vocabulary the tamper screen uses so the two read as one mod.
        graphics.fill(left - 1, top - 1, right + 1, bottom + 1, 0xFF6A6A7A);
        graphics.fill(left, top, right, bottom, 0xE6141420);
        graphics.fillGradient(left, top, right, top + 18, 0xFF32324A, 0xFF20202C);
        graphics.fill(left, top + 18, right, top + 19, 0xFF6A6A7A);
        graphics.centeredText(font, com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.title"), cx, top + 5, GuiText.argb(0xFFFFFF));

        WearMath.Pricing server = Client.serverPricing();
        String where = server == null ? com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.local")
            : com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.server");
        graphics.text(font, where, right - 6 - font.width(where), top + 5, GuiText.argb(0xB8B8C4));

        // Fixed header band. The two legend lines are trimmed to the space actually in front of
        // the first quarter column rather than run at their natural width - "Crossings - player
        // passes to wear" is a hundred and eighty pixels and the gap is a hundred and sixty, so it
        // used to run straight through the 1/4 heading.
        int legendRoom = QX[0] - font.width("1/4") - 26;
        graphics.text(font,
            fit(com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.head.cross"), legendRoom),
            cl + 20,
            top + 24,
            GuiText.argb(0xC9C9D6));
        graphics.text(font,
            fit(com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.head.heal"), legendRoom),
            cl + 20,
            top + 34,
            GuiText.argb(0xC9C9D6));
        String[] quarters = { "1/4", "1/2", "3/4", "Full" };
        for (int c = 0; c < 4; c++) {
            int w = font.width(quarters[c]);
            graphics.text(font, quarters[c], cl + QX[c] - w, top + 30, GuiText.argb(0x8C8CA0));
        }
        graphics.fill(cl - 2, top + 42, cl + QX[3] + 2, top + 43, 0x30FFFFFF);

        // Scrolled body, clipped to its viewport so rows never spill into the chrome.
        int vTop = at.bodyTop;
        int vBottom = at.bodyBottom;
        // The same box 1.21.1 handed the driver - the panel's width, from the top of the body to its
        // bottom - given in this screen's own units. 1.21.1 set it with GL11.glScissor in real pixels,
        // multiplied by the GUI scale; from 26.1 nothing is drawn while a screen describes itself, so
        // a GL call here would clip nothing, and the box goes on the frame's own scissor stack, which
        // clips every row, label and icon inside it when the frame is drawn.
        graphics.enableScissor(left, vTop, left + at.panelWidth, vBottom);

        for (int i = 0; i < rows.length; i++) {
            int rowY = vTop - scroll + i * ROW_H;
            if (rowY + ROW_H < vTop || rowY > vBottom) continue; // off-screen, skip
            if (rows[i] == photographFamily) graphics.fill(cl - 4, rowY, cl + QX[3] + 2, rowY + ROW_H - 1, 0x557E9933);
            drawRow(rows[i], cl, rowY, server, (i & 1) == 1);
        }

        graphics.disableScissor();

        // The legend's own band at the foot of the panel, under a rule like the header's, every
        // sentence wrapped to the panel's width and none cut (1.0.0). It used to be one line cut
        // with an ellipsis in a strip under the panel and two more squeezed between Back and Edit
        // down to the screen's edge, where the chat and the hotbar draw.
        graphics.fill(cl - 2, at.ruleY, cl + QX[3] + 2, at.ruleY + 1, 0x30FFFFFF);
        for (int i = 0; i < at.lines.size(); i++) {
            graphics.text(font, at.lines.get(i), at.legendLeft, at.lineY(i), GuiText.argb(0x8C8CA0));
        }

        super.extractRenderState(graphics, mouseX, mouseY, partial);
    }

    /**
     * A string cut to fit, with an ellipsis when it had to be cut.
     *
     * <p>
     * Every label on this screen sits beside something else, so a long one does not simply look
     * untidy - it lands on a number. Trimming is the honest failure here: a legend that stops
     * short still reads, where a legend drawn over the 1/4 column makes both unreadable.
     */
    private String fit(String text, int room) {
        if (room <= 0 || font.width(text) <= room) return text;
        return font.plainSubstrByWidth(text, Math.max(0, room - 8)) + "...";
    }

    /**
     * Where a run's cost actually sits, drawn from the four figures beside it and nothing else.
     *
     * <p>
     * Four blocks whose widths are the crossings at a quarter, a half, three quarters and the whole
     * of the run, so the picture is of those four columns and can make no claim they do not. A flat
     * family draws four equal blocks; one that opens cheap and ends dear draws a narrow first block
     * and a wide last one. Stone, cobble, netherrack and end stone are all flat, so the reference is
     * always somewhere on screen.
     *
     * <p>
     * Deliberately not a plot of the curve itself. At the height a row has to spare, the three
     * middle curves sit about one pixel apart at both ends of their ramp - a picture that cannot be
     * read is worse than none, because it looks like information. This separates by two to four
     * pixels at every boundary and stays that way from a run of eighty down to sixteen.
     */
    private void drawCostBar(WearMath.Row live, int cl, int y) {
        final int x0 = cl + 58;
        final int w = 56;
        double total = live.crossings[3];
        if (!(total > 0d)) return;

        // 0x1A, as 1.7.10 draws it: there and on 1.12.2 the alpha test drops anything below 0.1, so 0.9.224 raised
        // these from 0x14 and 0x18 to the floor that shows, and this edition, which has no alpha test, followed.
        graphics.fill(x0, y, x0 + w, y + 7, 0x1AFFFFFF);
        final int[] shade = { 0xFF4A4A5A, 0xFF6A6A7A, 0xFF8C8CA0, 0xFFC9C9D6 };
        int prev = 0;
        for (int k = 0; k < 4; k++) {
            int edge = k == 3 ? w : (int) Math.round(w * live.crossings[k] / total);
            if (edge < prev) edge = prev;
            if (edge > w) edge = w;
            if (edge > prev) graphics.fill(x0 + prev, y, x0 + edge, y + 7, shade[k]);
            prev = edge;
        }
    }

    private void drawRow(SurfaceFamily family, int cl, int rowY, WearMath.Pricing server, boolean shade) {
        int y1 = rowY + 4;
        int y2 = rowY + 15;

        // 0x1A, as 1.7.10 draws it: there and on 1.12.2 the alpha test drops anything below 0.1, so 0.9.224 raised
        // these from 0x14 and 0x18 to the floor that shows, and this edition, which has no alpha test, followed.
        if (shade) graphics.fill(cl - 4, rowY, cl + QX[3] + 2, rowY + ROW_H - 1, 0x1AFFFFFF);
        graphics.fill(cl - 4, rowY + ROW_H - 1, cl + QX[3] + 2, rowY + ROW_H, 0x1AFFFFFF);

        // Cycling block icon.
        ItemStack stack = pictureShown(family);
        if (stack != null) WearIcons.drawIcon(graphics, family.key(), stack, cl, rowY + 4);

        WearMath.Row live = WearMath.rowFor(family);
        int nameColor = live.wears ? 0xFFFFFF : 0xFF808080;
        graphics.text(font, fit(family.key(), 36), cl + 20, y1, GuiText.argb(nameColor));

        if (!live.wears) {
            graphics.text(font, com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.inert"), cl + 20, y2, GuiText.argb(0xFF808080));
            return;
        }

        String meta = live.phases + (live.phases < live.fullPhases ? "/" + live.fullPhases : "")
            + " ph"
            + "  "
            + live.sinkPixels
            + "px"
            + "  "
            + Math.round(live.cap * 100f)
            + "%";
        graphics.text(font, meta, cl + 20, y2, GuiText.argb(0xB8B8C4));

        // In the gap between the family's name and the labels, which is empty on every row: the
        // longest key runs out by cl+54 and the labels start at cl+118.
        drawCostBar(live, cl, rowY + 5);

        graphics.text(font, "cross", cl + 118, y1, GuiText.argb(0x8C8CA0));
        graphics.text(font, "days", cl + 118, y2, GuiText.argb(0x8C8CA0));

        WearMath.Row base = server == null ? null : WearMath.rowFrom(family, server);
        for (int c = 0; c < 4; c++) {
            drawCell(
                compact(live.crossings[c]),
                base == null ? Double.NaN : live.crossings[c] - base.crossings[c],
                cl + QX[c],
                y1);
            drawCell(
                compact(live.healDays[c]),
                base == null ? Double.NaN : live.healDays[c] - base.healDays[c],
                cl + QX[c],
                y2);
        }
    }

    /** One value, right-aligned to {@code rightX}, with its server delta just left of it when there is one. */
    private void drawCell(String value, double delta, int rightX, int y) {
        int vw = font.width(value);
        if (!Double.isNaN(delta) && Math.abs(delta) >= 0.5d) {
            String tag = (delta > 0 ? "+" : "-") + compact(Math.abs(delta));
            int color = delta > 0 ? 0xFF6AD46A : 0xFFE0605A;
            int tw = font.width(tag);
            graphics.text(font, tag, rightX - vw - 3 - tw, y, GuiText.argb(color));
        }
        graphics.text(font, value, rightX - vw, y, GuiText.argb(0xFFFFFF));
    }

    /** Four glyphs at most: 42, 380, 1.2k, 14k, 2.3M. */
    static String compact(double v) {
        double a = Math.abs(v);
        if (a < 10d) return trim(v);
        if (a < 1000d) return String.valueOf(Math.round(v));
        if (a < 1_000_000d) return oneDp(v / 1000d) + "k";
        return oneDp(v / 1_000_000d) + "M";
    }

    private static String trim(double v) {
        String s = String.format(java.util.Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    private static String oneDp(double v) {
        if (v >= 100d) return String.valueOf(Math.round(v));
        String s = String.format(java.util.Locale.ROOT, "%.1f", v);
        return s.endsWith(".0") ? s.substring(0, s.length() - 2) : s;
    }

    private static Block vanillaFor(SurfaceFamily family) {
        switch (family) {
            case GRASS:
                return Blocks.GRASS_BLOCK;
            case DIRT:
                return Blocks.DIRT;
            case SAND:
                return Blocks.SAND;
            case GRAVEL:
                return Blocks.GRAVEL;
            case STONE:
                return Blocks.STONE;
            case COBBLE:
                return Blocks.COBBLESTONE;
            case NETHER:
                return Blocks.NETHERRACK;
            case END:
                return Blocks.END_STONE;
            case SNOW:
                return Blocks.SNOW_BLOCK;
            case ICE:
                return Blocks.ICE;
            case SCULK:
                // Vanilla's own from 1.19, so it has a road, a yard platform and a row to open on (0.9.229).
                return Blocks.SCULK;
            case FLESH:
            case TAINT:
            case CLOUD:
                // No vanilla block is flesh, taint or cloud (0.9.229, cloud): a row with none of its
                // own detected shows nothing rather than another family's block.
                return null;
            default:
                return Blocks.DIRT;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    /**
     * The item form of a block, or null where it has none.
     *
     * <p>
     * The other edition asks {@link Item#getItemFromBlock} and tests the answer for null. 1.12.2
     * answers {@code Items.AIR} for a block nobody can hold and never null, so that test stops
     * firing: a ghost block, or anything else registered without an item, would be offered to a
     * picture as an empty stack and drawn as a gap. Named here so that the six places which ask have
     * one answer between them.
     */
    private static Item heldForm(Block block) {
        if (block == null) return null;
        Item item = block.asItem();
        return item == null || item == net.minecraft.world.item.Items.AIR ? null : item;
    }

    /**
     * A button that remembers which one it is. See {@code GuiTamper.Tagged}: vanilla's id is gone
     * and the dispatch below tests one, so the button keeps it and hands it back.
     */
    private static final class Tagged extends Button.Plain {

        Tagged(GuiWearTable screen, int id, int x, int y, int width, int height, String label) {
            super(
                x,
                y,
                width,
                height,
                net.minecraft.network.chat.Component.literal(label),
                pressed -> screen.actionPerformed((Button) pressed, id),
                DEFAULT_NARRATION);
        }
    }
}
