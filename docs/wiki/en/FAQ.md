# FAQ

**Do I need ChaosLib?**
Yes, if another mod requires it: it is a library that mods build animated creatures and hitboxes on. Without such mods it only speeds up drawing of vanilla block entities and dropped items, see [Getting Started](Getting-Started.md#what-chaoslib-does-by-itself).

**Which versions?**
Minecraft 1.21.1 on NeoForge and Fabric, 1.20.1 on Forge and Fabric, and 26.3 on NeoForge and Fabric as a beta.

**Client or server?**
Both, when the mod that uses it runs on both. On Fabric, Fabric API is needed too.

**Does it work with Sodium?**
Yes, and its settings appear in Sodium's video settings. It also works with Embeddium.

**Which shader packs work?**
Avel shader packs, which shade ChaosLib models. Iris and Oculus are not supported; while their shader pack is on, block entities go back to vanilla rendering.

**Where are the settings on Fabric?**
In Sodium's video settings. Fabric has no mod list entry for ChaosLib, so without Sodium the settings are changed in `config/chaoslib/`, see [Configuration](Configuration.md).

**Why does a chest look vanilla?**
The type is switched off, another mod renders it or changes its model, Entity Texture Features is a version ChaosLib cannot read, an Iris or Oculus shader pack is on, or the GPU lacks what the engine needs. [Block Visuals](Block-Visuals.md#when-blocks-stay-vanilla) lists the cases.

**The game crashes on an AMD card. What helps?**
**AMD Rendering Safety** set to Auto already turns on AMD Safe Mode on AMD/ATI Radeon GPUs. If it was set to Standard Rendering, set it back to Auto or to AMD Safe Mode. On other GPUs the setting is greyed out.

**What is in `cache/chaoslib`?**
Compiled shaders the graphics driver hands back: OpenGL program binaries in `gl`, Vulkan pipeline caches in `vulkan`. Each folder holds up to 32 MiB, and entries unused for 30 days are deleted. A driver update makes the old entries unused. Deleting the folder costs only a recompile.

**Where do the example blocks and mobs come from?**
They are off by default. If they are there, `enableExamples` is `true` in `config/chaoslib/chaoslib-common.json5`; set it to `false` on the server and on every client.

**Can I use it in a modpack?**
Yes, under CC BY-NC-SA 4.0 with the additional terms in the license. Commercial use requires written permission.

See also: [Getting Started](Getting-Started.md), [Compatibility](Compatibility.md).
