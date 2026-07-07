package dev.elifian.chaoslib.client.multipart;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.elifian.chaoslib.api.multipart.GeoMultipartEntity;
import dev.elifian.chaoslib.api.multipart.GeoTrackedBonePose;
import dev.elifian.chaoslib.api.multipart.GeoEntityPart;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.Frustum;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.event.RenderLevelStageEvent;

import java.util.ArrayList;

@OnlyIn(Dist.CLIENT)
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

    private GeoMultipartDebugRenderer() {
    }

    public static void onRenderLevelStage(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES) {
            return;
        }

        MinecraftClient client = MinecraftClient.getInstance();
        if (client.world == null || !client.getEntityRenderDispatcher().shouldRenderHitboxes()) {
            return;
        }

        Vec3d cameraPos = event.getCamera().getPos();
        Entity cameraEntity = event.getCamera().getFocusedEntity();
        Frustum frustum = event.getFrustum();
        double searchRadius = client.options.getViewDistance().getValue() * 16.0;
        Box searchBox = Box.of(cameraPos, searchRadius * 2.0, searchRadius * 2.0, searchRadius * 2.0);
        VertexConsumerProvider.Immediate buffers = client.getBufferBuilders().getEntityVertexConsumers();
        VertexConsumer lines = buffers.getBuffer(RenderLayer.getLines());
        MatrixStack poseStack = event.getPoseStack();

        poseStack.push();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        RenderSystem.disableCull();

        for (Entity entity : client.world.getOtherEntities(cameraEntity, searchBox, candidate ->
                candidate instanceof GeoMultipartEntity
                        && !candidate.isSpectator()
                        && GeoMultipartClientPoseStore.hasPoses(candidate))) {
            if (!(entity instanceof GeoMultipartEntity multipart)) {
                continue;
            }

            GeoMultipartClientPoseStore.PoseSnapshot snapshot = GeoMultipartClientPoseStore.snapshot(entity);
            if (snapshot == null || !snapshot.hasPoses()) {
                continue;
            }

            if (!frustum.isVisible(multipart.getMultipartBroadPhaseBoundingBox())) {
                continue;
            }

            for (GeoEntityPart<?> part : multipart.getMultipartPartManager().getTrackedParts()) {
                if (!multipart.shouldRenderMultipartDebugHitbox(part)) {
                    continue;
                }

                GeoTrackedBonePose trackedPose = snapshot.getPoseOrNull(part.getTrackedBoneName(), event.getPartialTick());
                if (trackedPose == null) {
                    continue;
                }

                GeoTrackedBonePose pose = GeoMultipartHitboxHelper.resolvePartPose(trackedPose, part);
                Box enclosingBox = GeoMultipartHitboxHelper.enclosingBox(pose, part);
                if (!frustum.isVisible(enclosingBox)) {
                    continue;
                }
                ArrayList<Vec3d[]> debugBoxes = new ArrayList<>();
                part.appendDebugBoxes(pose, debugBoxes);
                int color = normalizeDebugColor(multipart.getMultipartDebugHitboxColor(part));
                if (((color >>> 24) & 0xFF) == 0) {
                    continue;
                }
                for (Vec3d[] corners : debugBoxes) {
                    drawOrientedBox(poseStack, lines, corners, color);
                }
            }
        }

        poseStack.pop();
        RenderSystem.enableCull();
        buffers.draw(RenderLayer.getLines());
    }

    private static int normalizeDebugColor(int color) {
        if ((color & 0xFF000000) == 0 && (color & 0x00FFFFFF) != 0) {
            return color | 0xFF000000;
        }
        return color;
    }

    private static void drawOrientedBox(MatrixStack poseStack, VertexConsumer buffer, Vec3d[] corners, int color) {
        if (!hasValidCorners(corners)) {
            return;
        }

        MatrixStack.Entry entry = poseStack.peek();
        float alpha = ((color >>> 24) & 0xFF) / 255.0f;
        float red = ((color >>> 16) & 0xFF) / 255.0f;
        float green = ((color >>> 8) & 0xFF) / 255.0f;
        float blue = (color & 0xFF) / 255.0f;
        for (int[] edge : EDGES) {
            Vec3d from = corners[edge[0]];
            Vec3d to = corners[edge[1]];
            float dx = (float) (to.x - from.x);
            float dy = (float) (to.y - from.y);
            float dz = (float) (to.z - from.z);
            float length = (float) Math.sqrt(dx * dx + dy * dy + dz * dz);
            float nx = length == 0.0f ? 0.0f : dx / length;
            float ny = length == 0.0f ? 1.0f : dy / length;
            float nz = length == 0.0f ? 0.0f : dz / length;
            buffer.vertex(entry.getPositionMatrix(), (float) from.x, (float) from.y, (float) from.z)
                    .color(red, green, blue, alpha)
                    .normal(entry.getNormalMatrix(), nx, ny, nz)
                    .next();
            buffer.vertex(entry.getPositionMatrix(), (float) to.x, (float) to.y, (float) to.z)
                    .color(red, green, blue, alpha)
                    .normal(entry.getNormalMatrix(), nx, ny, nz)
                    .next();
        }
    }

    private static boolean hasValidCorners(Vec3d[] corners) {
        if (corners == null || corners.length != 8) {
            return false;
        }

        for (Vec3d corner : corners) {
            if (corner == null
                    || !Double.isFinite(corner.x)
                    || !Double.isFinite(corner.y)
                    || !Double.isFinite(corner.z)) {
                return false;
            }
        }

        return true;
    }
}
