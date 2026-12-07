package com.trmtgtnh.server;

import net.minecraft.world.World;

import com.trmtgtnh.config.FaithfulProfile;
import com.trmtgtnh.erosion.ErosionEngine;
import com.trmtgtnh.original.FaithfulRecovery;
import com.trmtgtnh.surface.SurfaceFamily;
import com.trmtgtnh.surface.SurfaceRegistry;

/** Faithful bone meal recovers one stage per square. Corners take two applications. */
final class FaithfulArea {

    // Counts belong to the running server and never need to be sent to clients.
    private static final FaithfulRecovery.Uses<String> USES = new FaithfulRecovery.Uses<String>();

    private FaithfulArea() {}

    static int recover(World world, int centreX, int y, int centreZ, MendPurse purse) {
        ErosionEngine engine = ErosionEngine.get();
        int recovered = 0;
        for (int[] cell : FaithfulRecovery.area()) {
            int x = centreX + cell[0];
            int z = centreZ + cell[1];
            // Recovery can reach across a chunk border. Do not load ground for it.
            if (!world.blockExists(x, y, z)) continue;
            SurfaceFamily family = SurfaceRegistry.familyOf(world.getBlock(x, y, z), world.getBlockMetadata(x, y, z));
            if (family == null || !family.staged
                || !FaithfulProfile.mendsOneStage(family)
                || FaithfulProfile.refusesBoneMeal(family)) continue;
            if (!engine.restorable(world, x, y, z)) continue;
            String key = world.provider.dimensionId + " " + x + " " + y + " " + z;
            if (USES.spend(key, cell[2]) && purse.mendSquare(world, x, y, z, 1, true, true) > 0) recovered++;
        }
        return recovered;
    }

    static void forgetAll() {
        USES.clear();
    }
}
