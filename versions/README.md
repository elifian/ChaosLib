# Minecraft versions

`./gradlew build` builds every version and loader declared by `versions/*.properties` in one Gradle invocation. Source folders remain `common/`, `fabric/`, `neoforge/`, and `forge/`.

| Minecraft | Gradle nodes | Java |
| --- | --- | --- |
| 1.20.1 | `:1.20.1:common`, `:1.20.1:fabric`, `:1.20.1:forge` | 17 |
| 1.21.1 | `:1.21.1:common`, `:1.21.1:fabric`, `:1.21.1:neoforge` | 21 |

```sh
./gradlew build
./gradlew :1.20.1:forge:build
./gradlew :1.21.1:neoforge:runClient
./gradlew chaosVerify
./gradlew chaosRunConfigs
```

Loader artifacts are separate jars under `build/libs/<loader>/`; there is no universal jar. Maven publication coordinates are `dev.elifian.chaoslib:chaoslib-<loader>-<minecraft>:<mod_version>`.

`active_version` in the root `gradle.properties` selects which Java form is checked into the source folders. Active-version nodes compile those files directly. Other nodes preprocess copies into their own `build/preprocessed/` directories, without modifying checked-in sources. To **edit** another version with native IntelliJ code insight, use the Chaos Preprocess plugin to switch versions, or run:

```sh
./gradlew chaosSwitch -Pto=1.20.1
```

The switch verifies that the current source form is reproducible, rewrites the Java branches, updates `active_version`, and requires a Gradle reload in IntelliJ. Running a build never switches versions. `chaosVerify` checks every declared node and detects source forms that cannot round-trip.

Java conditions support `MC`, `MC_NAME`, `LOADER`, `//#file-if`, and `//#swap`. Version properties can declare `pp.NAME` and `swap.name`, with `pp.<loader>.NAME` and `swap.<loader>.name` overrides. `versions/replacements.properties` provides reversible token replacements.

For assets and metadata, prefer native JSON/GLSL under `<module>/src/main/resources/`. Put a complete version override at `<module>/src/main/resources-variants/<minecraft>/common/<resource-path>` or `<module>/src/main/resources-variants/<minecraft>/<loader>/<resource-path>`. The ordinary resource is the fallback; the selected variant replaces it at the same path inside the jar. Variants can also add a resource only for a specific version/loader. Precedence is shared fallback, shared version override, then loader fallback and loader version override. For example, `common/src/main/resources-variants/1.20.1/common/assets/chaoslib/shaders/core/example_iris_effect.vsh` replaces the default shader for both 1.20.1 loaders. `fabric/src/main/resources-variants/1.20.1/fabric/fabric.mod.json` replaces only Fabric metadata for 1.20.1.

ChaosLib's own resources now use native file extensions exclusively; the project has no `*.mcpreprocess` templates. The Gradle plugin retains template support for other mods that need it. Gradle stages resource overlays in each node's `build/preprocessed/` directory without changing the originals.
