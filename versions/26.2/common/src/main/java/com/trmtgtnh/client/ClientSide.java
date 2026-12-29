package com.trmtgtnh.client;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.BlockGetter;

import com.trmtgtnh.Client;
import com.trmtgtnh.config.ServerRules;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.erosion.WearMath;

/**
 * Where a packet's news reaches the client, and where the ghost's model asks its questions back.
 *
 * <p>
 * The seam itself is thirteen methods and no behaviour: each one is handed straight to whichever of
 * the three carried classes owns it. The 1.12.2 edition keeps all of them on one proxy object, and
 * there is no proxy here, so this is the one piece of the client layer that is this edition's own
 * shape rather than carried text.
 *
 * <p>
 * It is written as a delegate and not as the work itself on purpose. What the three classes hold -
 * the overlay's traffic, the rules a server sets for a visit, and the rebuild of the pictures - is
 * carried line for line from the other edition and is checked against it; folding any of it in here
 * would put drift-checked text behind a shape that only exists in this edition.
 *
 * <h2>What is not here yet</h2>
 *
 * <p>
 * All thirteen are answered. Three were not when this class first landed and each waited on
 * something else: {@code openSnapshotScreen} and {@code openTamperScreen} on their screens, and
 * {@code applyDevPreview} on the dev tool that names which number means which preview. All three
 * have arrived.
 *
 */
public final class ClientSide implements Client.Side {

    // ------------------------------------------------------------------
    // The overlay's own traffic
    // ------------------------------------------------------------------

    @Override
    public void handleChunkErosion(int chunkX, int chunkZ, int[] keys, short[] states) {
        ClientOverlay.get()
            .handleChunkErosion(chunkX, chunkZ, keys, states);
    }

    @Override
    public void handleDelta(int x, int y, int z, short state) {
        ClientOverlay.get()
            .handleDelta(x, y, z, state);
    }

    @Override
    public void handleChunkLight(int chunkX, int chunkZ, int[] keys, byte[] values) {
        ClientOverlay.get()
            .handleChunkLight(chunkX, chunkZ, keys, values);
    }

    @Override
    public void handleLightDelta(int x, int y, int z, int packed) {
        ClientOverlay.get()
            .handleLightDelta(x, y, z, packed);
    }

    @Override
    public void handleClearAll() {
        ClientOverlay.get()
            .handleClearAll();
    }

    // ------------------------------------------------------------------
    // What the server has decided
    // ------------------------------------------------------------------

    @Override
    public void applyServerRules(boolean forceOverlay, String decayMode, ServerRules.Geometry geometry) {
        ClientRules.get()
            .applyServerRules(forceOverlay, decayMode, geometry);
    }

    @Override
    public void setMayEditFamilies(boolean allowed) {
        ClientRules.get()
            .setMayEditFamilies(allowed);
    }

    @Override
    public boolean swungAtNothing(net.minecraft.world.entity.player.Player swinger) {
        net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
        if (client == null || swinger != client.player) return false;
        net.minecraft.world.phys.HitResult target = client.hitResult;
        return target != null && target.getType() == net.minecraft.world.phys.HitResult.Type.MISS;
    }

    @Override
    public boolean mayEditFamilies() {
        return ClientRules.get()
            .mayEditFamilies();
    }

    @Override
    public WearMath.Pricing serverPricing() {
        return ClientRules.get()
            .serverPricing();
    }

    /**
     * Sets one family's wear look, writes it to the config and rebuilds the pictures.
     *
     * <p>
     * Carried from the other edition's proxy, where it has always lived: the editor stages a look
     * and hands every staged one over on the way out, and what happens then is a config write and a
     * restitch rather than anything a screen does.
     *
     * <p>
     * The warning about a poisoned config is the point of the second half. Saving refuses to write a
     * file assembled from a bad read, so without it the look would apply now and be gone at the next
     * start with nothing said about it.
     */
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
            net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
            if (client != null && client.player != null) {
                com.trmtgtnh.server.Notices.say(
                    client.player,
                    com.trmtgtnh.server.Notices.line(
                        // The other edition's wording, written out rather than keyed, because that
                        // is how it is written there and one of these two files is the drift check's
                        // reference for the other.
                        "Your look changed for now, but the config file failed to read, so it will "
                            + "not be kept. Fix it and use /trmt reload.",
                        net.minecraft.ChatFormatting.YELLOW,
                        true));
            }
        }
        WearRestitch.get()
            .requestRestitch("Your wear look changed.");
    }

    /**
     * Turns classic wear on or off for this client, for one family or (family null) for every family with a classic
     * look, and remembers it: the switch written to the config, every family's look worked out again from what its
     * file names ({@link com.trmtgtnh.config.FamilySettings#effectiveLook}), and the atlas rebuilt, as a look chosen in
     * the wear table is. Carried from the other edition's proxy, beside {@link #setWearLook}.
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
                        com.trmtgtnh.config.TrmtConfig.CATEGORY_FAMILIES
                            + com.trmtgtnh.config.ConfigFile.CATEGORY_SPLITTER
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
        WearRestitch.get()
            .requestRestitch("Classic wear " + (on ? "on." : "off."));
    }

    @Override
    public void setServerPricing(WearMath.Pricing pricing) {
        ClientRules.get()
            .setServerPricing(pricing);
    }

    @Override
    public void considerServerBuild(boolean sent, int protocol, String build) {
        OlderServerNotice.rulesArrived(sent, protocol, build);
    }

    @Override
    public void applyClientRules(java.util.List<com.trmtgtnh.util.ClientSettingRules.Rule> rules) {
        ClientRules.get()
            .applyClientRules(rules);
    }

    @Override
    public void considerServerTable(boolean sent, long fingerprint) {
        ClientRules.get()
            .considerServerTable(sent, fingerprint);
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
            WearRestitch.get()
                .requestRestitch("This server's wear patterns differ from the ones your own files give.");
        }
    }

    /** A signature of every pattern a looks file names, as the set in use defines it. */
    private static long drawnPatterns() {
        com.trmtgtnh.data.DataTable table = com.trmtgtnh.dataload.DataLoad.table();
        return com.trmtgtnh.client.texture.PatternSet.drawnSignature(table, com.trmtgtnh.dataload.BlockLooks.patternsNamed(table));
    }

    @Override
    public void installServerTable(long fingerprint, boolean holdsSwitch, byte[] bytes, boolean keysCarryForm) {
        ClientRules.get()
            .installServerTable(fingerprint, holdsSwitch, bytes, keysCarryForm);
    }

    // ------------------------------------------------------------------
    // Screens and readouts
    // ------------------------------------------------------------------

    @Override
    public com.trmtgtnh.api.Inspection apiInspect(net.minecraft.world.level.Level level, int x, int y, int z) {
        return level instanceof net.minecraft.client.multiplayer.ClientLevel
            ? ApiInspection.inspect((net.minecraft.client.multiplayer.ClientLevel) level, x, y, z)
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

    /**
     * The server's answer about the snapshot sides: the screen, opened on it, or - when it is already
     * open - refreshed in place, so pressing a button does not blink the screen (1.7.10 {@code ClientProxy.openSnapshotScreen}).
     */
    /** The world's own server has found wear lost: its question, shown once the player is in the world (0.9.229). */
    @Override
    public void offerWearRestore(int chunks, long newestBackupMillis, boolean newerWorld, boolean mirrorHolds,
        boolean dataPutBack) {
        com.trmtgtnh.client.gui.GuiWearRestore.offer(chunks, newestBackupMillis, newerWorld, mirrorHolds, dataPutBack);
    }

    @Override
    public void openSnapshotScreen(int flags) {
        net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
        boolean asked = com.trmtgtnh.item.ItemSnapshotTool.answerAsked();
        if (client.gui.screen() instanceof com.trmtgtnh.client.gui.GuiSnapshot) {
            ((com.trmtgtnh.client.gui.GuiSnapshot) client.gui.screen()).update(flags);
            return;
        }
        // A gesture's answer opens no screen (0.9.228): only the answer to holding the modifier and
        // using the tool does. Anything else is dropped here.
        if (!asked) return;
        client.gui.setScreen(new com.trmtgtnh.client.gui.GuiSnapshot(flags));
    }

    /** Whether this is the client's own thread, where its world is read (trmtr-api's position queries). */
    @Override
    public boolean onClientThread() {
        return net.minecraft.client.Minecraft.getInstance()
            .isSameThread();
    }

    /**
     * Opens the guide book at this ordinal.
     *
     * <p>
     * An ordinal rather than the enum, because the item that asks lives in the shared module; see
     * the seam for why. Out of range is ignored rather than clamped - a number nobody sent is better
     * answered with nothing than with the wrong book.
     */
    @Override
    public void openGuideScreen(int bookOrdinal) {
        com.trmtgtnh.item.GuideBook[] books = com.trmtgtnh.item.GuideBook.values();
        if (bookOrdinal < 0 || bookOrdinal >= books.length) return;
        net.minecraft.client.Minecraft.getInstance().gui
            .setScreen(new com.trmtgtnh.client.gui.GuiGuideBook(books[bookOrdinal]));
    }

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
        WearRestitch.get()
            .requestRestitch("A wear preview was asked for.");
    }

    /**
     * Ctrl, which is what both older editions ask for, asked of the screen's own helper.
     *
     * <p>
     * The helper rather than the keyboard directly, because it is the same question every screen in
     * the game asks and it already knows about the platforms where Ctrl is not Ctrl.
     */
    @Override
    public boolean modifierHeld() {
        return controlDown();
    }

    /**
     * 1.21.1's {@code Screen.hasControlDown}, asked the way it asked. 1.21.9 took the static helper away when input
     * events became records that carry their own modifiers, and a modifier held between events has no event to ask, so
     * the keyboard is read here as the helper read it: Cmd on macOS, where the game's own quirk puts Ctrl's shortcuts
     * ({@code InputQuirks.REPLACE_CTRL_KEY_WITH_CMD_KEY}), and either Ctrl key everywhere else.
     */
    static boolean controlDown() {
        net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
        if (client == null || client.getWindow() == null) return false;
        com.mojang.blaze3d.platform.Window window = client.getWindow();
        if (net.minecraft.client.input.InputQuirks.REPLACE_CTRL_KEY_WITH_CMD_KEY) {
            return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, 343)
                || com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, 347);
        }
        return com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, 341)
            || com.mojang.blaze3d.platform.InputConstants.isKeyDown(window, 345);
    }

    /**
     * The server is deciding the geometry, so this client's own choice is held.
     *
     * <p>
     * Said in chat, through the same notice every other line of this mod uses, in 1.7.10's words and
     * gray: what the server sets, that the change is saved, and that it applies on leaving.
     * A wear editor chip says it each time, because it answers a button just pressed; the settings
     * screen's Done says it once a visit, which {@code ServerRules.shouldTellPlayer} decides.
     */
    @Override
    public void tellServerOwnsGeometry() {
        net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
        if (client == null || client.player == null) return;
        com.trmtgtnh.server.Notices.say(
            client.player,
            com.trmtgtnh.server.Notices.line(
                com.trmtgtnh.util.Translate.get("trmtgtnh.rules.serverOwnsGeometry"),
                net.minecraft.ChatFormatting.GRAY,
                true));
    }

    /**
     * The settings changed, so what this client holds derived from them is rebuilt.
     *
     * <p>
     * Handed to the client thread rather than done here: this is called from wherever the reload
     * was asked for, which on a dedicated server's command is a server thread and on a screen's
     * Done button is the client's, and taking every ghost in the world off and putting it back is
     * not something to do from whichever of those happened to arrive.
     */
    @Override
    public void onConfigChanged(com.trmtgtnh.config.ConfigReload.Delta delta) {
        if (delta == null || !delta.any()) return;
        com.trmtgtnh.util.MainThread.onClient(() -> applyLocally(delta));
    }

    private void applyLocally(com.trmtgtnh.config.ConfigReload.Delta delta) {
        if (delta.textures) {
            WearRestitch.get()
                .requestRestitch("Wear textures changed.");
        }
        if (delta.needsRepaint()) {
            // Always off before on. Painting is skipped where a ghost already stands, so a block that
            // has just stopped being tracked would otherwise keep the one it has for ever.
            OverlayPainter painter = OverlayPainter.get();
            painter.restoreAll();
            if (com.trmtgtnh.config.TrmtConfig.enabled && com.trmtgtnh.config.TrmtConfig.overlayVisible()) {
                painter.repaintAll();
            }
        }
        // The server stops spending bandwidth on a player who cannot see the result. The player's own
        // choice, as the first hello sends, rather than what is visible: a server that remembered
        // visibility as the player's wish kept sending wear to somebody who had switched it off.
        if (delta.showErosionMoved && announced) {
            com.trmtgtnh.network.TrmtNetwork.sendHello(com.trmtgtnh.config.TrmtConfig.showErosion);
        }
        if (delta.showErosionMoved && !com.trmtgtnh.config.TrmtConfig.showErosion
            && com.trmtgtnh.config.TrmtConfig.overlayForced) {
            net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
            if (client != null && client.player != null) {
                com.trmtgtnh.server.Notices.say(
                    client.player,
                    com.trmtgtnh.server.Notices.line(
                        "This server has worn ground you can walk down into, so path visuals cannot be switched off here. Your setting will apply everywhere else.",
                        net.minecraft.ChatFormatting.YELLOW,
                        true));
            }
        }
        // Last, because the table this asks for is installed from the queue and repaints on its own. An edit
        // made on the config screen mid-visit - a block added to a family, one excluded - publishes a table the
        // server may not be using, and until 0.9.219 nothing here ever looked again.
        ClientRules.get()
            .recheckServerTable();
    }

    /**
     * The same rebuild as a server's, run where it is safe to run it.
     *
     * <p>
     * A client sees the ids move on more than one thread: a single-player world takes its ids and gives them
     * back on its own server thread, and is rebuilt where it stands; a visit's arrive on the network thread,
     * where rebuilding would race the painter, so that one is queued. The wear atlas needs nothing - it is
     * filed by block object, which no move renumbers - and the line queued after the rebuild says how many
     * blocks with wear of their own now carry another id. The 1.7.10 edition's method.
     */
    @Override
    public void idsMoved() {
        boolean inPlace = net.minecraft.client.Minecraft.getInstance()
            .isSameThread() || com.trmtgtnh.Trmt.onServerThread();
        Runnable rebuild = () -> {
            com.trmtgtnh.Trmt.LOG.info("Block ids changed; rebuilding the surface table under them");
            ClientRules.resettleSurfaces();
        };
        try {
            if (inPlace) {
                rebuild.run();
            } else {
                com.trmtgtnh.util.MainThread.onClient(rebuild);
            }
        } finally {
            // Queued whatever the rebuild did: one run where it stands can throw, and the throw goes on to the
            // loader as it always has without taking the icons' reset and the atlas's audit with it.
            com.trmtgtnh.util.MainThread.onClient(com.trmtgtnh.client.gui.WearIcons::reset);
            com.trmtgtnh.util.MainThread.onClient(com.trmtgtnh.client.texture.WearTextures::auditAfterIdMove);
        }
    }

    /**
     * What a tick with no world in it still has to do: run what was handed to this thread, and a rebuild of
     * the wear pictures that was asked for.
     *
     * <p>
     * The 1.7.10 edition does both above its world check. So a look changed at the main menu takes there,
     * since going into a world builds nothing, and a rebuild asked for on the way out of a world runs before
     * the next one rather than in the middle of joining it. Until 0.9.219 both waited for a world here.
     */
    public static void idleTick() {
        com.trmtgtnh.util.MainThread.drainClient();
        com.trmtgtnh.client.texture.WearTextures.resolveAfterStartup();
        WearRestitch.get()
            .serviceRestitch();
    }

    @Override
    public void openTamperScreen(net.minecraft.world.item.ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        net.minecraft.client.Minecraft.getInstance().gui
            .setScreen(new com.trmtgtnh.client.gui.GuiTamper(stack));
    }

    // ------------------------------------------------------------------
    // What the ghost block asks back
    // ------------------------------------------------------------------

    @Override
    public short ghostRecordAt(BlockGetter level, int x, int y, int z) {
        return ClientOverlay.get()
            .ghostRecordAt(level, x, y, z);
    }

    @Override
    public void holdDust(BlockGetter level, net.minecraft.core.BlockPos pos) {
        com.trmtgtnh.client.model.GhostDust.hold(
            com.trmtgtnh.erosion.ErosionState.familyOf(ghostRecordAt(level, pos.getX(), pos.getY(), pos.getZ())));
    }

    @Override
    public int ghostOriginAt(int x, int y, int z) {
        return ClientOverlay.get()
            .ghostOriginAt(x, y, z);
    }

    @Override
    public boolean wearRecordedIn(int chunkX, int chunkZ) {
        return ClientErosionCache.get()
            .overlay(chunkX, chunkZ) != null;
    }

    @Override
    public int clientLightLevel(int x, int y, int z) {
        return ClientOverlay.get()
            .clientLightLevel(x, y, z);
    }

    @Override
    public double settledDropUnder(int x, int y, int z) {
        return ClientOverlay.get()
            .settledDropUnder(x, y, z);
    }

    // ------------------------------------------------------------------
    // What a loader's client tick has to drive
    // ------------------------------------------------------------------

    /**
     * One client tick's worth of work, called by each loader's own tick hook.
     *
     * <p>
     * Three things, and the order is the order the 1.12.2 proxy does them in. Whatever other threads
     * have left for the client thread is run first, because a packet handled off-thread may have
     * queued a repaint. Then the painter's queue is drained against its own per-tick budget. Then a
     * pending rebuild of the pictures is counted down, which is last because it stops the game for a
     * moment when it fires and everything above it should have happened first.
     */
    public static void tick() {
        // The hold a ghost takes while its dust is spawned, let go of here, as the 1.7.10 edition's is: a tick is the
        // smallest window that covers the spawn (0.9.223).
        com.trmtgtnh.client.model.GhostDust.release();
        // At the end of the client's tick, after its clicks: whether a chunk tamper's press is still held.
        followTheAttackKey();
        sayHello();
        tellAboutTheModifier();
        tellAboutTheProbe();
        // Put in place once, from here rather than from start-up: JourneyMap builds its own tables
        // as a world loads, and a BlockMD asked for before then is one it will replace.
        com.trmtgtnh.client.journeymap.JourneyMapColors.tick();
        askAboutCrosshair();
        com.trmtgtnh.util.MainThread.drainClient();
        OverlayPainter.get()
            .tick();
        com.trmtgtnh.client.texture.WearTextures.resolveAfterStartup();
        WearRestitch.get()
            .serviceRestitch();
    }

    /**
     * Tells a chunk tamper's press, each client tick, whether the attack key is still held on a block (0.9.229).
     *
     * <p>
     * The game's own reading of a held key for digging, which is what continues or stops a dig: no screen, the mouse
     * taken and the key down, and the crosshair on a block. The left-clicks alone cannot say it, since the game's dig
     * delay sends none for several ticks of a held key; see {@code ReinforceGestures.heldThrough}.
     */
    private static void followTheAttackKey() {
        net.minecraft.client.Minecraft game = net.minecraft.client.Minecraft.getInstance();
        if (game == null || game.player == null) return;
        net.minecraft.world.phys.HitResult target = game.hitResult;
        com.trmtgtnh.item.ReinforceGestures.clientTicked(
            game.gui.screen() == null && game.mouseHandler.isMouseGrabbed() && game.options.keyAttack.isDown(),
            target != null && target.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK,
            game.player.tickCount);
    }

    /**
     * Asks the server about the block under the crosshair, where anything is going to read the answer.
     *
     * <p>
     * <strong>Nothing called this, so nothing ever asked.</strong> {@code InspectionCache} holds the
     * reply and {@code WailaCompat} reads it, and between them was a poll no tick performed - so
     * {@code has(x, y, z)} was false for every position and a tooltip showed a square's wear but
     * never its reinforcement, its ward or how far along its run it was. Carried from the 1.12.2
     * edition's {@code askAboutCrosshair}, which is where the gate below comes from.
     */
    private static void askAboutCrosshair() {
        net.minecraft.client.Minecraft game = net.minecraft.client.Minecraft.getInstance();
        if (game == null || game.level == null) return;

        net.minecraft.world.phys.HitResult target = game.hitResult;
        if (target == null || target.getType() != net.minecraft.world.phys.HitResult.Type.BLOCK) {
            InspectionCache.clear();
            return;
        }
        net.minecraft.core.BlockPos at = ((net.minecraft.world.phys.BlockHitResult) target).getBlockPos();
        if (at == null) {
            InspectionCache.clear();
            return;
        }

        // Digging and placing make the server send the block back, and placing the one it was set against
        // too, each over the ghost standing there - which reads in game as a path healing the instant it is
        // swung at. Those are the crosshair block and its neighbours, so all seven are looked at again every
        // tick, as the 1.7.10 edition's verifyInteraction does (0.9.222).
        OverlayPainter painter = OverlayPainter.get();
        painter.verifyPosition(game.level, at.getX(), at.getY(), at.getZ());
        boolean ghost = game.level.getBlockState(at)
            .getBlock() instanceof com.trmtgtnh.block.BlockGhost;
        if (com.trmtgtnh.util.InspectionReach.asks(
            InspectionCache.hasReader(),
            ghost,
            com.trmtgtnh.config.TrmtConfig.reinforceEnabled,
            com.trmtgtnh.config.TrmtConfig.wardEnabled)) {
            InspectionCache.poll(at.getX(), at.getY(), at.getZ());
        } else {
            InspectionCache.clear();
        }
        painter.verifyPosition(game.level, at.getX(), at.getY() - 1, at.getZ());
        painter.verifyPosition(game.level, at.getX(), at.getY() + 1, at.getZ());
        painter.verifyPosition(game.level, at.getX() - 1, at.getY(), at.getZ());
        painter.verifyPosition(game.level, at.getX() + 1, at.getY(), at.getZ());
        painter.verifyPosition(game.level, at.getX(), at.getY(), at.getZ() - 1);
        painter.verifyPosition(game.level, at.getX(), at.getY(), at.getZ() + 1);
    }

    /** Whether the modifier was held last tick, so only the changes are sent. */
    private static boolean modifierWasDown;

    /** What this client's last hello said of The One Probe's lines (0.9.224). */
    private static boolean probeLinesSaid;

    /**
     * Says a change to the switch that hides this mod's lines in every probe mod, in a hello, from whichever screen or
     * file it was changed in (0.9.224). The probe's lines are written on the server, so that is where the switch has to
     * be known. The hello answers with the player's surroundings again, as the overlay's own switch does; it is a
     * setting, changed by hand, and rarely.
     */
    private static void tellAboutTheProbe() {
        if (!announced || com.trmtgtnh.config.TrmtConfig.probeLines == probeLinesSaid) return;
        probeLinesSaid = com.trmtgtnh.config.TrmtConfig.probeLines;
        com.trmtgtnh.network.TrmtNetwork.sendHello(com.trmtgtnh.config.TrmtConfig.showErosion);
    }

    /**
     * Tells the server whether the modifier key is held, when that changes.
     *
     * <p>
     * A key a server cannot see. The client knows it is held and the server is the side that acts on
     * a click, so unless this is sent the server never hears a byte of it and a chunk tamper's
     * modified click behaves as an ordinary one. The packet and its handler were both here and
     * registered; nothing sent one, which is the same shape as the rest of this edition's gaps.
     *
     * <p>
     * Sent on the transition rather than with the click, which is the whole reason it works: a message
     * sent a tick before a click arrives before that click, whereas a modifier sent alongside one
     * would be racing the click it is meant to qualify.
     *
     * <p>
     * Only while a chunk tamper is held, so a player holding control for any other reason is not
     * sending packets about it.
     */
    private static void tellAboutTheModifier() {
        net.minecraft.client.Minecraft client = net.minecraft.client.Minecraft.getInstance();
        if (client == null || client.player == null) return;

        // Either hand: a chunk tamper in the off hand opens its screen on a modifier click too, and until 0.9.222 the
        // server was never told the modifier was down, so the same click also mended or pinned.
        boolean relevant = client.player.getMainHandItem()
            .getItem() instanceof com.trmtgtnh.item.ItemChunkTamper
            || client.player.getOffhandItem()
                .getItem() instanceof com.trmtgtnh.item.ItemChunkTamper;
        boolean down = relevant && controlDown();
        if (down == modifierWasDown) return;

        modifierWasDown = down;
        com.trmtgtnh.network.TrmtNetwork.sendModifier(down);
    }

    /** Whether this client has told the server it is here, which is said once a visit. */
    private static boolean announced;

    /**
     * Tells the server this client has the mod and whether it wants worn ground drawn.
     *
     * <p>
     * <strong>Nothing arrives until this is said.</strong> The server sends a chunk's wear only to a
     * player it has heard from - that is what {@code TrmtNetwork.isSubscribed} asks - so a client that
     * never says hello gets a world whose roads are all unworn, with no error anywhere and the whole
     * server half working perfectly. Which is exactly what happened when this was left out: the store
     * held twenty-six worn positions and the client's overlay held none.
     *
     * <p>
     * From the tick rather than from a join hook, which is what both older editions do and for the
     * same reason: it is the plainest test of the thing that matters, that there is a world and a
     * player in it to be answered.
     */
    private static void sayHello() {
        if (announced) return;
        announced = true;
        probeLinesSaid = com.trmtgtnh.config.TrmtConfig.probeLines;
        com.trmtgtnh.network.TrmtNetwork.sendHello(com.trmtgtnh.config.TrmtConfig.showErosion);
        // And, once a session, the player is told when this jar is a snapshot (0.9.223).
        SnapshotNotice.joined(net.minecraft.client.Minecraft.getInstance());
    }

    /** Whether this connection has heard a server's brand since its last login (1.0.2). */
    private static boolean brandHeard;

    /** The remote connection can exist during configuration, before Minecraft has a play listener or player. */
    private static volatile net.minecraft.network.Connection visitConnection;

    /**
     * Each loader's login hook: this client joined a server, or a proxy moved it to another by sending the game's login
     * again (Velocity, a transfer, and from 1.20.2 every proxy's switch, through a new configuration). A login during a
     * visit is a new server, and until 1.0.2 the visit's {@link #announced} outlived it: no hello went to the next
     * server, so it sent no rules and no wear, and its ground stood unworn until the client reconnected. So the last
     * visit is left as a disconnect leaves it ({@link #leaveWorld}: the old server's queued packets first, its rules and
     * the wear it sent let go, this client's own settings read back) and the next tick says hello to the new one. A
     * first login meets nothing announced and leaves nothing. The protocol is forgotten as before (review).
     */
    public static void joinedServer() {
        net.minecraft.network.Connection connection = visitConnection;
        if (announced) leaveWorld();
        Minecraft client = Minecraft.getInstance();
        if (client.getSingleplayerServer() == null) {
            if (client.getConnection() != null) connection = client.getConnection().getConnection();
            if (connection != null) trackRemoteConnection(connection);
            else TrmtConfig.remoteVisit(true);
        } else {
            TrmtConfig.remoteVisit(false);
        }
        brandHeard = false;
        com.trmtgtnh.network.TrmtNetwork.joinedServer();
    }

    /**
     * A server's brand arrived. A game sends it once a login, so a second brand in one connection is a proxy that moved
     * this client to another server by a respawn alone, as BungeeCord does before 1.20.2: no login comes, so
     * {@link #joinedServer} never hears it, and the new server, never told hello, sent nothing (1.0.2). It is left as
     * a new login's last visit is. A respawn is no seam for it, since a death and a dimension change respawn too; the
     * brand is the new server's own first word, forwarded by the proxy. A server that sent its brand twice would only
     * be greeted again, its wear sent once more.
     */
    public static void heardBrand() {
        if (brandHeard && announced) {
            net.minecraft.network.Connection connection = visitConnection;
            leaveWorld();
            if (Minecraft.getInstance().getSingleplayerServer() == null) {
                if (connection != null) trackRemoteConnection(connection);
                else TrmtConfig.remoteVisit(true);
            }
        }
        brandHeard = true;
    }

    /** A login that never reached an in-world tick still needs the ordinary leave hand-back. */
    public static boolean visitAborted(boolean connected) {
        boolean tracked = visitConnection != null && (visitConnection.isConnected() || visitConnection.isConnecting());
        return TrmtConfig.remoteVisitActive() && !connected && !tracked;
    }

    /** Configuration packets can move block ids before the play-phase login callback. */
    public static void trackRemoteConnection(net.minecraft.network.Connection connection) {
        visitConnection = connection;
        TrmtConfig.remoteVisit(true);
    }

    /**
     * Puts everything this client is holding back, for leaving a world.
     *
     * <p>
     * The ghosts first, because the caches are the only record of what each one was covering and
     * lifting a ghost needs that record. Then the queue, then the caches, then the two things the
     * server set for the visit - its rules and its surface table - which are the server's and have no
     * business outliving the connection.
     *
     * <p>
     * <strong>And this client's own settings read back, which until 0.9.219 nothing did.</strong>
     * Releasing a server's rules only stops holding them; what they wrote into the live settings stays
     * until something reads the file again - so the decay mode, the wear-through switches and every
     * family's stages, depth and successors went on being the last server's, into the next world opened,
     * until the config screen's Done, {@code /trmt reload} or a restart. The 1.7.10 edition's hand-back:
     * the chains taken under the server, the rules and the table released, the file read, and only then
     * asked whether the chains or the switches moved - asked before the read they compare the server's
     * chains with themselves.
     */
    public static void leaveWorld() {
        // A proxy's configuration phase has already cleared the old world, but its connection is still carrying the
        // next server's registry and tags. Hand back the old world's state without disarming that new visit.
        boolean continuingRemote = TrmtConfig.remoteVisitActive() && visitConnection != null
            && (visitConnection.isConnected() || visitConnection.isConnecting());
        // After everything the old server had already sent (0.9.227): every packet handler queues its
        // work here, and each loader called this before the tick's drain, so a chunk's wear or the server's rules
        // queued as the connection closed ran after the hand-back - painted into the next world at the same chunk,
        // or held at the menu. 1.7.10 queues its hand-back behind them; draining first is the same order.
        com.trmtgtnh.util.MainThread.drainClient();
        // Said again on the next visit: a server has no memory of this client between connections.
        announced = false;
        // The server forgot the modifier the moment this connection went; if this did not forget it
        // too, a client that left with the key down would never send the transition again, and the
        // next server would be told the key was held only when it was finally let go.
        modifierWasDown = false;
        OverlayPainter.get()
            .restoreAll();
        // What is left queued names chunks of a world that is going away. Restoring first and
        // emptying second is the order that matters: a queue drained into the next world would paint
        // this one's roads onto it, at the coordinates they had here.
        OverlayPainter.get()
            .clearQueue();
        ClientErosionCache.get()
            .clear();
        ClientLightCache.get()
            .clear();
        InspectionCache.clear();
        ApiInspection.clear();
        int[] underServer = ServerRules.chainAppearances();
        ServerRules.release();
        // Where the server's rules are dropped, so the next visit is told afresh whether its server is older (0.9.228).
        OlderServerNotice.leave();
        // And the server's protocol, so the next server is sent no message before its own rules say it reads it.
        com.trmtgtnh.network.TrmtNetwork.leftServer();
        // The server's wear patterns are the visit's (trmtr-api 1.1.0): let go, and the pictures built again where a
        // pattern some block draws was the server's.
        long patternsUnderServer = drawnPatterns();
        com.trmtgtnh.client.texture.PatternSet.release();
        if (drawnPatterns() != patternsUnderServer) {
            WearRestitch.get()
                .requestRestitch("Back on the wear patterns your own files give.");
        }
        // And a snapshot screen asked for and never answered cannot open at a gesture in the next world (0.9.228).
        com.trmtgtnh.item.ItemSnapshotTool.forgetScreenAsk();
        // The table a server named is the server's answer to what erodes, and a client that kept it
        // would meet the next world holding the last one's list. Released before the read, so the
        // rebuild below publishes this client's own table rather than the visit's again.
        boolean tableHandedBack = com.trmtgtnh.surface.SurfaceRegistry.releaseServerTable();
        ClientRules.get()
            .leave();
        if (!continuingRemote) {
            visitConnection = null;
            TrmtConfig.remoteVisit(false);
        }
        com.trmtgtnh.config.TrmtConfig.read();
        boolean appearancesHandedBack = ServerRules.appearancesMovedFrom(underServer);
        boolean enabledHandedBack = ServerRules.enabledMovedFrom(underServer);
        // The mirror of the join: a family this client had switched off can have been resolved into its
        // table for the visit, and leaving it there would go on trampling ground the player's own file had
        // said to leave alone.
        if (enabledHandedBack || tableHandedBack) ClientRules.resettleSurfaces();
        // The settle switch was the server's for the visit (0.9.223), and the read above handed this client's own
        // back: what settles is marked again from it.
        com.trmtgtnh.erosion.PhysicalDecay.markSettlingBlocks();
        if (tableHandedBack) com.trmtgtnh.client.gui.WearIcons.reset();
        // A client that wore a server's chains needs its own pictures back - serviced with no world loaded,
        // see idleTick, so before the next world rather than in the middle of joining it.
        if (appearancesHandedBack) {
            WearRestitch.get()
                .requestRestitch("Back on the materials your own config draws.");
        }
        // The server's rules for this player's own settings last (0.9.229): let go and read again on their own, after
        // the hand-back above, so what the read moves is theirs alone and a rebuild of the pictures is asked for only
        // where a setting they are built from actually changes - as a server clearing its list does.
        if (com.trmtgtnh.config.ClientSettingsHeld.held()) {
            com.trmtgtnh.config.ClientSettingsHeld.release();
            com.trmtgtnh.config.ConfigReload.fromClientRules();
        }
        // And the map's coalescing, so the first square painted in the next world is told about
        // whatever the last one in this world happened to be.
        com.trmtgtnh.client.xaero.XaeroMinimap.reset();
        com.trmtgtnh.client.journeymap.JourneyMapColors.reset();
    }

    /**
     * The server told the client to forget a chunk: its wear and its lights go with it, as the 1.7.10 edition's chunk
     * unload takes them. Nothing needs restoring - the client is discarding that copy of the world wholesale - and the
     * server sends the chunk's wear again, whole, when it is watched again, unless there is none left to send: which is
     * exactly the case that kept an old record here until 0.9.222, so a chunk healed bare or put out while the player
     * was away came back painted from it. The lights especially: a chunk with nothing lit in it sends no
     * light packet to say so, and would come back still glowing. Run from this mod's own queue, where each loader's
     * packet hook puts it behind the mod's packets that arrived first (ClearsInPacketOrder, 0.9.222).
     */
    public static void forgetChunk(int chunkX, int chunkZ) {
        ClientErosionCache.get()
            .remove(chunkX, chunkZ);
        ClientLightCache.get()
            .remove(chunkX, chunkZ);
    }

    /**
     * A chunk arriving in the client's world with a record already held is queued for painting, whatever else is
     * switched on, as the 1.7.10 edition's chunk load does: the record often arrives before the blocks it describes,
     * and until 0.9.222 only the optional packet hook, or the rescan up to two seconds later, caught it.
     * Called by each loader's chunk-load hook.
     */
    public static void chunkLoaded(int chunkX, int chunkZ) {
        if (ClientErosionCache.get()
            .overlay(chunkX, chunkZ) == null) {
            // No record: the server sends none for a chunk with no wear, so Distant Horizons' far terrain is told that
            // whatever it remembered worn here healed while away (DistantColors).
            if (DistantColors.pluginRegistered()) {
                net.minecraft.client.multiplayer.ClientLevel level = net.minecraft.client.Minecraft.getInstance().level;
                DistantColors.arrivedBare(level, ClientOverlay.heldChunk(level, chunkX, chunkZ), chunkX, chunkZ);
            }
            return;
        }
        OverlayPainter.get()
            .queueChunk(chunkX, chunkZ);
    }

    /**
     * The client's world is being replaced - a change of dimension - so every record, light and queued chunk goes, as
     * the 1.7.10 edition's world unload takes them. Both caches are filed by chunk position alone, so until 0.9.222 the
     * last dimension's records sat on the next one's chunks at the same coordinates. Leaving a server is
     * {@link #leaveWorld}, which also restores; a world being replaced is thrown away whole and needs nothing put back.
     * Run from this mod's own queue, where each loader's hook on the client's level changing puts it, behind the old
     * world's packets still waiting there and ahead of the new one's (ClearsInPacketOrder, 0.9.222).
     */
    public static void forgetLevel() {
        ClientErosionCache.get()
            .clear();
        ClientLightCache.get()
            .clear();
        OverlayPainter.get()
            .clearQueue();
    }
}
