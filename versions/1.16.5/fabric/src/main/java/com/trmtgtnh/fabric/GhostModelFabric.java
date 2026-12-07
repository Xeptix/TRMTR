package com.trmtgtnh.fabric;

import java.util.List;
import java.util.Random;
import java.util.function.Supplier;

import net.fabricmc.fabric.api.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.renderer.v1.model.FabricBakedModel;
import net.fabricmc.fabric.api.renderer.v1.render.RenderContext;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.block.model.ItemOverrides;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;

import com.trmtgtnh.Client;
import com.trmtgtnh.block.BlockGhost;
import com.trmtgtnh.client.model.GhostQuads;
import com.trmtgtnh.client.render.OptiFineMaterial;
import com.trmtgtnh.erosion.Rotations;

/**
 * The ghost's model under Fabric, which is handed the position and so needs nothing else.
 *
 * <p>
 * <strong>This is the cheap side of the fork, and it is worth saying how cheap.</strong> Fabric's
 * renderer hands a model the {@code BlockPos} it is drawing, so everything the picture depends on
 * can simply be looked up here, at the moment it is wanted. Both older editions have to smuggle six
 * numbers through the blockstate to get them this far - Forge's unlisted properties on 1.12.2, a
 * render hook on 1.7.10 - and the Forge half of this edition has to go further still, because it
 * gets no position at all.
 *
 * <p>
 * {@code isVanillaAdapter} says false, which is what makes the renderer call
 * {@link #emitBlockQuads} rather than {@link #getQuads}. The quads themselves are built by
 * {@link GhostQuads}, shared with the other loader, and handed to the emitter in their packed form -
 * {@code fromVanilla} is exactly the door for that.
 */
public class GhostModelFabric implements BakedModel, FabricBakedModel {

    private final BakedModel fallback;

    public GhostModelFabric(BakedModel fallback) {
        this.fallback = fallback;
    }

    @Override
    public boolean isVanillaAdapter() {
        return false;
    }

    @Override
    public void emitBlockQuads(BlockAndTintGetter level, BlockState state, BlockPos pos, Supplier<Random> random,
        RenderContext context) {
        short record = Client.ghostRecordAt(level, pos.getX(), pos.getY(), pos.getZ());
        int origin = Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        int outline = BlockGhost.outlineAt(level, pos, origin);
        // Salted by depth, as the top face is, so a rut does not replay its first run's turns at
        // every pixel it sinks.
        int rotation = com.trmtgtnh.client.model.GhostQuads.rotationAt(level, pos, record, origin);
        int fringeTurn = Rotations.forPosition(pos.getX(), pos.getZ());
        boolean snowed = BlockGhost.snowedAt(level, pos);

        // Asked once without a side and once per side, which is how both older editions are asked and
        // what decides whether a face can be culled away. See emit.
        java.util.List<net.minecraft.world.phys.AABB> stairs = BlockGhost.stairBoxesAt(level, pos, origin);
        // The pass this square belongs in, carried on every quad it emits. See materialFor.
        net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial material = materialFor(origin);
        // Under Canvas, the material the block this square claims to be is given, in that same pass -
        // the shader-material claim the other renderers take from a seat. See FrexMaterial.
        if (FrexMaterial.active()) {
            net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial claimed = FrexMaterial
                .of(GhostQuads.claimOf(record, origin, rotation), com.trmtgtnh.client.GhostLayers.of(origin));
            if (claimed != null) material = claimed;
        }
        // Under OptiFabric, OptiFine never pushes a shader entry for a model drawn this way - Indigo hands it here
        // from OptiFine's chunk rebuild before OptiFine's own push - so the block this square claims to be goes on
        // the stack of the very buffer its quads land in, and comes off after. Nowhere else is there a buffer to
        // push onto, or anything to push it for. See OptiFabricEntry.
        com.mojang.blaze3d.vertex.VertexConsumer optifine = OptiFineMaterial.pushes()
            ? OptiFabricEntry.bufferOf(context, com.trmtgtnh.client.GhostLayers.of(origin))
            : null;
        if (optifine != null) OptiFineMaterial.pushClaim(GhostQuads.claimOf(record, origin, rotation), optifine);
        boolean stair = stairs != null && !stairs.isEmpty();
        net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial hooked = flat(material, origin);
        // A worn stair is lit as the game lights the real stair (1.0.0): its quads go to the renderer as a vanilla model's
        // ({@code fallbackConsumer}, fabric-renderer-indigo 0.4.5, read from its jar), which is the only way this renderer API has to
        // say "shade these as vanilla shades": Indigo lights them with isVanilla set, by vanilla's own corner sampling
        // (calcFastVanilla in its default HYBRID mode), and Indium alike, as the real stair beneath. 0.9.228 drew a worn
        // stair flat after the enhanced shading every FRAPI quad otherwise takes darkened its riser; flat, it drew with no
        // shading at all, where the stairlight part photographs the same stairs unworn with the game's own. The glow
        // overlays go with the picture, so they are shaded as it is. Not under Canvas, whose claimed material would be
        // lost (its own smooth lighting draws the material below), nor under OptiFabric, whose vertex stride the
        // vanilla encoder does not read (see BY_ATTRIBUTE), nor for a square a plugin draws, which is drawn flat.
        try {
            if (stair && material != null && !FrexMaterial.active() && !BY_ATTRIBUTE && !GhostQuads.drawnByHook(level, pos)) {
                java.util.List<BakedQuad> quads = new java.util.ArrayList<BakedQuad>(
                    GhostQuads.build(level, pos, record, origin, outline, rotation, fringeTurn, snowed, null, stairs));
                quads.addAll(GhostQuads.glow(record, origin, outline, rotation, fringeTurn, snowed, null, stairs));
                context.fallbackConsumer().accept(new VanillaStair(fallback, quads));
                return;
            }
            // Through the level-aware build, where trmtr-api's render hook is asked for a ghost over a block a plugin
            // draws. The six faces first and the faces with no side last, the order vanilla's renderer asks a
            // model in, which is what lets the hook's one drawing serve all seven asks and be forgotten after them.
            for (Direction side : Direction.values()) {
                emit(
                    context,
                    GhostQuads.build(level, pos, record, origin, outline, rotation, fringeTurn, snowed, side, stairs),
                    side,
                    material,
                    hooked);
                emitGlow(context, GhostQuads.glow(record, origin, outline, rotation, fringeTurn, snowed, side, stairs), side);
            }
            emit(
                context,
                GhostQuads.build(level, pos, record, origin, outline, rotation, fringeTurn, snowed, null, stairs),
                null,
                material,
                hooked);
            emitGlow(context, GhostQuads.glow(record, origin, outline, rotation, fringeTurn, snowed, null, stairs), null);
        } finally {
            if (optifine != null) OptiFineMaterial.popClaim(optifine);
        }
    }

    /**
     * A worn stair's quads as a vanilla model hands them over (1.0.0): every quad under no side, as the stair's boxes
     * are never culled, with smooth lighting on as the real stair's model has it, and everything else the ghost's own
     * model. Handed to the renderer's vanilla-model door for one square, so the renderer shades them as it shades the
     * real stair; drawn in the ghost's registered pass, as a vanilla model's quads are.
     */
    private static final class VanillaStair implements BakedModel {

        private final BakedModel ghost;

        private final List<BakedQuad> quads;

        VanillaStair(BakedModel ghost, List<BakedQuad> quads) {
            this.ghost = ghost;
            this.quads = quads;
        }

        @Override
        public List<BakedQuad> getQuads(BlockState state, Direction side, Random random) {
            return side == null ? quads : java.util.Collections.<BakedQuad>emptyList();
        }

        @Override
        public boolean useAmbientOcclusion() {
            return true;
        }

        @Override
        public boolean isGui3d() {
            return ghost.isGui3d();
        }

        @Override
        public boolean usesBlockLight() {
            return ghost.usesBlockLight();
        }

        @Override
        public boolean isCustomRenderer() {
            return false;
        }

        @Override
        public TextureAtlasSprite getParticleIcon() {
            return ghost.getParticleIcon();
        }

        @Override
        public net.minecraft.client.renderer.block.model.ItemTransforms getTransforms() {
            return ghost.getTransforms();
        }

        @Override
        public ItemOverrides getOverrides() {
            return ghost.getOverrides();
        }
    }

    /**
     * The material a square's quads carry, which is how this loader chooses a pass.
     *
     * <p>
     * Fabric binds a block to one pass and offers no way to ask which pass is being built, so the
     * Forge side's trick - claim every pass, hand back nothing in the three that are wrong - has
     * nothing here to hook on to. Its rendering API answers a better question instead: a
     * <em>quad</em> may carry its own blend mode, and the block's registered pass is only the
     * fallback for quads that do not. So worn ice emits translucent quads and worn stone solid ones,
     * out of one model, with no second block and no second registration.
     *
     * <p>
     * Null when no renderer is installed, which cannot happen while Fabric API is present - Indigo is
     * part of it - but is checked because a null slipped into {@code material()} would be a crash on
     * every worn square rather than a wrong-looking one.
     */
    private static net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial materialFor(int origin) {
        net.fabricmc.fabric.api.renderer.v1.Renderer renderer = net.fabricmc.fabric.api.renderer.v1.RendererAccess.INSTANCE
            .getRenderer();
        if (renderer == null) return null;
        return renderer.materialFinder()
            .clear()
            .blendMode(0, com.trmtgtnh.client.GhostLayers.of(origin))
            .find();
    }

    /**
     * Hands the glow overlays of a square to the emitter (0.9.228, real glow): cutout, so the pixels that do not glow
     * are clear, and otherwise shaded exactly as the picture under it is, smooth lighting and the face's shade both.
     * Indigo and Indium take the brighter of the light they work out and the light baked into each quad - which
     * {@code fromVanilla} copies in - in their smooth path as in their flat one, so only the light is raised: by day
     * the overlay is the picture's own pixels again and adds nothing, and in the dark it shines. Nothing is emitted
     * where a square has no glow, and where a renderer ignores the baked light the cracks are still the purple the
     * picture already draws them in. A first carry drew it flat, and by day it showed brighter than the face beneath
     * it near walls and in shaded cells. A worn stair's overlays go with its picture as a vanilla model's (1.0.0), so
     * smooth lighting is asked off here for nothing.
     */
    private static void emitGlow(RenderContext context, List<BakedQuad> quads, Direction cull) {
        if (quads.isEmpty()) return;
        net.fabricmc.fabric.api.renderer.v1.Renderer renderer = net.fabricmc.fabric.api.renderer.v1.RendererAccess.INSTANCE
            .getRenderer();
        if (renderer == null) return;
        net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial material = renderer.materialFinder()
            .clear()
            .blendMode(0, net.fabricmc.fabric.api.renderer.v1.material.BlendMode.CUTOUT)
            .find();
        // Through the same emit as the picture's quads, so they are handed over the same way, the OptiFabric switch
        // included; each of these is a hook quad, so it is given the second material, which is this one again.
        emit(context, quads, cull, material, material);
    }

    /**
     * The same pass with smooth lighting off, for a hooked block's quads. This Fabric API's finder has no
     * {@code copyFrom}, so it is the square's pass again. Under Canvas the square's quads carry the claimed block's FREX
     * material, and FREX's own finder can copy one (FREX 4.8.209, inside Canvas 1.0.1511, javap): the claimed material
     * whole, with smooth lighting off, which Canvas's {@code EncoderUtils.applyBlockLighting} reads to light the quads
     * flat (1.0.2, until then the claimed material was left as it was, smooth). A material FREX will not copy is
     * left as it is.
     */
    private static net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial flat(
        net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial material, int origin) {
        if (material == null) return material;
        if (FrexMaterial.active()) {
            net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial copied = FrexMaterial.flat(material);
            return copied != null ? copied : material;
        }
        return net.fabricmc.fabric.api.renderer.v1.RendererAccess.INSTANCE.getRenderer()
            .materialFinder()
            .clear()
            .blendMode(0, com.trmtgtnh.client.GhostLayers.of(origin))
            .disableAo(0, true)
            .find();
    }

    /**
     * Hands packed quads to the emitter, which is what {@code fromVanilla} is for.
     *
     * <p>
     * <strong>The cull face is the argument, not the quad's own direction, and that distinction is
     * load-bearing.</strong> Forge's renderer takes the side a model was asked for as the side to cull
     * against, and a model asked without one gets its quads kept whatever the neighbours are doing.
     * Fabric's emitter has no such call and the face has to be said outright - so a top face that has
     * sunk below the ceiling of its own cell must be emitted with no cull face at all. Reading it off
     * {@code getDirection()} would say UP, and every sunken square in the world would be culled away
     * by the air above it: a road that vanishes as it wears, which is the opposite of the point.
     *
     * <p>
     * The direction is still said, as the nominal face, because that is what the renderer lights the
     * quad by.
     *
     * <h2>One emitter, held</h2>
     *
     * <p>
     * <strong>{@code getEmitter()} clears the quad it hands back.</strong> That is the documented
     * contract - it returns the context's one reusable quad, wiped and ready - and it means asking
     * for it once per property, which reads so naturally, wipes each property as the next is set.
     * This method used to do exactly that: five calls to {@code getEmitter()}, one per line, so the
     * vertices were cleared by the call that set the cull face, the cull face by the call that set
     * the nominal face, and {@code emit()} published an empty quad.
     *
     * <p>
     * Every worn square in the world drew nothing, on this loader, for months. It looked so much
     * like the feature working - a sunken, correctly-shaped, earth-dark hollow - that the rendering
     * spike photographed it and called it a success; what is actually in those pictures is the top
     * of the block underneath and the sides of the neighbours, lit as the inside of a pit. Somebody
     * watching a run said "that is a hole" and was right. See {@code GhostModelForge}, which had a
     * different fault with the same symptom at the same time.
     */
    /**
     * Whether quads go to the emitter one attribute at a time rather than through {@code fromVanilla} - under
     * OptiFabric only.
     *
     * <p>
     * {@code fromVanilla} copies a whole quad at the stride the renderer fixed once, when it first started, from
     * {@code DefaultVertexFormat.BLOCK} - which OptiFine grows while a shader pack is on. Under OptiFabric, Indigo
     * can fix the grown stride and then be handed these eight-int vertices once the pack is turned off, and it
     * copies past their end: the mid-session toggle crashed the game there, with
     * ArrayIndexOutOfBoundsException in {@code MutableQuadViewImpl.fromVanilla}, on a chunk rebuilt after the pack
     * went. One attribute at a time reads no stride at all.
     *
     * <p>
     * <strong>And only there</strong>, because Canvas does not read a quad set that way as it reads one copied in:
     * the first version of this fix set every quad by attribute on every renderer, and Canvas drew the first yard
     * smeared into streaks with a dark block across it. Nothing but OptiFine moves that stride, and on Fabric
     * OptiFine comes only through OptiFabric, which Canvas cannot run beside.
     */
    private static final boolean BY_ATTRIBUTE = net.fabricmc.loader.api.FabricLoader.getInstance()
        .isModLoaded("optifabric");

    private static void emit(RenderContext context, List<BakedQuad> quads, Direction cull,
        net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial material,
        net.fabricmc.fabric.api.renderer.v1.material.RenderMaterial flat) {
        for (BakedQuad quad : quads) {
            // Once, and kept. See above - this is not a tidy-up.
            QuadEmitter emitter = context.getEmitter();
            if (!BY_ATTRIBUTE) {
                emitter.fromVanilla(quad.getVertices(), 0, false);
            } else {
                // See BY_ATTRIBUTE. The normals are left unset, as fromVanilla left them, so the renderer
                // takes the face's own.
                emitVertices(emitter, quad.getVertices());
            }
            emitter.cullFace(cull);
            emitter.nominalFace(quad.getDirection());
            emitter.colorIndex(quad.getTintIndex());
            // Before emit, like everything else here, and after fromVanilla, which does not touch it.
            // A hooked block's quads go without smooth lighting, as 1.7.10's (ApiDraw, "Light"): Indigo and the Sodium family
            // then take the brighter of the cell they read and the light baked into the quad, which fromVanilla copied.
            if (material != null) emitter.material(quad instanceof com.trmtgtnh.client.model.HookQuad ? flat : material);
            emitter.emit();
        }
    }

    /**
     * One quad's four vertices, each attribute set on its own - see {@link #BY_ATTRIBUTE}.
     *
     * <p>
     * <strong>Read at the quad's own stride, not at eight.</strong> OptiFine patches {@code BakedQuad.getVertices}
     * to hand the data back grown to its shader format while a pack is on - the same attributes first in each
     * vertex, more after them - so the length of the array is the only thing that says how far apart the
     * vertices are. Read at eight, under OptiFabric with a pack on, every vertex after the first was taken from
     * the middle of another, and the first yard drew as tiled grass sides with black bands across it. That is
     * also the crash this path exists for, seen from the renderer's side: Indigo copied at a stride fixed while
     * the arrays were grown, and was handed eight-int ones once the pack went off.
     */
    private static void emitVertices(QuadEmitter emitter, int[] packed) {
        int stride = packed.length / 4;
        for (int vertex = 0; vertex < 4; vertex++) {
            int at = vertex * stride;
            emitter.pos(
                vertex,
                Float.intBitsToFloat(packed[at]),
                Float.intBitsToFloat(packed[at + 1]),
                Float.intBitsToFloat(packed[at + 2]));
            emitter.spriteColor(vertex, 0, packed[at + 3]);
            emitter.sprite(vertex, 0, Float.intBitsToFloat(packed[at + 4]), Float.intBitsToFloat(packed[at + 5]));
            emitter.lightmap(vertex, packed[at + 6]);
        }
    }

    @Override
    public void emitItemQuads(ItemStack stack, Supplier<Random> random, RenderContext context) {
        // A ghost has no item form, and nothing should ever ask. See BlockGhost's constructor.
    }

    // ------------------------------------------------------------------
    // The vanilla half, which nothing should reach but everything must answer
    // ------------------------------------------------------------------

    /**
     * The plain block, for a renderer that does not speak the mesh API.
     *
     * <p>
     * {@code isVanillaAdapter} says false, so a renderer that implements FRAPI - Indigo, or Sodium
     * with Indium beside it - calls {@link #emitBlockQuads} and never this. One that does not
     * implement FRAPI has no way to be told which square it is drawing, and there is no position in
     * this signature to read: Sodium on its own is the case that matters, since a player may well
     * install it without Indium.
     *
     * <p>
     * It used to answer with nothing, and nothing is the worst available answer - the ghost has
     * replaced the ground in the client's own copy of the world, so no quads means a hole you can
     * see the sky through rather than a path. That is exactly what Forge's half did
     * with Rubidium installed, photographed in a real instance, and this is the same fault waiting on
     * this side. Unworn ground says "this renderer draws no wear"; a hole says "this mod is broken".
     */
    @Override
    public List<BakedQuad> getQuads(BlockState state, Direction side, Random random) {
        return fallback.getQuads(state, side, random);
    }

    @Override
    public boolean useAmbientOcclusion() {
        return true;
    }

    @Override
    public boolean isGui3d() {
        return false;
    }

    @Override
    public boolean usesBlockLight() {
        return true;
    }

    @Override
    public boolean isCustomRenderer() {
        return false;
    }

    @Override
    public TextureAtlasSprite getParticleIcon() {
        // The fallback's, unless a ghost square's dust is being spawned, which takes that square's family's
        // picture - the 1.7.10 edition's, side by side (see GhostDust).
        return com.trmtgtnh.client.model.GhostDust.sprite(fallback.getParticleIcon());
    }

    @Override
    public net.minecraft.client.renderer.block.model.ItemTransforms getTransforms() {
        // The fallback's, which is the plain cube this replaced. Nothing holds a ghost, so nothing
        // should ever ask - but a model that cannot answer this does not load at all.
        return fallback.getTransforms();
    }

    @Override
    public ItemOverrides getOverrides() {
        return ItemOverrides.EMPTY;
    }
}
