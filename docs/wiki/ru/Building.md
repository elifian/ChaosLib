# Сборка

Как собрать ChaosLib из исходников: узлы версий, команды Gradle, смена активной версии, условия препроцессора и варианты ресурсов.

## Узлы версий

`./gradlew build` за один запуск Gradle собирает все версии Minecraft и все загрузчики, объявленные в `versions/*.properties`. Папки исходников остаются прежними: `common/`, `fabric/`, `neoforge/` и `forge/`.

| Minecraft | Узлы Gradle | Java |
|---|---|---|
| 1.20.1 | `:1.20.1:common`, `:1.20.1:fabric`, `:1.20.1:forge` | 17 |
| 1.21.1 | `:1.21.1:common`, `:1.21.1:fabric`, `:1.21.1:neoforge` | 21 |
| 26.3 | `:26.3:common`, `:26.3:neoforge` | 25 |

## Команды

```sh
./gradlew build
./gradlew :1.20.1:forge:build
./gradlew :1.21.1:neoforge:runClient
./gradlew nexaVerify
./gradlew nexaRunConfigs
```

- `build` собирает все узлы; `:<minecraft>:<loader>:build` собирает один из них, `:<minecraft>:<loader>:runClient` запускает клиент.
- `nexaVerify` проверяет раскладку веток, форму активной версии и отрисовку для каждого узла.
- `nexaRunConfigs` записывает конфигурации запуска IntelliJ для всех задач запуска загрузчиков.
- `nexaCompile` компилирует все узлы, классы и ресурсы без jar, а затем запускает `nexaVerify`.
- `nexaTidy` исправляет раскладку условных импортов и секций версий.
- `nexaApiDiff` падает, если библиотека убрала API, которое было в jar из `api-baseline/`.
- `publishToMavenLocal` публикует jar каждого узла загрузчика вместе с исходниками в локальный репозиторий Maven.

## Артефакты

У каждого загрузчика свой jar в `build/libs/<loader>/`; универсального jar нет. Координаты Maven: `dev.elifian.chaoslib:chaoslib-<loader>-<minecraft>:<mod_version>`.

## Активная версия

`active_version` в корневом `gradle.properties` выбирает, в форме какой версии Java-код лежит в папках исходников. Узлы активной версии компилируют эти файлы напрямую. Остальные узлы препроцессируют копии в свои папки `build/preprocessed/` и не трогают исходники в репозитории.

Чтобы править другую версию с полной подсказкой кода IntelliJ, её можно переключить плагином Nexa или командой:

```sh
./gradlew nexaSwitch -Pto=1.20.1
```

Сначала переключение проверяет, что текущую форму исходников можно воспроизвести, затем переписывает ветки Java и обновляет `active_version`; после этого в IntelliJ нужно перезагрузить Gradle. Сборка никогда не переключает версии. `nexaVerify` проверяет все объявленные узлы и находит формы исходников, которые не проходят путь туда и обратно.

## Условия препроцессора

Условия в Java поддерживают `MC`, `MC_NAME`, `LOADER`, `//#file-if` и `//#swap`. В свойствах версии можно объявить `pp.NAME` и `swap.name`, а `pp.<loader>.NAME` и `swap.<loader>.name` переопределяют их для загрузчика. `versions/replacements.properties` содержит обратимые замены токенов.

## Варианты ресурсов

Ассеты и метаданные лучше держать обычными JSON и GLSL в `<module>/src/main/resources/`. Полная замена для одной версии кладётся в `<module>/src/main/resources-variants/<minecraft>/common/<resource-path>` или в `<module>/src/main/resources-variants/<minecraft>/<loader>/<resource-path>`.

- Обычный ресурс служит запасным; выбранный вариант заменяет его по тому же пути внутри jar.
- Вариант может и добавить ресурс, который есть только у одной версии или одного загрузчика.
- Порядок старшинства: общий запасной ресурс, общая замена для версии, затем запасной ресурс загрузчика и замена загрузчика для версии.
- `common/src/main/resources-variants/1.20.1/common/assets/chaoslib/shaders/core/geo_dynamic.vsh` заменяет шейдер по умолчанию для обоих загрузчиков 1.20.1.
- `fabric/src/main/resources-variants/1.20.1/fabric/fabric.mod.json` заменяет только метаданные Fabric для 1.20.1.

Собственные ресурсы ChaosLib используют обычные расширения файлов; шаблонов `*.mcpreprocess` в проекте нет. Плагин Gradle по-прежнему поддерживает шаблоны для других модов. Gradle собирает наложения ресурсов в папке `build/preprocessed/` каждого узла, не меняя оригиналы.

См. также: [Главная](Home.md), [Начало работы](Getting-Started.md).
