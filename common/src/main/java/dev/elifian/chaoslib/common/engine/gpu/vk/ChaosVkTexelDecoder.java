//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import org.lwjgl.vulkan.VK10;

import java.nio.ByteBuffer;
import java.nio.FloatBuffer;

final class ChaosVkTexelDecoder {
    private ChaosVkTexelDecoder() {
    }

    private enum Component {
        UNORM8(1),
        SNORM8(1),
        UINT8(1),
        SINT8(1),
        UNORM16(2),
        UINT16(2),
        SFLOAT16(2),
        UINT32(4),
        SINT32(4),
        SFLOAT32(4);

        private final int bytes;

        Component(int bytes) {
            this.bytes = bytes;
        }

        private float read(ByteBuffer texels, int offset) {
            return switch (this) {
                case UNORM8 -> Byte.toUnsignedInt(texels.get(offset)) / 255.0f;
                case SNORM8 -> Math.max(texels.get(offset) / 127.0f, -1.0f);
                case UINT8 -> Byte.toUnsignedInt(texels.get(offset));
                case SINT8 -> texels.get(offset);
                case UNORM16 -> Short.toUnsignedInt(texels.getShort(offset)) / 65535.0f;
                case UINT16 -> Short.toUnsignedInt(texels.getShort(offset));
                case SFLOAT16 -> Float.float16ToFloat(texels.getShort(offset));
                case UINT32 -> Integer.toUnsignedLong(texels.getInt(offset));
                case SINT32 -> texels.getInt(offset);
                case SFLOAT32 -> texels.getFloat(offset);
            };
        }
    }

    static void decode(int vkFormat, ByteBuffer texels, int offset, FloatBuffer destination, int index) {
        destination.put(index, 0.0f).put(index + 1, 0.0f).put(index + 2, 0.0f).put(index + 3, 1.0f);
        switch (vkFormat) {
            case VK10.VK_FORMAT_R8_UNORM -> channels(Component.UNORM8, 1, texels, offset, destination, index);
            case VK10.VK_FORMAT_R8_UINT -> channels(Component.UINT8, 1, texels, offset, destination, index);
            case VK10.VK_FORMAT_R8_SINT -> channels(Component.SINT8, 1, texels, offset, destination, index);
            case VK10.VK_FORMAT_R16_UNORM -> channels(Component.UNORM16, 1, texels, offset, destination, index);
            case VK10.VK_FORMAT_R16_UINT -> channels(Component.UINT16, 1, texels, offset, destination, index);
            case VK10.VK_FORMAT_R16_SFLOAT -> channels(Component.SFLOAT16, 1, texels, offset, destination, index);
            case VK10.VK_FORMAT_R32_SFLOAT, VK10.VK_FORMAT_D32_SFLOAT -> channels(Component.SFLOAT32, 1, texels, offset, destination, index);
            case VK10.VK_FORMAT_R32_UINT -> channels(Component.UINT32, 1, texels, offset, destination, index);
            case VK10.VK_FORMAT_R32_SINT -> channels(Component.SINT32, 1, texels, offset, destination, index);
            case VK10.VK_FORMAT_X8_D24_UNORM_PACK32 -> destination.put(index, (texels.getInt(offset) & 0xFFFFFF) / 16777215.0f);
            case VK10.VK_FORMAT_R8G8_UNORM -> channels(Component.UNORM8, 2, texels, offset, destination, index);
            case VK10.VK_FORMAT_R16G16_UNORM -> channels(Component.UNORM16, 2, texels, offset, destination, index);
            case VK10.VK_FORMAT_R16G16_SFLOAT -> channels(Component.SFLOAT16, 2, texels, offset, destination, index);
            case VK10.VK_FORMAT_R32G32_SFLOAT -> channels(Component.SFLOAT32, 2, texels, offset, destination, index);
            case VK10.VK_FORMAT_R8G8B8A8_UNORM, VK10.VK_FORMAT_R8G8B8A8_SRGB -> channels(Component.UNORM8, 4, texels, offset, destination, index);
            case VK10.VK_FORMAT_B8G8R8A8_UNORM, VK10.VK_FORMAT_B8G8R8A8_SRGB -> {
                channels(Component.UNORM8, 4, texels, offset, destination, index);
                float blue = destination.get(index);
                destination.put(index, destination.get(index + 2)).put(index + 2, blue);
            }
            case VK10.VK_FORMAT_R8G8B8A8_SNORM -> channels(Component.SNORM8, 4, texels, offset, destination, index);
            case VK10.VK_FORMAT_R8G8B8A8_UINT -> channels(Component.UINT8, 4, texels, offset, destination, index);
            case VK10.VK_FORMAT_R16G16B16A16_UNORM -> channels(Component.UNORM16, 4, texels, offset, destination, index);
            case VK10.VK_FORMAT_R16G16B16A16_SFLOAT -> channels(Component.SFLOAT16, 4, texels, offset, destination, index);
            case VK10.VK_FORMAT_R16G16B16A16_UINT -> channels(Component.UINT16, 4, texels, offset, destination, index);
            case VK10.VK_FORMAT_R32G32B32A32_SFLOAT -> channels(Component.SFLOAT32, 4, texels, offset, destination, index);
            case VK10.VK_FORMAT_R32G32B32A32_UINT -> channels(Component.UINT32, 4, texels, offset, destination, index);
            case VK10.VK_FORMAT_R32G32B32A32_SINT -> channels(Component.SINT32, 4, texels, offset, destination, index);
            case VK10.VK_FORMAT_B10G11R11_UFLOAT_PACK32 -> {
                int packed = texels.getInt(offset);
                destination.put(index, unsignedFloat(packed & 0x7FF, 6))
                        .put(index + 1, unsignedFloat(packed >>> 11 & 0x7FF, 6))
                        .put(index + 2, unsignedFloat(packed >>> 22 & 0x3FF, 5));
            }
            case VK10.VK_FORMAT_A2B10G10R10_UNORM_PACK32 -> {
                int packed = texels.getInt(offset);
                destination.put(index, (packed & 0x3FF) / 1023.0f)
                        .put(index + 1, (packed >>> 10 & 0x3FF) / 1023.0f)
                        .put(index + 2, (packed >>> 20 & 0x3FF) / 1023.0f)
                        .put(index + 3, (packed >>> 30) / 3.0f);
            }
            default -> throw new IllegalArgumentException("Cannot read back Vulkan format " + vkFormat);
        }
    }

    private static void channels(Component component, int count, ByteBuffer texels, int offset, FloatBuffer destination, int index) {
        for (int channel = 0; channel < count; channel++) destination.put(index + channel, component.read(texels, offset + channel * component.bytes));
    }

    private static float unsignedFloat(int bits, int mantissaBits) {
        int exponent = bits >>> mantissaBits;
        int mantissa = bits & (1 << mantissaBits) - 1;
        if (exponent == 0) return (float) (mantissa / (double) (1 << mantissaBits) * Math.pow(2.0, -14.0));
        if (exponent == 31) return mantissa == 0 ? Float.POSITIVE_INFINITY : Float.NaN;
        return (float) ((1.0 + mantissa / (double) (1 << mantissaBits)) * Math.pow(2.0, exponent - 15));
    }
}
