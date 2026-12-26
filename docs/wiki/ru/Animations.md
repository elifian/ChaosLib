# Анимации

Geo-модели с контроллерами анимаций можно дать любой сущности и block entity, ванильной или из другого мода. Свой класс, как и раньше, реализует `GeoAnimatable`. Для чужого класса контроллеры регистрируются на тип или тег через `ChaosAnimations` на обеих сторонах при инициализации мода, до загрузки мира.

## Ванильный моб

Свинья, которая стоит и ходит:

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

Каждая свинья получает свой `ChaosAnimated<Pig>` со своими контроллерами и состоянием анимации. Он живёт на свинье и сбрасывается, когда свинья удалена или её чанк выгружен. `owner()` возвращает свинью. Регистрация на точный тип важнее регистрации на тег; класс, который сам реализует `GeoAnimatable`, не смотрит ни на одну.

## Рендерер

Geo-модель для чужого типа пишут под `ChaosAnimated<Тип>`:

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

Зарегистрированный рендерер занимает место рендерера типа, поэтому ванильная свинья не рисуется. `GeoEntityRenderer.getAnimatable(entity)` и `GeoBlockRenderer.getAnimatable(blockEntity)` возвращают сам класс или его `ChaosAnimated`; триггеры через `GeoAnimationSync` доходят до обоих.

## Ванильный block entity

Рендерер block entity рисуется поверх модели блока в чанке. Чтобы заменить модель, спрячь её через `ChaosBlockModels`; тогда у бочки видна только Geo-модель:

```java
ChaosAnimations.blockEntity(BlockEntityType.BARREL, new BarrelAnimations());
ChaosBlockModels.hide(Blocks.BARREL);
Services.REGISTRATION.registerBlockEntityRenderer(() -> BlockEntityType.BARREL, context -> new GeoBlockRenderer<>(new BarrelModel()));
```

У спрятанной модели остаются предмет, частицы разрушения и столкновения блока; см. [Retained-блоки](Retained-Blocks.md#как-спрятать-ванильную-модель).

См. также: [Retained-блоки](Retained-Blocks.md), [Хитбоксы](Hitboxes.md).
