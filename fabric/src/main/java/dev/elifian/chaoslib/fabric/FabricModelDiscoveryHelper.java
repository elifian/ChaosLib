package dev.elifian.chaoslib.fabric;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.platform.services.ModelDiscoveryHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.fabricmc.loader.api.metadata.ModDependency;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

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
