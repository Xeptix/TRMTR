package com.trmtgtnh.client;

import java.util.List;

import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.GuiErrorScreen;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.apiload.ApiLoad;

import cpw.mods.fml.client.CustomModLoadingErrorDisplayException;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;

/**
 * The screen an older trmtr-api jar beside TRMTR stops the game on ("Both stop the game"), raised from pre-init.
 * Forge 1.7.10 passes this exception from pre-init through to a mod's own error screen, which draws nothing but what
 * this draws, so the player reads TRMTR's two sentences - which jar, and to delete it - and nothing else. Forge's own
 * refusal of an old version, its missing-mods screen, comes only from its own dependency check, never names the file,
 * and sees only a jar that registers itself as a mod. The log keeps the refusal's line.
 */
@SideOnly(Side.CLIENT)
public final class OlderApiScreen extends CustomModLoadingErrorDisplayException {

    private static final long serialVersionUID = 1L;

    private final String why;
    private final String fix;

    public OlderApiScreen(ApiLoad.Stop stop) {
        super(stop.whole(), null);
        this.why = stop.why;
        this.fix = stop.fix;
    }

    @Override
    public void initGui(GuiErrorScreen screen, FontRenderer font) {}

    @Override
    public void drawScreen(GuiErrorScreen screen, FontRenderer font, int mouseX, int mouseY, float partialTicks) {
        int middle = screen.width / 2;
        int wide = Math.max(100, Math.min(screen.width - 40, 420));
        int y = Math.max(10, screen.height / 4 - 20);
        screen.drawCenteredString(font, Trmt.NAME + " cannot start", middle, y, 0xFF5555);
        y += font.FONT_HEIGHT * 2 + 4;
        for (String sentence : new String[] { why, fix }) {
            for (Object line : (List<?>) font.listFormattedStringToWidth(sentence, wide)) {
                screen.drawCenteredString(font, String.valueOf(line), middle, y, 0xFFFFFF);
                y += font.FONT_HEIGHT + 2;
            }
            y += font.FONT_HEIGHT;
        }
    }
}
