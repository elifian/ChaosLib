package dev.elifian.chaoslib.common.api.iris;

import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.common.api.ChaosApi;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceProvider;
import org.jetbrains.annotations.Nullable;

import java.io.IOException;
import java.util.Objects;

/**
 * Vanilla-compatible core shader with automatic Iris shadow-program delegation.
 *
 * @deprecated Iris support is no longer developed; ChaosLib only supports ChaosLumen from now on.
 */
@Deprecated
@ChaosApi.Since("2.2.0")
public class IrisCompatibleShaderInstance extends ShaderInstance {
    private final IrisRenderPhase phase;
    private @Nullable ShaderInstance shadowDelegate;
    private boolean framebufferBound;

    /** Shader drawn in the Iris entity phase; shaderLocation resolves to shaders/core/namespace:path.json. */
    public IrisCompatibleShaderInstance(
            ResourceProvider resourceProvider, ResourceLocation shaderLocation, VertexFormat vertexFormat)
            throws IOException {
        this(resourceProvider, shaderLocation, vertexFormat, IrisRenderPhase.ENTITIES);
    }

    /** Shader whose shadow-pass program comes from the given Iris phase. */
    public IrisCompatibleShaderInstance(
            ResourceProvider resourceProvider,
            ResourceLocation shaderLocation,
            VertexFormat vertexFormat,
            IrisRenderPhase phase
    ) throws IOException {
        super(resourceProvider, shaderLocation.toString(), vertexFormat);
        this.phase = Objects.requireNonNull(phase, "phase");
    }

    @Override
    public void apply() {
        ShaderInstance delegate = IrisCompat.shadowShader(this.phase);
        this.shadowDelegate = delegate;
        if (delegate != null) {
            delegate.apply();
        } else {
            super.apply();
            IrisCompat.unlockDepthColorState();
            this.framebufferBound = IrisCompat.bindDefaultFramebuffer();
        }
    }

    @Override
    public void clear() {
        ShaderInstance delegate = this.shadowDelegate;
        this.shadowDelegate = null;
        if (delegate != null) {
            delegate.clear();
        } else {
            try {
                super.clear();
            } finally {
                if (this.framebufferBound) {
                    this.framebufferBound = false;
                    IrisCompat.restoreFramebuffer();
                }
            }
        }
    }

    @SuppressWarnings("unused")
    public boolean iris$shouldSkipThis() {
        return false;
    }
}
