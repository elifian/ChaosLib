# Building

How to build ChaosLib from source: version nodes, Gradle commands, switching the active version, preprocessor conditions and resource variants.

## Version nodes

`./gradlew build` builds every Minecraft version and loader declared in `versions/*.properties` in one Gradle run. The source folders stay `common/`, `fabric/`, `neoforge/` and `forge/`.

| Minecraft | Gradle nodes | Java |
|---|---|---|
| 1.20.1 | `:1.20.1:common`, `:1.20.1:fabric`, `:1.20.1:forge` | 17 |
| 1.21.1 | `:1.21.1:common`, `:1.21.1:fabric`, `:1.21.1:neoforge` | 21 |
| 26.3 | `:26.3:common`, `:26.3:fabric`, `:26.3:neoforge` | 25 |

Gradle itself runs on Java 25. Without one installed it downloads its own, as it does for the Java of each node.

## Commands

```sh
./gradlew build
./gradlew :1.20.1:forge:build
./gradlew :1.21.1:neoforge:runClient
./gradlew nexaVerify
./gradlew nexaRunConfigs
```

- `build` builds every node; `:<minecraft>:<loader>:build` builds one, and `:<minecraft>:<loader>:runClient` starts a client.
- `nexaVerify` checks the branch layout, the active version's form and rendering for every node.
- `nexaRunConfigs` writes IntelliJ run configurations for every loader run task.
- `nexaCompile` compiles every node, classes and resources without jars, and then runs `nexaVerify`.
- `nexaTidy` fixes the layout of conditional imports and version sections.
- `nexaApiDiff` fails when the library drops API that the jars in `api-baseline/` had.
- `publishToMavenLocal` publishes the jar of every loader node, with its sources, to the local Maven repository.

## Artifacts

Each loader gets its own jar under `build/libs/<loader>/`; there is no universal jar. The Maven coordinates are `dev.elifian.chaoslib:chaoslib-<loader>-<minecraft>:<mod_version>`.

## Active version

`active_version` in the root `gradle.properties` picks which version's Java form is checked into the source folders. Nodes of the active version compile those files directly. Other nodes preprocess copies into their own `build/preprocessed/` folders and leave the checked-in sources alone.

To edit another version with full IntelliJ code insight, switch versions with the Nexa plugin or run:

```sh
./gradlew nexaSwitch -Pto=1.20.1
```

The switch first checks that the current source form can be reproduced, then rewrites the Java branches and updates `active_version`; IntelliJ needs a Gradle reload afterwards. A build never switches versions. `nexaVerify` checks every declared node and finds source forms that cannot make the round trip.

## Preprocessor conditions

Java conditions support `MC`, `MC_NAME`, `LOADER`, `//#file-if` and `//#swap`. Version properties can declare `pp.NAME` and `swap.name`, with `pp.<loader>.NAME` and `swap.<loader>.name` as loader overrides. `versions/replacements.properties` holds reversible token replacements.

## Resource variants

Assets and metadata are best kept as plain JSON and GLSL under `<module>/src/main/resources/`. A complete override for one version goes to `<module>/src/main/resources-variants/<minecraft>/common/<resource-path>` or `<module>/src/main/resources-variants/<minecraft>/<loader>/<resource-path>`.

- The ordinary resource is the fallback; the selected variant replaces it at the same path inside the jar.
- A variant can also add a resource that exists only for one version or loader.
- Precedence: shared fallback, shared version override, then loader fallback and loader version override.
- `common/src/main/resources-variants/1.20.1/common/assets/chaoslib/shaders/core/geo_dynamic.vsh` replaces the default shader for both 1.20.1 loaders.
- `fabric/src/main/resources-variants/1.20.1/fabric/fabric.mod.json` replaces only the Fabric metadata for 1.20.1.

ChaosLib's own resources use plain file extensions; the project has no `*.mcpreprocess` templates. The Gradle plugin keeps template support for other mods that need it. Gradle stages resource overlays in each node's `build/preprocessed/` folder without changing the originals.

See also: [Home](Home.md), [Getting Started](Getting-Started.md).
