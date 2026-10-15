package dev.elifian.chaoslib.common.engine.gpu.gl;

import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuTextureFormat;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL14;
import org.lwjgl.opengl.GL30;
import org.lwjgl.opengl.GL31;

final class ChaosGlTextureFormats {
    private ChaosGlTextureFormats() {
    }

    static int internal(ChaosGpuTextureFormat format) {
        return switch (format) {
            case R8 -> GL30.GL_R8;
            case R8UI -> GL30.GL_R8UI;
            case R8I -> GL30.GL_R8I;
            case R16 -> GL30.GL_R16;
            case R16UI -> GL30.GL_R16UI;
            case R16F -> GL30.GL_R16F;
            case R32F -> GL30.GL_R32F;
            case R32UI -> GL30.GL_R32UI;
            case R32I -> GL30.GL_R32I;
            case RG8 -> GL30.GL_RG8;
            case RG16 -> GL30.GL_RG16;
            case RG16F -> GL30.GL_RG16F;
            case RG32F -> GL30.GL_RG32F;
            case RGB8 -> GL11.GL_RGB8;
            case RGB16 -> GL11.GL_RGB16;
            case RGB16F -> GL30.GL_RGB16F;
            case RGB32F -> GL30.GL_RGB32F;
            case R11F_G11F_B10F -> GL30.GL_R11F_G11F_B10F;
            case RGB10_A2 -> GL11.GL_RGB10_A2;
            case RGBA8 -> GL11.GL_RGBA8;
            case RGBA8_SNORM -> GL31.GL_RGBA8_SNORM;
            case RGBA8UI -> GL30.GL_RGBA8UI;
            case RGBA16 -> GL11.GL_RGBA16;
            case RGBA16F -> GL30.GL_RGBA16F;
            case RGBA16UI -> GL30.GL_RGBA16UI;
            case RGBA32F -> GL30.GL_RGBA32F;
            case RGBA32UI -> GL30.GL_RGBA32UI;
            case RGBA32I -> GL30.GL_RGBA32I;
            case DEPTH24 -> GL14.GL_DEPTH_COMPONENT24;
            case DEPTH32F -> GL30.GL_DEPTH_COMPONENT32F;
            case DEPTH24_STENCIL8 -> GL30.GL_DEPTH24_STENCIL8;
        };
    }

    static int pixelFormat(ChaosGpuTextureFormat format) {
        if (format == ChaosGpuTextureFormat.DEPTH24_STENCIL8) {
            return GL30.GL_DEPTH_STENCIL;
        }
        if (format.isDepth()) {
            return GL11.GL_DEPTH_COMPONENT;
        }
        boolean integer = format.isInteger();
        return switch (format.channels()) {
            case 1 -> integer ? GL30.GL_RED_INTEGER : GL11.GL_RED;
            case 2 -> integer ? GL30.GL_RG_INTEGER : GL30.GL_RG;
            case 3 -> integer ? GL30.GL_RGB_INTEGER : GL11.GL_RGB;
            default -> integer ? GL30.GL_RGBA_INTEGER : GL11.GL_RGBA;
        };
    }

    static int pixelType(ChaosGpuTextureFormat format) {
        return switch (format) {
            case R8, R8UI, RG8, RGB8, RGBA8, RGBA8UI -> GL11.GL_UNSIGNED_BYTE;
            case R8I, RGBA8_SNORM -> GL11.GL_BYTE;
            case R16, R16UI, RG16, RGB16, RGBA16, RGBA16UI -> GL11.GL_UNSIGNED_SHORT;
            case R16F, RG16F, RGB16F, RGBA16F -> GL30.GL_HALF_FLOAT;
            case R32F, RG32F, RGB32F, RGBA32F, DEPTH32F -> GL11.GL_FLOAT;
            case R32UI, RGBA32UI, DEPTH24 -> GL11.GL_UNSIGNED_INT;
            case R32I, RGBA32I -> GL11.GL_INT;
            case R11F_G11F_B10F -> GL30.GL_UNSIGNED_INT_10F_11F_11F_REV;
            case RGB10_A2 -> GL12.GL_UNSIGNED_INT_2_10_10_10_REV;
            case DEPTH24_STENCIL8 -> GL30.GL_UNSIGNED_INT_24_8;
        };
    }

    static int bytesPerPixel(ChaosGpuTextureFormat format) {
        return switch (format) {
            case R8, R8UI, R8I -> 1;
            case R16, R16UI, R16F, RG8 -> 2;
            case RGB8 -> 3;
            case R32F, R32UI, R32I, RG16, RG16F, RGBA8, RGBA8_SNORM, RGBA8UI, R11F_G11F_B10F, RGB10_A2, DEPTH24,
                    DEPTH32F, DEPTH24_STENCIL8 -> 4;
            case RGB16, RGB16F -> 6;
            case RG32F, RGBA16, RGBA16F, RGBA16UI -> 8;
            case RGB32F -> 12;
            case RGBA32F, RGBA32UI, RGBA32I -> 16;
        };
    }
}
