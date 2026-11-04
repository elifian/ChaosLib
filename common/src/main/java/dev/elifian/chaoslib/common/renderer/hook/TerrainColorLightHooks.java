//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.renderer.hook;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.renderpearl.api.GpuFormat;
import com.mojang.renderpearl.api.buffers.GpuBuffer;
import com.mojang.renderpearl.api.commands.RenderPass;
import com.mojang.renderpearl.api.pipeline.BindGroupLayout;
import com.mojang.renderpearl.api.pipeline.RenderPipeline;
import com.mojang.renderpearl.api.pipeline.UniformType;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpu;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBufferUsage;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuExecutor;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuShaderSources;
import dev.elifian.chaoslib.common.gpu.backend.ChaosGpuWorldLightVolumeStorage;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.renderer.block.ChaosBlockEntityRenderFrameClock;
import java.nio.ByteBuffer;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.lwjgl.system.MemoryUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

@ClientOnly
public final class TerrainColorLightHooks {
    private static final Logger LOGGER = LoggerFactory.getLogger("ChaosLib/TerrainLight");
    private static final String UNIFORM_BLOCK = "ChaosColorVolume";
    private static final String VOLUME_SAMPLER = "ChaosColorVolumeSampler";
    private static final BindGroupLayout LAYOUT = BindGroupLayout.builder()
            .withUniform(UNIFORM_BLOCK, UniformType.UNIFORM_BUFFER)
            .withUniform(VOLUME_SAMPLER, UniformType.TEXEL_BUFFER, GpuFormat.RGBA8_UNORM)
            .build();
    private static final Identifier VANILLA_SHADER = Identifier.withDefaultNamespace("core/terrain");
    private static final Identifier SODIUM_SHADER = Identifier.fromNamespaceAndPath("sodium", "blocks/block_layer_opaque");
    private static final Identifier VANILLA_VERTEX = Identifier.withDefaultNamespace("shaders/core/terrain.vsh");
    private static final Identifier VANILLA_FRAGMENT = Identifier.withDefaultNamespace("shaders/core/terrain.fsh");
    private static final Identifier SODIUM_VERTEX = Identifier.fromNamespaceAndPath("sodium", "shaders/blocks/block_layer_opaque.vsh");
    private static final Identifier SODIUM_FRAGMENT = Identifier.fromNamespaceAndPath("sodium", "shaders/blocks/block_layer_opaque.fsh");
    private static final String SHADER_FOLDER = "assets/chaoslib/shaders/internal/terrain/";
    private static final String MAIN_ANCHOR = "\nvoid main()";
    private static final String VANILLA_VERTEX_ANCHOR = "gl_Position = ProjMat * ModelViewMat * vec4(pos, 1.0);";
    private static final String VANILLA_FRAGMENT_ANCHOR = ")) * vertexColor;";
    private static final String SODIUM_VERTEX_ANCHOR = "vec3 position = _vert_position + translation;";
    private static final String SODIUM_FRAGMENT_ANCHOR = "color *= v_Color;";
    private static final int UNIFORM_BYTES = 64;
    private static final ByteBuffer UNIFORM_DATA = MemoryUtil.memAlloc(UNIFORM_BYTES);
    private static ChaosGpuBuffer uniformBuffer;
    private static GpuBuffer disabledBuffer;
    private static GpuBuffer hostUniforms;
    private static GpuBuffer hostVolume;
    private static int preparedFrameId;

    private TerrainColorLightHooks() {
    }

    public static void extendPipeline(RenderPipeline.Builder builder, Identifier vertexShader) {
        if (VANILLA_SHADER.equals(vertexShader) || SODIUM_SHADER.equals(vertexShader)) {
            builder.withBindGroupLayout(LAYOUT);
        }
    }

    public static String injectShader(Identifier location, String source) {
        if (VANILLA_VERTEX.equals(location)) {
            String replacement = VANILLA_VERTEX_ANCHOR + "\n" + load("vanilla_vertex.glsl");
            return inject(location, source, "vertex_declarations.glsl", VANILLA_VERTEX_ANCHOR, replacement);
        }
        if (VANILLA_FRAGMENT.equals(location)) {
            String replacement = "));\n    color = chaos_applyColoredLight(color, vertexColor);";
            return inject(location, source, "fragment_declarations.glsl", VANILLA_FRAGMENT_ANCHOR, replacement);
        }
        if (SODIUM_VERTEX.equals(location)) {
            String replacement = SODIUM_VERTEX_ANCHOR + "\n" + load("sodium_vertex.glsl");
            return inject(location, source, "vertex_declarations.glsl", SODIUM_VERTEX_ANCHOR, replacement);
        }
        if (SODIUM_FRAGMENT.equals(location)) {
            String replacement = "color = chaos_applyColoredLight(color, v_Color);";
            return inject(location, source, "fragment_declarations.glsl", SODIUM_FRAGMENT_ANCHOR, replacement);
        }
        return source;
    }

    private static String inject(Identifier location, String source, String declarations, String anchor, String replacement) {
        if (!source.contains(MAIN_ANCHOR) || !source.contains(anchor)) {
            LOGGER.warn("Terrain shader {} layout not recognised; coloured light is disabled for it", location);
            return source;
        }
        return source.replace(MAIN_ANCHOR, "\n" + load(declarations) + MAIN_ANCHOR).replace(anchor, replacement);
    }

    private static String load(String fileName) {
        return ChaosGpuShaderSources.loadResolved(SHADER_FOLDER + fileName);
    }

    public static void prepare() {
        ChaosGpuExecutor gpu = ChaosGpu.executor();
        if (!gpu.isAvailable()) return;
        boolean lit = ChaosGpuWorldLightVolumeStorage.ensureColorVolumeReady() && ChaosGpuWorldLightVolumeStorage.hasColorVoxels();
        ChaosGpuBuffer volume = ChaosGpuWorldLightVolumeStorage.getColorBuffer();
        if (uniformBuffer == null || uniformBuffer.isClosed()) {
            uniformBuffer = gpu.createBuffer("TerrainColorLightHooks.uniforms", UNIFORM_BYTES, ChaosGpuBufferUsage.DYNAMIC);
        }
        Vec3 camera = Minecraft.getInstance().gameRenderer.mainCamera().position();
        int blockX = Mth.floor(camera.x);
        int blockY = Mth.floor(camera.y);
        int blockZ = Mth.floor(camera.z);
        UNIFORM_DATA.clear();
        UNIFORM_DATA.putInt(blockX)
                .putInt(blockY)
                .putInt(blockZ)
                .putInt(0);
        UNIFORM_DATA.putInt(ChaosGpuWorldLightVolumeStorage.getBlockOriginX())
                .putInt(ChaosGpuWorldLightVolumeStorage.getBlockOriginY())
                .putInt(ChaosGpuWorldLightVolumeStorage.getBlockOriginZ())
                .putInt(0);
        if (lit && volume != null) {
            UNIFORM_DATA.putInt(ChaosGpuWorldLightVolumeStorage.getVolumeSizeX())
                    .putInt(ChaosGpuWorldLightVolumeStorage.getVolumeSizeY())
                    .putInt(ChaosGpuWorldLightVolumeStorage.getVolumeSizeZ())
                    .putInt(0);
        } else {
            UNIFORM_DATA.putInt(0)
                    .putInt(0)
                    .putInt(0)
                    .putInt(0);
        }
        UNIFORM_DATA.putFloat((float) (camera.x - blockX))
                .putFloat((float) (camera.y - blockY))
                .putFloat((float) (camera.z - blockZ))
                .putFloat(0.0f);
        UNIFORM_DATA.flip();
        gpu.writeBuffer(uniformBuffer, 0L, UNIFORM_DATA);
        hostUniforms = gpu.hostView(uniformBuffer);
        hostVolume = volume == null ? disabledBuffer() : gpu.hostView(volume);
        preparedFrameId = ChaosBlockEntityRenderFrameClock.frameId();
    }

    public static void bind(RenderPass pass) {
        if (hostUniforms != null && preparedFrameId == ChaosBlockEntityRenderFrameClock.frameId()) {
            pass.setUniform(UNIFORM_BLOCK, hostUniforms);
            pass.setUniform(VOLUME_SAMPLER, hostVolume);
            return;
        }
        GpuBuffer disabled = disabledBuffer();
        pass.setUniform(UNIFORM_BLOCK, disabled);
        pass.setUniform(VOLUME_SAMPLER, disabled);
    }

    private static GpuBuffer disabledBuffer() {
        if (disabledBuffer == null) {
            ByteBuffer zeros = MemoryUtil.memCalloc(UNIFORM_BYTES);
            try {
                disabledBuffer = RenderSystem.getDevice().createBuffer(() -> "ChaosLib disabled colour volume", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_UNIFORM_TEXEL_BUFFER, zeros);
                ChaosGpu.onDeviceClose(TerrainColorLightHooks::closeDisabledBuffer);
            } finally {
                MemoryUtil.memFree(zeros);
            }
        }
        return disabledBuffer;
    }

    private static void closeDisabledBuffer() {
        disabledBuffer.close();
        disabledBuffer = null;
    }
}
