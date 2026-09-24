package dev.elifian.chaoslib.client.block;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
//#if MC >= 1.21.1
import com.mojang.blaze3d.vertex.BufferUploader;
//#else
//$$ import com.mojang.blaze3d.vertex.BufferUploader;
//#endif
import dev.elifian.chaoslib.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.api.block.ChaosRetainedBlockInteraction;
import dev.elifian.chaoslib.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.platform.ClientOnly;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.platform.render.ChaosWorldRenderStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
//#if MC >= 1.21.1
import net.minecraft.client.DeltaTracker;
//#endif
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@ClientOnly
public final class ChaosRetainedBlockZoneDebugRenderer {
    private static final int[][] BOX_EDGES = {
            {0, 1}, {0, 2}, {0, 4},
            {1, 3}, {1, 5},
            {2, 3}, {2, 6},
            {3, 7},
            {4, 5}, {4, 6},
            {5, 7},
            {6, 7}
    };
    private static final Direction[] FACES = Direction.values();
    private static final Map<Direction, float[]> FACE_COLORS = Map.of(
            Direction.WEST, new float[]{0.55f, 0.08f, 0.08f},
            Direction.EAST, new float[]{1.0f, 0.2f, 0.2f},
            Direction.DOWN, new float[]{0.08f, 0.55f, 0.08f},
            Direction.UP, new float[]{0.2f, 1.0f, 0.2f},
            Direction.NORTH, new float[]{0.08f, 0.18f, 0.55f},
            Direction.SOUTH, new float[]{0.2f, 0.4f, 1.0f}
    );
    private static final float ZONE_SATURATION = 0.85f;
    private static final float ZONE_BRIGHTNESS = 1.0f;
    private static final float FACE_FILL_ALPHA = 0.35f;
    private static final double LINE_INFLATE = 0.0025d;
    private static final double EDGE_HALF_WIDTH_MIN = 0.008d;
    private static final double EDGE_HALF_WIDTH_FACTOR = 0.0045d;
    private static BlockPos cachedPos;
    private static BlockState cachedState;
    private static List<Zone> cachedZones = List.of();

    private ChaosRetainedBlockZoneDebugRenderer() {
    }

    public static void onWorldRenderStage(ChaosWorldRenderContext context) {
        if (context.stage() != ChaosWorldRenderStage.AFTER_BLOCK_ENTITIES
                || context.camera() == null
                || context.poseStack() == null) {
            return;
        }

        Minecraft client = Minecraft.getInstance();
        if (client.level == null || !client.getEntityRenderDispatcher().shouldRenderHitBoxes()
                || !ChaosLibClientConfig.get().sodium.showBlockZones) {
            return;
        }

        if (!(client.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos pos = hit.getBlockPos();
        BlockState state = client.level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChaosRetainedBlock block)
                || block.getInteractionParts(state).length == 0) {
            return;
        }

        List<Zone> zones = zonesFor(pos, state, block);

        if (zones.isEmpty()) {
            return;
        }
        Vec3 cameraPos = context.camera().getPosition();

        PoseStack poseStack = context.poseStack();
        poseStack.pushPose();
        poseStack.translate(-cameraPos.x, -cameraPos.y, -cameraPos.z);
        PoseStack.Pose pose = poseStack.last();
        RenderSystem.depthMask(false);

        RenderSystem.enableDepthTest();
        RenderSystem.enableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.polygonOffset(-3.0f, -3.0f);
        RenderSystem.enablePolygonOffset();

        Tesselator tesselator = Tesselator.getInstance();
//#if MC >= 1.21.1
        BufferBuilder fill = tesselator.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
//#else
        //$$ BufferBuilder fill = tesselator.getBuilder();
        //$$ fill.begin(VertexFormat.Mode.TRIANGLES, DefaultVertexFormat.POSITION_COLOR);
//#endif
        for (Zone zone : zones) {
            drawBoxEdges(fill, pose, zone.box(), cameraPos, zone.r(), zone.g(), zone.b(), 1.0f);
        }
        for (Zone zone : zones) {
            if (!zone.usesFaces()) {
                continue;
            }
            for (Direction face : FACES) {
                float[] faceColor = FACE_COLORS.get(face);
                Vec3[] corners = faceCorners(zone.box(), face);
                emitFillVertex(fill, pose, corners[0], faceColor[0], faceColor[1], faceColor[2]);
                emitFillVertex(fill, pose, corners[1], faceColor[0], faceColor[1], faceColor[2]);
                emitFillVertex(fill, pose, corners[2], faceColor[0], faceColor[1], faceColor[2]);
                emitFillVertex(fill, pose, corners[0], faceColor[0], faceColor[1], faceColor[2]);
                emitFillVertex(fill, pose, corners[2], faceColor[0], faceColor[1], faceColor[2]);
                emitFillVertex(fill, pose, corners[3], faceColor[0], faceColor[1], faceColor[2]);
            }
        }
        RenderSystem.setShader(GameRenderer::getPositionColorShader);
//#if MC >= 1.21.1
        BufferUploader.drawWithShader(fill.buildOrThrow());
//#else
        //$$ BufferUploader.drawWithShader(fill.end());
//#endif
        RenderSystem.polygonOffset(0.0f, 0.0f);
        RenderSystem.disablePolygonOffset();

        RenderSystem.depthMask(true);
        poseStack.popPose();

        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    public static void renderOverlay(
            GuiGraphics graphics,
//#if MC >= 1.21.1
            DeltaTracker ignored
//#else
            //$$ float ignored
//#endif
    ) {
        Minecraft client = Minecraft.getInstance();
        if (client.level == null
                || client.options.hideGui
                || !client.getEntityRenderDispatcher().shouldRenderHitBoxes()
                || !ChaosLibClientConfig.get().sodium.showBlockZones
                || !(client.hitResult instanceof BlockHitResult hit)
                || hit.getType() != HitResult.Type.BLOCK) {
            return;
        }

        BlockPos pos = hit.getBlockPos();
        BlockState state = client.level.getBlockState(pos);
        if (!(state.getBlock() instanceof ChaosRetainedBlock block)) {
            return;
        }

        List<Zone> zones = zonesFor(pos, state, block);
        String part = ChaosRetainedBlockInteraction.resolvePart(block, state, hit).orElse(null);
        Zone zone = findHoveredZone(zones, part, hit.getLocation());
        if (zone == null) {
            return;
        }

        String text = zone.part();
        if (zone.usesFaces()) {
            Direction localFace = ChaosRetainedBlockInteraction.resolveLocalFace(block, state, hit.getDirection());
            text += " \u00b7 " + faceLabel(localFace);
        }
        int width = client.font.width(text);
        int x = (graphics.guiWidth() - width) / 2;
        int y = graphics.guiHeight() / 2 - 18;
        graphics.fill(x - 3, y - 2, x + width + 3, y + client.font.lineHeight + 2, 0xA0000000);
        graphics.drawString(client.font, text, x, y, 0xFFFFFFFF, true);
    }

    private static List<Zone> zonesFor(BlockPos pos, BlockState state, ChaosRetainedBlock block) {
        if (pos.equals(cachedPos) && state == cachedState) {
            return cachedZones;
        }

        Map<String, AABB> boxes = ChaosRetainedBlockInteraction.resolvePartBoxes(block, state);
        List<Zone> zones = new ArrayList<>(boxes.size());
        for (Map.Entry<String, AABB> entry : boxes.entrySet()) {
            AABB world = entry.getValue().move(pos.getX(), pos.getY(), pos.getZ()).inflate(LINE_INFLATE);
            zones.add(new Zone(
                    entry.getKey(),
                    world,
                    colorForKey(entry.getKey()),
                    block.usesInteractionFaces(state, entry.getKey())));
        }

        cachedPos = pos.immutable();
        cachedState = state;
        cachedZones = List.copyOf(zones);
        return cachedZones;
    }
    private static Zone findHoveredZone(List<Zone> zones, String part, Vec3 hit) {
        if (part != null) {
            for (Zone zone : zones) {
                if (zone.part().equals(part)) {
                    return zone;
                }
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

    private static float[] hsvToRgb(float h, float s, float v) {
        int i = (int) (h * 6.0f);
        float f = h * 6.0f - i;
        float p = v * (1.0f - s);
        float q = v * (1.0f - f * s);
        float t = v * (1.0f - (1.0f - f) * s);
        return switch (i % 6) {
            case 0 -> new float[]{v, t, p};
            case 1 -> new float[]{q, v, p};
            case 2 -> new float[]{p, v, t};
            case 3 -> new float[]{p, q, v};
            case 4 -> new float[]{t, p, v};
            default -> new float[]{v, p, q};
        };
    }

    private static void emitFillVertex(BufferBuilder fill, PoseStack.Pose pose, Vec3 point, float r, float g, float b) {
        emitVertex(fill, pose, point, r, g, b, FACE_FILL_ALPHA);
    }

    private static void emitVertex(
            BufferBuilder fill, PoseStack.Pose pose, Vec3 point, float r, float g, float b, float a) {
//#if MC >= 1.21.1
        fill.addVertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                .setColor(r, g, b, a);
//#else
        //$$ fill.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                //$$ .color(r, g, b, a)
                //$$ .endVertex();
//#endif
    }

    private static Vec3[] faceCorners(AABB box, Direction face) {
        return switch (face) {
            case DOWN -> new Vec3[]{
                    new Vec3(box.minX, box.minY, box.minZ), new Vec3(box.maxX, box.minY, box.minZ),
                    new Vec3(box.maxX, box.minY, box.maxZ), new Vec3(box.minX, box.minY, box.maxZ)};
            case UP -> new Vec3[]{
                    new Vec3(box.minX, box.maxY, box.minZ), new Vec3(box.minX, box.maxY, box.maxZ),
                    new Vec3(box.maxX, box.maxY, box.maxZ), new Vec3(box.maxX, box.maxY, box.minZ)};
            case NORTH -> new Vec3[]{
                    new Vec3(box.minX, box.maxY, box.minZ), new Vec3(box.maxX, box.maxY, box.minZ),
                    new Vec3(box.maxX, box.minY, box.minZ), new Vec3(box.minX, box.minY, box.minZ)};
            case SOUTH -> new Vec3[]{
                    new Vec3(box.minX, box.minY, box.maxZ), new Vec3(box.maxX, box.minY, box.maxZ),
                    new Vec3(box.maxX, box.maxY, box.maxZ), new Vec3(box.minX, box.maxY, box.maxZ)};
            case WEST -> new Vec3[]{
                    new Vec3(box.minX, box.minY, box.minZ), new Vec3(box.minX, box.minY, box.maxZ),
                    new Vec3(box.minX, box.maxY, box.maxZ), new Vec3(box.minX, box.maxY, box.minZ)};
            case EAST -> new Vec3[]{
                    new Vec3(box.maxX, box.maxY, box.minZ), new Vec3(box.maxX, box.maxY, box.maxZ),
                    new Vec3(box.maxX, box.minY, box.maxZ), new Vec3(box.maxX, box.minY, box.minZ)};
        };
    }

    private static void emitEdgeQuad(
            BufferBuilder fill, PoseStack.Pose pose, Vec3 from, Vec3 to, Vec3 cameraPos,
            float r, float g, float b, float a) {
        Vec3 mid = from.add(to).scale(0.5d);
        Vec3 toCamera = cameraPos.subtract(mid);
        double toCameraLengthSq = toCamera.lengthSqr();
        if (toCameraLengthSq < 1.0e-8) {
            return;
        }
        Vec3 dir = to.subtract(from);
        double dirLength = dir.length();
        if (dirLength < 1.0e-8) {
            return;
        }
        dir = dir.scale(1.0d / dirLength);
        Vec3 right = dir.cross(toCamera.scale(1.0d / Math.sqrt(toCameraLengthSq)));
        double rightLength = right.length();
        if (rightLength < 1.0e-8) {
            return;
        }
        double halfWidth = Math.max(EDGE_HALF_WIDTH_MIN, Math.sqrt(toCameraLengthSq) * EDGE_HALF_WIDTH_FACTOR);
        right = right.scale(halfWidth / rightLength);

        Vec3 p0 = from.subtract(right);
        Vec3 p1 = from.add(right);
        Vec3 p2 = to.add(right);
        Vec3 p3 = to.subtract(right);

        emitVertex(fill, pose, p0, r, g, b, a);
        emitVertex(fill, pose, p1, r, g, b, a);
        emitVertex(fill, pose, p2, r, g, b, a);
        emitVertex(fill, pose, p0, r, g, b, a);
        emitVertex(fill, pose, p2, r, g, b, a);
        emitVertex(fill, pose, p3, r, g, b, a);
    }

    private static void drawBoxEdges(
            BufferBuilder fill, PoseStack.Pose pose, AABB box, Vec3 cameraPos, float r, float g, float b, float a) {
        float[] xs = {(float) box.minX, (float) box.maxX};
        float[] ys = {(float) box.minY, (float) box.maxY};
        float[] zs = {(float) box.minZ, (float) box.maxZ};
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            corners[i] = new Vec3(xs[i & 1], ys[(i >> 2) & 1], zs[(i >> 1) & 1]);
        }
        for (int[] edge : BOX_EDGES) {
            emitEdgeQuad(fill, pose, corners[edge[0]], corners[edge[1]], cameraPos, r, g, b, a);
        }
    }

    private record Zone(String part, AABB box, float r, float g, float b, boolean usesFaces) {
        Zone(String part, AABB box, float[] rgb, boolean usesFaces) {
            this(part, box, rgb[0], rgb[1], rgb[2], usesFaces);
        }
    }
}
