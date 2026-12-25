package dev.elifian.chaoslib.common.api.example.renderer;

import dev.elifian.chaoslib.common.api.example.block.VanillaBarrelAnimationExample;
import dev.elifian.chaoslib.common.api.example.entity.VanillaPigAnimationExample;
import dev.elifian.chaoslib.common.api.renderer.GeoBlockRenderer;
import dev.elifian.chaoslib.common.api.renderer.GeoEntityRenderer;
import dev.elifian.chaoslib.common.platform.ClientOnly;
import dev.elifian.chaoslib.common.platform.Services;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
//#if MC >= 26.3
//$$ import net.minecraft.world.entity.EntityTypes;
//$$ import net.minecraft.world.entity.animal.pig.Pig;
//$$ import net.minecraft.world.level.block.entity.BlockEntityTypes;
//#else
import net.minecraft.world.entity.animal.Pig;
//#endif

/**
 * Geo renderers of the vanilla barrel and pig examples. A class of its own: the renderer lambdas return client types,
 * and verifying them inside the registration class would load those types on a dedicated server.
 */
@ClientOnly
public final class VanillaExampleRenderers {
    private VanillaExampleRenderers() {
    }

    public static void register() {
        Services.REGISTRATION.registerBlockEntityRenderer(VanillaExampleRenderers::barrel, context -> new GeoBlockRenderer<>(new VanillaBarrelAnimationExample.Model()));
        Services.REGISTRATION.registerEntityRenderer(VanillaExampleRenderers::pig, context -> new GeoEntityRenderer<>(context, new VanillaPigAnimationExample.Model()));
    }

//#if MC >= 26.3
    //$$ private static BlockEntityType<BarrelBlockEntity> barrel() {
        //$$ return BlockEntityTypes.BARREL;
    //$$ }
//$$
    //$$ private static EntityType<Pig> pig() {
        //$$ return EntityTypes.PIG;
    //$$ }
//#else
    private static BlockEntityType<BarrelBlockEntity> barrel() {
        return BlockEntityType.BARREL;
    }

    private static EntityType<Pig> pig() {
        return EntityType.PIG;
    }
//#endif
}
