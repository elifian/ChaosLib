package dev.elifian.chaoslib.common.engine;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.VertexBuffer;
import dev.elifian.chaoslib.common.api.render.ChaosRenderSpaceProvider;
import dev.elifian.chaoslib.common.api.render.ChaosShaderPackRenderer;
import dev.elifian.chaoslib.common.compat.shaderpack.ChaosShaderPackRendering;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;

import java.nio.FloatBuffer;

@ClientOnly
public final class ChaosSectionTransforms implements ChaosRenderSpaceProvider {
    public static final ChaosSectionTransforms INSTANCE = new ChaosSectionTransforms();
    private static final float SAME_VIEW_EPSILON = 1.0e-5f;

    private final Long2ObjectMap<SectionTransform> sections = new Long2ObjectOpenHashMap<>();
    private final Matrix4f cameraView = new Matrix4f();
    private final Matrix4d inverseCameraView = new Matrix4d();
    private final Matrix4f drawModelView = new Matrix4f();
    private final Matrix4d drawModelViewScratch = new Matrix4d();
    private @Nullable Level level;
    private double cameraX;
    private double cameraY;
    private double cameraZ;
    private boolean capturing;
    private @Nullable VertexBuffer pendingBuffer;
    private int pendingOriginX;
    private int pendingOriginY;
    private int pendingOriginZ;

    private ChaosSectionTransforms() {
    }

    public void beginFrame(@Nullable Level level, Matrix4fc view, Vec3 camera) {
        if (level != this.level) {
            this.level = level;
            this.sections.clear();
        }
        this.cameraView.set(view);
        this.inverseCameraView.set(view).invert();
        this.cameraX = camera.x;
        this.cameraY = camera.y;
        this.cameraZ = camera.z;
        this.capturing = level != null;
    }

    public void endFrame() {
        this.capturing = false;
        this.pendingBuffer = null;
    }

    public void forgetChunk(int chunkX, int chunkZ) {
        if (!this.sections.isEmpty()) {
            this.sections.keySet().removeIf((long key) -> SectionPos.x(key) == chunkX && SectionPos.z(key) == chunkZ);
        }
    }

    public void onSectionBuffer(VertexBuffer buffer, BlockPos origin) {
        if (!this.capturing) {
            return;
        }
        this.pendingBuffer = buffer;
        this.pendingOriginX = origin.getX();
        this.pendingOriginY = origin.getY();
        this.pendingOriginZ = origin.getZ();
    }

    public void onDraw(VertexBuffer buffer) {
        if (buffer != this.pendingBuffer) {
            return;
        }
        this.pendingBuffer = null;
        ShaderInstance shader = RenderSystem.getShader();
        ChaosShaderPackRenderer renderer = ChaosShaderPackRendering.activeRenderer();
        if (shader == null || shader.MODEL_VIEW_MATRIX == null || shader.CHUNK_OFFSET == null
                || renderer != null && renderer.isRenderingShadow()) {
            return;
        }
        this.drawModelView.set(shader.MODEL_VIEW_MATRIX.getFloatBuffer());
        if (this.drawModelView.equals(this.cameraView, SAME_VIEW_EPSILON)) {
            return;
        }
        FloatBuffer offset = shader.CHUNK_OFFSET.getFloatBuffer();
        long key = SectionPos.asLong(SectionPos.blockToSectionCoord(this.pendingOriginX),
                SectionPos.blockToSectionCoord(this.pendingOriginY),
                SectionPos.blockToSectionCoord(this.pendingOriginZ));
        SectionTransform transform = this.sections.get(key);
        boolean added = transform == null;
        if (added) {
            transform = new SectionTransform();
            this.sections.put(key, transform);
        }
        transform.storageToWorld.translation(this.cameraX, this.cameraY, this.cameraZ)
                .mul(this.inverseCameraView)
                .mul(this.drawModelViewScratch.set(this.drawModelView))
                .translate(offset.get(0) - (double) this.pendingOriginX, offset.get(1) - (double) this.pendingOriginY,
                        offset.get(2) - (double) this.pendingOriginZ);
        if (added) {
            ChaosEngine.markSectionChanged(SectionPos.x(key), SectionPos.y(key), SectionPos.z(key));
        }
    }

    @Override
    public @Nullable Object spaceAt(Level level, int sectionX, int sectionY, int sectionZ) {
        return level != this.level ? null : this.sections.get(SectionPos.asLong(sectionX, sectionY, sectionZ));
    }

    @Override
    public boolean storageToWorld(Object space, float partialTick, Matrix4d target) {
        target.set(((SectionTransform) space).storageToWorld);
        return true;
    }

    private static final class SectionTransform {
        private final Matrix4d storageToWorld = new Matrix4d();
    }
}
