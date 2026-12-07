package com.trmtgtnh.fabric.mixin.voxy;

import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.PalettedContainer;
import net.minecraft.world.level.chunk.PalettedContainerRO;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

import com.trmtgtnh.client.LodBlocks;

import me.cortex.voxy.common.voxelization.ILightingSupplier;
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import me.cortex.voxy.common.world.other.Mapper;

/**
 * Voxy is handed each section with its ghosts replaced by the block each covers (1.0.2: "Fix it in 1.0.2").
 *
 * <p>
 * Voxy turns a client chunk section into its far terrain in {@code WorldConversionFactory.convert}, on its own worker
 * threads, and on the way registers every block state in the section's palette in its own table, which it saves by the
 * state's codec. A ghost state there is a save Voxy cannot read once this mod is gone. Every way into it - Voxy's
 * ingest of a loaded chunk ({@code VoxelIngestService.processJob}) and its world importer, both through the five-argument
 * {@code convert} - ends in this seven-argument one, read from each Voxy jar this edition compiles against
 * ({@code tools/fetch_voxy.py} in the 1.7.10 tree), and each sets the section's position on the
 * {@link VoxelizedSection} it passes first. So the hook sits at its head and swaps the block container argument for
 * {@link LodBlocks#covered}, which hands back the same container where there is no ghost and otherwise a copy with each
 * ghost square set to its own covered block. The client's chunk is never changed.
 *
 * <p>
 * Applied only where Voxy is loaded ({@link VoxyGate}); {@code @Pseudo} and {@code require = 0} so a Voxy that renames
 * this still starts, and the gate says so in the log. Voxy is compiled against and never shipped or required: it is
 * All Rights Reserved, and only its class and method names appear here.
 */
@Pseudo
@Mixin(targets = "me.cortex.voxy.common.voxelization.WorldConversionFactory", remap = false)
public abstract class MixinVoxyIngestCovered {

    @ModifyVariable(method = VoxyGate.CONVERT + VoxyGate.CONVERT_DESCRIPTOR, at = @At("HEAD"), argsOnly = true,
        require = 0, remap = false)
    private static PalettedContainer<BlockState> trmt$coveredForVoxy(PalettedContainer<BlockState> states,
        VoxelizedSection section, Mapper mapper, PalettedContainer<BlockState> given,
        PalettedContainerRO<?> biomes, ILightingSupplier light, boolean flag, long key) {
        return section == null ? states : LodBlocks.covered(states, section.x, section.y, section.z);
    }
}
