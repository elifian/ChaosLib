package dev.elifian.chaoslib.common.mixin.engine.client;

import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Frustum.class)
public interface FrustumInvoker {
//#if MC >= 26.3
    //$$ @Invoker("cubeInFrustum")
    //$$ int invokeCubeInFrustum(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);
//#else
    @Invoker("cubeInFrustum")
    boolean invokeCubeInFrustum(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);
//#endif
}
