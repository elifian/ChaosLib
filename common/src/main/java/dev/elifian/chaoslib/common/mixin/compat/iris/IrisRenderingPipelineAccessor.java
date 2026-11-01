//#file-if MC < 26.3
package dev.elifian.chaoslib.common.mixin.compat.iris;

import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.common.compat.iris.access.IrisRenderingPipelineAccess;
import dev.elifian.chaoslib.common.engine.gpu.gl.ChaosGlInterop;
import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.framebuffer.GlFramebuffer;
import net.irisshaders.iris.gl.state.FogMode;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.shaderpack.loading.ProgramId;
import net.irisshaders.iris.shaderpack.programs.ProgramSet;
import net.irisshaders.iris.shaderpack.programs.ProgramSource;
import net.irisshaders.iris.targets.RenderTargets;
import net.minecraft.client.renderer.ShaderInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Deque;

//#if MC <= 1.21.1
@SuppressWarnings({"AddedMixinMembersNamePattern", "unused"})
//#endif
@Deprecated
@Mixin(value = IrisRenderingPipeline.class, remap = false)
public abstract class IrisRenderingPipelineAccessor implements IrisRenderingPipelineAccess {
    @Unique
    private ProgramSet chaoslib$programSet;

    @Unique
    private GlFramebuffer chaoslib$defaultFramebuffer;

    @Unique
    private final Deque<int[]> chaoslib$framebufferBindings = new ArrayDeque<>();

    @Inject(method = "<init>", at = @At("TAIL"))
    private void captureProgramSet(ProgramSet programSet, CallbackInfo ci) {
        this.chaoslib$programSet = programSet;
    }

    @Override
    public ProgramSet chaoslib$getProgramSet() {
        return this.chaoslib$programSet;
    }

    @Accessor("renderTargets")
    protected abstract RenderTargets chaoslib$getRenderTargets();

    @Override
    public void chaoslib$bindDefaultFramebuffer() {
        this.chaoslib$framebufferBindings.push(new int[]{ChaosGlInterop.drawFramebuffer(), ChaosGlInterop.readFramebuffer()});

        if (this.chaoslib$defaultFramebuffer == null) {
            this.chaoslib$defaultFramebuffer = this.chaoslib$getRenderTargets().createFramebufferWritingToMain(new int[]{0});
        }

        this.chaoslib$defaultFramebuffer.bind();
    }

    @Override
    public void chaoslib$restoreFramebuffer() {
        if (this.chaoslib$framebufferBindings.isEmpty()) return;

        int[] bindings = this.chaoslib$framebufferBindings.pop();
        ChaosGlInterop.bindFramebuffers(bindings[0], bindings[1]);
    }

//#if MC >= 1.21.1
    //$$ @Invoker("createShader")
    //$$ @Override
    //$$ public abstract ShaderInstance chaoslib$createShader(String name, ProgramSource source, ProgramId programId, AlphaTest fallbackAlpha, VertexFormat vertexFormat, FogMode fogMode, boolean isIntensity, boolean isFullbright, boolean isGlint, boolean isText, boolean isIeCompat) throws IOException;
//$$
    //$$ @Invoker("createShadowShader")
    //$$ @Override
    //$$ public abstract ShaderInstance chaoslib$createShadowShader(String name, ProgramSource source, ProgramId programId, AlphaTest fallbackAlpha, VertexFormat vertexFormat, boolean isIntensity, boolean isFullbright, boolean isText, boolean isIeCompat) throws IOException;
//#else
    @Invoker("createShader")
    @Override
    public abstract ShaderInstance chaoslib$createShader(String name, ProgramSource source, ProgramId programId, AlphaTest fallbackAlpha, VertexFormat vertexFormat, FogMode fogMode, boolean isIntensity, boolean isFullbright, boolean isGlint, boolean isText) throws IOException;

    @Invoker("createShadowShader")
    @Override
    public abstract ShaderInstance chaoslib$createShadowShader(String name, ProgramSource source, ProgramId programId, AlphaTest fallbackAlpha, VertexFormat vertexFormat, boolean isIntensity, boolean isFullbright, boolean isText) throws IOException;
//#endif
}
