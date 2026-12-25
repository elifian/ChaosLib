package dev.elifian.chaoslib.common.engine.binding;

import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import org.jetbrains.annotations.Nullable;

/** Entity type providers: the type's registration, else its first tag. The instance check stays with each caller. */
public final class ChaosEntityBindings<P> {
    private final ChaosBindings<EntityType<?>, P> bindings = new ChaosBindings<>();

    public void put(EntityType<?> type, P provider) {
        this.bindings.put(type, provider);
    }

    public void put(TagKey<EntityType<?>> tag, P provider) {
        this.bindings.put(tag, provider);
    }

    public boolean isEmpty() {
        return this.bindings.isEmpty();
    }

    public @Nullable P find(EntityType<?> type) {
        return this.bindings.isEmpty() ? null : this.bindings.find(type, ChaosEntityBindings::hasTag);
    }

//#if MC >= 26.3
    //$$ private static boolean hasTag(EntityType<?> type, TagKey<EntityType<?>> tag) {
        //$$ return type.builtInRegistryHolder().is(tag);
    //$$ }
//#else
    private static boolean hasTag(EntityType<?> type, TagKey<EntityType<?>> tag) {
        return type.is(tag);
    }
//#endif
}
