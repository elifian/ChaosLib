# Retained-блоки

Retained-движок рисует блоки из загруженных секций на GPU с шейдерными эффектами и цветным светом и не тратит Java-работу на каждый блок в каждом кадре. Свой блок реализует `ChaosRetainedBlock`. Для блока с чужим классом провайдер регистрируется на блок или тег через `ChaosRetainedBlocks` на обеих сторонах при инициализации мода; хитбоксы с `retained()` читают его и на сервере.

## Ванильный блок

Магнетит становится светящейся лампой:

```java
public final class LodestoneLamp implements ChaosRetainedAppearanceProvider {
    private static final ChaosShaderEffect.Applied GLOW = ChaosShaderEffects.GLOW.with(1.0f);
    private final ChaosRetainedAppearance appearance = ChaosRetainedAppearance.solidCube(MODEL, TEXTURE, 0.9f);

    @Override
    public ChaosRetainedAppearance getAppearance(BlockState state) {
        return this.appearance;
    }

    @Override
    public ChaosShaderEffect.Applied getShaderEffect(BlockState state) {
        return GLOW;
    }
}

ChaosRetainedBlocks.register(Blocks.LODESTONE, new LodestoneLamp());
```

У провайдера все методы отрисовки `ChaosRetainedBlock`: поворот, смещение, масштаб, анимация, партнёры, цвет света. Регистрация на блок важнее регистрации на тег; блок, который сам реализует провайдер, не смотрит ни на одну.

## Как спрятать ванильную модель

Пока retained-движок работает, облик заменяет ванильную модель блока в чанке. Если `replacesModel` возвращает false, облик рисуется поверх неё. Выключенный движок или неудачный запуск возвращают ванильную модель. `ChaosBlockModels.hide` делает то же без retained-движка, для блока, который рисует рендерер block entity.

Спрятанная модель ведёт себя как свой блок с формой рендера `INVISIBLE`, одинаково с ванилой, Sodium и Embeddium:

- Предмет, частицы разрушения и столкновения остаются.
- Частицы ударов, трещины и модель падающего или сдвинутого поршнем блока не рисуются.
- Блок ничего не загораживает, поэтому грани соседей рядом с ним рисуются.

## Частицы разрушения

Частицы сломанного блока берут текстуру у провайдера, зарегистрированного на блок или тег:

```java
ChaosBlockParticles.register(BlockTags.LOGS, (state, level, pos) -> ChaosBlockParticles.breakTexture(LOG_TEXTURE));
```

См. также: [Анимации](Animations.md), [Хитбоксы](Hitboxes.md), [Блоки на GPU](Block-Visuals.md).
