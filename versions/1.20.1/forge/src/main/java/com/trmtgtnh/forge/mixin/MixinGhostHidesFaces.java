package com.trmtgtnh.forge.mixin;

import java.util.function.BooleanSupplier;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Hides a face against an unsunk worn square, as against the block it stands in for (0.9.229) - see {@code
 * client.render.GhostHide}: on (off with {@code -Dtrmt.gf1.hide=false}), and only while vanilla's mesher draws
 * the faces - under Sodium, Embeddium, Rubidium, Canvas or OptiFine it answers nothing.
 *
 * <p>
 * At the head of the positional {@code Block.shouldRenderFace}, before vanilla's per-state {@code OCCLUSION_CACHE}
 * is reached, so the per-square answer is never stored in it. Forge's own patch there asks a block's
 * {@code hidesNeighborFace} only where the face's own block says {@code supportsExternalFaceHiding}, and
 * {@code IForgeBlock}'s default is no for every block in the solid pass ({@code ForgeHooksClient.isBlockInSolidLayer},
 * read from Forge 47.4.27): stone and dirt beside a worn road would never ask. So the answer is asked here, for every
 * face, and the ghost declares no {@code hidesNeighborFace}: Embeddium asks that one ({@code BlockOcclusionCache}, read
 * from Embeddium 0.3.31). Worn stairs use the same face test with the shape at the neighbour's square. OptiFine draws
 * through a face test of its own ({@code BlockUtils.shouldSideBeRendered}).
 */
@Mixin(Block.class)
public abstract class MixinGhostHidesFaces {

    // Optional, as every cosmetic hook here is: its loss costs the saving and draws what was drawn before.
    @Inject(method = "shouldRenderFace", at = @At("HEAD"), cancellable = true, require = 0)
    private static void trmt$hideFaceAgainstGhost(BlockState state, BlockGetter level, BlockPos pos, Direction face,
        BlockPos neighbour, CallbackInfoReturnable<Boolean> callback) {
        BlockState beside = level.getBlockState(neighbour);
        if (beside.getBlock() instanceof com.trmtgtnh.block.BlockGhostStair) {
            BooleanSupplier externalHide = () -> state.supportsExternalFaceHiding()
                && beside.hidesNeighborFace(level, neighbour, state, face.getOpposite());
            Boolean visible = com.trmtgtnh.client.render.GhostStairFaces.answer(
                state, level, pos, face, neighbour, beside, externalHide);
            if (visible != null) callback.setReturnValue(visible);
            return;
        }
        if (com.trmtgtnh.client.render.GhostHide.hidden(state, level, pos, face, neighbour)) {
            callback.setReturnValue(Boolean.FALSE);
        }
    }
}
