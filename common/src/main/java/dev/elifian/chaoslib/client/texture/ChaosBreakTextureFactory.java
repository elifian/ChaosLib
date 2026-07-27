package dev.elifian.chaoslib.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import dev.elifian.chaoslib.platform.ClientOnly;
import org.jetbrains.annotations.Nullable;

/**
 * Builds the 16x16 texture a block's break particles should sample, from the texture the block is
 * actually drawn with.
 *
 * <p>Particles pick a random point of their sprite, so pointing them at a source texture directly
 * leaves most of them transparent or lands them in empty regions -- a player skin is mostly
 * padding, for instance. Instead every opaque pixel is packed into a rectangle roughly matching the
 * source's aspect ratio, downsampled to 8x8 with nearest-neighbour sampling, then doubled to 16x16.
 * What comes out is a dense swatch of the colours the texture actually shows, at the size vanilla
 * particle sprites expect.</p>
 *
 * <p>This mirrors what generating the texture offline with ImageMagick produces
 * ({@code -trim +repage}, pack, {@code -filter point -resize 8x8! -resize 16x16!}), so a texture
 * generated at runtime matches one shipped in a resource pack.</p>
 */
@ClientOnly
public final class ChaosBreakTextureFactory {
    private static final int SAMPLE_SIZE = 8;
    private static final int OUTPUT_SIZE = 16;

    private ChaosBreakTextureFactory() {
    }

    /**
     * Returns the break texture for the given source, or {@code null} when the source has no opaque
     * pixels at all. The caller owns the returned image; the source is left untouched.
     */
    public static @Nullable NativeImage generate(NativeImage source) {
        int[] bounds = opaqueBounds(source);
        if (bounds == null) {
            return null;
        }

        int[] pixels = collectOpaquePixels(source, bounds);
        if (pixels.length == 0) {
            return null;
        }

        float aspect = (float) (bounds[2] - bounds[0] + 1) / (bounds[3] - bounds[1] + 1);
        NativeImage packed = pack(pixels, aspect);
        NativeImage sampled = resizeNearest(packed, SAMPLE_SIZE, SAMPLE_SIZE);
        packed.close();
        NativeImage output = resizeNearest(sampled, OUTPUT_SIZE, OUTPUT_SIZE);
        sampled.close();
        return output;
    }

    /**
     * Bounding box of the opaque pixels as {@code {minX, minY, maxX, maxY}}, matching what a trim
     * would crop to, or {@code null} when the image is fully transparent.
     */
    private static int @Nullable [] opaqueBounds(NativeImage source) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE;
        int maxY = Integer.MIN_VALUE;
        for (int y = 0; y < source.getHeight(); y++) {
            for (int x = 0; x < source.getWidth(); x++) {
                if (alphaOf(source, x, y) == 0) {
                    continue;
                }
                minX = Math.min(minX, x);
                minY = Math.min(minY, y);
                maxX = Math.max(maxX, x);
                maxY = Math.max(maxY, y);
            }
        }
        return minX > maxX ? null : new int[]{minX, minY, maxX, maxY};
    }

    private static int[] collectOpaquePixels(NativeImage source, int[] bounds) {
        int[] pixels = new int[(bounds[2] - bounds[0] + 1) * (bounds[3] - bounds[1] + 1)];
        int count = 0;
        for (int y = bounds[1]; y <= bounds[3]; y++) {
            for (int x = bounds[0]; x <= bounds[2]; x++) {
                if (alphaOf(source, x, y) != 0) {
                    pixels[count++] = source.getPixelRGBA(x, y);
                }
            }
        }
        int[] trimmed = new int[count];
        System.arraycopy(pixels, 0, trimmed, 0, count);
        return trimmed;
    }

    private static NativeImage pack(int[] pixels, float aspect) {
        int width = Math.max(1, (int) Math.ceil(Math.sqrt(pixels.length * (double) aspect)));
        int height = (int) Math.ceil(pixels.length / (double) width);
        NativeImage packed = new NativeImage(NativeImage.Format.RGBA, width, height, false);
        for (int index = 0; index < width * height; index++) {
            int pixel = index < pixels.length ? pixels[index] : pixels[pixels.length - 1];
            packed.setPixelRGBA(index % width, index / width, pixel | 0xFF000000);
        }
        return packed;
    }

    private static NativeImage resizeNearest(NativeImage source, int width, int height) {
        NativeImage resized = new NativeImage(NativeImage.Format.RGBA, width, height, false);
        for (int y = 0; y < height; y++) {
            int sourceY = Math.min(source.getHeight() - 1, (int) ((y + 0.5d) * source.getHeight() / height));
            for (int x = 0; x < width; x++) {
                int sourceX = Math.min(source.getWidth() - 1, (int) ((x + 0.5d) * source.getWidth() / width));
                resized.setPixelRGBA(x, y, source.getPixelRGBA(sourceX, sourceY));
            }
        }
        return resized;
    }

    private static int alphaOf(NativeImage image, int x, int y) {
        return image.getPixelRGBA(x, y) >>> 24;
    }
}
