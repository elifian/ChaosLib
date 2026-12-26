# Configuration

Every key of ChaosLib's config files, with its default, limits and effect. The files are in `config/chaoslib/` in the game folder.

| File | Side | Contents |
|---|---|---|
| `chaoslib-client.json5` | Client | Rendering, the Sodium pages and per-object settings |
| `chaoslib-common.json5` | Client and server | Example content |
| `chaoslib-core.json5` | Client | Shader compilation, and tweaks of Sodium's video settings screen |

ChaosLib reads the files at start and writes them back at once, so a missing key gets its default and every key gets a comment line. Values outside the limits are moved to the nearest limit. A file that cannot be read is replaced with defaults, and the log names it. The settings screens write to the same files, so edit them with the game closed.

## chaoslib-client.json5

### rendering

| Key | Setting | Default | Range | Effect |
|---|---|---|---|---|
| `amdRenderingSafetyMode` | AMD Rendering Safety | `auto` | `auto`, `force_default`, `force_amd_safe` | `force_amd_safe` animates models through transform feedback instead of compute shaders, which can avoid crashes on AMD cards at some cost in accuracy. `auto` turns it on for AMD/ATI Radeon GPUs, `force_default` keeps compute shaders. The setting is greyed out on other GPUs. |
| `lod` | Distant Model Simplification | `true` | | Distant models lose small parts first. Off draws full models at every distance. |
| `occlusionCulling` | Occlusion Culling | `true` | | Skips models hidden behind terrain and block entities, tested against a depth pyramid of the current frame. |
| `blockRenderDistance` | Block Render Distance | `64` | 16-544 | Distance in blocks at which retained blocks stop being drawn, set in steps of 16 up to 512. `528` follows the chunk render distance, `544` removes the limit. Below `544` it never goes past the chunk render distance plus 32 blocks. |
| `lightVolumeRadiusSections` | | `6` | 2-16 | Radius of the light volume around the camera, in chunk sections. |
| `lightVolumeUpdateBudgetMicros` | | `2000` | 250-20000 | Time per frame for light volume updates, in microseconds. |
| `coloredLightBudgetMicros` | | `600` | 250-20000 | Time per frame for coloured light updates, in microseconds. |
| `coloredLightSkipUnlitBlockers` | | `true` | | While no coloured light source exists, blocks moved on ships are not tracked for coloured light. |
| `footPlanting` | | `true` | | Bends the legs of foot planting entities onto uneven ground. |
| `footPlantingDistance` | | `48` | 8-128 | Distance in blocks from the camera within which legs are planted. |
| `itemReplay` | Item Replay | `true` | | Records the items that block entities draw and dropped item entities once and replays the recorded vertices instead of rebuilding every quad each frame. Items with an enchantment glint are drawn the regular way. |
| `blockEntityVisuals` | GPU Block Entities | `true` | | Draws chests and other vanilla block entities on the engine, see [Block Visuals](Block-Visuals.md). |
| `disabledBlockEntityVisuals` | Choose GPU Blocks... | `[]` | Type ids | Block entity types that keep their own renderer while `blockEntityVisuals` is on, such as `"minecraft:bell"`. Ids of mods that are not installed are kept. |

Keys with an empty Setting column exist only in the file.

### sodium

| Key | Setting | Default | Range | Effect |
|---|---|---|---|---|
| `showDebugOverlay` | Debug Overlay | `false` | | Shows an overlay for the ChaosLib object under the crosshair: renderer, model, animation, level of detail and whether its animation runs on the GPU or the CPU. |
| `showBlockZones` | Show Interaction Zones | `true` | | While hitboxes are shown (F3+B), outlines the interaction zones and faces of blocks that provide them through ChaosLib. |
| `objectOverrides` | Block Entity Objects page | `{}` | | Per-object settings keyed by the block entity's Java class name. |

![The debug overlay for the Example Dragon, animated on the GPU by the engine](../images/debug/overlay_en.png)

Each entry of `objectOverrides` has two keys:

| Key | Setting | Default | Range | Effect |
|---|---|---|---|---|
| `enabled` | Object name | `false` | | Uses `gpuSkinningMode` for this object. Off leaves the mod's defaults. |
| `gpuSkinningMode` | Skinning Mode | `AUTO` | `AUTO`, `FORCE_GPU`, `FORCE_CPU` | `AUTO` lets ChaosLib decide, `FORCE_GPU` prefers GPU animation where the GPU supports it, `FORCE_CPU` turns GPU animation off for this object. |

The Block Entity Objects page lists only block entities from mods that have ChaosLib models; any other entry you write by hand:

```json5
sodium: {
    objectOverrides: {
        "com.example.mod.block.ExampleBlockEntity": {
            enabled: true,
            gpuSkinningMode: "FORCE_CPU"
        }
    }
}
```

Changing **GPU Block Entities** or the switched-off types moves block entities between renderers in place. Any other change in this file reloads the world renderer, as a change of render distance does.

## chaoslib-common.json5

| Key | Default | Range | Effect |
|---|---|---|---|
| `enableExamples` | `false` | | Registers ChaosLib's example blocks, items and entities. They are registry entries, so the value is kept the same on the server and on every client. |

The examples are listed in [Getting Started](Getting-Started.md#what-chaoslib-does-by-itself).

## chaoslib-core.json5

`shaderCompileHelpers` works on OpenGL. The `additional` keys are on the Additional Tweaks page and act only with Sodium.

| Key | Setting | Default | Range | Effect |
|---|---|---|---|---|
| `shaderCompileHelpers` | Compile in Helper Processes | `true` | | Builds shader programs that are not cached yet in up to four separate processes, so the game does not freeze while a shader pack loads. Each one uses about 350 MB of memory and closes after 10 seconds without work. With little free memory fewer are started. |
| `additional.wideSodiumVideoSettings` | Wide Video Settings Screen | `true` | | Sodium's video settings fill the window instead of a narrow centred column. Takes effect the next time the screen opens. |
| `additional.rememberSodiumScrollPosition` | Remember Scroll Position | `true` | | Sodium's video settings reopen where they were left instead of at the top. The position is kept until the game closes. |

See also: [Getting Started](Getting-Started.md), [Block Visuals](Block-Visuals.md), [FAQ](FAQ.md).
