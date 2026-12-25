package dev.elifian.chaoslib.common.client.hitbox;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.common.api.block.ChaosBoxOutline;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxRole;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosBlockHitboxes;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosEntityHitboxes;
import dev.elifian.chaoslib.common.engine.hitbox.ChaosHitboxRays;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.util.RenderUtils;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
//#if MC >= 1.21.1
//$$ import net.minecraft.client.DeltaTracker;
//#endif
//#if MC >= 26.3
//$$ import net.minecraft.client.gui.components.debug.DebugScreenEntries;
//$$ import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
//$$ import net.minecraft.gizmos.Gizmos;
//#else
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
//#endif

/**
 * Draws hitbox parts of blocks and entities: the selection outline of OUTLINE parts, and with entity hitboxes shown
 * (F3+B) every part of the targeted block and of provider entities nearby, with the targeted part's name.
 */
@ClientOnly
public final class ChaosHitboxDebugRenderer {
    private static final int[][] BOX_EDGES = {{0, 1}, {0, 2}, {0, 4}, {1, 3}, {1, 5}, {2, 3}, {2, 6}, {3, 7}, {4, 5}, {4, 6}, {5, 7}, {6, 7}};
    private static final double ENTITY_RANGE = 32.0d;

    private ChaosHitboxDebugRenderer() {
    }

//#if MC >= 1.21.1
    //$$ public static void renderOverlay(GuiGraphics graphics, DeltaTracker ignored) {
//#else
    public static void renderOverlay(GuiGraphics graphics, float ignored) {
//#endif
        Minecraft client = Minecraft.getInstance();
        Entity camera = client.getCameraEntity();
        if (client.level == null || camera == null || isHudHidden(client) || !debugShown(client)) return;
        Vec3 eye = camera.getEyePosition(1.0f);
        Vec3 end = eye.add(camera.getViewVector(1.0f).scale(ENTITY_RANGE));
        Optional<ChaosHitboxRays.Hit> hit = ChaosHitboxRays.nearest(ChaosHitboxPicking.targetedParts(client, 1.0f), null, eye, end, 0.0d);
        if (hit.isEmpty()) return;
        String text = hit.get().part().name();
        int width = client.font.width(text);
        int x = (graphics.guiWidth() - width) / 2;
        int y = graphics.guiHeight() / 2 - 18;
        graphics.fill(x - 3, y - 2, x + width + 3, y + client.font.lineHeight + 2, 0xA0000000);
        graphics.drawString(client.font, text, x, y, 0xFFFFFFFF, true);
    }

    /** Parts drawn with hitboxes shown: the targeted owner's and those of provider entities around the camera. */
    private static List<ChaosHitbox> debugParts(Minecraft client, float partialTick) {
        List<ChaosHitbox> parts = new ArrayList<>(ChaosHitboxPicking.targetedParts(client, partialTick));
        Entity camera = client.getCameraEntity();
        if (camera == null || !ChaosEntityHitboxes.active()) return parts;
        for (Entity entity : client.level.getEntities(camera, camera.getBoundingBox().inflate(ENTITY_RANGE), candidate -> ChaosEntityHitboxes.rig(candidate) != null)) parts.addAll(ChaosEntityHitboxes.parts(entity, partialTick));
        return parts;
    }

    private static Vec3[] corners(ChaosHitbox part) {
        Vec3[] corners = new Vec3[8];
        Quaternionf rotation = part.pose().rotation();
        Vec3 center = part.pose().position();
        for (int i = 0; i < 8; i++) {
            Vector3f point = new Vector3f((float) ((i & 1) == 0 ? -part.width() * 0.5d : part.width() * 0.5d), (float) (((i >> 2) & 1) == 0 ? -part.height() * 0.5d : part.height() * 0.5d), (float) (((i >> 1) & 1) == 0 ? -part.depth() * 0.5d : part.depth() * 0.5d));
            rotation.transform(point);
            corners[i] = center.add(point.x, point.y, point.z);
        }
        return corners;
    }

    /** Creases of the union of the block's OUTLINE parts relative to origin, as x1 y1 z1 x2 y2 z2 runs; null to keep vanilla. */
    private static float[] outlineSegments(BlockPos pos, BlockState state, Vec3 origin) {
        Minecraft client = Minecraft.getInstance();
        List<ChaosHitbox> parts = ChaosBlockHitboxes.parts(client.level, pos, state, RenderUtils.partialTick(client));
        if (!ChaosHitboxRays.covers(parts, ChaosHitboxRole.OUTLINE)) return null;
        ChaosBoxOutline outline = new ChaosBoxOutline();
        for (ChaosHitbox part : parts) {
            if (!part.has(ChaosHitboxRole.OUTLINE)) continue;
            Vec3 center = part.pose().position().subtract(origin);
            Matrix4f transform = new Matrix4f().translation((float) center.x, (float) center.y, (float) center.z).rotate(part.pose().rotation());
            Vector3f half = new Vector3f((float) part.width() * 0.5f, (float) part.height() * 0.5f, (float) part.depth() * 0.5f);
            outline.add(transform, new Vector3f(half).negate(), half);
        }
        return outline.segments();
    }

    private static int color(String name) {
        return Mth.hsvToRgb(((name.hashCode() & 0x7fffffff) % 360) / 360.0f, 0.85f, 1.0f) | 0xFF000000;
    }

    private static boolean debugShown(Minecraft client) {
        return hitboxesShown(client) && ChaosLibClientConfig.get().sodium.showBlockZones;
    }

    private static boolean isHudHidden(Minecraft client) {
//#if MC >= 26.3
        //$$ return client.gui.hud.isHidden();
//#else
        return client.options.hideGui;
//#endif
    }

    private static boolean hitboxesShown(Minecraft client) {
//#if MC >= 26.3
        //$$ return client.debugEntries.isCurrentlyEnabled(DebugScreenEntries.ENTITY_HITBOXES);
//#else
        return client.getEntityRenderDispatcher().shouldRenderHitBoxes();
//#endif
    }

//#if MC >= 26.3
    //$$ public static boolean replacesHitOutline(PoseStack poseStack, MultiBufferSource collector, RenderType renderType, BlockOutlineRenderState outline, int color, float width) {
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ BlockPos pos = outline.pos();
        //$$ float[] segments = outlineSegments(pos, client.level.getBlockState(pos), Vec3.atLowerCornerOf(pos));
        //$$ if (segments == null) return false;
        //$$ if (debugShown(client)) return true;
        //$$ collector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> emitSegments(buffer, pose, segments, color, width));
        //$$ return true;
    //$$ }
//$$
    //$$ private static void emitSegments(VertexConsumer buffer, PoseStack.Pose pose, float[] segments, int color, float width) {
        //$$ for (int index = 0; index < segments.length; index += 6) {
            //$$ Vector3f normal = new Vector3f(segments[index + 3] - segments[index], segments[index + 4] - segments[index + 1], segments[index + 5] - segments[index + 2]).normalize();
            //$$ buffer.addVertex(pose, segments[index], segments[index + 1], segments[index + 2]).setColor(color).setNormal(pose, normal.x, normal.y, normal.z).setLineWidth(width);
            //$$ buffer.addVertex(pose, segments[index + 3], segments[index + 4], segments[index + 5]).setColor(color).setNormal(pose, normal.x, normal.y, normal.z).setLineWidth(width);
        //$$ }
    //$$ }
//$$
    //$$ public static void emitGizmos() {
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ if (client.level == null || !ChaosLibClientConfig.get().sodium.showBlockZones) return;
        //$$ for (ChaosHitbox part : debugParts(client, 1.0f)) {
            //$$ Vec3[] corners = corners(part);
            //$$ int edgeColor = color(part.name());
            //$$ for (int[] edge : BOX_EDGES) Gizmos.line(corners[edge[0]], corners[edge[1]], edgeColor);
        //$$ }
    //$$ }
//#else
    public static void onWorldRenderStage(ChaosWorldRenderContext context) {
        if (context.stage() != ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES || context.camera() == null || context.poseStack() == null) return;
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !debugShown(client)) return;
        List<ChaosHitbox> parts = debugParts(client, context.partialTick());
        if (parts.isEmpty()) return;
        Vec3 cameraPos = context.camera().getPosition();
        PoseStack.Pose pose = context.poseStack().last();
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (ChaosHitbox part : parts) {
            Vec3[] corners = corners(part);
            int edgeColor = color(part.name());
            for (int[] edge : BOX_EDGES) emitLine(lines, pose, corners[edge[0]].subtract(cameraPos), corners[edge[1]].subtract(cameraPos), edgeColor);
        }
        buffers.endBatch(RenderType.lines());
    }

    public static boolean replacesHitOutline(PoseStack poseStack, VertexConsumer consumer, double camX, double camY, double camZ, BlockPos pos, BlockState state) {
        float[] segments = outlineSegments(pos, state, new Vec3(camX, camY, camZ));
        if (segments == null) return false;
        if (debugShown(Minecraft.getInstance())) return true;
        PoseStack.Pose pose = poseStack.last();
        for (int index = 0; index < segments.length; index += 6) emitLine(consumer, pose, new Vec3(segments[index], segments[index + 1], segments[index + 2]), new Vec3(segments[index + 3], segments[index + 4], segments[index + 5]), 0x66000000);
        return true;
    }
//#endif

//#if MC < 26.3 && MC >= 1.21.1
    //$$ private static void emitLine(VertexConsumer lines, PoseStack.Pose pose, Vec3 from, Vec3 to, int argb) {
        //$$ Vec3 normal = to.subtract(from).normalize();
        //$$ lines.addVertex(pose.pose(), (float) from.x, (float) from.y, (float) from.z).setColor(argb).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
        //$$ lines.addVertex(pose.pose(), (float) to.x, (float) to.y, (float) to.z).setColor(argb).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    //$$ }
//#elseif MC < 26.3
    private static void emitLine(VertexConsumer lines, PoseStack.Pose pose, Vec3 from, Vec3 to, int argb) {
        Vec3 normal = to.subtract(from).normalize();
        lines.vertex(pose.pose(), (float) from.x, (float) from.y, (float) from.z).color(argb).normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
        lines.vertex(pose.pose(), (float) to.x, (float) to.y, (float) to.z).color(argb).normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z).endVertex();
    }
//#endif
}
