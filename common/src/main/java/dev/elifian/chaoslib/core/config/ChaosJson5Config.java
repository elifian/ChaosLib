package dev.elifian.chaoslib.core.config;

import com.google.gson.Gson;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.stream.JsonReader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.StringReader;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Iterator;
import java.util.Map;
import java.util.function.Supplier;
import java.util.regex.Pattern;

public final class ChaosJson5Config<T> {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib");
    private static final Gson GSON = new Gson();
    private static final Pattern IDENTIFIER = Pattern.compile("[A-Za-z_$][A-Za-z0-9_$]*");
    private static final String INDENT = "    ";

    private final Path file;
    private final String header;
    private final Class<T> type;
    private final Supplier<T> defaults;

    public ChaosJson5Config(Path directory, String name, String header, Class<T> type, Supplier<T> defaults) {
        this.file = directory.resolve(name + ".json5");
        this.header = header;
        this.type = type;
        this.defaults = defaults;
    }

    public T load() {
        return read(this.file);
    }

    public void save(T options) {
        StringBuilder text = new StringBuilder("// ").append(this.header).append('\n');
        writeValue(text, GSON.toJsonTree(options), options, 0);
        text.append('\n');
        try {
            Files.createDirectories(this.file.getParent());
            Files.writeString(this.file, text, StandardCharsets.UTF_8);
        } catch (IOException exception) {
            LOGGER.warn("Cannot write {}", this.file, exception);
        }
    }

    private T read(Path source) {
        if (!Files.isRegularFile(source)) {
            return this.defaults.get();
        }
        try (JsonReader reader = new JsonReader(new StringReader(Files.readString(source, StandardCharsets.UTF_8)))) {
            reader.setLenient(true);
            T options = GSON.fromJson(JsonParser.parseReader(reader), this.type);
            return options == null ? this.defaults.get() : options;
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Unreadable {}, using defaults", source, exception);
            return this.defaults.get();
        }
    }

    private static void writeValue(StringBuilder text, JsonElement json, Object source, int depth) {
        if (!json.isJsonObject() || json.getAsJsonObject().size() == 0) {
            text.append(GSON.toJson(json));
            return;
        }
        JsonObject object = json.getAsJsonObject();
        String indent = INDENT.repeat(depth + 1);
        text.append("{\n");
        Iterator<Map.Entry<String, JsonElement>> entries = object.entrySet().iterator();
        while (entries.hasNext()) {
            Map.Entry<String, JsonElement> entry = entries.next();
            String key = entry.getKey();
            Field field = field(source, key);
            ChaosConfigComment comment = field == null ? null : field.getAnnotation(ChaosConfigComment.class);
            if (comment != null) {
                text.append(indent).append("// ").append(comment.value()).append('\n');
            }
            text.append(indent).append(IDENTIFIER.matcher(key).matches() ? key : GSON.toJson(key)).append(": ");
            writeValue(text, entry.getValue(), child(source, field, key), depth + 1);
            text.append(entries.hasNext() ? ",\n" : "\n");
        }
        text.append(INDENT.repeat(depth)).append('}');
    }

    private static Field field(Object source, String key) {
        if (source == null || source instanceof Map<?, ?>) {
            return null;
        }
        try {
            return source.getClass().getField(key);
        } catch (NoSuchFieldException exception) {
            return null;
        }
    }

    private static Object child(Object source, Field field, String key) {
        if (source instanceof Map<?, ?> map) {
            return map.get(key);
        }
        try {
            return field == null ? null : field.get(source);
        } catch (IllegalAccessException exception) {
            return null;
        }
    }
}
