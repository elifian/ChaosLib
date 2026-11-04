//#file-if MC >= 1.21.1 && MC < 26.3
package dev.elifian.chaoslib.common.engine.block;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.block.ChaosBlockEntityFluids;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.shader.ChaosShaderEffect;
import dev.elifian.chaoslib.common.engine.ChaosEngineConfig;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import org.joml.Matrix3f;
import org.joml.Quaternionfc;

/**
 * Retained fluid boxes of block entities with {@link ChaosBlockEntityFluids}: one instance and channel slot per box,
 * matched by order with the previous tick. Bounds and shift go to the channels as (previous, current) pairs, so a
 * changed level is a channel write and a still one writes nothing. Render thread only.
 */
@ClientOnly
public final class ChaosRetainedFluidTracker {
    private static final ResourceLocation MODEL_ID = ChaosLib.id("fluid_box");
    // Create draws fluids alpha blended with depth writes and back faces culled. Not through Sheets: this class loads while
    // mods are constructed, and Sheets loaded that early misses the wood types and patterns other mods register.
    private static final RenderType RENDER_TYPE = RenderType.entityTranslucentCull(TextureAtlas.LOCATION_BLOCKS);
    // Channels 0-11 hold (previous, current) min x, y, z and max x, y, z, 12-13 the shift along y; see fluid_box.glsl.
    private static final int VALUES = 7;
    // The define makes draw.fsh skip directional shading, as Create's fluid render type has none.
    private static final ChaosShaderEffect EFFECT = ChaosShaderEffect.builder(MODEL_ID)
            .vertex(ChaosShaderEffect.glsl(ChaosLib.id("shaders/internal/engine/fluid_box.glsl")))
            .fragment("#define CHAOS_UNSHADED\nvoid chaosEffectFragment(inout ChaosEffectFragment f, vec4 params, float time) {}\n")
            .translucent()
            .blockShading()
            .build();

    private final Map<BlockEntity, Owner> owners = new IdentityHashMap<>();
    // Draw slots of the current backend allocations by geometry, so a new box skips the backend's draw lookup.
    private final Map<ChaosFluidGeometry.Mesh, Integer> drawSlots = new IdentityHashMap<>();
    private final Collector collector = new Collector();

    private record Owner(ChaosBlockEntityFluids<BlockEntity> source, int packedLight, List<Box> boxes) {
    }

    private static final class Box {
        private final ChaosBlockEntityFluids.Shape shape;
        private final int tint;
        private final int luminosity;
        private final int drawSlot;
        private final int instanceSlot;
        private final int channelSlot;
        // Values reported last tick, in channel order without the pairs.
        private final float[] reported = new float[VALUES];
        private final float[] uploaded = new float[VALUES * 2];

        private Box(ChaosBlockEntityFluids.Shape shape, int tint, int luminosity, int drawSlot, int instanceSlot, int channelSlot) {
            this.shape = shape;
            this.tint = tint;
            this.luminosity = luminosity;
            this.drawSlot = drawSlot;
            this.instanceSlot = instanceSlot;
            this.channelSlot = channelSlot;
        }

        private void remove(ChaosRetainedRenderBackend backend) {
            backend.removeInstance(this.drawSlot, this.instanceSlot);
            backend.releaseChannels(this.channelSlot);
        }
    }

    void admit(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        ChaosBlockEntityFluids<BlockEntity> source = ChaosBlockEntityFluidTypes.resolve(blockEntity.getType());
        Owner owner = new Owner(source, LevelRenderer.getLightColor(blockEntity.getLevel(), source.lightPos(blockEntity)), new ArrayList<>());
        this.owners.put(blockEntity, owner);
        collect(backend, blockEntity, owner);
    }

    void release(ChaosRetainedRenderBackend backend, BlockEntity blockEntity) {
        Owner owner = this.owners.remove(blockEntity);
        if (owner != null) truncate(backend, owner, 0);
    }

    void tick(ChaosRetainedRenderBackend backend) {
        this.owners.forEach((blockEntity, owner) -> collect(backend, blockEntity, owner));
    }

    /** Forgets every box after the backend lost its allocations. */
    void clear() {
        this.owners.clear();
        this.drawSlots.clear();
    }

    private void collect(ChaosRetainedRenderBackend backend, BlockEntity blockEntity, Owner owner) {
        this.collector.begin(backend, blockEntity, owner);
        owner.source().collect(blockEntity, this.collector);
        truncate(backend, owner, this.collector.index);
    }

    private static void truncate(ChaosRetainedRenderBackend backend, Owner owner, int size) {
        List<Box> boxes = owner.boxes();
        for (int i = boxes.size() - 1; i >= size; i--) boxes.remove(i).remove(backend);
    }

    // Rows of the turn as signed axes, two bits per axis and a sign bit, packed base 6 for the hook to unpack.
    private static float turnCode(Quaternionfc rotation) {
        Matrix3f matrix = new Matrix3f().set(rotation);
        int code = 0;
        for (int row = 2; row >= 0; row--) {
            int axis = 0;
            for (int column = 1; column < 3; column++) {
                if (Math.abs(matrix.get(column, row)) > Math.abs(matrix.get(axis, row))) axis = column;
            }
            code = code * 6 + axis * 2 + (matrix.get(axis, row) < 0.0f ? 1 : 0);
        }
        return code;
    }

    private final class Collector implements ChaosBlockEntityFluids.Boxes {
        private final float[] values = new float[VALUES];
        private final float[] channels = new float[VALUES * 2];
        private ChaosRetainedRenderBackend backend;
        private BlockEntity blockEntity;
        private Owner owner;
        private int index;

        private void begin(ChaosRetainedRenderBackend backend, BlockEntity blockEntity, Owner owner) {
            this.backend = backend;
            this.blockEntity = blockEntity;
            this.owner = owner;
            this.index = 0;
        }

        @Override
        public void add(ChaosBlockEntityFluids.Shape shape, int tint, int luminosity, AABB filled, float shiftY) {
            this.values[0] = (float) (filled.minX + shape.offset().x);
            this.values[1] = (float) (filled.minY + shape.offset().y);
            this.values[2] = (float) (filled.minZ + shape.offset().z);
            this.values[3] = (float) (filled.maxX + shape.offset().x);
            this.values[4] = (float) (filled.maxY + shape.offset().y);
            this.values[5] = (float) (filled.maxZ + shape.offset().z);
            this.values[6] = shiftY;
            List<Box> boxes = this.owner.boxes();
            Box previous = this.index < boxes.size() ? boxes.get(this.index) : null;
            if (previous != null && previous.tint == tint && previous.luminosity == luminosity && previous.shape.equals(shape)) {
                upload(previous);
                this.index++;
                return;
            }
            Box box = create(shape, tint, luminosity);
            if (previous != null) {
                previous.remove(this.backend);
                boxes.set(this.index, box);
            } else {
                boxes.add(box);
            }
            this.index++;
        }

        private void upload(Box box) {
            for (int i = 0; i < VALUES; i++) {
                this.channels[i * 2] = box.reported[i];
                this.channels[i * 2 + 1] = this.values[i];
            }
            System.arraycopy(this.values, 0, box.reported, 0, VALUES);
            if (Arrays.equals(this.channels, box.uploaded)) return;
            this.backend.writeChannels(box.channelSlot, ChaosEngineConfig.renderTick(), this.channels);
            System.arraycopy(this.channels, 0, box.uploaded, 0, this.channels.length);
        }

        // A new box starts at its current bounds; it has no previous tick to blend from.
        private Box create(ChaosBlockEntityFluids.Shape shape, int tint, int luminosity) {
            ChaosRetainedRenderBackend backend = this.backend;
            ChaosFluidGeometry.Mesh mesh = ChaosFluidGeometry.mesh(shape);
            // The hook moves vertices along y by the shift before the turn, at most about the extent's height.
            float radius = mesh.radius() + (float) shape.extent().getYsize() + 1.0f;
            int drawSlot = ChaosRetainedFluidTracker.this.drawSlots.computeIfAbsent(mesh, geometry -> backend.registerDraw(geometry.model(), null, null, TextureAtlas.LOCATION_BLOCKS, RENDER_TYPE, EFFECT, radius, MODEL_ID, ChaosRetainedAppearance.IDENTITY_ROOT, null));
            int channelSlot = backend.acquireChannels();
            int base = this.owner.packedLight();
            int packedLight = LightTexture.pack(Math.max(LightTexture.block(base), luminosity), LightTexture.sky(base));
            int[] faceLight = new int[6];
            Arrays.fill(faceLight, ChaosRetainedWorldIndex.compactLight(packedLight));
            int rgba = tint << 8 | tint >>> 24;
            float uPerBlock = ChaosFluidGeometry.uPerBlock(shape.sprite(), shape.textureScale());
            float vPerBlock = ChaosFluidGeometry.vPerBlock(shape.sprite(), shape.textureScale());
            BlockPos pos = this.blockEntity.getBlockPos();
            int instanceSlot = backend.addInstance(drawSlot, pos.getX(), pos.getY(), pos.getZ(), 0.5f, 0.5f, 0.5f, 1.0f, 0.0f, 0.0f, rgba, packedLight, 0.0f, faceLight, 0, false, 0.0f, channelSlot, uPerBlock, vPerBlock, turnCode(shape.rotation()));
            Box box = new Box(shape, tint, luminosity, drawSlot, instanceSlot, channelSlot);
            System.arraycopy(this.values, 0, box.reported, 0, VALUES);
            for (int i = 0; i < VALUES; i++) {
                box.uploaded[i * 2] = this.values[i];
                box.uploaded[i * 2 + 1] = this.values[i];
            }
            backend.writeChannels(channelSlot, ChaosEngineConfig.renderTick(), box.uploaded);
            return box;
        }
    }
}
