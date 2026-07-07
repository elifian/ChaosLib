package dev.elifian.chaoslib.compat.embeddium;

import dev.elifian.chaoslib.api.animatable.GeoBlockEntity;
import dev.elifian.chaoslib.api.model.GeoModel;
import net.minecraft.block.Block;
import net.minecraft.block.Blocks;
import net.minecraft.block.entity.BlockEntity;
import net.minecraft.text.MutableText;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.lang.reflect.ParameterizedType;
import java.lang.reflect.Type;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;

@OnlyIn(Dist.CLIENT)
public final class ChaosEmbeddiumBlockEntityOptionRegistry {
    private static final AtomicBoolean DISCOVERED = new AtomicBoolean(false);
    private static final Map<String, Entry> ENTRIES = new LinkedHashMap<>();

    private ChaosEmbeddiumBlockEntityOptionRegistry() {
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

        ModList.get().getAllScanData().stream()
                .flatMap(scanData -> scanData.getClasses().stream())
                .filter(classData -> classData.parent() != null)
                .filter(classData -> GeoModel.class.getName().equals(classData.parent().getClassName()))
                .map(classData -> classData.clazz().getClassName())
                .distinct()
                .sorted(Comparator.naturalOrder())
                .forEach(ChaosEmbeddiumBlockEntityOptionRegistry::registerModel);
    }

    @SuppressWarnings("unchecked")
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

            GeoModel<? extends GeoBlockEntity> model = (GeoModel<? extends GeoBlockEntity>) instantiateModel(rawClass);
            if (model == null) {
                return;
            }

            Identifier staticModelId = safeResolve(model::getStaticModelId);
            Block block = resolveRegisteredBlock(staticModelId);
            if (block == null) {
                return;
            }

            String key = blockEntityClass.getName();
            ENTRIES.putIfAbsent(key, new Entry(
                    key,
                    blockEntityClass,
                    Text.translatable(block.getTranslationKey()),
                    resolveOptionPath(staticModelId, blockEntityClass),
                    model.getFrozenBlockEntityRenderRadius(),
                    64.0d
            ));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Failed to discover ChaosLib block entity model " + className, exception);
        }
    }

    private static GeoModel<?> instantiateModel(Class<?> rawClass) throws ReflectiveOperationException {
        Field instanceField = findInstanceField(rawClass);
        if (instanceField != null) {
            instanceField.setAccessible(true);
            return (GeoModel<?>) instanceField.get(null);
        }

        Constructor<?> constructor = rawClass.getDeclaredConstructor();
        constructor.setAccessible(true);
        return (GeoModel<?>) constructor.newInstance();
    }

    private static Field findInstanceField(Class<?> rawClass) {
        try {
            Field field = rawClass.getDeclaredField("INSTANCE");
            if (!GeoModel.class.isAssignableFrom(field.getType())) {
                return null;
            }
            return field;
        } catch (NoSuchFieldException ignored) {
            return null;
        }
    }

    @SuppressWarnings("unchecked")
    private static Class<? extends BlockEntity> resolveBlockEntityClass(Class<?> rawClass) {
        Type generic = rawClass.getGenericSuperclass();
        if (!(generic instanceof ParameterizedType parameterizedType)) {
            return null;
        }

        Type[] typeArguments = parameterizedType.getActualTypeArguments();
        if (typeArguments.length != 1 || !(typeArguments[0] instanceof Class<?> typeClass)) {
            return null;
        }

        if (!BlockEntity.class.isAssignableFrom(typeClass)) {
            return null;
        }

        return (Class<? extends BlockEntity>) typeClass;
    }

    /**
     * Returns the genuinely registered block this model's static id maps to, or {@code null} when there is
     * none. Note {@link ForgeRegistries#BLOCKS}{@code .getValue} returns AIR (not null) for unregistered
     * ids, so the {@code containsKey}/AIR guard is required to avoid false "Air" matches.
     */
    private static Block resolveRegisteredBlock(Identifier staticModelId) {
        Identifier blockId = resolveBlockId(staticModelId);
        if (blockId == null || !ForgeRegistries.BLOCKS.containsKey(blockId)) {
            return null;
        }

        Block block = ForgeRegistries.BLOCKS.getValue(blockId);
        return block == Blocks.AIR ? null : block;
    }

    private static String resolveOptionPath(Identifier staticModelId, Class<? extends BlockEntity> blockEntityClass) {
        Identifier blockId = resolveBlockId(staticModelId);
        if (blockId != null) {
            return sanitizePath(blockId.getNamespace() + "_" + blockId.getPath());
        }

        return sanitizePath(blockEntityClass.getSimpleName());
    }

    private static Identifier resolveBlockId(Identifier staticModelId) {
        if (staticModelId == null) {
            return null;
        }

        String path = staticModelId.getPath();
        if (!path.startsWith("block/")) {
            return null;
        }

        return Identifier.of(staticModelId.getNamespace(), path.substring("block/".length()));
    }

    private static String sanitizePath(String value) {
        String normalized = value.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9/._-]+", "_");
        return normalized.isBlank() ? "unknown" : normalized;
    }

    private static Identifier safeResolve(Supplier<Identifier> supplier) {
        try {
            return supplier.get();
        } catch (RuntimeException ignored) {
            return null;
        }
    }

    public record Entry(
            String key,
            Class<? extends BlockEntity> blockEntityClass,
            MutableText displayName,
            String optionPath,
            double defaultFreezeRadius,
            double defaultModelDataRadius
    ) {
    }
}
