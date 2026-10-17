package dev.elifian.chaoslib.common.api.multipart;

import dev.elifian.chaoslib.common.api.ChaosApi;
import dev.elifian.chaoslib.common.multipart.interaction.GeoMultipartHitboxMath;
import dev.elifian.chaoslib.common.multipart.interaction.GeoPoseMemo;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.List;
import java.util.Optional;

/** Virtual hitbox bound to a tracked bone. */
@ChaosApi.Since("2.2.0")
public class GeoEntityPart<T extends Entity & GeoMultipartEntity> {
    protected final T owner;
    private final String trackedBoneName;
    private final double boxWidth;
    private final double boxHeight;
    private final double boxDepth;
    private final double localOffsetX;
    private final double localOffsetY;
    private final double localOffsetZ;
    private final float localRotationQx;
    private final float localRotationQy;
    private final float localRotationQz;
    private final float localRotationQw;
    private final GeoPoseMemo<GeoTrackedBonePose> resolvedPoses = new GeoPoseMemo<>();
    private final GeoPoseMemo<AABB> enclosingBoxes = new GeoPoseMemo<>();
    private GeoTrackedBonePose pose = GeoTrackedBonePose.IDENTITY;
    private GeoTrackedBonePose previousPose = GeoTrackedBonePose.IDENTITY;
    private boolean poseAlreadyInterpolated;
    private int ownerEntityId = -1;
    private int partIndex = -1;

    public GeoEntityPart(T owner, String trackedBoneName, float width, float height) {
        this(owner, trackedBoneName, width, height, width, 0.0f, 0.0f, 0.0f);
    }

    public GeoEntityPart(T owner, String trackedBoneName, float width, float height, float depth) {
        this(owner, trackedBoneName, width, height, depth, 0.0f, 0.0f, 0.0f);
    }

    public GeoEntityPart(
            T owner,
            String trackedBoneName,
            float width,
            float height,
            float depth,
            float offsetX,
            float offsetY,
            float offsetZ
    ) {
        this(owner, trackedBoneName, width, height, depth, offsetX, offsetY, offsetZ, 0.0f, 0.0f, 0.0f, 1.0f);
    }

    public GeoEntityPart(
            T owner,
            String trackedBoneName,
            float width,
            float height,
            float depth,
            float offsetX,
            float offsetY,
            float offsetZ,
            float localRotationQx,
            float localRotationQy,
            float localRotationQz,
            float localRotationQw
    ) {
        this.owner = owner;
        this.trackedBoneName = trackedBoneName;
        this.boxWidth = width;
        this.boxHeight = height;
        this.boxDepth = depth;
        this.localOffsetX = offsetX;
        this.localOffsetY = offsetY;
        this.localOffsetZ = offsetZ;
        this.localRotationQx = localRotationQx;
        this.localRotationQy = localRotationQy;
        this.localRotationQz = localRotationQz;
        this.localRotationQw = localRotationQw;
    }

    public T getOwner() {
        return this.owner;
    }

    public String getTrackedBoneName() {
        return this.trackedBoneName;
    }

    public GeoTrackedBonePose getTrackedPose() {
        return this.pose;
    }

    public int getOwnerEntityId() {
        return this.ownerEntityId;
    }

    public int getPartIndex() {
        return this.partIndex;
    }

    public int getRuntimeId() {
        if (this.ownerEntityId < 0 || this.partIndex < 0) {
            return -1;
        }
        return 31 * this.ownerEntityId + this.partIndex;
    }

    public double getX() {
        return this.pose.x();
    }

    public double getY() {
        return this.pose.y();
    }

    public double getZ() {
        return this.pose.z();
    }

    public double getBoxWidth() {
        return this.boxWidth;
    }

    public double getBoxHeight() {
        return this.boxHeight;
    }

    public double getBoxDepth() {
        return this.boxDepth;
    }

    public double getLocalOffsetX() {
        return this.localOffsetX;
    }

    public double getLocalOffsetY() {
        return this.localOffsetY;
    }

    public double getLocalOffsetZ() {
        return this.localOffsetZ;
    }

    public float getLocalRotationQx() {
        return this.localRotationQx;
    }

    public float getLocalRotationQy() {
        return this.localRotationQy;
    }

    public float getLocalRotationQz() {
        return this.localRotationQz;
    }

    public float getLocalRotationQw() {
        return this.localRotationQw;
    }

    public GeoTrackedBonePose getPreviousTrackedPose() {
        return this.previousPose;
    }

    /** Movement since the previous tick, so collisions account for a hitbox moving into a standing entity. */
    public Vec3 getPoseDelta() {
        return new Vec3(
                this.pose.x() - this.previousPose.x(),
                this.pose.y() - this.previousPose.y(),
                this.pose.z() - this.previousPose.z()
        );
    }

    public GeoTrackedBonePose getInterpolatedPose(float partialTick) {
        if (this.poseAlreadyInterpolated) {
            return this.pose;
        }
        return this.previousPose.lerp(this.pose, partialTick);
    }

    public boolean damage(DamageSource source, float amount) {
        return this.owner.damageMultipartPart(this, source, amount);
    }

    public InteractionResult interact(Player player, InteractionHand hand, Vec3 localHitPos, Vec3 worldHitPos) {
        return this.owner.interactMultipartPart(this, player, hand, localHitPos);
    }

    public boolean isHitboxEnabled() {
        return this.owner.isMultipartHitboxEnabled(this);
    }

    public boolean hasCollision() {
        return this.isHitboxEnabled() && this.owner.hasMultipartCollision(this);
    }

    public boolean canCollideWith(Entity other) {
        return this.isHitboxEnabled()
                && this.owner.canMultipartPartCollideWith(this, other)
                && GeoMultipartRules.allows(GeoMultipartInteractionType.COLLISION, this, other);
    }

    public boolean canSupport(Entity other) {
        return this.isHitboxEnabled()
                && this.owner.canMultipartPartSupport(this, other)
                && GeoMultipartRules.allows(GeoMultipartInteractionType.SUPPORT, this, other);
    }

    public boolean canBeTargetedBy(Entity picker) {
        return this.isHitboxEnabled()
                && this.owner.canMultipartPartBeTargetedBy(this, picker)
                && GeoMultipartRules.allows(GeoMultipartInteractionType.TARGETING, this, picker);
    }

    public boolean canBeHitByProjectile(Entity projectile) {
        return this.isHitboxEnabled()
                && this.owner.canMultipartPartBeHitByProjectile(this, projectile)
                && GeoMultipartRules.allows(GeoMultipartInteractionType.PROJECTILE, this, projectile);
    }

    public boolean canBeDamagedBy(DamageSource source, float amount) {
        return this.isHitboxEnabled()
                && this.owner.canMultipartPartBeDamagedBy(this, source, amount)
                && GeoMultipartRules.allows(GeoMultipartInteractionType.DAMAGE, this, source.getEntity());
    }

    public boolean canBeInteractedBy(Player player, InteractionHand hand) {
        return this.isHitboxEnabled()
                && this.owner.canMultipartPartBeInteractedBy(this, player, hand)
                && GeoMultipartRules.allows(GeoMultipartInteractionType.INTERACTION, this, player);
    }

    public void tick() {
    }

    public void setTrackedPose(GeoTrackedBonePose pose) {
        this.setTrackedPose(pose, false);
    }

    public void setTrackedPose(GeoTrackedBonePose pose, boolean alreadyInterpolated) {
        GeoTrackedBonePose resolvedPose = this.resolveTrackedPose(pose);
        if (!alreadyInterpolated && !this.shouldApplyPose(resolvedPose)) {
            return;
        }
        GeoTrackedBonePose previousResolvedPose = this.pose;
        if (alreadyInterpolated) {
            this.previousPose = resolvedPose;
        }
        this.pose = resolvedPose;
        this.poseAlreadyInterpolated = alreadyInterpolated;
        this.onPoseUpdated(previousResolvedPose, resolvedPose, alreadyInterpolated);
    }

    public void syncPreviousPose() {
        this.previousPose = this.pose;
        this.poseAlreadyInterpolated = false;
    }

    public void resetPreviousPose() {
        this.previousPose = this.pose;
        this.poseAlreadyInterpolated = false;
    }

    public void offsetPose(double deltaX, double deltaY, double deltaZ) {
        this.setTrackedPose(this.pose.withOffset(deltaX, deltaY, deltaZ));
    }

    public GeoTrackedBonePose resolveTrackedPose(GeoTrackedBonePose pose) {
        GeoTrackedBonePose resolved = this.resolvedPoses.get(pose);
        if (resolved != null) {
            return resolved;
        }
        resolved = pose.withLocalOffset(this.localOffsetX, this.localOffsetY, this.localOffsetZ);
        if (this.localRotationQx != 0.0f || this.localRotationQy != 0.0f || this.localRotationQz != 0.0f || this.localRotationQw != 1.0f) {
            resolved = resolved.withLocalRotation(this.localRotationQx, this.localRotationQy, this.localRotationQz, this.localRotationQw);
        }
        return this.resolvedPoses.put(pose, resolved);
    }

    /** World box around the part at the given pose; repeated calls with the same pose instance reuse the result. */
    public AABB computeEnclosingBox(GeoTrackedBonePose pose) {
        AABB box = this.enclosingBoxes.get(pose);
        return box != null ? box : this.enclosingBoxes.put(pose, this.buildEnclosingBox(pose));
    }

    /** Builds the box computeEnclosingBox caches; override this to change the part's shape. */
    protected AABB buildEnclosingBox(GeoTrackedBonePose pose) {
        return pose.computeEnclosingBox(this.boxWidth, this.boxHeight, this.boxDepth);
    }

    public AABB getOrientedEnclosingBox(float partialTick) {
        return this.computeEnclosingBox(this.getInterpolatedPose(partialTick));
    }

    public Quaternionf getRotation() {
        return this.pose.rotation();
    }

    public Optional<Vec3> raycast(Vec3 from, Vec3 to) {
        return this.raycast(this.pose, from, to);
    }

    public Optional<Vec3> raycast(GeoTrackedBonePose pose, Vec3 from, Vec3 to) {
        return GeoMultipartHitboxMath.raycast(
                pose,
                this.boxWidth,
                this.boxHeight,
                this.boxDepth,
                from,
                to
        );
    }

    public boolean containsPoint(GeoTrackedBonePose pose, Vec3 point) {
        return GeoMultipartHitboxMath.containsPoint(pose, this.boxWidth, this.boxHeight, this.boxDepth, point);
    }

    public Optional<Vec3> sweepAabbAgainst(GeoTrackedBonePose pose, Vec3 from, Vec3 to, double halfExtentX, double halfExtentY, double halfExtentZ) {
        return GeoMultipartHitboxMath.sweepAabbAgainstOrientedBox(
                pose,
                this.boxWidth,
                this.boxHeight,
                this.boxDepth,
                from,
                to,
                halfExtentX,
                halfExtentY,
                halfExtentZ
        );
    }

    /** Sweeps a box against this hitbox, with the movement given relative to the hitbox. */
    public Optional<GeoMultipartSweepResult> sweepAgainst(
            GeoTrackedBonePose pose,
            Vec3 center,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ,
            Vec3 relativeMovement
    ) {
        return GeoMultipartHitboxMath.sweepAabbAgainstOrientedBox(
                pose,
                this.boxWidth,
                this.boxHeight,
                this.boxDepth,
                center,
                halfExtentX,
                halfExtentY,
                halfExtentZ,
                relativeMovement
        );
    }

    /** Shortest translation that pushes an overlapping box out of this hitbox. */
    public Vec3 computePenetration(GeoTrackedBonePose pose, Vec3 center, double halfExtentX, double halfExtentY, double halfExtentZ) {
        return GeoMultipartHitboxMath.penetrationVector(
                pose,
                this.boxWidth,
                this.boxHeight,
                this.boxDepth,
                center,
                halfExtentX,
                halfExtentY,
                halfExtentZ
        );
    }

    public boolean intersectsAabb(GeoTrackedBonePose pose, Vec3 center, double halfExtentX, double halfExtentY, double halfExtentZ) {
        return GeoMultipartHitboxMath.intersectsAabbAndOrientedBox(
                pose,
                this.boxWidth,
                this.boxHeight,
                this.boxDepth,
                center,
                halfExtentX,
                halfExtentY,
                halfExtentZ
        );
    }

    public Optional<GeoMultipartHitboxMath.SupportSurface> findSupportSurface(
            GeoTrackedBonePose pose,
            Vec3 center,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ,
            double probeDepth,
            double minimumNormalY
    ) {
        return GeoMultipartHitboxMath.findSupportSurface(
                pose,
                this.boxWidth,
                this.boxHeight,
                this.boxDepth,
                center,
                halfExtentX,
                halfExtentY,
                halfExtentZ,
                probeDepth,
                minimumNormalY
        );
    }

    /** Movement of the part surface at the point touching an entity. */
    public Vec3 surfaceDeltaAt(
            GeoTrackedBonePose previousPose,
            GeoTrackedBonePose currentPose,
            Vec3 worldPoint
    ) {
        return GeoMultipartHitboxMath.surfaceDeltaAtWorldPoint(
                previousPose,
                currentPose,
                this.boxWidth,
                this.boxHeight,
                this.boxDepth,
                worldPoint
        );
    }

    public Optional<GeoMultipartHitboxMath.SupportSurface> findSupportSurface(
            GeoTrackedBonePose pose,
            Vec3 center,
            double halfExtentX,
            double halfExtentY,
            double halfExtentZ,
            double probeDepth,
            double minimumNormalY,
            double maximumPenetration
    ) {
        return GeoMultipartHitboxMath.findSupportSurface(
                pose,
                this.boxWidth,
                this.boxHeight,
                this.boxDepth,
                center,
                halfExtentX,
                halfExtentY,
                halfExtentZ,
                probeDepth,
                minimumNormalY,
                maximumPenetration
        );
    }

    public void appendCollisionBoxes(GeoTrackedBonePose pose, AABB filter, List<AABB> target) {
        AABB box = this.computeEnclosingBox(pose);
        if (filter == null || box.intersects(filter)) {
            target.add(box);
        }
    }

    public void appendDebugBoxes(GeoTrackedBonePose pose, List<Vec3[]> target) {
        target.add(computeDebugCorners(pose, this.boxWidth, this.boxHeight, this.boxDepth));
    }

    protected void onPoseUpdated(GeoTrackedBonePose previousPose, GeoTrackedBonePose currentPose, boolean alreadyInterpolated) {
    }

    public void assignIdentity(int ownerEntityId, int partIndex) {
        this.ownerEntityId = ownerEntityId;
        this.partIndex = partIndex;
    }

    private boolean shouldApplyPose(GeoTrackedBonePose resolvedPose) {
        double positionThreshold = this.owner.getMultipartServerPosePositionThreshold();
        if (positionThreshold <= 0.0d) {
            return true;
        }

        double positionThresholdSquared = positionThreshold * positionThreshold;
        if (this.pose.squaredDistanceTo(resolvedPose) > positionThresholdSquared) {
            return true;
        }

        return this.pose.rotationDot(resolvedPose) < this.owner.getMultipartServerPoseRotationThresholdDot();
    }

    public static Vec3[] computeDebugCorners(GeoTrackedBonePose pose, double width, double height, double depth) {
        Vec3 center = pose.position();
        Vector3f[] corners = pose.computeCorners(width, height, depth);
        Vec3[] worldCorners = new Vec3[corners.length];
        for (int i = 0; i < corners.length; i++) {
            worldCorners[i] = center.add(corners[i].x, corners[i].y, corners[i].z);
        }
        return worldCorners;
    }
}
