package dev.elifian.chaoslib.client.multipart;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.api.multipart.GeoCompositeEntityPart;
import dev.elifian.chaoslib.api.multipart.GeoMultipartLocalBox;
import dev.elifian.chaoslib.multipart.collision.GeoMultipartCollisionView;
import dev.elifian.chaoslib.multipart.runtime.GeoMultipartManagerStore;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.client.renderer.RenderType;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStage;

@ClientOnly
public final class GeoMultipartDebugRenderer {
    private static final int[][] EDGES = {
            {0, 1}, {0, 2}, {0, 4},
            {1, 3}, {1, 5},
            {2, 3}, {2, 6},
            {3, 7},
            {4, 5}, {4, 6},
            {5, 7},
            {6, 7}
    };
    private static final float[] CORNER_BUFFER = new float[8 * 3];
    private static final double NEAR_CAMERA_RADIUS_SQUARED = 16.0d * 16.0d;

    private GeoMultipartDebugRenderer() {
    }

    public static void onWorldRenderStage(ChaosWorldRenderContext context) {
        if (context.stage() != ChaosWorldRenderStage.AFTER_ENTITIES
                || context.camera() == null
                || context.frustum() == null
                || context.poseStack() == null) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !client.getEntityRenderDispatcher().shouldRenderHitBoxes()) {
            return;
        }

        Vec3 cameraPos = context.camera().getPosition();
        Frustum frustum = context.frustum();
        double searchRadius = client.options.renderDistance().get() * 16.0;
        double searchRadiusSquared = searchRadius * searchRadius;
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PoseStack poseStack = context.poseStack();

        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        RenderSystem.disableCull();

        for (GeoMultipartEntity multipart : GeoMultipartManagerStore.snapshotEntities()) {
            if (!((Object) multipart instanceof Entity entity)
                    || entity.level() != client.level
                    || entity.isRemoved()
                    || entity.isSpectator()
                    || entity.distanceToSqr(cameraPos) > searchRadiusSquared
                    || (!multipart.writesOwnMultipartPoses() && !GeoMultipartClientPoseStore.hasPoses(entity))) {
                continue;
            }

            if (entity.distanceToSqr(cameraPos) > NEAR_CAMERA_RADIUS_SQUARED
                    && !frustum.isVisible(multipart.getMultipartBroadPhaseBoundingBox())) {
                continue;
            }

            if (multipart.writesOwnMultipartPoses()) {
                drawSelfPosedHitboxes(poseStack, lines, multipart, context.partialTick());
                continue;
            }

            GeoMultipartClientPoseStore.PoseSnapshot snapshot = GeoMultipartClientPoseStore.snapshot(entity);
            if (snapshot == null || !snapshot.hasPoses()) {
                continue;
            }

            for (GeoEntityPart<?> part : multipart.getMultipartPartManager().getTrackedParts()) {
                if (!multipart.shouldRenderMultipartDebugHitbox(part)) {
                    continue;
                }

                // Blend between the last two buffered server frames at this exact render frame's partial
                // tick, matching how the self-posed path below and the retained-engine visual mesh both
                // interpolate; sampling the current tick-boundary frame alone would only update once per
                // game tick (20 Hz) and visibly stutter and lag behind the per-frame-interpolated mesh.
                GeoTrackedBonePose trackedPose =
                        snapshot.getPoseOrNull(part.getTrackedBoneName(), context.partialTick());
                if (trackedPose == null) {
                    continue;
                }

                GeoTrackedBonePose pose = GeoMultipartHitboxHelper.resolvePartPose(trackedPose, part);
                int color = normalizeDebugColor(multipart.getMultipartDebugHitboxColor(part));
                if (((color >>> 24) & 0xFF) == 0) {
                    continue;
                }
                drawPartBoxes(poseStack, lines, part, pose, color);
            }
        }

        poseStack.popPose();
        RenderSystem.enableCull();
        buffers.endBatch(RenderType.lines());
    }

    /**
     * Draws hitboxes of an owner that poses its parts itself, whose poses live on the parts rather than
     * in the client pose store.
     */
    private static void drawSelfPosedHitboxes(
            PoseStack poseStack,
            VertexConsumer lines,
            GeoMultipartEntity multipart,
            float partialTick
    ) {
        for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
            GeoEntityPart<?> part = state.part();
            if (!multipart.shouldRenderMultipartDebugHitbox(part) || !part.isHitboxEnabled()) {
                continue;
            }

            int color = normalizeDebugColor(multipart.getMultipartDebugHitboxColor(part));
            if (((color >>> 24) & 0xFF) == 0) {
                continue;
            }

            GeoTrackedBonePose pose = state.previousPose().lerp(state.pose(), partialTick);
            drawPartBoxes(poseStack, lines, part, pose, color);
        }
    }

    private static void drawPartBoxes(
            PoseStack poseStack,
            VertexConsumer lines,
            GeoEntityPart<?> part,
            GeoTrackedBonePose pose,
            int color
    ) {
        if (part instanceof GeoCompositeEntityPart<?> composite) {
            for (GeoMultipartLocalBox localBox : composite.getLocalBoxes()) {
                drawOrientedBox(
                        poseStack,
                        lines,
                        localBox.resolve(pose),
                        localBox.width(),
                        localBox.height(),
                        localBox.depth(),
                        color
                );
            }
            return;
        }

        drawOrientedBox(
                poseStack,
                lines,
                pose,
                part.getBoxWidth(),
                part.getBoxHeight(),
                part.getBoxDepth(),
                color
        );
    }

    private static int normalizeDebugColor(int color) {
        if ((color & 0xFF000000) == 0 && (color & 0x00FFFFFF) != 0) {
            return color | 0xFF000000;
        }
        return color;
    }

    private static void drawOrientedBox(
            PoseStack poseStack,
            VertexConsumer buffer,
            GeoTrackedBonePose pose,
            double width,
            double height,
            double depth,
            int color
    ) {
        fillCorners(pose, width, height, depth);
        PoseStack.Pose entry = poseStack.last();
        float alpha = ((color >>> 24) & 0xFF) / 255.0f;
        float red = ((color >>> 16) & 0xFF) / 255.0f;
        float green = ((color >>> 8) & 0xFF) / 255.0f;
        float blue = (color & 0xFF) / 255.0f;
        for (int[] edge : EDGES) {
            int fromIndex = edge[0] * 3;
            int toIndex = edge[1] * 3;
            float fromX = CORNER_BUFFER[fromIndex];
            float fromY = CORNER_BUFFER[fromIndex + 1];
            float fromZ = CORNER_BUFFER[fromIndex + 2];
            float toX = CORNER_BUFFER[toIndex];
            float toY = CORNER_BUFFER[toIndex + 1];
            float toZ = CORNER_BUFFER[toIndex + 2];
            float dx = toX - fromX;
            float dy = toY - fromY;
            float dz = toZ - fromZ;
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            float nx = length == 0.0f ? 0.0f : dx / length;
            float ny = length == 0.0f ? 1.0f : dy / length;
            float nz = length == 0.0f ? 0.0f : dz / length;
//#if MC >= 1.21.1
            buffer.addVertex(entry.pose(), fromX, fromY, fromZ)
                    .setColor(red, green, blue, alpha)
                    .setNormal(entry, nx, ny, nz);
            buffer.addVertex(entry.pose(), toX, toY, toZ)
                    .setColor(red, green, blue, alpha)
                    .setNormal(entry, nx, ny, nz);
//#else
            //$$ buffer.vertex(entry.pose(), fromX, fromY, fromZ)
                    //$$ .color(red, green, blue, alpha)
                    //$$ .normal(entry.normal(), nx, ny, nz)
                    //$$ .endVertex();
            //$$ buffer.vertex(entry.pose(), toX, toY, toZ)
                    //$$ .color(red, green, blue, alpha)
                    //$$ .normal(entry.normal(), nx, ny, nz)
                    //$$ .endVertex();
//#endif
        }
    }

    private static void fillCorners(GeoTrackedBonePose pose, double width, double height, double depth) {
        double qx = pose.qx();
        double qy = pose.qy();
        double qz = pose.qz();
        double qw = pose.qw();
        double lengthSquared = qx * qx + qy * qy + qz * qz + qw * qw;
        if (lengthSquared > 0.0d && Math.abs(lengthSquared - 1.0d) > 1.0E-9d) {
            double inverseLength = 1.0d / Math.sqrt(lengthSquared);
            qx *= inverseLength;
            qy *= inverseLength;
            qz *= inverseLength;
            qw *= inverseLength;
        }

        double m00 = 1.0d - 2.0d * (qy * qy + qz * qz);
        double m01 = 2.0d * (qx * qy - qw * qz);
        double m02 = 2.0d * (qx * qz + qw * qy);
        double m10 = 2.0d * (qx * qy + qw * qz);
        double m11 = 1.0d - 2.0d * (qx * qx + qz * qz);
        double m12 = 2.0d * (qy * qz - qw * qx);
        double m20 = 2.0d * (qx * qz - qw * qy);
        double m21 = 2.0d * (qy * qz + qw * qx);
        double m22 = 1.0d - 2.0d * (qx * qx + qy * qy);
        double halfWidth = width * 0.5d;
        double halfHeight = height * 0.5d;
        double halfDepth = depth * 0.5d;
        int index = 0;
        for (int xSign = -1; xSign <= 1; xSign += 2) {
            double localX = halfWidth * xSign;
            for (int ySign = -1; ySign <= 1; ySign += 2) {
                double localY = halfHeight * ySign;
                for (int zSign = -1; zSign <= 1; zSign += 2) {
                    double localZ = halfDepth * zSign;
                    CORNER_BUFFER[index++] = (float) (pose.x() + m00 * localX + m01 * localY + m02 * localZ);
                    CORNER_BUFFER[index++] = (float) (pose.y() + m10 * localX + m11 * localY + m12 * localZ);
                    CORNER_BUFFER[index++] = (float) (pose.z() + m20 * localX + m21 * localY + m22 * localZ);
                }
            }
        }
    }
}
