package dev.elifian.chaoslib.common.util;

import net.minecraft.resources.ResourceLocation;
import org.jetbrains.annotations.Nullable;

public final class IdentifierUtil {
    private IdentifierUtil() {
    }

    public static ResourceLocation id(String namespace, String path) {
//#if MC >= 1.21.1
        return ResourceLocation.fromNamespaceAndPath(namespace, path);
//#else
        //$$ return new ResourceLocation(namespace, path);
//#endif
    }

    public static ResourceLocation parse(String raw) {
//#if MC >= 1.21.1
        return ResourceLocation.parse(raw);
//#else
        //$$ return new ResourceLocation(raw);
//#endif
    }

    public static @Nullable ResourceLocation deriveEmissiveTexture(@Nullable ResourceLocation baseTextureId) {
        if (baseTextureId == null) {
            return null;
        }

        String path = baseTextureId.getPath();
        int extensionIndex = path.lastIndexOf('.');
        String emissivePath = extensionIndex >= 0
                ? path.substring(0, extensionIndex) + "_e" + path.substring(extensionIndex)
                : path + "_e";
//#if MC >= 1.21.1
        return ResourceLocation.fromNamespaceAndPath(baseTextureId.getNamespace(), emissivePath);
//#else
        //$$ return new ResourceLocation(baseTextureId.getNamespace(), emissivePath);
//#endif
    }
}
