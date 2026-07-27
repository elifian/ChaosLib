package dev.elifian.chaoslib.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import dev.elifian.chaoslib.ChaosLib;
import dev.elifian.chaoslib.platform.Services;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ChaosLibCommonConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path CONFIG_PATH = Services.PLATFORM.configDirectory()
            .resolve("chaoslib")
            .resolve("chaoslib-common.json");
    private static ChaosLibCommonOptions options = new ChaosLibCommonOptions();
    private static boolean loaded;

    private ChaosLibCommonConfig() {
    }

    public static synchronized void load() {
        if (loaded) {
            return;
        }
        loaded = true;
        if (Files.exists(CONFIG_PATH)) {
            try (Reader reader = Files.newBufferedReader(CONFIG_PATH)) {
                ChaosLibCommonOptions loadedOptions = GSON.fromJson(reader, ChaosLibCommonOptions.class);
                options = loadedOptions == null ? new ChaosLibCommonOptions() : loadedOptions;
            } catch (IOException exception) {
                ChaosLib.LOGGER.warn("Failed to load ChaosLib common config, using defaults", exception);
                options = new ChaosLibCommonOptions();
            }
        }
        save();
    }

    public static boolean examplesEnabled() {
        load();
        return options.enableExamples;
    }

    private static void save() {
        try {
            Files.createDirectories(CONFIG_PATH.getParent());
            try (Writer writer = Files.newBufferedWriter(CONFIG_PATH)) {
                GSON.toJson(options, writer);
            }
        } catch (IOException exception) {
            ChaosLib.LOGGER.warn("Failed to save ChaosLib common config", exception);
        }
    }
}
