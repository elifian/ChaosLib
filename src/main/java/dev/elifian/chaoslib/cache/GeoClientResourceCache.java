package dev.elifian.chaoslib.cache;

import net.minecraft.client.MinecraftClient;
import net.minecraft.util.Identifier;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class GeoClientResourceCache {
    private final Map<Identifier, Boolean> existence = new ConcurrentHashMap<>();

    public boolean hasClientResource(Identifier resourceId) {
        return this.existence.computeIfAbsent(resourceId, id ->
                MinecraftClient.getInstance().getResourceManager().getResource(id).isPresent()
        );
    }

    public void clear() {
        this.existence.clear();
    }
}
