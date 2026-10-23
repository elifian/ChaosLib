//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.blockdata;

import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

public interface SerializedBlockDataHolder {
    @Nullable
    CompoundTag chaoslib$serializedBlockData();

    void chaoslib$setSerializedBlockData(@Nullable CompoundTag tag);
}
