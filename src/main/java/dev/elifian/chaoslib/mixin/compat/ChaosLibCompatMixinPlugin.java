package dev.elifian.chaoslib.mixin.compat;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Shared mixin config plugin for every third-party-mod compat config.
 *
 * <p>Each compat mixin lives in {@code dev.elifian.chaoslib.mixin.compat.<module>.*} and is only
 * applied when the corresponding mod is loaded. The required mod id is the {@code <module>} package
 * segment by default (e.g. {@code compat.guideme.*} requires mod {@code guideme}); add an entry to
 * {@link #MODULE_MOD_IDS} for a module whose mod id differs or that should accept several ids.</p>
 */
public final class ChaosLibCompatMixinPlugin implements IMixinConfigPlugin {
    private static final String[] GATED_MARKERS = {".mixin.compat.", ".mixin.additional."};

    /** Overrides for modules whose accepted mod ids differ from the package segment. */
    private static final Map<String, List<String>> MODULE_MOD_IDS = Map.of();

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
        if (module == null) {
            // Not a compat.<module> mixin: nothing to gate, apply normally.
            return true;
        }

        LoadingModList modList = LoadingModList.get();
        if (modList == null) {
            return false;
        }

        for (String modId : MODULE_MOD_IDS.getOrDefault(module, List.of(module))) {
            if (modList.getModFileById(modId) != null) {
                return true;
            }
        }
        return false;
    }

    private static String moduleOf(String mixinClassName) {
        for (String marker : GATED_MARKERS) {
            int start = mixinClassName.indexOf(marker);
            if (start < 0) {
                continue;
            }
            start += marker.length();
            int end = mixinClassName.indexOf('.', start);
            if (end >= 0) {
                return mixinClassName.substring(start, end);
            }
        }
        return null;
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
