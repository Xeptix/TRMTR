package com.trmtgtnh.forge;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.ModLoadingException;
import net.minecraftforge.fml.ModLoadingStage;
import net.minecraftforge.fml.loading.FMLPaths;

import com.trmtgtnh.apiload.ApiLoad;

/**
 * An older trmtr-api jar beside TRMTR stops the game at start, as Fabric Loader stops it
 * from the {@code breaks} in Fabric's {@code fabric.mod.json}: the check is made in this mod's constructor, once
 * ({@code ApiLoad.olderApi}, which also logs the refusal's line), and raised from Forge's own deferred work for the
 * constructing stage, which runs once every mod is constructed and passes a {@code ModLoadingException} to its loading
 * error screen as it is: the screen then reads the two sentences and nothing else, where an exception thrown from the
 * constructor itself is shown under Forge's "has failed to load correctly" with its class name before it. The text is
 * the pattern's argument ({@code {3}}), never the pattern, so nothing in it is read as a message format. On a server
 * the same error stops the start, its text in the log and the crash report.
 */
final class OlderApiStop {

    private OlderApiStop() {}

    /** In the constructor: nothing where the API loaded is TRMTR's own or newer. */
    static void atConstruct() {
        ApiLoad.Stop stop = ApiLoad.olderApi(
            FMLPaths.MODSDIR.get()
                .toFile(),
            net.minecraft.SharedConstants.getCurrentVersion()
                .name());
        if (stop == null) return;
        var info = ModList.getModContainerById(com.trmtgtnh.Trmt.MODID)
            .map(container -> container.getModInfo())
            .orElse(null);
        // Each event has a bus of its own from Forge 64 (EventBus 7), here in the mod's group.
        net.minecraftforge.fml.event.lifecycle.FMLConstructModEvent
            .getBus(
                net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get()
                    .getModBusGroup())
            .addListener(
                (net.minecraftforge.fml.event.lifecycle.FMLConstructModEvent constructed) -> constructed
                    .enqueueWork((Runnable) () -> {
                        throw new ModLoadingException(info, ModLoadingStage.CONSTRUCT, "{3}", null, stop.whole());
                    }));
    }
}
