package dev.elifian.chaoslib.common.molang.query.entity;

import dev.elifian.chaoslib.common.molang.MolangQueryNames;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

final class MolangEntityQueryProviderTest {
    private static final double EPSILON = 1.0e-6d;

    @Test
    void verticalSpeedPerSecond() {
        MolangEntityQueryProvider<?> provider = new MolangEntityQueryProvider<>(new MolangEntityQueryProvider.Access() {
            @Override
            public Vec3 getVelocity() {
                return new Vec3(0.25d, 0.5d, 0.0d);
            }
        }, null);

        assertEquals(10.0d, provider.getQueryValue(MolangQueryNames.VERTICAL_SPEED).asNumber(), EPSILON);
    }

    @Test
    void groundSpeedPerSecond() {
        MolangEntityQueryProvider<?> provider = new MolangEntityQueryProvider<>(new MolangEntityQueryProvider.Access() {
            @Override
            public Vec3 getVelocity() {
                return new Vec3(0.3d, 0.9d, 0.4d);
            }
        }, null);

        assertEquals(10.0d, provider.getQueryValue(MolangQueryNames.GROUND_SPEED).asNumber(), EPSILON);
    }

    @Test
    void onFireTimeSeconds() {
        assertEquals(1.5d, onFire(30).getQueryValue(MolangQueryNames.ON_FIRE_TIME).asNumber(), EPSILON);
        assertEquals(0.0d, onFire(-5).getQueryValue(MolangQueryNames.ON_FIRE_TIME).asNumber(), EPSILON);
    }

    @Test
    void yawSpeedPerSecond() {
        MolangEntityQueryProvider<?> provider = new MolangEntityQueryProvider<>(new MolangEntityQueryProvider.Access() {
            @Override
            public float getYaw() {
                return 50.0f;
            }

            @Override
            public float getPrevYaw() {
                return 30.0f;
            }
        }, null);

        assertEquals(400.0d, provider.getQueryValue(MolangQueryNames.YAW_SPEED).asNumber(), EPSILON);
    }

    @Test
    void tradeTiers() {
        MolangEntityQueryProvider<?> villager = new MolangEntityQueryProvider<>(new MolangEntityQueryProvider.Access() {
            @Override
            public Integer getTradeTier() {
                return 3;
            }
        }, null);
        MolangEntityQueryProvider<?> other = new MolangEntityQueryProvider<>(new MolangEntityQueryProvider.Access() {}, null);

        assertEquals(3.0d, villager.getQueryValue(MolangQueryNames.TRADE_TIER).asNumber(), EPSILON);
        assertEquals(5.0d, villager.getQueryValue(MolangQueryNames.MAX_TRADE_TIER).asNumber(), EPSILON);
        assertNull(other.getQueryValue(MolangQueryNames.TRADE_TIER));
    }

    private static MolangEntityQueryProvider<?> onFire(int fireTicks) {
        return new MolangEntityQueryProvider<>(new MolangEntityQueryProvider.Access() {
            @Override
            public int getFireTicks() {
                return fireTicks;
            }
        }, null);
    }
}
