package dev.elifian.chaoslib.common.molang.query.world;

import dev.elifian.chaoslib.common.molang.MolangQueryNames;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class MolangWorldQueryProviderTest {
    private static final double EPSILON = 1.0e-9d;

    @Test
    void dayCountsFullDays() {
        assertEquals(2.0d, provider(54000L, 0).getQueryValue(MolangQueryNames.DAY).asNumber(), EPSILON);
    }

    @Test
    void timeOfDayIsFraction() {
        assertEquals(0.25d, provider(54000L, 0).getQueryValue(MolangQueryNames.TIME_OF_DAY).asNumber(), EPSILON);
    }

    @Test
    void moonBrightnessByPhase() {
        assertEquals(1.0d, provider(0L, 0).getQueryValue(MolangQueryNames.MOON_BRIGHTNESS).asNumber(), EPSILON);
        assertEquals(0.75d, provider(0L, 7).getQueryValue(MolangQueryNames.MOON_BRIGHTNESS).asNumber(), EPSILON);
        assertEquals(0.5d, provider(0L, 2).getQueryValue(MolangQueryNames.MOON_BRIGHTNESS).asNumber(), EPSILON);
        assertEquals(0.25d, provider(0L, 5).getQueryValue(MolangQueryNames.MOON_BRIGHTNESS).asNumber(), EPSILON);
        assertEquals(0.0d, provider(0L, 4).getQueryValue(MolangQueryNames.MOON_BRIGHTNESS).asNumber(), EPSILON);
    }

    private static MolangWorldQueryProvider provider(long timeOfDay, int moonPhase) {
        return new MolangWorldQueryProvider(new MolangWorldQueryProvider.Access() {
            @Override
            public long getTimeOfDay() {
                return timeOfDay;
            }

            @Override
            public int getMoonPhase() {
                return moonPhase;
            }

            @Override
            public int getBottomY() {
                return -64;
            }

            @Override
            public int getTopY() {
                return 320;
            }

            @Override
            public int getEntityCount() {
                return 0;
            }
        });
    }
}
