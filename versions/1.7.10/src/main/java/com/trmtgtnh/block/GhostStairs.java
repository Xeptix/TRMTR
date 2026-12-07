package com.trmtgtnh.block;

import net.minecraft.block.Block;
import net.minecraft.world.IBlockAccess;

import com.trmtgtnh.Trmt;
import com.trmtgtnh.surface.SurfaceShape;

/**
 * The metadata a worn stair would have if it were not being worn.
 *
 * <p>
 * A stair keeps two things in its metadata - which way it faces and which half of the block it sits
 * in - and a ghost keeps its wear gradation there instead. Everything in {@code BlockStairs} that
 * decides a shape reads that metadata, so left alone it reads a gradation as a compass bearing.
 *
 * <p>
 * The damage is not confined to the ghost. A stair asks its <em>neighbours</em> for their metadata
 * too, because two stairs facing the same way and sitting in the same half join into a corner, and
 * the test for that is a bare "is it a stair" followed by a comparison of the two values. A ghost
 * passes the first half, so an ordinary unworn stair standing beside a worn one compares its own
 * bearing against a wear gradation and rebuilds itself as a corner whenever the arithmetic happens
 * to agree - which is once every four gradations, and is why the artefact came and went in bands as
 * the ground wore in rather than simply being there or not.
 *
 * <p>
 * So the answer cannot live on the ghost's own class: the block reading the wrong number is the
 * block next door, which is a plain vanilla stair and knows nothing about any of this. It has to be
 * put back at the point of reading, which is what {@link com.trmtgtnh.mixin.MixinStairMetadataWrapped}
 * does with this where MixinExtras is in the game, and {@link com.trmtgtnh.mixin.MixinStairMetadata}
 * where it is not ({@link com.trmtgtnh.mixin.MixinExtrasGate}, 1.0.2).
 *
 * <p>
 * Asked through the proxy rather than through the client cache directly, so this class names
 * nothing client-only and a dedicated server can load it without complaint. Off the client the
 * proxy answers -1, which reads as "nothing recorded" and falls through to the real value.
 */
public final class GhostStairs {

    private GhostStairs() {}

    /**
     * Whether the stair shape's hook has read a stair's metadata, and so applied: {@link
     * com.trmtgtnh.mixin.MixinStairMetadataWrapped}'s wrap, or {@link com.trmtgtnh.mixin.MixinStairMetadata}'s
     * redirect where MixinExtras is not in the game (1.0.2). Optional from 1.0.2: a mod that redirects the
     * same read keeps it and the redirect form finds no call to redirect and is skipped (the wrapped form wraps that
     * mod's redirect instead), and a worn stair whose hook never read shapes itself through {@link #ownView}. Never
     * set back: whether the hook applied is a fact of the class as it was loaded.
     */
    private static volatile boolean shapeRedirected;

    /** The same, for the ray trace's read. */
    private static volatile boolean traceRedirected;

    /** Whether the fallback has been said, once a game. */
    private static volatile boolean saidFallback;

    /** Called by the shape redirect each time it reads; written once. */
    public static void shapeRead() {
        if (!shapeRedirected) shapeRedirected = true;
    }

    /** Called by the ray trace's redirect each time it reads; written once. */
    public static void traceRead() {
        if (!traceRedirected) traceRedirected = true;
    }

    public static boolean shapeRedirected() {
        return shapeRedirected;
    }

    public static boolean traceRedirected() {
        return traceRedirected;
    }

    /**
     * The world as a worn stair's own shape should read it: the same in every way but the metadata at a worn stair,
     * which is the stair it stands in for ({@link #metadataAt}). Handed to vanilla's shape methods by a ghost whose
     * redirect did not apply. Another mod's redirect of the same read, where it took the call, reads through this as
     * well, and gets the stair's own metadata, as it would from an unworn stair.
     */
    public static IBlockAccess ownView(IBlockAccess world) {
        if (!saidFallback) {
            saidFallback = true;
            Trmt.LOG.warn(
                "Another mod redirects the stair shape's metadata reads, so this mod's redirect did not apply: a worn stair keeps its own shape and selection, and an unworn stair beside one may join it as a corner while it is worn.");
        }
        return world == null ? null : new OwnView(world);
    }

    /** {@link #ownView}'s view: every question passed on, the metadata answered by {@link #metadataAt}. */
    private static final class OwnView implements IBlockAccess {

        private final IBlockAccess world;

        OwnView(IBlockAccess world) {
            this.world = world;
        }

        @Override
        public Block getBlock(int x, int y, int z) {
            return world.getBlock(x, y, z);
        }

        @Override
        public net.minecraft.tileentity.TileEntity getTileEntity(int x, int y, int z) {
            return world.getTileEntity(x, y, z);
        }

        @Override
        public int getLightBrightnessForSkyBlocks(int x, int y, int z, int minimum) {
            return world.getLightBrightnessForSkyBlocks(x, y, z, minimum);
        }

        @Override
        public int getBlockMetadata(int x, int y, int z) {
            return metadataAt(world, x, y, z);
        }

        @Override
        public int isBlockProvidingPowerTo(int x, int y, int z, int side) {
            return world.isBlockProvidingPowerTo(x, y, z, side);
        }

        @Override
        public boolean isAirBlock(int x, int y, int z) {
            return world.isAirBlock(x, y, z);
        }

        @Override
        public net.minecraft.world.biome.BiomeGenBase getBiomeGenForCoords(int x, int z) {
            return world.getBiomeGenForCoords(x, z);
        }

        @Override
        public int getHeight() {
            return world.getHeight();
        }

        @Override
        public boolean extendedLevelsInChunkCache() {
            return world.extendedLevelsInChunkCache();
        }

        @Override
        public boolean isSideSolid(int x, int y, int z, net.minecraftforge.common.util.ForgeDirection side,
            boolean otherwise) {
            return world.isSideSolid(x, y, z, side, otherwise);
        }
    }

    /**
     * The metadata at a position as the stair rules should see it.
     *
     * <p>
     * The real value everywhere but at a worn stair, and there the stair's own. Cheap enough to sit
     * in the middle of a chunk build: one block lookup and a type check, and the check fails on the
     * first comparison for every block in the world that is not one of ours.
     */
    public static int metadataAt(IBlockAccess world, int x, int y, int z) {
        if (world == null) return 0;
        return metadataSeen(world.getBlockMetadata(x, y, z), world, x, y, z);
    }

    /**
     * The same answer for a read already made: {@code read} everywhere but at a worn stair, and there the stair's own.
     *
     * <p>
     * The wrapped form's half of it (1.0.2; {@link com.trmtgtnh.mixin.MixinStairMetadataWrapped}). A wrapped read
     * is made by whatever stands in the chain before ours - vanilla's call, or another mod's redirect of it - and that
     * answer is the one kept on every square but a worn stair's, so the other mod's hook still has its say. The
     * redirect form makes the read itself ({@link #metadataAt}).
     */
    public static int metadataSeen(int read, IBlockAccess world, int x, int y, int z) {
        if (world == null) return read;
        int real = read;
        Block block = world.getBlock(x, y, z);
        if (!(block instanceof GhostBlock)) return real;
        if (((GhostBlock) block).shape() != SurfaceShape.STAIR) return real;

        int packed = Trmt.proxy.originPackedAt(x, y, z);
        // Nothing recorded means nothing to put back, and a stair has to face somewhere. Zero is
        // the bottom half facing east, which is where an unplaced stair points anyway.
        return packed < 0 ? 0 : packed & 0xF;
    }
}
