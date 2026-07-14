package dev.elifian.chaoslib.platform.fabric;

import dev.elifian.chaoslib.platform.services.ModelDiscoveryHelper;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.metadata.CustomValue;

import java.util.ArrayList;
import java.util.List;

/**
 * Fabric exposes no scan data, so mods declare their GeoModel classes themselves:
 *
 * <pre>{@code
 * "custom": { "chaoslib:geo_models": ["com.example.MyBlockModel"] }
 * }</pre>
 */
public final class FabricModelDiscoveryHelper implements ModelDiscoveryHelper {
    private static final String CUSTOM_KEY = "chaoslib:geo_models";

    @Override
    public List<String> findGeoModelClassNames() {
        List<String> classNames = new ArrayList<>();
        FabricLoader.getInstance().getAllMods().forEach(mod -> {
            CustomValue declared = mod.getMetadata().getCustomValue(CUSTOM_KEY);
            if (declared == null || declared.getType() != CustomValue.CvType.ARRAY) {
                return;
            }

            for (CustomValue entry : declared.getAsArray()) {
                if (entry.getType() == CustomValue.CvType.STRING) {
                    classNames.add(entry.getAsString());
                }
            }
        });

        classNames.sort(String::compareTo);
        return classNames;
    }
}
