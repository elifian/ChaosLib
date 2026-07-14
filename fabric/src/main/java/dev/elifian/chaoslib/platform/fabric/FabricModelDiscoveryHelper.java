package dev.elifian.chaoslib.platform.fabric;

import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.platform.services.ModelDiscoveryHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModDependency;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Fabric keeps no scan data, so it points at the mods that depend on ChaosLib and lets the shared
 * scanner read their classes. In a dev run those classes sit in a sibling output directory rather
 * than under the mod's own root, so the classpath directories are offered as well.
 */
public final class FabricModelDiscoveryHelper implements ModelDiscoveryHelper {
    @Override
    public List<String> knownGeoModelClassNames() {
        return List.of();
    }

    @Override
    public List<Path> classScanRoots() {
        List<Path> roots = new ArrayList<>();
        for (ModContainer mod : FabricLoader.getInstance().getAllMods()) {
            if (dependsOnChaosLib(mod)) {
                roots.addAll(mod.getRootPaths());
            }
        }

        if (FabricLoader.getInstance().isDevelopmentEnvironment()) {
            for (String entry : System.getProperty("java.class.path", "").split(File.pathSeparator)) {
                Path path = Path.of(entry);
                if (Files.isDirectory(path)) {
                    roots.add(path);
                }
            }
        }

        return roots;
    }

    private static boolean dependsOnChaosLib(ModContainer mod) {
        if (ChaosLib.MOD_ID.equals(mod.getMetadata().getId())) {
            return true;
        }

        for (ModDependency dependency : mod.getMetadata().getDependencies()) {
            if (ChaosLib.MOD_ID.equals(dependency.getModId())) {
                return true;
            }
        }

        return false;
    }
}
