# Animations

Any entity or block entity, vanilla or from another mod, can use Geo models with animation controllers. Your own class implements `GeoAnimatable` as before. For a class you do not own, register controllers per type or tag through `ChaosAnimations`, on both sides during mod initialisation, before a world loads.

## Vanilla mob

A pig that idles and walks:

```java
public final class PigAnimations implements ChaosAnimationProvider<Pig> {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("animation.pig.idle");
    private static final RawAnimation WALK = RawAnimation.begin().thenLoop("animation.pig.walk");

    @Override
    public void registerControllers(ChaosAnimated<Pig> animated, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new AnimationController<>(animated, 4, state -> state.setAndContinue(state.isMoving() ? WALK : IDLE)));
    }
}

ChaosAnimations.entity(EntityType.PIG, new PigAnimations());
```

Each pig gets its own `ChaosAnimated<Pig>` with its own controllers and animation state. It lives on the pig and is dropped when the pig is removed or its chunk unloads. `owner()` returns the pig. A registration for the exact type wins over one for a tag; a class that implements `GeoAnimatable` itself ignores both.

## Renderer

The Geo model of a foreign type is written for `ChaosAnimated<Type>`:

```java
public final class PigModel extends GeoModel<ChaosAnimated<Pig>> {
    @Override
    public ResourceLocation getModelResource(ChaosAnimated<Pig> animatable) {
        return animatable.owner().isBaby() ? BABY_MODEL : MODEL;
    }
    // getTextureResource and getAnimationResource the same way
}

Services.REGISTRATION.registerEntityRenderer(() -> EntityType.PIG, context -> new GeoEntityRenderer<>(context, new PigModel()));
```

The registered renderer takes the type's place, so the vanilla pig renderer is not drawn. `GeoEntityRenderer.getAnimatable(entity)` and `GeoBlockRenderer.getAnimatable(blockEntity)` return the class itself or its `ChaosAnimated`; triggers sent with `GeoAnimationSync` reach both.

## Vanilla block entity

A block entity renderer is drawn on top of the block's chunk model. To replace the model, hide it with `ChaosBlockModels`; the barrel then shows only its Geo model:

```java
ChaosAnimations.blockEntity(BlockEntityType.BARREL, new BarrelAnimations());
ChaosBlockModels.hide(Blocks.BARREL);
Services.REGISTRATION.registerBlockEntityRenderer(() -> BlockEntityType.BARREL, context -> new GeoBlockRenderer<>(new BarrelModel()));
```

A hidden model keeps the block's item, break particles and collision; see [Retained Blocks](Retained-Blocks.md#hiding-the-vanilla-model).

See also: [Retained Blocks](Retained-Blocks.md), [Hitboxes](Hitboxes.md).
