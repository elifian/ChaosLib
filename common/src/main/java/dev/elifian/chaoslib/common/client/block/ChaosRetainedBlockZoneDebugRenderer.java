package dev.elifian.chaoslib.common.client.block;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlockInteraction;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
//#if MC >= 1.21.1
//$$ import net.minecraft.client.DeltaTracker;
//#endif
//#if MC >= 26.3
//$$ import net.minecraft.client.gui.components.debug.DebugScreenEntries;
//$$ import net.minecraft.client.renderer.state.level.BlockOutlineRenderState;
//$$ import net.minecraft.gizmos.GizmoStyle;
//$$ import net.minecraft.gizmos.Gizmos;
//#else
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
import net.minecraft.client.renderer.GameRenderer;
//#endif

@ClientOnly
public final class ChaosRetainedBlockZoneDebugRenderer {
    private static final int[][] BOX_EDGES = {{0, 1}, {0, 2}, {0, 4}, {1, 3}, {1, 5}, {2, 3}, {2, 6}, {3, 7}, {4, 5}, {4, 6}, {5, 7}, {6, 7}};
    private static final Direction[] FACES = Direction.values();
    private static final Map<Direction, float[]> FACE_COLORS = Map.of(Direction.WEST, new float[]{0.55f, 0.08f, 0.08f}, Direction.EAST, new float[]{1.0f, 0.2f, 0.2f}, Direction.DOWN, new float[]{0.08f, 0.55f, 0.08f}, Direction.UP, new float[]{0.2f, 1.0f, 0.2f}, Direction.NORTH, new float[]{0.08f, 0.18f, 0.55f}, Direction.SOUTH, new float[]{0.2f, 0.4f, 1.0f});
    private static final float ZONE_SATURATION = 0.85f;
    private static final float ZONE_BRIGHTNESS = 1.0f;
    private static final float FACE_FILL_ALPHA = 0.35f;
    private static final double LINE_INFLATE = 0.0025d;

    private ChaosRetainedBlockZoneDebugRenderer() {
    }

//#if MC >= 1.21.1
    //$$ public static void renderOverlay(GuiGraphics graphics, DeltaTracker ignored) {
//#else
    public static void renderOverlay(GuiGraphics graphics, float ignored) {
//#endif
        Minecraft client = Minecraft.getInstance();
        if (client.level == null || isHudHidden(client) || !hitboxesShown(client) || !ChaosLibClientConfig.get().sodium.showBlockZones || !(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos pos = hit.getBlockPos();
        BlockState state = client.level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChaosRetainedBlock block)) return;

        List<Zone> zones = zonesFor(pos, state, block);
        String part = ChaosRetainedBlockInteraction.resolvePart(block, state, hit).orElse(null);
        Zone zone = findHoveredZone(zones, part, hit.getLocation());
        if (zone == null) return;

        String text = zone.part();
        if (zone.usesFaces()) {
            Direction localFace = ChaosRetainedBlockInteraction.resolveLocalFace(block, state, hit.getDirection());
            text += " \u00b7 " + faceLabel(localFace);
        }
        int width = client.font.width(text);
        int x = (graphics.guiWidth() - width) / 2;
        int y = graphics.guiHeight() / 2 - 18;
        graphics.fill(x - 3, y - 2, x + width + 3, y + client.font.lineHeight + 2, 0xA0000000);
//#if MC >= 26.3
        //$$ graphics.text(client.font, text, x, y, 0xFFFFFFFF, true);
//#else
        graphics.drawString(client.font, text, x, y, 0xFFFFFFFF, true);
//#endif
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

    private static List<Zone> zonesFor(BlockPos pos, BlockState state, ChaosRetainedBlock block) {
        Map<String, AABB> boxes = ChaosRetainedBlockInteraction.resolvePartBoxes(block, state);
        Map<String, ChaosAnimatedBlockInteraction.AnimatedPart> animated = ChaosAnimatedBlockInteraction.resolve(pos, state, block);
        List<Zone> zones = new ArrayList<>(boxes.size());
        for (Map.Entry<String, AABB> entry : boxes.entrySet()) {
            float[] color = colorForKey(entry.getKey());
            ChaosAnimatedBlockInteraction.AnimatedPart animatedPart = animated.get(entry.getKey());
            if (animatedPart != null) {
                AABB enclosing = animatedPart.pose().computeEnclosingBox(animatedPart.width(), animatedPart.height(), animatedPart.depth());
                zones.add(new Zone(entry.getKey(), enclosing, orientedCorners(animatedPart), color, block.usesInteractionFaces(state, entry.getKey())));
            } else {
                AABB world = entry.getValue().move(pos.getX(), pos.getY(), pos.getZ()).inflate(LINE_INFLATE);
                zones.add(new Zone(entry.getKey(), world, boxCorners(world), color, block.usesInteractionFaces(state, entry.getKey())));
            }
        }
        return List.copyOf(zones);
    }

    private static Zone findHoveredZone(List<Zone> zones, String part, Vec3 hit) {
        if (part != null) {
            for (Zone zone : zones) {
                if (zone.part().equals(part)) return zone;
            }
        }

        Zone closest = null;
        double closestDistance = Double.POSITIVE_INFINITY;
        for (Zone zone : zones) {
            AABB box = zone.box();
            double dx = Math.max(Math.max(box.minX - hit.x, 0.0d), hit.x - box.maxX);
            double dy = Math.max(Math.max(box.minY - hit.y, 0.0d), hit.y - box.maxY);
            double dz = Math.max(Math.max(box.minZ - hit.z, 0.0d), hit.z - box.maxZ);
            double distance = dx * dx + dy * dy + dz * dz;
            if (distance < closestDistance) {
                closestDistance = distance;
                closest = zone;
            }
        }
        return closest;
    }

    private static String faceLabel(Direction face) {
        return switch (face) {
            case DOWN -> "D";
            case UP -> "U";
            case NORTH -> "N";
            case SOUTH -> "S";
            case WEST -> "W";
            case EAST -> "E";
        };
    }

    private static float[] colorForKey(String key) {
        float hue = ((key.hashCode() & 0x7fffffff) % 360) / 360.0f;
        return hsvToRgb(hue, ZONE_SATURATION, ZONE_BRIGHTNESS);
    }

    private static float[] hsvToRgb(float hue, float saturation, float value) {
        int sector = (int) (hue * 6.0f);
        float fraction = hue * 6.0f - sector;
        float low = value * (1.0f - saturation);
        float falling = value * (1.0f - fraction * saturation);
        float rising = value * (1.0f - (1.0f - fraction) * saturation);
        return switch (sector % 6) {
            case 0 -> new float[]{value, rising, low};
            case 1 -> new float[]{falling, value, low};
            case 2 -> new float[]{low, value, rising};
            case 3 -> new float[]{low, falling, value};
            case 4 -> new float[]{rising, low, value};
            default -> new float[]{value, low, falling};
        };
    }

    private static Vec3[] faceCorners(Vec3[] corners, Direction face) {
        int[] indices = switch (face) {
            case DOWN -> new int[]{0, 1, 3, 2};
            case UP -> new int[]{4, 6, 7, 5};
            case NORTH -> new int[]{4, 5, 1, 0};
            case SOUTH -> new int[]{2, 3, 7, 6};
            case WEST -> new int[]{0, 2, 6, 4};
            case EAST -> new int[]{5, 7, 3, 1};
        };
        return new Vec3[]{corners[indices[0]], corners[indices[1]], corners[indices[2]], corners[indices[3]]};
    }

    private static Vec3[] boxCorners(AABB box) {
        float[] xs = {(float) box.minX, (float) box.maxX};
        float[] ys = {(float) box.minY, (float) box.maxY};
        float[] zs = {(float) box.minZ, (float) box.maxZ};
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++) corners[i] = new Vec3(xs[i & 1], ys[(i >> 2) & 1], zs[(i >> 1) & 1]);
        return corners;
    }

    private static Vec3[] orientedCorners(ChaosAnimatedBlockInteraction.AnimatedPart part) {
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

    private record Zone(String part, AABB box, Vec3[] corners, float red, float green, float blue, boolean usesFaces) {
        Zone(String part, AABB box, Vec3[] corners, float[] rgb, boolean usesFaces) {
            this(part, box, corners, rgb[0], rgb[1], rgb[2], usesFaces);
        }
    }

//#if MC < 26.3
    private static void drawBoxEdges(VertexConsumer lines, PoseStack.Pose pose, Vec3[] corners, float red, float green, float blue) {
        for (int[] edge : BOX_EDGES) {
            Vec3 from = corners[edge[0]];
            Vec3 to = corners[edge[1]];
            Vec3 normal = to.subtract(from).normalize();
            emitLineVertex(lines, pose, from, normal, red, green, blue);
            emitLineVertex(lines, pose, to, normal, red, green, blue);
        }
    }

    private static void emitFillVertex(BufferBuilder fill, PoseStack.Pose pose, Vec3 point, float red, float green, float blue) {
        emitVertex(fill, pose, point, red, green, blue, FACE_FILL_ALPHA);
    }

    public static void onWorldRenderStage(ChaosWorldRenderContext context) {
        if (context.stage() != ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES || context.camera() == null || context.poseStack() == null) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !client.getEntityRenderDispatcher().shouldRenderHitBoxes() || !ChaosLibClientConfig.get().sodium.showBlockZones) {
            return;
        }

        if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;

        BlockPos pos = hit.getBlockPos();
        BlockState state = client.level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChaosRetainedBlock block) || block.getInteractionParts(state).length == 0) {
            return;
        }

        List<Zone> zones = zonesFor(pos, state, block);
        if (zones.isEmpty()) return;

        Vec3 cameraPos = context.camera().getPosition();
        PoseStack poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        PoseStack.Pose pose = poseStack.last();
        RenderSystem.depthMask(false);

        drawZoneFaces(zones, pose);

        RenderSystem.depthMask(true);

        drawZoneEdges(client, zones, pose);
        poseStack.popPose();

        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    private static void drawZoneFaces(List<Zone> zones, PoseStack.Pose pose) {
        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.polygonOffset(-3.0f, -3.0f);
        RenderSystem.enablePolygonOffset();

        BufferBuilder fill = beginFill();
        for (Zone zone : zones) {
            if (!zone.usesFaces()) continue;
            for (Direction face : FACES) {
                float[] faceColor = FACE_COLORS.get(face);
                Vec3[] corners = faceCorners(zone.corners(), face);
                emitFillVertex(fill, pose, corners[0], faceColor[0], faceColor[1], faceColor[2]);
                emitFillVertex(fill, pose, corners[1], faceColor[0], faceColor[1], faceColor[2]);
                emitFillVertex(fill, pose, corners[2], faceColor[0], faceColor[1], faceColor[2]);
                emitFillVertex(fill, pose, corners[0], faceColor[0], faceColor[1], faceColor[2]);
                emitFillVertex(fill, pose, corners[2], faceColor[0], faceColor[1], faceColor[2]);
                emitFillVertex(fill, pose, corners[3], faceColor[0], faceColor[1], faceColor[2]);
            }
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
        drawFill(fill);
        RenderSystem.polygonOffset(0.0f, 0.0f);
        RenderSystem.disablePolygonOffset();
    }

    private static void drawZoneEdges(Minecraft client, List<Zone> zones, PoseStack.Pose pose) {
        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (Zone zone : zones) drawBoxEdges(lines, pose, zone.corners(), zone.red(), zone.green(), zone.blue());
        buffers.endBatch(RenderType.lines());
    }

    public static boolean renderRetainedOutline(PoseStack poseStack, VertexConsumer consumer, double cameraX, double cameraY, double cameraZ, BlockPos pos, BlockState state, ChaosRetainedBlock block) {
        Minecraft client = Minecraft.getInstance();
        if (!(client.hitResult instanceof BlockHitResult hit) || !hit.getBlockPos().equals(pos)) return false;
        List<Zone> zones = zonesFor(pos, state, block);
        if (zones.isEmpty()) return false;
        PoseStack.Pose pose = poseStack.last();
        for (Zone zone : zones) {
            Vec3[] corners = zone.corners();
            for (int[] edge : BOX_EDGES) {
                Vec3 from = corners[edge[0]];
                Vec3 to = corners[edge[1]];
                float nx = (float) (to.x - from.x);
                float ny = (float) (to.y - from.y);
                float nz = (float) (to.z - from.z);
                float inverseLength = (float) (1.0d / Math.max(1.0e-8d, Math.sqrt(nx * nx + ny * ny + nz * nz)));
                nx *= inverseLength;
                ny *= inverseLength;
                nz *= inverseLength;
                emitOutlineVertex(consumer, pose, from.subtract(cameraX, cameraY, cameraZ), nx, ny, nz);
                emitOutlineVertex(consumer, pose, to.subtract(cameraX, cameraY, cameraZ), nx, ny, nz);
            }
        }
        return true;
    }
//#endif

//#if MC < 26.3 && MC >= 1.21.1
    //$$ private static void emitLineVertex(VertexConsumer lines, PoseStack.Pose pose, Vec3 point, Vec3 normal, float red, float green, float blue) {
        //$$ lines.addVertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z).setColor(red, green, blue, 1.0f).setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
    //$$ }
//$$
    //$$ private static BufferBuilder beginFill() {
        //$$ return Tesselator.getInstance().begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
    //$$ }
//$$
    //$$ private static void drawFill(BufferBuilder fill) {
        //$$ BufferUploader.drawWithShader(fill.buildOrThrow());
    //$$ }
//$$
    //$$ private static void emitVertex(BufferBuilder fill, PoseStack.Pose pose, Vec3 point, float red, float green, float blue, float alpha) {
        //$$ fill.addVertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z).setColor(red, green, blue, alpha);
    //$$ }
//$$
    //$$ private static void emitOutlineVertex(VertexConsumer consumer, PoseStack.Pose pose, Vec3 point, float nx, float ny, float nz) {
        //$$ consumer.addVertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z).setColor(0, 0, 0, 102).setNormal(pose, nx, ny, nz);
    //$$ }
//#elseif MC < 26.3
    private static void emitLineVertex(VertexConsumer lines, PoseStack.Pose pose, Vec3 point, Vec3 normal, float red, float green, float blue) {
        lines.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                .color(red, green, blue, 1.0f)
                .normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z)
                .endVertex();
    }

    private static BufferBuilder beginFill() {
        BufferBuilder fill = Tesselator.getInstance().getBuilder();
        fill.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
        return fill;
    }

    private static void drawFill(BufferBuilder fill) {
        BufferUploader.drawWithShader(fill.end());
    }

    private static void emitVertex(BufferBuilder fill, PoseStack.Pose pose, Vec3 point, float red, float green, float blue, float alpha) {
        fill.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z).color(red, green, blue, alpha).endVertex();
    }

    private static void emitOutlineVertex(VertexConsumer consumer, PoseStack.Pose pose, Vec3 point, float nx, float ny, float nz) {
        consumer.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                .color(0.0f, 0.0f, 0.0f, 0.4f)
                .normal(pose.normal(), nx, ny, nz)
                .endVertex();
    }
//#endif

//#if MC >= 26.3
    //$$ public static boolean replacesHitOutline(PoseStack poseStack, MultiBufferSource collector, RenderType renderType, BlockOutlineRenderState outline, int color, float width) {
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ BlockPos pos = outline.pos();
        //$$ BlockState state = client.level.getBlockState(pos);
        //$$ if (!(state.getBlock() instanceof ChaosRetainedBlock block)) return false;
        //$$ if (hitboxesShown(client) && ChaosLibClientConfig.get().sodium.showBlockZones) return true;
//$$
        //$$ List<Zone> zones = zonesFor(pos, state, block);
        //$$ if (zones.isEmpty()) return false;
//$$
        //$$ collector.submitCustomGeometry(poseStack, renderType, (pose, buffer) -> {
            //$$ for (Zone zone : zones) {
                //$$ Vec3[] corners = zone.corners();
                //$$ for (int[] edge : BOX_EDGES) {
                    //$$ emitOutlineEdge(buffer, pose, corners[edge[0]].subtract(pos.getX(), pos.getY(), pos.getZ()), corners[edge[1]].subtract(pos.getX(), pos.getY(), pos.getZ()), color, width);
                //$$ }
            //$$ }
        //$$ });
        //$$ return true;
    //$$ }
//$$
    //$$ private static void emitOutlineEdge(VertexConsumer buffer, PoseStack.Pose pose, Vec3 from, Vec3 to, int color, float width) {
        //$$ float nx = (float) (to.x - from.x);
        //$$ float ny = (float) (to.y - from.y);
        //$$ float nz = (float) (to.z - from.z);
        //$$ float inverseLength = (float) (1.0d / Math.max(1.0e-8d, Math.sqrt(nx * nx + ny * ny + nz * nz)));
        //$$ nx *= inverseLength;
        //$$ ny *= inverseLength;
        //$$ nz *= inverseLength;
        //$$ buffer.addVertex(pose, (float) from.x, (float) from.y, (float) from.z)
                //$$ .setColor(color)
                //$$ .setNormal(pose, nx, ny, nz)
                //$$ .setLineWidth(width);
        //$$ buffer.addVertex(pose, (float) to.x, (float) to.y, (float) to.z)
                //$$ .setColor(color)
                //$$ .setNormal(pose, nx, ny, nz)
                //$$ .setLineWidth(width);
    //$$ }
//$$
    //$$ public static void emitGizmos() {
        //$$ Minecraft client = Minecraft.getInstance();
        //$$ if (client.level == null || !ChaosLibClientConfig.get().sodium.showBlockZones) return;
//$$
        //$$ if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
//$$
        //$$ BlockPos pos = hit.getBlockPos();
        //$$ BlockState state = client.level.getBlockState(pos);
        //$$ if (!(state.getBlock() instanceof ChaosRetainedBlock block) || block.getInteractionParts(state).length == 0) {
            //$$ return;
        //$$ }
//$$
        //$$ for (Zone zone : zonesFor(pos, state, block)) {
            //$$ if (zone.usesFaces()) {
                //$$ for (Direction face : FACES) {
                    //$$ float[] faceColor = FACE_COLORS.get(face);
                    //$$ Vec3[] corners = faceCorners(zone.corners(), face);
                    //$$ Gizmos.rect(corners[0], corners[1], corners[2], corners[3], GizmoStyle.fill(argb(faceColor[0], faceColor[1], faceColor[2], FACE_FILL_ALPHA)));
                //$$ }
            //$$ }
            //$$ int edgeColor = argb(zone.red(), zone.green(), zone.blue(), 1.0f);
            //$$ for (int[] edge : BOX_EDGES) Gizmos.line(zone.corners()[edge[0]], zone.corners()[edge[1]], edgeColor);
        //$$ }
    //$$ }
//$$
    //$$ private static int argb(float red, float green, float blue, float alpha) {
        //$$ return ((int) (alpha * 255.0f) << 24) | ((int) (red * 255.0f) << 16) | ((int) (green * 255.0f) << 8) | (int) (blue * 255.0f);
    //$$ }
//#else
    public static boolean replacesHitOutline(PoseStack poseStack, VertexConsumer consumer, double camX, double camY, double camZ, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof ChaosRetainedBlock block)) return false;
        if (Minecraft.getInstance().getEntityRenderDispatcher().shouldRenderHitBoxes() && ChaosLibClientConfig.get().sodium.showBlockZones) {
            return true;
        }
        return renderRetainedOutline(poseStack, consumer, camX, camY, camZ, pos, state, block);
    }
//#endif
}
