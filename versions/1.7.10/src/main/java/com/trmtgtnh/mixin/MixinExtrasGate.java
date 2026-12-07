package com.trmtgtnh.mixin;

import java.util.List;
import java.util.Set;

import net.minecraft.launchwrapper.Launch;

import org.spongepowered.asm.lib.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies the stair hook's wrapped form where MixinExtras is in the game and its redirect form where it is not (1.0.2,
 * ).
 *
 * <p>
 * {@link MixinStairMetadataWrapped} chains with another mod's hook on the stair reads; {@link MixinStairMetadata}, the
 * redirect it stands in for, gives way to one. The wrap needs MixinExtras, which GT New Horizons and UniMixins carry
 * and this mod neither bundles nor requires, so the choice is made here, once, at the config's load: the wrapped form
 * with MixinExtras, the redirect without, one of the two and never both, since both would answer each read twice.
 * Every other mixin of the config applies as it always did. The 1.12.2 edition's {@code OculusGate} makes the same
 * choice for its own wrapped hooks.
 *
 * <p>
 * The question is a resource probe for the annotation the wrap is written with, never {@code Class.forName}: asking the
 * class loader for a class defines it, and this runs while Mixin is choosing what to apply, which is no time to load
 * anything. Asking for the bytes answers the same question and loads nothing. No MixinExtras class is named here as a
 * type, so a game without it loads this class as readily as one with it. Where the classes are present and MixinExtras
 * was never started, as no known loader does (UniMixins starts it, and the config's grass mixins rest on it already),
 * neither form reads, and a worn stair shapes and traces itself through its own view, as beside a rival redirect.
 *
 * <p>
 * The tree classes are Mixin's own relocated ASM ({@code org.spongepowered.asm.lib}), as UniMixins' Mixin declares
 * this interface: the same package the config's {@code minVersion} of 0.7.11 names, which every 1.7.10 Mixin this mod
 * runs under keeps.
 */
public final class MixinExtrasGate implements IMixinConfigPlugin {

    /** The annotation the wrapped form is written with, as a class file: its bytes are what is asked for. */
    static final String WRAP_OPERATION = "com/llamalad7/mixinextras/injector/wrapoperation/WrapOperation.class";

    /** The wrapped form of each hook, then its redirect form. */
    static final String[][] WRAPPED = { { "MixinStairMetadataWrapped", "MixinStairMetadata" } };

    private boolean extras;

    @Override
    public void onLoad(String mixinPackage) {
        extras = present();
        // Said, because the choice is otherwise silent: either form applies without a word.
        org.apache.logging.log4j.LogManager.getLogger("TRMT: Reimagined")
            .info(
                "MixinExtras at mixin load: {}, so the stair reads are {}",
                extras ? "found" : "not found",
                extras ? "wrapped" : "redirected");
    }

    private static boolean present() {
        try {
            return Launch.classLoader.getResource(WRAP_OPERATION) != null;
        } catch (Throwable noLoader) {
            // Nothing here is worth failing a mixin config over; without the answer, the redirect it always had.
            return false;
        }
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return applies(mixinClassName, extras);
    }

    /**
     * Whether a mixin applies, given whether MixinExtras is in the game: each wrapped form only with it, its redirect
     * form only without, and everything else always.
     */
    public static boolean applies(String mixinClassName, boolean mixinExtras) {
        String simple = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        for (String[] pair : WRAPPED) {
            if (simple.equals(pair[0])) return mixinExtras;
            if (simple.equals(pair[1])) return !mixinExtras;
        }
        return true;
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo info) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo info) {}
}
