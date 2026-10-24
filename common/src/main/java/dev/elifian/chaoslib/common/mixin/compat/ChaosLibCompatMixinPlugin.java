package dev.elifian.chaoslib.common.mixin.compat;

import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ChaosLibCompatMixinPlugin implements IMixinConfigPlugin {
    private static final String GATED_MARKER = ".mixin.compat.";

//#if MC >= 26.3
    //$$ private static final Map<String, List<String>> MODULE_MARKER_CLASSES = Map.of("sodium", List.of("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer"));
//#elseif MC >= 1.21.1
    //$$ private static final Map<String, List<String>> MODULE_MARKER_CLASSES = Map.of("iris", List.of("net.irisshaders.iris.Iris"), "sodium", List.of("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer"));
//#else
    private static final Map<String, List<String>> MODULE_MARKER_CLASSES = Map.of("iris", List.of("net.irisshaders.iris.Iris"), "sodium", List.of("net.caffeinemc.mods.sodium.client.render.SodiumWorldRenderer", "me.jellysquid.mods.sodium.client.render.SodiumWorldRenderer"), "embeddium", List.of("me.jellysquid.mods.sodium.client.render.SodiumWorldRenderer"));
//#endif

    @Override
    public void onLoad(String mixinPackage) {
    }

    @Override
    public String getRefMapperConfig() {
        return null;
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String module = moduleOf(mixinClassName);
        if (module == null) return true;

        for (String markerClass : MODULE_MARKER_CLASSES.getOrDefault(module, List.of())) {
            if (isClassPresent(markerClass)) return true;
        }

        return false;
    }

    private static boolean isClassPresent(String className) {
        try {
            MixinService.getService().getBytecodeProvider().getClassNode(className.replace('.', '/'));
            return true;
        } catch (Exception exception) {
            return false;
        }
    }

    private static String moduleOf(String mixinClassName) {
        int start = mixinClassName.indexOf(GATED_MARKER);
        if (start < 0) return null;
        start += GATED_MARKER.length();
        int end = mixinClassName.indexOf('.', start);
        return end >= 0 ? mixinClassName.substring(start, end) : null;
    }

    @Override
    public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {
    }

    @Override
    public List<String> getMixins() {
        return null;
    }

    @Override
    public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
    }
}
