package dev.elifian.chaoslib.common.locomotion;

import dev.elifian.chaoslib.common.api.locomotion.GeoFootRig;
import dev.elifian.chaoslib.common.api.locomotion.GeoWalkerEntity;
import dev.elifian.chaoslib.common.api.tick.ChaosTicks;
import dev.elifian.chaoslib.common.cache.object.BakedGeoModel;
import dev.elifian.chaoslib.common.network.s2c.GeoWalkerSnapshotS2CPacket;
import dev.elifian.chaoslib.common.platform.Services;
import dev.elifian.chaoslib.common.util.RenderUtils;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Matrix4fc;
import org.joml.Quaterniond;
import org.joml.Vector3d;
import org.joml.Vector3f;

import java.util.Map;
import java.util.WeakHashMap;

public final class GeoWalkerRuntime {
    private static final Map<Entity, GeoWalkerSimulation> SIMULATIONS = new WeakHashMap<>();
    private static final Map<Entity, ClientBody> CLIENT_BODIES = new WeakHashMap<>();
    private static final double TELEPORT_DISTANCE = 0.5d;
    private static final double PLAYBACK_DELAY = 2.0d;
    private static final int SNAPSHOT_BUFFER = 8;
    private static final Matrix4f IDENTITY = new Matrix4f();

    private GeoWalkerRuntime() {
    }

    public static void tick(Entity entity) {
        if (!(entity instanceof GeoWalkerEntity walker)) return;
        if (entity.level().isClientSide()) {
            ClientBody client = CLIENT_BODIES.get(entity);
            if (client != null) {
                Vector3d body = client.position(ChaosTicks.client(0.0f) - PLAYBACK_DELAY, new Vector3d());
                entity.setPos(body.x, body.y - entity.getBbHeight() * 0.5d, body.z);
            }
            clearYaw(entity);
            return;
        }
        GeoWalkerSimulation simulation = simulation(entity, walker);
        if (!simulation.isBound()) return;
        double halfHeight = entity.getBbHeight() * 0.5d;
        if (entity instanceof LivingEntity living && living.isDeadOrDying()) {
            entity.setDeltaMovement(Vec3.ZERO);
        } else {
            Vector3d hosted = new Vector3d(entity.getX(), entity.getY() + halfHeight, entity.getZ());
            if (!simulation.isPlaced()) {
                simulation.place(hosted, -Math.toRadians(entity.getYRot()));
            } else if (hosted.distanceSquared(simulation.position) > TELEPORT_DISTANCE * TELEPORT_DISTANCE) {
                simulation.shift(hosted.sub(simulation.position));
            }
            simulation.tick();
        }
        entity.setPos(simulation.position.x, simulation.position.y - halfHeight, simulation.position.z);
        entity.setOnGround(simulation.isGrounded());
        clearYaw(entity);
        int legs = simulation.legCount();
        float[] feet = new float[legs * 3];
        for (int i = 0; i < legs; i++) {
            feet[i * 3] = (float) (simulation.foot(i).x() - simulation.position.x);
            feet[i * 3 + 1] = (float) (simulation.foot(i).y() - simulation.position.y);
            feet[i * 3 + 2] = (float) (simulation.foot(i).z() - simulation.position.z);
        }
        Quaterniond orientation = simulation.orientation;
        Services.NETWORK.sendToTracking(entity, new GeoWalkerSnapshotS2CPacket(entity.getId(), ChaosTicks.server(), simulation.position.x, simulation.position.y, simulation.position.z, (float) orientation.x, (float) orientation.y, (float) orientation.z, (float) orientation.w, feet));
    }

    private static GeoWalkerSimulation simulation(Entity entity, GeoWalkerEntity walker) {
        GeoWalkerSimulation simulation = SIMULATIONS.get(entity);
        if (simulation == null) {
            simulation = new GeoWalkerSimulation(new GeoWalkerEntityHost(entity, walker));
            SIMULATIONS.put(entity, simulation);
        }
        return simulation;
    }

    static void clearYaw(Entity entity) {
        entity.setYRot(0.0f);
        entity.yRotO = 0.0f;
        entity.setXRot(0.0f);
        entity.xRotO = 0.0f;
        if (entity instanceof LivingEntity living) {
            living.yBodyRot = 0.0f;
            living.yBodyRotO = 0.0f;
            living.yHeadRot = 0.0f;
            living.yHeadRotO = 0.0f;
        }
    }

    public static void receive(Entity entity, GeoWalkerSnapshotS2CPacket packet) {
        if (entity instanceof GeoWalkerEntity) {
            CLIENT_BODIES.computeIfAbsent(entity, ignored -> new ClientBody()).receive(packet);
        }
    }

    static boolean hasClientBody(Entity entity) {
        return CLIENT_BODIES.containsKey(entity);
    }

    static boolean apply(Entity entity, GeoWalkerEntity walker, BakedGeoModel model, GeoFootPose pose, Matrix4fc root, GeoFootPlanting.Channel channel) {
        GeoFootRig rig = walker.getFootRig();
        GeoFootSolver solver = GeoFootSolver.get();
        Vector3d body;
        Quaterniond orientation;
        double[] feet;
        if (channel == GeoFootPlanting.Channel.SERVER) {
            GeoWalkerSimulation simulation = simulation(entity, walker);
            if (!simulation.isBound() && !bind(simulation, solver, model, rig)) return false;
            int legs = simulation.legCount();
            body = new Vector3d(simulation.position);
            orientation = new Quaterniond(simulation.orientation);
            feet = new double[legs * 3];
            for (int i = 0; i < legs; i++) {
                feet[i * 3] = simulation.foot(i).x();
                feet[i * 3 + 1] = simulation.foot(i).y();
                feet[i * 3 + 2] = simulation.foot(i).z();
            }
        } else {
            ClientBody client = CLIENT_BODIES.get(entity);
            if (client == null) return false;
            body = new Vector3d();
            orientation = new Quaterniond();
            float partialTick = RenderUtils.partialTick(Minecraft.getInstance());
            feet = client.interpolate(ChaosTicks.client(partialTick) - PLAYBACK_DELAY, body, orientation);
        }
        if (!solver.measure(model, rig, pose, root) || feet.length != solver.legCount() * 3) return false;
        solver.applyWalker(pose, body, orientation, feet);
        return true;
    }

    static boolean bind(GeoWalkerSimulation simulation, GeoFootSolver solver, BakedGeoModel model, GeoFootRig rig) {
        GeoFootPose rest = new GeoFootPose.Evaluated();
        if (!solver.measure(model, rig, rest, IDENTITY)) return false;
        Vector3f pelvis = solver.pelvisPivot(rest, new Vector3f());
        int legs = solver.legCount();
        Vector3d[] restPositions = new Vector3d[legs];
        Vector3d[] hips = new Vector3d[legs];
        double[] reach = new double[legs];
        double[] fold = new double[legs];
        double[] stepUp = new double[legs];
        double[] stepDown = new double[legs];
        Vector3f hip = new Vector3f();
        for (int i = 0; i < legs; i++) {
            Vector3f sole = solver.worldSole(i);
            restPositions[i] = new Vector3d(pelvis.x - sole.x, 0.0d, pelvis.z - sole.z);
            solver.hipPivot(i, rest, hip);
            hips[i] = new Vector3d(pelvis.x - hip.x, hip.y - pelvis.y, pelvis.z - hip.z);
            reach[i] = solver.reach(i);
            fold[i] = solver.fold(i);
            stepUp[i] = rig.legs().get(i).maxStepUp();
            stepDown[i] = rig.legs().get(i).maxStepDown();
        }
        simulation.bind(restPositions, hips, reach, fold, stepUp, stepDown);
        return true;
    }

    private static final class ClientBody {
        private final Snapshot[] snapshots = new Snapshot[SNAPSHOT_BUFFER];
        private int count;

        private void receive(GeoWalkerSnapshotS2CPacket packet) {
            Snapshot snapshot = new Snapshot(packet.tick(), new Vector3d(packet.x(), packet.y(), packet.z()), new Quaterniond(packet.qx(), packet.qy(), packet.qz(), packet.qw()), packet.feet());
            if (this.count > 0 && (snapshot.tick <= this.snapshots[this.count - 1].tick || snapshot.feet.length != this.snapshots[this.count - 1].feet.length)) {
                this.count = 0;
            }
            if (this.count == this.snapshots.length) {
                System.arraycopy(this.snapshots, 1, this.snapshots, 0, this.count - 1);
                this.count--;
            }
            this.snapshots[this.count++] = snapshot;
        }

        private Vector3d position(double tick, Vector3d body) {
            int next = next(tick);
            Snapshot from = this.snapshots[Math.max(next - 1, 0)];
            return from.position.lerp(this.snapshots[next].position, delta(from, this.snapshots[next], tick), body);
        }

        private double[] interpolate(double tick, Vector3d body, Quaterniond orientation) {
            int next = next(tick);
            Snapshot to = this.snapshots[next];
            Snapshot from = this.snapshots[Math.max(next - 1, 0)];
            double delta = delta(from, to, tick);
            from.position.lerp(to.position, delta, body);
            from.orientation.slerp(to.orientation, delta, orientation);
            double[] feet = new double[to.feet.length];
            for (int i = 0; i < feet.length; i++) {
                double origin = i % 3 == 0 ? body.x : i % 3 == 1 ? body.y : body.z;
                feet[i] = origin + from.feet[i] + (to.feet[i] - from.feet[i]) * delta;
            }
            return feet;
        }

        private int next(double tick) {
            int next = 0;
            while (next < this.count - 1 && this.snapshots[next].tick < tick) next++;
            return next;
        }

        private static double delta(Snapshot from, Snapshot to, double tick) {
            double span = to.tick - from.tick;
            return span <= 0.0d ? 1.0d : Mth.clamp((tick - from.tick) / span, 0.0d, 1.0d);
        }
    }

    private record Snapshot(long tick, Vector3d position, Quaterniond orientation, float[] feet) {
    }
}
