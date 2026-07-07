package dev.elifian.chaoslib.util;

import net.minecraft.util.Identifier;
import org.jetbrains.annotations.Nullable;

public final class IdentifierUtil {
    private IdentifierUtil() {
    }

    public static Identifier id(String namespace, String path) {
        return new Identifier(namespace, path);
    }

    public static @Nullable Identifier deriveEmissiveTexture(@Nullable Identifier baseTextureId) {
        if (baseTextureId == null) {
            return null;
        }

        String path = baseTextureId.getPath();
        int extensionIndex = path.lastIndexOf('.');
        String emissivePath = extensionIndex >= 0
                ? path.substring(0, extensionIndex) + "_e" + path.substring(extensionIndex)
                : path + "_e";
        return new Identifier(baseTextureId.getNamespace(), emissivePath);
    }
}
