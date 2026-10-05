package dev.elifian.chaoslib.neoforge;

import dev.elifian.chaoslib.common.api.model.GeoModel;
import dev.elifian.chaoslib.common.platform.services.ModelDiscoveryHelper;
import net.neoforged.fml.ModList;
import net.neoforged.neoforgespi.language.ModFileScanData;

import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

public final class NeoForgeModelDiscoveryHelper implements ModelDiscoveryHelper {
    @Override
    public List<String> knownGeoModelClassNames() {
        Set<String> classNames = new TreeSet<>();
        for (ModFileScanData scanData : ModList.get().getAllScanData()) {
            for (ModFileScanData.ClassData classData : scanData.getClasses()) {
                if (classData.parent() != null
                        && GeoModel.class.getName().equals(classData.parent().getClassName())) {
                    classNames.add(classData.clazz().getClassName());
                }
            }
        }
        return List.copyOf(classNames);
    }

    @Override
    public List<Path> classScanRoots() {
        return List.of();
    }
}
