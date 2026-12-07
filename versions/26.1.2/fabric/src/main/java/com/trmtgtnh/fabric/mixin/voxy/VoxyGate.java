package com.trmtgtnh.fabric.mixin.voxy;

import java.util.List;
import java.util.Set;

import net.fabricmc.loader.api.FabricLoader;

import org.apache.logging.log4j.LogManager;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Refuses the Voxy mixin on a client that has no Voxy, as {@code CanvasGate} refuses Canvas's (1.0.2).
 *
 * <p>
 * Voxy is optional and never required: a mixin whose target class is nowhere is reported by Mixin as an error, and an
 * error in every log of every player without an optional mod teaches players to ignore this mod's errors. So the
 * Voxy config holds only {@link MixinVoxyIngestCovered}, and this decides before Mixin asks, from the loader's list of
 * mods rather than the class loader, which would define the class it was asked about.
 *
 * <p>
 * The hook is {@code require = 0}, so a Voxy that renames what it hooks still starts. That must not be quiet, because a
 * hook that misses lets ghosts into Voxy's saved block table again: so once it is applied, the hooked method is read
 * for the call to the hook, and its absence is said as an error naming the Voxy version.
 */
public final class VoxyGate implements IMixinConfigPlugin {

    /** Voxy's method the hook sits at the head of, as {@link MixinVoxyIngestCovered} names it. */
    static final String CONVERT = "convert";

    static final String CONVERT_DESCRIPTOR = "(Lme/cortex/voxy/common/voxelization/VoxelizedSection;"
        + "Lme/cortex/voxy/common/world/other/Mapper;Lnet/minecraft/world/level/chunk/PalettedContainer;"
        + "Lnet/minecraft/world/level/chunk/PalettedContainerRO;Lme/cortex/voxy/common/voxelization/ILightingSupplier;ZJ)"
        + "Lme/cortex/voxy/common/voxelization/VoxelizedSection;";

    private boolean present;

    @Override
    public void onLoad(String mixinPackage) {
        present = FabricLoader.getInstance().isModLoaded("voxy");
        LogManager.getLogger("TRMT: Reimagined")
            .info("Voxy at mixin load: {}", present ? "found" : "not found");
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return present;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName,
        IMixinInfo mixinInfo) {
        if (hooked(targetClass)) return;
        String version = FabricLoader.getInstance()
            .getModContainer("voxy")
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString())
            .orElse("?");
        LogManager.getLogger("TRMT: Reimagined")
            .error(
                "Voxy {} no longer has the conversion this mod hooks ({}.{}), so worn ground will reach Voxy's saved "
                    + "far terrain as this mod's ghost blocks, which that save cannot read once this mod is removed. "
                    + "Please report this with the Voxy version.",
                version, targetClassName, CONVERT);
    }

    /** Whether the conversion calls the hook's handler, as a hook that found its target makes it. */
    static boolean hooked(ClassNode target) {
        for (MethodNode method : target.methods) {
            if (!CONVERT.equals(method.name) || !CONVERT_DESCRIPTOR.equals(method.desc)) continue;
            for (AbstractInsnNode insn = method.instructions.getFirst(); insn != null; insn = insn.getNext()) {
                if (insn instanceof MethodInsnNode && ((MethodInsnNode) insn).name.contains("trmt$coveredForVoxy")) {
                    return true;
                }
            }
        }
        return false;
    }
}
