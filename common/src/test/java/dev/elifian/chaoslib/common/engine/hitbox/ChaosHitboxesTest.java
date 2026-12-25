package dev.elifian.chaoslib.common.engine.hitbox;

import dev.elifian.chaoslib.common.api.hitbox.ChaosHitbox;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxBuilder;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxProvider;
import dev.elifian.chaoslib.common.api.hitbox.ChaosHitboxRole;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ChaosHitboxesTest {
    private static final double EPSILON = 1.0e-6;
    private static final BlockPos ORIGIN = BlockPos.ZERO;

    private static final ChaosHitboxProvider<Object> FAN = (owner, hitboxes) -> {
        hitboxes.box("hub", 6, 0, 6, 10, 16, 10);
        hitboxes.box("blade", 7, 16, 8, 9, 17, 28).pivot(8, 16.5, 8).rotate(0, (float) (hitboxes.time() * 90.0d), 0);
    };

    @Test
    void rayMeetsRotatedBoxWhereTheTurnedBoxIs() {
        Vec3 from = new Vec3(-1.0d, 0.5d, 0.2d);
        Vec3 to = new Vec3(2.0d, 0.5d, 0.2d);
        List<ChaosHitbox> straight = parts(0.0d, (owner, hitboxes) -> hitboxes.box("bar", 0, 7, 7, 16, 9, 9));
        List<ChaosHitbox> turned = parts(0.0d, (owner, hitboxes) -> hitboxes.box("bar", 0, 7, 7, 16, 9, 9).pivot(8, 8, 8).rotate(0, 90, 0));

        assertTrue(ChaosHitboxRays.nearest(straight, ChaosHitboxRole.RAY, from, to, 0.0d).isEmpty());
        ChaosHitboxRays.Hit hit = ChaosHitboxRays.nearest(turned, ChaosHitboxRole.RAY, from, to, 0.0d).orElseThrow();
        assertEquals(7.0d / 16.0d, hit.location().x, EPSILON);
        assertEquals(0.2d, hit.location().z, EPSILON);
    }

    @Test
    void fallingBoxStopsOnPartTop() {
        List<ChaosHitbox> slab = parts(0.0d, (owner, hitboxes) -> hitboxes.box("slab", 0, 0, 0, 16, 8, 16));
        ChaosHitboxShape shape = new ChaosHitboxShape(slab, slab.get(0).enclosingBox());
        AABB falling = new AABB(0.2d, 1.0d, 0.2d, 0.8d, 2.8d, 0.8d);

        double moved = shape.collide(Direction.Axis.Y, falling, -1.0d);

        assertEquals(-0.5d, moved, 0.01d);
        assertTrue(moved >= -0.5d);
    }

    @Test
    void partReachesIntoNeighbourCell() {
        List<ChaosHitbox> parts = parts(0.0d, FAN);
        ChaosHitbox blade = byName(parts, "blade");

        assertEquals(28.0d / 16.0d, blade.enclosingBox().maxZ, EPSILON);
        Vec3 from = new Vec3(0.5d, 1.03d, 1.5d).add(-1.0d, 0.0d, 0.0d);
        Optional<ChaosHitboxRays.Hit> hit = ChaosHitboxRays.nearest(parts, ChaosHitboxRole.RAY, from, from.add(2.0d, 0.0d, 0.0d), 0.0d);
        assertEquals("blade", hit.orElseThrow().part().name());
    }

    @Test
    void usedPartNameReachesCallback() {
        List<String> used = new ArrayList<>();
        ChaosHitboxProvider<Object> provider = new ChaosHitboxProvider<>() {
            @Override
            public void build(Object owner, ChaosHitboxBuilder hitboxes) {
                FAN.build(owner, hitboxes);
            }

            @Override
            public InteractionResult use(Object owner, ChaosHitbox part, Player player, InteractionHand hand, Vec3 location) {
                used.add(part.name());
                return InteractionResult.SUCCESS;
            }
        };
        List<ChaosHitbox> parts = parts(0.0d, provider);
        ChaosHitboxRays.Hit target = ChaosBlockHitboxes.usedPart(parts, new Vec3(0.5d, 1.03d, 3.5d), new Vec3(0.0d, 0.0d, -1.0d), 4.5d).orElseThrow();

        InteractionResult result = new ChaosHitboxRig<>(new Object(), provider).use(target.part(), null, InteractionHand.MAIN_HAND, target.location());

        assertEquals(InteractionResult.SUCCESS, result);
        assertEquals(List.of("blade"), used);
    }

    @Test
    void bothSidesResolveTheSamePart() {
        double time = 0.35d;
        Vec3 eye = new Vec3(2.2d, 1.03d, 1.1d);
        Vec3 look = new Vec3(-1.0d, 0.0d, 0.15d).normalize();
        ChaosHitboxRays.Hit client = ChaosBlockHitboxes.usedPart(parts(time, FAN), eye, look, 4.5d).orElseThrow();
        ChaosHitboxRays.Hit server = ChaosBlockHitboxes.usedPart(parts(time, FAN), eye, look, 4.5d).orElseThrow();

        assertEquals(client.part().name(), server.part().name());
        assertEquals(client.location().x, server.location().x, EPSILON);
        assertEquals(client.location().z, server.location().z, EPSILON);
    }

    @Test
    void serverReachCountsPartOutsideCell() {
        List<ChaosHitbox> parts = parts(0.0d, (owner, hitboxes) -> hitboxes.box("far", 4, 4, 24, 12, 12, 32));
        Vec3 eye = new Vec3(0.5d, 0.5d, 6.4d);
        Vec3 look = new Vec3(0.0d, 0.0d, -1.0d);

        assertEquals("far", ChaosBlockHitboxes.usedPart(parts, eye, look, 4.5d).orElseThrow().part().name());
        assertTrue(ChaosBlockHitboxes.usedPart(parts, eye, look, 4.0d).isEmpty());
    }

    @Test
    void forgedUseOfUnlookedPartFindsNothing() {
        List<ChaosHitbox> parts = parts(0.0d, (owner, hitboxes) -> hitboxes.box("far", 4, 4, 24, 12, 12, 32));
        Vec3 eye = new Vec3(0.5d, 0.5d, 6.4d);
        Vec3 lookingAway = new Vec3(1.0d, 0.0d, 0.0d);

        assertTrue(ChaosBlockHitboxes.usedPart(parts, eye, lookingAway, 4.5d).isEmpty());
    }

    @Test
    void useOffsetShrinksByReachOnlyPastTheCell() {
        Vec3 offset = ChaosBlockHitboxes.shorten(new Vec3(1.8d, 0.3d, -2.5d), 1.0d);

        assertEquals(0.8d, offset.x, EPSILON);
        assertEquals(0.0d, offset.y, EPSILON);
        assertEquals(-1.5d, offset.z, EPSILON);
    }

    @Test
    void entityPartsOfTheTickAreRebuiltAfterTheEntityMoves() {
        ChaosHitboxMemo.LevelMemo memo = new ChaosHitboxMemo.LevelMemo();
        List<ChaosHitbox> parts = parts(0.0d, (owner, hitboxes) -> hitboxes.box("head", 4, 4, 4, 12, 12, 12));
        Vec3 position = new Vec3(10.0d, 64.0d, 10.0d);
        memo.putEntity(7, position, 90.0f, parts);

        assertSame(parts, memo.entity(7, new Vec3(10.0d, 64.0d, 10.0d), 90.0f));
        assertNull(memo.entity(7, new Vec3(10.2d, 64.0d, 10.0d), 90.0f));
        assertNull(memo.entity(7, position, 95.0f));
    }

    private static List<ChaosHitbox> parts(double time, ChaosHitboxProvider<Object> provider) {
        ChaosHitboxCollector collector = ChaosHitboxCollector.forBlock(null, ORIGIN, null, time);
        provider.build(new Object(), collector);
        return collector.finish();
    }

    private static ChaosHitbox byName(List<ChaosHitbox> parts, String name) {
        return parts.stream().filter(part -> part.name().equals(name)).findFirst().orElseThrow();
    }
}
