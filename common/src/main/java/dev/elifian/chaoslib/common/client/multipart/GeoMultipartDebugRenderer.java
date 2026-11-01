package dev.elifian.chaoslib.common.client.multipart;

import dev.elifian.chaoslib.common.api.multipart.GeoCompositeEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoEntityPart;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartLocalBox;
import dev.elifian.chaoslib.common.api.multipart.GeoMultipartPartState;
import dev.elifian.chaoslib.common.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.common.api.tick.ChaosTickSpreading;
import dev.elifian.chaoslib.common.multipart.collision.GeoMultipartCollisionView;
import dev.elifian.chaoslib.common.multipart.runtime.GeoMultipartManagerStore;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
//#if MC >= 26.3
//$$ import net.minecraft.gizmos.Gizmos;
//#else
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
//#endif

@ClientOnly
public final class GeoMultipartDebugRenderer {
    private static final int[][] EDGES = {{0, 1}, {0, 2}, {0, 4}, {1, 3}, {1, 5}, {2, 3}, {2, 6}, {3, 7}, {4, 5}, {4, 6}, {5, 7}, {6, 7}};
    private static final float[] CORNER_BUFFER = new float[8 * 3];
    private static final double NEAR_CAMERA_RADIUS_SQUARED = 16.0d * 16.0d;

    private GeoMultipartDebugRenderer() {
    }

    private interface BoxSink {
        void accept(GeoTrackedBonePose pose, double width, double height, double depth, int color);
    }

    private static void collect(Vec3 cameraPos, Frustum frustum, float partialTickBase, BoxSink sink) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null) return;

        double searchRadius = client.options.renderDistance().get() * 16.0;
        double searchRadiusSquared = searchRadius * searchRadius;
        for (GeoMultipartEntity multipart : GeoMultipartManagerStore.entitiesIn(client.level)) {
            if (!((Object) multipart instanceof Entity entity) || entity.level() != client.level || entity.isRemoved() || entity.isSpectator() || entity.distanceToSqr(cameraPos) > searchRadiusSquared || (!multipart.writesOwnMultipartPoses() && !GeoMultipartClientPoseStore.hasPoses(entity))) {
                continue;
            }

            if (entity.distanceToSqr(cameraPos) > NEAR_CAMERA_RADIUS_SQUARED && !frustum.isVisible(multipart.getMultipartBroadPhaseBoundingBox())) {
                continue;
            }

            float partialTick = ChaosTickSpreading.partialTick(entity, partialTickBase);
            if (multipart.writesOwnMultipartPoses()) {
                collectSelfPosedHitboxes(multipart, partialTick, sink);
                continue;
            }

            GeoMultipartClientPoseStore.PoseSnapshot snapshot = GeoMultipartClientPoseStore.snapshot(entity);
            if (snapshot == null || !snapshot.hasPoses()) continue;

            for (GeoEntityPart<?> part : multipart.getMultipartPartManager().getTrackedParts()) {
                if (!multipart.shouldRenderMultipartDebugHitbox(part)) continue;

                GeoTrackedBonePose trackedPose = snapshot.getPoseOrNull(part.getTrackedBoneName(), partialTick);
                if (trackedPose == null) continue;

                GeoTrackedBonePose pose = GeoMultipartHitboxHelper.resolvePartPose(trackedPose, part);
                int color = normalizeDebugColor(multipart.getMultipartDebugHitboxColor(part));
                if (((color >>> 24) & 0xFF) == 0) continue;
                collectPartBoxes(part, pose, color, sink);
            }
        }
    }

    private static void collectSelfPosedHitboxes(GeoMultipartEntity multipart, float partialTick, BoxSink sink) {
        for (GeoMultipartPartState state : GeoMultipartCollisionView.statesOf(multipart)) {
            GeoEntityPart<?> part = state.part();
            if (!multipart.shouldRenderMultipartDebugHitbox(part) || !part.isHitboxEnabled()) continue;

            int color = normalizeDebugColor(multipart.getMultipartDebugHitboxColor(part));
            if (((color >>> 24) & 0xFF) == 0) continue;

            GeoTrackedBonePose pose = state.previousPose().lerp(state.pose(), partialTick);
            collectPartBoxes(part, pose, color, sink);
        }
    }

    private static void collectPartBoxes(GeoEntityPart<?> part, GeoTrackedBonePose pose, int color, BoxSink sink) {
        if (part instanceof GeoCompositeEntityPart<?> composite) {
            for (GeoMultipartLocalBox localBox : composite.getLocalBoxes()) {
                sink.accept(localBox.resolve(pose), localBox.width(), localBox.height(), localBox.depth(), color);
            }
            return;
        }

        sink.accept(pose, part.getBoxWidth(), part.getBoxHeight(), part.getBoxDepth(), color);
    }

    private static int normalizeDebugColor(int color) {
        if ((color & 0xFF000000) == 0 && (color & 0x00FFFFFF) != 0) return color | 0xFF000000;
        return color;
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

//#if MC >= 26.3
    //$$ private static void emitBox(GeoTrackedBonePose pose, double width, double height, double depth, int color) {
        //$$ fillCorners(pose, width, height, depth);
        //$$ for (int[] edge : EDGES) {
            //$$ int fromIndex = edge[0] * 3;
            //$$ int toIndex = edge[1] * 3;
            //$$ Gizmos.line(new Vec3(CORNER_BUFFER[fromIndex], CORNER_BUFFER[fromIndex + 1], CORNER_BUFFER[fromIndex + 2]), new Vec3(CORNER_BUFFER[toIndex], CORNER_BUFFER[toIndex + 1], CORNER_BUFFER[toIndex + 2]), color);
        //$$ }
    //$$ }
//$$
    //$$ public static void emitGizmos(Vec3 cameraPos, Frustum frustum, float partialTick) {
        //$$ collect(cameraPos, frustum, partialTick, GeoMultipartDebugRenderer::emitBox);
    //$$ }
//#else
    public static void onWorldRenderStage(ChaosWorldRenderContext context) {
        if (context.stage() != ChaosWorldRenderStage.AFTER_ENTITIES || context.camera() == null || context.frustum() == null || context.poseStack() == null) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !client.getEntityRenderDispatcher().shouldRenderHitBoxes()) return;

        Vec3 cameraPos = context.camera().getPosition();
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        PoseStack poseStack = context.poseStack();

        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        RenderSystem.disableCull();
        collect(cameraPos, context.frustum(), context.partialTick(),
                (pose, width, height, depth, color) -> drawOrientedBox(poseStack, lines, pose, width, height, depth, color));
        poseStack.popPose();
        RenderSystem.enableCull();
        buffers.endBatch(RenderType.lines());
    }
//#endif

//#if MC < 26.3 && MC >= 1.21.1
    //$$ private static void drawOrientedBox(PoseStack poseStack, VertexConsumer buffer, GeoTrackedBonePose pose, double width, double height, double depth, int color) {
        //$$ fillCorners(pose, width, height, depth);
        //$$ PoseStack.Pose entry = poseStack.last();
        //$$ float alpha = ((color >>> 24) & 0xFF) / 255.0f;
        //$$ float red = ((color >>> 16) & 0xFF) / 255.0f;
        //$$ float green = ((color >>> 8) & 0xFF) / 255.0f;
        //$$ float blue = (color & 0xFF) / 255.0f;
        //$$ for (int[] edge : EDGES) {
            //$$ int fromIndex = edge[0] * 3;
            //$$ int toIndex = edge[1] * 3;
            //$$ float fromX = CORNER_BUFFER[fromIndex];
            //$$ float fromY = CORNER_BUFFER[fromIndex + 1];
            //$$ float fromZ = CORNER_BUFFER[fromIndex + 2];
            //$$ float toX = CORNER_BUFFER[toIndex];
            //$$ float toY = CORNER_BUFFER[toIndex + 1];
            //$$ float toZ = CORNER_BUFFER[toIndex + 2];
            //$$ float dx = toX - fromX;
            //$$ float dy = toY - fromY;
            //$$ float dz = toZ - fromZ;
            //$$ float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            //$$ float nx = length == 0.0f ? 0.0f : dx / length;
            //$$ float ny = length == 0.0f ? 1.0f : dy / length;
            //$$ float nz = length == 0.0f ? 0.0f : dz / length;
            //$$ buffer.addVertex(entry.pose(), fromX, fromY, fromZ).setColor(red, green, blue, alpha).setNormal(entry, nx, ny, nz);
            //$$ buffer.addVertex(entry.pose(), toX, toY, toZ).setColor(red, green, blue, alpha).setNormal(entry, nx, ny, nz);
        //$$ }
    //$$ }
//#elseif MC < 26.3
    private static void drawOrientedBox(PoseStack poseStack, VertexConsumer buffer, GeoTrackedBonePose pose, double width, double height, double depth, int color) {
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
            buffer.vertex(entry.pose(), fromX, fromY, fromZ)
                    .color(red, green, blue, alpha)
                    .normal(entry.normal(), nx, ny, nz)
                    .endVertex();
            buffer.vertex(entry.pose(), toX, toY, toZ)
                    .color(red, green, blue, alpha)
                    .normal(entry.normal(), nx, ny, nz)
                    .endVertex();
        }
    }
//#endif
}
