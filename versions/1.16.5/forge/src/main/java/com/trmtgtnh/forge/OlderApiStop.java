package com.trmtgtnh.forge;

import net.minecraftforge.fml.ModLoader;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.ModLoadingStage;
import net.minecraftforge.fml.ModLoadingWarning;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.forgespi.language.IModInfo;

import com.trmtgtnh.apiload.ApiLoad;

/**
 * An older trmtr-api jar beside TRMTR stops the game at start ("Both stop the game"), as Fabric Loader stops it
 * from the {@code breaks} in Fabric's {@code fabric.mod.json}: the check is made in this mod's constructor, once
 * ({@code ApiLoad.olderApi}, which also logs the refusal's line), and raised at its end, where Forge 36 shows a
 * constructor's error on its own loading error screen. That screen draws no more than two lines of an entry, the first
 * its own ("has failed to load correctly") and the second the exception's class and message, so the error carries the
 * file to delete in a few words and the two sentences go beside it as warnings, which the same screen lists under the
 * error, each with its two lines; a warning's text is its pattern's argument, never the pattern, so nothing in it is
 * read as a message format. Forge 36 has no way to add an error without throwing, and its deferred work runs apart from
 * the loading it would stop. On a server the same throw stops the start, its message in the crash report.
 */
final class OlderApiStop {

    private OlderApiStop() {}

    /** The constructor's last step: nothing where the API loaded is TRMTR's own or newer. */
    static void atConstruct() {
        ApiLoad.Stop stop = ApiLoad.olderApi(FMLPaths.MODSDIR.get());
        if (stop == null) return;
        IModInfo info = ModLoadingContext.get()
            .getActiveContainer()
            .getModInfo();
        ModLoader.get()
            .addWarning(new ModLoadingWarning(info, ModLoadingStage.CONSTRUCT, "{2}", stop.why));
        ModLoader.get()
            .addWarning(new ModLoadingWarning(info, ModLoadingStage.CONSTRUCT, "{2}", stop.fix));
        throw new RuntimeException(stop.brief);
    }
}
