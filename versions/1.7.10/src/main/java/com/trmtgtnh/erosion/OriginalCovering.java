package com.trmtgtnh.erosion;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.block.BlockBeacon;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockBreakable;
import net.minecraft.block.BlockBrewingStand;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockCauldron;
import net.minecraft.block.BlockCocoa;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDragonEgg;
import net.minecraft.block.BlockEndPortal;
import net.minecraft.block.BlockFire;
import net.minecraft.block.BlockFlowerPot;
import net.minecraft.block.BlockHopper;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLeavesBase;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockMobSpawner;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockPistonMoving;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.BlockReed;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockTripWire;
import net.minecraft.block.BlockTripWireHook;
import net.minecraft.block.BlockVine;
import net.minecraft.block.BlockWeb;
import net.minecraft.block.material.Material;
import net.minecraft.world.World;

import com.trmtgtnh.Trmt;

/**
 * What covers worn ground under Faithful Mode, as the original asked it: whether the block standing on the square
 * {@code canOcclude}, which heals the square at once.
 *
 * <p>
 * The original asks a property each block is given when it is made, in the editions it was written for, and this game
 * has no such property. The blocks given none are those made with {@code noOcclusion()} or {@code noCollission()}, and
 * they are kinds of block rather than materials: read from 1.21.1's registry on, the 0.5.1 jar the reading
 * of the original was made from, they are every plant, liquid, leaf, pane of glass or bars, bed, rail, torch, sign,
 * door, trapdoor, ladder, lever, button, pressure plate, cobweb and fire, the cauldron, brewing stand, hopper, flower
 * pot, spawner, beacon, dragon egg, cocoa and tripwire, the portals and the moving piston. Everything else occludes:
 * slabs, stairs, fences and their gates, walls, snow layers, carpets, glowstone, cactus, repeaters, skulls and TNT
 * included. So this asks the kind: a vanilla block, and a mod's block built on one of those classes, is decided by its
 * class alone, which gives the original's answer for every one of vanilla's 171 blocks
 * ({@code CoveringIsTheOriginalsTest}).
 *
 * <p>
 * Until 1.0.2 this asked the material's {@code isOpaque}, which disagreed on 27 of them: a door, a sign, a pressure
 * plate, a trapdoor, a bed, iron bars and the cauldron covered, and a snow layer, a carpet, glowstone and a cactus did
 * not.
 *
 * <p>
 * A mod's block of a class of its own has no kind to read, so it is asked what those two properties stand for: a block
 * with nothing to collide with at the square does not cover, nor does one of glass, ice or leaves, the materials of
 * vanilla's see-through blocks; anything else covers.
 *
 * <p>
 * The 1.16.5 to 26.3 editions ask {@code BlockState.canOcclude()} itself. 1.12.2 has no such property either and asks
 * the same kinds by its own classes.
 */
public final class OriginalCovering {

    /** The kinds of block made with neither occlusion nor collision in the editions the original was written for. */
    private static final Class<?>[] NEVER_COVER = { BlockAir.class, BlockBush.class, BlockLiquid.class,
        BlockLeavesBase.class, BlockBreakable.class, BlockPane.class, BlockBed.class, BlockRailBase.class,
        BlockWeb.class, BlockPistonMoving.class, BlockTorch.class, BlockFire.class, BlockMobSpawner.class,
        BlockRedstoneWire.class, BlockSign.class, BlockDoor.class, BlockLadder.class, BlockLever.class,
        BlockBasePressurePlate.class, BlockButton.class, BlockReed.class, BlockTrapDoor.class, BlockVine.class,
        BlockBrewingStand.class, BlockCauldron.class, BlockEndPortal.class, BlockDragonEgg.class, BlockCocoa.class,
        BlockTripWireHook.class, BlockTripWire.class, BlockBeacon.class, BlockFlowerPot.class, BlockHopper.class };

    /** The package vanilla's block classes are in. */
    private static final String VANILLA = "net.minecraft.";

    private OriginalCovering() {}

    /**
     * Whether a block standing on worn ground covers it, as the original's {@code canOcclude} answers: decided by its
     * kind where it has one ({@link #byKind}), and by its collision here and its material where it does not.
     */
    public static boolean covers(Block block, World world, int x, int y, int z) {
        Boolean kind = byKind(block);
        if (kind != null) return kind.booleanValue();
        return byWhatItIs(block.getMaterial(), collides(block, world, x, y, z));
    }

    /**
     * The answer a block's kind gives: false for every kind {@code canOcclude} is false for, true for any other block
     * whose class is vanilla's own, and null for a mod's block of a class of its own, which the kind cannot answer.
     * Null for no block at all is false: nothing stands there.
     */
    public static Boolean byKind(Block block) {
        if (block == null) return Boolean.FALSE;
        for (Class<?> kind : NEVER_COVER) {
            if (kind.isInstance(block)) return Boolean.FALSE;
        }
        return block.getClass()
            .getName()
            .startsWith(VANILLA) ? Boolean.TRUE : null;
    }

    /**
     * A mod's own block, by what the two properties stand for: nothing to collide with, or the material of vanilla's
     * see-through blocks, is no cover.
     */
    public static boolean byWhatItIs(Material material, boolean collides) {
        if (!collides) return false;
        return material != Material.glass && material != Material.ice && material != Material.leaves;
    }

    private static boolean collides(Block block, World world, int x, int y, int z) {
        if (world == null) return true;
        try {
            return block.getCollisionBoundingBoxFromPool(world, x, y, z) != null;
        } catch (RuntimeException awkwardBlock) {
            Trmt.LOG.debug("Block {} refused to say its collision; taken as covering", block, awkwardBlock);
            return true;
        }
    }
}
