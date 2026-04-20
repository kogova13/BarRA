# BarRa — описание проекта

Мобильное Android-приложение для работы с **барометром** и **барометрической высотой**: непрерывный опрос датчиков, сглаживание давления, расчёт высоты по калибровке (MSL / AGL), запись в локальную БД, графики и тренды, отдельный сценарий «верёвка» (rope), журнал и настройки.

---

## 1. Технологический стек

| Область | Технология |
|--------|------------|
| Язык | Kotlin 2.0.x |
| UI | Jetpack Compose, Material 3 |
| Навигация | Navigation Compose |
| Асинхронность | Kotlin Coroutines, Flow |
| Локальная БД | Room |
| Настройки / калибровка | DataStore Preferences |
| HTTP (внешние API) | Ktor Client (Android engine), kotlinx.serialization |
| Сборка | Gradle 8.x, AGP 8.7.x, Version Catalog (`gradle/libs.versions.toml`) |

Минимальный SDK: **26**, целевой и compile SDK: **35**. `namespace` приложения: `com.barra.app`, `applicationId`: `com.barra.app`.

---

## 2. Структура модулей Gradle

```
BarRa/
├── app/                 # Точка входа, навигация, тема, граф зависимостей (DI вручную)
├── core/
│   ├── model/           # Интерфейсы репозиториев, доменные типы, настройки
│   ├── math/            # Барометрические формулы, бакеты графика, тренды
│   ├── sensor/          # Android: барометр, акселерометр (движение / «шок»)
│   ├── database/        # Room: сырые и агрегированные данные
│   ├── datastore/       # DataStore: настройки, калибровка, профиль здания для rope
│   └── repository/      # Реализация фильтра давления и BarometerRepository
├── network/             # Ktor: Open-Meteo, MET.no, AviationWeather METAR
├── feature/
│   ├── home/            # Главный экран: baro/alt, график, калибровка MSL/AGL
│   ├── rope/            # Сессии «верёвки», история, профиль здания
│   ├── log/             # Просмотр / экспорт логов
│   └── settings/        # Настройки приложения
```

**Зависимости по слоям (упрощённо):**

- `app` → все `feature:*`, `core:*` по необходимости, **`network`** (только для создания удалённого источника давления).
- `feature:*` → в основном `core:model` (+ `core:math` у home).
- `core:repository` → `core:model`, `core:math`, `core:database`, `core:datastore`, `core:sensor`; **не** зависит от `network`.
- `network` → `core:model` (интерфейс `BarometricRemoteDataSource`).

Интерфейсы живут в **`core:model`**, реализации — в `core:*`, `network`, `feature:*`.

---

## 3. Жизненный цикл и граф приложения

### 3.1 `BarRaApplication`

- Создаёт **`AppGraphHolder`**, который по запросу поднимает **`BarRaAppGraph`**.
- Держит **`StateFlow`** `foregroundRecording` — признак активной фоновой записи через foreground service.

### 3.2 `AppGraphHolder`

- Счётчик ссылок **`acquire()` / `release()`**:
  - первый **`acquire()`** создаёт `BarRaAppGraph`;
  - последний **`release()`** вызывает **`graph.shutdown()`** и обнуляет граф.
- Используется из **`MainActivity`** (при старте UI) и **`RecordingForegroundService`** (пока идёт фоновая запись).

### 3.3 `BarRaAppGraph`

Собирает в одном месте:

| Компонент | Назначение |
|-----------|------------|
| `BarRaDatabase` | Room |
| `AndroidBarometerDataSource` | Сырой поток давления |
| `AndroidMotionDataSource` | Ускорение (шок / качество выборки) |
| `DataStoreSettingsRepository` | `AppSettings` |
| `DataStoreCalibrationStore` | `CalibrationState` + метаданные MSL/AGL |
| `DefaultPressureFilter` | Медиана + Butterworth(Alt) + ARMA(1,1) Δp + baro IIR + флаг шока |
| `createBarometricRemoteDataSource()` | Реализация `BarometricRemoteDataSource` (Ktor), **`AutoCloseable`** |
| `DefaultBarometerRepository` | Объединение потоков, высота, тренд, запись в буфер, калибровка, сеть |
| `RawDataWriteBuffer` | Асинхронная запись `RawDataEntity` в DAO |
| `MutableRopeSessionController` | Текущий `sessionId` для сэмплов |
| `DataStoreRopeBuildingRepository` | Профиль здания для rope |
| `RoomLogRepository`, `RoomRopeHistoryRepository`, `RoomChartAggregatesRepository` | Логи, история сессий, агрегаты для графика |

**`shutdown()`:** отмена выравнивания AGL → отмена `repositoryScope` → **`barometricRemote.close()`** (закрытие `HttpClient`).

---

## 4. Поток данных: от датчика до БД

### 4.1 Давление

1. **`BarometerDataSource`** отдаёт **`Flow<PressureReading>`** (timestamp, hPa).
2. **`MotionDataSource`** — **`Flow<MotionSample>`** (ускорение и т.д.).
3. **`DefaultPressureFilter`** (`RunningFilterPipeline` внутри): тики **по барометру**, последний снимок **IMU**; настройки — медиана, legacy **α** (UI), пороги шока/джерка.
4. На выходе — **`FilteredPressureSample`**: давление после медианы и **Butterworth** по ветке Alt, инновация **ARMA(1,1)** по **Δp** (`pressureDiffInnovationHpa`), **`shockContaminated`**, **`linearAccelZMps2`**.

### 4.2 Калибровка и высота

- **`CalibrationStore.calibration`** — `Flow<CalibrationState>`:
  - **`Uncalibrated`**
  - **`SeaLevel`** — опорное давление на уровне моря (QNH-подобно), метаданные источника, **`filterVersion`**
  - **`ObjectBase`** — «ноль» на текущей площадке (AGL), метод, качество GPS/DEM (строки для UI)
- **`altitudeMetersFromCalibration(calibration, stationPressureHpa)`** (`core:math`): барометрическая высота относительно выбранной опоры через **`relativeAltitudeMetersBarometric`** (ISA-подобная формула в `BarometricFormula.kt`).
- Вертикальная скорость оценивается по разнице высоты между тиками.

### 4.3 Rope-режим отображения высоты

Если включён **`ropeTrackingEnabled`**, для **`observeAltitudeForRopeDisplay()`** к высоте применяется **EMA** с **`ropeAltitudeDisplaySmoothingAlpha`** (отдельный shared-поток; главный экран и **`raw_data`** остаются на **`observeLiveAltitude()`**).

### 4.4 Запись в Room

`DefaultBarometerRepository` в **`init`** подписывается на объединение:

- отфильтрованное давление,
- высоту (с тем же тактом),
- **`activeSessionId`**.

Формируется **`RawDataEntity`** и асинхронно пишется через **`RawDataWriteBuffer`** в таблицу **`raw_data`**.

Поля сущности: время, сырое и отфильтрованное давление, высота, вертикальная скорость, флаг шока, **`sessionId`** (может быть `null`).

### 4.5 Тренд на главном экране

В репозитории ведётся скользящая история пар (время, давление) и для каждого допустимого окна из **`AnalysisWindowHours`** считается **`TrendSummary`** (`core:math`).

В режиме **Baro** минимальное окно тренда на UI — **не меньше 1 ч** (синоптический масштаб).

Пошаговое описание с путями к файлам и схемой: **[docs/BAROMETER_DATA_PIPELINE.md](docs/BAROMETER_DATA_PIPELINE.md)**.

---

## 5. Агрегаты и график (Home)

- **`ChartAggregatesRepository.refreshAggregates(analysisWindowHours, nowMillis)`** пересчитывает buckets в **`aggregated_data`**: SQL **`GROUP BY`** по ширине бакета из **`bucketMillisForAnalysisHours`** на интервале `[now - duration, now)`.
- **`observeBucketsFrom`** отдаёт **`Flow<List<ChartBucket>>`** для отрисовки wireframe-графика (давление или высота в зависимости от режима **Baro / Alt**).

---

## 6. Калибровка MSL и AGL

### 6.1 MSL (морской уровень / QNH-подобная опора)

- Диалог на **`feature:home`**: вкладки **вручную**, **Open-Meteo**, **METAR**.
- Показ: текущее значение, станция (последнее отфильтрованное давление), предложенное, Δ, источники, версия фильтра.
- **«Применить»** вызывает **`applyMslCalibration`**, что в **`CalibrationStore`** сохраняет MSL с **`bumpFilterVersion = true`** (инкремент **`filterVersion`** в **`SeaLevel`**).
- Быстрый путь **`setSeaLevelCalibration`** (без диалога) **не** увеличивает версию фильтра.

Предпросмотр без записи: **`fetchSuggestedMslOpenMeteo`**, **`fetchSuggestedMslMetar`** на **`BarometerRepository`** (реализация ходит в **`BarometricRemoteDataSource`**).

### 6.2 AGL (ноль объекта / площадки)

- Диалог: **«Установить ноль здесь»** — текущее отфильтрованное давление как **`ObjectBase`**, метод **`MANUAL_HERE`**.
- **DEM + MET.no**: запрос **MET Norway** (`air_pressure_at_sea_level`) + **высота DEM** через **Open-Meteo elevation**; целевой «ноль» выравнивается к высоте DEM через **`referencePressureForRelativeAltitudeMeters`** (обратная барометрическая формула в `core:math`).
- Подстройка нуля — фоновая корутина с шагом не быстрее **`maxHpaPerHour`** (по умолчанию **0.3 гПа/ч**), тик **10 с**.
- **«Сброс AGL»** отменяет выравнивание и сбрасывает калибровку **только** если активен **`ObjectBase`**.

Метаданные **`ObjectBase`**: время, **`AglMethodKind`**, краткие строки качества GPS/DEM для UI.

### 6.3 Персистентность

Реализация — **`DataStoreCalibrationStore`** (`core:datastore`): ключи для MSL/AGL, **`msl_filter_version`**, и т.д.

---

## 7. Сетевой слой (`:network`)

**`BarometricRemoteDataSource`** (в `core:model`) расширяет **`AutoCloseable`** с пустым **`close()`** по умолчанию.

**`KtorBarometricRemoteDataSource`**:

| Метод | Источник |
|--------|----------|
| `fetchOpenMeteoPressureMslHpa` | `api.open-meteo.com` — `current=pressure_msl` |
| `fetchMetarPressureMslHpa` | `aviationweather.gov` — JSON METAR; разбор altim / Qxxxx / Axxxx |
| `fetchMetNoPressureAndDemElevationM` | Open-Meteo **elevation** + MET.no **locationforecast/2.0/compact** |

Для **MET.no** в запросе задаётся заголовок **`User-Agent`** (требование сервиса). Таймауты Ktor настроены в **`buildClient()`**.

Фабрика **`createBarometricRemoteDataSource()`** скрывает конструктор Ktor от модуля **`app`**, чтобы не тянуть типы **`HttpClient`** на classpath приложения.

---

## 8. Пользовательский интерфейс (`app` + `feature`)

### 8.1 Навигация

**`MainActivity`** → **`BarRaApp`**: нижняя панель (**`BarRaBottomNav`**) + **`NavHost`** с маршрутами `home`, `rope`, `log`, `settings`. Верхняя панель **`BarRaTopBar`** с переключением темы.

**`enableEdgeToEdge()`**; в **`SideEffect`** выставляются **`isAppearanceLightStatusBars` / `isAppearanceLightNavigationBars`** в зависимости от тёмной/светлой темы, чтобы иконки статус-бара были читаемы.

### 8.2 Тема

**`BarRaTheme`**: системная / ручная тёмная, опционально **dynamic color** (Android 12+). Для статических схем заданы чуть усиленные **`onSurfaceVariant`** и контуры для читаемости на градиентном фоне.

**`BarRaRootBackground`**: при включённом «стекле» — вертикальный градиент и размытые пятна; иначе сплошной **`colorScheme.background`**.

### 8.3 Экраны feature-модулей

| Модуль | Содержание |
|--------|------------|
| **home** | Режимы Baro/Alt, дуга тренда, чип тренда, график, MSL/AGL диалоги (**`CalibrationDialogs`**), настройка окна анализа |
| **rope** | Старт/стоп сессии, привязка к foreground service, история сессий, параметры здания (DataStore), отображение высоты с опцией усиленного сглаживания |
| **log** | Просмотр записей из БД, экспорт CSV (через абстракции в `core:model`) |
| **settings** | Редактирование **`AppSettings`** через **`SettingsRepository`** |

---

## 9. Фоновая запись

**`RecordingForegroundService`** (тип **`dataSync`** на новых API):

- При старте: **`graphHolder.acquire()`**, foreground notification, **`foregroundRecording = true`**.
- При остановке: снятие foreground, **`release()`**, флаг записи сбрасывается.

Таким образом пайплайн датчиков и запись в БД продолжаются при свёрнутом приложении, пока сервис активен.

---

## 10. Разрешения и особенности манифеста

В **`AndroidManifest.xml`** приложения (актуальный набор смотреть в репозитории), типично:

- **`INTERNET`** — сетевые калибровки;
- **`ACCESS_COARSE_LOCATION`** — координаты для Open-Meteo / MET.no / DEM (по запросу в UI);
- **`FOREGROUND_SERVICE`**, **`POST_NOTIFICATIONS`** — сервис записи;
- опционально **`FOREGROUND_SERVICE_DATA_SYNC`**;
- `uses-feature` для барометра и акселерометра как **необязательных**.

---

## 11. Ключевые доменные типы (`core:model`)

Неполный перечень:

- **`AppSettings`**, **`ThemeMode`**, **`PollingMode`**, единицы **`PressureUnit`**, **`AltitudeUnit`**
- **`FilteredPressureSample`**, **`AltitudeSample`**, **`TrendSummary`**, **`ChartBucket`**
- **`CalibrationState`**, **`MslSourceKind`**, **`AglMethodKind`**
- Интерфейсы: **`BarometerRepository`**, **`SettingsRepository`**, **`CalibrationStore`**, **`ChartAggregatesRepository`**, **`LogRepository`**, **`RopeHistoryRepository`**, **`RopeBuildingRepository`**, **`RopeSessionController`**, **`PressureFilter`**, **`BarometricRemoteDataSource`**

Репозитории спроектированы так, чтобы UI и тесты могли подставлять фейки без Android.

---

## 12. Дополнительная документация

| Документ | Содержание |
|----------|------------|
| **[docs/BAROMETER_DATA_PIPELINE.md](docs/BAROMETER_DATA_PIPELINE.md)** | Работа с барометром: от `SensorManager` и фильтра до UI и записи в **`raw_data`** (Room); таблица файлов и схема потока |
| **[docs/AUDIT_TRI_BRANCH_FILTERS.md](docs/AUDIT_TRI_BRANCH_FILTERS.md)** | Аудит baseline и дорожная карта: разводка сигналов Baro (погода) vs Alt (лестница, ~1 м) vs Rope (= Alt временно); DataStore, репозиторий, настройки |

---

## 13. Сборка

Из корня проекта:

```bash
./gradlew :app:assembleDebug
./gradlew :app:compileDebugKotlin
```

Каталог версий: **`gradle/libs.versions.toml`**.

---

## 14. Идеи для развития (не в коде как требования)

- Юнит-тесты для `core:math` и парсера METAR.
- Офлайн-режим с явным отключением сетевых кнопок.
- Расширение логирования и экспорта (форматы, фильтры по сессии).
- Локализация строк (сейчас часть UI на русском в `feature:home`).

---

*Документ отражает состояние кодовой базы по модульной структуре и основным потокам данных; при изменении архитектуры его стоит обновлять.*
