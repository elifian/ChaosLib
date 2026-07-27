# Minecraft versions

`gradle.properties` selects the normal development version. Use `-Pver` for another matrix row:

```sh
./gradlew build
./gradlew -Pver=1.20.1 build
```

Each properties file declares its Java level, active loaders and all dependency coordinates.
`1.21.1` compiles Fabric + NeoForge; `1.20.1` compiles Fabric + Forge. Both versions come from the
same `src/main` trees. Java differences use `//#if`; resource differences use `.mcpreprocess`
templates beside the resulting resource path.
