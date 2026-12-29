package com.trmtgtnh.command;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.world.level.block.Block;

/** The server's actual platform layout for the most recently built demonstrate yard. */
public final class DemoPlatformCorners {

    private final int landingX;

    private final int landingZ;

    private final List<Corner> corners = new ArrayList<Corner>();

    public DemoPlatformCorners(int landingX, int landingZ) {
        this.landingX = landingX;
        this.landingZ = landingZ;
    }

    public void add(Block block, int meta, int x, int z) {
        corners.add(new Corner(block, meta, x, z));
    }

    public int[] find(Block block, boolean plainest, int atX, int atZ) {
        if (atX != landingX || atZ != landingZ) return null;
        for (Corner corner : corners) {
            if (corner.block == block && (!plainest || corner.meta == 0)) {
                return new int[] { corner.x, corner.z };
            }
        }
        return null;
    }

    private static final class Corner {

        final Block block;

        final int meta;

        final int x;

        final int z;

        Corner(Block block, int meta, int x, int z) {
            this.block = block;
            this.meta = meta;
            this.x = x;
            this.z = z;
        }
    }
}
