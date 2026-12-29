package com.trmtgtnh.client.gui;

import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;

import me.shedaniel.clothconfig2.gui.entries.AbstractTextFieldListListEntry;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.ItemStack;

/**
 * A list of names on the settings screen that draws, beside each line, the block it names - or, for
 * the mob list, that mob's spawn egg.
 *
 * <p>
 * The 1.7.10 screen does this with {@code BlockIconArrayEntry} and {@code MobIconArrayEntry}, rows in
 * Forge's array editor. This screen is Cloth's and
 * Cloth's own string list makes its rows through a constructor argument nothing outside it can
 * reach. So this is Cloth's list with its own rows: the same text field Cloth draws, moved right by an
 * icon's width, and the icon in the gap. Everything else - adding, removing, resetting, the save -
 * is Cloth's, inherited unchanged.
 *
 * <p>
 * A name nothing answers to draws nothing, the same answer 1.7.10 gives for a mob with no egg; and a
 * block whose renderer throws is never asked again, which {@link WearIcons#drawIcon} remembers. From
 * 0.9.228 a mob's line draws what the mod's own screen draws ({@link MobPictures}): the mob itself
 * where there is a world to make it in, else its egg, else this mod's own generic egg. The rows stay
 * text rows, as the 1.7.10 edition's Forge screen keeps them: the number field of their own and the
 * red unknown name are the own screen's.
 */
public final class IconListEntry extends AbstractTextFieldListListEntry<String, IconListEntry.Cell, IconListEntry> {

    /** An icon's width and a two-pixel gap: the room the text field gives up. */
    static final int ICON_ROOM = 18;

    private final ConfigLayout.Icons kind;

    /** Told of each row that drew its picture this frame; null outside a check. */
    interface RowWatch {
        void drawn(String name, int y, int height);
    }

    // Typed by this class's own interface, not the harness's, so the published source, which leaves the
    // harness out, still compiles.
    RowWatch rowProbe;

    /** The bottom of the second row with a block icon, or the start if there are fewer than two. */
    int secondIconRowBottom(int firstRow) {
        int y = firstRow;
        int icons = 0;
        for (Cell cell : cells) {
            y += cell.getCellHeight();
            if (!cell.iconForName(cell.getValue()).isEmpty()) {
                if (++icons == 2) return y;
            }
        }
        return firstRow;
    }

    public IconListEntry(Component name, List<String> value, Supplier<Optional<Component[]>> tooltip,
        Consumer<List<String>> save, Supplier<List<String>> defaults, Component resetKey, ConfigLayout.Icons kind) {
        // Collapsed, no restart, a delete button on each line and new lines at the top: what
        // StringListBuilder hands Cloth's own string list, which this screen used until 0.9.223.
        super(name, value, false, tooltip, save, defaults, resetKey, false, true, true, Cell::new);
        this.kind = kind;
        setAddTooltip(Component.translatable("text.cloth-config.list.add"));
        setRemoveTooltip(Component.translatable("text.cloth-config.list.remove"));
    }

    @Override
    public IconListEntry self() {
        return this;
    }

    /** One line: Cloth's text field, and the picture of what it names. */
    public static final class Cell
        extends AbstractTextFieldListListEntry.AbstractTextFieldListCell<String, Cell, IconListEntry> {

        private String lastText;
        private ItemStack icon = ItemStack.EMPTY;

        public Cell(String value, IconListEntry outer) {
            super(value, outer);
        }

        @Override
        protected String substituteDefault(String value) {
            return value == null ? "" : value;
        }

        @Override
        protected boolean isValidText(String text) {
            return true;
        }

        @Override
        public String getValue() {
            return widget.getValue();
        }

        @Override
        public Optional<Component> getError() {
            return Optional.empty();
        }

        /** Cloth's render, renamed with the game's extract step in 26.1; drawn as 1.21.1 drew it. */
        @Override
        public void extractRenderState(net.minecraft.client.gui.GuiGraphicsExtractor graphics, int index, int y, int x, int entryWidth,
            int entryHeight, int mouseX, int mouseY, boolean isSelected, float delta) {
            // Cloth's row first, a little narrower, so a renderer that leaves anything behind cannot
            // reach the text of its own row - the order 1.7.10 draws in for the same reason.
            super.extractRenderState(
                graphics,
                index,
                y,
                x + ICON_ROOM,
                entryWidth - ICON_ROOM,
                entryHeight,
                mouseX,
                mouseY,
                isSelected,
                delta);

            String text = widget.getValue();
            if (listListEntry.kind == ConfigLayout.Icons.MOB) {
                // What the own screen's list page draws, in its order - the mob itself, its egg, the generic egg -
                // asked of what the field holds this frame (0.9.228). Cloth makes a row added with its "+" through
                // this same cell, so a new row and a typed name show their picture at once here too.
                MobPictures.draw(graphics, text, x, y + 2);
                return;
            }
            // The text field stands at y + 1 and is eighteen high, so sixteen at y + 2 sits in the
            // middle of it, the height of an inventory slot.
            ItemStack stack = iconForName(text);
            if (WearIcons.queueIcon(graphics, text.trim(), stack, x, y + 2) && listListEntry.rowProbe != null) {
                listListEntry.rowProbe.drawn(text, y, entryHeight);
            }
        }

        private ItemStack iconForName(String text) {
            if (!text.equals(lastText)) {
                lastText = text;
                icon = resolve(listListEntry.kind, text);
            }
            return icon;
        }
    }

    /** One line as a stack to draw, or the empty stack: {@link ConfigIcons}, which names no Cloth type (0.9.227). */
    static ItemStack resolve(ConfigLayout.Icons kind, String raw) {
        return ConfigIcons.resolve(kind, raw);
    }
}
