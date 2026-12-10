package dev.elifian.chaoslib.common.client.texture;

import com.mojang.blaze3d.platform.NativeImage;
import dev.elifian.chaoslib.common.mixin.render.texture.TextureManagerAccessor;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.client.renderer.texture.SimpleTexture;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.resources.ResourceLocation;

import java.util.HashSet;
import java.util.Set;
//#if MC >= 26.3
//$$ import com.mojang.blaze3d.systems.RenderSystem;
//$$ import com.mojang.renderpearl.api.GpuFormat;
//$$ import com.mojang.renderpearl.api.commands.CommandEncoder;
//$$ import com.mojang.renderpearl.api.device.GpuDevice;
//$$ import com.mojang.renderpearl.api.textures.AddressMode;
//$$ import com.mojang.renderpearl.api.textures.FilterMode;
//$$ import com.mojang.renderpearl.api.textures.GpuTexture;
//$$ import net.minecraft.client.renderer.texture.TextureContents;
//$$ import java.util.ArrayList;
//$$ import java.util.List;
//#else
import com.mojang.blaze3d.platform.TextureUtil;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.server.packs.resources.ResourceManager;

import java.io.IOException;
//#endif

@ClientOnly
public final class MipmappedTexture extends SimpleTexture {
    private static final Set<ResourceLocation> REGISTERED = new HashSet<>();

//#if MC >= 26.3
    //$$ // Render types take a texture's view when the frame is prepared and draw with it later, and a swap closes the replaced texture, so swaps wait for the next frame start.
    //$$ private static final List<ResourceLocation> QUEUED = new ArrayList<>();
//#else
    private boolean mipmapped;
//#endif

    private MipmappedTexture(ResourceLocation location) {
        super(location);
    }

    /** Swaps a plain file texture for its mipmapped copy; atlases, dynamic and downloaded textures under the location stay untouched. */
    public static void prepare(ResourceLocation location) {
        if (AnimatedTextureSupport.isGeneratedFrameTexture(location) || !REGISTERED.add(location)) return;
        //#if MC >= 26.3
        //$$ QUEUED.add(location);
        //#else
        swap(location);
        //#endif
    }

    private static void swap(ResourceLocation location) {
        TextureManager textureManager = Minecraft.getInstance().getTextureManager();
        AbstractTexture existing = ((TextureManagerAccessor) textureManager).chaoslib$byPath().get(location);
        if (existing == null || existing.getClass() == SimpleTexture.class) {
            //#if MC >= 26.3
            //$$ textureManager.registerAndLoad(location, new MipmappedTexture(location));
            //#else
            textureManager.register(location, new MipmappedTexture(location));
            //#endif
        }
    }

    private static NativeImage[] mipLevels(NativeImage image) {
        int maxLevel = Math.min(Minecraft.getInstance().options.mipmapLevels().get(), Integer.numberOfTrailingZeros(image.getWidth() | image.getHeight()));
        NativeImage[] levels = new NativeImage[maxLevel + 1];
        levels[0] = image;
        if (maxLevel == 0) return levels;

        // Level 0 keeps the colour of transparent texels, which solid render types (entitySolid on beds) draw; only the averaged levels need the dilated edge colours.
        NativeImage dilated = new NativeImage(image.getWidth(), image.getHeight(), false);
        dilated.copyFrom(image);
        dilate(dilated);
        levels[1] = downsample(dilated);
        dilated.close();
        for (int level = 2; level <= maxLevel; level++) levels[level] = downsample(levels[level - 1]);
        return levels;
    }

    private static void dilate(NativeImage image) {
        int width = image.getWidth();
        int height = image.getHeight();
        boolean[] filled = new boolean[width * height];
        int[] queue = new int[width * height];
        int tail = 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                if (image.getPixelRGBA(x, y) >>> 24 == 0) continue;
                filled[y * width + x] = true;
                queue[tail++] = y * width + x;
            }
        }

        for (int head = 0; head < tail; head++) {
            int x = queue[head] % width;
            int y = queue[head] / width;
            int color = image.getPixelRGBA(x, y) & 0x00FFFFFF;
            tail = spread(image, filled, queue, tail, x - 1, y, color);
            tail = spread(image, filled, queue, tail, x + 1, y, color);
            tail = spread(image, filled, queue, tail, x, y - 1, color);
            tail = spread(image, filled, queue, tail, x, y + 1, color);
        }
    }

    private static int spread(NativeImage image, boolean[] filled, int[] queue, int tail, int x, int y, int color) {
        int width = image.getWidth();
        if (x < 0 || y < 0 || x >= width || y >= image.getHeight() || filled[y * width + x]) return tail;

        filled[y * width + x] = true;
        image.setPixelRGBA(x, y, color);
        queue[tail] = y * width + x;
        return tail + 1;
    }

    private static NativeImage downsample(NativeImage source) {
        NativeImage target = new NativeImage(source.getWidth() / 2, source.getHeight() / 2, false);
        for (int y = 0; y < target.getHeight(); y++) {
            for (int x = 0; x < target.getWidth(); x++) {
                int topLeft = source.getPixelRGBA(x * 2, y * 2);
                int topRight = source.getPixelRGBA(x * 2 + 1, y * 2);
                int bottomLeft = source.getPixelRGBA(x * 2, y * 2 + 1);
                int bottomRight = source.getPixelRGBA(x * 2 + 1, y * 2 + 1);
                int averaged = 0;
                for (int shift = 0; shift < 32; shift += 8) {
                    int sum = (topLeft >>> shift & 0xFF) + (topRight >>> shift & 0xFF) + (bottomLeft >>> shift & 0xFF) + (bottomRight >>> shift & 0xFF);
                    averaged |= (sum + 2 >> 2) << shift;
                }
                target.setPixelRGBA(x, y, averaged);
            }
        }
        return target;
    }

//#if MC >= 26.3
    //$$ /** Swaps the textures {@link #prepare} queued; called at frame start, before any draw of the frame took a view. */
    //$$ public static void swapQueued() {
        //$$ for (ResourceLocation location : QUEUED) swap(location);
        //$$ QUEUED.clear();
    //$$ }
//$$
    //$$ @Override
    //$$ public void apply(TextureContents contents) {
        //$$ NativeImage[] levels = mipLevels(contents.image());
        //$$ try {
            //$$ AddressMode address = contents.clamp() ? AddressMode.CLAMP_TO_EDGE : AddressMode.REPEAT;
            //$$ FilterMode filter = contents.blur() ? FilterMode.LINEAR : FilterMode.NEAREST;
            //$$ this.sampler = RenderSystem.getSamplerCache().getSampler(address, address, filter, filter, levels.length > 1);
            //$$ GpuDevice device = RenderSystem.getDevice();
            //$$ this.close();
            //$$ this.texture = device.createTexture(this.resourceId()::toString, GpuTexture.USAGE_COPY_DST | GpuTexture.USAGE_TEXTURE_BINDING, GpuFormat.RGBA8_UNORM, levels[0].getWidth(), levels[0].getHeight(), 1, levels.length);
            //$$ this.textureView = device.createTextureView(this.texture);
            //$$ CommandEncoder encoder = device.createCommandEncoder();
            //$$ for (int level = 0; level < levels.length; level++) encoder.writeToTexture(this.texture, levels[level], level, 0, 0, 0);
        //$$ } finally {
            //$$ for (NativeImage image : levels) image.close();
        //$$ }
    //$$ }
//#else
    @Override
    public void load(ResourceManager resourceManager) throws IOException {
        TextureImage textureImage = this.getTextureImage(resourceManager);
        textureImage.throwIfError();
        TextureMetadataSection metadata = textureImage.getTextureMetadata();
        boolean blur = metadata != null && metadata.isBlur();
        boolean clamp = metadata != null && metadata.isClamp();
        NativeImage[] levels = mipLevels(textureImage.getImage());
        if (RenderSystem.isOnRenderThreadOrInit()) upload(levels, blur, clamp);
        else RenderSystem.recordRenderCall(() -> upload(levels, blur, clamp));
    }

    private void upload(NativeImage[] levels, boolean blur, boolean clamp) {
        this.mipmapped = levels.length > 1;
        TextureUtil.prepareImage(this.getId(), levels.length - 1, levels[0].getWidth(), levels[0].getHeight());
        for (int level = 0; level < levels.length; level++) levels[level].upload(level, 0, 0, 0, 0, levels[level].getWidth(), levels[level].getHeight(), blur, clamp, this.mipmapped, true);
    }

    @Override
    public void setFilter(boolean blur, boolean mipmap) {
        super.setFilter(blur, this.mipmapped);
    }
//#endif
}
