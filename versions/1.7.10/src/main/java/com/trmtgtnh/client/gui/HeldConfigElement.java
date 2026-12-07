package com.trmtgtnh.client.gui;

import java.util.ArrayList;
import java.util.List;

import net.minecraftforge.common.config.ConfigCategory;
import net.minecraftforge.common.config.ConfigElement;
import net.minecraftforge.common.config.Property;

import com.trmtgtnh.config.ClientSettingsHeld;

import cpw.mods.fml.client.config.IConfigElement;

/**
 * A heading of Forge's settings screen whose settings a server suggests are shown at the visit's value (1.0.2).
 *
 * <p>
 * Forge's screen draws a setting from its property, which holds the player's own value: the file's, put back after
 * every read while a server holds anything ({@link ClientSettingsHeld}). So a suggested setting the player had
 * changed for the visit showed their own value, and a change back to it was no change at all: their own value could
 * not be had again there. A suggested setting is now drawn at the value in use, and saving it at any other value,
 * their own among them, is the player's choice for the visit, which never reaches the file. Every other setting is
 * Forge's own element, as before.
 */
@SuppressWarnings({ "rawtypes", "unchecked" })
public class HeldConfigElement extends ConfigElement {

    private final ConfigCategory category;

    public HeldConfigElement(ConfigCategory category) {
        super(category);
        this.category = category;
    }

    @Override
    public List<IConfigElement> getChildElements() {
        List<IConfigElement> given = super.getChildElements();
        if (given == null) return null;
        List<IConfigElement> out = new ArrayList<IConfigElement>(given.size());
        String place = category.getQualifiedName();
        for (IConfigElement each : given) {
            if (each.isProperty()) {
                Property property = category.get(each.getName());
                out.add(
                    property != null && ClientSettingsHeld.suggested(place, each.getName())
                        ? new Suggested(place, property)
                        : each);
                continue;
            }
            ConfigCategory child = null;
            for (ConfigCategory inside : category.getChildren()) {
                if (inside.getName()
                    .equals(each.getName())) child = inside;
            }
            out.add(child == null ? each : new HeldConfigElement(child));
        }
        return out;
    }

    /** One suggested setting: drawn at the visit's value, and a save of it the player's choice for the visit. */
    static final class Suggested extends ConfigElement {

        private final String place;

        private final Property property;

        /** What was drawn, as a server's rule writes it: a list's items joined by a comma and a space. */
        private final String shown;

        Suggested(String place, Property property) {
            super(property);
            this.place = place;
            this.property = property;
            this.shown = ClientSettingsHeld.shown(place, property.getName(), written(property));
        }

        @Override
        public Object get() {
            return isList() ? super.get() : shown;
        }

        @Override
        public Object[] getList() {
            if (!isList()) return super.getList();
            List<String> items = new ArrayList<String>();
            for (String part : shown.split(",")) {
                String item = part.trim();
                if (!item.isEmpty()) items.add(item);
            }
            return items.toArray(new String[items.size()]);
        }

        @Override
        public void set(Object value) {
            if (!ClientSettingsHeld.screenSaved(place, property.getName(), shown, String.valueOf(value))) {
                super.set(value);
            }
        }

        @Override
        public void set(Object[] values) {
            StringBuilder joined = new StringBuilder();
            for (Object value : values) {
                if (joined.length() > 0) joined.append(", ");
                joined.append(value);
            }
            if (!ClientSettingsHeld.screenSaved(place, property.getName(), shown, joined.toString())) {
                super.set(values);
            }
        }

        private static String written(Property property) {
            if (!property.isList()) return property.getString();
            StringBuilder out = new StringBuilder();
            for (String item : property.getStringList()) {
                if (out.length() > 0) out.append(", ");
                out.append(item);
            }
            return out.toString();
        }
    }
}
