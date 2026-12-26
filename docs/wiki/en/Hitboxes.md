# Hitboxes

Any block, block entity or entity, vanilla or from another mod, can get hitboxes built from named boxes that rotate and animate. You register a provider, build the parts, and choose which vanilla behaviour each part replaces.

## One provider for everything

A `ChaosHitboxProvider<O>` builds the parts of one owner. `build` is required; the other three are optional:

| Method | Side | Purpose |
|---|---|---|
| `build(owner, hitboxes)` | Both | Adds the parts for the current moment. Runs again when the game needs the parts, so it reads the owner's live state. |
| `reach()` | Both | How far, in blocks, parts of a block may stick out of its cell. Default 1. |
| `use(owner, part, player, hand, location)` | Both | A player used the part. Returning `PASS` hands the click to vanilla. |
| `hit(owner, part, attacker, location)` | Server | A projectile landed on the part, or for an entity a player's melee attack did. Runs before vanilla handles the hit. |

The owner is whatever the provider is registered for. Your own classes implement the interface; for anyone else's you register through `ChaosHitboxes`:

| Registration | Owner |
|---|---|
| `ChaosHitboxes.blockEntity(BlockEntityType<T>, provider)` | The block entity, typed `T` |
| `ChaosHitboxes.block(Block, provider)`, `ChaosHitboxes.block(TagKey<Block>, provider)` | `ChaosHitboxBlock`: level, position and state |
| `ChaosHitboxes.entity(EntityType<E>, provider)` | The entity, typed `E` |
| `ChaosHitboxes.entity(TagKey<EntityType<?>>, provider)` | The entity as `Entity` |
| A `Block`, `BlockEntity` or `Entity` that implements `ChaosHitboxProvider` | The object itself |

When several apply, the object's own implementation wins, then the block entity or entity type, then the block, then a tag. Register during mod setup on both sides; on a dedicated server parts work without any model or renderer.

## Own block entity

A plain `BlockEntity` with rotating blades. The blades are longer than the block and reach into the neighbour cells, so `reach` is raised:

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

## Vanilla block entity

The bell's body swings with the bell. Only aim, outline and projectiles move with it; collision stays vanilla:

```java
ChaosHitboxes.blockEntity(BlockEntityType.BELL, (bell, hitboxes) -> {
    float swing = bell.shaking ? Mth.sin(bell.ticks / (float) Math.PI) / (4.0f + bell.ticks / 3.0f) * Mth.RAD_TO_DEG : 0.0f;
    hitboxes.box("bell", 4, 4, 4, 12, 13, 12).pivot(8, 12, 8).rotate(swing, 0, 0).roles(ChaosHitboxRole.RAY, ChaosHitboxRole.OUTLINE, ChaosHitboxRole.PROJECTILE);
});
```

## Block without a block entity

For a block or a tag the provider's owner is `ChaosHitboxBlock`, and the state is read from it:

```java
ChaosHitboxes.block(BlockTags.ANVIL, (block, hitboxes) -> hitboxes.box("top", 0, 10, 3, 16, 16, 13).roles(ChaosHitboxRole.RAY, ChaosHitboxRole.OUTLINE));
```

## Vanilla mob

A cow whose head takes double damage. Only the damage role is covered, so aim, projectiles and collision keep the cow's vanilla box, and a hit outside the head deals normal damage:

```java
ChaosHitboxes.entity(EntityType.COW, (cow, hitboxes) -> {
    double scale = cow.isBaby() ? 0.5d : 1.0d;
    hitboxes.box("head", -4 * scale, 12 * scale, 6 * scale, 4 * scale, 20 * scale, 13 * scale).roles(ChaosHitboxRole.DAMAGE).damage(2.0f);
});
```

## Building parts

Box coordinates are in pixels, 16 to a block. For a block the origin is the cell's lower north-west corner; for an entity it is its position, turned with its body yaw, front along +Z.

| Call | Effect |
|---|---|
| `box(name, minX, minY, minZ, maxX, maxY, maxZ)` | Adds a part. Calls on the returned box chain. |
| `.pivot(x, y, z)` | Point the next rotations turn around. |
| `.rotate(x, y, z)` or `.rotate(Quaternionfc)` | Turns the box, angles in degrees. |
| `.offset(x, y, z)` | Moves the box. |
| `.roles(role, ...)` | Roles of the part; without this call it has all of them. |
| `.damage(factor)` | Damage multiplier for a hit on the part, used by the damage role. |
| `time()` | Seconds from the level's game time, the same on client and server. |
| `model(model, animation, clip, seconds, modelToOwner)` | Poses a GeckoLib model at a clip time without drawing it. |
| `retained()` | Poses the retained block model of a `ChaosRetainedBlock` with its current animation. |
| `bone(name, bone)`, `bone(bone)` | Adds a part fitted to a bone of the posed model; the box follows the bone. |

## Roles

A role covered by at least one part replaces vanilla for that role. A role no part covers stays vanilla, so a provider replaces exactly what it needs.

| Role | Blocks | Entities |
|---|---|---|
| `COLLISION` | Movement and standing on the parts | Movement of other entities against the parts |
| `OUTLINE` | Selection outline drawn around the parts | Edges drawn with F3+B |
| `RAY` | Aim and use: the player targets the part under the crosshair | Aim and attacks |
| `PROJECTILE` | Arrows and other projectiles land on the parts | Projectiles land on the parts |
| `DAMAGE` | Not used | Damage of a hit on a part is multiplied by its factor; a hit on no part keeps factor 1 |

The server repeats the part test for every use and attack: the player's eye ray must meet a part within the vanilla reach, measured to the part rather than to the block or the entity's bounding box. A part of a block counts up to `reach()` blocks outside its cell.

## Reading parts

`ChaosHitboxes.of(level, pos, partialTick)` and `ChaosHitboxes.of(entity, partialTick)` return the posed parts, an empty list when the owner has no provider. Each `ChaosHitbox` carries its name, pose, size, roles and damage factor, plus `raycast`, `contains` and `enclosingBox`.

## Limits

- Colliding parts move bodies only on the thread that owns the level. Code that asks for a block's collision shape from another thread gets the vanilla shape, and a block entity's parts are missing there because the block entity is not reachable.
- Blocks moved by contraptions (Create and similar) keep their vanilla shapes while they move.
- Multipart entities (`GeoMultipartEntity`) keep their own part entities; their parts are also readable through `ChaosHitboxes.of`.

## Seeing the parts

With entity hitboxes on (F3+B) and **Show Interaction Zones** on in the ChaosLib settings, parts of targeted and nearby blocks and entities are outlined in colour, and the part under the crosshair is named on screen.

![The blades of the Example Hitbox Fan outlined beyond its block, the hub named under the crosshair](../images/hitboxes/fan-outline.png)

See also: [Building](Building.md), [Configuration](Configuration.md), [Block Visuals](Block-Visuals.md).
