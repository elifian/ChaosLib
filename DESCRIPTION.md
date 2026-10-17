<center>

# ChaosLib

### Animated models, GPU rendering and living creatures for Minecraft mods.

**Write a mob or a block once. ChaosLib animates it, draws it on the GPU and keeps it fast with hundreds on screen.**

<img src="https://img.shields.io/badge/Minecraft-1.20.1%20%7C%201.21.1-62B47A?style=for-the-badge" alt="Minecraft 1.20.1 and 1.21.1"/> <img src="https://img.shields.io/badge/Loaders-Forge%20%7C%20NeoForge%20%7C%20Fabric-DF8A3A?style=for-the-badge" alt="Forge, NeoForge and Fabric"/> <img src="https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-EF9421?style=for-the-badge" alt="CC BY-NC-SA 4.0"/>

</center>

---

ChaosLib is a library: it adds nothing to the game by itself. **Players only need it when another mod requires it**, and then they install it like any other mod, on the client and on the server.

For mod developers, ChaosLib replaces the usual animation library and the renderer behind it. Its model and animation API will look familiar to anyone moving from GeckoLib: the same `.geo.json` models, `.animation.json` files and controllers. Underneath, models are skinned and drawn on the GPU, blocks and entities are batched into a few indirect draws, and the server can simulate whole creatures, not just play animations.

## What you get

### Rendering

- **Retained render engine.** Blocks and entities are culled and drawn on the GPU with indirect draws, without Java work per object every frame.
- **Blocks without block entities.** Animated blocks such as chests open and close through predicted animations, with no block entity and no ticking.
- **GPU skinning.** Shared poses, pose caching and instancing, with a CPU fallback that can be forced per object.
- **Culling and detail.** Models hidden behind terrain are skipped using a depth pyramid of the current frame, and distant models lose their small parts first.
- **Coloured light.** Any block, vanilla or modded, can emit or filter coloured light that spreads on the GPU and looks the same with and without shader packs.
- **Looks.** Emissive layers, custom render passes, per-bone materials, shader effects, and break particles taken from the block's own texture.

### Animation

- Animation controllers with blending, transitions and procedural layers.
- Animations triggered on the server reach every client tracking the entity.
- Molang expressions and queries.
- Client entity ticks spread across frames, so a crowd of mobs does not stall the tick frame.

### Creatures

- **Multipart entities.** Hitboxes follow the bones, with collision, push-out and per-part rules for damage, targeting, projectiles and use.
- **Procedural walkers.** The server simulates the body and every foot; legs plant where they land and step when left behind, so creatures climb steps, walls and ceilings.
- **Foot planting.** Bends the legs of any animated entity onto uneven ground after animation.

### Block data

- Typed data stored at any block position on the server, without a block entity. Saved with the chunk, and nothing is allocated where it is unused.
- Block networks, such as item pipes, built on top of it.
- Readable and editable in game: `/data get retained <pos>`, and `merge`, `modify` and `remove` like vanilla block data.

### Settings

- ChaosLib pages in Sodium's video settings: render distance for retained blocks, model simplification, occlusion culling, a debug overlay, and per-object overrides.
- Additional tweaks for Sodium's video settings screen: a full-width layout and a remembered scroll position.

## FAQ

**Do I need to install it?**
Only when a mod you use requires it. On its own, ChaosLib changes nothing in game.

**Client or server?**
Both, when the mod that uses it runs on both.

**Does it work with Sodium?**
Yes. On Forge 1.20.1 it works with Embeddium.

**Shader packs?**
ChaosLib models are shaded by Avel shader packs. Iris integration is no longer developed.

**Which versions?**
Minecraft 1.20.1 on Forge and Fabric, Minecraft 1.21.1 on NeoForge and Fabric.

## License

ChaosLib is licensed under CC BY-NC-SA 4.0 with additional terms. Non-commercial use, modification and redistribution are allowed with attribution under the same license. Commercial use needs written permission. See the [full license](https://gitlab.com/elifian/chaoslib/raw/main/LICENSE).
