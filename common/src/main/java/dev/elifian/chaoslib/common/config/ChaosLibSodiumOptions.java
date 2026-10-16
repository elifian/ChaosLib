package dev.elifian.chaoslib.common.config;

import dev.elifian.chaoslib.common.platform.ClientOnly;

import dev.elifian.chaoslib.core.config.ChaosConfigComment;
import java.util.LinkedHashMap;
import java.util.Map;

@ClientOnly
public final class ChaosLibSodiumOptions {
    @ChaosConfigComment("Show resolved animation and GPU state of the ChaosLib object under the crosshair.")
    public boolean showDebugOverlay;
    @ChaosConfigComment("With hitboxes shown (F3+B), outline interaction zones of ChaosLib blocks.")
    public boolean showBlockZones = true;
    @ChaosConfigComment("Per-object settings keyed by object class name.")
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
