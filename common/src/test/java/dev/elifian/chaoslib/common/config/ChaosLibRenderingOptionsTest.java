package dev.elifian.chaoslib.common.config;

import dev.elifian.chaoslib.core.config.ChaosJson5Config;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChaosLibRenderingOptionsTest {
    @TempDir
    Path directory;

    private ChaosJson5Config<ChaosLibClientOptions> file() {
        return new ChaosJson5Config<>(this.directory, "chaoslib-client", "test", ChaosLibClientOptions.class, ChaosLibClientOptions::new);
    }

    @Test
    void disabledTypesSurviveSaveAndLoadIncludingAbsentMods() {
        ChaosLibClientOptions options = new ChaosLibClientOptions();
        options.rendering.disabledBlockEntityVisuals.addAll(List.of("minecraft:bell", "absentmod:crate"));
        this.file().save(options);

        assertEquals(List.of("minecraft:bell", "absentmod:crate"), this.file().load().rendering.disabledBlockEntityVisuals);
    }

    @Test
    void fileWithoutTheListLoadsEveryTypeEnabled() throws Exception {
        Files.writeString(this.directory.resolve("chaoslib-client.json5"), "{ rendering: { blockEntityVisuals: true } }");

        assertTrue(this.file().load().rendering.disabledBlockEntityVisuals.isEmpty());
    }

    @Test
    void copyDoesNotShareTheList() {
        ChaosLibRenderingOptions original = new ChaosLibRenderingOptions();
        ChaosLibRenderingOptions copy = original.copy();
        copy.disabledBlockEntityVisuals.add("minecraft:bell");

        assertTrue(original.disabledBlockEntityVisuals.isEmpty());
    }
}
