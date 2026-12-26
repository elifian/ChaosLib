# Retained Blocks

The retained engine draws blocks from loaded sections on the GPU with shader effects and coloured light, and does no Java work per block per frame. Your own block implements `ChaosRetainedBlock`. For a block whose class you do not own, register a provider per block or tag through `ChaosRetainedBlocks`, on both sides during mod initialisation; hitboxes built with `retained()` read it on the server too.

## Vanilla block

The lodestone becomes a glowing lamp:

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

The provider has every drawing method of `ChaosRetainedBlock`: rotation, offset, scale, animation, partners, light colour. A registration for the block wins over one for a tag; a block that implements the provider itself ignores both.

## Hiding the vanilla model

While the retained engine runs, the appearance replaces the block's vanilla chunk model. `replacesModel` returning false draws it in addition instead. Switching the engine off or a failed start brings the vanilla model back. `ChaosBlockModels.hide` does the same without the retained engine, for a block drawn by a block entity renderer.

A hidden model behaves like a block of your own whose render shape is `INVISIBLE`, with vanilla, Sodium and Embeddium alike:

- The item, break particles and collision stay.
- Hit particles, the crack overlay and the model of a falling or piston-moved block are not drawn.
- The block occludes nothing, so neighbours' faces against it are drawn.

## Break particles

Particles of a broken block take their texture from a provider registered per block or tag:

```java
ChaosBlockParticles.register(BlockTags.LOGS, (state, level, pos) -> ChaosBlockParticles.breakTexture(LOG_TEXTURE));
```

See also: [Animations](Animations.md), [Hitboxes](Hitboxes.md), [Block Visuals](Block-Visuals.md).
