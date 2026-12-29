package com.trmtgtnh.client.gui;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.render.pip.GuiEntityRenderer;
import net.minecraft.client.gui.render.pip.PictureInPictureRenderer;
import net.minecraft.client.renderer.state.gui.pip.GuiEntityRenderState;

/**
 * A picture-in-picture renderer for each picture drawn in a frame, where the game keeps one for each kind of picture
 * (1.0.3).
 *
 * <p>
 * From 1.21.6 a mob in a screen is a picture-in-picture: drawn into a texture of its renderer's own when the frame is
 * put together, and that texture blitted where the picture stands, later in the same frame. The game keeps one renderer
 * for each kind of picture ({@code GuiRenderer.pictureInPictureRenderers}, by class), so twenty mobs in one frame were
 * drawn one after another into one texture and the last of them was blitted twenty times: on 26.x Forge every row of
 * the mobs list drew the last row's mob (the final pass's screens-settings-list and screens-settings-picker-mob
 * photographs). NeoForge pools its renderers for each kind in its own GuiRenderer, and Fabric's rows were right too;
 * Forge's GuiRenderer is the game's own, so its mixin, {@code MixinPicturesEachTheirOwn}, asks this for each picture's
 * renderer instead.
 *
 * <p>
 * A kind's first picture in a frame is drawn by the game's own renderer, as it always was; each one after it by a
 * renderer of its own, made the first time a frame needs that many and lent again in every frame after. Only a mob's
 * kind is given more: the others are drawn one at a time by everything this mod shows, and keep the game's.
 */
public final class PicturePool {

    /** The renderers made beside the game's own, by the kind of picture they draw. */
    private static final Lender<PictureInPictureRenderer<?>> LENDER = new Lender<PictureInPictureRenderer<?>>(
        PicturePool::make);

    private PicturePool() {}

    /** A frame's pictures are about to be drawn: every renderer is free again. */
    public static void newFrame() {
        LENDER.newFrame();
    }

    /**
     * The renderer to draw one picture with: the game's own for the first of its kind in this frame, else one of its
     * own. Typed as the map the game asks hands them over, so a loader's mixin passes them straight through.
     *
     * @param stock what the game would have drawn it with, or null where it has none for that kind
     * @param kind  the picture's class, the key the game looked it up by
     */
    public static Object rendererFor(Object stock, Object kind) {
        if (!(stock instanceof PictureInPictureRenderer) || !(kind instanceof Class)) return stock;
        return LENDER.lend((Class<?>) kind, (PictureInPictureRenderer<?>) stock);
    }

    /** The GuiRenderer that lent them is closing: their textures go with it. */
    public static void close() {
        for (PictureInPictureRenderer<?> made : LENDER.forget()) {
            made.close();
        }
    }

    /**
     * A renderer of its own for a picture of this kind, or null where a kind keeps the game's. Drawn into the buffers
     * the game's own is given at 26.1.2 (GameRenderer's constructor hands every picture renderer
     * {@code renderBuffers.bufferSource()}).
     */
    private static PictureInPictureRenderer<?> make(Class<?> kind) {
        if (kind == GuiEntityRenderState.class) {
            Minecraft game = Minecraft.getInstance();
            return new GuiEntityRenderer(game.renderBuffers()
                .bufferSource(), game.getEntityRenderDispatcher());
        }
        return null;
    }

    /**
     * Plain, so a test can hold it: lends a kind's first picture in a frame the game's own renderer and each one after
     * it one of its own, the same ones in the same order every frame.
     *
     * @param <R> the renderer
     */
    static final class Lender<R> {

        private final Function<Class<?>, R> make;

        private final Map<Class<?>, List<R>> made = new HashMap<Class<?>, List<R>>();

        private final Map<Class<?>, Integer> lent = new HashMap<Class<?>, Integer>();

        Lender(Function<Class<?>, R> make) {
            this.make = make;
        }

        void newFrame() {
            lent.clear();
        }

        R lend(Class<?> kind, R stock) {
            Integer before = lent.get(kind);
            int already = before == null ? 0 : before.intValue();
            lent.put(kind, Integer.valueOf(already + 1));
            if (already == 0) return stock;
            List<R> own = made.get(kind);
            if (own == null) {
                own = new ArrayList<R>();
                made.put(kind, own);
            }
            while (own.size() < already) {
                R one = make.apply(kind);
                if (one == null) return stock;
                own.add(one);
            }
            return own.get(already - 1);
        }

        /** Every renderer made, handed back and let go. */
        List<R> forget() {
            List<R> all = new ArrayList<R>();
            for (List<R> own : made.values()) {
                all.addAll(own);
            }
            made.clear();
            lent.clear();
            return all;
        }
    }
}
