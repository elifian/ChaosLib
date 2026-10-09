package dev.elifian.chaoslib.common.client.block;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
//#if MC >= 1.21.1
import com.mojang.blaze3d.vertex.BufferUploader;
//#else
//$$ import com.mojang.blaze3d.vertex.BufferUploader;
//#endif
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlock;
import dev.elifian.chaoslib.common.api.block.ChaosRetainedBlockInteraction;
import dev.elifian.chaoslib.common.config.ChaosLibClientConfig;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderContext;
import dev.elifian.chaoslib.common.platform.render.ChaosWorldRenderStage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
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
import org.joml.Quaternionf;
import org.joml.Vector3f;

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
            if (!zone.usesFaces()) {
                continue;
            }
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
//#if MC >= 1.21.1
        BufferUploader.drawWithShader(fill.buildOrThrow());
//#else
        //$$ BufferUploader.drawWithShader(fill.end());
//#endif
        RenderSystem.polygonOffset(0.0f, 0.0f);
        RenderSystem.disablePolygonOffset();

        RenderSystem.depthMask(true);

        MultiBufferSource.BufferSource buffers = client.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (Zone zone : zones) {
            drawBoxEdges(lines, pose, zone.corners(), zone.r(), zone.g(), zone.b());
        }
        buffers.endBatch(RenderType.lines());
        poseStack.popPose();

        RenderSystem.disableBlend();
        RenderSystem.enableCull();
        RenderSystem.enableDepthTest();
    }

    public static boolean renderRetainedOutline(
            PoseStack poseStack,
            VertexConsumer consumer,
            double cameraX,
            double cameraY,
            double cameraZ,
            BlockPos pos,
            BlockState state,
            ChaosRetainedBlock block
    ) {
        Minecraft client = Minecraft.getInstance();
        if (!(client.hitResult instanceof BlockHitResult hit) || !hit.getBlockPos().equals(pos)) {
            return false;
        }
        List<Zone> zones = zonesFor(pos, state, block);
        if (zones.isEmpty()) {
            return false;
        }
        PoseStack.Pose pose = poseStack.last();
        for (Zone zone : zones) {
            Vec3[] corners = zone.corners();
            for (int[] edge : BOX_EDGES) {
                Vec3 from = corners[edge[0]];
                Vec3 to = corners[edge[1]];
                float nx = (float) (to.x - from.x);
                float ny = (float) (to.y - from.y);
                float nz = (float) (to.z - from.z);
                float inverseLength =
                        (float) (1.0d / Math.max(1.0e-8d, Math.sqrt(nx * nx + ny * ny + nz * nz)));
                nx *= inverseLength;
                ny *= inverseLength;
                nz *= inverseLength;
                emitOutlineVertex(consumer, pose, from.subtract(cameraX, cameraY, cameraZ), nx, ny, nz);
                emitOutlineVertex(consumer, pose, to.subtract(cameraX, cameraY, cameraZ), nx, ny, nz);
            }
        }
        return true;
    }

    private static void emitOutlineVertex(
            VertexConsumer consumer, PoseStack.Pose pose, Vec3 point, float nx, float ny, float nz) {
//#if MC >= 1.21.1
        consumer.addVertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                .setColor(0, 0, 0, 102)
                .setNormal(pose, nx, ny, nz);
//#else
        //$$ consumer.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                //$$ .color(0.0f, 0.0f, 0.0f, 0.4f)
                //$$ .normal(pose.normal(), nx, ny, nz)
                //$$ .endVertex();
//#endif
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
        Map<String, AABB> boxes = ChaosRetainedBlockInteraction.resolvePartBoxes(block, state);
        Map<String, ChaosAnimatedBlockInteraction.AnimatedPart> animated =
                ChaosAnimatedBlockInteraction.resolve(pos, state, block);
        List<Zone> zones = new ArrayList<>(boxes.size());
        for (Map.Entry<String, AABB> entry : boxes.entrySet()) {
            float[] color = colorForKey(entry.getKey());
            ChaosAnimatedBlockInteraction.AnimatedPart animatedPart = animated.get(entry.getKey());
            if (animatedPart != null) {
                AABB enclosing = animatedPart.pose().computeEnclosingBox(
                        animatedPart.width(), animatedPart.height(), animatedPart.depth());
                zones.add(new Zone(
                        entry.getKey(), enclosing, orientedCorners(animatedPart), color,
                        block.usesInteractionFaces(state, entry.getKey())));
            } else {
                AABB world = entry.getValue().move(pos.getX(), pos.getY(), pos.getZ()).inflate(LINE_INFLATE);
                zones.add(new Zone(
                        entry.getKey(), world, boxCorners(world), color,
                        block.usesInteractionFaces(state, entry.getKey())));
            }
        }
        return List.copyOf(zones);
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

    private static Vec3[] faceCorners(Vec3[] corners, Direction face) {
        int[] indices = switch (face) {
            case DOWN -> new int[]{0, 1, 3, 2};
            case UP -> new int[]{4, 6, 7, 5};
            case NORTH -> new int[]{4, 5, 1, 0};
            case SOUTH -> new int[]{2, 3, 7, 6};
            case WEST -> new int[]{0, 2, 6, 4};
            case EAST -> new int[]{5, 7, 3, 1};
        };
        return new Vec3[]{
                corners[indices[0]], corners[indices[1]], corners[indices[2]], corners[indices[3]]
        };
    }

    private static void drawBoxEdges(
            VertexConsumer lines, PoseStack.Pose pose, Vec3[] corners, float r, float g, float b) {
        for (int[] edge : BOX_EDGES) {
            Vec3 from = corners[edge[0]];
            Vec3 to = corners[edge[1]];
            Vec3 normal = to.subtract(from).normalize();
            emitLineVertex(lines, pose, from, normal, r, g, b);
            emitLineVertex(lines, pose, to, normal, r, g, b);
        }
    }

    private static void emitLineVertex(
            VertexConsumer lines, PoseStack.Pose pose, Vec3 point, Vec3 normal, float r, float g, float b) {
//#if MC >= 1.21.1
        lines.addVertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                .setColor(r, g, b, 1.0f)
                .setNormal(pose, (float) normal.x, (float) normal.y, (float) normal.z);
//#else
        //$$ lines.vertex(pose.pose(), (float) point.x, (float) point.y, (float) point.z)
                //$$ .color(r, g, b, 1.0f)
                //$$ .normal(pose.normal(), (float) normal.x, (float) normal.y, (float) normal.z)
                //$$ .endVertex();
//#endif
    }

    private static Vec3[] boxCorners(AABB box) {
        float[] xs = {(float) box.minX, (float) box.maxX};
        float[] ys = {(float) box.minY, (float) box.maxY};
        float[] zs = {(float) box.minZ, (float) box.maxZ};
        Vec3[] corners = new Vec3[8];
        for (int i = 0; i < 8; i++) {
            corners[i] = new Vec3(xs[i & 1], ys[(i >> 2) & 1], zs[(i >> 1) & 1]);
        }
        return corners;
    }

    private static Vec3[] orientedCorners(ChaosAnimatedBlockInteraction.AnimatedPart part) {
        Vec3[] corners = new Vec3[8];
        Quaternionf rotation = part.pose().rotation();
        Vec3 center = part.pose().position();
        for (int i = 0; i < 8; i++) {
            Vector3f point = new Vector3f(
                    (float) ((i & 1) == 0 ? -part.width() * 0.5d : part.width() * 0.5d),
                    (float) (((i >> 2) & 1) == 0 ? -part.height() * 0.5d : part.height() * 0.5d),
                    (float) (((i >> 1) & 1) == 0 ? -part.depth() * 0.5d : part.depth() * 0.5d));
            rotation.transform(point);
            corners[i] = center.add(point.x, point.y, point.z);
        }
        return corners;
    }

    private record Zone(
            String part, AABB box, Vec3[] corners, float r, float g, float b, boolean usesFaces) {
        Zone(String part, AABB box, Vec3[] corners, float[] rgb, boolean usesFaces) {
            this(part, box, corners, rgb[0], rgb[1], rgb[2], usesFaces);
        }
    }

    public static boolean replacesHitOutline(PoseStack poseStack, VertexConsumer consumer, double camX, double camY,
            double camZ, BlockPos pos, BlockState state) {
        if (!(state.getBlock() instanceof ChaosRetainedBlock block)) {
            return false;
        }
        if (Minecraft.getInstance().getEntityRenderDispatcher().shouldRenderHitBoxes()
                && ChaosLibClientConfig.get().sodium.showBlockZones) {
            return true;
        }
        return renderRetainedOutline(poseStack, consumer, camX, camY, camZ, pos, state, block);
    }
}
