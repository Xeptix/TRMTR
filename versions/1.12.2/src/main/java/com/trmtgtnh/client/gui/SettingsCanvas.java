package com.trmtgtnh.client.gui;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

import net.minecraft.block.Block;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.BufferBuilder;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.Tessellator;
import net.minecraft.client.renderer.vertex.DefaultVertexFormats;
import net.minecraft.client.resources.I18n;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import org.lwjgl.opengl.GL11;

import com.trmtgtnh.client.settings.Canvas;
import com.trmtgtnh.client.settings.ColorMath;
import com.trmtgtnh.client.settings.HoverText;
import com.trmtgtnh.client.settings.Slider;

/**
 * This edition's {@link Canvas}: how the shared settings widgets reach a 1.12.2 screen (spec Part 3.1), as the 1.7.10
 * edition's reaches its own.
 *
 * <p>
 * A fill is {@code Gui.drawRect}; a gradient a {@code BufferBuilder} quad in {@code POSITION_COLOR} with a color at
 * each corner, smooth shading on and texture off, as {@code drawGradientRect} draws inside ({@code drawGradientRect}
 * is vertical only); text the game's own font with its shadow, scaled through the matrix; a clip the scissor test in
 * window pixels, flipped, kept as a stack that intersects as it grows; the icons and the wordmark from the atlases this
 * jar ships; and a picture an item drawn the way the list page draws one, with the whole GL state put back after it.
 * <strong>Drawn with the alpha test on</strong>: every color the shared code hands over is opaque but the hover's, so
 * nothing it draws is thrown away.
 */
final class SettingsCanvas implements Canvas {

    /** The tamper, the "All surfaces" sub-tab's picture. */
    static final String TAMPER = "tamper";

    private final Minecraft mc;

    private final FontRenderer font;

    private final int screenWidth;

    private final int screenHeight;

    private final Deque<int[]> clips = new ArrayDeque<int[]>();

    /** The hover to draw at the end of the frame, placed by {@link HoverText}. */
    private List<String> hoverLines;

    private int hoverX;

    private int hoverY;

    SettingsCanvas(Minecraft mc, int screenWidth, int screenHeight) {
        this.mc = mc;
        this.font = mc.fontRenderer;
        this.screenWidth = screenWidth;
        this.screenHeight = screenHeight;
    }

    @Override
    public void fill(int x0, int y0, int x1, int y1, int argb) {
        if (x1 <= x0 || y1 <= y0) return;
        Gui.drawRect(x0, y0, x1, y1, argb);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    @Override
    public void panel(int x0, int y0, int x1, int y1) {
        WornPathArt.dirt(x0, y0, x1, y1, true);
    }

    /** The screen's own dark dirt, behind the panel. */
    void background(int x0, int y0, int x1, int y1) {
        WornPathArt.dirt(x0, y0, x1, y1, false);
    }

    @Override
    public void gradient(int x0, int y0, int x1, int y1, int topLeft, int topRight, int bottomLeft, int bottomRight) {
        if (x1 <= x0 || y1 <= y0) return;
        GlStateManager.disableTexture2D();
        GlStateManager.enableBlend();
        GlStateManager.tryBlendFuncSeparate(
            GlStateManager.SourceFactor.SRC_ALPHA,
            GlStateManager.DestFactor.ONE_MINUS_SRC_ALPHA,
            GlStateManager.SourceFactor.ONE,
            GlStateManager.DestFactor.ZERO);
        GlStateManager.shadeModel(GL11.GL_SMOOTH);
        Tessellator tessellator = Tessellator.getInstance();
        BufferBuilder buffer = tessellator.getBuffer();
        buffer.begin(GL11.GL_QUADS, DefaultVertexFormats.POSITION_COLOR);
        if (topLeft == topRight && bottomLeft == bottomRight) {
            column(buffer, x0, y0, x1, y1, topLeft, bottomLeft);
        } else {
            // A column a pixel wide, each from its own top color to its own bottom one, mixed across as the corners
            // give. One quad of four colors is laid as two triangles split corner to corner, each blending its own
            // three corners alone, which drew the color picker's square as a diagonal blend (1.0.3, R2-1).
            int width = x1 - x0;
            for (int column = 0; column < width; column++) {
                float across = width == 1 ? 0F : column / (float) (width - 1);
                column(
                    buffer,
                    x0 + column,
                    y0,
                    x0 + column + 1,
                    y1,
                    mixArgb(topLeft, topRight, across),
                    mixArgb(bottomLeft, bottomRight, across));
            }
        }
        tessellator.draw();
        GlStateManager.shadeModel(GL11.GL_FLAT);
        GlStateManager.disableBlend();
        GlStateManager.enableTexture2D();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    /** One upright quad from its top color to its bottom one; the same across, so how it is split cannot show. */
    private static void column(BufferBuilder buffer, int x0, int y0, int x1, int y1, int top, int bottom) {
        corner(buffer, x0, y1, bottom);
        corner(buffer, x1, y1, bottom);
        corner(buffer, x1, y0, top);
        corner(buffer, x0, y0, top);
    }

    /** Two ARGB colors mixed with their alpha: the shared {@code ColorMath.mix} for the color, the same for the alpha. */
    static int mixArgb(int from, int to, float amount) {
        float clamped = Math.max(0F, Math.min(1F, amount));
        int alphaFrom = from >>> 24;
        int alphaTo = to >>> 24;
        int alpha = Math.round(alphaFrom + (alphaTo - alphaFrom) * clamped);
        return alpha << 24 | ColorMath.mix(from & 0xFFFFFF, to & 0xFFFFFF, clamped) & 0xFFFFFF;
    }

    /** One corner of a gradient, in its own color. */
    private static void corner(BufferBuilder buffer, int x, int y, int argb) {
        buffer.pos(x, y, 0D)
            .color((argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF)
            .endVertex();
    }

    @Override
    public void text(String text, int x, int y, int argb, boolean shadow) {
        font.drawString(text, x, y, argb, shadow);
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    @Override
    public void text(String text, int x, int y, int argb, float scale) {
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, 0F);
        GlStateManager.scale(scale, scale, 1F);
        font.drawString(text, 0F, 0F, argb, true);
        GlStateManager.popMatrix();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    @Override
    public int width(String text) {
        return font.getStringWidth(text);
    }

    @Override
    public int lineHeight() {
        return font.FONT_HEIGHT;
    }

    @Override
    public String trim(String text, int width) {
        if (text == null) return "";
        if (font.getStringWidth(text) <= width) return text;
        return font.trimStringToWidth(text, Math.max(0, width - font.getStringWidth("..."))) + "...";
    }

    @Override
    public void pushClip(int x0, int y0, int x1, int y1) {
        int[] clip = { x0, y0, x1, y1 };
        int[] outer = clips.peek();
        if (outer != null) {
            clip = new int[] { Math.max(x0, outer[0]), Math.max(y0, outer[1]), Math.min(x1, outer[2]),
                Math.min(y1, outer[3]) };
        }
        clips.push(clip);
        scissor(clip);
    }

    @Override
    public void popClip() {
        clips.pop();
        int[] outer = clips.peek();
        if (outer == null) GL11.glDisable(GL11.GL_SCISSOR_TEST);
        else scissor(outer);
    }

    /** The scissor test over a box of GUI pixels: window pixels, counted from the bottom. */
    private void scissor(int[] clip) {
        int factor = new ScaledResolution(mc).getScaleFactor();
        int w = Math.max(0, clip[2] - clip[0]);
        int h = Math.max(0, clip[3] - clip[1]);
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(clip[0] * factor, (screenHeight - clip[3]) * factor, w * factor, h * factor);
    }

    @Override
    public void icon(String name, int x, int y) {
        WornPathArt.settingsIcon(Canvas.iconCell(name), x, y);
    }

    /**
     * A picture: the slider's worn bar and its handle, the tamper, a block or an item drawn as the game draws one in
     * an inventory, at 16 by 16 or scaled. Anything else draws nothing.
     */
    @Override
    public void picture(Object ref, int x, int y) {
        if (ref instanceof Canvas.Scaled) {
            Canvas.Scaled scaled = (Canvas.Scaled) ref;
            float by = scaled.size / 16F;
            GlStateManager.pushMatrix();
            GlStateManager.translate(x, y, 0F);
            GlStateManager.scale(by, by, 1F);
            picture(scaled.ref, 0, 0);
            GlStateManager.popMatrix();
            return;
        }
        if (ref instanceof Slider.Piece) {
            Slider.Piece piece = (Slider.Piece) ref;
            if (Slider.Piece.BAR.equals(piece.name)) {
                WornPathArt.wornBar(x, y, piece.width, piece.height, piece.fraction, piece.stages);
            } else {
                // The game's own slider handle, as a button's face: light above, dark below.
                fill(x, y, x + piece.width, y + piece.height, 0xFF000000);
                fill(x + 1, y + 1, x + piece.width - 1, y + piece.height - 1, 0xFFA0A0A0);
                fill(x + 1, y + piece.height - 2, x + piece.width - 1, y + piece.height - 1, 0xFF555555);
            }
            return;
        }
        if (ref instanceof com.trmtgtnh.surface.SurfaceFamily) {
            // A family, as its sub-tab (spec M1.2), its Advanced fold row (M16.2) and its chip draw it: its own
            // block, the pack's first block of it, or its stand-in, never nothing (0.9.229, WearIcons.familyPicture).
            Object shown = WearIcons.familyPicture((com.trmtgtnh.surface.SurfaceFamily) ref);
            if (shown != null) picture(shown, x, y);
            return;
        }
        if (ref instanceof ChooserPictures.Picture) {
            // A chooser value's picture (spec M23.2): a wear look, a cost curve, a preset's depth or steps.
            ((ChooserPictures.Picture) ref).draw(x, y);
            GL11.glColor4f(1F, 1F, 1F, 1F);
            return;
        }
        if (TAMPER.equals(ref)) {
            WornPathArt.tamper(x, y);
            return;
        }
        if (SettingsPictures.draws(ref)) {
            // A list's picture: a block, its texture, an item, a fluid, a sprite, a mob (spec M3), within the frame's
            // budget of first tries (Part 6).
            SettingsPictures.draw(ref, x, y);
            return;
        }
        ItemStack stack = null;
        if (ref instanceof ItemStack) stack = (ItemStack) ref;
        else if (ref instanceof Block && Item.getItemFromBlock((Block) ref) != net.minecraft.init.Items.AIR) {
            stack = new ItemStack((Block) ref);
        } else if (ref instanceof Item) stack = new ItemStack((Item) ref);
        if (stack == null || stack.isEmpty()) return;
        String key = String.valueOf(Item.REGISTRY.getNameForObject(stack.getItem())) + ":" + stack.getItemDamage();
        if (BlockIconArrayEntry.broken(key)) return;
        BlockIconArrayEntry.drawIcon(key, stack, x, y);
        // The game's item lighting is left on by the item; the screen's own drawing wants it off.
        net.minecraft.client.renderer.RenderHelper.disableStandardItemLighting();
        GlStateManager.disableLighting();
        GlStateManager.color(1F, 1F, 1F, 1F);
    }

    @Override
    public void hover(List<String> lines, int x, int y) {
        hoverLines = new ArrayList<String>(lines);
        hoverX = x;
        hoverY = y;
    }

    /**
     * What is drawn after this lies over every picture drawn before it (0.9.228): 1.12.2 draws an item 100 deep, with
     * the depth test on, and the screen's flat fills at nought, so a dropdown or a hover drawn over the sub-tabs'
     * blocks came out under them - the blocks stood on the open dropdown in {@code settings-dropdown}. 1.7.10 draws
     * its items with nothing left in the depth buffer to win, so its dropdown covers them; clearing the depth here
     * gives this edition the same order.
     */
    void overPictures() {
        GlStateManager.clear(GL11.GL_DEPTH_BUFFER_BIT);
    }

    /** The hover asked for this frame, drawn last, over everything. */
    void drawHover() {
        if (hoverLines == null || hoverLines.isEmpty()) return;
        overPictures();
        HoverText.Box box = HoverText.box(this, hoverLines, hoverX, hoverY, screenWidth, screenHeight);
        HoverText.draw(this, box);
        hoverLines = null;
    }

    @Override
    public String words(String key, Object... args) {
        return I18n.format(key, args);
    }
}
