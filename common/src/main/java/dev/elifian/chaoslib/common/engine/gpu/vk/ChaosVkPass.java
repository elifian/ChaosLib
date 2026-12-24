//#file-if MC >= 26.3
package dev.elifian.chaoslib.common.engine.gpu.vk;

import com.mojang.renderpearl.api.buffers.GpuBufferSlice;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBindings;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBlend;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuBuffer;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCommandCounter;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuCompare;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuComputePass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPipeline;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuPrimitive;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderPass;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderState;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuRenderTarget;
import dev.elifian.chaoslib.common.engine.gpu.ChaosGpuVertexInput;
import dev.elifian.chaoslib.common.engine.gpu.vk.host.ChaosVkHostPass;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.LongBuffer;
import java.util.Arrays;
import org.joml.Matrix4fc;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.vulkan.EXTMultiDraw;
import org.lwjgl.vulkan.KHRDynamicRendering;
import org.lwjgl.vulkan.KHRPushDescriptor;
import org.lwjgl.vulkan.VK10;
import org.lwjgl.vulkan.VK11;
import org.lwjgl.vulkan.VkCommandBuffer;
import org.lwjgl.vulkan.VkDescriptorBufferInfo;
import org.lwjgl.vulkan.VkDescriptorImageInfo;
import org.lwjgl.vulkan.VkDescriptorPoolCreateInfo;
import org.lwjgl.vulkan.VkDescriptorPoolSize;
import org.lwjgl.vulkan.VkDescriptorSetAllocateInfo;
import org.lwjgl.vulkan.VkDrawIndexedIndirectCommand;
import org.lwjgl.vulkan.VkMultiDrawIndexedInfoEXT;
import org.lwjgl.vulkan.VkRect2D;
import org.lwjgl.vulkan.VkRenderingAttachmentInfo;
import org.lwjgl.vulkan.VkRenderingInfo;
import org.lwjgl.vulkan.VkViewport;
import org.lwjgl.vulkan.VkWriteDescriptorSet;

final class ChaosVkPass implements ChaosGpuRenderPass, ChaosGpuComputePass {
    private static final int MAX_LOCATIONS = 32;
    private static final int SOURCE_CONSTANT = -1;
    private static final int SOURCE_ZERO = -2;
    private static final int POOL_SLOTS = 2;
    private static final int POOL_SETS = 256;
    private static final int POOL_DESCRIPTORS = POOL_SETS * 16;
    private static final int COLOR_WRITE_ALL = VK10.VK_COLOR_COMPONENT_R_BIT | VK10.VK_COLOR_COMPONENT_G_BIT | VK10.VK_COLOR_COMPONENT_B_BIT | VK10.VK_COLOR_COMPONENT_A_BIT;
    private static final int[] FLOAT_FORMATS = {VK10.VK_FORMAT_R32_SFLOAT, VK10.VK_FORMAT_R32G32_SFLOAT, VK10.VK_FORMAT_R32G32B32_SFLOAT, VK10.VK_FORMAT_R32G32B32A32_SFLOAT};
    private static final int[] INT_FORMATS = {VK10.VK_FORMAT_R32_SINT, VK10.VK_FORMAT_R32G32_SINT, VK10.VK_FORMAT_R32G32B32_SINT, VK10.VK_FORMAT_R32G32B32A32_SINT};
    private static final int[] UINT_FORMATS = {VK10.VK_FORMAT_R32_UINT, VK10.VK_FORMAT_R32G32_UINT, VK10.VK_FORMAT_R32G32B32_UINT, VK10.VK_FORMAT_R32G32B32A32_UINT};

    private final ChaosVkExecutor executor;
    private final int[] blends = new int[ChaosGpuRenderState.MAX_ATTACHMENTS];
    private final int[] colorMasks = new int[ChaosGpuRenderState.MAX_ATTACHMENTS];
    private final boolean[] detached = new boolean[MAX_LOCATIONS];
    private final int[] constantComponents = new int[MAX_LOCATIONS];
    private final int[] constantValues = new int[MAX_LOCATIONS * 3];
    private final GpuBufferSlice[] constantSlices = new GpuBufferSlice[MAX_LOCATIONS];
    private final long[] constantSubmits = new long[MAX_LOCATIONS];
    private final int[] attributeLocation = new int[MAX_LOCATIONS];
    private final int[] attributeSource = new int[MAX_LOCATIONS];
    private final int[] attributeStride = new int[MAX_LOCATIONS];
    private final int[] attributeDivisor = new int[MAX_LOCATIONS];
    private final int[] attributeFormat = new int[MAX_LOCATIONS];
    private ChaosVkDevice device;
    private String label;
    private boolean open;
    private boolean retainsTarget;
    private boolean rendering;
    private long submit;
    private ChaosVkPipeline pipeline;
    private ChaosVkRenderTarget target;
    private ChaosVkVertexInput vertexInput;
    private ChaosVkBuffer indirect;
    private long appliedPipeline;
    private boolean descriptorsDirty;
    private int descriptorEpoch;
    private boolean dynamicDirty;
    private final LongArrayList[] slotPools = {new LongArrayList(), new LongArrayList()};
    private final int[] slotCursors = new int[POOL_SLOTS];
    private final long[] slotSubmits = {-1L, -1L};
    private GpuBufferSlice zeroSlice;
    private long zeroSubmit = -1L;
    private int cullMode;
    private boolean depthTest;
    private int depthCompare = VK10.VK_COMPARE_OP_LESS;
    private boolean depthWrite = true;
    private boolean biasEnabled;
    private float biasFactor;
    private float biasUnits;
    private boolean discard;
    private int viewportX;
    private int viewportY;
    private int viewportWidth = -1;
    private int viewportHeight = -1;
    private boolean scissorEnabled;
    private int scissorX;
    private int scissorY;
    private int scissorWidth;
    private int scissorHeight;
    private ChaosVkPipeline.Variant variant;
    private ChaosVkPipeline variantPipeline;
    private ChaosVkRenderTarget variantTarget;
    private int[] variantDrawBuffers;
    private ChaosVkTexture variantDepth;
    private int variantTopology;
    private boolean variantFullscreen;
    private int attributeCount;
    private int[] variantKey = new int[64];
    private final LongBuffer vertexBuffers = MemoryUtil.memAllocLong(MAX_LOCATIONS);
    private final LongBuffer vertexOffsets = MemoryUtil.memAllocLong(MAX_LOCATIONS);
    private int boundVertexCount;
    private boolean verticesBound;
    private ChaosVkResource[] usedResources = new ChaosVkResource[32];
    private long[] usedStages = new long[32];
    private long[] usedAccess = new long[32];
    private boolean[] usedWrites = new boolean[32];
    private int usedCount;
    private boolean usesWrites;
    private boolean wrote;
    private ChaosVkRenderTarget renderingTarget;
    private ChaosVkTexture[] renderingColors;
    private int[] renderingDrawBuffers;
    private ChaosVkTexture renderingDepth;

    ChaosVkPass(ChaosVkExecutor executor) {
        this.executor = executor;
        Arrays.fill(this.colorMasks, COLOR_WRITE_ALL);
    }

    ChaosVkPass begin(String label) {
        if (this.open) {
            throw new IllegalStateException("ChaosGpu pass '" + this.label + "' is still open while beginning '" + label + "'");
        }
        this.device = this.executor.device();
        this.label = label;
        this.open = true;
        this.retainsTarget = false;
        this.pipeline = null;
        this.indirect = null;
        long submitIndex = this.device.submitIndex();
        if (!this.rendering || submitIndex != this.submit || !ChaosVkHostPass.isSuspended()) resetApplied();
        this.submit = submitIndex;
        return this;
    }

    private void resetApplied() {
        this.appliedPipeline = 0L;
        this.descriptorsDirty = true;
        this.dynamicDirty = true;
        this.verticesBound = false;
        this.executor.markHostRecording();
    }

    private void sync() {
        long current = this.device.submitIndex();
        if (current != this.submit) {
            this.submit = current;
            resetApplied();
        }
    }

    void endRendering() {
        if (!this.rendering) return;
        this.rendering = false;
        KHRDynamicRendering.vkCmdEndRenderingKHR(this.executor.commands());
    }

    private void handBack() {
        if (!ChaosVkHostPass.isSuspended()) release();
    }

    void release() {
        endRendering();
        if (this.wrote) {
            this.wrote = false;
            this.executor.releaseHost(this.executor.commands());
        }
    }

    boolean handOverRendering() {
        if (!this.rendering) return false;
        this.rendering = false;
        this.wrote = false;
        return true;
    }

    private void trackAttachments(ChaosVkRenderTarget renderTarget) {
        int[] drawBuffers = renderTarget.drawBuffers;
        for (int location = 0; location < drawBuffers.length; location++) {
            ChaosVkTexture texture = renderTarget.drawTexture(location);
            if (texture != null) {
                texture.use(ChaosVkDevice.STAGE_COLOR_OUTPUT, ChaosVkDevice.ACCESS_COLOR_READ | ChaosVkDevice.ACCESS_COLOR_WRITE, true);
            }
        }
        if (renderTarget.depth != null) {
            renderTarget.depth.use(ChaosVkDevice.STAGE_FRAGMENT_TESTS, ChaosVkDevice.ACCESS_DEPTH_READ | ChaosVkDevice.ACCESS_DEPTH_WRITE, true);
        }
        this.wrote = true;
    }

    private void trackVertexBuffers() {
        for (int index = 0; index < this.attributeCount; index++) {
            int source = this.attributeSource[index];
            if (source >= 0) {
                this.vertexInput.buffers[source].use(ChaosVkDevice.STAGE_VERTEX_INPUT, ChaosVkDevice.ACCESS_VERTEX_READ, false);
            }
        }
    }

    private void settle(VkCommandBuffer commands) {
        if (this.executor.hasPendingBarrier()) {
            endRendering();
            this.executor.flushBarriers(commands);
        }
    }

    private void beginRendering(ChaosVkRenderTarget renderTarget) {
        if (this.rendering) {
            boolean same = renderTarget == this.renderingTarget && renderTarget.colors == this.renderingColors && renderTarget.drawBuffers == this.renderingDrawBuffers && renderTarget.depth == this.renderingDepth;
            // A cached descriptor target begun again with clears or discards needs a new begin to run them.
            if (same && !renderTarget.hasPendingLoadOps()) return;
            endRendering();
        }
        this.renderingTarget = renderTarget;
        this.renderingColors = renderTarget.colors;
        this.renderingDrawBuffers = renderTarget.drawBuffers;
        this.renderingDepth = renderTarget.depth;
        VkCommandBuffer commands = this.executor.commands();
        try (MemoryStack stack = MemoryStack.stackPush()) {
            int[] drawBuffers = renderTarget.drawBuffers;
            VkRenderingAttachmentInfo.Buffer colors = VkRenderingAttachmentInfo.calloc(drawBuffers.length, stack);
            for (int location = 0; location < drawBuffers.length; location++) {
                ChaosVkTexture texture = renderTarget.drawTexture(location);
                VkRenderingAttachmentInfo color = colors.get(location).sType$Default();
                if (texture != null) {
                    int attachment = drawBuffers[location];
                    int loadOp = renderTarget.colorLoadOp(attachment);
                    color.imageView(texture.levelView(0))
                            .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                            .loadOp(loadOp)
                            .storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE);
                    if (loadOp == VK10.VK_ATTACHMENT_LOAD_OP_CLEAR) {
                        int base = attachment * 4;
                        color.clearValue().color()
                                .int32(0, renderTarget.clearColors[base])
                                .int32(1, renderTarget.clearColors[base + 1])
                                .int32(2, renderTarget.clearColors[base + 2])
                                .int32(3, renderTarget.clearColors[base + 3]);
                    }
                } else {
                    color.loadOp(VK10.VK_ATTACHMENT_LOAD_OP_DONT_CARE).storeOp(VK10.VK_ATTACHMENT_STORE_OP_DONT_CARE);
                }
            }
            VkRenderingInfo renderingInfo = VkRenderingInfo.calloc(stack)
                    .sType$Default()
                    .layerCount(1)
                    .viewMask(0)
                    .pColorAttachments(colors);
            renderingInfo.renderArea().offset().set(0, 0);
            renderingInfo.renderArea().extent().set(renderTarget.width, renderTarget.height);
            if (renderTarget.depth != null) {
                VkRenderingAttachmentInfo depth = VkRenderingAttachmentInfo.calloc(stack)
                        .sType$Default()
                        .imageView(renderTarget.depth.levelView(0))
                        .imageLayout(VK10.VK_IMAGE_LAYOUT_GENERAL)
                        .loadOp(renderTarget.depthLoadOp)
                        .storeOp(VK10.VK_ATTACHMENT_STORE_OP_STORE);
                depth.clearValue().depthStencil().set(renderTarget.clearDepth, 0);
                renderingInfo.pDepthAttachment(depth);
            }
            KHRDynamicRendering.vkCmdBeginRenderingKHR(commands, renderingInfo);
        }
        renderTarget.consumeLoadOps();
        this.rendering = true;
    }

    /**
     * Begins a pass on the executor's cached target for one render pass descriptor. Clears and discards run at once,
     * since a pass without draws never begins rendering otherwise.
     */
    ChaosVkPass begin(String label, ChaosVkRenderTarget renderTarget) {
        begin(label);
        setRenderTarget(renderTarget);
        if (renderTarget.hasPendingLoadOps()) {
            sync();
            VkCommandBuffer commands = this.executor.commands();
            trackAttachments(renderTarget);
            settle(commands);
            beginRendering(renderTarget);
        }
        return this;
    }

    @Override
    public void setPipeline(ChaosGpuPipeline pipeline) {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countPipelineBind();
        if (pipeline == null) {
            this.pipeline = null;
            return;
        }
        ChaosVkPipeline vkPipeline = ChaosVkExecutor.vk(pipeline);
        if (vkPipeline != this.pipeline) {
            this.pipeline = vkPipeline;
            this.descriptorsDirty = true;
        }
        if (vkPipeline.renderState != null) applyRenderState(vkPipeline.renderState);
    }

    @Override
    public void restorePipeline() {
        handBack();
        resetApplied();
    }

    @Override
    public void setRenderState(ChaosGpuRenderState state) {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countRenderStateChange();
        applyRenderState(state);
    }

    private void applyRenderState(ChaosGpuRenderState state) {
        if (state.has(ChaosGpuRenderState.CULL)) this.cullMode = VK10.VK_CULL_MODE_BACK_BIT;
        if (state.has(ChaosGpuRenderState.CULL_MODE)) {
            this.cullMode = switch (state.cullMode()) {
                case NONE -> VK10.VK_CULL_MODE_NONE;
                case BACK -> VK10.VK_CULL_MODE_BACK_BIT;
                case FRONT -> VK10.VK_CULL_MODE_FRONT_BIT;
            };
        }
        if (state.has(ChaosGpuRenderState.COLOR_WRITE)) {
            Arrays.fill(this.colorMasks, state.colorWriteEnabled() ? COLOR_WRITE_ALL : 0);
        }
        if (state.has(ChaosGpuRenderState.COLOR_MASKS)) {
            for (int attachment = 0; attachment < ChaosGpuRenderState.MAX_ATTACHMENTS; attachment++) {
                this.colorMasks[attachment] = state.colorMask(attachment);
            }
        }
        if (state.has(ChaosGpuRenderState.DEPTH_WRITE)) this.depthWrite = state.depthWriteEnabled();
        if (state.has(ChaosGpuRenderState.DEPTH_TEST_LEQUAL)) {
            this.depthTest = true;
            this.depthCompare = VK10.VK_COMPARE_OP_LESS_OR_EQUAL;
        }
        if (state.has(ChaosGpuRenderState.DEPTH_TEST)) {
            boolean writesDepth = state.has(ChaosGpuRenderState.DEPTH_WRITE) && state.depthWriteEnabled();
            if (state.depthCompare() == ChaosGpuCompare.ALWAYS && !writesDepth) {
                this.depthTest = false;
            } else {
                this.depthTest = true;
                this.depthCompare = state.depthCompare().ordinal();
            }
        }
        if (state.has(ChaosGpuRenderState.BLEND)) applyBlend(state);
        if (state.has(ChaosGpuRenderState.POLYGON_OFFSET)) {
            this.biasFactor = state.offsetFactor();
            this.biasUnits = state.offsetUnits();
            this.biasEnabled = this.biasFactor != 0.0f || this.biasUnits != 0.0f;
        }
        if (state.has(ChaosGpuRenderState.VIEWPORT)) {
            setViewport(state.viewportX(), state.viewportY(), state.viewportWidth(), state.viewportHeight());
        }
        if (state.has(ChaosGpuRenderState.SCISSOR)) {
            this.scissorEnabled = state.scissorEnabled();
            if (this.scissorEnabled) {
                this.scissorX = state.scissorX();
                this.scissorY = state.scissorY();
                this.scissorWidth = state.scissorWidth();
                this.scissorHeight = state.scissorHeight();
            }
        }
        this.variant = null;
        this.dynamicDirty = true;
    }

    private void applyBlend(ChaosGpuRenderState state) {
        if (!state.hasAttachmentBlends()) {
            Arrays.fill(this.blends, pack(state.blend()));
            return;
        }
        for (int attachment = 0; attachment < ChaosGpuRenderState.MAX_ATTACHMENTS; attachment++) {
            this.blends[attachment] = pack(state.blend(attachment));
        }
    }

    private static int pack(ChaosGpuBlend blend) {
        if (!blend.enabled()) return 0;
        return factor(blend.srcRgb()) | factor(blend.dstRgb()) << 8 | factor(blend.srcAlpha()) << 16 | factor(blend.dstAlpha()) << 24;
    }

    private static int factor(ChaosGpuBlend.Factor factor) {
        return switch (factor) {
            case ZERO -> VK10.VK_BLEND_FACTOR_ZERO;
            case ONE -> VK10.VK_BLEND_FACTOR_ONE;
            case SRC_COLOR -> VK10.VK_BLEND_FACTOR_SRC_COLOR;
            case ONE_MINUS_SRC_COLOR -> VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_COLOR;
            case DST_COLOR -> VK10.VK_BLEND_FACTOR_DST_COLOR;
            case ONE_MINUS_DST_COLOR -> VK10.VK_BLEND_FACTOR_ONE_MINUS_DST_COLOR;
            case SRC_ALPHA -> VK10.VK_BLEND_FACTOR_SRC_ALPHA;
            case ONE_MINUS_SRC_ALPHA -> VK10.VK_BLEND_FACTOR_ONE_MINUS_SRC_ALPHA;
            case DST_ALPHA -> VK10.VK_BLEND_FACTOR_DST_ALPHA;
            case ONE_MINUS_DST_ALPHA -> VK10.VK_BLEND_FACTOR_ONE_MINUS_DST_ALPHA;
            case SRC_ALPHA_SATURATE -> VK10.VK_BLEND_FACTOR_SRC_ALPHA_SATURATE;
        };
    }

    private void setViewport(int x, int y, int width, int height) {
        if (x == this.viewportX && y == this.viewportY && width == this.viewportWidth && height == this.viewportHeight) {
            return;
        }
        this.viewportX = x;
        this.viewportY = y;
        this.viewportWidth = width;
        this.viewportHeight = height;
        this.dynamicDirty = true;
    }

    @Override
    public void retainRenderTarget() {
        this.retainsTarget = true;
    }

    @Override
    public void retainVertexInput() {
    }

    @Override
    public void setRenderTarget(ChaosGpuRenderTarget renderTarget) {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countTargetBind();
        if (renderTarget == null) {
            if (this.retainsTarget) {
                throw new IllegalStateException("ChaosGpu pass '" + this.label + "' retains its target and has no host framebuffer to rebind");
            }
            endRendering();
            this.target = null;
            return;
        }
        ChaosVkRenderTarget vkTarget = ChaosVkExecutor.vk(renderTarget);
        if (vkTarget != this.target) {
            endRendering();
            this.target = vkTarget;
        }
        setViewport(0, 0, vkTarget.width, vkTarget.height);
        this.dynamicDirty = true;
    }

    @Override
    public void setDrawBuffers(int[] attachments) {
        ChaosVkRenderTarget renderTarget = requireTarget();
        if (Arrays.equals(renderTarget.drawBuffers, attachments)) return;
        endRendering();
        renderTarget.drawBuffers = attachments.clone();
    }

    private ChaosVkRenderTarget requireTarget() {
        if (this.target == null) {
            ChaosVkRenderTarget main = ChaosVkExecutor.vk(this.executor.mainRenderTarget());
            this.target = main;
            setViewport(0, 0, main.width, main.height);
            this.dynamicDirty = true;
        }
        return this.target;
    }

    private ChaosVkPipeline requirePipeline() {
        if (this.pipeline == null) {
            throw new IllegalStateException("ChaosGpu pass '" + this.label + "' has no pipeline bound");
        }
        return this.pipeline;
    }

    @Override
    public void setVertexInput(ChaosGpuVertexInput input) {
        this.vertexInput = input == null ? null : ChaosVkExecutor.vk(input);
        Arrays.fill(this.detached, false);
        this.variant = null;
    }

    @Override
    public void constantIntegerAttribute(int location, int x, int y) {
        setConstant(location, 2, x, y, 0);
    }

    @Override
    public void constantIntegerAttribute(int location, int x, int y, int z) {
        setConstant(location, 3, x, y, z);
    }

    private void setConstant(int location, int components, int x, int y, int z) {
        this.detached[location] = true;
        this.constantComponents[location] = components;
        this.constantValues[location * 3] = x;
        this.constantValues[location * 3 + 1] = y;
        this.constantValues[location * 3 + 2] = z;
        this.constantSlices[location] = null;
        this.variant = null;
    }

    @Override
    public void disableAttribute(int location) {
        this.detached[location] = true;
        this.constantComponents[location] = 0;
        this.variant = null;
    }

    @Override
    public void setIndirectBuffer(ChaosGpuBuffer buffer) {
        this.indirect = buffer == null ? null : ChaosVkExecutor.vk(buffer);
    }

    @Override
    public void rasterizerDiscard(boolean enabled) {
        this.discard = enabled;
        this.variant = null;
    }

    @Override
    public void drawFullscreen() {
        countDraw();
        VK10.vkCmdDraw(prepareDraw(VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST, true), 3, 1, 0, 0);
    }

    @Override
    public void draw(ChaosGpuPrimitive primitive, int first, int count) {
        countDraw();
        VK10.vkCmdDraw(prepareDraw(topology(primitive), false), count, 1, first, 0);
    }

    @Override
    public void drawInstanced(ChaosGpuPrimitive primitive, int first, int count, int instances) {
        countDraw();
        VK10.vkCmdDraw(prepareDraw(topology(primitive), false), count, instances, first, 0);
    }

    @Override
    public void drawIndexed(ChaosGpuPrimitive primitive, ChaosGpuBuffer indices, boolean wideIndices, int indexCount, int instanceCount, int firstIndex, int baseVertex) {
        countDraw();
        VK10.vkCmdDrawIndexed(prepareIndexedDraw(primitive, indices, wideIndices), indexCount, instanceCount, firstIndex, baseVertex, 0);
    }

    @Override
    public void multiDrawIndexed(ChaosGpuPrimitive primitive, ChaosGpuBuffer indices, boolean wideIndices, long commands, int drawCount) {
        countDraw();
        VkCommandBuffer commandBuffer = prepareIndexedDraw(primitive, indices, wideIndices);
        if (commandBuffer.getCapabilities().vkCmdDrawMultiIndexedEXT != 0L) {
            EXTMultiDraw.nvkCmdDrawMultiIndexedEXT(commandBuffer, drawCount, commands, 1, 0, VkMultiDrawIndexedInfoEXT.SIZEOF, 0L);
            return;
        }
        for (int draw = 0; draw < drawCount; draw++) {
            long command = commands + (long) draw * VkMultiDrawIndexedInfoEXT.SIZEOF;
            VK10.vkCmdDrawIndexed(commandBuffer, VkMultiDrawIndexedInfoEXT.nindexCount(command), 1, VkMultiDrawIndexedInfoEXT.nfirstIndex(command), VkMultiDrawIndexedInfoEXT.nvertexOffset(command), 0);
        }
    }

    @Override
    public void multiDrawIndexedIndirect(ChaosGpuPrimitive primitive, ChaosGpuBuffer indices, boolean wideIndices, long commands, int drawCount) {
        countDraw();
        GpuBufferSlice slice = this.executor.uploadIndirect(commands, (long) drawCount * VkDrawIndexedIndirectCommand.SIZEOF);
        VK10.vkCmdDrawIndexedIndirect(prepareIndexedDraw(primitive, indices, wideIndices), ChaosVkExecutor.handle(slice), slice.offset(), drawCount, VkDrawIndexedIndirectCommand.SIZEOF);
    }

    @Override
    public void drawIndexedIndirect(ChaosGpuPrimitive primitive, ChaosGpuBuffer indices, boolean wideIndices, ChaosGpuBuffer commands, long byteOffset, int drawCount) {
        countDraw();
        ChaosVkBuffer commandBuffer = ChaosVkExecutor.vk(commands);
        commandBuffer.use(ChaosVkDevice.STAGE_DRAW_INDIRECT, ChaosVkDevice.ACCESS_INDIRECT_READ, false);
        VK10.vkCmdDrawIndexedIndirect(prepareIndexedDraw(primitive, indices, wideIndices), commandBuffer.handle, byteOffset, drawCount, VkDrawIndexedIndirectCommand.SIZEOF);
    }

    private VkCommandBuffer prepareIndexedDraw(ChaosGpuPrimitive primitive, ChaosGpuBuffer indices, boolean wideIndices) {
        ChaosVkBuffer buffer = ChaosVkExecutor.vk(indices);
        buffer.use(ChaosVkDevice.STAGE_VERTEX_INPUT, ChaosVkDevice.ACCESS_INDEX_READ, false);
        VkCommandBuffer commands = prepareDraw(topology(primitive), false);
        VK10.vkCmdBindIndexBuffer(commands, buffer.handle, 0L, wideIndices ? VK10.VK_INDEX_TYPE_UINT32 : VK10.VK_INDEX_TYPE_UINT16);
        return commands;
    }

    @Override
    public void drawIndexedIndirect(long byteOffset) {
        countDraw();
        VkCommandBuffer commands = prepareIndexedDraw();
        VK10.vkCmdDrawIndexedIndirect(commands, this.indirect.handle, byteOffset, 1, 0);
    }

    @Override
    public void multiDrawIndexedIndirect(long byteOffset, int drawCount, int stride) {
        countDraw();
        VkCommandBuffer commands = prepareIndexedDraw();
        VK10.vkCmdDrawIndexedIndirect(commands, this.indirect.handle, byteOffset, drawCount, stride);
    }

    private VkCommandBuffer prepareIndexedDraw() {
        this.vertexInput.indices.use(ChaosVkDevice.STAGE_VERTEX_INPUT, ChaosVkDevice.ACCESS_INDEX_READ, false);
        this.indirect.use(ChaosVkDevice.STAGE_DRAW_INDIRECT, ChaosVkDevice.ACCESS_INDIRECT_READ, false);
        VkCommandBuffer commands = prepareDraw(VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST, false);
        VK10.vkCmdBindIndexBuffer(commands, this.vertexInput.indices.handle, 0L, VK10.VK_INDEX_TYPE_UINT32);
        return commands;
    }

    @Override
    public void beginFeedback(ChaosGpuPrimitive primitive) {
        throw new UnsupportedOperationException("Vulkan does not provide transform feedback");
    }

    @Override
    public void endFeedback() {
        throw new UnsupportedOperationException("Vulkan does not provide transform feedback");
    }

    private static int topology(ChaosGpuPrimitive primitive) {
        return switch (primitive) {
            case POINTS -> VK10.VK_PRIMITIVE_TOPOLOGY_POINT_LIST;
            case LINES -> VK10.VK_PRIMITIVE_TOPOLOGY_LINE_LIST;
            case LINE_STRIP -> VK10.VK_PRIMITIVE_TOPOLOGY_LINE_STRIP;
            case TRIANGLES -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_LIST;
            case TRIANGLE_STRIP -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_STRIP;
            case TRIANGLE_FAN -> VK10.VK_PRIMITIVE_TOPOLOGY_TRIANGLE_FAN;
        };
    }

    private void countDraw() {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countDraw();
    }

    private void countDispatch() {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countDispatch();
    }

    private VkCommandBuffer prepareDraw(int topology, boolean fullscreen) {
        ChaosVkPipeline current = requirePipeline();
        if (current.compute) {
            throw new IllegalStateException("ChaosGpu pass '" + this.label + "' draws with compute pipeline '" + current.label + "'");
        }
        ChaosVkRenderTarget renderTarget = requireTarget();
        sync();
        VkCommandBuffer commands = this.executor.commands();
        ChaosVkPipeline.Variant selected = variant(current, renderTarget, topology, fullscreen);
        bindDescriptors(commands, current, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS);
        trackVertexBuffers();
        trackAttachments(renderTarget);
        settle(commands);
        beginRendering(renderTarget);
        long pipelineHandle = current.graphics(selected);
        if (pipelineHandle != this.appliedPipeline) {
            VK10.vkCmdBindPipeline(commands, VK10.VK_PIPELINE_BIND_POINT_GRAPHICS, pipelineHandle);
            this.appliedPipeline = pipelineHandle;
        }
        applyDynamicState(commands, renderTarget);
        bindVertexBuffers(commands);
        return commands;
    }

    private void applyDynamicState(VkCommandBuffer commands, ChaosVkRenderTarget renderTarget) {
        if (!this.dynamicDirty) return;
        this.dynamicDirty = false;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            VkViewport.Buffer viewport = VkViewport.calloc(1, stack)
                    .x(this.viewportX)
                    .y(this.viewportY)
                    .width(this.viewportWidth)
                    .height(this.viewportHeight)
                    .minDepth(0.0f)
                    .maxDepth(1.0f);
            VK10.vkCmdSetViewport(commands, 0, viewport);
            VkRect2D.Buffer scissor = VkRect2D.calloc(1, stack);
            if (this.scissorEnabled) {
                scissor.offset().set(this.scissorX, this.scissorY);
                scissor.extent().set(this.scissorWidth, this.scissorHeight);
            } else {
                scissor.extent().set(renderTarget.width, renderTarget.height);
            }
            VK10.vkCmdSetScissor(commands, 0, scissor);
        }
        if (this.biasEnabled) {
            float sign = renderTarget.depth != null && !renderTarget.depth.owned ? -1.0f : 1.0f;
            VK10.vkCmdSetDepthBias(commands, this.biasUnits * sign, 0.0f, this.biasFactor * sign);
        }
    }

    private ChaosVkPipeline.Variant variant(ChaosVkPipeline current, ChaosVkRenderTarget renderTarget, int topology, boolean fullscreen) {
        if (this.variant != null && this.variantPipeline == current && this.variantTarget == renderTarget && this.variantDrawBuffers == renderTarget.drawBuffers && this.variantDepth == renderTarget.depth && this.variantTopology == topology && this.variantFullscreen == fullscreen) {
            return this.variant;
        }
        int[] drawBuffers = renderTarget.drawBuffers;
        ChaosVkTexture depth = renderTarget.depth;
        boolean reversed = depth != null && !depth.owned;
        int colorCount = drawBuffers.length;
        int count = collectAttributes(current, fullscreen);
        int length = ChaosVkPipeline.KEY_HEADER + colorCount * 3 + 2 + count * 5;
        if (this.variantKey.length < length) this.variantKey = new int[length];
        int[] key = this.variantKey;
        key[ChaosVkPipeline.KEY_TOPOLOGY] = topology;
        key[ChaosVkPipeline.KEY_CULL] = this.cullMode;
        key[ChaosVkPipeline.KEY_DEPTH_TEST] = this.depthTest ? 1 : 0;
        key[ChaosVkPipeline.KEY_DEPTH_COMPARE] = reversed ? mirror(this.depthCompare) : this.depthCompare;
        key[ChaosVkPipeline.KEY_DEPTH_WRITE] = this.depthWrite ? 1 : 0;
        key[ChaosVkPipeline.KEY_DEPTH_BIAS] = this.biasEnabled ? 1 : 0;
        key[ChaosVkPipeline.KEY_DISCARD] = this.discard ? 1 : 0;
        key[ChaosVkPipeline.KEY_DEPTH_FORMAT] = depth == null ? VK10.VK_FORMAT_UNDEFINED : depth.vkFormat;
        key[ChaosVkPipeline.KEY_COLOR_COUNT] = colorCount;
        key[ChaosVkPipeline.KEY_REVERSED_Z] = reversed ? 1 : 0;
        for (int location = 0; location < colorCount; location++) {
            ChaosVkTexture texture = renderTarget.drawTexture(location);
            int base = ChaosVkPipeline.KEY_HEADER + location * 3;
            key[base] = texture == null ? VK10.VK_FORMAT_UNDEFINED : texture.vkFormat;
            key[base + 1] = texture == null ? 0 : this.blends[location];
            key[base + 2] = texture == null ? 0 : texture.opaqueAlpha ? this.colorMasks[location] & ~VK10.VK_COLOR_COMPONENT_A_BIT : this.colorMasks[location];
        }
        int cursor = ChaosVkPipeline.KEY_HEADER + colorCount * 3;
        key[cursor++] = count;
        for (int index = 0; index < count; index++) {
            key[cursor++] = this.attributeStride[index];
            key[cursor++] = this.attributeDivisor[index];
        }
        key[cursor++] = count;
        for (int index = 0; index < count; index++) {
            key[cursor++] = this.attributeLocation[index];
            key[cursor++] = index;
            key[cursor++] = this.attributeFormat[index];
        }
        this.attributeCount = count;
        this.variant = current.variant(key, length);
        this.variantPipeline = current;
        this.variantTarget = renderTarget;
        this.variantDrawBuffers = drawBuffers;
        this.variantDepth = depth;
        this.variantTopology = topology;
        this.variantFullscreen = fullscreen;
        return this.variant;
    }

    private static int mirror(int compare) {
        return switch (compare) {
            case VK10.VK_COMPARE_OP_LESS -> VK10.VK_COMPARE_OP_GREATER;
            case VK10.VK_COMPARE_OP_GREATER -> VK10.VK_COMPARE_OP_LESS;
            case VK10.VK_COMPARE_OP_LESS_OR_EQUAL -> VK10.VK_COMPARE_OP_GREATER_OR_EQUAL;
            case VK10.VK_COMPARE_OP_GREATER_OR_EQUAL -> VK10.VK_COMPARE_OP_LESS_OR_EQUAL;
            default -> compare;
        };
    }

    private int collectAttributes(ChaosVkPipeline current, boolean fullscreen) {
        ChaosVkVertexInput input = fullscreen ? null : this.vertexInput;
        int count = 0;
        for (ChaosVkSpirv.Interface attribute : current.vertexInputs) {
            for (int location = attribute.location(); location < attribute.location() + attribute.locations(); location++) {
                int source = input == null || this.detached[location] ? -1 : input.find(location);
                this.attributeLocation[count] = location;
                if (source >= 0) {
                    this.attributeSource[count] = source;
                    this.attributeStride[count] = input.strides[source];
                    this.attributeDivisor[count] = input.divisors[source];
                    this.attributeFormat[count] = input.formats[source];
                } else if (this.constantComponents[location] != 0) {
                    this.attributeSource[count] = SOURCE_CONSTANT;
                    this.attributeStride[count] = 0;
                    this.attributeDivisor[count] = 0;
                    this.attributeFormat[count] = INT_FORMATS[this.constantComponents[location] - 1];
                } else {
                    this.attributeSource[count] = SOURCE_ZERO;
                    this.attributeStride[count] = 0;
                    this.attributeDivisor[count] = 0;
                    this.attributeFormat[count] = zeroFormat(attribute);
                }
                count++;
            }
        }
        return count;
    }

    private static int zeroFormat(ChaosVkSpirv.Interface attribute) {
        int index = Math.clamp(attribute.components(), 1, 4) - 1;
        return switch (attribute.scalar()) {
            case FLOAT -> FLOAT_FORMATS[index];
            case INT -> INT_FORMATS[index];
            case UINT -> UINT_FORMATS[index];
        };
    }

    private void bindVertexBuffers(VkCommandBuffer commands) {
        int count = this.attributeCount;
        if (count == 0) return;
        boolean changed = !this.verticesBound || this.boundVertexCount != count;
        this.vertexBuffers.limit(MAX_LOCATIONS);
        this.vertexOffsets.limit(MAX_LOCATIONS);
        for (int index = 0; index < count; index++) {
            int source = this.attributeSource[index];
            long buffer;
            long offset;
            if (source >= 0) {
                buffer = this.vertexInput.buffers[source].handle;
                offset = this.vertexInput.offsets[source];
            } else {
                GpuBufferSlice slice = source == SOURCE_CONSTANT ? constantSlice(this.attributeLocation[index]) : zeroSlice();
                buffer = ChaosVkExecutor.handle(slice);
                offset = slice.offset();
            }
            changed |= this.vertexBuffers.get(index) != buffer || this.vertexOffsets.get(index) != offset;
            this.vertexBuffers.put(index, buffer);
            this.vertexOffsets.put(index, offset);
        }
        if (!changed) return;
        this.vertexBuffers.limit(count);
        this.vertexOffsets.limit(count);
        VK10.vkCmdBindVertexBuffers(commands, 0, this.vertexBuffers, this.vertexOffsets);
        this.boundVertexCount = count;
        this.verticesBound = true;
    }

    private GpuBufferSlice constantSlice(int location) {
        GpuBufferSlice slice = this.constantSlices[location];
        if (slice == null || this.constantSubmits[location] != this.submit) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                ByteBuffer values = stack.calloc(16);
                values.putInt(0, this.constantValues[location * 3]).putInt(4, this.constantValues[location * 3 + 1]).putInt(8, this.constantValues[location * 3 + 2]);
                slice = this.executor.uploadVertex(values);
            }
            this.constantSlices[location] = slice;
            this.constantSubmits[location] = this.submit;
        }
        return slice;
    }

    private GpuBufferSlice zeroSlice() {
        if (this.zeroSlice == null || this.zeroSubmit != this.submit) {
            try (MemoryStack stack = MemoryStack.stackPush()) {
                this.zeroSlice = this.executor.uploadVertex(stack.calloc(16));
            }
            this.zeroSubmit = this.submit;
        }
        return this.zeroSlice;
    }

    @Override
    public void dispatch(int groupsX, int groupsY, int groupsZ) {
        countDispatch();
        VK10.vkCmdDispatch(prepareDispatch(), groupsX, groupsY, groupsZ);
    }

    @Override
    public void dispatchIndirect(ChaosGpuBuffer buffer, long byteOffset) {
        countDispatch();
        ChaosVkBuffer argument = ChaosVkExecutor.vk(buffer);
        argument.use(ChaosVkDevice.STAGE_DRAW_INDIRECT, ChaosVkDevice.ACCESS_INDIRECT_READ, false);
        VK10.vkCmdDispatchIndirect(prepareDispatch(), argument.handle, byteOffset);
    }

    private VkCommandBuffer prepareDispatch() {
        ChaosVkPipeline current = requirePipeline();
        if (!current.compute) {
            throw new IllegalStateException("ChaosGpu pass '" + this.label + "' dispatches graphics pipeline '" + current.label + "'");
        }
        endRendering();
        sync();
        VkCommandBuffer commands = this.executor.commands();
        if (current.computePipeline != this.appliedPipeline) {
            VK10.vkCmdBindPipeline(commands, VK10.VK_PIPELINE_BIND_POINT_COMPUTE, current.computePipeline);
            this.appliedPipeline = current.computePipeline;
        }
        bindDescriptors(commands, current, VK10.VK_PIPELINE_BIND_POINT_COMPUTE);
        this.executor.flushBarriers(commands);
        return commands;
    }

    @Override
    public void bind(ChaosGpuBindings bindings) {
        ChaosGpuCommandCounter counter = this.executor.commandCounter;
        if (counter != null) counter.countResourceBinds(bindings.size());
        this.executor.applyBindings(bindings);
    }

    @Override
    public void uniformInt(int slot, int value) {
        this.descriptorsDirty |= requirePipeline().putInt(slot, 0, value);
    }

    @Override
    public void uniformInt2(int slot, int x, int y) {
        ChaosVkPipeline current = requirePipeline();
        current.putInt(slot, 0, x);
        current.putInt(slot, 1, y);
    }

    @Override
    public void uniformInt3(int slot, int x, int y, int z) {
        ChaosVkPipeline current = requirePipeline();
        current.putInt(slot, 0, x);
        current.putInt(slot, 1, y);
        current.putInt(slot, 2, z);
    }

    @Override
    public void uniformFloat(int slot, float value) {
        requirePipeline().putFloat(slot, 0, value);
    }

    @Override
    public void uniformFloat2(int slot, float x, float y) {
        ChaosVkPipeline current = requirePipeline();
        current.putFloat(slot, 0, x);
        current.putFloat(slot, 1, y);
    }

    @Override
    public void uniformFloat3(int slot, float x, float y, float z) {
        ChaosVkPipeline current = requirePipeline();
        current.putFloat(slot, 0, x);
        current.putFloat(slot, 1, y);
        current.putFloat(slot, 2, z);
    }

    @Override
    public void uniformFloat4(int slot, float x, float y, float z, float w) {
        ChaosVkPipeline current = requirePipeline();
        current.putFloat(slot, 0, x);
        current.putFloat(slot, 1, y);
        current.putFloat(slot, 2, z);
        current.putFloat(slot, 3, w);
    }

    @Override
    public void uniformFloat4Array(int slot, FloatBuffer values) {
        requirePipeline().putFloats(slot, values, 4);
    }

    @Override
    public void uniformMatrix4(int slot, Matrix4fc matrix) {
        try (MemoryStack stack = MemoryStack.stackPush()) {
            requirePipeline().putFloats(slot, matrix.get(stack.mallocFloat(16)), 16);
        }
    }

    @Override
    public void uniformMatrix4(int slot, FloatBuffer matrix) {
        requirePipeline().putFloats(slot, matrix, 16);
    }

    @Override
    public void uniformBlock(String name, int binding, ChaosGpuBuffer buffer, long offset, long size) {
        if (this.pipeline != null) this.pipeline.bindBlock(name, binding);
        this.executor.bindUniformBuffer(binding, buffer == null ? null : ChaosVkExecutor.vk(buffer), offset, size);
        this.executor.bindingEpoch++;
        this.descriptorsDirty = true;
    }

    @Override
    public void barrier(int barriers) {
        this.executor.barrier(barriers);
    }

    @Override
    public void close() {
        if (!this.open) return;
        handBack();
        this.executor.releaseSamplers();
        this.open = false;
        if (!this.retainsTarget) this.target = null;
    }

    private void bindDescriptors(VkCommandBuffer commands, ChaosVkPipeline current, int bindPoint) {
        boolean blocksStale = current.blocksDirty || current.blockSubmit != this.submit;
        if (!this.descriptorsDirty && this.descriptorEpoch == this.executor.bindingEpoch && !blocksStale) {
            for (int index = 0; index < this.usedCount; index++) {
                this.usedResources[index].use(this.usedStages[index], this.usedAccess[index], this.usedWrites[index]);
            }
            this.wrote |= this.usesWrites;
            return;
        }
        if (blocksStale) uploadBlocks(current);
        this.descriptorsDirty = false;
        this.descriptorEpoch = this.executor.bindingEpoch;
        this.usedCount = 0;
        this.usesWrites = false;
        ChaosVkPipeline.Binding[] bindings = current.bindings;
        if (bindings.length == 0) return;
        try (MemoryStack stack = MemoryStack.stackPush()) {
            long writes = stack.ncalloc(VkWriteDescriptorSet.ALIGNOF, bindings.length, VkWriteDescriptorSet.SIZEOF);
            long set = current.pushed ? 0L : allocateSet(stack, current.setLayout);
            for (int index = 0; index < bindings.length; index++) {
                ChaosVkPipeline.Binding binding = bindings[index];
                long write = writes + (long) index * VkWriteDescriptorSet.SIZEOF;
                VkWriteDescriptorSet.nsType(write, VK10.VK_STRUCTURE_TYPE_WRITE_DESCRIPTOR_SET);
                VkWriteDescriptorSet.ndstSet(write, set);
                VkWriteDescriptorSet.ndstBinding(write, index);
                VkWriteDescriptorSet.ndescriptorCount(write, binding.count);
                VkWriteDescriptorSet.ndescriptorType(write, binding.kind.descriptorType);
                switch (binding.kind) {
                    case SAMPLED -> MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PIMAGEINFO, sampledImages(stack, binding));
                    case STORAGE_IMAGE -> MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PIMAGEINFO, storageImages(stack, binding));
                    case TEXEL_BUFFER -> MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PTEXELBUFFERVIEW, texelBuffers(stack, binding, false));
                    case STORAGE_TEXEL_BUFFER -> MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PTEXELBUFFERVIEW, texelBuffers(stack, binding, true));
                    case UNIFORM_BUFFER -> MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PBUFFERINFO, buffers(stack, binding, this.executor.uniformBuffers, true));
                    case STORAGE_BUFFER -> MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PBUFFERINFO, buffers(stack, binding, this.executor.storageBuffers, false));
                    case DEFAULT_BLOCK -> MemoryUtil.memPutAddress(write + VkWriteDescriptorSet.PBUFFERINFO, block(stack, current, binding.block));
                }
            }
            this.wrote |= this.usesWrites;
            if (current.pushed) {
                KHRPushDescriptor.nvkCmdPushDescriptorSetKHR(commands, bindPoint, current.layout, 0, bindings.length, writes);
            } else {
                VK10.nvkUpdateDescriptorSets(this.device.vk, bindings.length, writes, 0, MemoryUtil.NULL);
                VK10.nvkCmdBindDescriptorSets(commands, bindPoint, current.layout, 0, 1, stack.nlong(set), 0, MemoryUtil.NULL);
            }
        }
    }

    private void track(ChaosVkResource resource, long stages, long access, boolean write) {
        if (this.usedCount == this.usedResources.length) {
            int size = this.usedCount * 2;
            this.usedResources = Arrays.copyOf(this.usedResources, size);
            this.usedStages = Arrays.copyOf(this.usedStages, size);
            this.usedAccess = Arrays.copyOf(this.usedAccess, size);
            this.usedWrites = Arrays.copyOf(this.usedWrites, size);
        }
        int index = this.usedCount++;
        this.usedResources[index] = resource;
        this.usedStages[index] = stages;
        this.usedAccess[index] = access;
        this.usedWrites[index] = write;
        this.usesWrites |= write;
        resource.use(stages, access, write);
    }

    private void uploadBlocks(ChaosVkPipeline current) {
        current.blocksDirty = false;
        current.blockSubmit = this.submit;
        if (current.blockList.isEmpty()) return;
        long alignment = this.device.uniformAlignment;
        GpuBufferSlice slice = this.executor.uploadBlocks(current.blockList);
        long packed = 0L;
        for (int stage = 0; stage < current.blocks.length; stage++) {
            ByteBuffer block = current.blocks[stage];
            if (block != null) {
                packed = (packed + alignment - 1L) / alignment * alignment;
                current.blockOffsets[stage] = slice.offset() + packed;
                packed += block.capacity();
            }
        }
        current.blockBuffer = ChaosVkExecutor.handle(slice);
    }

    private static int kind(ChaosVkPipeline.Binding binding) {
        if (binding.dim == ChaosVkSpirv.DIM_1D) return ChaosVkExecutor.KIND_1D;
        if (binding.dim == ChaosVkSpirv.DIM_3D) return ChaosVkExecutor.KIND_3D;
        if (binding.dim == ChaosVkSpirv.DIM_CUBE) return ChaosVkExecutor.KIND_CUBE;
        return binding.arrayed ? ChaosVkExecutor.KIND_2D_ARRAY : ChaosVkExecutor.KIND_2D;
    }

    private static boolean usable(ChaosVkTexture texture, int type) {
        return texture != null && !texture.isClosed() && texture.view != 0L && (texture.foreign == null || !texture.foreign.isClosed()) && (texture.type == ChaosVkTexture.TYPE_BUFFER) == (type == ChaosVkTexture.TYPE_BUFFER);
    }

    private long sampledImages(MemoryStack stack, ChaosVkPipeline.Binding binding) {
        int kind = kind(binding);
        long infos = stack.ncalloc(VkDescriptorImageInfo.ALIGNOF, binding.count, VkDescriptorImageInfo.SIZEOF);
        for (int element = 0; element < binding.count; element++) {
            int unit = binding.slot + element;
            ChaosVkTexture texture = unit < 0 ? null : this.executor.textures[unit * ChaosVkExecutor.KINDS + kind];
            if (usable(texture, ChaosVkTexture.TYPE_2D)) {
                track(texture, binding.stage, ChaosVkDevice.ACCESS_SHADER_READ, false);
            } else {
                texture = this.executor.fallbackTexture(kind, binding.scalar);
            }
            long info = infos + (long) element * VkDescriptorImageInfo.SIZEOF;
            ChaosVkSampler samplerObject = unit < 0 ? null : this.executor.samplerObjects[unit];
            long sampler;
            if (samplerObject != null && !samplerObject.isClosed()) sampler = samplerObject.handle(!texture.owned && texture.isDepth(), binding.compares);
            else sampler = texture.isDepth() ? this.executor.compareSampler(texture, binding.compares) : texture.sampler;
            VkDescriptorImageInfo.nsampler(info, sampler);
            VkDescriptorImageInfo.nimageView(info, texture.sampledView);
            VkDescriptorImageInfo.nimageLayout(info, VK10.VK_IMAGE_LAYOUT_GENERAL);
        }
        return infos;
    }

    private long storageImages(MemoryStack stack, ChaosVkPipeline.Binding binding) {
        long infos = stack.ncalloc(VkDescriptorImageInfo.ALIGNOF, binding.count, VkDescriptorImageInfo.SIZEOF);
        long access = binding.writes ? ChaosVkDevice.ACCESS_SHADER_READ | ChaosVkDevice.ACCESS_SHADER_WRITE : ChaosVkDevice.ACCESS_SHADER_READ;
        for (int element = 0; element < binding.count; element++) {
            int unit = binding.slot + element;
            ChaosVkTexture texture = unit < 0 ? null : this.executor.images[unit];
            long view;
            if (usable(texture, ChaosVkTexture.TYPE_2D)) {
                track(texture, binding.stage, access, binding.writes);
                view = texture.levelView(this.executor.imageLevels[unit]);
            } else {
                view = this.executor.fallbackTexture(kind(binding), binding.scalar).view;
            }
            long info = infos + (long) element * VkDescriptorImageInfo.SIZEOF;
            VkDescriptorImageInfo.nimageView(info, view);
            VkDescriptorImageInfo.nimageLayout(info, VK10.VK_IMAGE_LAYOUT_GENERAL);
        }
        return infos;
    }

    private long texelBuffers(MemoryStack stack, ChaosVkPipeline.Binding binding, boolean storage) {
        long views = stack.nmalloc(Long.BYTES, binding.count * Long.BYTES);
        boolean write = storage && binding.writes;
        long access = write ? ChaosVkDevice.ACCESS_SHADER_READ | ChaosVkDevice.ACCESS_SHADER_WRITE : ChaosVkDevice.ACCESS_SHADER_READ;
        for (int element = 0; element < binding.count; element++) {
            int unit = binding.slot + element;
            ChaosVkTexture texture;
            if (unit < 0) texture = null;
            else if (storage) texture = this.executor.images[unit];
            else texture = this.executor.textures[unit * ChaosVkExecutor.KINDS + ChaosVkExecutor.KIND_BUFFER];
            if (usable(texture, ChaosVkTexture.TYPE_BUFFER)) track(texture.syncTarget(), binding.stage, access, write);
            else texture = this.executor.fallbackTexelBuffer(binding.scalar);
            MemoryUtil.memPutLong(views + (long) element * Long.BYTES, texture.view);
        }
        return views;
    }

    private long buffers(MemoryStack stack, ChaosVkPipeline.Binding binding, ChaosVkBuffer[] table, boolean uniform) {
        long infos = stack.ncalloc(VkDescriptorBufferInfo.ALIGNOF, binding.count, VkDescriptorBufferInfo.SIZEOF);
        boolean write = !uniform && binding.writes;
        long access;
        if (uniform) access = ChaosVkDevice.ACCESS_UNIFORM_READ;
        else if (write) access = ChaosVkDevice.ACCESS_SHADER_READ | ChaosVkDevice.ACCESS_SHADER_WRITE;
        else access = ChaosVkDevice.ACCESS_SHADER_READ;
        for (int element = 0; element < binding.count; element++) {
            int slot = binding.slot + element;
            ChaosVkBuffer buffer = slot < 0 ? null : table[slot];
            boolean isRange = uniform && buffer != null && !buffer.isClosed() && this.executor.uniformSizes[slot] > 0;
            if (buffer == null || buffer.isClosed()) buffer = this.executor.fallbackBuffer();
            else track(buffer, binding.stage, access, write);
            long info = infos + (long) element * VkDescriptorBufferInfo.SIZEOF;
            VkDescriptorBufferInfo.nbuffer(info, buffer.handle);
            long range;
            if (isRange) range = Math.min(this.executor.uniformSizes[slot], this.device.maxUniformRange);
            else range = uniform ? Math.clamp(buffer.size, 4L, this.device.maxUniformRange) : VK10.VK_WHOLE_SIZE;
            if (isRange) VkDescriptorBufferInfo.noffset(info, this.executor.uniformOffsets[slot]);
            VkDescriptorBufferInfo.nrange(info, range);
        }
        return infos;
    }

    private static long block(MemoryStack stack, ChaosVkPipeline current, int stage) {
        long info = stack.ncalloc(VkDescriptorBufferInfo.ALIGNOF, 1, VkDescriptorBufferInfo.SIZEOF);
        VkDescriptorBufferInfo.nbuffer(info, current.blockBuffer);
        VkDescriptorBufferInfo.noffset(info, current.blockOffsets[stage]);
        VkDescriptorBufferInfo.nrange(info, current.blocks[stage].capacity());
        return info;
    }

    private long allocateSet(MemoryStack stack, long layout) {
        int slot = (int) (this.submit % POOL_SLOTS);
        LongArrayList pools = this.slotPools[slot];
        if (this.slotSubmits[slot] != this.submit) {
            for (int index = 0; index < pools.size(); index++) {
                this.device.check(VK10.vkResetDescriptorPool(this.device.vk, pools.getLong(index), 0), "reset a descriptor pool");
            }
            this.slotCursors[slot] = 0;
            this.slotSubmits[slot] = this.submit;
        }
        long set = stack.nmalloc(Long.BYTES, Long.BYTES);
        while (true) {
            int cursor = this.slotCursors[slot];
            boolean fresh = cursor == pools.size();
            if (fresh) pools.add(createPool(stack));
            int result = allocate(stack, pools.getLong(cursor), layout, set);
            if (result == VK10.VK_SUCCESS) return MemoryUtil.memGetLong(set);
            if (fresh || result != VK11.VK_ERROR_OUT_OF_POOL_MEMORY && result != VK10.VK_ERROR_FRAGMENTED_POOL) {
                this.device.check(result, "allocate a descriptor set");
            }
            this.slotCursors[slot] = cursor + 1;
        }
    }

    private int allocate(MemoryStack stack, long pool, long layout, long set) {
        long allocateInfo = stack.ncalloc(VkDescriptorSetAllocateInfo.ALIGNOF, 1, VkDescriptorSetAllocateInfo.SIZEOF);
        VkDescriptorSetAllocateInfo.nsType(allocateInfo, VK10.VK_STRUCTURE_TYPE_DESCRIPTOR_SET_ALLOCATE_INFO);
        VkDescriptorSetAllocateInfo.ndescriptorPool(allocateInfo, pool);
        VkDescriptorSetAllocateInfo.ndescriptorSetCount(allocateInfo, 1);
        MemoryUtil.memPutAddress(allocateInfo + VkDescriptorSetAllocateInfo.PSETLAYOUTS, stack.nlong(layout));
        return VK10.nvkAllocateDescriptorSets(this.device.vk, allocateInfo, set);
    }

    private long createPool(MemoryStack stack) {
        VkDescriptorPoolSize.Buffer sizes = VkDescriptorPoolSize.calloc(6, stack);
        sizes.get(0).type(VK10.VK_DESCRIPTOR_TYPE_COMBINED_IMAGE_SAMPLER).descriptorCount(POOL_DESCRIPTORS);
        sizes.get(1).type(VK10.VK_DESCRIPTOR_TYPE_STORAGE_IMAGE).descriptorCount(POOL_DESCRIPTORS);
        sizes.get(2).type(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_TEXEL_BUFFER).descriptorCount(POOL_DESCRIPTORS);
        sizes.get(3).type(VK10.VK_DESCRIPTOR_TYPE_STORAGE_TEXEL_BUFFER).descriptorCount(POOL_DESCRIPTORS);
        sizes.get(4).type(VK10.VK_DESCRIPTOR_TYPE_UNIFORM_BUFFER).descriptorCount(POOL_DESCRIPTORS);
        sizes.get(5).type(VK10.VK_DESCRIPTOR_TYPE_STORAGE_BUFFER).descriptorCount(POOL_DESCRIPTORS);
        VkDescriptorPoolCreateInfo poolInfo = VkDescriptorPoolCreateInfo.calloc(stack).sType$Default().maxSets(POOL_SETS).pPoolSizes(sizes);
        LongBuffer pool = stack.mallocLong(1);
        this.device.check(VK10.vkCreateDescriptorPool(this.device.vk, poolInfo, null, pool), "create a descriptor pool");
        return pool.get(0);
    }
}
