package dev.elifian.chaoslib.common.client;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChaosLangTest {
    @ParameterizedTest
    @ValueSource(strings = {"chaoslib", "chaoslib_core"})
    void russianCoversEveryEnglishKey(String namespace) throws Exception {
        assertEquals(keys(namespace, "en_us"), keys(namespace, "ru_ru"));
    }

    private static Set<String> keys(String namespace, String locale) throws Exception {
        try (InputStream stream = ChaosLangTest.class.getResourceAsStream("/assets/" + namespace + "/lang/" + locale + ".json")) {
            JsonObject lang = JsonParser.parseReader(new InputStreamReader(stream, StandardCharsets.UTF_8)).getAsJsonObject();
            return lang.keySet();
        }
    }
}
