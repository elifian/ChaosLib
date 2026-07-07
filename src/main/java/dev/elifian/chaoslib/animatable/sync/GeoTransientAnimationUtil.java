package dev.elifian.chaoslib.animatable.sync;

import net.minecraft.nbt.NbtCompound;
import net.minecraft.nbt.NbtElement;
import net.minecraft.util.math.MathHelper;

public final class GeoTransientAnimationUtil {
    private GeoTransientAnimationUtil() {
    }

    public static void applyClientProgress(float[] progress, float[] velocity, float[] incoming, float maxProgress) {
        int max = Math.min(progress.length, incoming.length);
        for (int i = 0; i < max; i++) {
            float next = MathHelper.clamp(incoming[i], 0.0f, maxProgress);
            progress[i] = next;
            velocity[i] = 0.0f;
        }
        for (int i = max; i < progress.length; i++) {
            velocity[i] = 0.0f;
        }
    }

    public static void writeFloatBitsArray(NbtCompound nbt, String key, float[] source) {
        int[] packed = new int[source.length];
        for (int i = 0; i < source.length; i++) {
            packed[i] = Float.floatToRawIntBits(source[i]);
        }
        nbt.putIntArray(key, packed);
    }

    public static void readFloatBitsArray(NbtCompound nbt, String key, float[] target) {
        if (!nbt.contains(key, NbtElement.INT_ARRAY_TYPE)) {
            return;
        }

        int[] packed = nbt.getIntArray(key);
        int max = Math.min(packed.length, target.length);
        for (int i = 0; i < max; i++) {
            target[i] = Float.intBitsToFloat(packed[i]);
        }
        for (int i = max; i < target.length; i++) {
            target[i] = 0.0f;
        }
    }
}
