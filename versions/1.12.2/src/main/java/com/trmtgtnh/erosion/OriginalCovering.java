package com.trmtgtnh.erosion;

import net.minecraft.block.Block;
import net.minecraft.block.BlockAir;
import net.minecraft.block.BlockBanner;
import net.minecraft.block.BlockBarrier;
import net.minecraft.block.BlockBasePressurePlate;
import net.minecraft.block.BlockBeacon;
import net.minecraft.block.BlockBed;
import net.minecraft.block.BlockBreakable;
import net.minecraft.block.BlockBrewingStand;
import net.minecraft.block.BlockBush;
import net.minecraft.block.BlockButton;
import net.minecraft.block.BlockCauldron;
import net.minecraft.block.BlockChorusFlower;
import net.minecraft.block.BlockChorusPlant;
import net.minecraft.block.BlockCocoa;
import net.minecraft.block.BlockDoor;
import net.minecraft.block.BlockDragonEgg;
import net.minecraft.block.BlockEndGateway;
import net.minecraft.block.BlockEndPortal;
import net.minecraft.block.BlockEndRod;
import net.minecraft.block.BlockFire;
import net.minecraft.block.BlockFlowerPot;
import net.minecraft.block.BlockHopper;
import net.minecraft.block.BlockLadder;
import net.minecraft.block.BlockLeaves;
import net.minecraft.block.BlockLever;
import net.minecraft.block.BlockLiquid;
import net.minecraft.block.BlockMobSpawner;
import net.minecraft.block.BlockPane;
import net.minecraft.block.BlockPistonMoving;
import net.minecraft.block.BlockRailBase;
import net.minecraft.block.BlockRedstoneWire;
import net.minecraft.block.BlockReed;
import net.minecraft.block.BlockShulkerBox;
import net.minecraft.block.BlockSign;
import net.minecraft.block.BlockStructureVoid;
import net.minecraft.block.BlockTorch;
import net.minecraft.block.BlockTrapDoor;
import net.minecraft.block.BlockTripWire;
import net.minecraft.block.BlockTripWireHook;
import net.minecraft.block.BlockVine;
import net.minecraft.block.BlockWeb;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;

/**
 * What covers worn ground under Faithful Mode, as the original asked it: whether the block standing on the square
 * {@code canOcclude} (section 6, step 1), which heals the square at once; the 1.7.10
 * edition's {@code OriginalCovering}, in this edition's classes.
 *
 * <p> The original asks a property each block is given when it is made, in the editions it was written for, and this
 * game has no such property. The blocks given none are those made with {@code noOcclusion()} or {@code
 * noCollission()}, and they are kinds of block rather than materials: read from 1.21.1's registry, they are every
 * plant, liquid, leaf, pane of glass or bars, bed, banner, rail, torch, sign, door, trapdoor, ladder, lever, button,
 * pressure plate, cobweb, fire and shulker box, the cauldron, brewing stand, hopper, flower pot, spawner, beacon,
 * dragon egg, cocoa, tripwire, end rod, barrier, structure void and chorus, the portals and gateway and the moving
 * piston. Everything else occludes: slabs, stairs, fences and their gates, walls, snow layers, carpets, glowstone, the
 * sea lantern, cactus, repeaters, skulls and TNT included. So this asks the kind, and a vanilla block, or a mod's
 * built on one of those classes, is decided by its class alone, which gives the original's answer for every one of
 * vanilla's 254 blocks ({@code CoveringIsTheOriginalsTest}).
 *
 * <p>
 * Until 1.0.2 this asked the material's {@code isOpaque}, which disagreed on doors, signs, pressure plates, trapdoors,
 * beds, iron bars, banners, shulker boxes and the cauldron, which covered, and on snow layers, carpets, glowstone,
 * cactus and repeaters, which did not.
 *
 * <p>
 * A mod's block of a class of its own has no kind to read, so it is asked what those two properties stand for: a block
 * with nothing to collide with at the square does not cover, nor does one of glass, ice or leaves; anything else does.
 */
public final class OriginalCovering {

    /** The kinds of block made with neither occlusion nor collision in the editions the original was written for. */
    private static final Class<?>[] NEVER_COVER = { BlockAir.class, BlockBush.class, BlockLiquid.class,
        BlockLeaves.class, BlockBreakable.class, BlockPane.class, BlockBed.class, BlockBanner.class, BlockRailBase.class,
        BlockWeb.class, BlockPistonMoving.class, BlockTorch.class, BlockFire.class, BlockMobSpawner.class,
        BlockRedstoneWire.class, BlockSign.class, BlockDoor.class, BlockLadder.class, BlockLever.class,
        BlockBasePressurePlate.class, BlockButton.class, BlockReed.class, BlockTrapDoor.class, BlockVine.class,
        BlockBrewingStand.class, BlockCauldron.class, BlockEndPortal.class, BlockEndGateway.class, BlockDragonEgg.class,
        BlockCocoa.class, BlockTripWireHook.class, BlockTripWire.class, BlockBeacon.class, BlockFlowerPot.class,
        BlockHopper.class, BlockBarrier.class, BlockEndRod.class, BlockChorusPlant.class, BlockChorusFlower.class,
        BlockStructureVoid.class, BlockShulkerBox.class };

    /** The package vanilla's block classes are in. */
    private static final String VANILLA = "net.minecraft.";

    private OriginalCovering() {}

    /**
     * Whether a block standing on worn ground covers it, as the original's {@code canOcclude} answers: decided by its
     * kind where it has one ({@link #byKind}), and by its collision here and its material where it does not.
     */
    public static boolean covers(IBlockState state, IBlockAccess world, BlockPos pos) {
        Block block = state == null ? null : state.getBlock();
        Boolean kind = byKind(block);
        if (kind != null) return kind.booleanValue();
        return byWhatItIs(state.getMaterial(), collides(state, world, pos));
    }

    /**
     * The answer a block's kind gives: false for every kind {@code canOcclude} is false for, true for any other block
     * whose class is vanilla's own, and null for a mod's block of a class of its own. No block at all is false.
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
        return material != Material.GLASS && material != Material.ICE && material != Material.LEAVES;
    }

    private static boolean collides(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (world == null || pos == null) return true;
        try {
            return state.getCollisionBoundingBox(world, pos) != Block.NULL_AABB;
        } catch (RuntimeException awkwardBlock) {
            return true;
        }
    }
}
