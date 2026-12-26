# Хитбоксы

Любой блок, block entity или сущность, ванильные и из других модов, могут получить хитбоксы из именованных боксов, которые поворачиваются и анимируются. Провайдер регистрируется, части строятся и выбирается, какое ванильное поведение заменит каждая из них.

## Один провайдер для всего

`ChaosHitboxProvider<O>` строит части одного владельца. Обязателен только `build`, остальные три по желанию:

| Метод | Сторона | Назначение |
|---|---|---|
| `build(owner, hitboxes)` | Обе | Добавляет части на текущий момент. Вызывается заново, когда игре нужны части, поэтому читает живое состояние владельца. |
| `reach()` | Обе | На сколько блоков части блока могут выходить за его клетку. По умолчанию 1. |
| `use(owner, part, player, hand, location)` | Обе | Игрок использовал часть. `PASS` отдаёт клик ванили. |
| `hit(owner, part, attacker, location)` | Сервер | В часть попал снаряд, а у сущности ещё и удар игрока в ближнем бою. Вызывается до того, как попадание обработает ваниль. |

Владелец - то, для чего зарегистрирован провайдер. Свои классы реализуют интерфейс, чужие регистрируются через `ChaosHitboxes`:

| Регистрация | Владелец |
|---|---|
| `ChaosHitboxes.blockEntity(BlockEntityType<T>, provider)` | Block entity с типом `T` |
| `ChaosHitboxes.block(Block, provider)`, `ChaosHitboxes.block(TagKey<Block>, provider)` | `ChaosHitboxBlock`: мир, позиция и состояние |
| `ChaosHitboxes.entity(EntityType<E>, provider)` | Сущность с типом `E` |
| `ChaosHitboxes.entity(TagKey<EntityType<?>>, provider)` | Сущность как `Entity` |
| `Block`, `BlockEntity` или `Entity`, который реализует `ChaosHitboxProvider` | Сам объект |

Если подходят несколько, побеждает реализация в самом объекте, затем тип block entity или сущности, затем блок, затем тег. Регистрировать нужно при загрузке мода на обеих сторонах; на выделенном сервере части работают без модели и рендерера.

## Свой block entity

Обычный `BlockEntity` с вращающимися лопастями. Лопасти длиннее блока и заходят в соседние клетки, поэтому `reach` увеличен:

```java
public class FanBlockEntity extends BlockEntity implements ChaosHitboxProvider<FanBlockEntity> {
    @Override
    public void build(FanBlockEntity fan, ChaosHitboxBuilder hitboxes) {
        float angle = (float) (hitboxes.time() * 4.5d);
        hitboxes.box("hub", 6, 0, 6, 10, 16, 10);
        for (int blade = 0; blade < 4; blade++) {
            hitboxes.box("blade_" + blade, 7, 16, 8, 9, 17, 28).pivot(8, 16.5, 8).rotate(0, angle + blade * 90.0f, 0);
        }
    }

    @Override
    public double reach() {
        return 2.0d;
    }

    @Override
    public InteractionResult use(FanBlockEntity fan, ChaosHitbox part, Player player, InteractionHand hand, Vec3 location) {
        player.displayClientMessage(Component.literal(part.name()), true);
        return InteractionResult.SUCCESS;
    }
}
```

## Ванильный block entity

Корпус колокола качается вместе с колоколом. За ним следуют только прицел, обводка и снаряды, столкновения остаются ванильными:

```java
ChaosHitboxes.blockEntity(BlockEntityType.BELL, (bell, hitboxes) -> {
    float swing = bell.shaking ? Mth.sin(bell.ticks / (float) Math.PI) / (4.0f + bell.ticks / 3.0f) * Mth.RAD_TO_DEG : 0.0f;
    hitboxes.box("bell", 4, 4, 4, 12, 13, 12).pivot(8, 12, 8).rotate(swing, 0, 0).roles(ChaosHitboxRole.RAY, ChaosHitboxRole.OUTLINE, ChaosHitboxRole.PROJECTILE);
});
```

## Блок без block entity

Для блока или тега владелец провайдера - `ChaosHitboxBlock`, состояние берётся из него:

```java
ChaosHitboxes.block(BlockTags.ANVIL, (block, hitboxes) -> hitboxes.box("top", 0, 10, 3, 16, 16, 13).roles(ChaosHitboxRole.RAY, ChaosHitboxRole.OUTLINE));
```

## Ванильный моб

Корова, голова которой получает двойной урон. Покрыта только роль урона, поэтому прицел, снаряды и столкновения остаются на ванильном боксе коровы, а удар мимо головы наносит обычный урон:

```java
ChaosHitboxes.entity(EntityType.COW, (cow, hitboxes) -> {
    double scale = cow.isBaby() ? 0.5d : 1.0d;
    hitboxes.box("head", -4 * scale, 12 * scale, 6 * scale, 4 * scale, 20 * scale, 13 * scale).roles(ChaosHitboxRole.DAMAGE).damage(2.0f);
});
```

## Построение частей

Координаты боксов в пикселях, 16 на блок. У блока начало координат в нижнем северо-западном углу клетки, у сущности - в её позиции с поворотом по рысканию тела, перед смотрит по +Z.

| Вызов | Действие |
|---|---|
| `box(name, minX, minY, minZ, maxX, maxY, maxZ)` | Добавляет часть. Остальные вызовы идут цепочкой по возвращённому боксу. |
| `.pivot(x, y, z)` | Точка, вокруг которой поворачивают следующие вызовы. |
| `.rotate(x, y, z)` или `.rotate(Quaternionfc)` | Поворачивает бокс, углы в градусах. |
| `.offset(x, y, z)` | Сдвигает бокс. |
| `.roles(role, ...)` | Роли части; без этого вызова у неё все роли. |
| `.damage(factor)` | Множитель урона при попадании в часть, работает с ролью урона. |
| `time()` | Секунды игрового времени мира, одинаковые на клиенте и сервере. |
| `model(model, animation, clip, seconds, modelToOwner)` | Ставит модель GeckoLib в позу на момент клипа, не рисуя её. |
| `retained()` | Ставит в позу retained-модель блока `ChaosRetainedBlock` с её текущей анимацией. |
| `bone(name, bone)`, `bone(bone)` | Добавляет часть по кости поставленной модели; бокс следует за костью. |

## Роли

Роль, которую покрывает хотя бы одна часть, заменяет ваниль для этой роли. Роль, которую не покрыла ни одна часть, остаётся ванильной, так что провайдер заменяет ровно то, что ему нужно.

| Роль | Блоки | Сущности |
|---|---|---|
| `COLLISION` | Движение и стояние на частях | Столкновения других сущностей с частями |
| `OUTLINE` | Обводка выделения вокруг частей | Рёбра при F3+B |
| `RAY` | Прицел и использование: игрок наводится на часть под перекрестием | Прицел и атаки |
| `PROJECTILE` | Стрелы и другие снаряды попадают в части | Снаряды попадают в части |
| `DAMAGE` | Не используется | Урон от попадания в часть умножается на её множитель; попадание мимо частей оставляет множитель 1 |

Сервер повторяет проверку частей для каждого использования и атаки: луч из глаз игрока должен попасть в часть в пределах ванильной дальности, которая меряется до части, а не до блока или бокса сущности. Часть блока считается, пока выходит из клетки не дальше `reach()` блоков.

## Чтение частей

`ChaosHitboxes.of(level, pos, partialTick)` и `ChaosHitboxes.of(entity, partialTick)` возвращают части в текущей позе или пустой список, если у владельца нет провайдера. Каждый `ChaosHitbox` хранит имя, позу, размер, роли и множитель урона и умеет `raycast`, `contains` и `enclosingBox`.

## Ограничения

- Твёрдые части толкают тела только в потоке, которому принадлежит мир. Код, который спрашивает форму столкновения блока из другого потока, получает ванильную форму, а частей block entity там нет, потому что сама сущность оттуда недоступна.
- Блоки, которые двигают контрапции (Create и похожие), во время движения сохраняют ванильные формы.
- Мобы из нескольких частей (`GeoMultipartEntity`) сохраняют свои сущности-части; их части тоже читаются через `ChaosHitboxes.of`.

## Как увидеть части

При включённых хитбоксах сущностей (F3+B) и включённой настройке **Показывать зоны взаимодействия** в настройках ChaosLib части блоков и сущностей под прицелом и рядом обводятся цветом, а имя части под перекрестием пишется на экране.

![Лопасти примера вентилятора с хитбоксами обведены за пределами его блока, под прицелом подписана ступица hub](../images/hitboxes/fan-outline.png)

См. также: [Сборка](Building.md), [Настройки](Configuration.md), [Блоки на GPU](Block-Visuals.md).
