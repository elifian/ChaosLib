package dev.elifian.chaoslib.common.mixin.multipart.server;

//#if MC >= 1.21.1
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import org.spongepowered.asm.mixin.injection.At;
//#else
//$$ import org.spongepowered.asm.mixin.Overwrite;
//#endif
import dev.elifian.chaoslib.common.multipart.hook.GeoMultipartEntityHooks;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.level.CollisionGetter;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(CollisionGetter.class)
public interface EntityViewMixin {
//#if MC >= 1.21.1
    @ModifyReturnValue(method = "noCollision(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/phys/AABB;)Z",
            at = @At("RETURN"))
    private boolean chaoslib$includeMultipartCollision(boolean vanillaResult, Entity entity, AABB box) {
        return GeoMultipartEntityHooks.noCollision((CollisionGetter) this, entity, box, vanillaResult);
    }
//#else
    //$$ @Overwrite
    //$$ default boolean noCollision(Entity entity, AABB box) {
        //$$ return GeoMultipartEntityHooks.noCollision((CollisionGetter) this, entity, box);
    //$$ }
//#endif
}
