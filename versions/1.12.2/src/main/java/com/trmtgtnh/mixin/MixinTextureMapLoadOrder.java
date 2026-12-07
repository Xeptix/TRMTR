package com.trmtgtnh.mixin;

import java.util.Map;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.TextureMap;
import net.minecraft.client.resources.IResourceManager;

import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import com.trmtgtnh.client.texture.WearTextures;

/**
 * Tells the sprite pass the order the block atlas is about to load its sprites in, so it can compose wear pictures
 * ahead of the loads that will ask for them (WearGeneration.Ahead), which the other edition has no need of: there
 * every picture is composed in one place after loading, here each is asked for by its own sprite's load.
 *
 * <p>
 * <strong>A mixin of its own, above the overwrites</strong> (1.0.2; found in 0.9.229's E2E). StellarCore
 * 1.6.0, with its client option {@code ParallelTextureLoad} on (off by default), overwrites
 * {@code TextureMap.loadTextureAtlas} at Mixin's default priority with a parallel load. Mixin lets an injection at a
 * call into a method another mixin overwrote only when the overwrite's priority is below the injecting mixin's, and
 * {@code require = 0} does not spare it: in {@code MixinTextureMap}, at the default, this stopped the game for a player
 * who turned the option on ("cannot inject into ... loadTextureAtlas ... merged by ... with priority 1000"), as
 * Alfheim's light overwrites once did. Above them ({@link OculusGate#ABOVE_OVERWRITES}) the overwrite is entered, holds
 * no such call, and this is quietly skipped: the pass then guesses at the order and says so, as beside any rewritten
 * loop, which under a parallel load is the honest answer, since the parallel load keeps no order for the pass to follow.
 * The stitch count stays in {@code MixinTextureMap} at the default, so it is not ordered after VintageFix's redirect of
 * {@code finishLoading}'s {@code doStitch}. {@code TextureMapBesideStellarCoreTest} applies both beside the overwrite.
 *
 * <p>
 * At the call that makes the copy the loading loop walks, {@code Maps.newHashMap(this.mapRegisteredSprites)}, and not
 * merely at the head of the method, so the map is read as that copy is made of it. The pass makes its own copy the
 * same way, which walks in the same order. The block atlas only; a mod's own texture map is not this mod's business.
 */
@Mixin(value = TextureMap.class, priority = OculusGate.ABOVE_OVERWRITES)
public class MixinTextureMapLoadOrder {

    @Shadow
    @Final
    private Map<String, TextureAtlasSprite> mapRegisteredSprites;

    @Inject(
        require = 0,
        method = "loadTextureAtlas",
        at = @At(
            value = "INVOKE",
            target = "Lcom/google/common/collect/Maps;newHashMap(Ljava/util/Map;)Ljava/util/HashMap;",
            remap = false))
    private void trmt$noteLoadOrder(IResourceManager manager, CallbackInfo callback) {
        if ((Object) this != Minecraft.getMinecraft()
            .getTextureMapBlocks()) return;
        WearTextures.noteLoadOrder(mapRegisteredSprites);
    }
}
