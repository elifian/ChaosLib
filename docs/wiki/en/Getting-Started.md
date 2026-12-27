# Getting Started

Installing ChaosLib, what it does without other mods, and where its settings are.

## Installing

ChaosLib works alone and as a library for other mods. The jar goes into the `mods` folder of the client; when another mod requires it, on the server too. Every Minecraft version and loader has its own jar; there is no universal one.

| Minecraft | Loaders | Java | Notes |
|---|---|---|---|
| 1.21.1 | NeoForge 21.1+, Fabric | 21 | Main version |
| 1.20.1 | Forge 47+, Fabric | 17 | |
| 26.3 | NeoForge, Fabric | 25 | Beta |

On Fabric, ChaosLib needs Fabric API and Fabric Loader 0.19 or newer on 26.3, 0.16 or newer on 1.21.1, 0.15 or newer on 1.20.1.

## What ChaosLib does by itself

Without other mods, ChaosLib changes three things:

- It draws chests, ender chests, shulker boxes, bells, mob heads, beds and signs on its engine. [Block Visuals](Block-Visuals.md) lists the rules.
- Item Replay records the items that block entities draw and dropped item entities once and replays the recorded vertices every frame. Items with an enchantment glint are drawn the regular way.
- It registers example content: Example Retained Block, Lamp, White Lamp, Item Pipe and Chest blocks, the Example Trident, and the Example Animated Entity, Multipart Entity, Dragon, Spider, Ground Walker and Wall Crawler. None of it is in a creative tab; it is reached through `/give` and `/summon` with the `chaoslib:` namespace. It is off by default: `enableExamples: true` in `chaoslib-common.json5` turns it on, on the server and on every client, see [Configuration](Configuration.md#chaoslib-commonjson5).

![Example Dragon and Example Spider from the example content](../images/examples/dragon-and-spider.png)

## Where the settings are

![ChaosLib Settings opened from the mod list: Core Settings, Shaders and Additional Tweaks](../images/settings/core_en.png)

- With Sodium or Embeddium, ChaosLib adds pages to the video settings: Core Settings, Block Entity Objects, which appears only when a mod has block entity models, and Additional Tweaks.
- Additional Tweaks change Sodium's own video settings screen, so they need Sodium.
- On NeoForge and Forge, the ChaosLib Settings screen opens from the mod list. Fabric has no mod list entry, so without Sodium the settings are changed in the config files.
- Choose GPU Blocks... on the Core Settings page opens the Blocks on the GPU menu described in [Block Visuals](Block-Visuals.md#switching-types-off).

Every setting and its key in the config files is listed in [Configuration](Configuration.md).

See also: [Block Visuals](Block-Visuals.md), [Compatibility](Compatibility.md), [FAQ](FAQ.md).
