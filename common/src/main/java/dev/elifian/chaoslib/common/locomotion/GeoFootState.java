package dev.elifian.chaoslib.common.locomotion;

import dev.elifian.chaoslib.common.api.locomotion.GeoFootRig;
import dev.elifian.chaoslib.common.api.locomotion.GeoLeg;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

final class GeoFootState {
    private static final double RELOCATE_DISTANCE = 0.35d;
    private static final double FOOT_RADIUS = 0.15d;
    private static final double REPROBE_HEIGHT = 0.25d;
    private static final long REPROBE_TICKS = 20L;
    private static final float RISE_RATE = 20.0f;
    private static final float FALL_RATE = 10.0f;
    private static final float WEIGHT_RATE = 5.0f;
    private static final float MAX_STEP_SECONDS = 0.25f;
    private static final float SETTLED = 0.01f;

    private float[] offsets = new float[0];
    private float[] rawOffsets = new float[0];
    private double[] groundY = new double[0];
    private double[] anchorX = new double[0];
    private double[] anchorZ = new double[0];
    private boolean[] anchored = new boolean[0];
    private double[] probeBaseY = new double[0];
    private long[] probeTimes = new long[0];
    private float weight = Float.NaN;
    private long lastNanos;

    float weight(float target, boolean smooth, float seconds) {
        target = Math.max(0.0f, Math.min(1.0f, target));
        float weight = !smooth || Float.isNaN(this.weight)
                ? target
                : approach(this.weight, target, WEIGHT_RATE, seconds);
        this.weight = Math.abs(weight - target) < SETTLED ? target : weight;
        return this.weight;
    }

    float advance() {
        long now = System.nanoTime();
        float seconds = this.lastNanos == 0L ? 0.0f : Math.min(MAX_STEP_SECONDS, (now - this.lastNanos) / 1.0e9f);
        this.lastNanos = now;
        return seconds;
    }

    float[] offsets(Entity entity, GeoFootRig rig, GeoFootSolver solver, double baseY, boolean smooth, float seconds) {
        int legs = solver.legCount();
        this.ensureCapacity(legs);
        long time = entity.level().getGameTime();
        for (int i = 0; i < legs; i++) {
            GeoLeg leg = rig.legs().get(i);
            Vector3f sole = solver.worldSole(i);
            double dx = sole.x - this.anchorX[i];
            double dz = sole.z - this.anchorZ[i];
            boolean relocates = !this.anchored[i] || dx * dx + dz * dz > RELOCATE_DISTANCE * RELOCATE_DISTANCE || Math.abs(baseY - this.probeBaseY[i]) > REPROBE_HEIGHT;
            if (relocates) {
                this.anchorX[i] = sole.x;
                this.anchorZ[i] = sole.z;
                this.anchored[i] = true;
            }
            if (relocates || time - this.probeTimes[i] >= REPROBE_TICKS || time < this.probeTimes[i]) {
                this.groundY[i] = probeFootprint(entity, this.anchorX[i], this.anchorZ[i], baseY + leg.maxStepUp(), baseY - leg.maxStepDown());
                this.probeBaseY[i] = baseY;
                this.probeTimes[i] = time;
            }
            float target = Double.isNaN(this.groundY[i])
                    ? -leg.maxStepDown()
                    : (float) Math.max(-leg.maxStepDown(), Math.min(leg.maxStepUp(), this.groundY[i] - baseY));
            this.rawOffsets[i] = target;
            this.offsets[i] = smooth
                    ? approach(this.offsets[i], target, target > this.offsets[i] ? RISE_RATE : FALL_RATE, seconds)
                    : target;
        }
        return this.offsets;
    }

    boolean isFlat() {
        if (!Float.isNaN(this.weight) && this.weight > SETTLED && this.weight < 1.0f - SETTLED) {
            return false;
        }
        for (int i = 0; i < this.offsets.length; i++) {
            if (Math.abs(this.offsets[i]) > SETTLED || Math.abs(this.rawOffsets[i]) > SETTLED) {
                return false;
            }
        }
        return true;
    }

    float currentWeight() {
        return Float.isNaN(this.weight) ? 0.0f : this.weight;
    }

    private void ensureCapacity(int legs) {
        if (this.offsets.length == legs) {
            return;
        }
        this.offsets = new float[legs];
        this.rawOffsets = new float[legs];
        this.groundY = new double[legs];
        this.anchorX = new double[legs];
        this.anchorZ = new double[legs];
        this.anchored = new boolean[legs];
        this.probeBaseY = new double[legs];
        this.probeTimes = new long[legs];
    }

    private static double probeFootprint(Entity entity, double x, double z, double top, double bottom) {
        double ground = probe(entity, x, z, top, bottom);
        for (int corner = 0; corner < 4; corner++) {
            double cornerX = x + ((corner & 1) == 0 ? -FOOT_RADIUS : FOOT_RADIUS);
            double cornerZ = z + ((corner & 2) == 0 ? -FOOT_RADIUS : FOOT_RADIUS);
            double cornerGround = probe(entity, cornerX, cornerZ, top, bottom);
            if (Double.isNaN(ground) || cornerGround > ground) {
                ground = cornerGround;
            }
        }
        return ground;
    }

    private static double probe(Entity entity, double x, double z, double top, double bottom) {
        BlockHitResult hit = entity.level().clip(new ClipContext(new Vec3(x, top, z), new Vec3(x, bottom, z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity));
        return hit.getType() == HitResult.Type.MISS ? Double.NaN : hit.getLocation().y;
    }

    private static float approach(float value, float target, float rate, float seconds) {
        return value + (target - value) * (1.0f - (float) Math.exp(-rate * seconds));
    }
}
