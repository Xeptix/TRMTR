package com.trmtgtnh.client.render;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.GlStateManager;
import net.minecraft.client.renderer.OpenGlHelper;
import net.minecraft.client.renderer.entity.layers.LayerRenderer;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import com.trmtgtnh.entity.EntityGolemOfWays;
import com.trmtgtnh.entity.GolemUpgrade;

/**
 * Draws a golem's eyes lit, whatever the light where it is standing.
 *
 * <p>
 * The spider's trick, which is what both versions offer: the whole model again, in a texture that is
 * black everywhere except the few places the golem glows, with the lightmap and the shading off and
 * the blend set to add. Black adds nothing, so everything but those places is invisible
 * and costs one more pass of twenty-one boxes.
 *
 * <p>
 * Every golem gets it and not only the fitted ones, because the thing worth seeing at night is that
 * the figure standing in your road is a golem rather than a monster. An unfitted one carries a dull
 * ember and a fitted one carries its own color, which is the same fact the skin says in daylight.
 *
 * <p>
 * <strong>Where this is simpler than the other edition.</strong> There the extra pass is a method on
 * the renderer, {@code shouldRenderPass}, and it needs a second copy of the model to draw with,
 * because the base class poses the pass model separately from the main one. Here a layer is handed
 * the model the main pass has already posed, so there is one model and the pose is the same by
 * construction rather than by both halves being given the same numbers.
 *
 * <p>
 * The fog is simpler too, and that is the larger saving. Fixed-function fog is applied to a fragment
 * <em>before</em> the blend stage, so a texel that is black in the texture does not reach the blender
 * black - it reaches it as the fog color, scaled by distance, which under an additive blend turns
 * the golem into a brighter blob instead of a dark shape with two lit points. The other edition
 * discovered that and had to read the fog color back with {@code glGetFloat} and hand a black one
 * to {@code glFog} itself, which cost a version to get right: the read wants sixteen floats and the
 * write wants exactly four, and sixteen into four is an overflow thrown inside a catch-all, logged,
 * and otherwise invisible except that the golem silently stopped holding its tool. 1.12.2 has
 * {@code setupFogColor}, which vanilla's own spider uses for exactly this, so none of that apparatus
 * is needed here.
 */
@SideOnly(Side.CLIENT)
public class LayerGolemGlow implements LayerRenderer<EntityGolemOfWays> {

    private final RenderGolemOfWays renderer;

    public LayerGolemGlow(RenderGolemOfWays renderer) {
        this.renderer = renderer;
    }

    @Override
    public void doRenderLayer(EntityGolemOfWays golem, float limbSwing, float limbSwingAmount, float partialTicks,
        float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        GolemUpgrade fitted = golem.fittedUpgrade();
        renderer.bindTexture(GolemSkins.glowFor(golem, fitted));

        GlStateManager.enableBlend();
        GlStateManager.disableAlpha();
        GlStateManager.blendFunc(GlStateManager.SourceFactor.ONE, GlStateManager.DestFactor.ONE);
        GlStateManager.depthMask(!golem.isInvisible());
        // Unshaded, as a later edition's eyes render type draws it (1.0.3): with the entity's diffuse
        // lighting left on, each face's shading dimmed the glow too, and the eyes read as a dull orange
        // beside 1.16.5's lit yellow. Turned back on below.
        GlStateManager.disableLighting();
        // No lightmap at all, as the eyes render type of 1.16.5 and later draws it (1.0.3). This pass
        // used to pin the lightmap at the spider's own numbers, 61680 and 0, but the first lands past
        // the lightmap's edge, and the lightmap is clamped with linear filtering, so every sample was
        // half its brightest texel and half the black border: the glow arrived at half strength.
        // Turned back on below.
        Minecraft.getMinecraft().entityRenderer.disableLightmap();
        GlStateManager.color(1F, 1F, 1F, 1F);

        Minecraft.getMinecraft().entityRenderer.setupFogColor(true);
        renderer.getMainModel()
            .render(golem, limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale);
        Minecraft.getMinecraft().entityRenderer.setupFogColor(false);

        // Everything this pass changed, put back. The layer after it hangs a tamper in the golem's
        // fist, and a tamper drawn with the lightmap still off is a tool lit like daylight in a dark
        // room - which is a bug that only appears once something else on the same entity glows.
        Minecraft.getMinecraft().entityRenderer.enableLightmap();
        int here = golem.getBrightnessForRender();
        OpenGlHelper.setLightmapTextureCoords(OpenGlHelper.lightmapTexUnit, here % 65536, here / 65536);
        GlStateManager.disableBlend();
        GlStateManager.enableAlpha();
        GlStateManager.enableLighting();
    }

    @Override
    public boolean shouldCombineTextures() {
        return false;
    }
}
