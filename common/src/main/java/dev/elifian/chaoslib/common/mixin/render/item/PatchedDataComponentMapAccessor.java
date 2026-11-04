//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.mixin.render.item;

import it.unimi.dsi.fastutil.objects.Reference2ObjectMap;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.PatchedDataComponentMap;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

import java.util.Optional;

@Mixin(PatchedDataComponentMap.class)
public interface PatchedDataComponentMapAccessor {
    @Accessor("patch")
    Reference2ObjectMap<DataComponentType<?>, Optional<?>> chaoslib$patch();
}
