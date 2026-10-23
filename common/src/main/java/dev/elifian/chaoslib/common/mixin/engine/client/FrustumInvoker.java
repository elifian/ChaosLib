package dev.elifian.chaoslib.common.mixin.engine.client;

import net.minecraft.client.renderer.culling.Frustum;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Frustum.class)
public interface FrustumInvoker {
    @Invoker("cubeInFrustum")
//#if MC >= 26.3
    //$$ int invokeCubeInFrustum(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);
//#else
    boolean invokeCubeInFrustum(double minX, double minY, double minZ, double maxX, double maxY, double maxZ);
//#endif
}
