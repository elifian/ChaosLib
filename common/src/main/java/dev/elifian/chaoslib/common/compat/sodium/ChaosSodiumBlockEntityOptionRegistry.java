package dev.elifian.chaoslib.common.compat.sodium;

import dev.elifian.chaoslib.common.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.common.api.model.GeoModel;
import dev.elifian.chaoslib.common.loading.GeoModelScanner;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.block.entity.BlockEntity;

import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;

@ClientOnly
public final class ChaosSodiumBlockEntityOptionRegistry {
    private static final AtomicBoolean DISCOVERED = new AtomicBoolean();
    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();

    private ChaosSodiumBlockEntityOptionRegistry() {
    }

    public static List<Entry> entries() {
        ensureDiscovered();
        return List.copyOf(ENTRIES.values());
    }

    public static Entry get(String blockEntityClassName) {
        ensureDiscovered();
        return ENTRIES.get(blockEntityClassName);
    }

    private static void ensureDiscovered() {
        if (!DISCOVERED.compareAndSet(false, true)) {
            return;
        }
        GeoModelScanner.findGeoModelClassNames().forEach(ChaosSodiumBlockEntityOptionRegistry::registerModel);
    }

    private static void registerModel(String className) {
        try {
            Class<?> rawClass = Class.forName(className);
            if (!GeoModel.class.isAssignableFrom(rawClass) || Modifier.isAbstract(rawClass.getModifiers())) {
                return;
            }

            Class<? extends BlockEntity> blockEntityClass = resolveBlockEntityClass(rawClass);
            if (blockEntityClass == null || !GeoBlockEntity.class.isAssignableFrom(blockEntityClass)) {
                return;
            }

            String key = blockEntityClass.getName();
            ENTRIES.putIfAbsent(key, new Entry(
                    key,
                    blockEntityClass,
                    Component.literal(blockEntityClass.getSimpleName()),
                    sanitizePath(blockEntityClass.getName())
            ));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Failed to discover ChaosLib block entity model " + className, exception);
        }
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends BlockEntity> resolveBlockEntityClass(Class<?> rawClass) {
        Type generic = rawClass.getGenericSuperclass();
        if (!(generic instanceof ParameterizedType parameterizedType)) {
            return null;
        }

        Type[] typeArguments = parameterizedType.getActualTypeArguments();
        if (typeArguments.length != 1 || !(typeArguments[0] instanceof Class<?> typeClass)
                || !BlockEntity.class.isAssignableFrom(typeClass)) {
            return null;
        }
        return (Class<? extends BlockEntity>) typeClass;
    }

    private static String sanitizePath(String value) {
        String normalized = value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]+", "_");
        return normalized.isBlank() ? "unknown" : normalized;
    }

    public record Entry(
            String key,
            Class<? extends BlockEntity> blockEntityClass,
            MutableComponent displayName,
            String optionPath
    ) {
    }
}
