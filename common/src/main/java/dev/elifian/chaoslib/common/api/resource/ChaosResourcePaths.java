package dev.elifian.chaoslib.common.api.resource;

import dev.elifian.chaoslib.common.api.ChaosApi;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Folders whose models and animations load on resource reload instead of on first use. Client side; register during
 * mod initialisation.
 */
@ChaosApi.Since("2.2.0")
public final class ChaosResourcePaths {
    private static final List<Folder> MODEL_FOLDERS = new CopyOnWriteArrayList<>(List.of(new Folder("geo",
            ".geo.json")));
    private static final List<Folder> ANIMATION_FOLDERS =
            new CopyOnWriteArrayList<>(List.of(new Folder("animations", ".animation.json")));

    private ChaosResourcePaths() {
    }

    /** A folder inside every namespace and the file suffix selected in it. */
    public record Folder(String path, String suffix) {
        public Folder {
            Objects.requireNonNull(path, "path");
            Objects.requireNonNull(suffix, "suffix");
        }
    }

    /** For example "models/geo" with ".json". */
    public static void addModelFolder(String path, String suffix) {
        MODEL_FOLDERS.add(new Folder(path, suffix));
    }

    /** Adds a folder of Bedrock animation files to preload. */
    public static void addAnimationFolder(String path, String suffix) {
        ANIMATION_FOLDERS.add(new Folder(path, suffix));
    }

    public static List<Folder> modelFolders() {
        return MODEL_FOLDERS;
    }

    public static List<Folder> animationFolders() {
        return ANIMATION_FOLDERS;
    }
}
