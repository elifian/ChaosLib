package dev.elifian.chaoslib.mixin.multipart.server;

import net.minecraft.entity.projectile.ProjectileEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ProjectileEntity.class)
interface ProjectileEntityAccessor {
    @Accessor("leftOwner")
    boolean isLeftOwner();
}
