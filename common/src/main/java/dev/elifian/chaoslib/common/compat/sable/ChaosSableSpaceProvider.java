package dev.elifian.chaoslib.common.compat.sable;

import dev.elifian.chaoslib.common.ChaosLib;
import dev.elifian.chaoslib.common.api.render.ChaosRenderSpaceProvider;
import dev.elifian.chaoslib.common.platform.Services;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;
import org.joml.Matrix4d;
import org.joml.Quaterniondc;
import org.joml.Vector3dc;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;

public final class ChaosSableSpaceProvider implements ChaosRenderSpaceProvider {
    private static final String COMPANION_CLASS = "dev.ryanhcode.sable.companion.SableCompanion";
    private static final String CLIENT_SUB_LEVEL_CLASS = "dev.ryanhcode.sable.companion.ClientSubLevelAccess";
    private static final String POSE_CLASS = "dev.ryanhcode.sable.companion.math.Pose3dc";

    public static boolean isAvailable() {
        return Handles.COMPANION != null;
    }

    @Override
    public @Nullable Object spaceAt(Level level, int sectionX, int sectionY, int sectionZ) {
        try {
            return Handles.GET_CONTAINING.invoke(Handles.COMPANION, level, sectionX, sectionZ);
        } catch (Throwable failure) {
            throw Handles.fail(failure);
        }
    }

    @Override
    public boolean storageToWorld(Object space, float partialTick, Matrix4d target) {
        if (!Handles.CLIENT_SUB_LEVEL.isInstance(space)) {
            return false;
        }
        try {
            Object pose = Handles.RENDER_POSE.invoke(space, partialTick);
            Vector3dc position = (Vector3dc) Handles.POSITION.invoke(pose);
            Quaterniondc orientation = (Quaterniondc) Handles.ORIENTATION.invoke(pose);
            Vector3dc rotationPoint = (Vector3dc) Handles.ROTATION_POINT.invoke(pose);
            Vector3dc scale = (Vector3dc) Handles.SCALE.invoke(pose);
            target.translation(position).rotate(orientation).scale(scale)
                    .translate(-rotationPoint.x(), -rotationPoint.y(), -rotationPoint.z());
            return true;
        } catch (Throwable failure) {
            throw Handles.fail(failure);
        }
    }

    private static final class Handles {
        private static final @Nullable Object COMPANION;
        private static final MethodHandle GET_CONTAINING;
        private static final Class<?> CLIENT_SUB_LEVEL;
        private static final MethodHandle RENDER_POSE;
        private static final MethodHandle POSITION;
        private static final MethodHandle ORIENTATION;
        private static final MethodHandle ROTATION_POINT;
        private static final MethodHandle SCALE;

        static {
            Object companion = null;
            MethodHandle getContaining = null;
            Class<?> clientSubLevel = Object.class;
            MethodHandle renderPose = null;
            MethodHandle position = null;
            MethodHandle orientation = null;
            MethodHandle rotationPoint = null;
            MethodHandle scale = null;
            if (Services.PLATFORM.isModLoaded("sable")) {
                try {
                    MethodHandles.Lookup lookup = MethodHandles.publicLookup();
                    Class<?> companionType = Class.forName(COMPANION_CLASS);
                    Class<?> pose = Class.forName(POSE_CLASS);
                    clientSubLevel = Class.forName(CLIENT_SUB_LEVEL_CLASS);
                    getContaining = lookup.unreflect(
                            companionType.getMethod("getContaining", Level.class, int.class, int.class));
                    renderPose = lookup.unreflect(clientSubLevel.getMethod("renderPose", float.class));
                    position = lookup.unreflect(pose.getMethod("position"));
                    orientation = lookup.unreflect(pose.getMethod("orientation"));
                    rotationPoint = lookup.unreflect(pose.getMethod("rotationPoint"));
                    scale = lookup.unreflect(pose.getMethod("scale"));
                    companion = companionType.getField("INSTANCE").get(null);
                } catch (ReflectiveOperationException | LinkageError | RuntimeException failure) {
                    ChaosLib.LOGGER.warn("Sable is loaded but its companion API did not match; "
                            + "sub-levels fall back to transforms detected from their section draws", failure);
                    companion = null;
                }
            }
            COMPANION = companion;
            GET_CONTAINING = getContaining;
            CLIENT_SUB_LEVEL = clientSubLevel;
            RENDER_POSE = renderPose;
            POSITION = position;
            ORIENTATION = orientation;
            ROTATION_POINT = rotationPoint;
            SCALE = scale;
        }

        private static RuntimeException fail(Throwable failure) {
            if (failure instanceof RuntimeException runtime) {
                return runtime;
            }
            if (failure instanceof Error error) {
                throw error;
            }
            return new IllegalStateException(failure);
        }
    }
}
