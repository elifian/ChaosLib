package dev.elifian.chaoslib.common.locomotion;

import dev.elifian.chaoslib.common.api.locomotion.GeoFootRig;
import dev.elifian.chaoslib.common.api.locomotion.GeoLeg;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.cache.object.GeoBone;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaterniondc;
import org.joml.Quaternionf;
import org.joml.Quaternionfc;
import org.joml.Vector3dc;
import org.joml.Vector3f;

import java.util.IdentityHashMap;
import java.util.Map;

final class GeoFootSolver {
    private static final ThreadLocal<GeoFootSolver> INSTANCE = ThreadLocal.withInitial(GeoFootSolver::new);
    private static final float PIXELS_PER_BLOCK = 16.0f;
    private static final float MAX_REACH = 0.999f;
    private static final float MIN_FOLD = 0.05f;
    private static final float POLE_BIAS = 0.1f;
    private static final float TILT_REGULARIZATION = 1.0e-3f;
    private static final float EPSILON = 1.0e-6f;
    private static final int MAX_DEPTH = 64;

    private final Map<GeoFootRig, Rig> rigs = new IdentityHashMap<>();
    private final GeoBone[] ancestry = new GeoBone[MAX_DEPTH];
    private final float[] channels = new float[GeoFootPose.CHANNELS];
    private final Matrix4f root = new Matrix4f();
    private final Matrix4f rootInverse = new Matrix4f();
    private final Matrix4f boneMatrix = new Matrix4f();
    private final Matrix4f childMatrix = new Matrix4f();
    private final Quaternionf parentRotation = new Quaternionf();
    private final Quaternionf rotation = new Quaternionf();
    private final Quaternionf delta = new Quaternionf();
    private final Quaternionf local = new Quaternionf();
    private final Vector3f hip = new Vector3f();
    private final Vector3f knee = new Vector3f();
    private final Vector3f effector = new Vector3f();
    private final Vector3f kneeGoal = new Vector3f();
    private final Vector3f effectorGoal = new Vector3f();
    private final Vector3f axis = new Vector3f();
    private final Vector3f bend = new Vector3f();
    private final Vector3f pole = new Vector3f();
    private final Vector3f scratch = new Vector3f();
    private Vector3f[] modelSoles = new Vector3f[0];
    private Vector3f[] worldSoles = new Vector3f[0];
    private Vector3f[] targets = new Vector3f[0];
    private Vector3f[] soleToEffector = new Vector3f[0];
    private Quaternionf[] footRotations = new Quaternionf[0];
    private float[] upperLengths = new float[0];
    private float[] lowerLengths = new float[0];
    private @Nullable Rig rig;

    static GeoFootSolver get() {
        return INSTANCE.get();
    }

    boolean measure(BakedGeoModel model, GeoFootRig footRig, GeoFootPose pose, Matrix4fc rootTransform) {
        Rig resolved = this.resolve(model, footRig);
        this.rig = resolved;
        if (resolved == null) {
            return false;
        }

        this.root.set(rootTransform);
        this.root.invert(this.rootInverse);
        this.ensureCapacity(resolved.legs.length);
        this.measureLegs(resolved, pose);
        return true;
    }

    private void measureLegs(Rig resolved, GeoFootPose pose) {
        for (int i = 0; i < resolved.legs.length; i++) {
            Leg leg = resolved.legs[i];
            this.modelMatrix(leg.hip, pose, this.boneMatrix);
            pivot(this.boneMatrix, leg.hip, this.hip);
            this.modelMatrix(leg.knee, pose, this.boneMatrix);
            pivot(this.boneMatrix, leg.knee, this.knee);
            GeoBone end = leg.foot != null ? leg.foot : leg.knee;
            this.modelMatrix(end, pose, this.childMatrix);
            this.childMatrix.transformPosition(leg.sole, this.modelSoles[i]);
            if (leg.foot != null) {
                pivot(this.childMatrix, leg.foot, this.effector);
                this.childMatrix.getNormalizedRotation(this.footRotations[i]);
            } else {
                this.effector.set(this.modelSoles[i]);
            }
            this.effector.sub(this.modelSoles[i], this.soleToEffector[i]);
            this.upperLengths[i] = this.hip.distance(this.knee);
            this.lowerLengths[i] = this.knee.distance(this.effector);
            this.root.transformPosition(this.modelSoles[i], this.worldSoles[i]);
        }
    }

    Vector3f pelvisPivot(GeoFootPose pose, Vector3f out) {
        Rig resolved = this.rig;
        if (resolved == null || resolved.pelvis == null) {
            return out.zero();
        }
        this.modelMatrix(resolved.pelvis, pose, this.boneMatrix);
        pivot(this.boneMatrix, resolved.pelvis, out);
        return out;
    }

    Vector3f hipPivot(int leg, GeoFootPose pose, Vector3f out) {
        Leg resolved = this.rig.legs[leg];
        this.modelMatrix(resolved.hip, pose, this.boneMatrix);
        pivot(this.boneMatrix, resolved.hip, out);
        return this.root.transformPosition(out);
    }

    float reach(int leg) {
        return this.upperLengths[leg] + this.lowerLengths[leg];
    }

    double fold(int leg) {
        return Math.max(Math.abs(this.upperLengths[leg] - this.lowerLengths[leg]), MIN_FOLD * (this.upperLengths[leg] + this.lowerLengths[leg]));
    }

    int legCount() {
        return this.rig == null ? 0 : this.rig.legs.length;
    }

    Vector3f worldSole(int leg) {
        return this.worldSoles[leg];
    }

    void apply(GeoFootPose pose, float[] groundOffsets, float weight) {
        Rig resolved = this.rig;
        if (resolved == null || weight <= 0.0f) {
            return;
        }

        int legs = resolved.legs.length;
        for (int i = 0; i < legs; i++) {
            Vector3f sole = this.worldSoles[i];
            this.rootInverse.transformPosition(sole.x, sole.y + groundOffsets[i] * weight, sole.z, this.targets[i]);
        }
        if (resolved.maxTiltRadians > 0.0f && legs >= 2) {
            this.tiltPelvis(resolved, pose);
        }
        this.liftPelvis(resolved, pose);
        for (int i = 0; i < legs; i++) {
            this.solveLeg(resolved.legs[i], i, pose);
        }
    }

    void applyWalker(GeoFootPose pose, Vector3dc body, Quaterniondc orientation, double[] feet) {
        Rig resolved = this.rig;
        if (resolved == null || resolved.pelvis == null) {
            return;
        }
        GeoBone pelvis = resolved.pelvis;
        double rootX = this.root.m30();
        double rootY = this.root.m31();
        double rootZ = this.root.m32();
        this.root.getNormalizedRotation(this.rotation).conjugate();
        this.local.set(orientation).premul(this.rotation).mul(this.delta.rotationY((float) Math.PI));
        this.scratch.set((float) (body.x() - rootX), (float) (body.y() - rootY), (float) (body.z() - rootZ));
        this.rotation.transform(this.scratch);
        float pivotX = pelvis.getInitialPivotX() / PIXELS_PER_BLOCK;
        float pivotY = pelvis.getInitialPivotY() / PIXELS_PER_BLOCK;
        float pivotZ = pelvis.getInitialPivotZ() / PIXELS_PER_BLOCK;
        this.childMatrix.translation(this.scratch).rotate(this.local).translate(-pivotX, -pivotY, -pivotZ);
        if (pelvis.getParent() != null) {
            this.modelMatrix(pelvis.getParent(), pose, this.boneMatrix);
            this.boneMatrix.invert().mul(this.childMatrix, this.childMatrix);
        }
        this.childMatrix.getNormalizedRotation(this.local);
        this.childMatrix.getTranslation(this.scratch);
        this.local.transform(this.pole.set(pivotX, pivotY, pivotZ));
        this.scratch.add(this.pole).sub(pivotX, pivotY, pivotZ);
        pose.read(pelvis, this.channels);
        this.channels[0] = -this.scratch.x * PIXELS_PER_BLOCK;
        this.channels[1] = this.scratch.y * PIXELS_PER_BLOCK;
        this.channels[2] = this.scratch.z * PIXELS_PER_BLOCK;
        this.writeRotation(pelvis, pose, this.local);

        this.measureLegs(resolved, pose);
        for (int i = 0; i < resolved.legs.length; i++) {
            this.scratch.set((float) (feet[i * 3] - rootX), (float) (feet[i * 3 + 1] - rootY), (float) (feet[i * 3 + 2] - rootZ));
            this.rotation.transform(this.scratch, this.targets[i]);
        }
        for (int i = 0; i < resolved.legs.length; i++) {
            this.solveLeg(resolved.legs[i], i, pose);
        }
    }

    private void tiltPelvis(Rig resolved, GeoFootPose pose) {
        int legs = resolved.legs.length;
        float meanX = 0.0f;
        float meanZ = 0.0f;
        float meanRise = 0.0f;
        for (int i = 0; i < legs; i++) {
            meanX += this.modelSoles[i].x;
            meanZ += this.modelSoles[i].z;
            meanRise += this.targets[i].y - this.modelSoles[i].y;
        }
        meanX /= legs;
        meanZ /= legs;
        meanRise /= legs;
        float xx = TILT_REGULARIZATION;
        float zz = TILT_REGULARIZATION;
        float xz = 0.0f;
        float xr = 0.0f;
        float zr = 0.0f;
        for (int i = 0; i < legs; i++) {
            float x = this.modelSoles[i].x - meanX;
            float z = this.modelSoles[i].z - meanZ;
            float rise = this.targets[i].y - this.modelSoles[i].y - meanRise;
            xx += x * x;
            zz += z * z;
            xz += x * z;
            xr += x * rise;
            zr += z * rise;
        }
        float determinant = xx * zz - xz * xz;
        if (Math.abs(determinant) < EPSILON) {
            return;
        }
        float slopeX = (xr * zz - zr * xz) / determinant;
        float slopeZ = (zr * xx - xr * xz) / determinant;
        this.axis.set(-slopeX, 1.0f, -slopeZ).normalize();
        float angle = (float) Math.acos(Math.min(1.0f, this.axis.y));
        if (angle < 1.0e-4f) {
            return;
        }
        this.axis.set(-slopeZ, 0.0f, slopeX).normalize();
        this.delta.rotationAxis(Math.min(angle, resolved.maxTiltRadians), this.axis);
        this.parentRotation(resolved.pelvis, pose);
        this.rotateInModel(resolved.pelvis, pose, this.delta);
    }

    private void liftPelvis(Rig resolved, GeoFootPose pose) {
        float lowest = 0.0f;
        float highest = -Float.MAX_VALUE;
        for (int i = 0; i < resolved.legs.length; i++) {
            Leg leg = resolved.legs[i];
            this.modelMatrix(leg.hip, pose, this.boneMatrix);
            pivot(this.boneMatrix, leg.hip, this.hip);
            this.effectorGoal.set(this.targets[i]).add(this.soleToEffector[i]);
            float upper = this.upperLengths[i];
            float lower = this.lowerLengths[i];
            float reach = MAX_REACH * (upper + lower);
            float fold = Math.max(Math.abs(upper - lower), MIN_FOLD * (upper + lower));
            float dx = this.effectorGoal.x - this.hip.x;
            float dz = this.effectorGoal.z - this.hip.z;
            float horizontal = dx * dx + dz * dz;
            float maxHip = this.effectorGoal.y + (float) Math.sqrt(Math.max(reach * reach - horizontal, 0.0f));
            float minHip = this.effectorGoal.y + (float) Math.sqrt(Math.max(fold * fold - horizontal, 0.0f));
            lowest = Math.min(lowest, maxHip - this.hip.y);
            highest = Math.max(highest, minHip - this.hip.y);
        }
        float offset = Math.max(lowest, highest);
        offset = Math.max(-resolved.maxDrop, Math.min(resolved.maxLift, offset));
        if (Math.abs(offset) < EPSILON) {
            return;
        }

        this.parentRotation(resolved.pelvis, pose);
        this.scratch.set(0.0f, offset, 0.0f);
        this.parentRotation.transformInverse(this.scratch);
        pose.read(resolved.pelvis, this.channels);
        this.channels[0] -= this.scratch.x * PIXELS_PER_BLOCK;
        this.channels[1] += this.scratch.y * PIXELS_PER_BLOCK;
        this.channels[2] += this.scratch.z * PIXELS_PER_BLOCK;
        pose.write(resolved.pelvis, this.channels);
    }

    private void solveLeg(Leg leg, int index, GeoFootPose pose) {
        float upper = this.upperLengths[index];
        float lower = this.lowerLengths[index];
        if (upper < EPSILON || lower < EPSILON) {
            return;
        }

        this.modelMatrix(leg.hip, pose, this.boneMatrix);
        pivot(this.boneMatrix, leg.hip, this.hip);
        this.modelMatrix(leg.knee, pose, this.childMatrix);
        pivot(this.childMatrix, leg.knee, this.knee);
        this.effectorPoint(leg, pose, this.effector);
        this.effectorGoal.set(this.targets[index]).add(this.soleToEffector[index]);

        Vector3f reachAxis = this.axis.set(this.effectorGoal).sub(this.hip);
        float distance = reachAxis.length();
        if (distance < EPSILON) {
            reachAxis.set(0.0f, -1.0f, 0.0f);
        } else {
            reachAxis.div(distance);
        }
        float fold = Math.max(Math.abs(upper - lower), MIN_FOLD * (upper + lower));
        distance = Math.max(fold, Math.min(MAX_REACH * (upper + lower), distance));

        this.parentRotation(leg.hip, pose);
        this.parentRotation.transform(leg.pole, this.pole);
        this.pole.fma(-this.pole.dot(reachAxis), reachAxis);
        if (this.pole.lengthSquared() > EPSILON) {
            this.pole.normalize(POLE_BIAS * upper);
        }
        this.scratch.set(this.effector).sub(this.hip);
        float animatedLength = this.scratch.length();
        this.bend.set(this.knee).sub(this.hip);
        if (animatedLength > EPSILON) {
            this.scratch.div(animatedLength);
            this.bend.fma(-this.bend.dot(this.scratch), this.scratch);
        }
        this.bend.add(this.pole);
        this.bend.fma(-this.bend.dot(reachAxis), reachAxis);
        if (this.bend.lengthSquared() < EPSILON) {
            this.bend.set(Math.abs(reachAxis.y) < 0.9f ? 0.0f : 1.0f, Math.abs(reachAxis.y) < 0.9f ? 1.0f : 0.0f, 0.0f);
            this.bend.fma(-this.bend.dot(reachAxis), reachAxis);
        }
        this.bend.normalize();

        float cos = (upper * upper + distance * distance - lower * lower) / (2.0f * upper * distance);
        cos = Math.max(-1.0f, Math.min(1.0f, cos));
        float sin = (float) Math.sqrt(1.0f - cos * cos);
        this.kneeGoal.set(this.hip).fma(upper * cos, reachAxis).fma(upper * sin, this.bend);
        this.effectorGoal.set(this.hip).fma(distance, reachAxis);

        this.delta.rotationTo(
                this.scratch.set(this.knee).sub(this.hip),
                this.bend.set(this.kneeGoal).sub(this.hip));
        this.rotateInModel(leg.hip, pose, this.delta);

        this.modelMatrix(leg.knee, pose, this.childMatrix);
        pivot(this.childMatrix, leg.knee, this.knee);
        this.effectorPoint(leg, pose, this.effector);
        this.delta.rotationTo(
                this.scratch.set(this.effector).sub(this.knee),
                this.bend.set(this.effectorGoal).sub(this.knee));
        this.modelMatrix(leg.hip, pose, this.boneMatrix);
        this.boneMatrix.getNormalizedRotation(this.parentRotation);
        this.rotateInModel(leg.knee, pose, this.delta);

        if (leg.foot != null) {
            this.modelMatrix(leg.knee, pose, this.childMatrix);
            this.childMatrix.getNormalizedRotation(this.parentRotation);
            this.setModelRotation(leg.foot, pose, this.footRotations[index]);
        }
    }

    private void effectorPoint(Leg leg, GeoFootPose pose, Vector3f out) {
        if (leg.foot != null) {
            this.modelMatrix(leg.foot, pose, this.childMatrix);
            pivot(this.childMatrix, leg.foot, out);
        } else {
            this.modelMatrix(leg.knee, pose, this.childMatrix);
            this.childMatrix.transformPosition(leg.sole, out);
        }
    }

    private void parentRotation(GeoBone bone, GeoFootPose pose) {
        if (bone.getParent() == null) {
            this.parentRotation.identity();
            return;
        }
        this.modelMatrix(bone.getParent(), pose, this.boneMatrix);
        this.boneMatrix.getNormalizedRotation(this.parentRotation);
    }

    private void rotateInModel(GeoBone bone, GeoFootPose pose, Quaternionfc modelDelta) {
        pose.read(bone, this.channels);
        this.local.rotationZYX(this.channels[5], this.channels[4], this.channels[3]);
        this.parentRotation.conjugate(this.rotation).mul(modelDelta).mul(this.parentRotation).mul(this.local);
        this.writeRotation(bone, pose, this.rotation);
    }

    private void setModelRotation(GeoBone bone, GeoFootPose pose, Quaternionfc modelRotation) {
        pose.read(bone, this.channels);
        this.parentRotation.conjugate(this.rotation).mul(modelRotation);
        this.writeRotation(bone, pose, this.rotation);
    }

    private void writeRotation(GeoBone bone, GeoFootPose pose, Quaternionf localRotation) {
        localRotation.normalize();
        float x = localRotation.x;
        float y = localRotation.y;
        float z = localRotation.z;
        float w = localRotation.w;
        float sinPitch = Math.max(-1.0f, Math.min(1.0f, 2.0f * (w * y - x * z)));
        this.channels[4] = (float) Math.asin(sinPitch);
        if (Math.abs(sinPitch) > 0.9999f) {
            this.channels[3] = 0.0f;
            this.channels[5] = (float) Math.atan2(-2.0f * (x * y - w * z), 1.0f - 2.0f * (x * x + z * z));
        } else {
            this.channels[3] = (float) Math.atan2(2.0f * (y * z + w * x), 1.0f - 2.0f * (x * x + y * y));
            this.channels[5] = (float) Math.atan2(2.0f * (x * y + w * z), 1.0f - 2.0f * (y * y + z * z));
        }
        pose.write(bone, this.channels);
    }

    private void modelMatrix(GeoBone bone, GeoFootPose pose, Matrix4f out) {
        int depth = 0;
        for (GeoBone current = bone; current != null && depth < MAX_DEPTH; current = current.getParent()) {
            this.ancestry[depth++] = current;
        }
        out.identity();
        for (int i = depth - 1; i >= 0; i--) {
            GeoBone current = this.ancestry[i];
            pose.read(current, this.channels);
            float pivotX = current.getInitialPivotX() / PIXELS_PER_BLOCK;
            float pivotY = current.getInitialPivotY() / PIXELS_PER_BLOCK;
            float pivotZ = current.getInitialPivotZ() / PIXELS_PER_BLOCK;
            out.translate(-this.channels[0] / PIXELS_PER_BLOCK, this.channels[1] / PIXELS_PER_BLOCK,
                            this.channels[2] / PIXELS_PER_BLOCK)
                    .translate(pivotX, pivotY, pivotZ)
                    .rotateZ(this.channels[5])
                    .rotateY(this.channels[4])
                    .rotateX(this.channels[3])
                    .scale(this.channels[6], this.channels[7], this.channels[8])
                    .translate(-pivotX, -pivotY, -pivotZ);
            this.ancestry[i] = null;
        }
    }

    private static void pivot(Matrix4f matrix, GeoBone bone, Vector3f out) {
        matrix.transformPosition(bone.getInitialPivotX() / PIXELS_PER_BLOCK, bone.getInitialPivotY() / PIXELS_PER_BLOCK, bone.getInitialPivotZ() / PIXELS_PER_BLOCK, out);
    }

    private void ensureCapacity(int legs) {
        if (this.modelSoles.length >= legs) {
            return;
        }
        this.modelSoles = vectors(legs);
        this.worldSoles = vectors(legs);
        this.targets = vectors(legs);
        this.soleToEffector = vectors(legs);
        this.footRotations = new Quaternionf[legs];
        for (int i = 0; i < legs; i++) {
            this.footRotations[i] = new Quaternionf();
        }
        this.upperLengths = new float[legs];
        this.lowerLengths = new float[legs];
    }

    private static Vector3f[] vectors(int count) {
        Vector3f[] vectors = new Vector3f[count];
        for (int i = 0; i < count; i++) {
            vectors[i] = new Vector3f();
        }
        return vectors;
    }

    private @Nullable Rig resolve(BakedGeoModel model, GeoFootRig footRig) {
        Rig cached = this.rigs.get(footRig);
        if (cached != null && cached.model == model) {
            return cached.valid ? cached : null;
        }
        Rig resolved = Rig.resolve(model, footRig);
        this.rigs.put(footRig, resolved);
        return resolved.valid ? resolved : null;
    }

    private record Leg(GeoBone hip, GeoBone knee, @Nullable GeoBone foot, Vector3f sole, Vector3f pole) {
    }

    private static final class Rig {
        private final BakedGeoModel model;
        private final boolean valid;
        private final @Nullable GeoBone pelvis;
        private final Leg[] legs;
        private final float maxDrop;
        private final float maxLift;
        private final float maxTiltRadians;

        private Rig(BakedGeoModel model, @Nullable GeoBone pelvis, Leg[] legs, GeoFootRig rig, boolean valid) {
            this.model = model;
            this.valid = valid;
            this.pelvis = pelvis;
            this.legs = legs;
            this.maxDrop = rig.maxPelvisDrop();
            this.maxLift = rig.maxPelvisLift();
            this.maxTiltRadians = (float) Math.toRadians(rig.maxTiltDegrees());
        }

        private static Rig resolve(BakedGeoModel model, GeoFootRig rig) {
            GeoBone pelvis = model.boneIndex().get(rig.pelvisBone());
            Leg[] legs = new Leg[rig.legs().size()];
            for (int i = 0; i < legs.length; i++) {
                GeoLeg leg = rig.legs().get(i);
                GeoBone hip = model.boneIndex().get(leg.hipBone());
                GeoBone knee = model.boneIndex().get(leg.kneeBone());
                GeoBone foot = leg.footBone() == null ? null : model.boneIndex().get(leg.footBone());
                if (pelvis == null || hip == null || knee == null || knee.getParent() != hip || leg.footBone() != null && (foot == null || foot.getParent() != knee)) {
                    return new Rig(model, null, new Leg[0], rig, false);
                }
                Vector3f sole = new Vector3f(-leg.sole().x(), leg.sole().y(), leg.sole().z()).div(PIXELS_PER_BLOCK);
                Vector3f pole = new Vector3f(-leg.pole().x(), leg.pole().y(), leg.pole().z()).normalize();
                legs[i] = new Leg(hip, knee, foot, sole, pole);
            }
            return new Rig(model, pelvis, legs, rig, true);
        }
    }
}
