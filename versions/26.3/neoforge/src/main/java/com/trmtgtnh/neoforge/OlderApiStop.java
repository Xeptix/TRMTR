package com.trmtgtnh.neoforge;

import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModLoadingException;
import net.neoforged.fml.ModLoadingIssue;
import net.neoforged.fml.event.lifecycle.FMLConstructModEvent;
import net.neoforged.fml.loading.FMLPaths;

import com.trmtgtnh.apiload.ApiLoad;

/**
 * An older trmtr-api jar beside TRMTR stops the game at start, as Fabric Loader stops it
 * from the {@code breaks} in Fabric's {@code fabric.mod.json}: the check is made in this mod's constructor, once
 * ({@code ApiLoad.olderApi}, which also logs the refusal's line), and raised from NeoForge's own deferred work for mod
 * construction, which runs once every mod is constructed and passes a {@code ModLoadingException} to its loading error
 * screen as it is: the screen then reads the two sentences and nothing else, where an exception thrown from the
 * constructor itself is shown under "has failed to load correctly" with its class name before it. The text is the
 * issue's argument ({@code %s}), never its key, so nothing in it is read as a message format. NeoForge's way to add an
 * issue without throwing is internal and lets a server go on starting. On a server the error stops the start, its text
 * in the log and the crash report.
 */
final class OlderApiStop {

    private OlderApiStop() {}

    /** In the constructor: nothing where the API loaded is TRMTR's own or newer. */
    static void atConstruct(IEventBus modBus, ModContainer container) {
        ApiLoad.Stop stop = ApiLoad.olderApi(
            FMLPaths.MODSDIR.get()
                .toFile(),
            net.minecraft.SharedConstants.getCurrentVersion()
                .name());
        if (stop == null) return;
        modBus.addListener(
            FMLConstructModEvent.class,
            constructed -> constructed.enqueueWork((Runnable) () -> {
                throw new ModLoadingException(
                    ModLoadingIssue.error("%s", stop.whole())
                        .withAffectedMod(container.getModInfo()));
            }));
    }
}
