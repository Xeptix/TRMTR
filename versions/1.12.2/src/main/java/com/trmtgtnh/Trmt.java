package com.trmtgtnh;

import java.io.File;

import net.minecraft.server.MinecraftServer;
import net.minecraftforge.fml.common.FMLCommonHandler;
import net.minecraftforge.fml.common.ICrashCallable;
import net.minecraftforge.fml.common.Loader;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.SidedProxy;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPostInitializationEvent;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.surface.SurfaceRegistry;
import com.trmtgtnh.util.Support;

/**
 * TRMT: Reimagined for Minecraft 1.12.2.
 *
 * <p>
 * The second edition of a mod that has already been written once, for 1.7.10. At present it carries
 * the part of that mod which needed no porting, its settings, and a rendering spike: one ghost block,
 * drawn with generated wear sprites at the depth its square has sunk to, painted over the grass around
 * the player from fixed data.
 *
 * <p>
 * The mod id is the one the 1.7.10 edition uses, and that is deliberate. It is the namespace of every
 * registry name, lang key and resource path, so keeping it lets the resources and every translation
 * come across untouched, and lets the data files this mod writes for other mods land where they
 * already land. The two editions cannot meet - they are different Minecraft versions - so there is
 * nothing for the shared name to collide with.
 */
@Mod(
    modid = Tags.MOD_ID,
    name = Tags.MOD_NAME,
    version = Tags.VERSION,
    acceptedMinecraftVersions = "[1.12.2]",
    // Any version on the other side, or none - as the 1.7.10 edition says, and as this edition's manual
    // has always said it does. Missing until 0.9.219, which left Forge's default in charge: the exact
    // same version on both sides, so a client carrying this mod could not join a server without it.
    // See checkRemoteVersions.
    acceptableRemoteVersions = "*",
    // The mixin loader, ordered before this mod and no longer required of Forge. Required until then,
    // which stopped every pack that boots an older Mixin of its own, RLCraft among them: Forge would
    // not start without MixinBooter, and MixinBooter 11.13 cannot start under that Mixin. A pack
    // without it is still told: where there is no Mixin at all, TrmtLoadingPlugin hands Forge
    // MixinBooterWanted, whose one requirement is MixinBooter, and Forge refuses the launch on the
    // same screen as before. Elsewhere the plugin registers the mixin config itself, under the Mixin
    // the pack booted.
    dependencies = "after:mixinbooter",
    guiFactory = "com.trmtgtnh.client.gui.TrmtGuiFactory")
public class Trmt {

    /**
     * This mod, as Forge holds it.
     *
     * <p>
     * Only one thing in either edition needs it: the gui handler is registered against a mod object
     * and a screen is opened by naming the same one, which is how Forge routes a window request back
     * to whoever asked for it.
     */
    @Mod.Instance(Tags.MOD_ID)
    public static Trmt instance;

    /**
     * The mod id, by the name the 1.7.10 edition gives it.
     *
     * <p>
     * The generated {@code Tags.MOD_ID} says the same, and is what the annotation above reads. This
     * exists because the settings file is carried across from the other edition line for line, and it
     * asks for {@code Trmt.MODID}; answering to both names keeps that file unedited.
     */
    public static final String MODID = Tags.MOD_ID;

    public static final String NAME = Tags.MOD_NAME;

    public static final Logger LOG = LogManager.getLogger(NAME);

    /**
     * This mod's own errors (0.9.221): logged exactly as {@code LOG.error} would, and - the first time in a
     * session - followed by the line saying where to report it and where to ask for help ({@link Support}).
     * Every error the mod logs goes through here, outside the harness; {@code ErrorsSayWhereToReportTest}
     * holds that.
     */
    public static void error(String message, Object... params) {
        LOG.error(message, params);
        askForReport();
    }

    public static void error(String message, Throwable thrown) {
        LOG.error(message, thrown);
        askForReport();
    }

    private static void askForReport() {
        if (Support.firstError()) LOG.error(Support.afterError());
    }

    /** The line every crash report carries under this mod's name, saying where to take it (0.9.221). */
    static final class CrashLine implements ICrashCallable {

        @Override
        public String getLabel() {
            return Support.CRASH_LABEL;
        }

        @Override
        public String call() {
            return Support.crashDetail(Tags.VERSION);
        }
    }

    @SidedProxy(clientSide = "com.trmtgtnh.client.ClientProxy", serverSide = "com.trmtgtnh.CommonProxy")
    public static CommonProxy proxy;

    /**
     * Says in the log, at warning, when this mod's mixin config was never registered - by the manifest or by
     * {@link com.trmtgtnh.core.TrmtLoadingPlugin}. Without it every mixin here is missing and nothing else says so:
     * JourneyMap 6 for 1.12.2 did exactly that until 0.9.219, and the only trace was one line in the debug log
     * about JourneyMap, not about this mod.
     */
    static void mixinsLoaded() {
        // Asked of a class the mixins mark, not of Mixin's own list, which forgets a config once it is selected -
        // see MixinsApplied. Naming the class loads it, and a config that was registered applies as it loads.
        if (com.trmtgtnh.core.MixinsApplied.class
            .isAssignableFrom(net.minecraft.entity.passive.EntityVillager.ListEnchantedBookForEmeralds.class)) return;
        LOG.warn(
            "{} was never registered, so none of this mod's mixins apply: snow and carpet do not settle on worn ground,"
                + " a chunk the server rewrites is not repainted at once, librarians sell no wear books, and worn"
                + " ground does not shade its neighbours. {}",
            com.trmtgtnh.core.TrmtLoadingPlugin.CONFIG,
            com.trmtgtnh.core.TrmtLoadingPlugin.whyNotRegistered());
    }

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        // First, so a crash while loading the config already carries it.
        FMLCommonHandler.instance()
            .registerCrashCallable(new CrashLine());
        // An older trmtr-api jar beside TRMTR stops the game here, before anything is set up: a client on a screen
        // naming the file to delete, a server in the crash it stops on. The log keeps the refusal's line
        // (ApiLoad.olderApi).
        File game = Loader.instance()
            .getConfigDir()
            .getAbsoluteFile()
            .getParentFile();
        com.trmtgtnh.apiload.ApiLoad.Stop olderApi = com.trmtgtnh.apiload.ApiLoad.olderApi(
            new File(game, "mods"),
            Loader.MC_VERSION);
        if (olderApi != null) throw proxy.olderApi(olderApi);
        LOG.info("{} {} for Minecraft 1.12.2", NAME, Tags.VERSION);
        mixinsLoaded();
        TrmtConfig.load(event.getSuggestedConfigurationFile());
        com.trmtgtnh.network.TrmtNetwork.init();
        proxy.preInit();
        // The data files: after the config, whose folder holds config/trmtr, and after the client proxy has read
        // the enabled resource packs; before the first resolve in init, which is fed from this table.
        com.trmtgtnh.dataload.DataLoad.read();
        // trmtr-api: TRMTR installed, the shading check, and every plugin the read listed loaded - after the data
        // read, which lists them from mod jars' plugin.json, and before the first resolve in init.
        com.trmtgtnh.apiload.ApiLoad.start();
    }

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        // Guarded by the mod being present: the compat class is the only thing that mentions the
        // block tooltip, and it is never loaded unless that mod answers this. Hwyla registers itself
        // under the lower-case name where the other edition's Waila answered to a capital one.
        if (net.minecraftforge.fml.common.Loader.isModLoaded("waila")) {
            com.trmtgtnh.compat.WailaCompat.request();
        }
        // The One Probe is told the same lines, under the same guard and for the same reason: its compat class
        // is the only thing that names it.
        if (net.minecraftforge.fml.common.Loader.isModLoaded("theoneprobe")) {
            com.trmtgtnh.compat.OneProbeCompat.request();
        }
        // Before the atlas is built, because the stitcher can only generate wear pictures for
        // surfaces it already knows about - the same ordering the 1.7.10 edition keeps, and for the
        // same reason.
        SurfaceRegistry.resolve();
        proxy.init();
    }

    /**
     * Detection again, now that every other mod has finished registering.
     *
     * <p>
     * Anything that appeared since init is picked up, and a second pass that finds nothing new
     * writes nothing. Then, as the 1.7.10 edition does, every block that can sink is stamped. That edition
     * also surveys what the ghosts stand in for, which this one does not need: the ghost asks the covered
     * state's own box each time (GhostInherit.ownFootingAt).
     */
    @Mod.EventHandler
    public void postInit(FMLPostInitializationEvent event) {
        // Every mod's blocks and entities are registered now, so the pre-init data read's summary can count the names
        // its files give that are not installed.
        com.trmtgtnh.dataload.DataLoad.registered();
        SurfaceRegistry.resolve();
        // Which blocks can ever sink, stamped once the surfaces they belong to are known - so the
        // collision path, which runs for every moving thing every tick, can dismiss the rest with one
        // lookup.
        com.trmtgtnh.erosion.PhysicalDecay.markSinkableBlocks();
        // What a tamper can be made of, and what one costs - both questions about the whole pack, and
        // so neither askable before now: a grade is only available when the ore dictionary has its
        // material, and a recipe's ingredients are the same question asked again. The grades are
        // resolved at the top of the recipe registration, which is where the other edition asks it.
        com.trmtgtnh.item.ModRecipes.register();
        // Two files offered to two other mods, written where each of them already looks. After the
        // recipes, because both describe things this mod has only just finished deciding it has.
        com.trmtgtnh.compat.TrophyCompat.writeDefinitions();
        com.trmtgtnh.compat.QuestbookCompat.writeQuests();
        proxy.postInit();
    }

    /**
     * Looks at the world's own questbook, so a player can be told whether this mod has a chapter in
     * it.
     *
     * <p>
     * At server-started rather than at world-load, because the answer is about the save and the save
     * is not there to be read any earlier.
     */
    @Mod.EventHandler
    public void serverStarted(net.minecraftforge.fml.common.event.FMLServerStartedEvent event) {
        // The curated mob list's names no mob answers to (0.9.228), said now, once every mod has registered its mobs.
        com.trmtgtnh.server.ServerEvents.sayUnknownMobs();
        com.trmtgtnh.compat.QuestbookCompat.examineWorld(
            net.minecraftforge.fml.common.FMLCommonHandler.instance()
                .getMinecraftServerInstance());
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        serverThread = Thread.currentThread();
        // Recorded first, because the command's own first act is to ask whether it is on this thread.
        event.registerServerCommand(new com.trmtgtnh.command.CommandTrmt());
        event.registerServerCommand(new com.trmtgtnh.server.CommandTrmtNotice());
        com.trmtgtnh.server.UpdateNotice.serverStarting();
    }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        serverThread = null;
        // The stopped server's own pending work, and only that. It used to be thrown away from the
        // client's disconnect, which in single player ran while this server was still shutting
        // down and could discard a reload it had queued; the client's queue is its own business.
        com.trmtgtnh.util.MainThread.clearServer();
        // And the changes a last chunk load left for a tick that will not come: the world they name has gone.
        com.trmtgtnh.apiload.ApiHooks.dropHeld();
        com.trmtgtnh.compat.QuestbookCompat.forgetWorld();
        // The wear mirror's last writes and the backups' record, before the store forgets the world (0.9.229).
        com.trmtgtnh.server.WearBackups.get()
            .serverStopped();
        com.trmtgtnh.erosion.ErosionStore.get()
            .clearMemory();
        com.trmtgtnh.erosion.ErosionEngine.get()
            .clearOrphans();
        com.trmtgtnh.erosion.ErosionEngine.get()
            .reset();
        // The per-chunk caps' counts (0.9.228), one set per server.
        com.trmtgtnh.server.ServerEvents.get()
            .forgetCaps();
        com.trmtgtnh.erosion.Weather.reset();
        com.trmtgtnh.erosion.SnowCover.reset();
    }

    /**
     * Accepts whatever the other side's copy of this mod is, or that it has none.
     *
     * <p>
     * This settles only the comparison of mod lists, and it is not what decides whether a client
     * without this mod can join a server that has it. That is decided afterwards, by Forge's registry
     * handshake, which refuses any client missing a server's registrations - and this mod registers
     * blocks and items. So a server running it needs it on every client. What answering yes here does
     * allow is a client carrying it onto a server that does not, where nothing is sent to it and nothing
     * is drawn. A port of the 1.7.10 edition's method of the same name; until 0.9.219 this edition had
     * neither it nor {@code acceptableRemoteVersions}, and Forge wanted the exact same version on both
     * sides.
     */
    @net.minecraftforge.fml.common.network.NetworkCheckHandler
    public boolean checkRemoteVersions(java.util.Map<String, String> remoteVersions,
        net.minecraftforge.fml.relauncher.Side side) {
        return true;
    }

    /**
     * Block ids moved: a world from another mod list was opened, a server's numbering was taken on, or
     * either was handed back. Everything keyed by a block's number is rebuilt under the ids now in force
     * - see {@code CommonProxy.idsMoved}. Missing until 0.9.219, which built the surface table once at
     * start-up and kept it whatever world was opened.
     */
    @Mod.EventHandler
    public void idsMoved(net.minecraftforge.fml.common.event.FMLModIdMappingEvent event) {
        proxy.idsMoved();
    }

    /** The thread the running server ticks on, recorded as it starts, or null with none running. */
    private static volatile Thread serverThread;

    /**
     * Whether the caller is on the running server's own thread.
     *
     * <p>
     * Carried from the 1.7.10 edition, where the reasoning is set out in full: a command from a chat
     * bridge's own thread, one over RCon, and Forge's disconnection events do not arrive on the server
     * thread, and most of what this mod does on a server assumes they do. It matters more here than it
     * did there, because in 1.12.2 packet handlers run on the network thread as well. False with no
     * server running, which sends a caller to queue its work rather than do it.
     */
    public static boolean onServerThread() {
        Thread recorded = serverThread;
        return recorded != null && recorded == Thread.currentThread();
    }

    /** Whether the thread a server was recorded on as it started is still alive. */
    public static boolean serverThreadAlive() {
        Thread recorded = serverThread;
        return recorded != null && recorded.isAlive();
    }

    /**
     * The server, if the game has one.
     *
     * <p>
     * 1.7.10 kept it in a static on {@code MinecraftServer}; 1.12.2 asks FML.
     */
    public static MinecraftServer server() {
        return FMLCommonHandler.instance()
            .getMinecraftServerInstance();
    }

    /**
     * The server only while it is actually running, which is not the same question.
     *
     * <p>
     * A client that has opened a single-player world keeps a server instance around after that world
     * is closed, so anything deciding "is there a world here that I own" has to ask whether it is still
     * running, or it ends up handing work to a dead thread.
     */
    public static MinecraftServer runningServer() {
        MinecraftServer candidate = server();
        return candidate != null && candidate.isServerRunning() ? candidate : null;
    }
}
