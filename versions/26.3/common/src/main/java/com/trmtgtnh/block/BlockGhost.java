package com.trmtgtnh.block;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

import com.trmtgtnh.Client;
import com.trmtgtnh.erosion.ErosionState;
import com.trmtgtnh.erosion.SinkProfile;
import com.trmtgtnh.surface.DataShape;
import com.trmtgtnh.surface.SurfaceFamily;
import com.trmtgtnh.surface.SurfaceShape;

/**
 * A cosmetic block that stands in for worn ground, drawn but never stored.
 *
 * <p>
 * The same idea as the 1.7.10 edition's ghost: the server never places one and never hears about
 * one. The client paints it over ground the server has told it is worn, remembers what was
 * underneath, and draws a generated wear sprite in its place. No block is ever written into the
 * world, which is what lets the whole mod be switched off for one player, or removed outright,
 * without a square of terrain having changed.
 *
 * <p>
 * What is different here, and it is the discovery that made the spike worth running early: 1.12.2
 * carries the position into the two questions that decide a block's appearance and its footing.
 * {@link #getExtendedState} is handed the world and the position, so the model can be told this
 * square's whole record without anything having to be smuggled through metadata; and
 * {@link #getCollisionBoundingBox} is handed them too, so the hollow a rut actually has is returned by
 * the block itself.
 *
 * <p>
 * The record is asked for through the proxy rather than read from the client's cache directly. This
 * class is loaded on a dedicated server - it is registered there, like every block - and a server must
 * never load a class that reaches into the client's half of the mod. The other edition keeps the same
 * line by putting its rendering in a separate class; here the proxy is the separate class.
 *
 * <p>
 * The record is unlisted rather than a listed property, and that is not a detail. Sixteen layers at
 * nine depths across sixteen families is a blockstate set nobody should enumerate, and listed
 * properties have to be: they are part of the state's identity, they are saved, and the model system
 * wants a variant for each. Unlisted properties are worked out at render time from the position and
 * never stored, which is exactly what wear is.
 */
public class BlockGhost extends Block {

    /** A whole cube, which is what a ghost stands in for unless the block it covers says otherwise. */
    public static final int WHOLE_CUBE = 16 << 8;

    /**
     * How brightly this square glows, nought to fifteen, as a property of the state rather than an
     * answer to a question.
     *
     * <p>
     * <strong>This is the last thing this port had not carried, and it is carried differently from
     * both older editions.</strong> There a ghost answers {@code getLightValue(state, world, pos)} -
     * a per-position question Forge adds, which the other loader has nothing of. The light engine at
     * this version asks a state and nothing else, so what a square glows has to be in the state: the
     * painter works out the level when it paints and sets it here, and {@code Properties.lightLevel}
     * reads it back. Vanilla's own mechanism, the same on both loaders, and no fork at all.
     *
     * <p>
     * Sixteen states rather than one, which is the cost. This class argues at length against listed
     * properties and that argument still stands - sixteen layers at nine depths across sixteen
     * families is a set nobody should enumerate - but a light level is sixteen values, it is what a
     * blockstate is for, and the model is replaced for every variant on both loaders anyway.
     */
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty LIGHT = net.minecraft.world.level.block.state.properties.IntegerProperty
        .create("light", 0, 15);

    public BlockGhost() {
        this(ModBlocks.GHOST, false);
    }

    /**
     * A ghost that occludes, or one that does not: only the worn stair's, {@link BlockGhostStair}, does. Whether a
     * block
     * occludes is a property of the block rather than of a state or a square at this version, so the one ghost that
     * must - a worn stair, which stops light by its shape as this version's stairs do (0.9.223) - is a second
     * block; every other ghost occludes nothing, which the culling rule preserves.
     */
    protected BlockGhost(String name, boolean occludes) {
        // Properties handed to super, rather than setters called on itself: that is how 1.13 onward
        // builds a block, and it is where the hardness and the not-occluding now live.
        //
        // Two of the older editions' four settings have nowhere to go. setLightOpacity(255) made a
        // ghost as opaque to light as the ground it covered, so painting one was no change at all
        // and the world did not recompute light at every square painted; useNeighborBrightness had
        // it lit from its neighbours, because its own cell is opaque and a top drawn below that
        // cell's top would come out black. Both are per-block answers this version takes from the
        // shape instead, and whether it gets them right is a thing to look at rather than assume.
        super(
            occlusion(
                // 1.16.5 built this of Material.DIRT; 1.20 has no materials, and what that material gave a block
                // without saying so - earth's map color, and solidity - is said outright. Solidity because 1.20 works
                // it out from a block's shape with no world in hand, and a ghost's shape is its square's: without
                // forceSolidOn a ghost answered isSolid and blocksMotion false, as no Material.DIRT block ever did -
                // the walk harness, asking what the player stood on, looked straight through the yard's top row.
                // Told its registry key before it is built, which 1.21.2 began to require of every block: its
                // drops and its description are worked out from the key as the block is made, and a block made
                // without one stops the game at startup ("Block id not set"). The name is ModBlocks', the one place
                // both this and the registration read it from.
                BlockBehaviour.Properties.of()
                    .setId(net.minecraft.resources.ResourceKey.create(
                        net.minecraft.core.registries.Registries.BLOCK,
                        net.minecraft.resources.Identifier.fromNamespaceAndPath(com.trmtgtnh.Trmt.MODID, name)))
                    .mapColor(MapColor.DIRT)
                    .forceSolidOn()
                    .strength(0.6F),
                occludes)
                    // No state cache, because every interesting answer this block gives is per square.
                    //
                    // <strong>Without this, none of the per-position overrides below ever run.</strong>
                    // This version builds a {@code BlockBehaviour$BlockStateBase$Cache} for each state
                    // the first time it is used, and fills it by calling the block once with
                    // {@code EmptyBlockGetter.INSTANCE} and {@code BlockPos.ZERO} - a view with no world
                    // in it, where a ghost cannot look up its own record and answers as though nothing
                    // had worn. Every later question is answered from that frozen value, whatever square
                    // is being asked about.
                    //
                    // Proved rather than reasoned: getLightBlock was made to log its caller, and across a
                    // whole run - world generation, light, eighty legs of walking, every chunk rebuild -
                    // it was called exactly once, by EmptyBlockGetter, before the first ghost existed.
                    //
                    // What that cost: a sunken square reported that it blocks all light when it blocks
                    // none, and Fabric's Indigo renderer - which, unlike vanilla's, reads opacity to
                    // decide ambient occlusion - drew the walls beside every sunken square two and a half
                    // times too dark. 1.7.10, 1.12.2 and Forge were unaffected and the fault looked like a
                    // Fabric rendering bug, which is where four runs were spent before this was found.
                    //
                    // The cost of the cure is that occlusion, light and shape are now computed per query
                    // rather than once per state. That is what a block whose shape depends on the square
                    // it is in has to pay, and it is the same answer vanilla gives its own such blocks.
                    .dynamicShape()
                    .sound(SoundType.GRAVEL)
                    // What this square glows, read off the state the painter chose. See LIGHT.
                    .lightLevel(state -> state.getValue(LIGHT))
                    // Nothing drops, because nothing is really there. Two methods there -
                    // getItemDropped answering null and quantityDropped answering nought - and one word
                    // here, because what a block drops is a loot table at this version and this is how a
                    // block says it has none. Said rather than left out: a block with no table named
                    // looks for one under its own name, does not find it, and logs a missing-table
                    // warning on every break.
                    .noLootTable());
        registerDefaultState(
            getStateDefinition().any()
                .setValue(LIGHT, Integer.valueOf(0)));
    }

    /**
     * Every ghost but the worn stair's says it occludes nothing: a square with a dip in it must not have the renderer
     * cull its neighbours' faces, and a state's occlusion cannot follow a square.
     */
    private static BlockBehaviour.Properties occlusion(BlockBehaviour.Properties properties, boolean occludes) {
        return occludes ? properties : properties.noOcclusion();
    }

    @Override
    protected void createBlockStateDefinition(
        net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) {
        builder.add(LIGHT);
    }

    /**
     * The state to paint at this square, carrying whatever it should glow.
     *
     * <p>
     * The body is the other editions' {@code getLightValue}: the brighter of what this mod has lit
     * here and what the covered block gives off on its own, so a worn patch over a glowstone block
     * is still as bright as glowstone. What differs is when it is asked - there on every light
     * query, here once as the square is painted, because the engine at this version asks a state
     * rather than a position. {@code OverlayPainter.relight} is what asks again when the answer
     * changes.
     *
     * <p>
     * And on the worn stair's own block wherever the covered block is a stair, whichever ghost is handed in: every
     * paint
     * and every relight comes through here with the covered block in hand, so no caller can paint a stair square with
     * the ghost that occludes nothing (0.9.223, see {@link BlockGhostStair}).
     */
    public static BlockState litState(BlockGhost ghost, BlockGetter access, int x, int y, int z, BlockState covered) {
        BlockGhost stair = ModBlocks.ghostStair();
        if (covered != null && stair != null && SurfaceShape.of(covered) == SurfaceShape.STAIR) ghost = stair;
        int lit = GhostLight.levelAt(access, x, y, z);
        int own = 0;
        if (covered != null) {
            try {
                own = covered.getLightEmission();
            } catch (RuntimeException awkwardBlock) {
                own = 0;
            }
        }
        int level = Math.max(lit, own);
        if (level < 0) level = 0;
        if (level > 15) level = 15;
        return ghost.defaultBlockState()
            .setValue(LIGHT, Integer.valueOf(level));
    }

    /**
     * The hollow a rut actually has, which is the whole of "physical decay" on this side.
     *
     * <p>
     * Position-aware and virtual in 1.12.2, so the block answers for itself - on the client, where it
     * is the only place a ghost ever stands. The server answers for the real block under the same
     * square from its own records, by the same rule, in {@code PhysicalDecay}; the two meeting on one
     * number is what keeps a player standing in a rut from being shoved back out of it.
     */
    @Override
    public VoxelShape getCollisionShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        int origin = Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        VoxelShape stair = stairShapeAt(world, pos, origin);
        if (stair != null) return stair;
        // A data file's boxes collide one by one, as the server's PhysicalDecay.shapeOfWorn gives them, the walked ones
        // sunk by the collision depth, before the block's own footing: the file says what shape the block is.
        double[][] boxes = boxesAt(Client.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ()), origin, true);
        if (boxes != null) return union(boxes);
        // A block narrower than its own square keeps its own footing, worn or not - see
        // GhostInherit.ownFootingAt. Wear is a height off the top of a full cell, which is the wrong
        // shape for a pad that only covers part of one: handing back a full cell over a cloud turns
        // a block you fall through into a block you stand on.
        VoxelShape own = GhostInherit.ownFootingAt(world, pos, origin);
        if (own != null) return own;
        return solidBox(Client.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ()), origin);
    }

    /** Boxes in block units as one shape, the game's own way of colliding with several boxes at once. */
    public static VoxelShape union(double[][] boxes) {
        VoxelShape all = Shapes.empty();
        for (double[] box : boxes) all = Shapes.or(all, Shapes.box(box[0], box[1], box[2], box[3], box[4], box[5]));
        return all.isEmpty() ? Shapes.block() : all;
    }

    /**
     * The shape of the stair this ghost stands in for, or null when it stands in for anything else.
     *
     * <p>
     * A worn stair keeps the stair's own shape and does not sink. A stair fuses what it looks like
     * and what it collides as into one answer, so a dip in the picture would be a dip the server has
     * not got, and the server would spend every tick pushing whoever stood in it back out of ground
     * it believes is solid. The 1.7.10 edition reached that from the other direction, by extending
     * vanilla's stair block and finding the two could not be separated there either.
     *
     * <p>
     * One answer serves the collision box, the outline a player aims at and the boxes the model
     * draws, which is what keeps the three agreeing.
     */
    public static VoxelShape stairShapeAt(BlockGetter world, BlockPos pos, int origin) {
        if (origin < 0 || world == null) return null;
        try {
            BlockState under = Block.stateById(origin);
            // A data file's shape first: a data "full" on a stair is a cube, and a data "stair" on a block that
            // is not one stands as the straight stair SurfaceShape.stairStandIn reads from its properties.
            if (com.trmtgtnh.surface.SurfaceShape.of(under) != com.trmtgtnh.surface.SurfaceShape.STAIR) return null;
            BlockState standIn = com.trmtgtnh.surface.SurfaceShape.stairStandIn(under);
            if (standIn != null) under = standIn;
            VoxelShape shape = under.getShape(world, pos);
            return shape == null || shape.isEmpty() ? null : shape;
        } catch (RuntimeException awkwardBlock) {
            return null;
        }
    }

    /** The boxes that shape is made of, for the model to draw, or null for every other shape. */
    public static java.util.List<net.minecraft.world.phys.AABB> stairBoxesAt(BlockGetter world, BlockPos pos,
        int origin) {
        VoxelShape stair = stairShapeAt(world, pos, origin);
        return stair == null ? null : stair.toAabbs();
    }

    /**
     * The outline, which follows the footing rather than the picture - the 1.7.10 edition's GhostLogic.outlineBox,
     * "Selection follows collision, not the visuals".
     *
     * <p>
     * In visual mode the two differ: the ground is drawn sunk and walked on at full height, and the box a player
     * aims at is the one they stand on. Until 0.9.220 this edition outlined the picture instead. Never nothing, which collision may be - a block you walk through says so
     * with no box at all, and an outline is drawn from whatever it is handed: then the covered block's own outline,
     * which is what is really there and what was being pointed at, and failing that the whole cell.
     */
    @Override
    public VoxelShape getShape(BlockState state, BlockGetter world, BlockPos pos, CollisionContext context) {
        int origin = Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        VoxelShape stair = stairShapeAt(world, pos, origin);
        if (stair != null) return stair;
        // Round a data file's boxes, before the block's own footing, as the collision asks them.
        if (boxesOf(origin) != null) return solidBox(Client.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ()), origin);
        VoxelShape own = GhostInherit.ownFootingAt(world, pos, origin);
        VoxelShape solid = own != null ? own
            : solidBox(Client.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ()), origin);
        if (solid != null && !solid.isEmpty()) return solid;
        BlockState covered = coveredState(origin);
        if (covered != null) {
            try {
                VoxelShape mine = covered.getShape(world, pos);
                if (mine != null && !mine.isEmpty()) return mine;
            } catch (RuntimeException awkwardBlock) {
                // An outline in the wrong place is a smaller fault than none; the whole cell below.
            }
        }
        return Shapes.block();
    }

    /**
     * The box a worn square is stood on - the 1.7.10 edition's GhostLogic.solidBox, rule for rule.
     *
     * <p>
     * A slab wears from its own top, by the collision depth its shape allows, and stops at its own floor. Anything
     * else is a full cell less the collision depth, measured from the top of the cell, not from the top of the
     * block - which is the same thing for a whole cube, and for a block already short, a grass path, means its
     * first pixel of wear goes into its own shortfall. Until 0.9.220 this edition took every depth off the block's
     * own top, a pixel deeper for a path.
     */
    static VoxelShape solidBox(short record, int origin) {
        BlockState covered = coveredState(origin);
        // A data file's boxes: one box round them all, the walked ones sunk by the collision depth, as the
        // server's PhysicalDecay.boxesAt builds them from the same shape.
        DataShape boxes = boxesOf(covered);
        if (boxes != null) {
            double[] round = boxes.outline(sunk(record, covered, true));
            return Shapes.box(round[0], round[1], round[2], round[3], round[4], round[5]);
        }
        // A data file's shape first, then the class, and the depth held by it (SurfaceShape.sunk).
        SurfaceShape shape = SurfaceShape.of(covered);
        if (shape.isPartial()) {
            double floor = SurfaceShape.bottomOf(shape, covered);
            double top = SurfaceShape.topOf(shape, covered);
            return box(floor, Math.max(floor, top - sunk(record, covered, true) / 16.0D));
        }
        // Never above the block's own top, as the server's box is not: worn soul sand keeps its 14 pixels.
        return box(
            0.0D,
            Math.min(
                SinkProfile.heightFor(sunk(record, covered, true)),
                GhostInherit.ownTopAt(covered, net.minecraft.world.level.EmptyBlockGetter.INSTANCE, BlockPos.ZERO)));
    }

    /**
     * The boxes worn ground over a data file's boxes is drawn ({@code footing} false) or stood on as, in block units
     * from the block's corner, or null where the covered block has none: the walked boxes' tops
     * lowered by the depth, the rest as the file gives them. The 1.7.10 edition's {@code GhostLogic.boxesAt}; the same
     * boxes the server's {@code PhysicalDecay.boxesAt} builds.
     */
    public static double[][] boxesAt(short record, int origin, boolean footing) {
        BlockState covered = coveredState(origin);
        DataShape boxes = boxesOf(covered);
        if (boxes == null) return null;
        return boxes.boxesSunk(sunk(record, covered, footing));
    }

    /** The boxes a data file gives the block a square covers, or null where its shape is anything but boxes. */
    public static DataShape boxesOf(int origin) {
        return boxesOf(coveredState(origin));
    }

    private static DataShape boxesOf(BlockState covered) {
        DataShape data = SurfaceShape.dataOf(covered);
        return data != null && data.kind == DataShape.BOXES ? data : null;
    }

    /**
     * How far a record has sunk at the block it covers, drawn or ({@code collision}) stood on: the family's depth for
     * the shape, held by the block's data shape - nothing for {@code "sinks": false}, no deeper than its
     * {@code maxSinkPixels}, a pixel short of its walked box. The one number the server's
     * {@code PhysicalDecay.sinkAt} takes as well, through the same {@code SurfaceShape.sunk}.
     */
    static int sunk(short record, BlockState covered, boolean collision) {
        SurfaceFamily appearance = ErosionState.familyOf(record);
        if (appearance == null || !shows(record)) return 0;
        return SurfaceShape.sunk(appearance, ErosionState.sinkOf(record), covered, collision);
    }

    /** The drawn depth of a record over the block a square covers, as {@link #heightAt} draws it. */
    public static int drawnSinkAt(short record, int origin) {
        return sunk(record, coveredState(origin), false);
    }

    /**
     * The height a square stands at, drawn (footing false) or stood on (footing true) - the 1.7.10 edition's
     * GhostLogic.heightAt, rule for rule.
     *
     * <p>
     * A slab: its own top less the depth its shape allows - the drawn one, or the collision one for footing - and
     * never below its own floor. Anything else: the block's own top, or the cell's top less the drawn depth if that
     * is lower. <strong>The drawn depth for footing too</strong>, on anything but a slab, which is that edition's
     * code rather than its comment: the comment says snow resting on worn ground in visual mode stays at walking
     * height, the code draws it down into the rut.
     */
    public static double heightAt(short record, int origin, int outline, boolean footing) {
        BlockState covered = coveredState(origin);
        // A data file's boxes: worn from the walked box's top, and never through it.
        DataShape boxes = boxesOf(covered);
        if (boxes != null) return boxes.walkedTop() / 16.0D - sunk(record, covered, footing) / 16.0D;
        SurfaceShape shape = SurfaceShape.of(covered);
        if (shape.isPartial()) {
            double top = SurfaceShape.topOf(shape, covered);
            double floor = SurfaceShape.bottomOf(shape, covered);
            return Math.max(floor, top - sunk(record, covered, footing) / 16.0D);
        }
        return Math.min(topOf(outline), SinkProfile.heightFor(sunk(record, covered, false)));
    }

    /**
     * Where the space a square stands in begins - only ever above nought for an upper slab, or a data file's boxes
     * that stand off the floor. 1.7.10's bottomAt.
     */
    public static double bottomAt(int origin) {
        BlockState covered = coveredState(origin);
        DataShape boxes = boxesOf(covered);
        if (boxes != null) return boxes.floor() / 16.0D;
        SurfaceShape shape = SurfaceShape.of(covered);
        return shape.isPartial() ? SurfaceShape.bottomOf(shape, covered) : 0.0D;
    }

    /**
     * The shape of the block a square stands in for: a data file's first, then its class as SurfaceShape.of decides it
     * (0.9.228).
     */
    public static SurfaceShape coveredShape(int origin) {
        return SurfaceShape.of(coveredState(origin));
    }

    /**
     * The block a square stands in for, or null.
     *
     * <p>
     * Its shape is decided by what class it is, as the 1.7.10 edition decides it (SurfaceShape.of): a slab class is
     * a slab and anything else whole, whatever its thickness. Until 0.9.220 this edition judged by thickness, which
     * wore a half-height block that is not a slab as a slab.
     */
    /**
     * Whether a square standing in for the block at this origin lights its cell other than as the whole block of earth
     * a ghost answers as while it has no block behind it: the block lets light into its cell or on down through it, as
     * a slab, a path or a carpet does. The painter writes the ghost before it files what the square covers, so the
     * engine's check of that write took the light out of such a cell; this says which squares must be asked again.
     * Anything that cannot be asked outside a world is asked again, which costs a check and never a light.
     */
    public static boolean litUnlikeEarth(int origin) {
        BlockState covered = coveredState(origin);
        if (covered == null || covered.getBlock() instanceof BlockGhost) return false;
        try {
            return covered.getLightDampening() < 15
                || covered.propagatesSkylightDown();
        } catch (RuntimeException awkwardBlock) {
            return true;
        }
    }

    private static BlockState coveredState(int origin) {
        if (origin < 0) return null;
        try {
            return Block.stateById(origin);
        } catch (RuntimeException awkwardBlock) {
            return null;
        }
    }

    /**
     * A box from a floor to a top, never of no height.
     *
     * <p>
     * Which both older editions can hand back and this version cannot afford to: a box with no height there is a
     * thin block, and an empty VoxelShape here is an absence - a player would fall through the square rather than
     * stand low in it.
     */
    private static VoxelShape box(double floor, double top) {
        double held = Math.max(floor + (1.0D / 16.0D), top);
        return Shapes.box(0.0D, floor, 0.0D, 1.0D, Math.min(1.0D, held), 1.0D);
    }

    /**
     * How far a record's picture has sunk, in sixteenths.
     *
     * <p>
     * One of the two rules that decide a ghost's height, kept here beside the other so the picture,
     * the outline and the footing are all worked out from one record by one piece of arithmetic. The
     * model asks this and so does the outline; they must never disagree, or a player would aim at a
     * box floating above the ground they can see.
     */
    public static int drawnSink(short record) {
        return drawnSink(record, SurfaceShape.FULL);
    }

    public static int drawnSink(short record, SurfaceShape shape) {
        SurfaceFamily appearance = ErosionState.familyOf(record);
        if (appearance == null || !shows(record)) return 0;
        return SinkProfile.shown(appearance, ErosionState.sinkOf(record), shape);
    }

    /**
     * How far a record's footing has sunk, in sixteenths - nothing at all in visual mode, where the
     * ground is drawn sunk and walked on at full height, because the server says it is.
     *
     * <p>
     * The same rule the server applies to the real block under the same square, in
     * {@code PhysicalDecay.sinkAt}, which is the whole reason it is {@link SinkProfile#collides} on
     * both sides and not something worked out here.
     */
    public static int collisionSink(short record) {
        return collisionSink(record, SurfaceShape.FULL);
    }

    public static int collisionSink(short record, SurfaceShape shape) {
        SurfaceFamily appearance = ErosionState.familyOf(record);
        if (appearance == null || !shows(record)) return 0;
        return SinkProfile.collides(appearance, ErosionState.sinkOf(record), shape);
    }

    /**
     * The outline of the block this ghost covers, in sixteenths, packed floor and top.
     *
     * <p>
     * Asked of that block's own state, through the view the asker was handed, which is how the game asks
     * every block where its edges are. A block that will not answer is taken for a whole cube, which is what
     * every ghost was before shapes were let in.
     */
    public static int outlineAt(BlockGetter world, BlockPos pos, int origin) {
        if (origin < 0) return WHOLE_CUBE;
        try {
            return outlineOf(Block.stateById(origin), world, pos);
        } catch (RuntimeException awkwardBlock) {
            return WHOLE_CUBE;
        }
    }

    /**
     * The outline of a block that is really there, packed the same way.
     *
     * <p>
     * The one rule both sides reach for. A client asks it of the block its ghost is standing in for and a
     * server asks it of the block itself, and because it is one method they cannot come to different answers
     * - which matters more than it sounds: a client that believes the ground is a pixel lower than the server
     * does is a client walking into what the server calls solid, and the server puts it back without a word.
     */
    public static int outlineOf(BlockState state, BlockGetter world, BlockPos pos) {
        if (state == null) return WHOLE_CUBE;
        try {
            // The shape rather than a bounding box, and its bounds rather than the shape itself:
            // what is wanted is the one span a ghost can sink within, and a shape with holes has no
            // such span. An empty shape is a block with no outline at all - a plant, a torch - and
            // is taken for a whole cube, which is what every ghost was before shapes were let in.
            VoxelShape outline = state.getShape(world, pos);
            if (outline == null || outline.isEmpty()) return WHOLE_CUBE;
            AABB box = outline.bounds();
            int floor = clampSixteenths(box.minY, 0);
            int top = clampSixteenths(box.maxY, 16);
            if (top <= floor) return WHOLE_CUBE;
            return (top << 8) | floor;
        } catch (RuntimeException awkwardBlock) {
            return WHOLE_CUBE;
        }
    }

    private static int clampSixteenths(double value, int fallback) {
        if (Double.isNaN(value)) return fallback;
        long rounded = Math.round(value * 16.0D);
        if (rounded < 0L) return 0;
        return rounded > 16L ? 16 : (int) rounded;
    }

    /** The floor of a packed outline, as a fraction of a block. */
    public static float floorOf(int outline) {
        return (outline & 0xFF) / 16F;
    }

    /** The top of a packed outline, as a fraction of a block, before anything has sunk. */
    public static float topOf(int outline) {
        return ((outline >> 8) & 0xFF) / 16F;
    }

    /**
     * Whether snow lies on this square.
     *
     * <p>
     * Asked of the block above through the view the asker was handed, which on a mesher thread is that
     * thread's own snapshot. By material, as the other edition asks it: every snow layer in a pack is made of
     * snow, and a lawn under one shows its snowed flanks rather than its green ones.
     */
    public static boolean snowedAt(BlockGetter world, BlockPos pos) {
        if (world == null || pos.getY() >= com.trmtgtnh.util.Heights.top(world)) return false;
        try {
            com.trmtgtnh.surface.MaterialKind above = com.trmtgtnh.surface.MaterialKind.of(world.getBlockState(pos.above()));
            return above == com.trmtgtnh.surface.MaterialKind.TOP_SNOW
                || above == com.trmtgtnh.surface.MaterialKind.SNOW;
        } catch (RuntimeException awkwardBlock) {
            return false;
        }
    }

    /**
     * Drawn in the cut-out pass, because grass's fringe is a cut-out texture.
     *
     * <p>
     * Vanilla's own grass block does the same, and for the same reason: in the solid pass a texture's holes
     * are drawn as though they were opaque, so the receding fringe would be a grey rectangle rather than a
     * fringe. Every ghost draws in this pass, as every vanilla grass block does, rather than the block
     * choosing a pass per square - which it cannot, since the pass is asked of the state and a ghost's state
     * is the same everywhere.
     *
     * <p>
     * It went unsaid for the whole of this port and the sentence above describes what that looked
     * like exactly: a grey rectangle over each face, with the real fringe as a mottled band along its
     * top edge. The comment claiming the client module did it was written before the client module
     * did, which is the same shape as the three other things this edition had and never called.
     */
    // getRenderLayer is not a block's answer here. Which pass a block draws in is registered on the
    // client at start-up and each loader does it in its own client setup: Forge through
    // ItemBlockRenderTypes.setRenderLayer, which is Forge's patch onto vanilla's class, and Fabric
    // through BlockRenderLayerMap. Cut-out mipped on both, for the reason above.

    /**
     * Not a full cube, because it is not one.
     *
     * <p>
     * Saying otherwise would have the renderer cull the faces of everything beside it, and would
     * have light stop at it. Both of those are wrong for a square with a dip in it, and the second
     * is the one a player notices: a road that darkened its own verges.
     */
    // isFullCube and isOpaqueCube are said once in Properties.noOcclusion now, rather than
    // answered per call. The reason is the older editions': a square with a dip in it must not have
    // the renderer cull its neighbours' faces, and must not stop light - a road that darkened its
    // own verges is the one a player notices.

    /**
     * How much light a neighbour's face keeps where it touches this one: a fifth where this square stands in
     * for a whole block, as that block did, and all of it where the square is hollowed.
     *
     * <p>
     * <strong>{@code noOcclusion()} does not cover this, and that is the trap.</strong> Vanilla
     * decides this number from the <em>collision</em> shape rather than from occlusion -
     * {@code isCollisionShapeFullBlock() ? 0.2F : 1.0F}. Left to that, a sunken square answered a fifth
     * too, and the full blocks round a sunken patch drew dark edges where the worn ground had exposed
     * their sides - which somebody spotted from a screenshot. So this answered all of it, everywhere.
     *
     * <p>
     * <strong>Everywhere was one clause too many.</strong> The 1.7.10 edition answers this through
     * {@code isBlockNormalCube}, which for a ghost is {@code renderAsNormalBlock}, which is {@code !sunken} -
     * and its sunken variant is the hollowed one, chosen once the ground has sunk or from the start when the
     * block covered is short ({@code OverlayPainter.wantedGhost}, {@code shortBase || sink > 0}). So there a
     * worn square that has not sunk shades the corners beside it as the grass it replaced did, and a rut's
     * edge is shaded toward the step. This said otherwise until 0.9.219, when the first yard's close-ups
     * showed sunk earth beside an unsunken square drawn evenly lit here and shaded on 1.7.10; and the comment
     * here said both older editions answered from opacity, "which a ghost already answers no to" - true of
     * the hollowed variant only. See {@link #wholeAt}.
     */
    @Override
    public float getShadeBrightness(BlockState state, BlockGetter level, BlockPos pos) {
        return wholeAt(level, pos) ? WHOLE_SHADE : 1.0F;
    }

    /** The shade a whole ghost gives the corners beside it - vanilla's for a full block. See {@link #wholeAt}. */
    public static final float WHOLE_SHADE = 0.2F;

    /**
     * Whether this square stands in for a whole block: it has not sunk, and the block it covers is neither a
     * partial shape - a slab, a stair - nor short of its cell, as a path or farmland is. The 1.7.10 edition's
     * {@code !(shortBase || sink > 0)}, which picks its hollowed variant. Nothing known about the block
     * covered is 1.7.10's {@code isShort(null)}: not short.
     */
    public static boolean wholeAt(BlockGetter world, BlockPos pos) {
        if (sunkAt(world, pos)) return false;
        int origin = Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        BlockState covered = origin < 0 ? null : Block.stateById(origin);
        if (covered == null || covered.getBlock() instanceof BlockGhost) return true;
        if (SurfaceShape.of(covered)
            .isPartial()) return false;
        try {
            return covered.getShape(world, pos)
                .max(net.minecraft.core.Direction.Axis.Y) >= 0.999D;
        } catch (RuntimeException awkwardBlock) {
            return true;
        }
    }

    /**
     * Whether a face is sturdy - a torch, a lever, a ladder against it: the covered block's answer, read off its own
     * support shape rather than the rut this ghost's collision shape has worn. See {@link GhostInherit#supportShape}
     * (0.9.223).
     */
    @Override
    public VoxelShape getBlockSupportShape(BlockState state, BlockGetter world, BlockPos pos) {
        VoxelShape covered = GhostInherit.supportShape(this, world, pos);
        return covered != null ? covered : super.getBlockSupportShape(state, world, pos);
    }

    /**
     * Whether this square has dropped below the top of the block it stands in for.
     *
     * <p>
     * The question both light answers below turn on, and the one the 1.7.10 edition answers by having
     * a separate sunken variant of every ghost: there {@code isOpaqueCube} is
     * {@code !sunken && !clear && !window}, so a worn-but-unsunken square is a full opaque block and
     * behaves like the one it replaced. One ghost cannot answer that from its state, so it is asked
     * of the position instead.
     */
    private static boolean sunkAt(BlockGetter world, BlockPos pos) {
        if (ErosionState.sinkOf(Client.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ())) <= 0) return false;
        // The record's sink is the chain's step; a block a data file keeps flat ("sinks": false) has not sunk whatever
        // that step says, as its drawn top and its collision say, so it stops light and is lit as unsunk ground (1.7.10's OverlayPainter.wantedGhost and GhostRendering.sunkHere).
        BlockState covered = coveredState(Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ()));
        return covered == null || SurfaceShape.sinks(covered);
    }

    /**
     * Whether this square's top is lit as a sunk top (0.9.223, SunkLight) - the 1.7.10 edition's
     * {@code GhostRendering.litAsSunk}: only sunk ground, so a ghost standing in for a short block that has not sunk
     * keeps the light its block would have had.
     */
    public static boolean litAsSunk(BlockGetter world, BlockPos pos) {
        return sunkAt(world, pos);
    }

    /**
     * Skylight passes through a square that has sunk, as it does a slab, and not through one that
     * has not.
     *
     * <p>
     * Decided from the collision shape by default, and wrong here for the same reason the shade is:
     * a worn square is open to the sky it has sunk away from. Measured before this was written - the
     * cell of a worn square sat one light level below the open air above it, where a slab's cell sits
     * level with it.
     *
     * <p>
     * <strong>This method and the one below it were documented and then not written.</strong> The
     * javadoc above sat in the file with no method under it, and being a block comment it swallowed
     * the javadoc of the next method as well. So the measurement was recorded, the behaviour was
     * described, and the file compiled without either - which is the same fault as every other
     * comment in this port that promised wiring nobody had done.
     *
     * <p>
     * <strong>From 1.21.2 the game no longer asks a block this per square.</strong> Vanilla's question became
     * {@code propagatesSkylightDown(BlockState)}, answered once per state into the state's own fields as the state is
     * built ({@code BlockStateBase.initCache}), with no world and no position, and {@code dynamicShape} no longer stops
     * that. So this is no longer an override: it is the rule, kept here with 1.21.1's signature and body, for whatever
     * asks it per square - the light engine's per-square hook in each loader's module. The per-state answer below is
     * this rule asked of no square.
     */
    public boolean propagatesSkylightDown(BlockState state, BlockGetter world, BlockPos pos) {
        pos = inWorld(world, pos);
        // A worn stair as the stair does, whatever depth its record carries - see getLightBlock (0.9.223).
        BlockState stair = lightStair(Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ()));
        // A state answers this for itself from 1.21.2, with no square: the covered block's own figure.
        if (stair != null) return stair.propagatesSkylightDown();
        if (sunkAt(world, pos)) return true;
        // Otherwise as the block it covers - see coveredFor.
        BlockState covered = coveredFor(world, pos);
        return covered != null && covered.propagatesSkylightDown();
    }

    /**
     * What a ghost state says before any square is asked, which from 1.21.2 is what the game keeps for it: the
     * per-square rule above at a square with nothing recorded - unsunken, nothing known under it - which is the whole
     * block of earth, letting no sky through. 1.21.1 reached the same answer there by the same rule.
     */
    @Override
    protected boolean propagatesSkylightDown(BlockState state) {
        return false;
    }

    /**
     * The block an unsunken square answers light as: the one it covers.
     *
     * <p>
     * "Stops light exactly as the block it stands in for did" is the rule {@link #getLightBlock} states, and
     * until 0.9.219 it was written as fifteen, which is that answer only for a whole block of earth. Two
     * kinds of square it was wrong for:
     * <ul>
     * <li><em>Ice</em>, which the 1.7.10 edition calls clear and gives ice's own figure - {@code clear ?
     * lightOpacityFor(appearance) : 255} - where fifteen made a path across a frozen lake darken the water
     * under it.</li>
     * <li><em>A stair, a slab, a path</em> - anything that stops short of filling its square - whose faces
     * inside the square are lit from the square itself. Vanilla's renderer does that for every face not on
     * the cell's edge, and a square answering fifteen holds no light, so on Forge every worn but unsunken
     * stair in the second yard drew its riser black. The older editions never meet it: 1.7.10's stair
     * stand-in, and every 1.12.2 ghost, take their light from the brightest neighbour, a flag this version
     * does not have. Answering as the stair does lets the light in, as it comes into a stair. A stair is answered
     * before this is reached, as the covered stair itself (0.9.223); a slab and a path come here.</li>
     * </ul>
     *
     * <p>
     * Null when the covered block is not known, which is the whole block of earth - except where the square
     * is worn as ice, which is ice until told otherwise, as that edition's stand-in is.
     */
    /**
     * The stair a square stands in for, or null where it stands in for anything else.
     *
     * <p>
     * The 1.7.10 edition paints a stair stand-in over any covered stair before it asks anything else
     * ({@code ModBlocks.forAppearance}, the shape first), and that stand-in is never sunk, never untinted and never
     * grass's, and stops all light: its record may carry a depth, as every family's does, and nothing about a stair
     * reads
     * it. So the rules that read the depth, the light or the grass treatment ask this first (0.9.222).
     */
    public static BlockState coveredStair(int origin) {
        BlockState covered = coveredState(origin);
        // A real stair a data file has not made something else: vanilla's stair rules this is handed read a
        // stair's own facing, half and shape, which a data file's stair over another block does not carry.
        return covered != null && covered.getBlock() instanceof net.minecraft.world.level.block.StairBlock
            && SurfaceShape.of(covered) == SurfaceShape.STAIR ? covered : null;
    }

    /**
     * The stair a square answers light as: the covered stair, or a data file's stair's stand-in, which stands
     * as a stair whatever its block is; null for anything else.
     */
    public static BlockState lightStair(int origin) {
        BlockState stair = coveredStair(origin);
        return stair != null ? stair : SurfaceShape.stairStandIn(coveredState(origin));
    }

    /**
     * The state vanilla's stair rules should see at a square: the covered stair's own wherever a ghost stands over a
     * stair, and the real state everywhere else - the 1.7.10 edition's {@code GhostStairs.metadataAt}, which puts the
     * stair's own facing and half back at the point of reading (0.9.223). Asked by each loader's {@code
     * MixinStairNeighbours} for every square a stair reads while it decides its corner - on a shape update and as the
     * client predicts a placed stair - so an unworn stair beside a worn one keeps the corner it has beside the real
     * stair, and the client never reshapes it against a block with no facing. One type check for every block in the
     * world that is not a ghost.
     */
    public static BlockState asStairsSee(BlockState real, BlockPos pos) {
        if (real == null || pos == null || !(real.getBlock() instanceof BlockGhost)) return real;
        BlockState covered = coveredStair(Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ()));
        return covered != null ? covered : real;
    }

    /**
     * The square a getter means by a position, in the world's coordinates - which a chunk asking about itself does not
     * use (0.9.225). From 1.18 each chunk keeps the height its sky light falls straight down to
     * ({@code ChunkSkyLightSources}), and it asks the blocks along a column with itself as the getter and the column's
     * place in the chunk, nought to fifteen, as x and z. Every answer a ghost gives by its square is read from the
     * client's records by world position, so asked that way a sunk ghost found no record, answered as the whole block
     * of earth it was, and stopped the sky at its top: the 1.20.1 yard measurement found every sunk cell a level darker
     * than the air above it, lit from beside rather than from above. A chunk answers for its own sixteen columns
     * whichever way it is asked, so this is the same square either way.
     */
    public static BlockPos inWorld(BlockGetter world, BlockPos pos) {
        if (!(world instanceof net.minecraft.world.level.chunk.ChunkAccess chunk) || pos == null) return pos;
        net.minecraft.world.level.ChunkPos at = chunk.getPos();
        return new BlockPos(at.getMinBlockX() + (pos.getX() & 15), pos.getY(), at.getMinBlockZ() + (pos.getZ() & 15));
    }

    static BlockState coveredFor(BlockGetter world, BlockPos pos) {
        int origin = Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        BlockState covered = origin < 0 ? null : Block.stateById(origin);
        if (covered != null && !(covered.getBlock() instanceof BlockGhost)) return covered;
        short record = Client.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ());
        return ErosionState.familyOf(record) == com.trmtgtnh.surface.SurfaceFamily.ICE
            ? net.minecraft.world.level.block.Blocks.ICE.defaultBlockState()
            : null;
    }

    /**
     * How much light this square takes out of what passes through it.
     *
     * <p>
     * All of it until the ground sinks, and none once it has. A worn-but-unsunken square is still a
     * whole block of earth and stops light exactly as the block it stands in for did; letting light
     * through it lit the cell below a road, and caves under one. The 1.7.10 edition gets this from
     * {@code isOpaqueCube}, which its unsunken variants answer yes to.
     *
     * <p>
     * Not left to the default, which reads {@code canOcclude} - said once for the block rather than
     * per square, and no for this one, so every ghost leaked light whatever had happened to it.
     *
     * <p>
     * From 1.21.2 the game asks {@code getLightDampening(BlockState)} once per state, with no square (see
     * {@link #propagatesSkylightDown(BlockState, BlockGetter, BlockPos)}), so this keeps 1.21.1's signature and rule
     * as a method of its own for the per-square hook in each loader's module, and the per-state answer is this rule
     * asked of no square.
     */
    public int getLightBlock(BlockState state, BlockGetter world, BlockPos pos) {
        pos = inWorld(world, pos);
        // A worn stair as the stair it covers does, whatever its family and however deep its record says it is worn:
        // each edition's worn stair lights as that version's real stair does, and the server still holds one. At this version a stair lets light into its cell and stops it
        // by its shape - which the worn stair's own block, BlockGhostStair, occludes with - so light comes through the
        // open half and not the solid back and floor. 0.9.222 stopped all of it, as the 1.7.10 and 1.12.2 stairs do,
        // and
        // lent the cell's faces the brightest light around it; vanilla stairs at both of those versions are opacity
        // 255.
        // A data file's stair too, as its stand-in.
        BlockState stair = lightStair(Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ()));
        // A state answers this for itself from 1.21.2 (getLightBlock became getLightDampening), with no square.
        if (stair != null) return stair.getLightDampening();
        if (sunkAt(world, pos)) return 0;
        // Otherwise as the block it covers - see coveredFor.
        BlockState covered = coveredFor(world, pos);
        return covered == null ? 15 : covered.getLightDampening();
    }

    /**
     * What a ghost state stops before any square is asked, kept by the game from 1.21.2: the rule above at a square
     * with nothing recorded, the whole block of earth, which stops all of it.
     */
    @Override
    protected int getLightDampening(BlockState state) {
        return 15;
    }

    /**
     * How much light a state stops at a square, as a light engine that asks the state alone should be answered: a
     * ghost's own per-square rule ({@link #getLightBlock}), and every other block's state as it is (1.0.2).
     *
     * <p>
     * ScalableLux replaces the game's light engines with Starlight's, which ask {@code getLightDampening()} of the
     * state, so the hooks into the game's engines (MixinGhostBlockLight, MixinGhostSkyLight, MixinGhostSkySources)
     * never run under it and every ghost stopped all light as the whole block of earth: a sunk square held none. Its
     * engines' hooks (MixinGhostLightScalableLux and the sky's and block light's beside it) ask this instead, at the
     * square the engine has set. Not {@code max(1, ...)}: those engines take the larger of one and the answer
     * themselves.
     */
    public static int dampeningAt(BlockState state, BlockGetter world, BlockPos pos) {
        if (!(state.getBlock() instanceof BlockGhost ghost)) return state.getLightDampening();
        SCALABLELUX_ASKED.incrementAndGet();
        return ghost.getLightBlock(state, world, pos);
    }

    /** How many ghost squares ScalableLux's engines asked through {@link #dampeningAt} this session: proof they bound. */
    private static final java.util.concurrent.atomic.AtomicLong SCALABLELUX_ASKED = new java.util.concurrent.atomic.AtomicLong();

    public static long scalableLuxAskedCount() {
        return SCALABLELUX_ASKED.get();
    }

    /**
     * The face a state turns to the light at a square, for a light engine that asks the state alone: a worn stair's own
     * per-square occlusion shape where it occludes and lights by its shape (1.21.1's {@code getFaceOcclusionShape(level,
     * pos, direction)}, as MixinGhostBlockLight's {@code trmt$faceShape} asks it), and every other state's own face
     * (1.0.2). ScalableLux's engines read a worn stair's face of the state, which is the whole block of earth's, so
     * light never came into the stair's cell and every worn stair's riser and lower tread drew dark under it.
     */
    public static VoxelShape faceShapeAt(BlockState state, BlockGetter world, BlockPos pos,
        net.minecraft.core.Direction face) {
        if (state.getBlock() instanceof BlockGhostStair stair && state.canOcclude() && state.useShapeForLightOcclusion()) {
            return stair.getOcclusionShape(state, world, pos)
                .getFaceShape(face);
        }
        return state.getFaceOcclusionShape(face);
    }

    /**
     * What a map with nothing finer to go on paints this square: the material it now is.
     *
     * <p>
     * Everything that draws a map from a block's own answer reads this - the vanilla map item, Xaero's
     * minimap in both its color modes, and anything that cannot read this mod's generated pictures. The
     * 1.7.10 edition answers {@code GhostLogic.mapColor(appearance, untinted)} from the stand-in the
     * square is drawn with: its family's vanilla block's map color, gravel as stone and end stone as
     * sand, and a lawn worn past its turf or drawn untinted as earth. So does this, from the family the
     * record says the square is drawn as - not the covered block's own color, which kept a lawn worn to
     * bare earth painting as darkened grass, and not dirt for every family with nothing recorded under it
     * (0.9.222). Asked of the state at this version, so each loader's mixin asks it on the
     * ghost's behalf.
     *
     * <p>
     * Darkened, which that edition does not do (decided): one darker palette entry, so there
     * is a road on the map rather than only a change of material where one has worn through - see
     * GhostMapColor. With no record there is no family, and null leaves the ghost's own ground color.
     */
    public static MapColor mapColorAt(BlockState state, BlockGetter world, BlockPos pos) {
        MapColor material = materialAt(world, pos);
        return material == null ? null : GhostMapColor.worn(material);
    }

    /**
     * The material a square now is, undarkened, or null where nothing is recorded - the whole of the 1.7.10 edition's
     * answer, which {@link #mapColorAt} darkens (0.9.222). Public for the harness's own check, which says
     * whether a worn square paints this darkened.
     */
    public static MapColor materialAt(BlockGetter world, BlockPos pos) {
        SurfaceFamily family = GhostFamily.familyAt(world, pos);
        if (family == null) return null;
        boolean untinted = drawnUntinted(world, pos, family);
        // A lawn still drawn with its own top is the block it covers on a map (1.0.2, GhostMapColor.lawnOf):
        // worn mycelium is purple, as mycelium is.
        if (family == SurfaceFamily.GRASS && !untinted) {
            int origin = Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
            BlockState covered = origin < 0 ? null : Block.stateById(origin);
            // A stair of turf has the stair stand-in, which answers the family's color.
            if (covered == null || SurfaceShape.of(covered) != SurfaceShape.STAIR) {
                return GhostMapColor.lawnOf(covered, world, pos);
            }
        }
        return GhostMapColor.ofFamily(family, untinted);
    }

    /**
     * Whether this square is drawn as the 1.7.10 edition's untinted grass, whose map color is earth.
     *
     * <p>
     * That edition's untinted stand-in is its hollowed grass, chosen once the ground has sunk or from the start
     * when the covered block is short ({@code OverlayPainter.wantedGhost}, {@code shortBase || sink > 0}, the same
     * question {@link #wholeAt} answers); a covered stair takes the stair stand-in first, which answers
     * {@code mapColor(appearance, false)}, so a worn stair of turf stays turf (0.9.222).
     */
    static boolean drawnUntinted(BlockGetter world, BlockPos pos, SurfaceFamily family) {
        if (family != SurfaceFamily.GRASS) return false;
        int origin = Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        BlockState covered = origin < 0 ? null : Block.stateById(origin);
        if (covered != null && SurfaceShape.of(covered) == SurfaceShape.STAIR) return false;
        return !wholeAt(world, pos);
    }

    /**
     * What a middle-click picks up, which is the block this ghost is standing over.
     *
     * <p>
     * A ghost has no item form of its own and should not: it is a cosmetic block nobody is meant to
     * hold. What it can do is answer with the real ground underneath, which is what a player means by
     * picking a worn square - and it is also what a block-tooltip mod reads to name the thing under
     * the crosshair, so without this a worn square gets no tooltip at all rather than a wrong one.
     *
     * <p>
     * Built from the recorded original rather than from the world, because the state here is the
     * ghost's own. What the record holds is a whole block state id - which is the other edition's
     * one real difference here: there the origin is an id with four bits of metadata beside it, and
     * carrying that arithmetic across produced a pick of air and a worn square with no tooltip.
     */
    // After 1.21.1 (26.1 has it) the game passes whether the pick carries the block's data (a creative pick with the key held); a
    // ghost has none of its own, so the answer is 1.21.1's either way, and the flag is handed on to the fallback.
    @Override
    public ItemStack getCloneItemStack(net.minecraft.world.level.LevelReader world, BlockPos pos, BlockState state,
        boolean includeData) {
        int packed = Client.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        if (packed >= 0) {
            BlockState origin = Block.stateById(packed);
            if (origin != null && origin.getBlock() != this) {
                // One stack of the block itself. The metadata the other edition carries beside
                // it is gone - a block state is a state, and the item it answers to is the item of
                // that block - so damageDropped has nothing left to ask.
                Item item = origin.getBlock()
                    .asItem();
                if (item != null && item != net.minecraft.world.item.Items.AIR) return new ItemStack(item);
            }
        }
        return super.getCloneItemStack(world, pos, state, includeData);
    }

    // What a ghost drops is said once in Properties.noDrops now, rather than by the two methods
    // that said it there. The reason is in the constructor.

    /** Whether this world may hold ghosts at all. Only ever a client's own copy of one. */
    public static boolean paintable(Level world) {
        return world != null && world.isClientSide();
    }

    /** Whether a record says anything is worn here at all. */
    public static boolean shows(short record) {
        return record != ErosionState.NONE && ErosionState.layerOf(record) >= 0;
    }

    /**
     * Whether bone meal used on this square is answered as used, the way a crop answers it (0.9.222).
     *
     * <p>
     * On the client a worn square is this ghost, which is nothing bone meal grows, and the mend itself is the server's
     * -
     * so until 0.9.222 the client answered the click with "nothing happened", the arm did not swing, and the game went
     * on to the off hand and sent a second use at the same block: with bone meal in the main hand and torches or blocks
     * in the other, every click on a worn path mended it and placed a torch or a block against it too. So the client
     * answers for a ghost it holds a record for, as {@link GhostFamily#familyAt} asks, and the game stops there; what
     * is
     * mended and what is spent is still the server's answer, sent back as it always was.
     */
    public static boolean answersBoneMeal(boolean clientSide, boolean ghostHere, short record) {
        return clientSide && ghostHere && shows(record);
    }

    // ------------------------------------------------------------------
    // What the covered block goes on doing
    // ------------------------------------------------------------------

    /**
     * The covered block's own ambient particles, still scattered.
     *
     * <p>
     * Handed straight on. See {@link GhostInherit}, which holds the reasoning and the recursion
     * guard for this and for the collision below.
     */
    @Override
    public void animateTick(BlockState state, Level world, BlockPos pos, net.minecraft.util.RandomSource random) {
        GhostInherit.ambientTick(this, state, world, pos, random);
    }

    /** Whatever the covered block does to something standing inside it, still done. */
    // After 1.21.1 (26.1 has it) the game hands this the effect applier the block's effects go through (fire, freezing and the like
    // are queued on it rather than applied at once) and whether the box was met precisely; both are handed on to the
    // covered block, so it does exactly what it would do itself, as in 1.21.1.
    @Override
    public void entityInside(BlockState state, Level world, BlockPos pos, net.minecraft.world.entity.Entity entity,
        net.minecraft.world.entity.InsideBlockEffectApplier effects, boolean precise) {
        GhostInherit.entityCollided(this, world, pos, state, entity, effects, precise);
    }

    // ------------------------------------------------------------------
    // What the 1.7.10 edition's stand-in per family answers, asked per square (0.9.222)
    //
    // Three of the methods below are Forge's own (IForgeBlock), declared here with the same signature and no
    // @Override, because this module cannot name Forge: on Forge they override its defaults, Forge's own names
    // being left alone by the remapper, and on Fabric nothing calls them - that loader's mixins ask GhostFamily
    // at the same moments instead. The Forge plant question names a Forge type and is the Forge module's
    // MixinGhostSustainsPlant.
    // ------------------------------------------------------------------

    /**
     * The sound of the family this square is worn as - stepping, hitting, breaking and landing all ask this on Forge -
     * where every square sounded like gravel until 0.9.222. The 1.7.10 edition sets it on each stand-in from
     * {@code GhostLogic.stepSoundFor}; see {@link GhostFamily#soundFor}. Forge's
     * {@code IForgeBlock.getSoundType}.
     */
    public SoundType getSoundType(BlockState state, net.minecraft.world.level.LevelReader world, BlockPos pos,
        net.minecraft.world.entity.Entity entity) {
        return GhostFamily.soundFor(GhostFamily.familyAt(world, pos));
    }

    /**
     * What this square looks like to whoever asks with the square in hand: see {@link GhostFamily#appearanceAt}.
     * NeoForge's {@code IBlockExtension}'s and Fabric API's {@code FabricBlock}'s, spelt alike from 26.1, with
     * {@code BlockAndLightGetter}, so one plain method overrides both with nothing here naming a loader.
     * Forge's takes the client's own {@code BlockAndTintGetter}, a type a dedicated server does not have, so its
     * override is the Forge module's client mixin, {@code MixinGhostAppearance}. {@code tools/appearance_sites.py} holds
     * both spellings to each jar.
     */
    public BlockState getAppearance(BlockState state, net.minecraft.world.level.BlockAndLightGetter level, BlockPos pos,
        net.minecraft.core.Direction side, BlockState queryState, BlockPos queryPos) {
        return GhostFamily.appearanceAt(state, level, pos);
    }

    /**
     * How slippery this square is: worn ice is ice to the client that moves its own player, as it is to the server that
     * holds the real ice. Until 0.9.222 it was 0.6 and the two disagreed about where a sliding player ended up. See
     * {@link GhostFamily#slipperinessFor}. Named as Forge's question was up to 1.16.5; Forge and NeoForge
     * now ask {@code getFriction}, which each loader module's {@code MixinGhostFriction} hands to this, and Fabric's
     * mixins ask it where the game reads a block's friction.
     */
    public float getSlipperiness(BlockState state, net.minecraft.world.level.LevelReader world, BlockPos pos,
        net.minecraft.world.entity.Entity entity) {
        return GhostFamily.slipperinessAt(this, world, pos);
    }

    /**
     * The covered block's break speed, its hardness and the player's tool and all, so ground a pack gates behind a
     * better pick does not break early on the client and snap back, and an unbreakable block stays unbreakable.
     * Vanilla's
     * own question, so one answer serves both loaders. See {@link GhostInherit#destroyProgress}.
     */
    @Override
    public float getDestroyProgress(BlockState state, net.minecraft.world.entity.player.Player player,
        BlockGetter world, BlockPos pos) {
        float covered = GhostInherit.destroyProgress(this, player, world, pos);
        return Float.isNaN(covered) ? super.getDestroyProgress(state, player, world, pos) : covered;
    }

    /**
     * Lets the game spawn the hitting dust, the square's family held for its picture - false, so nothing here
     * replaces the game's own placement, as the 1.7.10 edition's {@code addHitEffects} does. Handed to
     * Forge and NeoForge as the ghost's client extensions (Forge's {@code GhostDustForge}, NeoForge's client setup);
     * on Fabric MixinGhostDust holds at the same moment. The dust asks tint slot
     * nought with the real world in hand, which answers the square's own color for every caller since 0.9.223; its
     * picture is the family's, side by side, through the hold (client.model.GhostDust).
     *
     * <p>
     * Handed the square from 26.3, where it was handed the hit and read the square from it: NeoForge 26.3's client
     * extensions ask with the square and the face, and Forge 66's with the face alone, so Forge's MixinGhostHitDust
     * asks this with the square at the head of ClientLevel.addBreakingBlockEffects, where Forge asks its extension.
     */
    public boolean addHitEffects(BlockState state, Level world, BlockPos pos,
        net.minecraft.client.particle.ParticleEngine manager) {
        Client.holdDust(world, pos);
        return false;
    }

    /** The breaking dust, the same way, through the same client extensions. */
    public boolean addDestroyEffects(BlockState state, Level world, BlockPos pos,
        net.minecraft.client.particle.ParticleEngine manager) {
        Client.holdDust(world, pos);
        return false;
    }

    /**
     * And the dust kicked up running across it, the same way - the 1.7.10 edition's sprinting dust takes the ghost's
     * icon as its breaking dust does (0.9.223). Forge's {@code IForgeBlock.addRunningEffects}, asked on both
     * sides; only a client holds. On Fabric MixinGhostSprintDust holds at the same moment.
     */
    public boolean addRunningEffects(BlockState state, Level world, BlockPos pos,
        net.minecraft.world.entity.Entity entity) {
        if (world != null && world.isClientSide()) Client.holdDust(world, pos);
        return false;
    }
}
