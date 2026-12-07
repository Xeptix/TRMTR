package com.trmtgtnh.server;

import java.util.Map;
import java.util.WeakHashMap;

import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;

import com.trmtgtnh.config.FaithfulProfile;
import com.trmtgtnh.erosion.ErosionEngine;
import com.trmtgtnh.original.FaithfulRecovery;
import com.trmtgtnh.surface.SurfaceFamily;
import com.trmtgtnh.surface.SurfaceRegistry;

/** Faithful bone meal recovers one stage per square. Corners take two applications. */
final class FaithfulArea {

    // Pending uses belong to the loaded world and are discarded with it.
    private static final Map<World, FaithfulRecovery.Uses<BlockPos>> USES = new WeakHashMap<>();

    private FaithfulArea() {}

    static int recover(World world, BlockPos centre, MendPurse purse) {
        ErosionEngine engine = ErosionEngine.get();
        FaithfulRecovery.Uses<BlockPos> uses = USES.computeIfAbsent(world, ignored -> new FaithfulRecovery.Uses<>());
        int recovered = 0;
        for (int[] cell : FaithfulRecovery.area()) {
            BlockPos pos = centre.add(cell[0], 0, cell[1]);
            // The recovery area can cross a chunk boundary.
            if (!world.isBlockLoaded(pos)) continue;
            IBlockState state = world.getBlockState(pos);
            SurfaceFamily family = SurfaceRegistry.familyOf(state.getBlock(), state.getBlock().getMetaFromState(state));
            if (family == null || !family.staged || !FaithfulProfile.mendsOneStage(family)
                || FaithfulProfile.refusesBoneMeal(family)) continue;
            int x = pos.getX();
            int y = pos.getY();
            int z = pos.getZ();
            if (!engine.restorable(world, x, y, z)) continue;
            if (uses.spend(pos, cell[2]) && purse.mendSquare(world, x, y, z, 1, true, true) > 0) recovered++;
        }
        return recovered;
    }
}
