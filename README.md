<div align="center">
<img src="docs/page/images/logo.png" alt="ChaosLib"/>

<img src="https://img.shields.io/badge/Minecraft-1.20.1%20%7C%201.21.1%20%7C%2026.3-C22F33?style=for-the-badge" alt="Minecraft 1.20.1, 1.21.1, 26.3"/> <img src="https://img.shields.io/badge/Loaders-NeoForge%20%7C%20Forge%20%7C%20Fabric-8E1D21?style=for-the-badge" alt="NeoForge, Forge and Fabric"/>

<a href="common"><img src="https://img.shields.io/badge/Java-73.1k%20lines-5A1416?style=for-the-badge" alt="73.1k lines of Java"/></a> <a href="common/src/main/resources/assets/chaoslib/shaders"><img src="https://img.shields.io/badge/Shaders-4.6k%20lines-8E1D21?style=for-the-badge" alt="4.6k lines of shader code"/></a> <a href="https://github.com/elifian/ChaosLib/wiki/Home"><img src="https://img.shields.io/badge/Wiki-38343D?style=for-the-badge" alt="Wiki"/></a>

<img src="https://img.shields.io/badge/English-C22F33?style=for-the-badge" alt="English"/> <a href="README.ru.md"><img src="https://img.shields.io/badge/%D0%A0%D1%83%D1%81%D1%81%D0%BA%D0%B8%D0%B9-38343D?style=for-the-badge" alt="Русский"/></a>

<h2>An animation library for mods that goes further than GeckoLib: it carries crowds of animated mobs, spares the server and gives mobs multiple hitboxes.</h2>

<h3>ChaosLib reads GeckoLib models and animations and adds smooth transitions, procedural animation and mobs built from several parts. Identical models are animated once for all of them, the server builds hitboxes without models or rendering, and every body part can take its own damage.</h3>

<img src="docs/page/images/animation.png" alt="Animation"/>

<h3><b>GeckoLib compatible</b>: it reads <code>.geo.json</code> models and animations in GeckoLib and Bedrock formats.</br><b>Smooth transitions</b>: animations blend and flow into one another, procedural animation layers on top, and values can come from Molang expressions.</br><b>Anything</b>: your own, vanilla and other mods' mobs and block entities can be animated, with no special base class.</br><b>Animations from the server</b> show for every player nearby.</h3>

<img src="docs/page/images/performance.png" alt="Performance"/>

<h3><b>Crowds</b>: identical models are animated once and drawn together, so a herd or an army of mobs costs far less than as many separate models.</br><b>Nothing extra drawn</b>: models behind walls are skipped, and distant ones lose small details first.</br><b>No stutter</b>: client-side mob updates are spread across frames, so a crowd does not load a single frame.</h3>

<img src="docs/page/images/server.png" alt="Server"/>

<h3><b>Hitboxes without rendering</b>: the server builds part hitboxes once per tick and needs no models or rendering.</br><b>Damage per part</b>: hits, shots and interaction with every body part are handled by the server.</br><b>Procedural walking</b> runs on the server along with the body and legs, so every player sees the same steps.</h3>

<img src="docs/page/images/hitboxes.png" alt="Hitboxes"/>

<h3><b>Multiple hitboxes</b>: a mob can be built from parts, like the Ender Dragon, and the parts can follow the model's bones as it animates.</br><b>Damage per part</b>: a head can take more damage than a tail, and a part can serve only collision, only aiming or only damage.</br><b>Not only your mobs</b>: any block, block entity or mob can get such hitboxes, vanilla ones too.</br><b>Procedural walking</b>: legs find their footing on blocks, and mobs climb steps, walls and ceilings.</h3>

<img src="docs/page/images/blocks.png" alt="Blocks on the GPU"/>

<img src="docs/page/images/performance_chart.png" alt="Block entities in vanilla and in ChaosLib, FPS and frame time on RTX 4060"/>

<h3>Separately, ChaosLib speeds up vanilla chests, shulker boxes, bells, heads, beds and signs, so rooms full of chests cost the CPU less. Dropped items are cheaper to draw too.</br>Models and textures from Entity Model Features and Entity Texture Features resource packs stay in place.</br>Any block type can be switched off in the settings.</h3>

<img src="docs/page/images/shader_packs.png" alt="Shader Packs"/>

<h3>Shader packs work with ChaosLib only through Avel: there ChaosLib models get the same shadows and lighting as vanilla ones. Iris and Oculus are not supported, and with their shaders block entities fall back to vanilla rendering.</h3>

<img src="docs/page/images/translations.png" alt="Translations"/>

<img src="docs/page/images/translations_chart.png" alt="Interface translation by language"/>

<h3>The interface is in English and Russian. How to add a language is on the Translating page of the <a href="https://github.com/elifian/ChaosLib/wiki/Translating">wiki</a>.</h3>

<img src="docs/page/images/documentation.png" alt="Documentation"/>

<h3>The <a href="https://github.com/elifian/ChaosLib/wiki/Home">wiki</a> has API guides for mod authors: animation, hitboxes, procedural walking, block data and custom blocks with shader effects and coloured light. Settings and compatibility are there too.</h3>

<img src="docs/page/images/license.png" alt="License"/>
<a href="LICENSE"><img src="https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-8E1D21?style=for-the-badge" alt="CC BY-NC-SA 4.0"/></a>

<h3>All versions of this project, including previous commits, since March 25, 2025, are copyright (c) Elifian and licensed under CC BY-NC-SA 4.0 with the additional terms in <a href="LICENSE">LICENSE</a>. Non-commercial use, modification and redistribution are permitted with attribution under the same license. Commercial use requires explicit written permission.</h3>
</div>
