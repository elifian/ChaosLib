package dev.elifian.chaoslib.common.gpu.shader;

import dev.elifian.chaoslib.common.gpu.render.ChaosSunDirection;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class ChaosSunDirectionTest {
    private static final double EPSILON = 1.0e-6;

    @Test
    void sunAtNoon() {
        Vec3 sun = ChaosSunDirection.fromSunAngle(0.0f);

        assertEquals(0.0, sun.x, EPSILON);
        assertEquals(1.0, sun.y, EPSILON);
        assertEquals(0.0, sun.z, EPSILON);
    }

    @Test
    void sunAtQuarterTurn() {
        Vec3 sun = ChaosSunDirection.fromSunAngle((float) (Math.PI / 2));

        assertEquals(-1.0, sun.x, EPSILON);
        assertEquals(0.0, sun.y, EPSILON);
    }

    @Test
    void sunAtMidnight() {
        Vec3 sun = ChaosSunDirection.fromSunAngle((float) Math.PI);

        assertEquals(0.0, sun.x, EPSILON);
        assertEquals(-1.0, sun.y, EPSILON);
    }
}
