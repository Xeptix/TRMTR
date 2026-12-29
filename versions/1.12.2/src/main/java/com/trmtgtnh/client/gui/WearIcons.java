package com.trmtgtnh.client.gui;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import net.minecraft.block.Block;
import net.minecraft.init.Blocks;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;

import com.trmtgtnh.surface.SurfaceFamily;
import com.trmtgtnh.surface.SurfaceRegistry;

import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

/**
 * The example blocks each family gets shown as, resolved once and cycled through.
 *
 * <p>
 * The Wear Table and its editor both want a picture of a family that changes every second, so the
 * lists live here rather than being built twice. A family with nothing detected falls back to its
 * vanilla stand-in, so a row is never iconless.
 */
@SideOnly(Side.CLIENT)
public final class WearIcons {

    /**
     * A surface's road block, and for a family with none - flesh and taint, which no vanilla block is - the first block
     * of it the running pack holds (0.9.229; the settings-advanced-2 photograph in FTB Infinity drew the Advanced
     * fold's two rows with no picture). Null where the pack holds none. The settings screen asks {@link
     * #familyPicture}, whose first two answers these are.
     */
    public static Block familyBlock(SurfaceFamily family) {
        Block road = com.trmtgtnh.command.CommandTrmt.roadBlock(family);
        return road != null ? road : heldBlock(family);
    }

    /** The first block of a family the running game holds - by detection, a data file or the player's list - or null. */
    private static Block heldBlock(SurfaceFamily family) {
        for (com.trmtgtnh.surface.SurfaceRegistry.SurfaceState state : com.trmtgtnh.surface.SurfaceRegistry
            .texturableStates()) {
            if (state.family == family) return state.block;
        }
        return null;
    }

    /**
     * The picture a family is shown by in the settings screen - its Surfaces sub-tab, its Advanced fold row and its
     * chip in a list of families (C1) - and never nothing (0.9.229). The sub-tabs drew the road block, which flesh,
     * taint, cloud and, before 1.19, sculk have none of, and which for leaves and vegetation is dirt, the ground their
     * yard is laid on. So: the family's own vanilla block where it is one; else the first block of it the running game
     * holds; else its {@link #standIn}. A block or an item, as {@code SettingsCanvas.picture} takes either.
     */
    public static Object familyPicture(SurfaceFamily family) {
        // Leaves and vegetation have no road of their own: roadBlock's dirt for them is the ground their yard is on.
        Block road = family.staged ? com.trmtgtnh.command.CommandTrmt.roadBlock(family) : null;
        if (road != null) return road;
        Block held = heldBlock(family);
        return held != null ? held : standIn(family);
    }

    /**
     * What a family is pictured by where it is no vanilla block of the game and the game holds none of it, the same in
     * every edition (0.9.229). Oak leaves and a poppy, the commonest of each. Rotten flesh, which says flesh at a
     * glance; not soul sand, flesh's ghost twin, which was chosen for how it walks and looks like the Nether's ground.
     * Mycelium, taint's ghost twin, a purple crust spread over the earth. Obsidian, sculk's ghost twin, the nearest
     * vanilla face to it that every edition has (from 1.19 sculk is vanilla's own block, so this is never asked there).
     * White wool, the cloud's twin. Null for a family that is a vanilla block.
     */
    static Object standIn(SurfaceFamily family) {
        switch (family) {
            case LEAVES:
                return Blocks.LEAVES;
            case VEGETATION:
                return Blocks.RED_FLOWER;
            case FLESH:
                return net.minecraft.init.Items.ROTTEN_FLESH;
            case TAINT:
                return Blocks.MYCELIUM;
            case SCULK:
                return Blocks.OBSIDIAN;
            case CLOUD:
                return Blocks.WOOL;
            default:
                return null;
        }
    }

    /**
     * How long each block in a family's cycle is shown for, in ticks.
     *
     * <p>
     * Here rather than in either screen, because both of them cycle the same lists and the two
     * drifting apart would be two screens disagreeing about what a family looks like. A second and
     * a quarter: long enough to read the block it is standing on, short enough that a family of
     * eight comes round inside ten seconds.
     */
    static final int CYCLE_TICKS = 25;

    private static Map<SurfaceFamily, List<ItemStack>> cache;

    private static Map<SurfaceFamily, ItemStack> stocks;

    private WearIcons() {}

    /** The blocks to cycle for this family; never empty for a staged one. */
    static List<ItemStack> forFamily(SurfaceFamily family) {
        if (cache == null) build();
        List<ItemStack> list = cache.get(family);
        return list == null ? Collections.<ItemStack>emptyList() : list;
    }

    /** Forgets the cache, so a detection change is picked up next time the table opens. */
    public static void reset() {
        cache = null;
        stocks = null;
    }

    private static void build() {
        Map<SurfaceFamily, List<ItemStack>> built = new EnumMap<SurfaceFamily, List<ItemStack>>(SurfaceFamily.class);
        for (SurfaceFamily family : SurfaceFamily.values()) {
            if (family.staged) built.put(family, new ArrayList<ItemStack>());
        }
        for (SurfaceRegistry.SurfaceState state : SurfaceRegistry.texturableStates()) {
            List<ItemStack> list = built.get(state.family);
            if (list == null) continue;
            ItemStack picture = pictureOf(state.block, state.family);
            if (picture != null) list.add(picture);
        }
        for (SurfaceFamily family : built.keySet()) {
            List<ItemStack> list = built.get(family);
            if (list.isEmpty()) {
                Block fallback = vanillaFor(family);
                Item item = heldForm(fallback);
                if (item != null) list.add(new ItemStack(item, 1, 0));
            }
        }
        cache = built;
    }

    /**
     * The picture of a detected block: the first of its own variants that wears as this family (0.9.223).
     *
     * <p>
     * Every picture used to be the block's variant 0, as in 1.7.10, where Chisel numbers its carved cobblestone and
     * netherrack from 1 and the cobble and nether rows drew the missing-texture square (the screens photographs of the
     * 0.9.223 full pass); and here, as there, a cobblestone slab, variant 3, was drawn as a smooth stone one. The
     * block's own list of variants, the one the creative inventory shows, is asked instead, and the first whose
     * metadata wears as this family is the picture. A block that lists nothing keeps variant 0, as before; one that
     * lists variants and none of them wears as this family has no picture. 1.16.5 has one block per variant.
     */
    public static ItemStack pictureOf(Block block, SurfaceFamily family) {
        Item item = heldForm(block);
        if (item == null) return null;
        net.minecraft.util.NonNullList<ItemStack> variants = net.minecraft.util.NonNullList.create();
        try {
            block.getSubBlocks(net.minecraft.creativetab.CreativeTabs.SEARCH, variants);
        } catch (Throwable hostileMod) {
            // A block's list can reach any mod in the pack; one that throws is drawn as it always was.
            variants.clear();
        }
        if (variants.isEmpty()) return new ItemStack(item, 1, 0);
        for (ItemStack variant : variants) {
            if (variant.isEmpty() || variant.getItem() != item) continue;
            int meta = item.getMetadata(variant.getMetadata());
            if (SurfaceRegistry.familyOf(block, meta) == family) return variant.copy();
        }
        return null;
    }

    /**
     * The block everybody already knows this family by.
     *
     * <p>
     * The same answer the fallback below has always given, said out loud so a screen can ask for it
     * on purpose rather than only receiving it when detection came back with nothing. A pack's own
     * blocks are the honest thing to cycle - they are what the ground is actually made of - but
     * they are no use at all for telling one look from another, because nobody knows what a
     * chiselled limestone is supposed to look like unworn. Vanilla is the shared reference.
     *
     * <p>
     * Not taken from the cycled list, because it may not be in it: a pack that excludes plain stone
     * from detection has a stone family with no stone in it, and the answer to "show me the
     * ordinary one" is still ordinary stone.
     */
    static ItemStack stock(SurfaceFamily family) {
        if (stocks == null) stocks = new EnumMap<SurfaceFamily, ItemStack>(SurfaceFamily.class);
        if (stocks.containsKey(family)) return stocks.get(family);
        Block block = vanillaFor(family);
        Item item = heldForm(block);
        ItemStack made = item == null ? null : new ItemStack(item, 1, 0);
        // Kept rather than made fresh, because this is asked once per family per frame while the
        // reset is in force, and the cycled list beside it has always been cached for the same
        // reason. A null answer is cached too - a family whose stand-in has no item form will not
        // grow one, and asking again every frame would be asking a settled question.
        stocks.put(family, made);
        return made;
    }

    /**
     * Whether two pictures are the same item and metadata, for the harness's check that a held picture is its stock
     * block (1.0.3).
     */
    static boolean sameItem(ItemStack one, ItemStack two) {
        if (one == null || two == null) return one == two;
        return one.getItem() == two.getItem() && one.getMetadata() == two.getMetadata();
    }

    private static Block vanillaFor(SurfaceFamily family) {
        switch (family) {
            case GRASS:
                return Blocks.GRASS;
            case DIRT:
                return Blocks.DIRT;
            case SAND:
                return Blocks.SAND;
            case GRAVEL:
                return Blocks.GRAVEL;
            case STONE:
                return Blocks.STONE;
            case COBBLE:
                return Blocks.COBBLESTONE;
            case NETHER:
                return Blocks.NETHERRACK;
            case END:
                return Blocks.END_STONE;
            case SNOW:
                return Blocks.SNOW;
            case ICE:
                return Blocks.ICE;
            case FLESH:
            case TAINT:
            case SCULK:
            case CLOUD:
                // No vanilla block of this game is any of them (0.9.229; sculk and cloud): a row with none
                // of its own detected shows nothing rather than another family's block.
                return null;
            default:
                return Blocks.DIRT;
        }
    }

    /**
     * The item form of a block, or null where it has none.
     *
     * <p>
     * The other edition asks {@link Item#getItemFromBlock} and tests the answer for null. 1.12.2
     * answers {@code Items.AIR} for a block nobody can hold and never null, so that test stops
     * firing: a ghost block, or anything else registered without an item, would be offered to a
     * picture as an empty stack and drawn as a gap. Named here so that the six places which ask have
     * one answer between them.
     */
    private static Item heldForm(Block block) {
        if (block == null) return null;
        Item item = Item.getItemFromBlock(block);
        return item == null || item == net.minecraft.init.Items.AIR ? null : item;
    }
}
