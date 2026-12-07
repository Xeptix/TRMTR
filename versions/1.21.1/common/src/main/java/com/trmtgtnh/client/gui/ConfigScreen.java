package com.trmtgtnh.client.gui;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import me.shedaniel.clothconfig2.impl.builders.SubCategoryBuilder;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.client.settings.SettingsKeys;
import com.trmtgtnh.config.ConfigFile;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.util.Translate;
import com.trmtgtnh.network.PacketPushConfig;
import com.trmtgtnh.network.TrmtNetwork;

/**
 * The in-game settings screen, built from this mod's own config file.
 *
 * <p>
 * <strong>This is the one place this port takes a dependency it refuses everywhere else, and the
 * reason is that there is nothing left to refuse it in favour of.</strong> Both older editions build
 * this screen out of Forge's {@code GuiConfig}, {@code IModGuiFactory} and {@code IConfigElement};
 * all three are gone at this version and vanilla has never had a settings screen for a mod. Cloth
 * Config is what every mod on both loaders uses instead, it is one artifact with the same API on
 * each, and the alternative is writing a scrolling property editor from scratch - which is a
 * fortnight of work to arrive somewhere worse. So {@code TrmtConfigGui}, {@code TrmtGuiFactory},
 * {@code ConfigAdapter}, {@code BlockIconArrayEntry} and {@code MobIconArrayEntry} are replaced by
 * this one class. It was required until 0.9.227; from 0.9.228 it is optional, as on 26.x - this mod
 * has a screen of its own ({@link WornPathScreen}), and {@link ConfigScreens} builds this one only
 * where Cloth is installed and {@code client.settingsScreen} asks for it. The user-facing entry point is
 * {@code ConfigScreens}, which guards the load of Cloth's types when Cloth is absent.
 *
 * <h2>Built from the file, not from a list</h2>
 *
 * <p>
 * Every setting on this screen comes from walking {@link ConfigFile}, which means a setting added to
 * the config appears here with no second place to edit. The other edition's {@code ConfigAdapter}
 * does the same walk into Forge's own element type and is a hundred lines longer for it; what is
 * gone with it is the projection it made - Cloth writes through a save consumer per entry, so there
 * is no second copy to keep in step or to discard on escape.
 *
 * <h2>What is kept exactly</h2>
 *
 * <p> The headings are 1.7.10's, in its order, and {@link ConfigLayout} says which: presets, then client - the
 * only part a player on somebody else's server can actually change - then the rest as that screen names them,
 * then each family as a heading of its own. The six 1.7.10 leaves to a text editor are left off here too.
 *
 * <p>
 * The two buttons are kept as well, at the top of the first category rather than in a row of their
 * own - Cloth owns its own footer, and an entry that is a button is a smaller intrusion than taking
 * that over. They are shown only where there is a world to use them in, which is the same gate the
 * other edition puts on them.
 *
 * <p> The block and mob lists draw an icon beside each entry, which is what {@code BlockIconArrayEntry} and
 * {@code MobIconArrayEntry} were for there: {@link IconListEntry} is Cloth's list with rows that leave room
 * for one. The two counted settings, {@code wearGradations} and {@code wearRotations}, slide.
 */
public final class ConfigScreen {

    private ConfigScreen() {}

    /**
     * The whole screen, or null where there is no config to show.
     *
     * @param parent what Done goes back to, which each loader knows and this does not
     */
    public static Screen build(Screen parent) {
        ConfigFile config = TrmtConfig.raw();
        if (config == null) return null;

        // Solid (1.0.0): the dark dirt behind the list and the lighter dirt above and below it, opaque, as Forge's screen
        // draws it in the 1.7.10 edition and Cloth 11 draws it at 1.20.1. Cloth 15 starts every builder transparent
        // (ConfigBuilderImpl's constructor, read in 15.0.140's jar), and a transparent Cloth screen draws only the
        // game's blur and its quarter-dark in-world menu texture, so the world showed through every word. Solid, it
        // draws no veil over its tab row and no texture behind its list, and asks for the menu background where Cloth
        // 11 drew its dirt - and there its dirt is drawn for it (drawBackground, MixinClothDrawsItsDirt), because
        // Cloth 15 lays that dirt out and never draws it.
        ConfigBuilder builder = ConfigBuilder.create()
            .setParentScreen(parent)
            .setTitle(Component.literal(Trmt.NAME))
            .setSavingRunnable(ConfigScreen::saved)
            .solidBackground();
        ConfigEntryBuilder entries = builder.entryBuilder();

        boolean first = true;
        // Every category the own screen's tabs hold, in their order, then the families (0.9.228) - until then the
        // six the file alone held were left off here, as Forge's screen leaves them off in the 1.7.10 edition no
        // longer.
        for (String name : ConfigLayout.otherScreenHeadings(config.getCategoryNames())) {
            ConfigFile.Category category = config.getCategory(name);
            if (category == null) continue;
            // Each heading by the own screen's tab name (0.9.228).
            String key = ConfigLayout.headingKey(name);
            ConfigCategory shown = builder.getOrCreateCategory(
                key == null ? Component.literal(title(leaf(name))) : Component.translatable(key));
            if (first) {
                first = false;
                buttons(shown, parent);
            }
            fill(shown, entries, config, name, category);
        }
        Screen built = builder.build();
        // The way back to the own screen is added to this screen once it has laid itself out (ConfigScreens.afterInit).
        ConfigScreens.builtCloth(built, parent);
        return built;
    }

    /** The game's dirt, which Cloth's screen is drawn on (its default background, {@code textures/block/dirt.png}). */
    static final net.minecraft.resources.ResourceLocation DIRT = net.minecraft.resources.ResourceLocation
        .withDefaultNamespace("textures/block/dirt.png");

    /** The shade of Cloth's dirt above and below its list, out of 255: 64, as Cloth 11 drew it at 1.20.1. */
    static final int HOLE_SHADE = 64;

    /** The shade of Cloth's dirt behind its list, out of 255: 32, as Cloth 11 drew it at 1.20.1. */
    static final int LIST_SHADE = 32;

    /** How deep the shadow inside the list's top and bottom edges is, in GUI pixels: 4, as Cloth 11 drew it. */
    static final int SHADOW = 4;

    /**
     * Cloth's solid background, drawn for it (1.0.0): the dirt above and below the list at {@link #HOLE_SHADE} (the tab
     * row on it, as at 1.20.1), behind the list at {@link #LIST_SHADE} and moving with its scroll, and the shadow inside
     * the list's edges - what Cloth 15.0.140 lays out and never draws (MixinClothDrawsItsDirt), in Cloth's own tiling,
     * sixteen pixels of dirt over 32 GUI pixels. Measured against 1.20.1's photograph of the same screen, the dirt above
     * the list is the same to the pixel and the list's the same on average. So the screen reads as Forge's does in the
     * 1.7.10 edition and Cloth 11's at 1.20.1: opaque. The shadow is drawn under the list's rows, where Cloth 11 drew it
     * over them, since this is drawn before them. False, and nothing drawn, for a screen that is not Cloth's tabbed one.
     */
    static boolean drawBackground(Screen screen, net.minecraft.client.gui.GuiGraphics graphics) {
        if (!(screen instanceof me.shedaniel.clothconfig2.gui.ClothConfigScreen)) return false;
        me.shedaniel.clothconfig2.gui.ClothConfigScreen cloth = (me.shedaniel.clothconfig2.gui.ClothConfigScreen) screen;
        if (cloth.listWidget == null) return false;
        int width = screen.width;
        int height = screen.height;
        int top = cloth.listWidget.top;
        int bottom = cloth.listWidget.bottom;
        dirt(graphics, 0, 0, width, top, 0, HOLE_SHADE);
        dirt(graphics, 0, bottom, width, height, 0, HOLE_SHADE);
        dirt(graphics, 0, top, width, bottom, (int) cloth.listWidget.getScroll(), LIST_SHADE);
        graphics.fillGradient(0, top, width, top + SHADOW, 0xFF000000, 0x00000000);
        graphics.fillGradient(0, bottom - SHADOW, width, bottom, 0x00000000, 0xFF000000);
        return true;
    }

    /** The game's dirt over a rectangle at one shade, tiled from the screen's own corner and moved down by {@code scroll}. */
    private static void dirt(net.minecraft.client.gui.GuiGraphics graphics, int x0, int y0, int x1, int y1, int scroll,
        int shade) {
        if (x1 <= x0 || y1 <= y0) return;
        float tone = shade / 255F;
        graphics.setColor(tone, tone, tone, 1F);
        graphics.blit(DIRT, x0, y0, (float) x0, (float) (y0 + scroll), x1 - x0, y1 - y0, 32, 32);
        graphics.setColor(1F, 1F, 1F, 1F);
    }

    /**
     * A heading's own name: {@code families.grass} is headed "Grass", as Forge heads it on the 1.7.10
     * screen by the category's last part.
     */
    private static String leaf(String name) {
        int dot = name.lastIndexOf('.');
        return dot < 0 ? name : name.substring(dot + 1);
    }

    /** Every setting under one top-level category, with its folders as sub-categories. */
    private static void fill(ConfigCategory shown, ConfigEntryBuilder entries, ConfigFile config, String top,
        ConfigFile.Category category) {
        // In the page's own order, which on the multipliers page is not the file's (ConfigLayout.ordered).
        for (String name : ConfigLayout.ordered(top, category.getValues()
            .keySet())) {
            ConfigFile.Setting setting = category.get(name);
            if (setting != null) shown.addEntry(entry(entries, top, setting));
        }

        // The folders, in the order the file holds them.
        Map<String, List<ConfigFile.Setting>> folders = new LinkedHashMap<String, List<ConfigFile.Setting>>();
        for (String name : config.getCategoryNames()) {
            if (!name.startsWith(top + ConfigFile.CATEGORY_SPLITTER)) continue;
            ConfigFile.Category inside = config.getCategory(name);
            if (inside == null) continue;
            List<ConfigFile.Setting> held = new ArrayList<ConfigFile.Setting>();
            for (ConfigFile.Setting setting : inside.getValues()
                .values()) {
                if (setting != null) held.add(setting);
            }
            if (!held.isEmpty()) folders.put(name.substring(top.length() + 1), held);
        }
        for (Map.Entry<String, List<ConfigFile.Setting>> folder : folders.entrySet()) {
            SubCategoryBuilder made = entries.startSubCategory(Component.literal(title(folder.getKey())));
            String inside = top + ConfigFile.CATEGORY_SPLITTER + folder.getKey();
            for (ConfigFile.Setting setting : folder.getValue()) {
                made.add(entry(entries, inside, setting));
            }
            shown.addEntry(made.build());
        }
    }

    /** One setting, as whichever kind of entry its own type asks for. */
    static me.shedaniel.clothconfig2.api.AbstractConfigListEntry<?> entry(ConfigEntryBuilder entries,
        String category, final ConfigFile.Setting setting) {
        Component name = named(setting);
        Component[] note = note(setting);
        // A suggested setting shows the visit's value, and a save of it is the player's choice.
        final String shown = heldShown(category, setting);

        if (setting.isList()) {
            // A list of blocks or mobs draws what each line names: Cloth's list, with rows of this mod's own that
            // leave room for the picture.
            ConfigLayout.Icons icons = ConfigLayout.iconsFor(category, setting.getName());
            if (icons != ConfigLayout.Icons.NONE) {
                final java.util.Optional<Component[]> hover = note.length == 0 ? java.util.Optional.empty()
                    : java.util.Optional.of(note);
                final List<String> defaults = Arrays.asList(setting.getDefaultList());
                return new IconListEntry(
                    name,
                    heldList(shown, setting),
                    () -> hover,
                    values -> heldSave(category, setting, shown, heldJoin(values),
                        () -> setting.set(values.toArray(new String[values.size()]))),
                    () -> defaults,
                    entries.getResetButtonKey(),
                    icons);
            }
            return entries.startStrList(name, heldList(shown, setting))
                .setDefaultValue(Arrays.asList(setting.getDefaultList()))
                .setTooltip(note)
                .setSaveConsumer(values -> heldSave(category, setting, shown, heldJoin(values),
                    () -> setting.set(values.toArray(new String[values.size()]))))
                .setExpanded(false)
                .build();
        }

        switch (setting.getType()) {
            case BOOLEAN:
                // The restart note on every kind, not only the words (0.9.227): the one setting that needs a
                // restart, perSurfaceTextures, is a switch, and was shown as one that takes effect at once.
                return needsRestart(
                    entries.startBooleanToggle(name, Boolean.parseBoolean(shown))
                        .setDefaultValue(Boolean.parseBoolean(setting.getDefault()))
                        .setTooltip(note)
                        .setSaveConsumer(value -> heldSave(category, setting, shown, String.valueOf(value),
                            () -> setting.set(value.booleanValue()))),
                    setting)
                        .build();
            case INTEGER: {
                // The two counted settings slide rather than type - within Cloth, by its own slider. A slider needs
                // both ends, which both have.
                if (ConfigLayout.slides(category, setting.getName()) && setting.isBounded()) {
                    int min = (int) setting.getMin();
                    int max = (int) setting.getMax();
                    return needsRestart(
                        entries
                            .startIntSlider(name, clamp((int) number(shown, min), min, max), min, max)
                            .setDefaultValue(clamp((int) number(setting.getDefault(), min), min, max))
                            .setTooltip(note)
                            .setSaveConsumer(value -> heldSave(category, setting, shown, String.valueOf(value),
                        () -> setting.set(value.intValue()))),
                        setting)
                            .build();
                }
                me.shedaniel.clothconfig2.impl.builders.IntFieldBuilder made = entries
                    .startIntField(name, (int) number(shown, 0D))
                    .setDefaultValue((int) number(setting.getDefault(), 0D))
                    .setTooltip(note)
                    .setSaveConsumer(value -> heldSave(category, setting, shown, String.valueOf(value),
                        () -> setting.set(value.intValue())));
                if (setting.isBounded()) {
                    made.setMin((int) setting.getMin())
                        .setMax((int) setting.getMax());
                }
                return needsRestart(made, setting).build();
            }
            case DOUBLE: {
                me.shedaniel.clothconfig2.impl.builders.DoubleFieldBuilder made = entries
                    .startDoubleField(name, number(shown, 0D))
                    .setDefaultValue(number(setting.getDefault(), 0D))
                    .setTooltip(note)
                    .setSaveConsumer(value -> heldSave(category, setting, shown, String.valueOf(value),
                        () -> setting.set(String.valueOf(value))));
                if (setting.isBounded()) {
                    made.setMin(setting.getMin())
                        .setMax(setting.getMax());
                }
                return needsRestart(made, setting).build();
            }
            default: {
                // A setting that names its own valid values gets a chooser, not a text box.
                //
                // Found by the unwired sweep: ConfigFile.Setting has carried getValidValues() in this edition since
                // it was ported and nothing ever asked it, so every such setting - the wear patterns, the looks -
                // was a free text field here and a constrained chooser in the other two. A player could type a
                // pattern that does not exist and the screen would take it. That is a difference in what the mod
                // lets you do, not in how it looks.
                String[] choices = setting.getValidValues();
                if (choices != null && choices.length > 0) {
                    String current = shown;
                    boolean known = false;
                    for (String one : choices) {
                        if (one.equals(current)) known = true;
                    }
                    // A value already in the file that is not on the list would otherwise be dropped
                    // silently the moment the screen opened; it stays, and choosing anything else
                    // leaves it behind.
                    return needsRestart(
                        entries.startSelector(name, known ? choices : with(choices, current), current)
                            .setNameProvider(value -> {
                                String key = SettingsKeys.option(category + "." + setting.getName(), value);
                                String title = Translate.get(key);
                                return Component.literal(key.equals(title) ? value : title);
                            })
                            .setDefaultValue(setting.getDefault())
                            .setTooltip(note)
                            .setSaveConsumer(value -> heldSave(category, setting, shown, value, () -> setting.set(value))),
                        setting)
                                .build();
                }
                return needsRestart(
                    entries.startStrField(name, shown)
                        .setDefaultValue(setting.getDefault())
                        .setTooltip(note)
                        .setSaveConsumer(value -> heldSave(category, setting, shown, value, () -> setting.set(value))),
                    setting)
                            .build();
            }
        }
    }

    /**
     * Marks a setting that only takes effect after a restart, where it says so.
     *
     * <p>
     * The other two editions pass {@code requiresMcRestart} to Forge's own screen, which puts a note
     * beside the entry. Cloth has the same idea under a different name, and this edition was carrying
     * the flag without ever telling anybody - so a setting that needed a restart looked exactly like
     * one that did not, and the only way to find out was that nothing happened.
     */
    private static <T, E extends me.shedaniel.clothconfig2.api.AbstractConfigListEntry<T>,
        B extends me.shedaniel.clothconfig2.impl.builders.FieldBuilder<T, E, B>> B needsRestart(B made,
            ConfigFile.Setting setting) {
        made.requireRestart(setting.requiresMcRestart());
        return made;
    }

    /**
     * What this screen shows for a setting: the visit's value where a server suggests it, so the player sees what
     * is in use and can set it back to their own here; the file's own value everywhere else. A list as its items
     * joined by a comma and a space, as a server's rule writes it.
     */
    private static String heldShown(String category, ConfigFile.Setting setting) {
        String own = setting.isList() ? heldJoin(Arrays.asList(setting.getStringList())) : setting.getString();
        return com.trmtgtnh.config.ClientSettingsHeld.shown(category, setting.getName(), own);
    }

    /** A list setting's items as shown: the file's own, or the visit's held value split at its commas. */
    private static List<String> heldList(String shown, ConfigFile.Setting setting) {
        List<String> own = Arrays.asList(setting.getStringList());
        if (shown.equals(heldJoin(own))) return own;
        List<String> items = new ArrayList<String>();
        for (String part : shown.split(",")) {
            String item = part.trim();
            if (!item.isEmpty()) items.add(item);
        }
        return items;
    }

    /** A list's items joined by a comma and a space, as a server's rule writes a list. */
    private static String heldJoin(List<String> values) {
        StringBuilder out = new StringBuilder();
        for (String value : values) {
            if (out.length() > 0) out.append(", ");
            out.append(value);
        }
        return out.toString();
    }

    /**
     * One entry's save: a setting a server suggests takes a change from what was shown as the player's choice for
     * the visit, their own value among them, and leaves the file; every other setting is written as ever.
     */
    static void heldSave(String category, ConfigFile.Setting setting, String shown, String value, Runnable write) {
        if (!com.trmtgtnh.config.ClientSettingsHeld.screenSaved(category, setting.getName(), shown, value)) write.run();
    }

    /** The valid values with one more on the end, for a file that already holds something else. */
    private static String[] with(String[] choices, String extra) {
        String[] all = new String[choices.length + 1];
        System.arraycopy(choices, 0, all, 0, choices.length);
        all[choices.length] = extra;
        return all;
    }

    /**
     * A setting's comment, wrapped, and its range or default line, as the lines of its hover: the own screen's
     * words, from {@link ConfigWords#noteLines} (0.9.228).
     *
     * <p>
     * Every line of the comment, because these comments are the documentation. The range and the default follow
     * once, in the line every edition writes the same way - until 0.9.227 this hover ended with the file's own
     * {@code [range: 0.0 ~ 10.0, default: 0.20000000298023224]}, which said the default as a widened float and
     * nothing at all for a setting with no bounds. Cloth draws no range of its own in a tooltip, so the line is said
     * here once and nowhere else.
     */
    private static Component[] note(ConfigFile.Setting setting) {
        List<String> lines = ConfigWords.noteLines(setting);
        Component[] out = new Component[lines.size()];
        for (int at = 0; at < out.length; at++) {
            out[at] = Component.literal(lines.get(at));
        }
        return out;
    }

    /** The two things this screen does besides editing, where there is a world to do them in. */
    private static void buttons(ConfigCategory shown, Screen parent) {
        Minecraft client = Minecraft.getInstance();
        if (client == null || client.level == null) return;

        shown.addEntry(
            new ActionEntry(
                Component.literal(com.trmtgtnh.util.Translate.get("trmtgtnh.config.push")),
                () -> TrmtNetwork.pushConfig(asLines())));
        shown.addEntry(
            new ActionEntry(
                Component.literal(com.trmtgtnh.util.Translate.get("trmtgtnh.weartable.button")),
                // Over the screen showing at the click - the settings screen itself - as 1.7.10's opens it over
                // itself (0.9.227). Opened over the screen the settings came from, Back skipped the settings and
                // threw away every edit on them not yet saved.
                () -> {
                    Minecraft at = Minecraft.getInstance();
                    at.setScreen(new GuiWearTable(at.screen));
                }));
    }

    /**
     * Every simple setting, as category, key and value - the lines offered to a server.
     *
     * <p>
     * Carried from the other edition's screen, including what never goes and why: that is
     * {@link PacketPushConfig#travels}, and a list goes joined on a control character no config value
     * can contain, because the one setting somebody most wants to hand a server is which blocks count
     * as what.
     */
    private static List<String> asLines() {
        List<String> lines = new ArrayList<String>();
        // The real settings rather than anything this screen is holding: what is offered to somebody
        // else's machine should come from the mod's own file.
        ConfigFile config = TrmtConfig.raw();
        if (config == null) return lines;
        for (String name : config.getCategoryNames()) {
            ConfigFile.Category category = config.getCategory(name);
            for (ConfigFile.Setting property : category.getValues()
                .values()) {
                if (property == null || property.getName() == null) continue;
                if (!PacketPushConfig.travels(name, property.getName())) continue;
                String value = property.isList() ? join(property.getStringList()) : property.getString();
                String line = name + "\t" + property.getName() + "\t" + value;
                // Dropped whole rather than cut short, as there: half of a block list applied to a
                // server's config would be worse than none of it.
                if (PacketPushConfig.fits(line)) lines.add(line);
            }
        }
        return lines;
    }

    /** A list as one line, on a separator no config value can contain. */
    private static String join(String[] values) {
        if (values == null || values.length == 0) return "";
        StringBuilder out = new StringBuilder();
        for (int at = 0; at < values.length; at++) {
            if (at > 0) out.append('\u001f');
            out.append(values[at]);
        }
        return out.toString();
    }

    /**
     * Done was pressed, so what the entries wrote is written to disk and read back.
     *
     * <p>
     * Through the same reload the command uses, so an edit here lands exactly as an edit to the file
     * and a {@code /trmt reload} would - including the surface re-detection and the texture rebuild
     * it may ask for. The other edition goes through Forge's config-changed event to the same place.
     */
    static void saved() {
        // Saved at once and reloaded where the world is: this fires on the client thread, which in single player
        // does not own the world, so the reload waits for the integrated server's thread - and the save goes first,
        // because that thread's next tick never comes when a player goes from the pause menu straight to Save and
        // Quit. It reloads what the entries just wrote rather than the file, and on somebody else's server it is the
        // path that tells the player, once a visit, that the server's numbers stood over their edit.
        com.trmtgtnh.config.ConfigReload.fromGuiDeferred();
    }

    /** A category or setting name as a heading: {@code wearStrength} reads as "Wear strength". */
    /**
     * What a setting is called on screen: its own translated name where it declares one, and
     * otherwise its key, spaced out.
     *
     * <p>
     * <strong>Three settings declare one</strong> - {@code showErosion},
     * {@code overlayDistanceChunks} and {@code perSurfaceTextures} - and they are the three a player
     * is most likely to go looking for, which is why they were given human names in the first place.
     * Both older editions hand the key to Forge's own config screen, which looks it up and shows the
     * translation; this screen is not Forge's, so nothing was looking it up and the three read "Show
     * erosion", "Overlay distance chunks" and "Per surface textures" here while reading "Show worn
     * paths", "Overlay distance" and "Per-surface wear textures" in the other two. The translations
     * were already shipped in this edition's {@code en_us.json}; only the question was missing.
     *
     * <p>
     * A key that has no translation is shown spaced out rather than raw, which is the test Forge
     * makes too: {@code Language.getOrDefault} hands back the key itself when it knows nothing about
     * it, so a key is translated exactly when the answer differs from the question.
     */
    private static Component named(ConfigFile.Setting setting) {
        String key = setting.getLanguageKey();
        if (key != null && !key.isEmpty()) {
            String said = com.trmtgtnh.util.Translate.get(key);
            if (!key.equals(said)) return Component.literal(said);
        }
        return Component.literal(title(setting.getName()));
    }

    /** A name as a heading or folder is drawn with it; package-wide so the rest of the package names it the same way. */
    static String title(String name) {
        if (name == null || name.isEmpty()) return "";
        StringBuilder out = new StringBuilder();
        for (int at = 0; at < name.length(); at++) {
            char one = name.charAt(at);
            if (at > 0 && Character.isUpperCase(one) && !Character.isUpperCase(name.charAt(at - 1))) {
                out.append(' ')
                    .append(Character.toLowerCase(one));
            } else if (one == '.' || one == '_') {
                out.append(' ');
            } else {
                out.append(at == 0 ? Character.toUpperCase(one) : one);
            }
        }
        return out.toString();
    }

    private static int clamp(int value, int min, int max) {
        return value < min ? min : value > max ? max : value;
    }

    private static double number(String text, double fallback) {
        try {
            return Double.parseDouble(text.trim());
        } catch (RuntimeException notANumber) {
            return fallback;
        }
    }

    /** Lower-cased, for the one comparison this file makes on a name. */
    static String key(String name) {
        return name == null ? "" : name.toLowerCase(Locale.ROOT);
    }
}
