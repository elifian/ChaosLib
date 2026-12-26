# Block Visuals

Some vanilla block entities are drawn by ChaosLib's own engine rather than by their vanilla renderers. Below: which ones, when they stay vanilla, and how a player switches types off.

![A storage hall of chests, ender chests and shulker boxes drawn on the GPU](../images/block-visuals/storage-hall.png)

![A row of bells swinging after a redstone pulse](../images/block-visuals/bell-row.png)

## Which blocks

| Block | Type id | What moves on the GPU |
|---|---|---|
| Chest, trapped chest | `minecraft:chest`, `minecraft:trapped_chest` | Lid |
| Ender chest | `minecraft:ender_chest` | Lid |
| Shulker box, every colour | `minecraft:shulker_box` | Lid |
| Bell | `minecraft:bell` | Bell body |
| Skeleton, wither skeleton, zombie and creeper heads | `minecraft:skull` | Nothing |
| Bed, every colour | `minecraft:bed` | Nothing |
| Sign, every wood | `minecraft:sign` | Nothing |
| Hanging sign, every wood | `minecraft:hanging_sign` | Nothing |

- Chests keep the Christmas textures that Minecraft shows from December 24 to 26.
- Heads are drawn on the floor and on walls. Player heads stay vanilla because their skins are downloaded, and dragon and piglin heads because their jaw and ears animate.
- The engine draws the sign body; the text stays with the vanilla renderer.
- Every other block entity, banners and decorated pots among them, keeps its vanilla renderer.

Chests from other mods are drawn on the engine only when the mod registers them through ChaosLib's API. They then appear in the menu under that mod's name. When the player breaks such a block, the crack overlay covers its body only if the mod leaves its usual renderer nothing to draw (`Residual.NONE`); with `Residual.VANILLA` the crack covers only the parts that renderer still draws, such as items or text.

## When blocks stay vanilla

The whole feature steps back in these cases:

- **GPU Block Entities** is off.
- The GPU lacks what the engine needs: OpenGL 4.3 compute shaders, storage buffers and multi-draw indirect, or Vulkan where ChaosLib renders through it.
- An Iris or Oculus shader pack is on. Block entities go back to vanilla until the pack is turned off. Avel shader packs shade the engine's models, so with Avel the blocks stay on the GPU.

Single types stay vanilla in these cases, and the menu marks them **Mod renderer**:

- Another mod registered its own renderer for the type.
- Another mod replaced the type's model, as Entity Model Features in a version ChaosLib cannot read does, see [Entity Model Features](#entity-model-features).
- Entity Texture Features is installed in a version ChaosLib cannot read: anything but 7.2, or a 7.2 release whose internals changed. Every type in the table above then keeps its vanilla renderer, and the menu names the reason.

## Entity Texture Features

With ETF 7.2 the engine asks ETF what each block entity looks like, as ETF's own hooks into the vanilla renderers do, and draws all of it on the GPU:

- Random and numbered variants and variants picked by `.properties` rules all work. Textures with rules are asked again at ETF's texture update frequency, so a rule on weather or on a name changes the block without a reload.
- Emissive textures (`_e`) glow through the engine's glow layer, bright or shaded as ETF's emissive mode says. Heads take the texture ETF cuts the glowing pixels out of, with the glow over it.
- An enchanted texture (`_enchant`) covers the block where it is opaque and carries the moving enchantment glint, at the speed and strength from the accessibility settings.
- A light set in properties (`vanillaBrightnessOverride`) lights the whole block.
- A render type set in properties: `translucent` and `translucent_cull` draw blended, `translucent` from both sides; `end_portal` draws the end gateway's starfield; `outline` draws nothing, as the outline only shows on glowing entities.
- Beds and bells keep the colour of their transparent pixels, as vanilla's solid draw does.
- Under an Avel shader pack the glint, the end gateway and the solid draw of beds and bells come through the pack's own programs. Iris and Oculus packs keep the vanilla renderer, as without ETF.

## Entity Model Features

With EMF 3.3 the engine draws the models a resource pack gives to every type it draws itself: chests, trapped and ender chests, bells, shulker boxes and heads, beds, signs and hanging signs. Each chest kind takes its own model (`chest.jem`, `trapped_chest.jem`, `ender_chest.jem`), as with EMF. Static and animated models, variants picked by `.properties` rules (`names`, `heights` and the rest), part textures and ETF textures on top of them look the same as with EMF's own rendering. EMF still evaluates the pack's animations and ChaosLib draws the posed parts; an animation that reads only constants and part values, such as a lid tilt, is posed when the block changes, not every frame. A variant is asked again as often as EMF's model update setting says, for blocks in view. Other EMF versions, or a 3.3 release whose internals changed, leave every type whose model EMF replaces on the vanilla renderer, and the menu names the reason.

## Switching types off

**GPU Block Entities** on the Core Settings page switches the whole feature. **Choose GPU Blocks...** under it opens the **Blocks on the GPU** menu:

- Types are grouped by mod, vanilla first. A click on a mod's name switches all its types.
- A search field appears when the list is longer than the screen.
- **All on** and **All off** switch every type in the list, or every type the search found.
- While **GPU Block Entities** is off, the rows say **Off in video settings**; the choices apply once it is on again.
- Changes apply when the menu closes. Switched types change renderers without reloading the world.

![The Blocks on the GPU menu with every vanilla type on](../images/settings/gpu_en.png)

The menu writes the switched-off types to `disabledBlockEntityVisuals` in `chaoslib-client.json5`. With the game closed, the list can be edited by hand:

```json5
rendering: {
    disabledBlockEntityVisuals: ["minecraft:bell", "minecraft:skull"]
}
```

Ids of mods that are not installed stay in the list.

See also: [Configuration](Configuration.md), [Compatibility](Compatibility.md), [FAQ](FAQ.md).
