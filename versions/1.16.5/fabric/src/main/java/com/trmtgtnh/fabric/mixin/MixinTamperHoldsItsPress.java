package com.trmtgtnh.fabric.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

import com.trmtgtnh.item.TamperEvents;
import com.trmtgtnh.item.TamperHold;

/**
 * A held tamper sends one left-click, as 1.7.10's does (1.0.2: "the tamper's 41 clicks"); the rule and why are
 * {@link TamperHold}'s.
 *
 * <p>
 * At the head of {@code continueDestroyBlock}, which the game asks each tick the attack key is held on a block and which
 * ends, where nothing is being dug, in {@code startDestroyBlock} (read in this edition's jars, on every loader). While
 * it is asked about the block of the tamper's refused press with a tamper in the main hand, it answers that the block
 * was hit, as the refused start answered, and goes no further: no start, so the server and every mod listening hear
 * the press's one left-click. Anything else, and every other hand, goes on to the game's own. {@code require = 0}: a
 * game that has moved the method sends the repeated starts it always did, which this mod's server already takes as
 * one press, never a failure to start.
 *
 * <p>
 * Once per loader, for the refmap reason every paired mixin in this port is under: a mixin that names a game
 * method has that name written into a refmap in one loader's names, which the other refuses (CommonMixinsNeedNoRefmap
 * in 1.16.5). The body is the same in each.
 */
@Mixin(net.minecraft.client.multiplayer.MultiPlayerGameMode.class)
public abstract class MixinTamperHoldsItsPress {

    @Inject(method = "continueDestroyBlock", at = @At("HEAD"), cancellable = true, require = 0)
    private void trmt$heldTamperIsOnePress(BlockPos pos, Direction direction, CallbackInfoReturnable<Boolean> callback) {
        if (pos == null) return;
        Minecraft game = Minecraft.getInstance();
        if (game == null || game.player == null) return;
        if (!TamperHold.holds(pos.getX(), pos.getY(), pos.getZ(), TamperEvents.holdsTamper(game.player.getMainHandItem())))
            return;
        callback.setReturnValue(Boolean.TRUE);
    }
}
