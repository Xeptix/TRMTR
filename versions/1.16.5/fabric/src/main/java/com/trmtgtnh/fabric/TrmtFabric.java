package com.trmtgtnh.fabric;

import java.io.File;

import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.core.Registry;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.block.BushBlock;

import com.trmtgtnh.ModsPresent;
import com.trmtgtnh.Trmt;
import com.trmtgtnh.block.ModBlocks;
import com.trmtgtnh.config.TrmtConfig;
import com.trmtgtnh.item.ModPotions;
import com.trmtgtnh.surface.Plants;

/**
 * Where the mod starts under Fabric.
 *
 * <p>
 * Thin on purpose. The two older editions put the lifecycle in the mod class itself, which worked
 * because each had one loader; here the same code has to start twice, so what is shared went into the
 * common module and what is left in this class is the two things only a loader can answer and the
 * order they have to be answered in.
 *
 * <p>
 * The order matters and is the whole reason this class reads as it does. The settings layer asks
 * whether other mods are installed while it is being read, so the answer has to be in place before
 * the file is. Reading the settings first would not fail - it would quietly decide that no companion
 * mod is present and configure the mod for a world that is not there.
 */
public final class TrmtFabric implements ModInitializer {

    /**
     * The server while it is running, or null.
     *
     * <p>
     * Fabric has no static accessor for it, so it is caught as it starts and let go as it stops. That
     * is also the more honest answer than one: a client that has opened a single-player world keeps a
     * server instance after the world closes, and the question the settings layer asks is whether
     * there is a world here to tell about a change.
     */
    private static volatile MinecraftServer running;

    @Override
    public void onInitialize() {
        // Refuse an installed older API before data or plugins are read.
        com.trmtgtnh.apiload.ApiLoad.Stop olderApi = com.trmtgtnh.apiload.ApiLoad.olderApi(
            FabricLoader.getInstance().getGameDir().resolve("mods"));
        if (olderApi != null) throw new IllegalStateException(olderApi.whole());
        ModsPresent.use(
            modId -> FabricLoader.getInstance()
                .isModLoaded(modId));
        Trmt.useHost(() -> running);

        // Block ids moved: Fabric's registry sync renumbers blocks to a server's ids on joining it, to a
        // world's own as it opens, and back again. See ServerEvents.idsMoved.
        net.fabricmc.fabric.api.event.registry.RegistryIdRemapCallback.event(net.minecraft.core.Registry.BLOCK)
            .register(moved -> com.trmtgtnh.server.ServerEvents.idsMoved());

        // The same seam as the Forge side's, filled with this loader's word for it. See
        // OreNames.LazyTags for why a recipe cannot hold a tag fetched from the collection of the
        // moment.
        com.trmtgtnh.util.OreNames.use(name -> net.fabricmc.fabric.api.tag.TagRegistry.item(name));
        // forge: on Fabric too, at this version: this jar ships its own forge: tags for the vanilla materials
        // (data/forge/tags), so the settings' material names mean the same on both loaders.
        com.trmtgtnh.util.OreNames.namespace("forge");

        // Vanilla's bush class, which is what every plant that needs ground underneath it extends.
        // Forge answers this with its own IPlantable instead, so the two agree about vanilla and
        // differ about a modded plant that extends neither - see Plants for why that is the safe
        // direction to differ in.
        Plants.use(state -> state.getBlock() instanceof BushBlock);

        // What this build calls itself; see Trmt.useVersion and the Forge module's copy of this.
        Trmt.useVersion(
            net.fabricmc.loader.api.FabricLoader.getInstance()
                .getModContainer(Trmt.MODID)
                .map(
                    container -> container.getMetadata()
                        .getVersion()
                        .getFriendlyString())
                .orElse("unknown"));
        // This jar's line in the update check's version file, whether this is a development game, and the
        // mods this jar requires; see UpdateNotice and the Forge module's copy of this.
        com.trmtgtnh.server.UpdateNotice.edition(
            "1.16.5-fabric",
            FabricLoader.getInstance()
                .isDevelopmentEnvironment(),
            com.trmtgtnh.server.UpdateNotice.REQUIRED_FABRIC);
        // How the dependency check reads a required mod's version (0.9.221).
        com.trmtgtnh.server.UpdateNotice.modVersions(
            id -> FabricLoader.getInstance()
                .getModContainer(id)
                .map(
                    mod -> mod.getMetadata()
                        .getVersion()
                        .getFriendlyString())
                .orElse(null));

        // Before the world loads, which is the point: what erodes has to be known before the first
        // chunk is asked about, and on this edition nothing on a server ever worked it out.
        ServerLifecycleEvents.SERVER_STARTING
            .register(server -> com.trmtgtnh.server.ServerEvents.serverStarting(server));

        ServerLifecycleEvents.SERVER_STARTING.register(server -> running = server);
        // Once the worlds are loaded, as Forge's FMLServerStartedEvent and 1.7.10's are: examining the world reads
        // the save, which is not there before. Until 0.9.222 this ran at SERVER_STARTING, before the worlds loaded.
        // After the server is on record, because both writers ask this mod where it is.
        ServerLifecycleEvents.SERVER_STARTED.register(server -> com.trmtgtnh.server.ServerEvents.serverStarted(server));
        // Once the server has stopped, after its last save - Forge's FMLServerStoppedEvent and 1.7.10's moment. Until
        // 0.9.222 this was SERVER_STOPPING, which Fabric fires at the head of the shutdown, before the server saves its
        // worlds: the wear store was emptied first, every loaded chunk was then saved without its wear, and each world
        // lost what had been worn since its last autosave every time it closed.
        ServerLifecycleEvents.SERVER_STOPPED.register(server -> {
            running = null;
            com.trmtgtnh.server.ServerEvents.serverStopped();
        });

        // Fabric has no registry event to wait for: the registries are open during initialisation and
        // closed after it, so this is both the right moment and the only one. Before the settings are
        // read, because nothing in registration may depend on a setting - which blocks exist goes into
        // a save's own record of what exists, and a set that varies with the settings is a save that
        // will not open after somebody changes one.
        ModBlocks.register((name, block) -> Registry.register(Registry.BLOCK, name, block));

        ModPotions.register((name, effect) -> Registry.register(Registry.MOB_EFFECT, name, effect));

        com.trmtgtnh.item.ModItems.register((name, item) -> Registry.register(Registry.ITEM, name, item));
        com.trmtgtnh.item.ModEnchantments
            .register((name, enchantment) -> Registry.register(Registry.ENCHANTMENT, name, enchantment));

        // The golem, and its four numbers in the same breath. Forge needs two moments for this and
        // Fabric one, which is why ModEntities asks for both in a single call and lets the loader
        // decide when each happens; see ForgeRegistration.attributes for the other half of it.
        com.trmtgtnh.entity.ModEntities.register(new com.trmtgtnh.entity.ModEntities.Registrar() {

            @Override
            public void entity(net.minecraft.resources.ResourceLocation name,
                net.minecraft.world.entity.EntityType<?> type) {
                Registry.register(Registry.ENTITY_TYPE, name, type);
            }

            @Override
            @SuppressWarnings("unchecked")
            public void attributes(net.minecraft.world.entity.EntityType<?> type,
                net.minecraft.world.entity.ai.attributes.AttributeSupplier.Builder built) {
                // The cast is the registry's doing rather than ours: Fabric's helper is declared
                // for a type of living entity and ModEntities hands over a type of anything,
                // because the seam has to be able to carry an entity that is not a mob one day.
                net.fabricmc.fabric.api.object.builder.v1.entity.FabricDefaultAttributeRegistry.register(
                    (net.minecraft.world.entity.EntityType<? extends net.minecraft.world.entity.LivingEntity>) type,
                    built);
            }
        });
        registerGolemMenu();

        FabricChannel.open();

        // How to ask a container what is inside it, which here means a bucket and nothing else. See
        // Fluids for why that is the loader's limit rather than this mod's.
        FabricFluids.use();

        // The four moments Fabric has an event for. The other seven are mixins, and FabricEvents
        // says which and why.
        FabricEvents.open();

        TrmtConfig.load(
            new File(
                FabricLoader.getInstance()
                    .getConfigDir()
                    .toFile(),
                Trmt.MODID + ".cfg"));

        // The data files and trmtr-api (and 2.5): where Fabric's mods are, which packs are
        // Fabric API's own packs of their files, the data-pack listener; then the first read, after the settings,
        // whose folder holds config/trmtr, and the plugins - here, from the main entry point, which every mod's
        // pre-launch entry point has run before, so an example mod has set what its plugin needs.
        FabricData.open();
        com.trmtgtnh.dataload.DataLoad.read();
        com.trmtgtnh.apiload.ApiLoad.start();

        Trmt.LOG.info("{} on Fabric, Minecraft 1.16.5", Trmt.NAME);
    }

    /**
     * The window the golem's orders are given through.
     *
     * <p>
     * An <em>extended</em> screen handler type, which is the one thing about this Fabric does its
     * own way: the ordinary one hands its factory a window id and the player's inventory and
     * nothing else, and this window has to know <em>which golem</em>. The extended one carries the
     * bytes the server wrote when it opened the thing. Forge's answer is
     * {@code IForgeContainerType}, which does the same job under another name.
     *
     * <p>
     * Opening it writes the golem's id into that buffer, and the client's end of
     * {@code ContainerGolem} reads it back and finds the entity. The identity check stays on the
     * server: the menu is only opened for a golem somebody is standing next to, and a client that
     * is sent an id it has no golem for refuses the window rather than showing an empty one.
     */
    private static void registerGolemMenu() {
        net.minecraft.world.inventory.MenuType<com.trmtgtnh.entity.ContainerGolem> type = net.fabricmc.fabric.api.screenhandler.v1.ScreenHandlerRegistry
            .registerExtended(
                new net.minecraft.resources.ResourceLocation(Trmt.MODID, "golem"),
                com.trmtgtnh.entity.ContainerGolem::new);
        com.trmtgtnh.entity.GolemMenu.use(type);

        com.trmtgtnh.entity.GolemMenu.use((player, golem) -> {
            if (!(player instanceof net.minecraft.server.level.ServerPlayer)) return;
            player.openMenu(new net.fabricmc.fabric.api.screenhandler.v1.ExtendedScreenHandlerFactory() {

                @Override
                public net.minecraft.network.chat.Component getDisplayName() {
                    return golem.getName();
                }

                @Override
                public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int windowId,
                    net.minecraft.world.entity.player.Inventory inventory,
                    net.minecraft.world.entity.player.Player opening) {
                    return new com.trmtgtnh.entity.ContainerGolem(windowId, inventory, golem);
                }

                @Override
                public void writeScreenOpeningData(net.minecraft.server.level.ServerPlayer to,
                    net.minecraft.network.FriendlyByteBuf buffer) {
                    buffer.writeVarInt(golem.getId());
                }
            });
        });
    }
}
