package com.trmtgtnh.forge.mixin;

import java.util.Map;

import net.minecraft.client.gui.render.GuiRenderer;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.trmtgtnh.client.gui.PicturePool;

/**
 * Each picture-in-picture in a frame drawn by a renderer of its own on Forge, so every mob row shows its own mob (1.0.3).
 *
 * <p>
 * Forge's GuiRenderer is the game's: one renderer for each kind of picture, looked up by the picture's class in
 * {@code preparePictureInPictureState}, so every mob in a frame was drawn into the one texture and the last was
 * blitted in every row - on 26.x Forge the mobs list drew the last row's mob in every row (the final pass's
 * screens-settings-list and screens-settings-picker-mob photographs). NeoForge pools its renderers in its own
 * GuiRenderer and Fabric's rows were right. So here that lookup asks {@link PicturePool}, which lends a kind's first
 * picture the game's renderer and each one after a renderer of its own; the pool starts again with each frame's
 * pictures and lets its renderers go when the GuiRenderer closes. Read from Forge 64's patched jar: the lookup is
 * the method's one {@code Map.get}.
 */
@Mixin(GuiRenderer.class)
public abstract class MixinPicturesEachTheirOwn {

    @Inject(method = "preparePictureInPicture", at = @At("HEAD"))
    private void trmt$aFrameStartsAgain(CallbackInfo callback) {
        PicturePool.newFrame();
    }

    @Redirect(method = "preparePictureInPictureState", at = @At(value = "INVOKE", target = "Ljava/util/Map;get(Ljava/lang/Object;)Ljava/lang/Object;"))
    private Object trmt$aRendererOfItsOwn(Map<?, ?> renderers, Object kind) {
        return PicturePool.rendererFor(renderers.get(kind), kind);
    }

    @Inject(method = "close", at = @At("TAIL"))
    private void trmt$letThemGo(CallbackInfo callback) {
        PicturePool.close();
    }
}
