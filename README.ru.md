<div align="center">
<img src="docs/page/images/logo_ru.png" alt="ChaosLib"/>

<img src="https://img.shields.io/badge/Minecraft-1.20.1%20%7C%201.21.1%20%7C%2026.3-C22F33?style=for-the-badge" alt="Minecraft 1.20.1, 1.21.1, 26.3"/> <img src="https://img.shields.io/badge/Loaders-NeoForge%20%7C%20Forge%20%7C%20Fabric-8E1D21?style=for-the-badge" alt="NeoForge, Forge и Fabric"/>

<a href="common"><img src="https://img.shields.io/badge/Java-73%2C1%20%D1%82%D1%8B%D1%81.%20%D1%81%D1%82%D1%80%D0%BE%D0%BA-5A1416?style=for-the-badge" alt="73,1 тыс. строк на Java"/></a> <a href="common/src/main/resources/assets/chaoslib/shaders"><img src="https://img.shields.io/badge/%D0%A8%D0%B5%D0%B9%D0%B4%D0%B5%D1%80%D1%8B-4%2C6%20%D1%82%D1%8B%D1%81.%20%D1%81%D1%82%D1%80%D0%BE%D0%BA-8E1D21?style=for-the-badge" alt="4,6 тыс. строк шейдерного кода"/></a> <a href="https://github.com/elifian/ChaosLib/wiki/Home-ru"><img src="https://img.shields.io/badge/%D0%92%D0%B8%D0%BA%D0%B8-38343D?style=for-the-badge" alt="Вики"/></a>

<a href="README.md"><img src="https://img.shields.io/badge/English-38343D?style=for-the-badge" alt="English"/></a> <img src="https://img.shields.io/badge/%D0%A0%D1%83%D1%81%D1%81%D0%BA%D0%B8%D0%B9-C22F33?style=for-the-badge" alt="Русский"/>

<h2>Библиотека анимации для модов, которая умеет больше GeckoLib: держит толпы анимированных мобов, бережёт сервер и даёт мобам несколько хитбоксов.</h2>

<h3>ChaosLib читает модели и анимации GeckoLib и добавляет к ним плавные переходы, процедурную анимацию и мобов из нескольких частей. Одинаковые модели анимируются один раз на всех, сервер считает хитбоксы без моделей и рендера, а у каждой части тела может быть свой урон.</h3>

<img src="docs/page/images/animation_ru.png" alt="Анимация"/>

<h3><b>Совместимость с GeckoLib</b>: читаются модели <code>.geo.json</code> и анимации в форматах GeckoLib и Bedrock.</br><b>Плавные переходы</b>: анимации смешиваются и перетекают одна в другую, поверх них накладывается процедурная анимация, а значения можно задавать выражениями Molang.</br><b>Что угодно</b>: анимировать можно своих, ванильных и чужих мобов и block entity, без наследования от особых классов.</br><b>Анимации с сервера</b> видят все игроки поблизости.</h3>

<img src="docs/page/images/performance_ru.png" alt="Производительность"/>

<h3><b>Толпы</b>: одинаковые модели анимируются один раз и рисуются вместе, поэтому стадо или армия мобов стоит намного меньше, чем столько же отдельных моделей.</br><b>Лишнее не рисуется</b>: модели за стенами пропускаются, а у дальних сначала пропадают мелкие детали.</br><b>Без рывков</b>: обновления мобов на клиенте распределяются по кадрам, и толпа не нагружает один кадр.</h3>

<img src="docs/page/images/server_ru.png" alt="Сервер"/>

<h3><b>Хитбоксы без рендера</b>: сервер собирает хитбоксы частей раз в тик и обходится без моделей и рендера.</br><b>Урон по частям</b>: удары, выстрелы и взаимодействие с каждой частью тела обрабатывает сервер.</br><b>Процедурная ходьба</b> считается на сервере вместе с телом и ногами, поэтому все игроки видят одни и те же шаги.</h3>

<img src="docs/page/images/hitboxes_ru.png" alt="Хитбоксы"/>

<h3><b>Несколько хитбоксов</b>: моба можно собрать из частей, как дракона Края, а части привязать к костям модели, чтобы они двигались вместе с анимацией.</br><b>Свой урон у каждой части</b>: в голову можно бить сильнее, чем в хвост, а часть может отвечать только за столкновения, только за прицел или только за урон.</br><b>Не только свои мобы</b>: такие хитбоксы можно дать любому блоку, block entity или мобу, ванильным тоже.</br><b>Процедурная ходьба</b>: ноги сами встают на блоки, мобы забираются на ступени, стены и потолки.</h3>

<img src="docs/page/images/blocks_ru.png" alt="Блоки на GPU"/>

<img src="docs/page/images/performance_chart_ru.png" alt="Block entity в ванили и в ChaosLib, FPS и время кадра на RTX 4060"/>

<h3>Отдельно ChaosLib ускоряет ванильные сундуки, шалкеры, колокола, головы, кровати и таблички, так что комнаты с множеством сундуков меньше нагружают процессор. Выброшенные предметы тоже рисуются дешевле.</br>Модели и текстуры из ресурспаков для Entity Model Features и Entity Texture Features остаются на месте.</br>Любой тип блоков можно выключить в настройках.</h3>

<img src="docs/page/images/shader_packs_ru.png" alt="Шейдерпаки"/>

<h3>Шейдерпаки с ChaosLib работают только через Avel: в нём модели ChaosLib получают те же тени и освещение, что и ванильные. Iris и Oculus не поддерживаются, и с их шейдерами block entity возвращаются к ванильной отрисовке.</h3>

<img src="docs/page/images/translations_ru.png" alt="Переводы"/>

<img src="docs/page/images/translations_chart_ru.png" alt="Перевод интерфейса по языкам"/>

<h3>Интерфейс есть на английском и русском. Как добавить свой язык, написано на странице «Перевод» в <a href="https://github.com/elifian/ChaosLib/wiki/Translating-ru">вики</a>.</h3>

<img src="docs/page/images/documentation_ru.png" alt="Документация"/>

<h3>В <a href="https://github.com/elifian/ChaosLib/wiki/Home-ru">вики</a> собраны руководства по API для авторов модов: анимации, хитбоксы, процедурная ходьба, данные блоков и свои блоки с шейдерными эффектами и цветным светом. Там же настройки и совместимость.</h3>

<img src="docs/page/images/license_ru.png" alt="Лицензия"/>
<a href="LICENSE"><img src="https://img.shields.io/badge/License-CC%20BY--NC--SA%204.0-8E1D21?style=for-the-badge" alt="CC BY-NC-SA 4.0"/></a>

<h3>Все версии проекта, включая прошлые коммиты, начиная с 25 марта 2025 года принадлежат Elifian (c) и распространяются по лицензии CC BY-NC-SA 4.0 с дополнительными условиями из <a href="LICENSE">LICENSE</a>. Некоммерческое использование, изменение и распространение разрешены с указанием автора и под той же лицензией. Коммерческое использование требует явного письменного разрешения.</h3>
</div>
