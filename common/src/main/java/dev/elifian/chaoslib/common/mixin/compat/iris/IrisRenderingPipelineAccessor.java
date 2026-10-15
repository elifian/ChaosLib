package dev.elifian.chaoslib.common.mixin.compat.iris;

import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.common.compat.iris.access.IrisRenderingPipelineAccess;
import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.framebuffer.GlFramebuffer;
import net.irisshaders.iris.gl.state.FogMode;
import net.irisshaders.iris.pipeline.IrisRenderingPipeline;
import net.irisshaders.iris.shaderpack.loading.ProgramId;
import net.irisshaders.iris.shaderpack.programs.ProgramSet;
import net.irisshaders.iris.shaderpack.programs.ProgramSource;
import net.irisshaders.iris.targets.RenderTargets;
import net.minecraft.client.renderer.ShaderInstance;
import com.mojang.blaze3d.platform.GlStateManager;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL30;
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
        this.chaoslib$framebufferBindings.push(new int[]{
                GL11.glGetInteger(GL30.GL_DRAW_FRAMEBUFFER_BINDING),
                GL11.glGetInteger(GL30.GL_READ_FRAMEBUFFER_BINDING)
        });

        if (this.chaoslib$defaultFramebuffer == null) {
            this.chaoslib$defaultFramebuffer =
                    this.chaoslib$getRenderTargets().createFramebufferWritingToMain(new int[]{0});
        }

        this.chaoslib$defaultFramebuffer.bind();
    }

    @Override
    public void chaoslib$restoreFramebuffer() {
        if (this.chaoslib$framebufferBindings.isEmpty()) {
            return;
        }

        int[] bindings = this.chaoslib$framebufferBindings.pop();
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, bindings[0]);
        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, bindings[1]);
    }

    @Invoker("createShader")
    @Override
    public abstract ShaderInstance chaoslib$createShader(
            String name,
            ProgramSource source,
            ProgramId programId,
            AlphaTest fallbackAlpha,
            VertexFormat vertexFormat,
            FogMode fogMode,
            boolean isIntensity,
            boolean isFullbright,
            boolean isGlint,
//#if MC >= 1.21.1
            boolean isText,
            boolean isIeCompat
//#else
            //$$ boolean isText
//#endif
    ) throws IOException;

    @Invoker("createShadowShader")
    @Override
    public abstract ShaderInstance chaoslib$createShadowShader(
            String name,
            ProgramSource source,
            ProgramId programId,
            AlphaTest fallbackAlpha,
            VertexFormat vertexFormat,
            boolean isIntensity,
            boolean isFullbright,
//#if MC >= 1.21.1
            boolean isText,
            boolean isIeCompat
//#else
            //$$ boolean isText
//#endif
    ) throws IOException;
}
