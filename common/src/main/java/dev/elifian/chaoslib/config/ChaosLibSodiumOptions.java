package dev.elifian.chaoslib.config;

import dev.elifian.chaoslib.platform.ClientOnly;

import java.util.LinkedHashMap;
import java.util.Map;

@ClientOnly
public final class ChaosLibSodiumOptions {
    public boolean showDebugOverlay;
    public boolean showBlockZones = true;
    public Map<String, ChaosLibObjectOverride> objectOverrides = new LinkedHashMap<>();

    public ChaosLibObjectOverride getOrCreateObjectOverride(String key) {
        return this.objectOverrides.computeIfAbsent(key, ignored -> new ChaosLibObjectOverride());
    }

    public ChaosLibSodiumOptions copy() {
        ChaosLibSodiumOptions copy = new ChaosLibSodiumOptions();
        copy.showDebugOverlay = this.showDebugOverlay;
        copy.showBlockZones = this.showBlockZones;
        copy.objectOverrides = new LinkedHashMap<>();
        this.objectOverrides.forEach((key, value) -> copy.objectOverrides.put(key, value.copy()));
        return copy;
    }
}
