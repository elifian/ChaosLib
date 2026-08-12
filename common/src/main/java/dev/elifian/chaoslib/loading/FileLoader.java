package dev.elifian.chaoslib.loading;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.loading.json.raw.Model;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.InputStream;
import java.io.Reader;
import java.nio.charset.StandardCharsets;

public final class FileLoader {
    private FileLoader() {
    }

    public static Model loadModelFile(ResourceLocation id, ResourceManager resourceManager) {
        try (InputStream stream = openResource(id, resourceManager);
             InputStreamReader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            return loadModelFile(reader);
        } catch (Exception exception) {
            throw new IllegalStateException("Failed to read Chaos geo model " + id, exception);
        }
    }

    /**
     * Opens a resource, falling back to the mod classpath when the manager cannot serve it, which is how
     * a dedicated server reads assets. Resource pack overrides therefore apply on the client only.
     */
    public static InputStream openResource(ResourceLocation id, ResourceManager resourceManager) {
        try {
            Resource resource = resourceManager.getResource(id).orElse(null);
            if (resource != null) {
                return resource.open();
            }
        } catch (IOException | RuntimeException exception) {
            ChaosLib.LOGGER.warn("Resource manager failed to open {}, falling back to the mod classpath", id, exception);
        }
        String path = "assets/" + id.getNamespace() + "/" + id.getPath();
        ClassLoader contextLoader = Thread.currentThread().getContextClassLoader();
        InputStream stream = contextLoader == null ? null : contextLoader.getResourceAsStream(path);
        if (stream == null) {
            stream = FileLoader.class.getClassLoader().getResourceAsStream(path);
        }
        if (stream == null) {
            throw new IllegalStateException("Resource not found in manager or mod classpath: " + id);
        }
        return stream;
    }

    public static Model loadModelFile(Reader reader) {
        return Model.fromJson(loadFile(reader));
    }

    public static JsonObject loadFile(Reader reader) {
        return JsonParser.parseReader(reader).getAsJsonObject();
    }
}
