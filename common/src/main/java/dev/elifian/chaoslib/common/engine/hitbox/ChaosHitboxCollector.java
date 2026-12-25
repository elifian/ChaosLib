package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearance;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedAppearanceProvider;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlocks;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxBuilder;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxRole;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.engine.block.ChaosRetainedPlacement;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Matrix4dc;
import org.joml.Matrix4fc;
import org.joml.Quaterniond;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3d;

/** {@link ChaosHitboxBuilder} of one build; resolves every box to world space in {@link #finish}. */
public final class ChaosHitboxCollector implements ChaosHitboxBuilder {
    private static final Set<ChaosHitboxRole> ALL_ROLES = Set.of(ChaosHitboxRole.values());

    private final Level level;
    private final Matrix4dc ownerToWorld;
    private final double time;
    private final @Nullable BlockPos blockPos;
    private final @Nullable BlockState blockState;
    private final List<BoxSpec> boxes = new ArrayList<>();
    private @Nullable Map<String, ChaosHitboxModels.PosedBone> bones;
    private Matrix4d modelToOwner = new Matrix4d();

    private ChaosHitboxCollector(Level level, Matrix4dc ownerToWorld, double time, @Nullable BlockPos blockPos, @Nullable BlockState blockState) {
        this.level = level;
        this.ownerToWorld = ownerToWorld;
        this.time = time;
        this.blockPos = blockPos;
        this.blockState = blockState;
    }

    public static ChaosHitboxCollector forBlock(Level level, BlockPos pos, BlockState state, double time) {
        return new ChaosHitboxCollector(level, new Matrix4d().translation(pos.getX(), pos.getY(), pos.getZ()), time, pos, state);
    }

    /** yawDegrees follows vanilla: 0 faces +Z, 90 faces -X. */
    public static ChaosHitboxCollector forEntity(Level level, Vec3 position, float yawDegrees, double time) {
        return new ChaosHitboxCollector(level, new Matrix4d().translation(position.x, position.y, position.z).rotateY(Math.toRadians(-yawDegrees)), time, null, null);
    }

    @Override
    public double time() {
        return this.time;
    }

    @Override
    public Box box(String name, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
        BoxSpec box = new BoxSpec(name, new Matrix4d(), minX, minY, minZ, maxX, maxY, maxZ);
        this.boxes.add(box);
        return box;
    }

    @Override
    public ChaosHitboxBuilder model(ResourceLocation model, @Nullable ResourceLocation animation, @Nullable String clip, double seconds, Matrix4fc modelToOwner) {
        this.bones = ChaosHitboxModels.pose(this.level, model, animation, clip, seconds);
        this.modelToOwner = new Matrix4d(modelToOwner);
        return this;
    }

    @Override
    public ChaosHitboxBuilder retained() {
        ChaosRetainedAppearanceProvider block = this.blockPos == null ? null : ChaosRetainedBlocks.of(this.blockState);
        if (block == null) {
            throw new IllegalStateException("retained() needs a block owner drawn by the retained engine: a ChaosRetainedBlock or one registered through ChaosRetainedBlocks");
        }
        ChaosRetainedAppearance appearance = block.getAppearance(this.blockState);
        if (appearance == null) {
            this.bones = Map.of();
            return this;
        }
        double seconds = ChaosHitboxModels.retainedSeconds(this.level, this.blockPos, this.blockState, block, appearance);
        this.bones = ChaosHitboxModels.pose(this.level, appearance.model(), appearance.animation(), appearance.clip(), seconds);
        this.modelToOwner = ChaosRetainedPlacement.modelToBlock(block, this.level, this.blockPos, this.blockState, appearance);
        return this;
    }

    @Override
    public Box bone(String name, String bone) {
        if (this.bones == null) throw new IllegalStateException("bone() needs model() or retained() first");
        ChaosHitboxModels.PosedBone posed = this.bones.get(bone);
        if (posed == null) throw new IllegalArgumentException("Model has no bone with cubes named " + bone);
        AABB rest = posed.restBounds();
        Matrix4d frame = new Matrix4d(this.modelToOwner).mul(new Matrix4d(posed.restToPosed()));
        BoxSpec box = new BoxSpec(name, frame, rest.minX * 16.0d, rest.minY * 16.0d, rest.minZ * 16.0d, rest.maxX * 16.0d, rest.maxY * 16.0d, rest.maxZ * 16.0d);
        this.boxes.add(box);
        return box;
    }

    public List<ChaosHitbox> finish() {
        if (this.boxes.isEmpty()) return List.of();
        List<ChaosHitbox> parts = new ArrayList<>(this.boxes.size());
        for (BoxSpec box : this.boxes) parts.add(box.resolve(this.ownerToWorld));
        return List.copyOf(parts);
    }

    private static final class BoxSpec implements Box {
        private final String name;
        // Frame in blocks: owner frame, or the posed bone for bone boxes; local transforms are appended in pixels.
        private final Matrix4d frame;
        private final double minX;
        private final double minY;
        private final double minZ;
        private final double maxX;
        private final double maxY;
        private final double maxZ;
        private final Matrix4d local = new Matrix4d();
        private double pivotX;
        private double pivotY;
        private double pivotZ;
        private @Nullable Set<ChaosHitboxRole> roles;
        private float damage = 1.0f;

        private BoxSpec(String name, Matrix4d frame, double minX, double minY, double minZ, double maxX, double maxY, double maxZ) {
            this.name = name;
            this.frame = frame;
            this.minX = Math.min(minX, maxX);
            this.minY = Math.min(minY, maxY);
            this.minZ = Math.min(minZ, maxZ);
            this.maxX = Math.max(minX, maxX);
            this.maxY = Math.max(minY, maxY);
            this.maxZ = Math.max(minZ, maxZ);
        }

        @Override
        public Box pivot(double x, double y, double z) {
            this.pivotX = x;
            this.pivotY = y;
            this.pivotZ = z;
            return this;
        }

        @Override
        public Box rotate(float xDegrees, float yDegrees, float zDegrees) {
            return this.rotate(new Quaternionf().rotationZYX((float) Math.toRadians(zDegrees), (float) Math.toRadians(yDegrees), (float) Math.toRadians(xDegrees)));
        }

        @Override
        public Box rotate(Quaternionfc rotation) {
            Matrix4d turn = new Matrix4d().translation(this.pivotX, this.pivotY, this.pivotZ).rotate(new Quaterniond(rotation.x(), rotation.y(), rotation.z(), rotation.w())).translate(-this.pivotX, -this.pivotY, -this.pivotZ);
            turn.mul(this.local, this.local);
            return this;
        }

        @Override
        public Box offset(double x, double y, double z) {
            new Matrix4d().translation(x, y, z).mul(this.local, this.local);
            return this;
        }

        @Override
        public Box roles(ChaosHitboxRole role, ChaosHitboxRole... more) {
            this.roles = EnumSet.of(role, more);
            return this;
        }

        @Override
        public Box damage(float factor) {
            this.damage = factor;
            return this;
        }

        private ChaosHitbox resolve(Matrix4dc ownerToWorld) {
            Matrix4d boxToWorld = new Matrix4d(ownerToWorld).mul(this.frame).scale(1.0d / 16.0d).mul(this.local);
            Vector3d center = boxToWorld.transformPosition((this.minX + this.maxX) * 0.5d, (this.minY + this.maxY) * 0.5d, (this.minZ + this.maxZ) * 0.5d, new Vector3d());
            Vector3d scale = boxToWorld.getScale(new Vector3d());
            // getNormalizedRotation is wrong once the columns are scaled, so the basis is normalised first.
            Quaternionf rotation = new Quaternionf().set(boxToWorld.normalize3x3(new Matrix4d()).getUnnormalizedRotation(new Quaterniond()));
            GeoTrackedBonePose pose = new GeoTrackedBonePose(new Vec3(center.x, center.y, center.z), rotation);
            return new ChaosHitbox(this.name, pose, (this.maxX - this.minX) * scale.x, (this.maxY - this.minY) * scale.y, (this.maxZ - this.minZ) * scale.z, this.roles == null ? ALL_ROLES : this.roles, this.damage);
        }
    }
}
