# Compatibility

The mods ChaosLib works with, the versions, and what changes when they are installed.

## Supported mods

| Mod | What happens |
|---|---|
| Sodium | ChaosLib adds its pages to Sodium's video settings and draws its models alongside Sodium's chunk renderer. The Additional Tweaks page changes Sodium's own settings screen. |
| Embeddium | ChaosLib adds its pages to Embeddium's video settings and draws its models alongside Embeddium's chunk renderer. |
| Avel | Avel shader packs shade ChaosLib models, and block entities stay on the engine while an Avel pack is on. |
| Flywheel | Flywheel leaves alone the block entities ChaosLib draws. |
| Sable | Models on Sable sub-levels move with them. |
| FallenLib | ChaosLib models are drawn in FallenLib's views into other worlds. |
| Chloride | The debug overlay moves below Chloride's FPS display in the top-left corner. |

## Mods that keep blocks vanilla

These mods work with ChaosLib, but some block entities keep their vanilla renderers while they are installed. [Block Visuals](Block-Visuals.md#when-blocks-stay-vanilla) has the details.

| Mod | What stays vanilla |
|---|---|
| Entity Texture Features in versions other than 7.2 | Every type ChaosLib draws |
| Entity Model Features in versions other than 3.3 | Every type whose model it replaces |
| Mods with their own renderer for a vanilla type | That type |

## Not supported

| Mod | Why |
|---|---|
| Iris, Oculus | ChaosLib has no renderer for their shader packs. While such a pack is on, every block entity goes back to its vanilla renderer, and retained blocks are drawn on the CPU through the pack's programs. They cast shadows only when the pack casts block entity shadows (in Complementary, the entity shadow option set to all). |

See also: [Block Visuals](Block-Visuals.md), [Getting Started](Getting-Started.md), [FAQ](FAQ.md).
