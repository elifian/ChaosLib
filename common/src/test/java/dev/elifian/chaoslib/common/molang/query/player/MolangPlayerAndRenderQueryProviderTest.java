package dev.elifian.chaoslib.common.molang.query.player;

import dev.elifian.chaoslib.common.molang.MolangQueryNames;
import dev.elifian.chaoslib.common.molang.MolangRuntime;
import dev.elifian.chaoslib.common.molang.query.render.MolangRenderQueryProvider;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class MolangPlayerAndRenderQueryProviderTest {
    private static final double EPSILON = 1.0e-9d;

    @Test
    void inputModeIgnoresCase() {
        MolangPlayerQueryProvider provider = player("touch");

        assertEquals(1.0d, provider.callQuery(MolangQueryNames.LAST_INPUT_MODE_IS_ANY, List.of(string("keyboard"), string("TOUCH"))).asNumber(), EPSILON);
        assertEquals(0.0d, provider.callQuery(MolangQueryNames.LAST_INPUT_MODE_IS_ANY, List.of(string("keyboard"), string("gamepad"))).asNumber(), EPSILON);
    }

    @Test
    void cameraLerpInsideRange() {
        assertEquals(0.5d, lerp(7.5d), EPSILON);
    }

    @Test
    void cameraLerpClamps() {
        assertEquals(0.0d, lerp(2.0d), EPSILON);
        assertEquals(1.0d, lerp(12.0d), EPSILON);
    }

    @Test
    void graphicsModeIgnoresCase() {
        MolangRenderQueryProvider provider = render(0.0d);

        assertEquals(1.0d, provider.callQuery(MolangQueryNames.GRAPHICS_MODE_IS_ANY, List.of(string("fast"), string("FANCY"))).asNumber(), EPSILON);
        assertEquals(0.0d, provider.callQuery(MolangQueryNames.GRAPHICS_MODE_IS_ANY, List.of(string("fast"), string("fabulous"))).asNumber(), EPSILON);
    }

    @Test
    void cameraRotationIsPitchYaw() {
        MolangRuntime.MolangValue rotation = render(0.0d).getQueryValue(MolangQueryNames.CAMERA_ROTATION);

        assertEquals(30.0d, rotation.asObjectMap().get("x").asNumber(), EPSILON);
        assertEquals(45.0d, rotation.asObjectMap().get("y").asNumber(), EPSILON);
    }

    private static double lerp(double distance) {
        return render(distance).callQuery(MolangQueryNames.CAMERA_DISTANCE_RANGE_LERP, List.of(number(5.0d), number(10.0d))).asNumber();
    }

    private static MolangPlayerQueryProvider player(String inputMode) {
        return new MolangPlayerQueryProvider(new MolangPlayerQueryProvider.Access() {
            @Override
            public boolean isLocalPlayer() {
                return false;
            }

            @Override
            public boolean isFirstPerson() {
                return false;
            }

            @Override
            public boolean isSpectator() {
                return false;
            }

            @Override
            public boolean hasCape() {
                return false;
            }

            @Override
            public int getPlayerLevel() {
                return 0;
            }

            @Override
            public boolean isTouchOnlyAffectsHotbar() {
                return false;
            }

            @Override
            public String getSkinId() {
                return null;
            }

            @Override
            public String getLastInputMode() {
                return inputMode;
            }

            @Override
            public boolean isSelectedItem(List<String> itemIds) {
                return false;
            }
        });
    }

    private static MolangRenderQueryProvider render(double distance) {
        return new MolangRenderQueryProvider(new MolangRenderQueryProvider.Access() {
            @Override
            public double getClientMaxRenderDistance() {
                return 192.0d;
            }

            @Override
            public double getLastFrameTimeSeconds() {
                return 0.05d;
            }

            @Override
            public Double getDistanceFromCamera() {
                return distance;
            }

            @Override
            public double getCameraPitch() {
                return 30.0d;
            }

            @Override
            public double getCameraYaw() {
                return 45.0d;
            }

            @Override
            public MolangRuntime.MolangValue getRotationToCamera() {
                return null;
            }

            @Override
            public double getActorCount() {
                return 0.0d;
            }

            @Override
            public String getGraphicsMode() {
                return "fancy";
            }
        });
    }

    private static MolangRuntime.MolangValue string(String value) {
        return MolangRuntime.MolangValue.string(value);
    }

    private static MolangRuntime.MolangValue number(double value) {
        return MolangRuntime.MolangValue.number(value);
    }
}
