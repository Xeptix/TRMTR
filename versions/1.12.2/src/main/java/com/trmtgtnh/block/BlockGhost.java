package com.trmtgtnh.block;

import javax.annotation.Nullable;

import net.minecraft.block.Block;
import net.minecraft.block.material.MapColor;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.BlockStateContainer;
import net.minecraft.block.state.IBlockState;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraft.world.World;
import net.minecraftforge.common.property.ExtendedBlockState;
import net.minecraftforge.common.property.IExtendedBlockState;
import net.minecraftforge.common.property.IUnlistedProperty;

import com.trmtgtnh.Trmt;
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

    /** This square's whole record, as the client holds it, worked out at render time and never stored. */
    public static final IUnlistedProperty<Integer> RECORD = number("record");

    /**
     * What the ghost is standing over, as the id of that block state, or -1 where nothing is remembered.
     *
     * <p>
     * The model needs it to find this surface's own wear set - a granite road wears in granite's pixels, not
     * stone's - and it is handed a state, never a place, so the place's answer has to travel inside the state.
     */
    public static final IUnlistedProperty<Integer> ORIGIN = number("origin");

    /**
     * Which way round this square's wear pattern is turned, 0 to 3, worked out from its position and its depth.
     * A path laid in a line would otherwise repeat one picture square after square.
     */
    public static final IUnlistedProperty<Integer> ROTATION = number("rotation");

    /**
     * The turn the receding grass fringe takes, which is the position's own without the depth folded in.
     * The other edition asks for it that way, and a fringe that changed as the ground sank would crawl.
     */
    public static final IUnlistedProperty<Integer> FRINGE_TURN = number("fringe_turn");

    /**
     * The turn the game itself gives the unworn block at this square, kept for the square's top before it first sinks
     * while client.wearTurnStart matches the game (0.9.229, "When the turn starts"); nought otherwise. Read here, the
     * last place that knows where the square is, by the client proxy from the block's own model.
     */
    public static final IUnlistedProperty<Integer> GAME_TURN = number("game_turn");

    /** Whether snow lies on this square, which decides what a lawn shows on its flanks. */
    public static final IUnlistedProperty<Integer> SNOWED = number("snowed");

    /**
     * The outline of the block this ghost stands in for, in sixteenths: its floor in the low byte and its
     * top in the high one.
     *
     * <p>
     * A ghost is not always a cube. A slab is half of one, resting on the floor or hung from the ceiling; a
     * grass path is a whole one a pixel short. Drawing every ghost as a cube put a path a pixel above the
     * ground it covers and made a slab a block. The other edition keeps a separate ghost block for each
     * shape; here one ghost carries the shape it is standing in for, read off the block itself.
     */
    public static final IUnlistedProperty<Integer> OUTLINE = number("outline");

    /** A whole cube, which is what a ghost stands in for unless the block it covers says otherwise. */
    public static final int WHOLE_CUBE = 16 << 8;

    /**
     * The shape of the stair this ghost stands in for, packed, or -1 for every other block.
     *
     * <p>
     * A shape rather than a height, which is why it is a property of its own and not part of
     * {@link #OUTLINE}: every other ghost is a box over the whole cell and is described by where its
     * floor and its top are, and a stair is neither.
     *
     * <p>
     * <strong>Packed by this class rather than carried as a state id, because a state id would lose
     * exactly the part that matters.</strong> A stair's metadata holds its facing and its half; which
     * of the five shapes it is - straight, or one of the four corners - is not stored at all but
     * worked out from its neighbours every time it is asked, by {@code getActualState}. Round-tripping
     * through {@code Block.getStateId} would therefore hand the model a state whose shape had reverted
     * to straight, and every corner stair in a staircase would draw as though it were not one. See
     * {@link #stairCodeAt}, which asks the block for its actual state and packs what that answers.
     */
    public static final IUnlistedProperty<Integer> STAIR = number("stair");

    /**
     * Where the square is, as {@code BlockPos.toLong} (0.9.229): what trmtr-api's render hook hands a plugin as
     * its {@code x}, {@code y} and {@code z}, and the key the model keeps one block's hooked drawing under while the
     * renderer asks it face by face. The model is handed a state and nothing else, so it travels as the record does.
     */
    public static final IUnlistedProperty<Long> POS = new IUnlistedProperty<Long>() {

        @Override
        public String getName() {
            return "pos";
        }

        @Override
        public boolean isValid(Long value) {
            return value != null;
        }

        @Override
        public Class<Long> getType() {
            return Long.class;
        }

        @Override
        public String valueToString(Long value) {
            return String.valueOf(value);
        }
    };

    /**
     * The light over the square, packed as the game packs it, read only while a plugin's render hook is registered:
     * {@code WearDraw.light()}, which the model, handed no world, cannot ask for itself.
     */
    public static final IUnlistedProperty<Integer> HOOK_LIGHT = number("hook_light");

    /**
     * The square's one color, as tint slot nought gives it, read only while a plugin's render hook is registered:
     * {@code WearDraw.tint}, for the same reason.
     */
    public static final IUnlistedProperty<Integer> HOOK_TINT = number("hook_tint");

    /**
     * Whether the game draws the square's face toward the cell above, 1 or 0, read only while a plugin's render hook is
     * registered (0.9.229): what a quad filed under that face needs (ApiDraw, "Light"), for the same reason.
     */
    public static final IUnlistedProperty<Integer> HOOK_OPEN = number("hook_open");

    private static IUnlistedProperty<Integer> number(final String name) {
        return new IUnlistedProperty<Integer>() {

            @Override
            public String getName() {
                return name;
            }

            @Override
            public boolean isValid(Integer value) {
                return value != null;
            }

            @Override
            public Class<Integer> getType() {
                return Integer.class;
            }

            @Override
            public String valueToString(Integer value) {
                return String.valueOf(value);
            }
        };
    }

    public BlockGhost() {
        super(Material.GROUND);
        setTranslationKey("trmtgtnh.ghost");
        setRegistryName("trmtgtnh", "ghost_grass");
        setHardness(0.6F);
        // As opaque to light as the ground it covers, which is what the other edition does and for the
        // same two reasons. Painting a ghost is then no change at all as far as lighting is concerned,
        // so the world does not recompute light at every square painted - a light update per block
        // is what flying into a well-worn area would otherwise cost. And sunlight does not start
        // leaking down through a road into the ground beneath it.
        setLightOpacity(255);
        // And lit from its neighbours, because its own cell is opaque and therefore dark: a top drawn
        // below the top of that cell would take the cell's own light and come out black. Vanilla
        // does exactly this for its two blocks of the same shape, farmland and the grass path - but in
        // a loop that runs over its own blocks before any mod has registered one, so a block added
        // later has to say so itself. Set for the block, because the game asks it of the state; worn clear ice, which
        // the 1.7.10 edition lights from its own cell, is answered per square where the game reads it - see
        // litFromNeighboursAt (0.9.222).
        this.useNeighborBrightness = true;
        // No creative tab and no item form. A ghost is not a thing anybody may hold: it exists for
        // the length of one client's opinion about one square, and an item that placed one would be
        // placing a lie into a real world.
        setCreativeTab(null);
    }

    /**
     * How brightly this square glows: whatever it has been lit with, or whatever the block it covers
     * gives off, whichever is brighter.
     *
     * <p>
     * The only block method here that both sides genuinely call: light propagation asks it, and a
     * chunk mesh asks it again for the brightness it bakes. {@link GhostLight} settles which side is
     * asking.
     *
     * <p>
     * The covered block's own glow is asked of its state rather than of the world. Through the world it
     * would be asked of whatever stands at this position - which is this ghost, asking itself. The other
     * edition has to take the same care for the same reason; here the state is simply to hand, turned
     * back from the id the painter kept.
     */
    @Override
    public int getLightValue(IBlockState state, IBlockAccess world, BlockPos pos) {
        int lit = GhostLight.levelAt(world, pos.getX(), pos.getY(), pos.getZ());
        int origin = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        int covered = 0;
        if (origin >= 0) {
            try {
                covered = Block.getStateById(origin)
                    .getLightValue();
            } catch (RuntimeException awkwardBlock) {
                covered = 0;
            }
        }
        return lit > covered ? lit : covered;
    }

    @Override
    protected BlockStateContainer createBlockState() {
        return new ExtendedBlockState(
            this,
            new net.minecraft.block.properties.IProperty[0],
            new IUnlistedProperty[] { RECORD, ORIGIN, ROTATION, GAME_TURN, FRINGE_TURN, SNOWED, OUTLINE, STAIR, POS, HOOK_LIGHT,
                HOOK_TINT, HOOK_OPEN });
    }

    /**
     * Tells the model this square's record.
     *
     * <p>
     * Called by the chunk mesher, on its own thread, once per block per rebuild. The client's cache is
     * built for exactly this - lock-free reads from mesher threads, each chunk's overlay replaced whole
     * and never written in place - so a rebuild that races a packet draws the old picture or the new
     * one, never half of each.
     */
    @Override
    public IBlockState getExtendedState(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (!(state instanceof IExtendedBlockState)) return state;
        short record = Trmt.proxy.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ());
        int origin = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        // Salted by depth, as the other edition's top face is, so a rut does not replay its first run's turns at
        // every pixel it sinks.
        int rotation = com.trmtgtnh.erosion.Rotations.forPosition(pos.getX(), pos.getZ(), ErosionState.sinkOf(record));
        // The square's picture moves while it is on the ground near the player, and this is the last place that knows
        // where the square is (0.9.221, SeenPictures).
        Trmt.proxy.ghostDrawn(record, origin, rotation, pos.getX(), pos.getY(), pos.getZ());
        IExtendedBlockState told = (IExtendedBlockState) state;
        // What trmtr-api's render hook hands a plugin and the model cannot read for itself, only while one is
        // registered, so a pack without one pays one volatile read a square.
        if (com.trmtgtnh.apiload.ApiLoad.host()
            .draws()) {
            told = told.withProperty(POS, Long.valueOf(pos.toLong()))
                .withProperty(HOOK_LIGHT, Integer.valueOf(world.getCombinedLight(pos.up(), 0)))
                .withProperty(HOOK_TINT, Integer.valueOf(hookTint(state, world, pos)))
                .withProperty(
                    HOOK_OPEN,
                    Integer.valueOf(state.shouldSideBeRendered(world, pos, net.minecraft.util.EnumFacing.UP) ? 1 : 0));
        }
        return told.withProperty(RECORD, Integer.valueOf(record))
            .withProperty(ORIGIN, Integer.valueOf(origin))
            .withProperty(ROTATION, Integer.valueOf(rotation))
            .withProperty(
                GAME_TURN,
                Integer.valueOf(Trmt.proxy.gameTurnAt(record, origin, pos.getX(), pos.getY(), pos.getZ())))
            .withProperty(
                FRINGE_TURN,
                Integer.valueOf(com.trmtgtnh.erosion.Rotations.forPosition(pos.getX(), pos.getZ())))
            .withProperty(SNOWED, Integer.valueOf(snowedAt(world, pos) ? 1 : 0))
            .withProperty(OUTLINE, Integer.valueOf(outlineAt(world, pos, origin)))
            // Here rather than in the model, because this is the last place with a world to ask: a
            // stair's shape is decided by its neighbours and the model is handed a state and nothing
            // else. See STAIR.
            .withProperty(STAIR, Integer.valueOf(stairCodeAt(world, pos, origin)));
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
    @Nullable
    public AxisAlignedBB getCollisionBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        // A stair is not one box, so the single-box question has vanilla's own answer for a stair -
        // the whole cell - and the shape is given in addCollisionBoxToList, which is where vanilla
        // gives it too.
        int origin = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        if (stairCodeAt(world, pos, origin) >= 0) {
            return FULL_BLOCK_AABB;
        }
        // A data file's boxes before the block's own footing: the file says what shape the block is, and the
        // server's PhysicalDecay.boxAt asks them first as well. One box round them all here; collision proper takes
        // them one by one in addCollisionBoxToList.
        if (boxesOf(origin) != null) {
            return solidBox(Trmt.proxy.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ()), origin);
        }
        // A block narrower than its own square keeps its own footing, worn or not - see
        // GhostInherit.ownFootingAt. Wear is a height off the top of a full cell, which is the wrong
        // shape for a pad that only covers part of one: handing back a full cell over a cloud turns
        // a block you fall through into a block you stand on.
        AxisAlignedBB own = GhostInherit.ownFootingAt(world, pos, origin);
        if (own != GhostInherit.ORDINARY) return own;
        return solidBox(Trmt.proxy.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ()), origin);
    }

    /**
     * The shape a stair is actually walked on, box by box.
     *
     * <p>
     * The one question whose answer cannot be a single box, and the reason a stair needed anything
     * beyond a height at all. Vanilla's stair gives its shape here and nowhere else; a ghost standing
     * in for one has to do the same, or a player would walk up an invisible ramp and stand inside the
     * step they can see.
     */
    @Override
    public void addCollisionBoxToList(IBlockState state, World world, BlockPos pos, AxisAlignedBB entityBox,
        java.util.List<AxisAlignedBB> colliding, @Nullable net.minecraft.entity.Entity entity, boolean actual) {
        int origin = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        // A data file's boxes collide one by one, as the server's PhysicalDecay.boxesAt gives them, the walked ones
        // sunk by the collision depth; everything else keeps its one box.
        double[][] boxes = boxesAt(Trmt.proxy.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ()), origin, true);
        if (boxes != null) {
            for (double[] box : boxes) {
                addCollisionBoxToList(
                    pos,
                    entityBox,
                    colliding,
                    new AxisAlignedBB(box[0], box[1], box[2], box[3], box[4], box[5]));
            }
            return;
        }
        int stair = stairCodeAt(world, pos, origin);
        if (stair < 0) {
            super.addCollisionBoxToList(state, world, pos, entityBox, colliding, entity, actual);
            return;
        }
        for (AxisAlignedBB box : stairBoxes(stair)) {
            addCollisionBoxToList(pos, entityBox, colliding, box);
        }
    }

    /**
     * The outline, which follows the footing rather than the picture - the 1.7.10 edition's GhostLogic.outlineBox,
     * "Selection follows collision, not the visuals".
     *
     * <p> In visual mode the two differ: the ground is drawn sunk and walked on at full height, and the box a
     * player aims at is the one they stand on. Until 0.9.220 this edition outlined the picture instead; it now
     * follows the other edition's rule. Never nothing, which collision may be - a block you walk through says so
     * with no box at all, and an outline is drawn from whatever it is handed: then the covered block's own box,
     * which is what is really there and what was being pointed at, and failing that the whole cell.
     */
    @Override
    public AxisAlignedBB getBoundingBox(IBlockState state, IBlockAccess world, BlockPos pos) {
        // As vanilla's own stair does: the box a player aims at is the whole cell, however the steps
        // are cut. Fine-grained outlines on stairs are a later version's idea and copying one here
        // would make a worn stair the only stair in the world that aims differently.
        int origin = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        if (stairCodeAt(world, pos, origin) >= 0) {
            return FULL_BLOCK_AABB;
        }
        // Round a data file's boxes, before the block's own footing, as the collision asks them.
        if (boxesOf(origin) != null) {
            return solidBox(Trmt.proxy.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ()), origin);
        }
        AxisAlignedBB own = GhostInherit.ownFootingAt(world, pos, origin);
        AxisAlignedBB solid = own != GhostInherit.ORDINARY ? own
            : solidBox(Trmt.proxy.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ()), origin);
        if (solid != null) return solid;
        IBlockState covered = coveredState(origin);
        if (covered != null) {
            try {
                AxisAlignedBB mine = covered.getBoundingBox(world, pos);
                if (mine != null) return mine;
            } catch (RuntimeException awkwardBlock) {
                // An outline in the wrong place is a smaller fault than none; the whole cell below.
            }
        }
        return FULL_BLOCK_AABB;
    }

    /**
     * The box a worn square is stood on - the 1.7.10 edition's GhostLogic.solidBox, rule for rule.
     *
     * <p> A slab wears from its own top, by the collision depth its shape allows, and stops at its own floor.
     * Anything else is a full cell less the collision depth, measured from the top of the cell, not from the top
     * of the block - which is the same thing for a whole cube, and for a block already short means its first pixel
     * of wear goes into its own shortfall. Until 0.9.220 this edition took every depth off the block's own top, a
     * pixel deeper for a short block; it now follows the other edition's rule.
     */
    static AxisAlignedBB solidBox(short record, int origin) {
        IBlockState covered = coveredState(origin);
        Block block = blockOf(covered);
        int meta = metaOf(covered);
        // A data file's boxes: one box round them all, the walked ones sunk by the collision depth, as the
        // server's PhysicalDecay.boxAt builds it from the same shape.
        DataShape boxes = boxesOf(block, meta);
        if (boxes != null) {
            double[] round = boxes.outline(sunk(record, block, meta, true));
            return new AxisAlignedBB(round[0], round[1], round[2], round[3], round[4], round[5]);
        }
        // A data file's shape first, then the class, and the depth held by it (SurfaceShape.sunk).
        SurfaceShape shape = SurfaceShape.of(block, meta);
        if (shape.isPartial()) {
            double floor = SurfaceShape.bottomOf(shape, covered);
            double top = SurfaceShape.topOf(shape, covered);
            return new AxisAlignedBB(
                0.0D,
                floor,
                0.0D,
                1.0D,
                Math.max(floor, top - sunk(record, block, meta, true) / 16.0D),
                1.0D);
        }
        // Never above the block's own top, as the server's box is not: worn soul sand keeps its 14 pixels, so a
        // player stands in its cell and the soul sand's slow reaches them through GhostInherit.entityCollided.
        double height = Math.min(
            SinkProfile.heightFor(sunk(record, block, meta, true)),
            GhostInherit.ownTopAt(covered, null, BlockPos.ORIGIN));
        return new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, height, 1.0D);
    }

    /**
     * The boxes worn ground over a data file's boxes is drawn ({@code footing} false) or stood on as, in block units
     * from the block's corner, or null where the covered block has none: the walked boxes' tops lowered by the depth,
     * the rest as the file gives them. The 1.7.10 edition's {@code GhostLogic.boxesAt}; the same boxes the server's
     * {@code PhysicalDecay.boxesAt} builds.
     */
    public static double[][] boxesAt(short record, int origin, boolean footing) {
        IBlockState covered = coveredState(origin);
        Block block = blockOf(covered);
        int meta = metaOf(covered);
        DataShape boxes = boxesOf(block, meta);
        if (boxes == null) return null;
        return boxes.boxesSunk(sunk(record, block, meta, footing));
    }

    /** The boxes a data file gives the block a square covers, or null where its shape is anything but boxes. */
    public static DataShape boxesOf(int origin) {
        IBlockState covered = coveredState(origin);
        return boxesOf(blockOf(covered), metaOf(covered));
    }

    private static DataShape boxesOf(Block block, int meta) {
        DataShape data = com.trmtgtnh.surface.SurfaceRegistry.shapeOf(block, meta);
        return data != null && data.kind == DataShape.BOXES ? data : null;
    }

    /**
     * How far a record has sunk at the block it covers, drawn or ({@code collision}) stood on: the family's depth for
     * the shape, held by the block's data shape - nothing for {@code "sinks": false}, no deeper than its
     * {@code maxSinkPixels}, a pixel short of its walked box. The one number the server's
     * {@code PhysicalDecay.sinkAt} takes as well, through the same {@code SurfaceShape.sunk}.
     */
    static int sunk(short record, Block block, int meta, boolean collision) {
        SurfaceFamily appearance = ErosionState.familyOf(record);
        if (appearance == null || !shows(record)) return 0;
        return SurfaceShape.sunk(appearance, ErosionState.sinkOf(record), block, meta, collision);
    }

    /** The drawn depth of a record over the block a square covers, as {@link #heightAt} draws it. */
    public static int drawnSinkAt(short record, int origin) {
        IBlockState covered = coveredState(origin);
        return sunk(record, blockOf(covered), metaOf(covered), false);
    }

    private static Block blockOf(@Nullable IBlockState covered) {
        return covered == null ? null : covered.getBlock();
    }

    private static int metaOf(@Nullable IBlockState covered) {
        if (covered == null) return 0;
        try {
            return covered.getBlock()
                .getMetaFromState(covered);
        } catch (RuntimeException awkwardBlock) {
            return 0;
        }
    }

    /**
     * The height a square stands at, drawn (footing false) or stood on (footing true) - the 1.7.10 edition's
     * GhostLogic.heightAt, rule for rule.
     *
     * <p> A slab: its own top less the depth its shape allows - the drawn one, or the collision one for footing -
     * and never below its own floor. Anything else: the block's own top, or the cell's top less the drawn depth if
     * that is lower. <strong>The drawn depth for footing too</strong>, on anything but a slab, which is that
     * edition's code rather than its comment: snow resting on worn ground in visual mode comes down into the drawn
     * rut, as that edition's code does.
     */
    public static double heightAt(short record, int origin, int outline, boolean footing) {
        IBlockState covered = coveredState(origin);
        Block block = blockOf(covered);
        int meta = metaOf(covered);
        // A data file's boxes: worn from the walked box's top, and never through it.
        DataShape boxes = boxesOf(block, meta);
        if (boxes != null) return boxes.walkedTop() / 16.0D - sunk(record, block, meta, footing) / 16.0D;
        SurfaceShape shape = SurfaceShape.of(block, meta);
        if (shape.isPartial()) {
            double top = SurfaceShape.topOf(shape, covered);
            double floor = SurfaceShape.bottomOf(shape, covered);
            return Math.max(floor, top - sunk(record, block, meta, footing) / 16.0D);
        }
        return Math.min(topOf(outline), SinkProfile.heightFor(sunk(record, block, meta, false)));
    }

    /**
     * Where the space a square stands in begins - only ever above nought for an upper slab, or a data file's boxes
     * that stand off the floor. 1.7.10's bottomAt.
     */
    public static double bottomAt(int origin) {
        IBlockState covered = coveredState(origin);
        Block block = blockOf(covered);
        int meta = metaOf(covered);
        DataShape boxes = boxesOf(block, meta);
        if (boxes != null) return boxes.floor() / 16.0D;
        SurfaceShape shape = SurfaceShape.of(block, meta);
        return shape.isPartial() ? SurfaceShape.bottomOf(shape, covered) : 0.0D;
    }

    /**
     * The block a square stands in for, or null.
     *
     * <p> Its shape is decided by what class it is, as the 1.7.10 edition decides it (SurfaceShape.of): a slab
     * class is a slab and anything else whole, whatever its thickness. Until 0.9.220 this edition judged by
     * thickness, which wore a half-height block that is not a slab as a slab; it now follows the other edition's
     * rule.
     */
    private static IBlockState coveredState(int origin) {
        if (origin < 0) return null;
        try {
            return Block.getStateById(origin);
        } catch (RuntimeException awkwardBlock) {
            return null;
        }
    }

    /**
     * The shape of the block a square stands in for: a data file's first, then its class as SurfaceShape.of decides it
     * (0.9.228).
     */
    public static SurfaceShape coveredShape(int origin) {
        IBlockState covered = coveredState(origin);
        return SurfaceShape.of(blockOf(covered), metaOf(covered));
    }

    // ------------------------------------------------------------------
    // Stairs
    // ------------------------------------------------------------------

    /**
     * The shape of the stair this ghost stands in for, packed, or -1 for every other block.
     *
     * <p>
     * Two bits of facing, one of half, three of shape - the whole of what decides a stair's geometry,
     * and all of it read from the block's <em>actual</em> state rather than its stored one, because
     * which of the five shapes a stair is comes from its neighbours and is not in its metadata at all.
     *
     * <p>
     * A worn stair keeps the stair's own shape and does not sink. A stair fuses what it looks like and
     * what it collides as into one answer, so a dip in the picture would be a dip the server has not
     * got, and the server would spend every tick pushing whoever stood in it back out of ground it
     * believes is solid. The 1.7.10 edition reached that from the other direction, by extending
     * vanilla's stair block and finding the two could not be separated there either.
     */
    public static int stairCodeAt(IBlockAccess world, BlockPos pos, int origin) {
        if (origin < 0 || world == null) return -1;
        try {
            IBlockState stored = Block.getStateById(origin);
            // A data file's shape first: a data "full" on a stair is a cube, and a data "stair" on a block
            // that is not one reads its metadata as a stair's.
            if (SurfaceShape.of(stored.getBlock(), metaOf(stored)) != SurfaceShape.STAIR) return -1;
            if (!(stored.getBlock() instanceof net.minecraft.block.BlockStairs)) return stairCodeOfMeta(metaOf(stored));
            IBlockState actual = stored.getBlock()
                .getActualState(stored, world, pos);
            int facing = ((net.minecraft.util.EnumFacing) actual.getValue(net.minecraft.block.BlockStairs.FACING))
                .getHorizontalIndex();
            boolean top = actual.getValue(net.minecraft.block.BlockStairs.HALF)
                == net.minecraft.block.BlockStairs.EnumHalf.TOP;
            int shape = ((net.minecraft.block.BlockStairs.EnumShape) actual
                .getValue(net.minecraft.block.BlockStairs.SHAPE)).ordinal();
            return (facing & 3) | (top ? 4 : 0) | (shape << 3);
        } catch (RuntimeException awkwardBlock) {
            // A block that answers to being a stair without carrying a stair's properties. It gets
            // drawn as a cube rather than crashing a chunk rebuild.
            return -1;
        }
    }

    /**
     * A data file's stair over a block that is not a stair (the 1.7.10 edition's choice: a stair stand-in
     * reading the origin's metadata as a stair's), packed as {@link #stairCodeAt} packs one: the facing and half
     * 1.12.2's own {@code BlockStairs.getStateFromMeta} reads from those bits, and the straight shape, since the
     * corner a stair turns comes from its neighbours' stair properties, which such a block has none of.
     */
    static int stairCodeOfMeta(int meta) {
        int facing = net.minecraft.util.EnumFacing.byIndex(5 - (meta & 3))
            .getHorizontalIndex();
        boolean top = (meta & 4) != 0;
        return (facing & 3) | (top ? 4 : 0) | (net.minecraft.block.BlockStairs.EnumShape.STRAIGHT.ordinal() << 3);
    }

    /**
     * The boxes a stair's shape is made of, in the cell's own frame.
     *
     * <p>
     * <strong>A port of vanilla's own {@code BlockStairs.getCollisionBoxList}, which is private and
     * takes a state this cannot hand it.</strong> The model is given a state and no world, and a
     * stair's shape has to be worked out from its neighbours, so the shape is settled once where there
     * is a world - {@link #stairCodeAt} - and turned back into boxes here. The eighteen boxes below
     * are vanilla's, with vanilla's names, so the two can be read side by side; the apparent
     * inversions are vanilla's too, and they are not mistakes - a stair whose half is TOP has its slab
     * across the top of the cell and its step in the <em>bottom</em> half, which is why the top half
     * asks for the boxes named BOT.
     *
     * <p>
     * One answer serves the collision box, the outline a player aims at and the boxes the model draws,
     * which is what keeps the three agreeing. The 1.16.5 edition gets the same list from
     * {@code VoxelShape.toAabbs}, which is the same geometry by a shorter road.
     */
    public static java.util.List<AxisAlignedBB> stairBoxes(int code) {
        java.util.List<AxisAlignedBB> boxes = new java.util.ArrayList<AxisAlignedBB>(3);
        if (code < 0) return boxes;

        boolean top = (code & 4) != 0;
        net.minecraft.util.EnumFacing facing = net.minecraft.util.EnumFacing.byHorizontalIndex(code & 3);
        net.minecraft.block.BlockStairs.EnumShape[] shapes = net.minecraft.block.BlockStairs.EnumShape.values();
        int which = code >> 3;
        net.minecraft.block.BlockStairs.EnumShape shape = which >= 0 && which < shapes.length ? shapes[which]
            : net.minecraft.block.BlockStairs.EnumShape.STRAIGHT;

        boxes.add(top ? AABB_SLAB_TOP : AABB_SLAB_BOTTOM);
        if (shape == net.minecraft.block.BlockStairs.EnumShape.STRAIGHT
            || shape == net.minecraft.block.BlockStairs.EnumShape.INNER_LEFT
            || shape == net.minecraft.block.BlockStairs.EnumShape.INNER_RIGHT) {
            boxes.add(stairQuarter(top, facing));
        }
        if (shape != net.minecraft.block.BlockStairs.EnumShape.STRAIGHT) {
            boxes.add(stairEighth(top, facing, shape));
        }
        return boxes;
    }

    /** A quarter of a block - two eighth-size cubes back to back. In every shape but the outer ones. */
    private static AxisAlignedBB stairQuarter(boolean top, net.minecraft.util.EnumFacing facing) {
        switch (facing) {
            case SOUTH:
                return top ? AABB_QTR_BOT_SOUTH : AABB_QTR_TOP_SOUTH;
            case WEST:
                return top ? AABB_QTR_BOT_WEST : AABB_QTR_TOP_WEST;
            case EAST:
                return top ? AABB_QTR_BOT_EAST : AABB_QTR_TOP_EAST;
            case NORTH:
            default:
                return top ? AABB_QTR_BOT_NORTH : AABB_QTR_TOP_NORTH;
        }
    }

    /** An eighth of a block - all three dimensions halved. In every shape but straight. */
    private static AxisAlignedBB stairEighth(boolean top, net.minecraft.util.EnumFacing facing,
        net.minecraft.block.BlockStairs.EnumShape shape) {
        net.minecraft.util.EnumFacing corner;
        switch (shape) {
            case OUTER_RIGHT:
                corner = facing.rotateY();
                break;
            case INNER_RIGHT:
                corner = facing.getOpposite();
                break;
            case INNER_LEFT:
                corner = facing.rotateYCCW();
                break;
            case OUTER_LEFT:
            default:
                corner = facing;
                break;
        }
        switch (corner) {
            case SOUTH:
                return top ? AABB_OCT_BOT_SE : AABB_OCT_TOP_SE;
            case WEST:
                return top ? AABB_OCT_BOT_SW : AABB_OCT_TOP_SW;
            case EAST:
                return top ? AABB_OCT_BOT_NE : AABB_OCT_TOP_NE;
            case NORTH:
            default:
                return top ? AABB_OCT_BOT_NW : AABB_OCT_TOP_NW;
        }
    }

    // ------------------------------------------------------------------
    // Which pass a ghost draws in
    // ------------------------------------------------------------------

    /**
     * The pass the block this ghost stands in for draws in, which is the pass the ghost draws in.
     *
     * <p>
     * <strong>One ghost standing in for everything has to answer this per position, and a block's
     * pass is asked of the block rather than of the position.</strong> The 1.7.10 edition has no such
     * problem: it registers a ghost block per family and variant - a clear one, a window one - and
     * each simply answers for itself. Here the pass is declared once for the single ghost, and the
     * only thing that varies per square is which quads are handed over, so the ghost offers itself to
     * every pass a covered block might use and the model hands back nothing in the passes that are
     * not this square's.
     *
     * <p>
     * Without it every ghost drew in the cut-out pass: worn ice drew over what was behind it instead
     * of through it, and a wear picture with holes in it had those holes punched through the ground
     * rather than filled, which is what "you can see through the top of a worn path" was.
     *
     * <p>
     * <strong>Except a window, which blends whatever pass its block draws in</strong> - the other
     * edition's window twin answers {@code getRenderBlockPass() { return clear || window ? 1: 0; }},
     * and the window half of that was not carried until 0.9.221. Chisel's waterstone draws in the
     * solid pass, which ignores alpha, so its picture's holes - the water, about two thirds opaque -
     * were written as solid blue stone. See {@code client.model.GhostWindows}. Client only: the model
     * is the one caller, and both questions here are the client's.
     */
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    public static net.minecraft.util.BlockRenderLayer layerOf(int origin) {
        if (origin < 0) return net.minecraft.util.BlockRenderLayer.CUTOUT_MIPPED;
        if (com.trmtgtnh.client.model.GhostWindows.windowOf(origin)) {
            return net.minecraft.util.BlockRenderLayer.TRANSLUCENT;
        }
        try {
            net.minecraft.util.BlockRenderLayer layer = Block.getStateById(origin)
                .getBlock()
                .getRenderLayer();
            return layer == null ? net.minecraft.util.BlockRenderLayer.CUTOUT_MIPPED : layer;
        } catch (RuntimeException awkwardBlock) {
            return net.minecraft.util.BlockRenderLayer.CUTOUT_MIPPED;
        }
    }

    /**
     * Offered to every pass, because which one a square wants is not known until the square is known.
     *
     * <p>
     * Costs a visit to the model in each pass for every ghost; the model answers with an empty list
     * in all but one, which is the same work vanilla does for any block that declines a pass.
     */
    @Override
    public boolean canRenderInLayer(IBlockState state, net.minecraft.util.BlockRenderLayer layer) {
        return layer == net.minecraft.util.BlockRenderLayer.SOLID
            || layer == net.minecraft.util.BlockRenderLayer.CUTOUT_MIPPED
            || layer == net.minecraft.util.BlockRenderLayer.CUTOUT
            || layer == net.minecraft.util.BlockRenderLayer.TRANSLUCENT;
    }

    private static final AxisAlignedBB AABB_SLAB_TOP = new AxisAlignedBB(0.0D, 0.5D, 0.0D, 1.0D, 1.0D, 1.0D);
    private static final AxisAlignedBB AABB_SLAB_BOTTOM = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D);
    private static final AxisAlignedBB AABB_QTR_TOP_WEST = new AxisAlignedBB(0.0D, 0.5D, 0.0D, 0.5D, 1.0D, 1.0D);
    private static final AxisAlignedBB AABB_QTR_TOP_EAST = new AxisAlignedBB(0.5D, 0.5D, 0.0D, 1.0D, 1.0D, 1.0D);
    private static final AxisAlignedBB AABB_QTR_TOP_NORTH = new AxisAlignedBB(0.0D, 0.5D, 0.0D, 1.0D, 1.0D, 0.5D);
    private static final AxisAlignedBB AABB_QTR_TOP_SOUTH = new AxisAlignedBB(0.0D, 0.5D, 0.5D, 1.0D, 1.0D, 1.0D);
    private static final AxisAlignedBB AABB_QTR_BOT_WEST = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 0.5D, 0.5D, 1.0D);
    private static final AxisAlignedBB AABB_QTR_BOT_EAST = new AxisAlignedBB(0.5D, 0.0D, 0.0D, 1.0D, 0.5D, 1.0D);
    private static final AxisAlignedBB AABB_QTR_BOT_NORTH = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 1.0D, 0.5D, 0.5D);
    private static final AxisAlignedBB AABB_QTR_BOT_SOUTH = new AxisAlignedBB(0.0D, 0.0D, 0.5D, 1.0D, 0.5D, 1.0D);
    private static final AxisAlignedBB AABB_OCT_TOP_NW = new AxisAlignedBB(0.0D, 0.5D, 0.0D, 0.5D, 1.0D, 0.5D);
    private static final AxisAlignedBB AABB_OCT_TOP_NE = new AxisAlignedBB(0.5D, 0.5D, 0.0D, 1.0D, 1.0D, 0.5D);
    private static final AxisAlignedBB AABB_OCT_TOP_SW = new AxisAlignedBB(0.0D, 0.5D, 0.5D, 0.5D, 1.0D, 1.0D);
    private static final AxisAlignedBB AABB_OCT_TOP_SE = new AxisAlignedBB(0.5D, 0.5D, 0.5D, 1.0D, 1.0D, 1.0D);
    private static final AxisAlignedBB AABB_OCT_BOT_NW = new AxisAlignedBB(0.0D, 0.0D, 0.0D, 0.5D, 0.5D, 0.5D);
    private static final AxisAlignedBB AABB_OCT_BOT_NE = new AxisAlignedBB(0.5D, 0.0D, 0.0D, 1.0D, 0.5D, 0.5D);
    private static final AxisAlignedBB AABB_OCT_BOT_SW = new AxisAlignedBB(0.0D, 0.0D, 0.5D, 0.5D, 0.5D, 1.0D);
    private static final AxisAlignedBB AABB_OCT_BOT_SE = new AxisAlignedBB(0.5D, 0.0D, 0.5D, 1.0D, 0.5D, 1.0D);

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
    public static int outlineAt(IBlockAccess world, BlockPos pos, int origin) {
        if (origin < 0) return WHOLE_CUBE;
        try {
            return outlineOf(Block.getStateById(origin), world, pos);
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
    public static int outlineOf(IBlockState state, IBlockAccess world, BlockPos pos) {
        if (state == null) return WHOLE_CUBE;
        try {
            AxisAlignedBB box = state.getBoundingBox(world, pos);
            if (box == null) return WHOLE_CUBE;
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
    private static boolean snowedAt(IBlockAccess world, BlockPos pos) {
        if (world == null || pos.getY() >= 255) return false;
        try {
            net.minecraft.block.material.Material above = world.getBlockState(pos.up())
                .getMaterial();
            return above == net.minecraft.block.material.Material.SNOW
                || above == net.minecraft.block.material.Material.CRAFTED_SNOW;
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
     */
    @Override
    public net.minecraft.util.BlockRenderLayer getRenderLayer() {
        return net.minecraft.util.BlockRenderLayer.CUTOUT_MIPPED;
    }

    /**
     * Not a full cube, because it is not one.
     *
     * <p>
     * Saying otherwise would have the renderer cull the faces of everything beside it, and would
     * have light stop at it. Both of those are wrong for a square with a dip in it, and the second
     * is the one a player notices: a road that darkened its own verges.
     */
    @Override
    public boolean isFullCube(IBlockState state) {
        return false;
    }

    @Override
    public boolean isOpaqueCube(IBlockState state) {
        return false;
    }

    /**
     * How much light this square takes out of what passes through it.
     *
     * <p>
     * All of it until the ground sinks, and none once it has. A worn-but-unsunken square is still a
     * whole block of earth and stops light exactly as the block it stands in for did; letting light
     * through it lit the cell below a road, and caves under one.
     *
     * <p>
     * The 1.7.10 edition gets this from {@code isOpaqueCube}, which it can answer because it keeps a
     * separate sunken variant of every ghost - {@code !sunken && !clear && !window}. One ghost
     * standing in for everything cannot answer that from its state, and {@code isOpaqueCube} is
     * asked of the state alone, so it stays false and the question is answered per position here
     * instead. This is the position-aware opacity Forge adds for exactly this kind of block.
     */
    @Override
    public int getLightOpacity(IBlockState state, IBlockAccess world, BlockPos pos) {
        // A worn stair stops all of it, whatever its family and however deep its record says it is worn: a stair
        // never sinks, a real stair stops all light at this version as at 1.7.10, and the server still holds one -
        // the 1.7.10 edition's stair stand-in sets 255 for every family, ice included. Until 0.9.222 a deep-worn
        // stair answered as sunk here and let all of it through.
        // A data file's stair too, which stands as a stair whatever its block is.
        if (coveredShape(Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ())) == SurfaceShape.STAIR) {
            return 255;
        }
        if (sunkAt(world, pos)) return 0;
        // Worn ice stops the light ice stops - the 1.7.10 edition's {@code clear ? lightOpacityFor :
        // 255}, missing here until 0.9.219, when a path across a frozen lake darkened the water under it.
        IBlockState covered = clearCovers(world, pos);
        return covered == null ? 255 : covered.getLightOpacity();
    }

    /**
     * Whether a neighbour may leave off the face it has against this square.
     *
     * <p>
     * It may, where this square is still a whole block. The 1.7.10 edition answers this through
     * {@code isOpaqueCube}, which it can make {@code !sunken && !clear && !window} because it keeps a
     * separate sunken variant of every ghost; one ghost standing in for all of them cannot, because
     * that question is asked of the state alone. So the state-level answer stays no - which is what
     * keeps a sunken square from hiding the sides its hollow has just exposed - and the position-level
     * one is given here, where Forge does hand the position in.
     *
     * <p>
     * Without it the neighbours of every worn square drew faces nobody can see, and the ambient
     * shading in the corners around a worn square came out lighter than around the block it replaced,
     * because that shading is worked out from what occludes.
     *
     * <p>
     * <strong>What this version cannot carry:</strong> {@code isOpaqueCube} itself stays false, so
     * anything that reads opaqueness straight from the state rather than asking per position still
     * sees a ghost as not opaque. Light is answered separately and per position in
     * {@link #getLightOpacity}; this is the other half.
     */
    @Override
    public boolean doesSideBlockRendering(IBlockState state, IBlockAccess world, BlockPos pos,
        net.minecraft.util.EnumFacing side) {
        int origin = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        // A worn stair hides what the stair it covers hides, by that stair's own facing, half and shape, and
        // never as a whole cube or as sunk ground (0.9.222). See stairHides.
        IBlockState stair = coveredStair(origin);
        if (stair != null) return stairHides(stair, world, pos, side);
        if (sunkAt(world, pos)) return false;
        // Nor where it is clear: worn ice is still seen through, so the face beside it is still seen - the
        // 1.7.10 edition's {@code !clear}. Dropped until 0.9.219, which the close-ups of the first yard
        // found: the real ice under a worn top and the worn squares beside it left off every face they
        // shared with it, and the yard's ice read as a pane with the next platform showing through.
        if (clearCovers(world, pos) != null) return false;
        // Nor where it is a window: its holes show the cell behind them, so the faces in that cell are
        // drawn - the third clause of the 1.7.10 edition's {@code !sunken && !clear && !window}, which
        // this lacked until 0.9.221. With the pass alone put right, the block below and the squares
        // beside a worn waterstone went on leaving off the faces it shares with them, and its water
        // showed an empty cell.
        if (Trmt.proxy.ghostWindowOf(origin)) return false;
        // A whole block only, by the 1.7.10 edition's own test - its stand-in for a short block is the hollow one,
        // and a short block is a partial shape or one topped below 0.999 (OverlayPainter.isShort). A slab or a path
        // stands short, and a neighbour that left off its face against one would show a hole where the square
        // stops. Until 0.9.223 this asked the outline rounded to sixteenths, so a block topped between 31/32 and
        // 0.999 was whole here and hollow there. See wholeAt, which the shade asks too.
        return wholeAt(world, pos);
    }

    /**
     * Whether a worn stair hides the face a neighbour has against it - the 1.7.10 edition's
     * {@code BlockGhostStairs.isFaceNonObstructing}, answered by the stair it covers (0.9.222).
     *
     * <p>
     * That edition's stand-in is a stair and says which of its faces are open by its own facing and half: a clear
     * one obstructs nothing, and otherwise its top is open on a bottom stair, its bottom on a top one, and a side
     * where it leaves half its cell empty. Here the ghost is no stair, and its outline is the whole cell, so until
     * 0.9.222 an unsunk worn stair told its neighbours it hid every side: the face above a bottom stair and the faces
     * beside its open half were left off. A worn stair is drawn as exactly the covered stair's own boxes, so the face
     * test this version gives that stair is the honest answer, and it is asked of the stair itself, through a view
     * that holds it at its own square - its corner is worked out from its neighbours, which pass through untouched.
     * A clear stair - worn ice over one - obstructs nothing, as that edition's does; a window stair is mostly solid
     * stone and hides what its stair hides, as that edition's does too. A stair that will not answer hides nothing,
     * which draws a face too many rather than leaving a hole.
     */
    static boolean stairHides(IBlockState stair, IBlockAccess world, BlockPos pos, net.minecraft.util.EnumFacing side) {
        IBlockState clear = clearCovers(world, pos);
        if (clear != null) return false;
        try {
            return stair.doesSideBlockRendering(new OriginView(world, pos, stair), pos, side);
        } catch (RuntimeException awkwardBlock) {
            return false;
        }
    }

    /**
     * The stair a square stands in for, or null where it stands in for anything else.
     *
     * <p>
     * The 1.7.10 edition paints a stair stand-in over any covered stair before it asks anything else
     * ({@code ModBlocks.forAppearance}, the shape first), and that stand-in is never sunk, never untinted and never
     * grass's: its record may carry a depth, as every family's does, and nothing about a stair reads it. So every rule
     * that reads the depth, the light or the grass treatment asks this first (0.9.222).
     */
    @Nullable
    public static IBlockState coveredStair(int origin) {
        IBlockState covered = coveredState(origin);
        // A real stair a data file has not made something else: vanilla's stair rules this is handed to read a
        // stair's own facing, half and shape, which a data file's stair over another block does not carry.
        return covered != null && covered.getBlock() instanceof net.minecraft.block.BlockStairs
            && SurfaceShape.of(covered.getBlock(), metaOf(covered)) == SurfaceShape.STAIR ? covered : null;
    }

    /**
     * The state vanilla's stair rules should see at a square: the covered stair's own wherever a ghost stands over a
     * stair, and the real state everywhere else - the 1.7.10 edition's {@code GhostStairs.metadataAt}, which puts the
     * stair's own facing and half back at the point of reading (0.9.223). Asked by {@code
     * MixinStairNeighbours} for every square a stair reads while it decides its corner, so an unworn stair beside a
     * worn one joins as beside the real stair, and two worn stairs join each other. One type check for every block in
     * the world that is not a ghost.
     */
    public static IBlockState asStairsSee(IBlockState real, BlockPos pos) {
        if (real == null || pos == null || !(real.getBlock() instanceof BlockGhost)) return real;
        IBlockState covered = coveredStair(Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ()));
        return covered != null ? covered : real;
    }

    /**
     * What the crosshair meets in a worn stair: the stair's own boxes, traced as vanilla's {@code
     * BlockStairs.collisionRayTrace} traces its own, the hit nearest the eye kept - the 1.7.10 edition's stand-in is a
     * stair class and traces exactly so (0.9.223). Until then a worn stair met the crosshair as the whole
     * cell, so a player aiming through the empty half in front of it struck the stair. Every other square traces as
     * any block does.
     */
    @Override
    @Nullable
    public net.minecraft.util.math.RayTraceResult collisionRayTrace(IBlockState state, World world, BlockPos pos,
        net.minecraft.util.math.Vec3d start, net.minecraft.util.math.Vec3d end) {
        int stair = stairCodeAt(world, pos, Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ()));
        if (stair < 0) return super.collisionRayTrace(state, world, pos, start, end);
        net.minecraft.util.math.RayTraceResult nearest = null;
        double farthestFromEnd = 0.0D;
        for (AxisAlignedBB box : stairBoxes(stair)) {
            net.minecraft.util.math.RayTraceResult hit = rayTrace(pos, start, end, box);
            if (hit == null) continue;
            double fromEnd = hit.hitVec.squareDistanceTo(end);
            if (fromEnd > farthestFromEnd) {
                nearest = hit;
                farthestFromEnd = fromEnd;
            }
        }
        return nearest;
    }

    /**
     * Whether the light read at this square is the brightest of its neighbours' rather than its own cell's - the
     * 1.7.10 edition's {@code useNeighborBrightness}, answered per square (0.9.222).
     *
     * <p>
     * This version asks that flag of the state alone, and one ghost stands in for every square, so the flag stays set
     * on
     * the block - every ghost here but clear ice needs it, because a top drawn below the top of an opaque cell would
     * take that cell's light and come out black - and the three places the game reads it (the mesher's view, and the
     * world twice) ask this instead, through {@code MixinGhostNeighbourLight}. Worn clear ice is lit from its own cell,
     * as ice is: it lets light through, so its square holds the real answer already, and taking the brightest
     * neighbour's lit the water under a worn frozen lake brighter, by up to ice's three levels, than the water under
     * the
     * unworn ice beside it. A worn stair takes its neighbours' light whatever its family, clear or not, because it
     * stops all of it - that edition's stair stand-in sets the flag for every family.
     */
    public static boolean litFromNeighboursAt(IBlockAccess world, BlockPos pos) {
        if (coveredStair(Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ())) != null) return true;
        return clearCovers(world, pos) == null;
    }

    /**
     * The same question as {@link #litFromNeighboursAt}, as Alfheim asks it.
     *
     * <p>
     * Alfheim, a lighting engine for 1.12.2, overwrites the three reads {@code MixinGhostNeighbourLight} answers, so
     * nothing there reads the flag any more. Its own light at a square asks the block's flag, then, side by side, a
     * question of its own that it adds to every block: does this block take the light of the neighbour on that side? It
     * answers "the one above" for any block, and for a stair or a slab the open side of its half. Named here exactly as
     * Alfheim names it, so this overrides Alfheim's answer for the ghost, and nothing of Alfheim's is named or needed: in
     * a game without it this method is never called. The ghost answers as Alfheim answers the block it covers, as it
     * does without Alfheim: a covered stair by the stair's half, worn clear ice from its own cell, anything else from
     * above.
     */
    public boolean alfheim$useNeighborBrightness(IBlockState state, net.minecraft.util.EnumFacing facing,
        IBlockAccess world, BlockPos pos) {
        return litFromSide(
            facing,
            coveredStair(Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ())),
            clearCovers(world, pos) != null);
    }

    /**
     * Whether a worn square takes the light of the neighbour on one side, under Alfheim's rule: a covered stair from the
     * open side of its half (Alfheim's {@code BlockStairsMixin}: below for a top half, above for a bottom one), worn
     * clear ice from no side, as {@link #litFromNeighboursAt} lights it from its own cell, and anything else from above,
     * Alfheim's answer for every block that takes its neighbours' light.
     */
    public static boolean litFromSide(net.minecraft.util.EnumFacing facing, @Nullable IBlockState coveredStair,
        boolean clear) {
        if (coveredStair != null) {
            return facing == (coveredStair.getValue(net.minecraft.block.BlockStairs.HALF)
                == net.minecraft.block.BlockStairs.EnumHalf.TOP ? net.minecraft.util.EnumFacing.DOWN
                    : net.minecraft.util.EnumFacing.UP);
        }
        if (clear) return false;
        return facing == net.minecraft.util.EnumFacing.UP;
    }

    /**
     * The one color a worn square takes: the covered block's own color, asked of it through a view that holds it at
     * its own square - the 1.7.10 edition's {@code GhostRendering.colorFor}, {@code
     * origin.colorMultiplier(new OriginView(...))} - or white where the square no longer wears as the covered block's
     * own family, as that edition's has worn past its tint, and white for grass sunk as grass, which that edition
     * draws with its untinted hollow stand-in ({@code ghost.isUntinted()}). It is the color of every face that edition
     * multiplies its color onto: a worn stair's (0.9.222), and since 0.9.223 every square's top, its fringe,
     * and the flanks of anything but a lawn.
     *
     * <p> That edition gives a block one color for all its faces; this version asks a color per tint slot, so the
     * block's one color is the one it gives its own top: asked at the slot its own model tints its top with ({@link
     * #topSlot}). Slot nought for vanilla's grass, leaves and vines, and for a block whose top takes no tint, which
     * answers white there. Not slot nought for every block: a block may color its top at another slot and answer
     * nothing at nought, as TerraFirmaCraft's grass does on 1.20.1 and 1.21.1, whose worn top drew in the grey of the
     * picture as stored (0.9.229). The path light is multiplied in by the color handler.
     */
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    public static int coveredTint(IBlockAccess world, BlockPos pos,
        net.minecraft.client.renderer.color.BlockColors colors) {
        if (world == null || pos == null || colors == null) return 0xFFFFFF;
        IBlockState covered = coveredState(Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ()));
        if (covered == null) return 0xFFFFFF;
        short record = Trmt.proxy.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ());
        SurfaceFamily own;
        try {
            own = com.trmtgtnh.surface.SurfaceRegistry.familyOf(
                covered.getBlock(),
                covered.getBlock()
                    .getMetaFromState(covered));
        } catch (RuntimeException awkwardBlock) {
            own = null;
        }
        if (!takesCoveredTint(own, ErosionState.familyOf(record))) return 0xFFFFFF;
        // Sunk only where the block's shape sinks (follow-up): a "sinks": false lawn is drawn as unsunk turf.
        if (untintedHollow(
            own,
            SurfaceShape.sinks(covered.getBlock(), metaOf(covered)) ? ErosionState.sinkOf(record) : 0,
            SurfaceShape.of(covered.getBlock(), metaOf(covered)) == SurfaceShape.STAIR)) {
            return 0xFFFFFF;
        }
        try {
            return ownColor(
                slot -> colors.colorMultiplier(covered, new OriginView(world, pos, covered), pos, slot),
                topTints(covered));
        } catch (RuntimeException awkwardBlock) {
            return 0xFFFFFF;
        }
    }

    /**
     * A covered block's one color: its color handler's answer at the slot its own top is tinted at, as a tint.
     *
     * @param answerAt the block's color handler at its square, by tint slot
     * @param topTints the tint slot of each quad the block's own model draws on its top, in order, -1 for none
     */
    static int ownColor(java.util.function.IntUnaryOperator answerAt, int[] topTints) {
        return opaqueTint(answerAt.applyAsInt(topSlot(topTints)));
    }

    /**
     * The slot a block tints its own top at: its first tinted top quad's, and nought where none is tinted, the slot
     * every block was asked at before (0.9.229). TerraFirmaCraft's grass draws its top from a part whose one face is
     * {@code tintindex} 1, and its color handler answers only there: read from TerraFirmaCraft-Forge-1.20.1-3.2.28
     * ({@code ClientEventHandler}, the grass handler {@code snowy || tintIndex != 1 ? -1: grassColor}) and the same in
     * TerraFirmaCraft-NeoForge-1.21.1-4.2.13.
     */
    static int topSlot(int[] topTints) {
        if (topTints != null) {
            for (int tint : topTints) {
                if (tint >= 0) return tint;
            }
        }
        return 0;
    }

    /** What each top quad of a model is tinted at, kept per state with the model it was read from. */
    private static final java.util.Map<IBlockState, Top> TOPS = new java.util.concurrent.ConcurrentHashMap<IBlockState, Top>();

    /**
     * A model's top slots, with the model they were read from held as a plain object, so that this class, which a
     * server loads, names nothing of the client's.
     */
    private static final class Top {

        final Object model;

        final int[] tints;

        Top(Object model, int[] tints) {
            this.model = model;
            this.tints = tints;
        }
    }

    /**
     * The tint slot of each quad a block's own model draws on its top, from its baked model as the game draws it - the
     * quads on the up side, else the unculled quads that face up, with the seed {@code GhostBakedModel} asks the
     * covered block's own quads with. Kept per state and read again once the models are baked anew. Empty where the
     * model will not say; never throws.
     */
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    static int[] topTints(IBlockState covered) {
        try {
            net.minecraft.client.renderer.block.model.IBakedModel model = net.minecraft.client.Minecraft.getMinecraft()
                .getBlockRendererDispatcher()
                .getModelForState(covered);
            if (model == null) return new int[0];
            Top known = TOPS.get(covered);
            if (known != null && known.model == model) return known.tints;
            java.util.List<net.minecraft.client.renderer.block.model.BakedQuad> quads = model
                .getQuads(covered, net.minecraft.util.EnumFacing.UP, 0L);
            java.util.List<net.minecraft.client.renderer.block.model.BakedQuad> up = new java.util.ArrayList<net.minecraft.client.renderer.block.model.BakedQuad>();
            if (quads != null) up.addAll(quads);
            if (up.isEmpty()) {
                for (net.minecraft.client.renderer.block.model.BakedQuad quad : model.getQuads(covered, null, 0L)) {
                    if (quad.getFace() == net.minecraft.util.EnumFacing.UP) up.add(quad);
                }
            }
            int[] tints = new int[up.size()];
            for (int i = 0; i < tints.length; i++) tints[i] = up.get(i)
                .getTintIndex();
            TOPS.put(covered, new Top(model, tints));
            return tints;
        } catch (RuntimeException | LinkageError awkwardModel) {
            return new int[0];
        }
    }

    /**
     * Whether a square takes its covered block's own tint: only while it still wears as that block's own family - the
     * 1.7.10 edition's {@code originFamily != ghost.appearance()} exit, past which the ground is mostly bare earth and
     * tinting it would turn a path olive (0.9.222).
     */
    static boolean takesCoveredTint(@Nullable SurfaceFamily own, @Nullable SurfaceFamily wears) {
        return own != null && own == wears;
    }

    /**
     * Whether a square is drawn as the 1.7.10 edition's untinted hollow grass: grass sunk as grass. That edition paints
     * its sunken grass stand-in, built untinted, for every grass square with a sink, and its colorFor returns the light
     * alone for it; a stair is never sunk there, whatever its record says (SC22).
     */
    static boolean untintedHollow(@Nullable SurfaceFamily own, int sink, boolean stair) {
        return own == SurfaceFamily.GRASS && sink > 0 && !stair;
    }

    /**
     * The square's one color as tint slot nought gives it, path light and all: what trmtr-api's render hook
     * reads as {@code WearDraw.tint}. Asked of the game's own block colors, which hold this block's handler.
     */
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    static int hookTint(IBlockState state, IBlockAccess world, BlockPos pos) {
        try {
            return opaqueTint(
                net.minecraft.client.Minecraft.getMinecraft()
                    .getBlockColors()
                    .colorMultiplier(state, world, pos, com.trmtgtnh.client.model.GhostBakedModel.GRASS_TINT));
        } catch (RuntimeException awkward) {
            return 0xFFFFFF;
        }
    }

    /** A color handler's answer as a tint: white for none (-1), the alpha left off. */
    static int opaqueTint(int answered) {
        return answered == -1 ? 0xFFFFFF : answered & 0xFFFFFF;
    }

    /**
     * Two windows side by side hide the face between them, the way two panes of glass do - the
     * 1.7.10 edition's {@code BlockGhost.shouldSideBeRendered}, carried in 0.9.221.
     *
     * <p>
     * Without it a road of worn waterstone draws every face inside it, each a blue sheet seen through
     * the one in front, now that a window no longer hides the faces beside it. Only squares that share a
     * pane take the shortcut: whole ones, because two hollows of different depths leave part of the
     * taller one's side open onto its own rut, and wearing as the same family, because the other
     * edition's rule asks for the same window twin. See {@code GhostWindows.paneAt}.
     */
    @Override
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    public boolean shouldSideBeRendered(IBlockState state, IBlockAccess world, BlockPos pos,
        net.minecraft.util.EnumFacing side) {
        int pane = com.trmtgtnh.client.model.GhostWindows.paneAt(world, pos);
        if (pane != 0 && pane == com.trmtgtnh.client.model.GhostWindows.paneAt(world, pos.offset(side))) return false;
        return super.shouldSideBeRendered(state, world, pos, side);
    }

    /**
     * Whether this square has dropped below the top of the block it stands in for.
     *
     * <p>
     * The question the opacity above turns on, and the one the other edition answers by having a
     * sunken variant of each ghost rather than by asking the position.
     */
    private static boolean sunkAt(IBlockAccess world, BlockPos pos) {
        if (ErosionState.sinkOf(Trmt.proxy.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ())) <= 0) return false;
        // The record's sink is the chain's step; a block a data file keeps flat ("sinks": false) has not sunk whatever
        // that step says, as its drawn top and its collision say, so it stops light and is lit as unsunk ground
        // (follow-up,: 1.7.10's OverlayPainter.wantedGhost and GhostRendering.sunkHere).
        IBlockState covered = coveredState(Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ()));
        return covered == null || SurfaceShape.sinks(covered.getBlock(), metaOf(covered));
    }

    /**
     * Whether this square's top is lit as a sunk top (0.9.223, SunkLight) - the 1.7.10 edition's
     * {@code GhostRendering.litAsSunk}: only sunk ground, so a ghost standing in for a short block that has not sunk
     * keeps the light its block would have had.
     */
    public static boolean litAsSunk(IBlockAccess world, BlockPos pos) {
        return sunkAt(world, pos);
    }

    /**
     * Whether this square stands in for a whole block, and so shades the corners beside it as that block did.
     *
     * <p>
     * The 1.7.10 edition's {@code renderAsNormalBlock}, which is {@code !sunken} there - and its sunken variant is
     * the hollowed one, chosen once the ground has sunk or from the start when the block covered is short: a
     * slab, a stair, a path ({@code OverlayPainter.wantedGhost}, {@code shortBase || sink > 0}). Vanilla's
     * ambient occlusion reads that through {@code isBlockNormalCube}, so there a whole ghost darkens the corners
     * of the faces beside it, as the grass or stone it replaced did, and a hollowed one does not.
     *
     * <p>
     * Missing here until 0.9.219, when the first yard's close-ups showed it: sunk earth beside a worn square
     * that had not sunk was shaded toward it on 1.7.10 and evenly lit here, so a rut's edge drew flat. This
     * version asks it of the state alone ({@code getAmbientOcclusionLightValue}), which cannot say - one ghost
     * stands in for everything - so the renderers' own readings are corrected per position instead: Forge's
     * light pipeline in {@link com.trmtgtnh.mixin.MixinGhostShadeForge}, and vanilla's, which OptiFine draws
     * through, in {@link com.trmtgtnh.mixin.MixinGhostShadeVanilla}.
     */
    public static boolean wholeAt(IBlockAccess world, BlockPos pos) {
        if (sunkAt(world, pos)) return false;
        int origin = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        // Nothing known about what it covers: 1.7.10's isShort(null), which is no.
        if (origin < 0) return true;
        IBlockState covered = Block.getStateById(origin);
        // A data file's shape counts too: a file's boxes are never a whole cube to look at.
        if (com.trmtgtnh.surface.SurfaceShape.of(covered.getBlock(), metaOf(covered))
            .isPartial()) return false;
        try {
            return covered.getBoundingBox(world, pos).maxY >= 0.999D;
        } catch (RuntimeException awkwardBlock) {
            return true;
        }
    }

    /** The shade a whole ghost gives the corners beside it - vanilla's for a normal cube. See {@link #wholeAt}. */
    public static final float WHOLE_SHADE = 0.2F;

    /**
     * The renderers seen reading a whole ghost's shade, each said once - proof the correction runs, not only applies.
     */
    private static final java.util.Set<String> SHADE_SEEN = java.util.concurrent.ConcurrentHashMap.newKeySet();

    /** Says, once per renderer, that a whole ghost has shaded its neighbours through it. */
    public static void shadeSeen(String renderer) {
        if (SHADE_SEEN.add(renderer))
            Trmt.LOG.info("Ghost shade: a whole ghost shades the corners beside it through {}", renderer);
    }

    /**
     * The block a clear square covers, or null when the square is not clear.
     *
     * <p>
     * Clear is the 1.7.10 edition's word, and its rule: the square is worn as ice, and the block under it
     * does not fill its square to look at - ice, and not packed ice, which that edition gives a solid twin
     * because a pack's decorative frost is ice by material and as solid to look at as stone. A square whose
     * covered block is not known is clear, as that edition's ice stand-in is until told otherwise.
     *
     * <p>
     * Public for {@code GhostWindows.paneAt}: clear ice has no window twin in that edition, so it shares
     * no pane.
     */
    @Nullable
    public static IBlockState clearCovers(IBlockAccess world, BlockPos pos) {
        short record = Trmt.proxy.ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ());
        if (ErosionState.familyOf(record) != SurfaceFamily.ICE) return null;
        int origin = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        IBlockState covered = origin < 0 ? null : Block.getStateById(origin);
        if (covered == null) covered = net.minecraft.init.Blocks.ICE.getDefaultState();
        return covered.isOpaqueCube() ? null : covered;
    }

    @Override
    public boolean isTopSolid(IBlockState state) {
        return true;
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
     * (0.9.222).
     *
     * <p>
     * Darkened, which that edition does not do (decided): one darker palette entry, so there
     * is a road on the map rather than only a change of material where one has worn through - see
     * GhostMapColor. With no record there is no family, and the ghost's own ground color stands.
     */
    @Override
    public MapColor getMapColor(IBlockState state, IBlockAccess world, BlockPos pos) {
        MapColor material = materialAt(world, pos);
        if (material == null) return super.getMapColor(state, world, pos);
        return GhostMapColor.worn(material);
    }

    /**
     * The material a square now is, undarkened, or null where nothing is recorded - the whole of the 1.7.10 edition's
     * answer, which {@link #getMapColor} darkens (0.9.222). Public for the harness, which checks a worn square paints
     * this darkened. A lawn still drawn with its own top is the block it covers on a map (1.0.2; {@link
     * GhostMapColor#lawnOf}): worn mycelium is purple, as mycelium is.
     */
    @Nullable
    public static MapColor materialAt(IBlockAccess world, BlockPos pos) {
        SurfaceFamily family = GhostFamily.familyAt(world, pos);
        if (family == null) return null;
        boolean untinted = drawnUntinted(world, pos, family);
        if (family == SurfaceFamily.GRASS && !untinted) {
            int origin = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
            IBlockState covered = origin < 0 ? null : Block.getStateById(origin);
            // A stair of turf has the stair stand-in, which answers the family's color.
            if (covered == null || SurfaceShape.of(covered.getBlock(), metaOf(covered)) != SurfaceShape.STAIR) {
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
    static boolean drawnUntinted(IBlockAccess world, BlockPos pos, SurfaceFamily family) {
        if (family != SurfaceFamily.GRASS) return false;
        int origin = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        IBlockState covered = origin < 0 ? null : Block.getStateById(origin);
        if (covered != null && SurfaceShape.of(covered.getBlock(), metaOf(covered)) == SurfaceShape.STAIR) return false;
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
    @Override
    public ItemStack getPickBlock(IBlockState state, net.minecraft.util.math.RayTraceResult target, World world,
        BlockPos pos, net.minecraft.entity.player.EntityPlayer player) {
        int packed = Trmt.proxy.ghostOriginAt(pos.getX(), pos.getY(), pos.getZ());
        if (packed >= 0) {
            IBlockState origin = Block.getStateById(packed);
            if (origin != null && origin.getBlock() != this) {
                Item item = Item.getItemFromBlock(origin.getBlock());
                if (item != null && item != net.minecraft.init.Items.AIR) {
                    return new ItemStack(
                        item,
                        1,
                        origin.getBlock()
                            .damageDropped(origin));
                }
            }
        }
        return super.getPickBlock(state, target, world, pos, player);
    }

    /** Nothing drops, because nothing is really there. */
    @Override
    @Nullable
    public Item getItemDropped(IBlockState state, java.util.Random rand, int fortune) {
        return null;
    }

    @Override
    public int quantityDropped(java.util.Random random) {
        return 0;
    }

    /** Whether this world may hold ghosts at all. Only ever a client's own copy of one. */
    public static boolean paintable(World world) {
        return world != null && world.isRemote;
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
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    public void randomDisplayTick(IBlockState state, World world, BlockPos pos, java.util.Random random) {
        GhostInherit.ambientTick(this, state, world, pos, random);
    }

    /** Whatever the covered block does to something standing inside it, still done. */
    @Override
    public void onEntityCollision(World world, BlockPos pos, IBlockState state, net.minecraft.entity.Entity entity) {
        GhostInherit.entityCollided(this, world, pos, state, entity);
    }

    // ------------------------------------------------------------------
    // What the 1.7.10 edition's stand-in per family answers, asked per square (0.9.222)
    // ------------------------------------------------------------------

    /**
     * The sound of the family this square is worn as - stepping, hitting, breaking and landing all ask this - where
     * every square sounded like stone, Block's own default, until 0.9.222. The 1.7.10 edition sets it on each stand-in
     * from {@code GhostLogic.stepSoundFor}; see {@link GhostFamily#soundFor}.
     */
    @Override
    public net.minecraft.block.SoundType getSoundType(IBlockState state, World world, BlockPos pos,
        @Nullable net.minecraft.entity.Entity entity) {
        return GhostFamily.soundFor(GhostFamily.familyAt(world, pos));
    }

    /**
     * How slippery this square is: worn ice is ice to the client that moves its own player, as it is to the server
     * that holds the real ice. Until 0.9.222 it was 0.6 and the two disagreed about where a sliding player ended up.
     * See {@link GhostFamily#slipperinessFor}.
     */
    @Override
    public float getSlipperiness(IBlockState state, IBlockAccess world, BlockPos pos,
        @Nullable net.minecraft.entity.Entity entity) {
        return GhostFamily.slipperinessAt(this, world, pos);
    }

    /** The covered block's hardness, unbreakable staying unbreakable. See {@link GhostInherit#blockHardness}. */
    @Override
    public float getBlockHardness(IBlockState state, World world, BlockPos pos) {
        float covered = GhostInherit.blockHardness(this, world, pos);
        return Float.isNaN(covered) ? super.getBlockHardness(state, world, pos) : covered;
    }

    /**
     * The covered block's break speed, tool and all, so ground a pack gates behind a better pick does not break early
     * on
     * the client and snap back. See {@link GhostInherit#breakSpeed}.
     */
    @Override
    public float getPlayerRelativeBlockHardness(IBlockState state, net.minecraft.entity.player.EntityPlayer player,
        World world, BlockPos pos) {
        float covered = GhostInherit.breakSpeed(this, player, world, pos);
        return Float.isNaN(covered) ? super.getPlayerRelativeBlockHardness(state, player, world, pos) : covered;
    }

    /**
     * Whether a face is solid - a torch, a lever, a ladder, a rail against it: the covered block's answer. See
     * {@link GhostInherit#sideSolid}.
     */
    @Override
    public boolean isSideSolid(IBlockState state, IBlockAccess world, BlockPos pos,
        net.minecraft.util.EnumFacing side) {
        Boolean covered = GhostInherit.sideSolid(this, world, pos, side);
        return covered != null ? covered.booleanValue() : super.isSideSolid(state, world, pos, side);
    }

    /** The shape a hanging block reads off a face: the covered block's. See {@link GhostInherit#sideSolid}. */
    @Override
    public net.minecraft.block.state.BlockFaceShape getBlockFaceShape(IBlockAccess world, IBlockState state,
        BlockPos pos, net.minecraft.util.EnumFacing face) {
        net.minecraft.block.state.BlockFaceShape covered = GhostInherit.faceShape(this, world, pos, face);
        return covered != null ? covered : super.getBlockFaceShape(world, state, pos, face);
    }

    /** Whether a torch stands on its top: the covered block's answer. See {@link GhostInherit#sideSolid}. */
    @Override
    public boolean canPlaceTorchOnTop(IBlockState state, IBlockAccess world, BlockPos pos) {
        Boolean covered = GhostInherit.torchOnTop(this, world, pos);
        return covered != null ? covered.booleanValue() : super.canPlaceTorchOnTop(state, world, pos);
    }

    /**
     * Whether a plant may stand here: the covered block's answer, so a sapling can be planted on worn ground and one
     * already there stays. See {@link GhostInherit#sustainsPlant}.
     */
    @Override
    public boolean canSustainPlant(IBlockState state, IBlockAccess world, BlockPos pos,
        net.minecraft.util.EnumFacing direction, net.minecraftforge.common.IPlantable plantable) {
        Boolean covered = GhostInherit.sustainsPlant(this, world, pos, direction, plantable);
        return covered != null ? covered.booleanValue()
            : super.canSustainPlant(state, world, pos, direction, plantable);
    }

    /**
     * Lets vanilla spawn the hitting dust, the square's family held for its picture - false, so nothing here replaces
     * vanilla's own placement, as the 1.7.10 edition's {@code addHitEffects} does. The dust asks tint slot
     * nought with the real world in hand, and since 0.9.223 that slot answers the square's own color, {@link
     * #coveredTint}, for every caller; its picture is the family's, side by side, through the hold (GhostDust).
     */
    @Override
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    public boolean addHitEffects(IBlockState state, World world, net.minecraft.util.math.RayTraceResult target,
        net.minecraft.client.particle.ParticleManager manager) {
        if (target != null) Trmt.proxy.holdDust(world, target.getBlockPos());
        return false;
    }

    /** The breaking dust, the same way. */
    @Override
    @net.minecraftforge.fml.relauncher.SideOnly(net.minecraftforge.fml.relauncher.Side.CLIENT)
    public boolean addDestroyEffects(World world, BlockPos pos, net.minecraft.client.particle.ParticleManager manager) {
        Trmt.proxy.holdDust(world, pos);
        return false;
    }

    /**
     * And the dust kicked up running across it, the same way - the 1.7.10 edition's sprinting dust takes the
     * ghost's icon as its breaking dust does (0.9.223). Asked on both sides; only a client holds.
     */
    @Override
    public boolean addRunningEffects(IBlockState state, World world, BlockPos pos, net.minecraft.entity.Entity entity) {
        if (world != null && world.isRemote) Trmt.proxy.holdDust(world, pos);
        return false;
    }
}
