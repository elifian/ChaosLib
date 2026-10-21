package dev.elifian.chaoslib.common.gpu.render;

import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.util.RenderUtils;
import net.minecraft.client.Minecraft;
//#if MC >= 26.3
//$$ import net.minecraft.world.attribute.EnvironmentAttributes;
//#endif
import net.minecraft.world.phys.Vec3;

@ClientOnly
public final class ChaosSunDirection {
    private ChaosSunDirection() {
    }

    public static Vec3 fromSunAngle(float sunAngle) {
        return new Vec3(-Math.sin(sunAngle), Math.cos(sunAngle), 0.0d);
    }

    public static Vec3 current(Minecraft client) {
        float partialTick = RenderUtils.partialTick(client);
//#if MC >= 26.3
        //$$ float sunAngle = client.gameRenderer.getMainCamera().attributeProbe().getValue(EnvironmentAttributes.SUN_ANGLE, partialTick) * (float) (Math.PI / 180.0);
//#else
        float sunAngle = client.level.getSunAngle(partialTick);
//#endif
        return fromSunAngle(sunAngle);
    }
}
