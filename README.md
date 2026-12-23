# StaTech Industry 2: Exodus

Кастомная сборка **StaTech Industry 2: Exodus** для **Minecraft `1.21.1` / NeoForge `21.1.264`** с полным переводом квестов на русский язык, ребалансом логистики, оружия и боевой прогрессией.

Репозиторий разделён на две готовые папки:
- [`server/`](server/) — серверная сборка (без клиентских модов, шейдеров и ресурспаков).
- [`client/`](client/) — клиентская сборка для игроков.

---

## Установка для игроков (`client/`)

**Самый простой способ (в 1 клик):**
1. Создайте инстанс в Prism Launcher (или другом лаунчере) на **Minecraft `1.21.1`** + **NeoForge `21.1.264`** (Java 21).
2. Скачайте готовый архив **[`Exodus-client.zip` (~1.06 ГБ)](https://github.com/Arresok/Exodus/releases/latest/download/Exodus-client.zip)** из **[Releases (latest)](https://github.com/Arresok/Exodus/releases/latest)**.
   - Внутри уже **всё** готово, включая `music-and-melody-21.1-r4.3-neoforge-cf.jar`, звуковую связку, `3D Skin Layers`, `Carry On` (с блэклистом) и `Create: Copycats+`.
3. Распакуйте содержимое архива прямо в папку `minecraft/` инстанса (`mods/`, `config/`, `kubejs/`, `defaultconfigs/`, `tacz/`, `shaderpacks/`, `resourcepacks/`).
4. Рекомендуемое выделение ОЗУ: **6–8 ГБ**.

*(Альтернатива через Git без скачивания `server/`: `git clone --depth 1 --filter=blob:none --sparse https://github.com/Arresok/Exodus.git && cd Exodus && git sparse-checkout set client`, затем отдельно докинуть `music-and-melody-21.1-r4.3-neoforge-cf.jar` из Releases в `minecraft/mods/`.)*

### Автообновление в Prism Launcher через `packwiz` (РЕКОМЕНДУЕТСЯ — качает ТОЛЬКО изменённые файлы!)

После настройки при каждом нажатии **«Играть»** скачиваются **только новые/изменённые моды и конфиги** (по паре КБ/МБ, без перекачки гигабайтных архивов!). Личные настройки (`options.txt`, `servers.dat`, карта, миры, скриншоты) **не трогаются**.

1. Скачайте один маленький файл **[`packwiz-installer-bootstrap.jar`](https://raw.githubusercontent.com/Arresok/Exodus/main/updater/packwiz-installer-bootstrap.jar)** (~96 КБ) из папки [`updater/`](updater/) и положите его прямо в папку **`minecraft/`** вашей сборки в Prism Launcher.
2. В Prism Launcher: **ПКМ по сборке → Редактировать → Настройки → вкладка команд**.
3. Поставьте галочку **«Переопределение Глобальные Настройки»** и во **второе поле — «Предстартовая команда»** вставьте:
   ```text
   "$INST_JAVA" -jar packwiz-installer-bootstrap.jar https://raw.githubusercontent.com/Arresok/Exodus/main/client/pack.toml
   ```
4. Готово! Нажимайте **«Играть»** — `packwiz` сам сверит хэши и подтянет только отличия (уже скачанные моды перекачиваться не будут).

*(Старый вариант через `update.bat` + полный `Exodus-client.zip` тоже оставлен в [`updater/`](updater/) на случай, если нужен именно архив.)*

---

## Установка сервера (`server/`)

1. Установите **NeoForge `21.1.264`** (server installer) для **Minecraft `1.21.1`** с **Java 21** в папку сервера.
2. Скопируйте содержимое папки `server/` в корень сервера:
   - `mods/` (очищено от строго клиентских модов: Sodium, Iris, FancyMenu, Stellar View, музыка, UI и т.д.)
   - `config/`
   - `kubejs/`
   - `defaultconfigs/`
   - `tacz/`
   - `start.bat` (Windows) / `start.sh` (Linux)
3. Создайте `eula.txt` с текстом `eula=true`.
4. Запустите сервер через `start.bat` или `start.sh` (рекомендуется **6–10 ГБ ОЗУ**).

---

## Основные изменения сборки

- **Русский перевод квестов:** `config/ftbquests/quests/lang/ru_ru.snbt` (полный перевод квестов StaTech Industry 2: Exodus).
- **Боевая и оружейная прогрессия:**
  - Добавлены моды: `Born in Chaos`, `Enhanced Celestials` (**закреплён на `6.0.2.5`** для совместимости со `Stellar View 0.5.3`), `L_Ender's Cataclysm`, `Mowzie's Mobs`, `Tobacconist Mod`, `TACZ Turrets` (**закреплён на `4.2.0`** под `TaCZ 1.1.8-hotfix-r7`), `Undead Nights 3.0.0` (замена `The Hordes` — стабильные серверные орды без пауз при выходе), `Enhanced AI 4.3.7.0` (+ `InsaneLib 2.5.3.1`, закреплены под NeoForge `21.1.264`, машины защищены через `enhancedai.js`, захват/езда выключены), `MineTraps 3.0.2` (колючая проволока, мины, капканы, шипы), `Zombie Awareness 1.13.2` (зомби слышат шум, выстрелы и чуют кровь; призрачные звуки выключены).
  - Ребаланс **TaCZ** (`kubejs/server_scripts/mods/tacz.js`): верстаки, стартовые пистолеты и базовые прицелы доступны с ранних этапов; `PTFE` убран из 35 ранних/средних пушек (оставлен только для эндгейма).
  - Новая ветка квестов **«Охота»** (`hunt.snbt`) — 20 квестов без галочек: линейный арсенал TaCZ слева и 3 колонки боссов/опасностей справа.
- **Атмосфера и звук (только `client/`):**
  - Добавлена связка `AmbientSounds 6.4.1` (+ `CreativeCore 2.13.59`), `Sound Physics Remastered 1.5.5` и `Presence Footsteps 1.12.0-beta.1` (NeoForge).
  - Добавлен `3D Skin Layers 1.12.0`, `ItemPhysic Lite 1.6.13`, `BadOptimizations 3.0.1`, `Particle Core 0.3.3`.
- **Стройка и удобства (`server/` + `client/`):**
  - Добавлены `Carry On 2.2.7` (с защитным блэклистом через KubeJS-теги в `kubejs/server_scripts/mods/carryon.js`: машины MI, AE2, TaCZ, рюкзаки, хранилища, боссы), `Create: Copycats+ 3.0.11` (совместим с Create `6.0.10`), `Macaw's Bridges 3.1.2`, `Macaw's Fences and Walls 1.2.1`, `Macaw's Doors 1.1.5`, `Apothic Enchanting 1.6.4` + `Apothic Spawners 1.4.0` (+ `Apothic Attributes 2.11.0`, без RPG-аффиксов/самоцветов полного Apotheosis), `Visual Workbench 21.1.2`.
  - Фикс дропа конины (`kubejs/data/nomansland/loot_table/entities/horse_addition.json`): стабильно `1–3` `raw_horse` вместо `0–2` (работает на лошадях, ослах и мулах).
- **Логистика и добыча руд:**
  - Добавлены `Create: Ore Excavation` и `Create Railways Navigator`, `Steam 'n' Rails Neoforge 0.3.0-beta.2`, `Create Train Parts 0.7.1`.
  - Отключены жилы `AdLods` и возвращена стандартная генерация руд; руды `Modern Industrialization` усилены (~2× по количеству и +3 к размеру).
  - Добавлена 21 бесконечная жила `Create: Ore Excavation` (`kubejs/data/statech/recipe/coe/`).
  - Удалены рецепты `stack_upgrade*` для `Sophisticated Backpacks` (`stack_upgrades|0`) и отключены рецепты `Bank Storage` / `Tank Storage` (квесты помечены `optional: true`).
  - `Ender Storage` перенесён в эндгейм (`128 EU/t`, `digital_circuit`, `titanium_ingot`, `desh_ingot`).
  - Замедлены ранние буры карьера MI (`bronze`/`copper`/`zinc`).
  - Новая ветка квестов **«Логистика»** (`logistics.snbt`) — 8 квестов с цепочкой от `vein_finder` до расписаний поездов.

---

## Важные примечания для будущих обновлений

- **Не обновляйте `Enhanced Celestials` выше `6.0.2.5`** при установленном `Stellar View 0.5.3` (метод `ECWorldRenderer.getMoonSize(float)` удалён в `6.0.2.6`, что вызывает краш клиента).
- **FTB Quests (1.21.1):** при добавлении новых квестов все 16-символьные hex ID должны начинаться с `0`–`7` (signed 64-bit positive long), иначе игра перегенерирует их при загрузке.
- Все будущие правки конфигов, скриптов и модов применяются одновременно в `server/` и `client/`.
