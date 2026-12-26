# Translating

ChaosLib is written in English, and Russian is fully translated. Below: the translation kit, testing a translation in the game and placeholders.

## What there is to translate

- **Settings**: the pages ChaosLib adds to the Sodium video settings (Core Settings, Block Entity Objects, Additional Tweaks) with their tooltips and the debug overlay, the Blocks on the GPU menu, the ChaosLib Settings screen and the AMD rendering safety option. 115 lines.
- **Commands**: the chat messages of `/data get retained` and `/data modify retained`. 5 lines.
- **Example content**: names of the example blocks, items, entities and chests. 20 lines.

That is 140 lines in two files; the kit shows them as one list. Anything left untranslated shows in English, so a half-finished translation still works.

## Coverage

| Language | Locale | Lines |
|---|---|---|
| English | `en_us` | 100% |
| Русский | `ru_ru` | 100% |

A line counts as translated when it is filled and differs from English. Lines that read the same in most languages, such as `GPU`, `CPU` or `ChaosLib Debug`, count as translated.

## Step by step

### With the translation kit

The kit needs nothing installed and no source folder: it downloads the current English texts itself and opens an editor in the browser.

1. Download the kit for the system from the [latest release](https://github.com/elifian/ChaosLib/releases/latest) and unzip it anywhere:

   | System | x64 | arm64 |
   |---|---|---|
   | Windows | `chaoslib-translation-kit-windows-x64.zip` | `chaoslib-translation-kit-windows-arm64.zip` |
   | macOS | `chaoslib-translation-kit-macos-x64.zip` | `chaoslib-translation-kit-macos-arm64.zip` |
   | Linux | `chaoslib-translation-kit-linux-x64.zip` | `chaoslib-translation-kit-linux-arm64.zip` |

   Most Windows and Linux PCs are x64; a Mac with Apple Silicon (M1 and newer) is arm64, an Intel Mac is x64.

2. Start `fallen-translate` in the unzipped folder (on Windows and macOS a double-click is enough). A console window opens, then the editor in the browser; keep the window open while translating.
3. Pick the language by its Minecraft code (`de_de`, `ja_jp`, `zh_cn` and so on) and translate. The editor checks placeholders, flags lines left in English and marks lines whose English changed since they were translated. ChaosLib draws its texts with the regular Minecraft font, so the editor shows no font preview.
4. Press Save, then Build resource pack. The work and `ChaosLib de_de.zip` are in the folder `chaoslib_translation` next to the program.
5. Check the pack in the game, see [Testing in the game](#testing-in-the-game). Every later start of the kit downloads the English again and adds the lines that appeared since.
6. When the work is done, send `de_de.json` from that folder to the mod author or open a pull request with it.

Without internet the kit works from the texts it downloaded last time.
On macOS Gatekeeper stops the first start: System Settings > Privacy & Security > Open Anyway lets it through.

![The first start asks for the language code; the languages already in the mod are one click away](../images/translate/picker_en.png)

![The Interface tab: English, Russian to compare and the German translation of the Blocks on the GPU lines](../images/translate/interface_en.png)

![The Problems filter: a missing %s placeholder and a line left in English](../images/translate/problems_en.png)

### Testing in the game

Drop the zip into the `resourcepacks` folder of the game, turn it on in Options > Resource Packs and pick the language in Options > Language. The pack declares resource pack formats 15 to 97, so the same zip fits every Minecraft version ChaosLib runs on, from 1.20.1 to 26.3.

Most lines are on the ChaosLib pages of the Sodium video settings; Choose GPU Blocks... on Core Settings opens the Blocks on the GPU menu, and on NeoForge and Forge the ChaosLib Settings screen opens from the mod list. After the pack is rebuilt, F3+T reloads resources without restarting the game.

## Placeholders

Some lines contain `%s`, `%d` or `%1$s`. The game puts a value there: a name, a number, a coordinate. Keep every placeholder, as many as the English line has. Their order can change: if the language needs the second value first, the line uses `%2$s` and `%1$s` instead of two `%s`. `%%` is a plain percent sign. The editor marks lines whose placeholders do not match English, and the kit builds no pack until they are fixed.

See also: [Getting Started](Getting-Started.md), [Block Visuals](Block-Visuals.md), [Configuration](Configuration.md).
