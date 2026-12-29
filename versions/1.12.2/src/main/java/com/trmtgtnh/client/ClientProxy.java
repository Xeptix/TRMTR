package com.trmtgtnh.client;

import javax.annotation.Nullable;

import net.minecraft.block.state.IBlockState;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.model.ModelResourceLocation;
import net.minecraft.client.renderer.block.statemap.StateMapperBase;
import net.minecraft.client.renderer.color.IBlockColor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.IBlockAccess;
import net.minecraftforge.client.event.ModelBakeEvent;
import net.minecraftforge.client.event.ModelRegistryEvent;
import net.minecraftforge.client.model.ModelLoader;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.relauncher.Side;
import net.minecraftforge.fml.relauncher.SideOnly;

import com.trmtgtnh.CommonProxy;
import com.trmtgtnh.Tags;
import com.trmtgtnh.block.ModBlocks;
import com.trmtgtnh.client.model.GhostBakedModel;
import com.trmtgtnh.client.texture.WearTextures;

/**
 * Everything only a client does: textures, models, block color, and painting ghosts.
 *
 * <p>
 * The same division the 1.7.10 edition has and for the same reason - a dedicated server must never
 * load a class that names the renderer, because it has no renderer to name and dies at class-load
 * time trying. The proxy is the one place the two sides split.
 */
@SideOnly(Side.CLIENT)
public class ClientProxy extends CommonProxy {

    /** Every state of the ghost resolves to this one model, which is then swapped for ours. */
    private static final ModelResourceLocation GHOST_GRASS = new ModelResourceLocation(
        Tags.MOD_ID + ":ghost_grass",
        "normal");

    /** The screen an older trmtr-api jar stops the game on, in place of a crash. See OlderApiScreen. */
    @Override
    public RuntimeException olderApi(com.trmtgtnh.apiload.ApiLoad.Stop stop) {
        return new OlderApiScreen(stop);
    }

    @Override
    public void preInit() {
        super.preInit();
        MinecraftForge.EVENT_BUS.register(WearTextures.class);
        MinecraftForge.EVENT_BUS.register(this);
        inspectionRead = net.minecraftforge.fml.common.Loader.isModLoaded("waila");
        // The enabled resource packs' data files, before Trmt.preInit's first data read, and again after every
        // resource reload.
        PackData.start();
        // Distant Horizons' far terrain told what a worn square looks like (0.9.229, as 1.20.1's), only where that
        // mod is loaded: the plugin is the one class that names it, and a game without it never loads it. See DhPlugin.
        if (net.minecraftforge.fml.common.Loader.isModLoaded("distanthorizons")) {
            com.trmtgtnh.client.dh.DhPlugin.register();
        }
        // The golem's renderer, handed over as a factory because the render manager that a renderer
        // needs does not exist yet. The other edition registers the object itself from here.
        net.minecraftforge.fml.client.registry.RenderingRegistry.registerEntityRenderingHandler(
            com.trmtgtnh.entity.EntityGolemOfWays.class,
            new com.trmtgtnh.client.render.RenderGolemOfWays.Factory());
        // The ways to the settings besides the mod list (0.9.228): the key, /trmt config and the Options-screen
        // button. The game reads the saved key bindings again once every mod has loaded, so a key added here keeps its
        // binding.
        com.trmtgtnh.client.gui.SettingsAccess.register();
        MinecraftForge.EVENT_BUS.register(com.trmtgtnh.client.gui.OptionsButton.EVENTS);
    }

    @Override
    public void postInit() {
        super.postInit();
        // Distant Horizons' color answer for a worn square, bound after that mod's init binds its own grass tint, so the
        // worn color is answered last. See DhPlugin.bindColors.
        if (net.minecraftforge.fml.common.Loader.isModLoaded("distanthorizons")) {
            com.trmtgtnh.client.dh.DhPlugin.bindColors();
        }
    }

    @Override
    public void init() {
        super.init();
        // Grass color, asked per position. This is all that replaces MixinGrassTint, which in the
        // 1.7.10 edition had to make RenderBlocks' identity comparison against Blocks.grass succeed
        // for a block that was not Blocks.grass. 1.12.2 lets a block say what color it is at a
        // place, and there is nothing left to trick.
        Minecraft.getMinecraft()
            .getBlockColors()
            .registerBlockColorHandler(new IBlockColor() {

                @Override
                public int colorMultiplier(IBlockState state, @Nullable IBlockAccess world, @Nullable BlockPos pos,
                    int tintIndex) {
                    if (tintIndex != GhostBakedModel.GRASS_TINT && tintIndex != GhostBakedModel.LIGHT_TINT
                        && tintIndex != GhostBakedModel.COVERED_TINT) return -1;
                    // The path light, multiplied into both: a glow outranks every rule about when ground is
                    // tinted, because somebody chose this color for this square.
                    int glow = world == null || pos == null ? 0
                        : com.trmtgtnh.block.GhostLight.packedAt(world, pos.getX(), pos.getY(), pos.getZ());
                    if (tintIndex == GhostBakedModel.LIGHT_TINT) {
                        return com.trmtgtnh.block.GhostLight.tinted(0xFFFFFF, glow);
                    }
                    // Everything else is the square's one color with the glow in it - the 1.7.10 edition's colorFor:
                    // the covered block's own color while it still wears as its own family, white past it or sunk as
                    // grass. Slot nought carries it on a square's top, fringe and non-lawn flanks (0.9.223), slot two
                    // on a worn stair's faces (0.9.222); breaking and hitting dust asks slot nought with the real
                    // world in hand and gets the same answer.
                    return com.trmtgtnh.block.GhostLight.tinted(
                        com.trmtgtnh.block.BlockGhost.coveredTint(
                            world,
                            pos,
                            Minecraft.getMinecraft()
                                .getBlockColors()),
                        glow);
                }
            }, ModBlocks.ghostGrass());
    }

    /**
     * Sends every state of the ghost to one model location.
     *
     * <p>
     * Without this the model loader would want a blockstate variant for every combination of listed
     * properties. The ghost has none - its wear is unlisted - so there is exactly one, but saying so
     * outright keeps it that way when properties are added later.
     */
    @SubscribeEvent
    public void registerModels(ModelRegistryEvent event) {
        ModelLoader.setCustomStateMapper(ModBlocks.ghostGrass(), new StateMapperBase() {

            @Override
            protected ModelResourceLocation getModelResourceLocation(IBlockState state) {
                return GHOST_GRASS;
            }
        });
        // And the tamper's own: one model per drawn grade, and the rule that picks one per stack.
        // Here rather than in the item's registration because a dedicated server registers the item
        // and has no models at all.
        com.trmtgtnh.client.model.TamperModels.register(com.trmtgtnh.item.ModItems.gradedTamper(), "tamper");
        com.trmtgtnh.client.model.TamperModels.register(
            com.trmtgtnh.item.ModItems.chunkTamper(),
            com.trmtgtnh.item.ModItems.chunkTamper()
                .iconBase());
        // And the Wayfarer's, which has one picture rather than a set: see registerOne.
        com.trmtgtnh.client.model.TamperModels.registerOne(com.trmtgtnh.item.ModItems.magicTamper(), "magic_tamper");
        // The two bottles, each with a picture of its own and nothing to choose between.
        for (com.trmtgtnh.item.Draughts draught : com.trmtgtnh.item.Draughts.values()) {
            com.trmtgtnh.client.model.TamperModels
                .registerOne(com.trmtgtnh.item.ModItems.draught(draught), draught.itemName());
        }
        // The two tools for whoever is tuning the mod, and the golem's egg and its eleven fittings -
        // one picture each, same as the bottles.
        for (com.trmtgtnh.item.GuideBook book : com.trmtgtnh.item.GuideBook.values()) {
            com.trmtgtnh.client.model.TamperModels.registerOne(com.trmtgtnh.item.ModItems.guide(book), book.itemName());
        }
        com.trmtgtnh.client.model.TamperModels.registerOne(com.trmtgtnh.item.ModItems.devTool(), "dev_tool");
        com.trmtgtnh.client.model.TamperModels.registerOne(com.trmtgtnh.item.ModItems.snapshotTool(), "snapshot_tool");
        com.trmtgtnh.client.model.TamperModels.registerOne(com.trmtgtnh.item.ModItems.golemEgg(), "golem_egg");
        for (com.trmtgtnh.entity.GolemUpgrade upgrade : com.trmtgtnh.entity.GolemUpgrade.real()) {
            com.trmtgtnh.client.model.TamperModels
                .registerOne(com.trmtgtnh.item.ModItems.upgrade(upgrade), upgrade.itemName());
        }
    }

    /**
     * Replaces the placeholder the blockstate file names with the model that actually draws wear.
     *
     * <p>
     * The blockstate file points at an ordinary model so the loader has something real to bake and
     * nothing to complain about in the log. What it baked is then thrown away here.
     */
    @SubscribeEvent
    public void bakeModels(ModelBakeEvent event) {
        event.getModelRegistry()
            .putObject(GHOST_GRASS, new GhostBakedModel());
    }

    // ------------------------------------------------------------------
    // The channel's client end
    // ------------------------------------------------------------------

    /**
     * Whether this connection has announced itself to the server yet.
     *
     * <p>
     * One hello per connection, not one per session: the server keeps what a client asked for against
     * that player's id, and a reconnection is a new answer to the same question.
     */
    private boolean announced;

    /** Whether this connection has heard a server's brand since its last login (1.0.2). */
    private volatile boolean brandHeard;

    /**
     * The game's login arrived: this client joined a server, or a proxy moved it to another by sending the login again.
     * A login during a visit is a new server, and until 1.0.2 the visit's {@link #announced} outlived it, its hand-back waiting for a tick with no world, which a proxy's switch never gives, so
     * no hello went to the next server, which sent no rules and no wear, and its ground stood unworn until the client
     * reconnected. So the last visit is handed back as a disconnect hands it back, queued behind what the old server
     * already sent, and the tick after says hello to the new one. A first login meets nothing announced.
     */
    public static void joinedServer() {
        if (!(com.trmtgtnh.Trmt.proxy instanceof ClientProxy)) return;
        SwitchTrace.login(((ClientProxy) com.trmtgtnh.Trmt.proxy).announced);
        ClientProxy client = (ClientProxy) com.trmtgtnh.Trmt.proxy;
        client.brandHeard = false;
        if (client.announced) client.serverMoved();
    }

    /**
     * A respawn arrived: a death, a dimension change, or a proxy's move by respawns alone, which no respawn can tell
     * apart, so it starts no visit (see {@link #heardBrand}). Heard only for the seam's trace and its count (1.0.3,
     * {@link SwitchTrace}): the order of a move's respawns and its brand is what the trace is for.
     */
    public static void heardRespawn(int dimension) {
        if (!(com.trmtgtnh.Trmt.proxy instanceof ClientProxy)) return;
        Minecraft mc = Minecraft.getMinecraft();
        int now = mc.player == null ? dimension : mc.player.dimension;
        SwitchTrace.respawn(dimension, now, ((ClientProxy) com.trmtgtnh.Trmt.proxy).announced);
    }

    /**
     * A server's brand arrived. A game sends it once a login, so a second brand in one connection is a proxy that moved
     * this client to another server by a respawn alone, as BungeeCord does: no login comes, so {@link #joinedServer}
     * never hears it, and the new server, never told hello, sent nothing (1.0.2). Handed back as a new login's last
     * visit is. A respawn is no seam for it, since a death and a dimension change respawn too; the brand is the new
     * server's own first word, forwarded by the proxy. A server that sent its brand twice would only be greeted again.
     * The brand's words are read only for the seam's trace (1.0.3, {@link SwitchTrace}), said before the decision so
     * the line holds what the decision was made from.
     */
    public static void heardBrand(byte[] brand) {
        if (!(com.trmtgtnh.Trmt.proxy instanceof ClientProxy)) return;
        traceBrand(brand);
        ClientProxy client = (ClientProxy) com.trmtgtnh.Trmt.proxy;
        if (client.brandHeard && client.announced) client.serverMoved();
        client.brandHeard = true;
    }

    /** The brand's line and count (see SwitchTrace): what was heard, and the two flags the move is decided from. */
    private static void traceBrand(byte[] brand) {
        ClientProxy client = (ClientProxy) com.trmtgtnh.Trmt.proxy;
        Minecraft mc = Minecraft.getMinecraft();
        boolean ready = mc.world != null && mc.player != null
            && !(mc.currentScreen instanceof net.minecraft.client.gui.GuiDownloadTerrain);
        SwitchTrace.brand(brand, client.brandHeard, client.announced, ready);
    }

    /** The last server's visit handed back, on the client thread, behind what it had already sent. */
    private void serverMoved() {
        com.trmtgtnh.util.MainThread.onClient(new Runnable() {

            @Override
            public void run() {
                handBack();
            }
        });
    }

    /** The last state of the settings modifier this client told the server about. */
    private boolean modifierWasDown;

    /** What this client's last hello said of The One Probe's lines (0.9.224). */
    private boolean probeLinesSaid;

    /**
     * Whether anything on this client reads the numbers an inspection fetches.
     *
     * <p>
     * The block tooltip is the only reader there is, so a client without it never sends a byte of
     * this. Asked once at pre-init, because a mod list does not change inside a session.
     */
    private boolean inspectionRead;

    /**
     * A chunk arriving in the client's world with a record already held is queued for painting, whatever else is
     * switched on, as the 1.7.10 edition's chunk load does: the record often arrives before the blocks it describes,
     * and until 0.9.222 only the optional packet hook, or the rescan up to two seconds later, caught it.
     */
    @SubscribeEvent
    public void onChunkLoad(net.minecraftforge.event.world.ChunkEvent.Load event) {
        net.minecraft.world.chunk.Chunk chunk = event.getChunk();
        if (chunk == null || chunk.getWorld() == null || !chunk.getWorld().isRemote) return;
        if (ClientErosionCache.get()
            .overlay(chunk.x, chunk.z) == null) {
            // No record yet: the server sends none for a chunk with no wear, and sends a worn chunk's statement after the
            // chunk itself (ChunkWatchEvent.Watch), so Distant Horizons' far terrain is told only that the chunk came back
            // bare; where no statement follows in time, whatever it remembered worn here healed while away (0.9.229; see
            // DistantColors.settleBare). No chunk is handed in: this event comes before the chunk's blocks are read
            // (NetHandlerPlayClient.handleChunkData, doPreChunk then Chunk.read), so the chunk handed over is the one held
            // once the wait is over.
            if (DistantColors.pluginRegistered()) DistantColors.arrivedBare(chunk.getWorld(), null, chunk.x, chunk.z);
            return;
        }
        OverlayPainter.get()
            .queueChunk(chunk.x, chunk.z);
    }

    /**
     * A chunk leaving takes its overlay with it, as the 1.7.10 edition's does. Nothing needs restoring: the client is
     * discarding that copy of the world wholesale, and the server sends the chunk's wear again, whole, when it is
     * watched again - unless there is none left to send, which is exactly the case that kept an old record here until
     * 0.9.222: a chunk healed bare or put out while the player was away came back painted from it.
     *
     * <p>
     * Run from this mod's own queue, where the unload's packet put it as it arrived (ClearsInPacketOrder), not from
     * Forge's chunk unload event: that runs from vanilla's queue, in no fixed order with this mod's packets, so a chunk
     * sent again quickly could have its new wear applied first and then wiped.
     */
    public static void forgetChunk(int chunkX, int chunkZ) {
        ClientErosionCache.get()
            .remove(chunkX, chunkZ);
        // Dropped alongside the wear, or a chunk that lost its lights while unloaded would come
        // back still glowing: a chunk with nothing lit in it sends no light packet to say so.
        ClientLightCache.get()
            .remove(chunkX, chunkZ);
        RelightRetry.get()
            .forgetChunk(chunkX, chunkZ);
    }

    /**
     * The client's world being replaced - a join, or a respawn into another dimension - takes every record, light and
     * queued chunk with it. Both caches are filed by chunk position alone, so until 0.9.222 the last dimension's
     * records sat on the next one's chunks at the same coordinates.
     *
     * <p>
     * Run from this mod's own queue, where the join's or the respawn's packet put it as it arrived
     * (ClearsInPacketOrder), not from Forge's world unload event, for the reason {@link #forgetChunk} gives: the wear
     * of the chunks round the arrival point, sent straight after the respawn, could be applied first and then wiped,
     * and the old world's backlog applied after it into the new one.
     */
    public static void forgetWorld() {
        ClientErosionCache.get()
            .clear();
        ClientLightCache.get()
            .clear();
        RelightRetry.get()
            .clear();
        OverlayPainter.get()
            .clearQueue();
    }

    /**
     * Says hello once the client is actually in a world, and hands everything back on the way out.
     *
     * <p>
     * A tick rather than a join event because it is the plainest test of the thing that matters -
     * that there is a world and a player in it to be told about. The 1.7.10 edition does the same,
     * and this is one of the few places where the two are the same line for line.
     */
    @SubscribeEvent
    public void onClientTick(net.minecraftforge.fml.common.gameevent.TickEvent.ClientTickEvent event) {
        if (event.phase != net.minecraftforge.fml.common.gameevent.TickEvent.Phase.END) return;
        // The hold a ghost takes while its dust is spawned, let go of here, above the world check as the 1.7.10
        // edition's is: a tick is the smallest window that covers the spawn (0.9.223).
        com.trmtgtnh.client.model.GhostDust.release();
        com.trmtgtnh.util.MainThread.drainClient();
        // A fresh allowance of moving-layer uploads, every tick, above the world check as the 1.7.10 edition
        // has it. Missing until 0.9.219: the allowance starts closed and nothing ever opened it, so the lava and
        // water seen through worn Chisel stone never moved past its first frame.
        com.trmtgtnh.client.texture.InnerLayers.newTick();

        Minecraft mc = Minecraft.getMinecraft();
        // A press of the settings key or a /trmt config, answered once the chat that ran it has closed.
        com.trmtgtnh.client.gui.SettingsAccess.tick(mc);
        if (mc.world == null || mc.player == null) {
            handBack();
            // With no world too, as the 1.7.10 edition services it above its world check: a look changed at the
            // main menu has to take there, since going into a world stitches nothing, and a rebuild asked for on
            // the way out runs before the next world rather than in the middle of joining it.
            serviceRestitch();
            return;
        }
        // The wear backups' question in single player, once the world is in view and nothing else is open (0.9.229).
        com.trmtgtnh.client.gui.GuiWearRestore.tick(mc);
        // The moving pictures near the player, let go of beyond the render distance once a second (SeenPictures).
        if (mc.world.getTotalWorldTime() % 20L == 0L) {
            com.trmtgtnh.client.texture.InnerLayers
                .pruneSeen(mc.player.posX, mc.player.posZ, mc.gameSettings.renderDistanceChunks * 16);
        }
        if (!announced) {
            announced = true;
            probeLinesSaid = com.trmtgtnh.config.TrmtConfig.probeLines;
            com.trmtgtnh.network.TrmtNetwork.sendHello(com.trmtgtnh.config.TrmtConfig.showErosion);
            // A visit begun, counted and, in a harness run, said (1.0.3, SwitchTrace).
            SwitchTrace.hello();
            // And, once a session, the player is told when this jar is a snapshot (0.9.223).
            SnapshotNotice.joined(mc);
        }

        // Only while a tamper is in hand, and only when it changes, so a player who never holds one
        // never sends a byte of this. Sent on the transition rather than with the click, which is the
        // whole reason it works: a message sent a tick before a click arrives before that click,
        // whereas a modifier sent alongside one would be racing the click it is meant to qualify.
        // Either hand: a chunk tamper in the off hand opens its screen on a modifier click too, and until 0.9.222 the
        // server was never told the modifier was down, so the same click also mended or pinned.
        boolean relevant = mc.player.getHeldItemMainhand()
            .getItem() instanceof com.trmtgtnh.item.ItemChunkTamper
            || mc.player.getHeldItemOffhand()
                .getItem() instanceof com.trmtgtnh.item.ItemChunkTamper;
        // The One Probe's lines are written on the server, so a change to the switch that hides them is said there,
        // in a hello, from whichever screen or file it was changed in (0.9.224). The hello answers with the player's
        // surroundings again, as the overlay's own switch does; it is a setting, changed by hand, and rarely.
        if (com.trmtgtnh.config.TrmtConfig.probeLines != probeLinesSaid) {
            probeLinesSaid = com.trmtgtnh.config.TrmtConfig.probeLines;
            com.trmtgtnh.network.TrmtNetwork.sendHello(com.trmtgtnh.config.TrmtConfig.showErosion);
        }

        boolean down = relevant && modifierHeld();
        if (down != modifierWasDown) {
            modifierWasDown = down;
            com.trmtgtnh.network.TrmtNetwork.sendModifier(down);
        }

        // Put in place once, from here rather than from start-up: JourneyMap builds its own tables
        // as a world loads, and a BlockMD asked for before then is one it will replace.
        com.trmtgtnh.client.journeymap.JourneyMapColors.tick();
        OverlayPainter.get()
            .tick();
        // The re-lights the game turned down while the chunks round them were still arriving, done now they are.
        RelightRetry.get()
            .tick(lightOf(mc.world));
        // The chunks round the camera whose blending pass is drawn in an order sorted from somewhere else, sorted
        // again (0.9.229): a sunk window's sides otherwise come out over the tops in front of them.
        com.trmtgtnh.client.render.TranslucentOrder.keepRound(mc);
        askAboutCrosshair(mc);
        // At the end of the client's tick, after its clicks: whether a chunk tamper's press is still held.
        followTheAttackKey(mc);
        serviceRestitch();
    }

    /**
     * Tells a chunk tamper's press, each client tick, whether the attack key is still held on a block (0.9.229).
     *
     * <p>
     * The game's own reading of a held key for digging, as {@code Minecraft.runTick} hands it to
     * {@code sendClickBlockToController}: no screen, the window in front and the key down, and the crosshair on a
     * block. The left-clicks alone cannot say it, since the game's dig delay sends none for several ticks of a held
     * key; see {@code ReinforceGestures.heldThrough}.
     */
    private static void followTheAttackKey(Minecraft mc) {
        net.minecraft.util.math.RayTraceResult target = mc.objectMouseOver;
        com.trmtgtnh.item.ReinforceGestures.clientTicked(
            mc.currentScreen == null && mc.inGameHasFocus && mc.gameSettings.keyBindAttack.isKeyDown(),
            target != null && target.typeOfHit == net.minecraft.util.math.RayTraceResult.Type.BLOCK,
            mc.player.ticksExisted);
    }

    /**
     * Fetches the server's exact numbers for whatever the crosshair is on, for a tooltip to read.
     *
     * <p>
     * A client can see only what it was sent, which is enough to paint a square and not enough to
     * answer a question about one. Asked only while something is reading the answers - which out of
     * the box means a block-tooltip mod - so a client with no reader never sends a byte of this.
     *
     * <p>
     * Worn ground is asked about the moment its ghost is in view. A reinforcement or a spawn ward can
     * sit on a block that shows nothing, so while either feature is on the crosshair block is asked
     * about whatever it is; the server only answers when it has a record, so a plain block costs a
     * request and no reply. Asking only while reinforcement was on left a client with wards alone
     * never asking about an unworn floor.
     */
    private void askAboutCrosshair(Minecraft mc) {
        net.minecraft.util.math.RayTraceResult target = mc.objectMouseOver;
        if (target == null || target.typeOfHit != net.minecraft.util.math.RayTraceResult.Type.BLOCK) {
            InspectionCache.clear();
            return;
        }
        net.minecraft.util.math.BlockPos at = target.getBlockPos();
        if (at == null) {
            InspectionCache.clear();
            return;
        }
        // Digging and placing make the server send the block back, and placing the one it was set against
        // too, each over the ghost standing there - which reads in game as a path healing the instant it is
        // swung at. Those are the crosshair block and its neighbours, so all seven are looked at again every
        // tick, as the 1.7.10 edition's verifyInteraction does (0.9.222).
        OverlayPainter painter = OverlayPainter.get();
        painter.verifyPosition(mc.world, at.getX(), at.getY(), at.getZ());
        if (com.trmtgtnh.util.InspectionReach.asks(
            inspectionRead,
            mc.world.getBlockState(at)
                .getBlock() instanceof com.trmtgtnh.block.BlockGhost,
            com.trmtgtnh.config.TrmtConfig.reinforceEnabled,
            com.trmtgtnh.config.TrmtConfig.wardEnabled)) {
            InspectionCache.poll(at.getX(), at.getY(), at.getZ());
        } else {
            InspectionCache.clear();
        }
        painter.verifyPosition(mc.world, at.getX(), at.getY() - 1, at.getZ());
        painter.verifyPosition(mc.world, at.getX(), at.getY() + 1, at.getZ());
        painter.verifyPosition(mc.world, at.getX() - 1, at.getY(), at.getZ());
        painter.verifyPosition(mc.world, at.getX() + 1, at.getY(), at.getZ());
        painter.verifyPosition(mc.world, at.getX(), at.getY(), at.getZ() - 1);
        painter.verifyPosition(mc.world, at.getX(), at.getY(), at.getZ() + 1);
    }

    // ------------------------------------------------------------------
    // Rebuilding the pictures
    // ------------------------------------------------------------------

    /** Why a rebuild is waiting, or null when none is. */
    private String restitchWanted;

    /** Ticks left before it runs, so a run of edits costs one rebuild rather than one apiece. */
    private int restitchIn;

    private static final int RESTITCH_DELAY = 40;

    /**
     * Asks for the wear pictures to be built again.
     *
     * <p>
     * Everything a wear texture is made of is read while the atlas is being stitched, and nothing outside a
     * stitch can change one - so a setting that decides what a picture looks like does nothing whatever until
     * the next one. The other edition answered that for a long time by asking the player to press F3+T, which
     * is a debug keybinding, reloads every pack, language, sound and atlas in the game rather than the one
     * that matters, and is not a thing anybody should have to know to make a setting they just changed take
     * effect.
     */
    public void requestRestitch(String reason) {
        if (restitchWanted == null) com.trmtgtnh.Trmt.LOG.info("Rebuilding the wear pictures: {}", reason);
        restitchWanted = reason;
        restitchIn = 0;
    }

    /**
     * Runs a pending rebuild once the countdown is out and the moment is right.
     *
     * <p>
     * Held while a world is part way through loading, which has nobody to warn yet: the rules a server sends on
     * joining are one of the ways in here, and that arrival would otherwise be a silent freeze in the middle of
     * joining, which reads as a crash. The warning is given here rather than where the rebuild was asked for,
     * so that it is given at a moment somebody can read it.
     */
    private void serviceRestitch() {
        if (restitchWanted == null) return;
        Minecraft mc = Minecraft.getMinecraft();
        // Held while one of this mod's own screens is open. Neither pauses the game, so the work would land with
        // the player still looking at the editor part way through a set of changes; closing it is the moment to
        // spend the time, and holding collapses a session of edits into one rebuild. The 1.7.10 edition's first
        // hold, missing here until 0.9.219.
        net.minecraft.client.gui.GuiScreen screen = mc.currentScreen;
        if (screen instanceof com.trmtgtnh.client.gui.GuiWearEditor
            || screen instanceof com.trmtgtnh.client.gui.GuiWearTable) {
            restitchIn = 0;
            return;
        }
        if (mc.world != null && mc.player == null) {
            restitchIn = 0;
            return;
        }
        if (mc.world == null && (mc.currentScreen instanceof net.minecraft.client.multiplayer.GuiConnecting
            || com.trmtgtnh.Trmt.serverThreadAlive())) {
            restitchIn = 0;
            return;
        }
        if (restitchIn <= 0) {
            tell(
                net.minecraft.util.text.TextFormatting.GRAY + "[TRMT] "
                    + restitchWanted
                    + " Rebuilding them now - the game will stop responding for up to half a minute.");
            restitchIn = RESTITCH_DELAY;
            return;
        }
        if (--restitchIn > 0) return;
        restitchWanted = null;
        restitchPictures();
    }

    /**
     * Stitches the block atlas again and bakes every model against it, and nothing else.
     *
     * <p>
     * The other edition reloads the block atlas alone, which is right there and wrong here. 1.7.10 asks a block
     * for its icon as it draws; 1.12.2 bakes a sprite's coordinates into every quad of every model when the
     * models are baked, so an atlas stitched again without baking again moves every sprite out from under every
     * model in the game. Reloading the model manager does both - and only those: not the packs, not the
     * languages, not the sounds, which is what {@code refreshResources} would cost.
     *
     * <p>
     * Two more listeners hold sprites from the atlas the stitch replaces, and are told after it as the full reload
     * tells them (0.9.223): the item renderer's model cache, which keeps each item's baked model, and the block
     * renderer's fluid sprites, which water and lava are drawn from. Left out, an atlas that stitches to a different
     * layout - as a large pack's does, Chisel's on 1.12.2 - drew water, lava and every held or listed item with
     * whatever picture had come to sit where theirs used to. The 1.16.5 edition's narrow rebuild reloads the same
     * three.
     */
    private void restitchPictures() {
        Minecraft mc = Minecraft.getMinecraft();
        net.minecraft.client.renderer.block.model.ModelManager models = com.trmtgtnh.client.texture.ModelFaces
            .modelManager();
        if (models == null) {
            com.trmtgtnh.Trmt.LOG
                .warn("The model manager could not be reached, so every resource is being reloaded instead");
            mc.refreshResources();
            return;
        }
        try {
            models.onResourceManagerReload(mc.getResourceManager());
            mc.getRenderItem()
                .onResourceManagerReload(mc.getResourceManager());
            mc.getBlockRendererDispatcher()
                .onResourceManagerReload(mc.getResourceManager());
        } catch (RuntimeException failed) {
            // Not cosmetic, unlike almost everything else this queue runs. A reload deletes the atlas's own
            // texture before it builds the replacement, so a stitch that throws half way leaves every block in
            // the game untextured with one line in the log.
            com.trmtgtnh.Trmt.error("Rebuilding the wear pictures failed; reloading every resource instead", failed);
            tell(
                net.minecraft.util.text.TextFormatting.RED
                    + "[TRMT] The wear pictures could not be rebuilt. Reloading resources - if the world still looks wrong, restart the game.");
            mc.refreshResources();
            return;
        }
        if (mc.renderGlobal != null) mc.renderGlobal.loadRenderers();
    }

    private static void tell(String message) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player != null) mc.player.sendMessage(new net.minecraft.util.text.TextComponentString(message));
    }

    @Override
    public void readConfigScreenEdits() {
        com.trmtgtnh.client.gui.ConfigAdapter.readBack();
    }

    @Override
    public void tellServerOwnsGeometry() {
        tell(
            net.minecraft.util.text.TextFormatting.GRAY
                + "[TRMT] How deep and how finely ground wears here is this server's to set, so those stay as it sent them. Your change is saved and takes effect as soon as you leave.");
    }

    /**
     * What a change of settings means for this client.
     *
     * <p>
     * A reload runs wherever it was asked for, and in single player that is the server thread. Everything here
     * belongs to the client: its world, its painter, its chat.
     */
    @Override
    public void onConfigChanged(final com.trmtgtnh.config.ConfigReload.Delta delta) {
        if (delta == null || !delta.any()) return;
        com.trmtgtnh.util.MainThread.onClient(new Runnable() {

            @Override
            public void run() {
                applyLocally(delta);
            }
        });
    }

    private void applyLocally(com.trmtgtnh.config.ConfigReload.Delta delta) {
        if (delta.textures) requestRestitch("Wear textures changed.");
        if (delta.needsRepaint()) {
            // Always off before on. Painting is skipped where a ghost already stands, so a block that has just
            // stopped being tracked would otherwise keep the one it has for ever.
            OverlayPainter painter = OverlayPainter.get();
            painter.restoreAll();
            if (com.trmtgtnh.config.TrmtConfig.enabled && com.trmtgtnh.config.TrmtConfig.overlayVisible()) {
                painter.repaintAll();
            }
        }
        // The server stops spending bandwidth on a player who cannot see the result. The player's own choice,
        // as the first hello sends, rather than what is visible: a server that remembered visibility as the
        // player's wish kept sending wear to somebody who had switched it off.
        if (delta.showErosionMoved && announced) {
            com.trmtgtnh.network.TrmtNetwork.sendHello(com.trmtgtnh.config.TrmtConfig.showErosion);
        }
        if (delta.showErosionMoved && !com.trmtgtnh.config.TrmtConfig.showErosion
            && com.trmtgtnh.config.TrmtConfig.overlayForced) {
            tell(
                net.minecraft.util.text.TextFormatting.YELLOW
                    + "[TRMT] This server has worn ground you can walk down into, so path visuals cannot be switched off here. Your setting will apply everywhere else.");
        }
        // Last, because the table this asks for is installed from the queue and repaints on its own. An edit
        // made on the config screen mid-visit - a block added to a family, one excluded - publishes a table the
        // server may not be using, and until 0.9.219 nothing here ever looked again.
        recheckServerTable();
    }

    /**
     * Gives this client its own settings back when it leaves a server.
     *
     * <p>
     * The 1.7.10 edition's hand-back. Until 0.9.219 this one asked whether the chains had moved before
     * reading its own file back - so before anything had rebuilt them, and the answer was always no -
     * and never rebuilt the table: a family this client had switched off, resolved into the table for
     * the visit, went on wearing in the next world it opened, by the last server's numbering, until a
     * reload. A client that keeps a server's rules, surface table or wear after leaving shows the next
     * world the last one's roads.
     */
    private void handBack() {
        // A snapshot screen asked for and never answered opens on nothing that comes later (0.9.228). Before the
        // early return, because leaving a world is leaving it whether or not a server's rules were held.
        snapshotScreenAsked = false;
        if (!announced) return;
        announced = false;
        // The server forgot the modifier the moment this connection went; if this did not forget it
        // too, a client that left with the key down would never send the transition again, and the
        // next server would be told the key was held only when it was finally let go.
        modifierWasDown = false;
        serverPricing = null;
        mayEditFamilies = false;
        // And the map's coalescing, so the first square painted in the next world is told about
        // whatever the last one in this world happened to be.
        com.trmtgtnh.client.xaero.XaeroMinimap.reset();
        com.trmtgtnh.client.journeymap.JourneyMapColors.reset();
        com.trmtgtnh.client.InspectionCache.clear();
        ApiInspection.clear();
        // Released before the read rather than after, because this read is the designed hand-back and the
        // one read that must not have a server's numbers put back into it. The appearance sets are taken
        // first because the held rules say what the server wanted, not what this client's own file says,
        // and only rebuilding the chains out of that file answers it.
        int[] underServer = com.trmtgtnh.config.ServerRules.chainAppearances();
        com.trmtgtnh.config.ServerRules.release();
        // The older server's line is said once a visit, and this is where a visit's rules are dropped (0.9.228).
        OlderServerNotice.left();
        // And the server's protocol, so the next server is sent no message before its own rules say it reads it.
        com.trmtgtnh.network.TrmtNetwork.leftServer();
        // The server's wear patterns are the visit's (trmtr-api 1.1.0): let go, and the pictures built again where a
        // pattern some block draws was the server's.
        long patternsUnderServer = drawnPatterns();
        com.trmtgtnh.client.texture.PatternSet.release();
        if (drawnPatterns() != patternsUnderServer) {
            requestRestitch("Back on the wear patterns your own files give.");
        }
        // Before the read and the rebuild below, so the rebuild publishes this client's own table rather
        // than publishing the visit's again.
        boolean tableHandedBack = com.trmtgtnh.surface.SurfaceRegistry.releaseServerTable();
        serverNamedTable = 0L;
        tableAskedFor = 0L;
        com.trmtgtnh.config.TrmtConfig.read();
        boolean appearancesHandedBack = com.trmtgtnh.config.ServerRules.appearancesMovedFrom(underServer);
        boolean enabledHandedBack = com.trmtgtnh.config.ServerRules.enabledMovedFrom(underServer);
        // Nothing is put back into the world first: it is the world being left, and it is thrown away
        // whole. What must not survive is the queue, which names chunks of a world that is gone.
        OverlayPainter.get()
            .clearQueue();
        ClientErosionCache.get()
            .clear();
        ClientLightCache.get()
            .clear();
        RelightRetry.get()
            .clear();
        // The mirror of the join, here rather than left to the next reload: a family this client had
        // switched off can have been resolved into its table for the visit, and leaving it there would go
        // on trampling ground the player's own file had said to leave alone.
        if (enabledHandedBack || tableHandedBack) resettleSurfaces();
        // The settle switch was the server's for the visit (0.9.223), and the read above handed this client's own
        // back: what settles is marked again from it.
        com.trmtgtnh.erosion.PhysicalDecay.markSettlingBlocks();
        if (tableHandedBack) com.trmtgtnh.client.gui.WearIcons.reset();
        // A client that wore a server's chains needs its own pictures back.
        if (appearancesHandedBack) requestRestitch("Back on the materials your own config draws.");
        // The server's rules for this player's own settings last (0.9.229): let go and read again on their own, after
        // the hand-back above, so what the read moves is theirs alone and a rebuild of the pictures is asked for only
        // where a setting they are built from actually changes - as a server clearing its list does.
        if (com.trmtgtnh.config.ClientSettingsHeld.held()) {
            com.trmtgtnh.config.ClientSettingsHeld.release();
            com.trmtgtnh.config.ConfigReload.fromClientRules();
        }
    }

    // -- packet sinks --

    @Override
    public void handleChunkErosion(int chunkX, int chunkZ, int[] keys, short[] states) {
        ClientErosionCache cache = ClientErosionCache.get();
        ClientErosionCache.ChunkOverlay previous = cache.overlay(chunkX, chunkZ);
        // Before the overlay is replaced, because it is the only record of what each ghost was
        // covering. See OverlayPainter.restoreVanished.
        OverlayPainter.get()
            .restoreVanished(Minecraft.getMinecraft().world, previous, keys);
        cache.put(chunkX, chunkZ, ClientErosionCache.build(chunkX, chunkZ, keys, states, previous));
        // Distant Horizons' far terrain told of every square this statement no longer lists, healed while away or just
        // lifted above, so it stops drawing them worn (0.9.229; see DistantColors). Nothing where it is not loaded.
        if (DistantColors.pluginRegistered()) {
            net.minecraft.client.multiplayer.WorldClient world = Minecraft.getMinecraft().world;
            DistantColors.restated(world, heldChunk(world, chunkX, chunkZ), chunkX, chunkZ, keys, previous);
        }
        // Any square already painted whose record has just crossed into or out of sunk. See relightIfMoved.
        if (keys != null && states != null) {
            for (int i = 0; i < keys.length && i < states.length; i++) {
                short before = previous == null ? com.trmtgtnh.erosion.ErosionState.NONE : previous.stateAt(keys[i]);
                relightIfMoved(
                    before,
                    states[i],
                    (chunkX << 4) + com.trmtgtnh.erosion.ErosionKey.localX(keys[i]),
                    com.trmtgtnh.erosion.ErosionKey.y(keys[i]),
                    (chunkZ << 4) + com.trmtgtnh.erosion.ErosionKey.localZ(keys[i]));
            }
        }
        OverlayPainter.get()
            .queueChunk(chunkX, chunkZ);
        redrawColumn(chunkX, chunkZ, keys);
    }

    /**
     * Re-lights a painted square whose record has just crossed into or out of sunk.
     *
     * <p> A ghost stops all light until its ground sinks and none once it has ({@code
     * BlockGhost.getLightOpacity}), and that answer is read from the record rather than from the block.
     * The 1.7.10 edition gets the re-light for nothing: sinking swaps a ghost for its separate sunken
     * variant, and a block that changes is always re-lit. One ghost standing in for both never changes
     * block when it sinks, so the change has to be told - or the cell keeps the darkness it had while it
     * was a whole block. Vanilla's renderer never reads that cell for a sunken top; the Sodium family
     * does, and the 1.16.5 edition's second demonstrate yard drew darker the deeper it was worn, under
     * Rubidium only. The same light was wrong here, where nothing yet draws from it.
     *
     * <p>
     * Only a square already painted is told. One about to be painted is re-lit by the paint itself,
     * because its answer differs from the block it replaces, and a chunk arriving whole would otherwise
     * re-light every square in it for nothing.
     */
    private static void relightIfMoved(short before, short after, int x, int y, int z) {
        if (!lightAnswerMoved(before, after)) return;
        net.minecraft.world.World world = Minecraft.getMinecraft().world;
        if (world == null) return;
        BlockPos pos = new BlockPos(x, y, z);
        if (!(world.getBlockState(pos)
            .getBlock() instanceof com.trmtgtnh.block.BlockGhost)) return;
        // Through the retry rather than straight to the world: the world re-lights nothing unless every chunk
        // within sixteen blocks is loaded, says nothing when it refuses, and is never asked again (RelightRetry).
        RelightRetry.get()
            .relight(lightOf(world), x, y, z);
    }

    /**
     * The world as {@link RelightRetry} asks it: whether the game will re-light a square now, by the game's own test,
     * the re-light, and the redraw after it.
     */
    static RelightRetry.Light lightOf(final net.minecraft.world.World world) {
        return new RelightRetry.Light() {

            @Override
            public boolean loadedRound(int x, int y, int z) {
                return world.isAreaLoaded(new BlockPos(x, y, z), RelightRetry.LIGHT_REACH, false);
            }

            @Override
            public void relight(int x, int y, int z) {
                world.checkLight(new BlockPos(x, y, z));
            }

            @Override
            public void redraw(int x0, int y0, int z0, int x1, int y1, int z1) {
                world.markBlockRangeForRenderUpdate(x0, y0, z0, x1, y1, z1);
            }
        };
    }

    /** Whether a record moving from one state to the other changes the square's answer to the light engine. */
    static boolean lightAnswerMoved(short before, short after) {
        return (com.trmtgtnh.erosion.ErosionState.sinkOf(before) > 0)
            != (com.trmtgtnh.erosion.ErosionState.sinkOf(after) > 0);
    }

    @Override
    public void handleDelta(int x, int y, int z, short state) {
        int chunkX = x >> 4;
        int chunkZ = z >> 4;
        ClientErosionCache cache = ClientErosionCache.get();
        ClientErosionCache.ChunkOverlay previous = cache.overlay(chunkX, chunkZ);
        int key = com.trmtgtnh.erosion.ErosionKey.packWorld(x, y, z);
        if (state == com.trmtgtnh.erosion.ErosionState.NONE && previous != null) {
            // A cleared position has to be put back before its record is dropped, or the ghost
            // would be stranded with nothing left to say what it was covering.
            OverlayPainter.get()
                .restoreSingle(Minecraft.getMinecraft().world, chunkX, chunkZ, key, previous.originAt(key), previous.stateAt(key));
        }
        cache.put(chunkX, chunkZ, ClientErosionCache.withSingle(previous, chunkX, chunkZ, key, state));
        // Distant Horizons' far terrain told the square has healed, so it stops drawing it worn (0.9.229; see
        // DistantColors). Nothing where it is not loaded.
        if (state == com.trmtgtnh.erosion.ErosionState.NONE && DistantColors.pluginRegistered()) {
            net.minecraft.client.multiplayer.WorldClient world = Minecraft.getMinecraft().world;
            DistantColors.cleared(world, heldChunk(world, chunkX, chunkZ), x, y, z, previous != null && previous.indexOf(key) >= 0);
        }
        relightIfMoved(
            previous == null ? com.trmtgtnh.erosion.ErosionState.NONE : previous.stateAt(key),
            state,
            x,
            y,
            z);
        OverlayPainter.get()
            .queueChunk(chunkX, chunkZ);
        // And the mesh asked for directly, because the painter cannot always tell that anything
        // happened. A square already painted stays painted - a ghost is a ghost - and what it draws
        // is worked out from the record at every rebuild, so a record moving along its chain changes
        // the picture without the painter touching a block. Nothing else would ask for the rebuild.
        redrawAt(x, y, z);
        // And a minimap that reads the world, which is told by nothing else: this mod never sends a
        // block packet, so a map keeping what it drew keeps it for ever (0.9.222).
        com.trmtgtnh.client.xaero.XaeroMinimap.chunkChanged(Minecraft.getMinecraft().world, x, z);
    }

    @Override
    public void handleClearAll() {
        // The chunks that held wear, for Distant Horizons' far terrain below: taken before the caches go.
        java.util.List<long[]> held = new java.util.ArrayList<long[]>();
        if (DistantColors.pluginRegistered()) {
            for (ClientErosionCache.ChunkOverlay overlay : ClientErosionCache.get()
                .overlays()) held.add(new long[] { overlay.chunkX, overlay.chunkZ });
        }
        // Put back before the caches go, since the caches are the only record of what to put back.
        OverlayPainter.get()
            .restoreAll();
        ClientErosionCache.get()
            .clear();
        ClientLightCache.get()
            .clear();
        RelightRetry.get()
            .clear();
        // Distant Horizons' far terrain: nothing remembered stands, and each chunk whose ghosts were just lifted is
        // handed to it again (0.9.229; see DistantColors).
        DistantColors.forgetAll();
        net.minecraft.client.multiplayer.WorldClient world = Minecraft.getMinecraft().world;
        for (long[] chunk : held) {
            DistantColors.painted(world, heldChunk(world, (int) chunk[0], (int) chunk[1]), (int) chunk[0], (int) chunk[1]);
        }
    }

    /**
     * A chunk of the client's world as it holds it, or null where it holds none - for Distant Horizons to read again,
     * which must never be handed the empty stand-in the client gives for a chunk it has not got (0.9.229). Asked
     * of DistantColors.heldChunk, the same answer it gives for whether a chunk is held.
     */
    static Object heldChunk(net.minecraft.client.multiplayer.WorldClient world, int chunkX, int chunkZ) {
        return DistantColors.heldChunk(world, chunkX, chunkZ);
    }

    @Override
    public void handleChunkLight(int chunkX, int chunkZ, int[] keys, byte[] values) {
        ClientLightCache.get()
            .put(chunkX, chunkZ, keys, values);
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world != null && keys != null) {
            // The client keeps a block-light map of its own and works it out itself, so a glow that has
            // just arrived is propagated here before anything is redrawn - or the mesh is rebuilt against
            // the old light and the square stays dark until something else disturbs it.
            for (int key : keys) {
                mc.world.checkLightFor(
                    net.minecraft.world.EnumSkyBlock.BLOCK,
                    new net.minecraft.util.math.BlockPos(
                        (chunkX << 4) + com.trmtgtnh.erosion.ErosionKey.localX(key),
                        com.trmtgtnh.erosion.ErosionKey.y(key),
                        (chunkZ << 4) + com.trmtgtnh.erosion.ErosionKey.localZ(key)));
            }
        }
        redrawColumn(chunkX, chunkZ, keys);
    }

    @Override
    public void handleLightDelta(int x, int y, int z, int packed) {
        ClientLightCache.get()
            .set(x, y, z, packed);
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        // Propagate first, then redraw - the other order rebuilds the mesh against the old light. And
        // as far as the glow can reach rather than one square, because a light's whole point is the
        // ground around it.
        mc.world.checkLightFor(net.minecraft.world.EnumSkyBlock.BLOCK, new net.minecraft.util.math.BlockPos(x, y, z));
        int reach = 16;
        mc.world.markBlockRangeForRenderUpdate(
            x - reach,
            Math.max(0, y - reach),
            z - reach,
            x + reach,
            Math.min(255, y + reach),
            z + reach);
    }

    /**
     * A square's glow as this client holds it.
     *
     * <p>
     * Asked from mesher threads as well as this one, through the ghost's light value and its tint. The
     * cache is written as immutable snapshots so those reads need no lock; a read that races a chunk
     * going away is still possible, and dark is the least-wrong answer to it.
     */
    @Override
    public int clientLightLevel(int x, int y, int z) {
        try {
            return ClientLightCache.get()
                .levelAt(x, y, z);
        } catch (RuntimeException racingAnUnload) {
            return 0;
        }
    }

    @Override
    public int clientLightPacked(int x, int y, int z) {
        try {
            return ClientLightCache.get()
                .at(x, y, z);
        } catch (RuntimeException racingAnUnload) {
            return 0;
        }
    }

    /**
     * Asks for the meshes a chunk packet's squares sit in to be rebuilt, and no more.
     *
     * <p>
     * Over the heights the packet names rather than the whole column, because a chunk is sixteen
     * sections tall and a road occupies one or two of them: marking all sixteen would rebuild
     * fourteen meshes of sky and bedrock for every chunk that arrived.
     */
    private static void redrawColumn(int chunkX, int chunkZ, int[] keys) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null || keys == null || keys.length == 0) return;
        int minY = 255;
        int maxY = 0;
        for (int key : keys) {
            int y = com.trmtgtnh.erosion.ErosionKey.y(key);
            if (y < minY) minY = y;
            if (y > maxY) maxY = y;
        }
        mc.world.markBlockRangeForRenderUpdate(
            chunkX << 4,
            minY,
            chunkZ << 4,
            (chunkX << 4) + 15,
            maxY,
            (chunkZ << 4) + 15);
    }

    /** Asks for the mesh around one square to be rebuilt. The game widens it by a block itself. */
    private static void redrawAt(int x, int y, int z) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return;
        mc.world.markBlockRangeForRenderUpdate(x, y, z, x, y, z);
    }

    // -- what a ghost asks about itself --

    /**
     * The record a ghost should draw and stand on: what the server sent, as the world around the
     * square now changes it.
     *
     * <p>
     * Two things change it, and both are about the block above. Something planted there holds the
     * ground at the end of the run it takes on the face it still has - as worn as this ground can
     * look while still being this ground - and what it has actually taken goes on being counted and
     * is simply not shown: break the plant and the square catches up at once. And a block built on
     * top, where the setting says so, keeps the wear drawn but fills the square's cube again: what a
     * block on top spoils is the dip, not the path.
     *
     * <p>
     * The other edition works both out in the painter and bakes the answer into which ghost it
     * writes. Here they are worked out wherever a ghost is asked, from whichever view of the world
     * the asker was handed - on a mesher thread, the snapshot the game built for that thread - so a
     * plant set down re-meshes the square beneath it through vanilla's own neighbour update and
     * the picture follows without the painter being told.
     */
    @Override
    public short ghostRecordAt(net.minecraft.world.IBlockAccess world, int x, int y, int z) {
        short record;
        int packedOrigin;
        try {
            ClientErosionCache cache = ClientErosionCache.get();
            record = cache.stateAt(x, y, z);
            packedOrigin = cache.originAt(x, y, z);
        } catch (RuntimeException racingAnUnload) {
            // A read that raced a chunk going away. Untouched is the least-wrong answer.
            return com.trmtgtnh.erosion.ErosionState.NONE;
        }
        // A record dropped while its ghost still stands, kept for the tick the ghost outlives it: the ghost is
        // drawn from it, as the 1.7.10 edition's stand-in goes on being drawn as its own family and stage.
        if (record == com.trmtgtnh.erosion.ErosionState.NONE && world != null) {
            short kept = ClientErosionCache.get()
                .keptAt(x, y, z);
            if (kept != com.trmtgtnh.erosion.ErosionState.NONE && world.getBlockState(new net.minecraft.util.math.BlockPos(x, y, z))
                .getBlock() instanceof com.trmtgtnh.block.BlockGhost) record = kept;
        }
        if (!com.trmtgtnh.block.BlockGhost.shows(record) || world == null) return record;

        com.trmtgtnh.surface.SurfaceFamily appearance = com.trmtgtnh.erosion.ErosionState.familyOf(record);
        int layer = com.trmtgtnh.erosion.ErosionState.layerOf(record);
        int sink = com.trmtgtnh.erosion.ErosionState.sinkOf(record);
        boolean changed = false;

        if (packedOrigin >= 0 && com.trmtgtnh.erosion.GroundCover.holdsAt(world, x, y, z)) {
            IBlockState under = net.minecraft.block.Block.getStateById(packedOrigin);
            // The chain the block underneath follows: its own, where a data file gives it one.
            com.trmtgtnh.erosion.ErosionChain.Chain chain = com.trmtgtnh.surface.SurfaceRegistry.chainOf(
                under.getBlock(),
                under.getBlock()
                    .getMetaFromState(under));
            int flat = chain.base == null ? -1 : chain.lastFlatIndex();
            if (flat >= 0) {
                int at = chain.indexOf(appearance, layer, sink);
                if (at < 0 || at > flat) {
                    com.trmtgtnh.surface.SurfaceFamily held = chain.familyAt(flat);
                    int heldLayer = chain.stageAt(flat);
                    if (held != null && heldLayer >= 0) {
                        appearance = held;
                        layer = heldLayer;
                        sink = 0;
                        changed = true;
                    }
                }
            }
        }

        // A solid block standing on it holds it full on both sides whatever this player's settings say (0.9.229): see
        // GroundCover.roofedAt. Under a full drift the settings decide, as they always have.
        if (sink > 0 && (com.trmtgtnh.erosion.GroundCover.roofedAt(world, x, y, z)
            || com.trmtgtnh.config.TrmtConfig.flattenWearUnderBlocks && OverlayPainter.covered(world, x, y, z))) {
            sink = 0;
            changed = true;
        }

        if (!changed) return record;
        return com.trmtgtnh.erosion.ErosionState.pack(
            appearance,
            layer,
            sink,
            com.trmtgtnh.erosion.ErosionState.frozenOf(record),
            com.trmtgtnh.erosion.ErosionState.reinforceOf(record));
    }

    @Override
    public boolean wearRecordedIn(int chunkX, int chunkZ) {
        return ClientErosionCache.get()
            .overlay(chunkX, chunkZ) != null;
    }

    @Override
    public int ghostOriginAt(int x, int y, int z) {
        int painting = OverlayPainter.originBeingPainted(x, y, z);
        if (painting >= 0) return painting;
        try {
            return ClientErosionCache.get()
                .originAt(x, y, z);
        } catch (RuntimeException racingAnUnload) {
            return -1;
        }
    }

    @Override
    public void holdDust(IBlockAccess world, BlockPos pos) {
        if (world == null || pos == null) return;
        com.trmtgtnh.client.model.GhostDust
            .hold(com.trmtgtnh.erosion.ErosionState.familyOf(ghostRecordAt(world, pos.getX(), pos.getY(), pos.getZ())));
    }

    @Override
    public int gameTurnAt(short record, int origin, int x, int y, int z) {
        if (com.trmtgtnh.erosion.ErosionState.sinkOf(record) > 0 || !com.trmtgtnh.client.texture.WearTurns.START_GAME
            .equals(com.trmtgtnh.client.texture.WearTurns.start(com.trmtgtnh.config.TrmtConfig.wearTurnStart)))
            return 0;
        return com.trmtgtnh.client.model.GhostBakedModel.gameTurn(new net.minecraft.util.math.BlockPos(x, y, z), origin);
    }

    @Override
    public void ghostDrawn(short record, int origin, int rotation, int x, int y, int z) {
        com.trmtgtnh.client.model.GhostBakedModel.noteDrawn(record, origin, rotation, x, y, z);
    }

    @Override
    public boolean ghostWindowOf(int origin) {
        return com.trmtgtnh.client.model.GhostWindows.windowOf(origin);
    }

    /**
     * How far the ground under a block has dropped, as this client's ghost there stands - the very figure the
     * renderer moved the block resting on it by (Settling.dropFor), as the 1.7.10 edition's proxy answers it.
     */
    @Override
    public double settledDropUnder(int x, int y, int z) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.world == null) return 0.0D;
        return com.trmtgtnh.client.render.Settling.dropFor(mc.world, new BlockPos(x, y + 1, z));
    }

    // -- what a server tells a client about itself --

    private long serverNamedTable;

    private long tableAskedFor;

    private boolean mayEditFamilies;

    private com.trmtgtnh.erosion.WearMath.Pricing serverPricing;

    /**
     * Holds a server's rules for the visit, and carries out what they change here.
     *
     * <p>
     * The 1.7.10 edition's method line for line. Until 0.9.219 this one held the rules and asked only
     * the stitch question, which could never come out true: the chains it compares against were not
     * rebuilt, so a visit went on drawing this client's own chains and decay mode whatever the server
     * said. The forced overlay was held and never shown or taken down, a family the server had switched
     * on that this client had not stayed unplaceable, and ground already built went on showing the
     * old geometry until something else re-meshed it.
     */
    @Override
    public void applyServerRules(boolean forceOverlay, String decayMode,
        com.trmtgtnh.config.ServerRules.Geometry geometry) {
        boolean wasForced = com.trmtgtnh.config.TrmtConfig.overlayForced;
        // Taken before the rules land, because this is the last moment the chains still describe this
        // client's own file. What has to be asked is which materials a run passes through, and nothing but
        // building the chains says that.
        int[] before = com.trmtgtnh.config.ServerRules.chainAppearances();
        com.trmtgtnh.config.ServerRules.hold(forceOverlay, decayMode, geometry);

        com.trmtgtnh.erosion.ErosionChain.rebuild();
        com.trmtgtnh.erosion.PhysicalDecay.refresh();
        // Whether snow and carpet settle is the server's now (0.9.223), and it decides the footing as well as the
        // picture: the set both read is made again from what was just held.
        com.trmtgtnh.erosion.PhysicalDecay.markSettlingBlocks();
        // Faithful Mode is the server's for the visit (0.9.229): where its switch is not the one this client wears
        // by, the settings are read again, which writes Faithful Mode's numbers in or gives the player's back, and
        // builds the server's chains. Leaving reads the file with the rules released, so its own switch.
        boolean faithfulMoved = com.trmtgtnh.config.ServerRules.faithfulMoved();
        if (faithfulMoved) com.trmtgtnh.config.TrmtConfig.read();

        if (forceOverlay && !wasForced && !com.trmtgtnh.config.TrmtConfig.showErosion) {
            OverlayPainter.get()
                .repaintAll();
            tell(
                net.minecraft.util.text.TextFormatting.YELLOW
                    + "[TRMT] This server has worn ground you can walk down into, so path visuals stay on here.");
        }
        if (wasForced && !forceOverlay && !com.trmtgtnh.config.TrmtConfig.showErosion) {
            // Reloading a server's config can stop it needing real ruts, and a player who never wanted
            // overlays should not be left holding the ones it made them show.
            OverlayPainter.get()
                .restoreAll();
            tell(
                net.minecraft.util.text.TextFormatting.GRAY
                    + "[TRMT] Path visuals are back under your own setting on this server.");
        }
        if (com.trmtgtnh.config.ServerRules.enabledMovedFrom(before)) {
            // Before the stitch below rather than after it, for the one case where both fire: a family
            // arriving is a family the atlas has never planned pictures for, and the planner reads the
            // table this rebuilds.
            resettleSurfaces();
        }
        if (com.trmtgtnh.config.ServerRules.appearancesMovedFrom(before)) {
            // A surface whose run now visits gravel on a client that never planned gravel would stop
            // showing any wear at the point it reached it.
            requestRestitch("This server's ground wears through to different materials than your config draws.");
        }
        if ((com.trmtgtnh.config.ServerRules.overrode() > 0 || faithfulMoved) && restitchWanted == null) {
            // What a worn block draws, and how deep, is worked out from the live settings as a chunk's mesh
            // is built, so geometry that moved under an already-built chunk goes on showing the old
            // picture until the meshes are built again. Skipped when a stitch has just been queued,
            // since that ends in the same call a few ticks later.
            Minecraft mc = Minecraft.getMinecraft();
            if (mc.renderGlobal != null) mc.renderGlobal.loadRenderers();
        }
    }

    /**
     * Takes a server's rules for this player's own settings (0.9.229), at join and whenever the
     * server's list changes. Nothing is taken in a world of one's own: the host's settings are its own. Where anything
     * held moved, the settings are read again with the rules in and acted on as the settings screen's Done is, so a
     * setting that rebuilds the wear pictures asks for one rebuild, which a join's own rebuild shares; the file is not
     * saved and never holds a server's value.
     */
    @Override
    public void applyClientRules(java.util.List<com.trmtgtnh.util.ClientSettingRules.Rule> rules) {
        if (com.trmtgtnh.Trmt.runningServer() != null) return;
        boolean wasHeld = com.trmtgtnh.config.ClientSettingsHeld.held();
        if (!com.trmtgtnh.config.ClientSettingsHeld.hold(rules)) return;
        com.trmtgtnh.config.ConfigReload.fromClientRules();
        int count = com.trmtgtnh.config.ClientSettingsHeld.count();
        if (count > 0 || wasHeld) {
            com.trmtgtnh.Trmt.LOG.info(
                "This server sets {} of your TRMT settings for the visit; your own file is untouched and they come back when you leave",
                Integer.valueOf(count));
        }
        tellClientRules(count, wasHeld);
    }

    /** The player's one line about a server's rules for their settings, from the shared words. */
    private void tellClientRules(int count, boolean wasHeld) {
        if (count <= 0 && !wasHeld) return;
        Minecraft mc = Minecraft.getMinecraft();
        if (mc.player == null) return;
        net.minecraft.util.text.ITextComponent line;
        if (count <= 0) {
            line = new net.minecraft.util.text.TextComponentTranslation(
                com.trmtgtnh.client.settings.SettingsKeys.SERVER_SETS_NONE);
        } else if (count == 1) {
            line = new net.minecraft.util.text.TextComponentTranslation(
                com.trmtgtnh.client.settings.SettingsKeys.SERVER_SETS_ONE);
        } else {
            line = new net.minecraft.util.text.TextComponentTranslation(
                com.trmtgtnh.client.settings.SettingsKeys.SERVER_SETS_MANY,
                Integer.valueOf(count));
        }
        int notHere = count > 0 ? com.trmtgtnh.config.ClientSettingsHeld.notApplying()
            .size() : 0;
        if (notHere > 0) {
            line.appendText("; ");
            line.appendSibling(
                new net.minecraft.util.text.TextComponentTranslation(
                    com.trmtgtnh.client.settings.SettingsKeys.SERVER_SETS_NOT_HERE,
                    Integer.valueOf(notHere)));
        }
        net.minecraft.util.text.ITextComponent said = new net.minecraft.util.text.TextComponentString("[TRMT] ")
            .appendSibling(line);
        said.getStyle()
            .setColor(net.minecraft.util.text.TextFormatting.GRAY);
        mc.player.sendMessage(said);
    }

    /**
     * A server named the surface table it is using. Asks for it when it is not the one in use here.
     *
     * <p>
     * Never on a host: a single-player or LAN host shares its server's table outright. A fingerprint
     * that matches what is in use costs nothing; one that matches this client's own file while a
     * server's table is held means the server has come round to it, and the visit's table is handed
     * back. Anything else is asked for once, and not again until a different fingerprint arrives. The
     * 1.7.10 edition's method; until 0.9.219 this one asked for the table on every join whether or not
     * it was the client's own, and again after every announcement.
     */
    /** See OlderServerNotice: said once a visit, on the thread the rules are applied on. */
    @Override
    public void considerServerBuild(boolean sent, int protocol, String build) {
        OlderServerNotice.considered(Minecraft.getMinecraft(), sent, protocol, build);
    }

    @Override
    public void considerServerTable(boolean sent, long fingerprint) {
        if (!sent || com.trmtgtnh.Trmt.runningServer() != null) return;
        serverNamedTable = fingerprint;
        boolean holding = com.trmtgtnh.surface.SurfaceRegistry.holdingServerTable();
        if (holding && com.trmtgtnh.surface.SurfaceRegistry.heldFingerprint() == fingerprint) return;
        if (fingerprint == com.trmtgtnh.surface.SurfaceRegistry.ownFingerprint()) {
            if (holding) handBackServerTable();
            return;
        }
        if (tableAskedFor == fingerprint) return;
        tableAskedFor = fingerprint;
        com.trmtgtnh.network.TrmtNetwork.requestSurfaceTable(fingerprint);
    }

    /**
     * Puts a server's surface table in use for the visit.
     *
     * <p>
     * Its drawing first taken off the world, then the table swapped, then everything derived from the
     * table re-stamped and the ground painted again under the new one - or a square painted under this
     * client's own table stays painted under a table that has never heard of it. Nothing is stitched:
     * a block this client never planned wear pictures for wears with its family's generic art for the
     * visit, which was decided rather than defaulted.
     *
     * <p>
     * Refused rather than held when it is not the table the rules last named, and a table that cannot
     * be used stays remembered as asked for, so it is not sent again with every announcement to fail
     * again each time.
     */
    @Override
    public void installServerTable(long fingerprint, boolean holdsSwitch, byte[] bytes) {
        if (com.trmtgtnh.Trmt.runningServer() != null) return;
        if (serverNamedTable == 0L || fingerprint != serverNamedTable) {
            // Not remembered as asked for, so a server that comes back to this table is asked for it again.
            if (tableAskedFor == fingerprint) tableAskedFor = 0L;
            return;
        }
        com.trmtgtnh.surface.SurfaceTableCodec.Table decoded;
        com.trmtgtnh.surface.ChainTable.Unwrapped sent;
        try {
            // The codec's table, with the blocks' own chains after it.
            sent = com.trmtgtnh.surface.ChainTable.unwrap(bytes);
            decoded = com.trmtgtnh.surface.SurfaceTableCodec.decode(sent.table);
        } catch (IllegalArgumentException malformed) {
            tableAskedFor = fingerprint;
            com.trmtgtnh.Trmt.LOG.warn("This server's surface table could not be read; keeping your own", malformed);
            return;
        }
        OverlayPainter painter = OverlayPainter.get();
        painter.restoreAll();
        if (!com.trmtgtnh.surface.SurfaceRegistry.holdServerTable(decoded, sent.chains, holdsSwitch, fingerprint)) {
            // Nothing was held, so the table in use is still this client's own; the ground is only put back
            // as it was.
            tableAskedFor = fingerprint;
            com.trmtgtnh.Trmt.LOG
                .warn("This server's surface table names a surface this build does not have; keeping your own");
            surfacesMoved();
            return;
        }
        // Forgotten only once the table is in use, so a server that leaves it and comes back is asked again.
        tableAskedFor = 0L;
        surfacesMoved();
        com.trmtgtnh.Trmt.LOG.info(
            "Using this server's surface table for the visit: {} block states",
            Integer.valueOf(decoded.families.size()));
    }

    /**
     * Takes a server's wear patterns for the visit (trmtr-api 1.1.0), laid over this client's own, and rebuilds the
     * wear pictures where that changes a pattern some block's look draws. Nothing is taken in a world of one's own,
     * whose patterns are already this game's.
     */
    @Override
    public void installServerPatterns(com.trmtgtnh.client.texture.PatternSet set) {
        if (com.trmtgtnh.Trmt.runningServer() != null) return;
        long before = drawnPatterns();
        com.trmtgtnh.client.texture.PatternSet.hold(set);
        if (drawnPatterns() != before) {
            requestRestitch("This server's wear patterns differ from the ones your own files give.");
        }
    }

    /** A signature of every pattern a looks file names, as the set in use defines it. */
    private static long drawnPatterns() {
        com.trmtgtnh.data.DataTable table = com.trmtgtnh.dataload.DataLoad.table();
        return com.trmtgtnh.client.texture.PatternSet.drawnSignature(table, com.trmtgtnh.dataload.BlockLooks.patternsNamed(table));
    }

    /**
     * Compares this client's own table with the server's again, after something here rebuilt it.
     *
     * <p>
     * The comparison otherwise runs only when rules arrive, so an edit made on the config screen
     * mid-visit published a table the server was not using and nothing looked again.
     */
    private void recheckServerTable() {
        if (serverNamedTable != 0L) considerServerTable(true, serverNamedTable);
    }

    /** Stops using a server's table and goes back to this client's own. */
    private void handBackServerTable() {
        if (!com.trmtgtnh.surface.SurfaceRegistry.releaseServerTable()) return;
        OverlayPainter.get()
            .restoreAll();
        com.trmtgtnh.surface.SurfaceRegistry.resolve();
        surfacesMoved();
    }

    /**
     * Everything derived from the published table, re-stamped after it moved, and the ground repainted.
     *
     * <p>
     * The 1.7.10 edition's list less one line: it surveys what every ghost class stands in for, and
     * this edition's one ghost asks what it covers at every question instead. The settling stamps are
     * the sinkable ones' second half here, laid down by the same call.
     */
    private void surfacesMoved() {
        com.trmtgtnh.erosion.PhysicalDecay.markSinkableBlocks();
        com.trmtgtnh.client.gui.WearIcons.reset();
        if (com.trmtgtnh.config.TrmtConfig.enabled && com.trmtgtnh.config.TrmtConfig.overlayVisible()) {
            OverlayPainter.get()
                .repaintAll();
        }
    }

    /**
     * Rebuilds the surface table and what is derived from it, for a family that changed hands.
     *
     * <p>
     * Whether a family wears at all is decided when the table is built, and the table drops every
     * block of a family whose switch is off - so a client that had turned a family off, joining a
     * server that has not, gained a chain for that family and still could not place one of its records.
     * And without the sinkable stamps the collision path dismisses the newly known blocks on one field
     * read, so the client walks over the top of a rut the server keeps dropping it into.
     */
    private void resettleSurfaces() {
        com.trmtgtnh.surface.SurfaceRegistry.resolve();
        com.trmtgtnh.erosion.PhysicalDecay.markSinkableBlocks();
    }

    /**
     * The same rebuild as a server's, run where it is safe to run it.
     *
     * <p>
     * A client sees the ids move on more than one thread. A world opened in single player takes its ids
     * and gives them back on its own server thread, and is rebuilt where it stands, as a reload in single
     * player already is. A visit to somebody else's server takes them on the network thread, where
     * rebuilding would race the painter, so that one is queued - ahead of the rules and the ground the
     * same join is about to send - and gives them back on this one as the world closes. The 1.7.10
     * edition's method.
     *
     * <p>
     * The wear atlas needs nothing: it is filed by block object, which no move renumbers, and the line
     * queued after the rebuild only says how many blocks with wear of their own now carry another id.
     */
    @Override
    public boolean onClientThread() {
        return Minecraft.getMinecraft()
            .isCallingFromMinecraftThread();
    }

    @Override
    public void idsMoved() {
        boolean inPlace = Minecraft.getMinecraft()
            .isCallingFromMinecraftThread()
            || net.minecraftforge.fml.common.FMLCommonHandler.instance()
                .getEffectiveSide() == Side.SERVER;
        Runnable rebuild = new Runnable() {

            @Override
            public void run() {
                com.trmtgtnh.Trmt.LOG.info("Block ids changed; rebuilding the surface table under them");
                resettleSurfaces();
            }
        };
        try {
            if (inPlace) {
                rebuild.run();
            } else {
                com.trmtgtnh.util.MainThread.onClient(rebuild);
            }
        } finally {
            // Queued whatever the rebuild did: one run where it stands can throw, and the throw goes on to
            // Forge as it always has without taking the icons' reset and the atlas's audit with it. The
            // icons are a screen's, let go of only on the thread that draws them; the audit follows the
            // rebuild's line in the same queue, on the thread that stitches.
            com.trmtgtnh.util.MainThread.onClient(new Runnable() {

                @Override
                public void run() {
                    com.trmtgtnh.client.gui.WearIcons.reset();
                }
            });
            com.trmtgtnh.util.MainThread.onClient(new Runnable() {

                @Override
                public void run() {
                    WearTextures.auditAfterIdMove();
                }
            });
        }
    }

    @Override
    public void setMayEditFamilies(boolean allowed) {
        mayEditFamilies = allowed;
    }

    @Override
    public boolean mayEditFamilies() {
        return mayEditFamilies;
    }

    /** Ctrl, which is what the other edition asks for too, and asked of the screen's own helper. */
    @Override
    public boolean modifierHeld() {
        return net.minecraft.client.gui.GuiScreen.isCtrlKeyDown();
    }

    @Override
    public boolean physicalClient() {
        return true;
    }

    /** The world's own server has found wear lost: its question, shown once the player is in the world (0.9.229). */
    @Override
    public void offerWearRestore(int chunks, long newestBackupMillis, boolean newerWorld, boolean mirrorHolds,
        boolean dataPutBack) {
        com.trmtgtnh.client.gui.GuiWearRestore.offer(chunks, newestBackupMillis, newerWorld, mirrorHolds, dataPutBack);
    }

    @Override
    public void openTamperScreen(net.minecraft.item.ItemStack stack) {
        if (stack == null) return;
        Minecraft.getMinecraft()
            .displayGuiScreen(new com.trmtgtnh.client.gui.GuiTamper(stack));
    }

    @Override
    public Object golemScreen(net.minecraft.entity.player.EntityPlayer player,
        com.trmtgtnh.entity.EntityGolemOfWays golem) {
        return new com.trmtgtnh.client.gui.GuiGolem(player.inventory, golem);
    }

    @Override
    public void setServerPricing(com.trmtgtnh.erosion.WearMath.Pricing pricing) {
        serverPricing = pricing;
    }

    @Override
    public com.trmtgtnh.erosion.WearMath.Pricing serverPricing() {
        return serverPricing;
    }

    @Override
    public void setWearLook(com.trmtgtnh.surface.SurfaceFamily family, String pattern) {
        com.trmtgtnh.config.FamilySettings settings = com.trmtgtnh.config.TrmtConfig.family(family);
        if (settings == null || pattern == null || pattern.equals(settings.chosenLook)) return;
        // What the file names, and what that draws: default is worked out to a look here as a read works it
        // out, so it draws the classic look where a switch is on and the look made for the family where not.
        settings.chosenLook = pattern;
        settings.wearPattern = com.trmtgtnh.config.FamilySettings
            .effectiveLook(family, pattern, com.trmtgtnh.config.TrmtConfig.classicWear, settings.classicWear);

        com.trmtgtnh.config.ConfigFile config = com.trmtgtnh.config.TrmtConfig.raw();
        if (config != null) {
            com.trmtgtnh.config.ConfigFile.Setting property = config
                .getCategory(
                    com.trmtgtnh.config.TrmtConfig.CATEGORY_FAMILIES + com.trmtgtnh.config.ConfigFile.CATEGORY_SPLITTER
                        + family.key())
                .get("wearPattern");
            if (property != null) {
                property.set(pattern);
                com.trmtgtnh.config.TrmtConfig.save();
            }
        }
        if (com.trmtgtnh.config.TrmtConfig.isPoisoned()) {
            // Saving refuses to write a file assembled from a bad read, so without this the look would
            // apply now and be gone at the next start with nothing said about it.
            tell(
                net.minecraft.util.text.TextFormatting.YELLOW
                    + "[TRMT] Your look changed for now, but the config file failed to read, so it will not be kept. Fix it and use /trmt reload.");
        }
        requestRestitch("Your wear look changed.");
    }

    /**
     * Turns classic wear on or off for this client, for one family or (family null) for every family with a classic
     * look, and remembers it: the switch written to the config, every family's look worked out again from what its
     * file names ({@link com.trmtgtnh.config.FamilySettings#effectiveLook}), and the atlas rebuilt, as a look chosen
     * in the wear table is.
     */
    @Override
    public void setClassicWear(com.trmtgtnh.surface.SurfaceFamily family, boolean on) {
        com.trmtgtnh.config.ConfigFile config = com.trmtgtnh.config.TrmtConfig.raw();
        String category = family == null ? com.trmtgtnh.config.TrmtConfig.CATEGORY_CLIENT
            : com.trmtgtnh.config.TrmtConfig.CATEGORY_FAMILIES + com.trmtgtnh.config.ConfigFile.CATEGORY_SPLITTER
                + family.key();
        if (family == null) {
            com.trmtgtnh.config.TrmtConfig.classicWear = on;
        } else {
            com.trmtgtnh.config.FamilySettings settings = com.trmtgtnh.config.TrmtConfig.family(family);
            if (settings == null || com.trmtgtnh.config.FamilySettings.classicLook(family) == null) return;
            settings.classicWear = on;
        }
        for (com.trmtgtnh.surface.SurfaceFamily each : com.trmtgtnh.surface.SurfaceFamily.values()) {
            com.trmtgtnh.config.FamilySettings settings = com.trmtgtnh.config.TrmtConfig.family(each);
            if (settings == null || com.trmtgtnh.config.FamilySettings.classicLook(each) == null) continue;
            String chosen = settings.chosenLook;
            if (config != null) {
                com.trmtgtnh.config.ConfigFile.Setting look = config
                    .getCategory(
                        com.trmtgtnh.config.TrmtConfig.CATEGORY_FAMILIES + com.trmtgtnh.config.ConfigFile.CATEGORY_SPLITTER
                            + each.key())
                    .get("wearPattern");
                if (look != null) chosen = look.getString();
            }
            settings.wearPattern = com.trmtgtnh.config.FamilySettings
                .effectiveLook(each, chosen, com.trmtgtnh.config.TrmtConfig.classicWear, settings.classicWear);
        }
        if (config != null) {
            com.trmtgtnh.config.ConfigFile.Setting property = config.getCategory(category)
                .get("classicWear");
            if (property != null) {
                property.set(on);
                com.trmtgtnh.config.TrmtConfig.save();
            }
        }
        requestRestitch("Classic wear " + (on ? "on." : "off."));
    }

    @Override
    public com.trmtgtnh.api.Inspection apiInspect(net.minecraft.world.World world, int x, int y, int z) {
        return world instanceof net.minecraft.client.multiplayer.WorldClient
            ? ApiInspection.inspect((net.minecraft.client.multiplayer.WorldClient) world, x, y, z)
            : null;
    }

    @Override
    public void acceptInspection(int x, int y, int z, float wear, float threshold, int untouchedSeconds,
        int recoverySeconds, int chainIndex, int chainLength, int reinforce, int ward) {
        // Offered to both: the crosshair's slot and trmtr-api's each keep only a reply for the position they hold.
        ApiInspection.accept(x, y, z, wear, threshold, untouchedSeconds, recoverySeconds, reinforce, ward);
        InspectionCache.accept(
            x,
            y,
            z,
            wear,
            threshold,
            untouchedSeconds,
            recoverySeconds,
            chainIndex,
            chainLength,
            reinforce,
            ward);
    }

    @Override
    public void openGuideScreen(int bookOrdinal) {
        Minecraft.getMinecraft()
            .displayGuiScreen(
                new com.trmtgtnh.client.gui.GuiGuideBook(com.trmtgtnh.item.GuideBook.byOrdinal(bookOrdinal)));
    }

    /**
     * Whether this client asked for the snapshot screen and its answer has not come yet (0.9.228; only holding the
     * modifier does") - the 1.7.10 edition's flag. Every gesture with the tool is answered with the tool's state, as
     * the request is, so an answer alone cannot say which it was: the client opens the screen only for the answer it
     * asked for. Cleared on leaving a world, so an answer that never came cannot make a later gesture's open it.
     */
    private static boolean snapshotScreenAsked;

    @Override
    public void openSnapshotScreen(int flags) {
        Minecraft mc = Minecraft.getMinecraft();
        // Already open: refresh it in place, so pressing a button does not blink the screen.
        if (mc.currentScreen instanceof com.trmtgtnh.client.gui.GuiSnapshot) {
            ((com.trmtgtnh.client.gui.GuiSnapshot) mc.currentScreen).update(flags);
            return;
        }
        // Not asked for: a gesture's answer, which opens nothing.
        if (!snapshotScreenAsked) return;
        snapshotScreenAsked = false;
        mc.displayGuiScreen(new com.trmtgtnh.client.gui.GuiSnapshot(flags));
    }

    @Override
    public void requestSnapshotScreen() {
        snapshotScreenAsked = true;
        com.trmtgtnh.network.TrmtNetwork.sendSnapshotAction(com.trmtgtnh.network.PacketSnapshotAction.REQUEST);
    }

    /**
     * Swaps the hard surfaces' wear patterns and reloads, so the difference can be looked at.
     *
     * <p>
     * In memory only and not written to the file: this is a comparison a developer asks for in
     * passing, and one that survived a restart would be a setting nobody remembers changing.
     */
    @Override
    public void applyDevPreview(int mode) {
        String pattern = mode == com.trmtgtnh.item.ItemDevTool.PREVIEW_OLD
            ? com.trmtgtnh.config.FamilySettings.PATTERN_SMOOTH
            : com.trmtgtnh.config.FamilySettings.PATTERN_CRACK;
        com.trmtgtnh.surface.SurfaceFamily[] hard = { com.trmtgtnh.surface.SurfaceFamily.COBBLE,
            com.trmtgtnh.surface.SurfaceFamily.STONE, com.trmtgtnh.surface.SurfaceFamily.NETHER,
            com.trmtgtnh.surface.SurfaceFamily.END };
        for (com.trmtgtnh.surface.SurfaceFamily family : hard) {
            com.trmtgtnh.config.FamilySettings settings = com.trmtgtnh.config.TrmtConfig.family(family);
            if (settings != null) settings.wearPattern = pattern;
        }
        requestRestitch("A wear preview was asked for.");
    }

    @Override
    public boolean swungAtNothing(net.minecraft.entity.player.EntityPlayer swinger) {
        Minecraft mc = Minecraft.getMinecraft();
        if (mc == null || swinger != mc.player) return false;
        net.minecraft.util.math.RayTraceResult target = mc.objectMouseOver;
        return target != null && target.typeOfHit == net.minecraft.util.math.RayTraceResult.Type.MISS;
    }
}
