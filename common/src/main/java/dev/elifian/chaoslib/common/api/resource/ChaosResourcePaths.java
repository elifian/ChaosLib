package dev.elifian.chaoslib.common.api.resource;

import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Resource-pack folders scanned when models and animations are preloaded on resource reload. Models and
 * animations referenced by full {@code ResourceLocation} load from any path regardless; registering a folder
 * only moves their loading from first use to reload time. Client side; register during mod initialisation.
 */
public final class ChaosResourcePaths {
    private static final List<Folder> MODEL_FOLDERS = new CopyOnWriteArrayList<>(List.of(new Folder("geo", ".geo.json")));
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

    /** Adds a folder of Bedrock geometry files to preload, e.g. {@code ("models/geo", ".json")}. */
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
