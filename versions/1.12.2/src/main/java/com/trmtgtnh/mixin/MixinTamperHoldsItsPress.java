package com.trmtgtnh.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.PlayerControllerMP;
import net.minecraft.item.ItemStack;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.BlockPos;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import com.trmtgtnh.item.TamperHold;
import com.trmtgtnh.item.TamperTool;

/**
 * A held tamper sends one left-click, as the 1.7.10 edition's does (1.0.2,: "the tamper's 41 clicks"); the rule and
 * why are {@link TamperHold}'s.
 *
 * <p>
 * At the head of {@code onPlayerDamageBlock}, which the game asks each tick the attack key is held on a block
 * ({@code Minecraft.sendClickBlockToController}) and which ends, where nothing is being hit, in {@code clickBlock} (read
 * in this edition's jar). While it is asked about the block of the tamper's refused press with a tamper in the main
 * hand, it answers that the block was hit, as the refused click answered, and goes no further: no click, so the server
 * and every mod listening hear the press's one left-click. Anything else goes on to the game's own. {@code require = 0}:
 * a game that has moved the method sends the repeated clicks it always did, which this mod's server already takes as
 * one press, never a failure to start.
 */
@SideOnly(Side.CLIENT)
@Mixin(PlayerControllerMP.class)
public abstract class MixinTamperHoldsItsPress {

    @Inject(method = "onPlayerDamageBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private void trmt$heldTamperIsOnePress(BlockPos pos, EnumFacing facing, CallbackInfoReturnable<Boolean> callback) {
        if (pos == null) return;
        Minecraft game = Minecraft.getMinecraft();
        if (game == null || game.player == null) return;
        ItemStack held = game.player.getHeldItemMainhand();
        boolean tamper = !held.isEmpty() && held.getItem() instanceof TamperTool;
        if (!TamperHold.holds(pos.getX(), pos.getY(), pos.getZ(), tamper)) return;
        callback.setReturnValue(Boolean.TRUE);
    }
}
