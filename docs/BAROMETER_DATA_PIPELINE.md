# Поток данных барометра: от сенсора до экрана и записи в БД

Документ описывает реализацию работы с барометром в BarRa и полный путь значения от `SensorManager` до отображения в UI и сохранения в таблицу `raw_data` (Room).

---

## 1. Слой сенсора (`core:sensor`)

### Класс `AndroidBarometerDataSource`

- Используется **`SensorManager`** и датчик **`Sensor.TYPE_PRESSURE`**.
- В **`onSensorChanged`** из **`event.values[0]`** берётся давление в **гПа** (формат Android для барометра).
- Каждое событие превращается в доменную модель **`PressureReading`**: время **`System.currentTimeMillis()`** и **`pressureHpa`**.

Поток реализован через **`callbackFlow`**: при отмене коллекции вызывается **`unregisterListener`**, чтобы не держать сенсор зря.

### Частота опроса

Режим задаётся **`Flow<PollingMode>`** из настроек. При смене режима поток пересоздаётся (**`flatMapLatest`**).

Маппинг в микросекунды (`SensorDelayMapper.kt`):

**Барометр** — `PollingMode.toSensorSamplingConfig()` (период + `maxReportLatencyUs` для batching), например **ROPE ~10 Гц** с `maxReportLatencyUs = 200_000`.

**IMU** (отдельно) — `toMotionSamplingConfig()`: в PRECISION/ROPE типично **~50 Гц** (`samplingPeriodUs = 20_000`) с FIFO batching, чтобы jerk/shock считались с хорошим разрешением без пробуждения CPU на каждый сэмпл.

Если барометра нет (`getDefaultSensor` вернул `null`), события не эмитятся.

---

## 2. Фильтрация (`core:repository`)

### Точка входа

**`DefaultBarometerRepository`** подключает **`DefaultPressureFilter.filteredPressure`** к:

- **`barometerDataSource.pressureReadings`**;
- **`motionDataSource.motionSamples`** (предпочтительно **linear acceleration**, иначе сырой акселерометр);
- потокам настроек: порог шока, размер окна медианы, legacy **α** для Alt (**`SettingsRepository.settings`** — α сохранён для UI; ветка Alt использует Butterworth).

**`DefaultPressureFilter`** эмитит **ровно один** отфильтрованный сэмпл **на каждый тик барометра**, подставляя **последний** доступный снимок motion (ускоренный IMU не дублирует давление в медиане).

### `RunningFilterPipeline`

На каждый баро-тик:

1. **Шок / джерк** — **`ShockContaminationTracker`** и **`JerkContaminationTracker`** (linear: норма + jerk по Z между тиками); флаг **`shockContaminated`**.
2. **Медиана** — **`MedianFilter.push(pressureHpa)`** (окно из настроек, по умолчанию до **11**).
3. **Alt-давление** — **Butterworth 2-го порядка** (`ButterworthBiquadLowpass2`) с адаптивной частотой среза от оценки частоты дискретизации барометра.
4. **ARMA(1,1) на Δp** — `Arma11PressureInnovation`: инновация **ε** на первых разностях отфильтрованного Alt-давления (отбеливание остаточной автокорреляции); поле **`pressureDiffInnovationHpa`**. Абсолютное **`pressureHpa`** не заменяется инновацией.
5. **Baro/погода** — **`BaroWeatherInputLimiter`** + медленный **`IirLowPass`**.

Выход: **`FilteredPressureSample`** (timestamp, `pressureHpa`, `shockContaminated`, `baroWeatherPressureHpa`, `jerkMps3`, **`linearAccelZMps2`**, **`pressureDiffInnovationHpa`**).

### Публикация в репозитории

- Поток после фильтра проходит через **`shareIn`** с **`replay = 1`** (общий «живой» поток для всех подписчиков).
- В **`AtomicReference`** сохраняется последнее отфильтрованное давление (калибровки MSL/AGL).
- В синхронизированный список добавляются пары (время, давление) для расчёта **тренда** по окнам **`AnalysisWindowHours`**.

---

## 3. Высота (`core:math` + калибровка)

- Поток **`CalibrationStore.calibration`** (**`Flow<CalibrationState>`**) комбинируется с отфильтрованным давлением.
- Функция **`altitudeMetersFromCalibration(calibration, stationPressureHpa)`** считает барометрическую высоту относительно опоры (**`SeaLevel`** или **`ObjectBase`**) через **`relativeAltitudeMetersBarometric`** (ISA-подобная формула).
- **Вертикальная скорость** — из разницы высоты и интервала времени между последовательными сэмплами.

Результат: **`AltitudeSample`**, также публикуется через **`shareIn`**.

### Режим Rope

Если включён **`ropeTrackingEnabled`**, для **`observeAltitudeForRopeDisplay()`** к высоте применяется EMA с коэффициентом **`ropeAltitudeDisplaySmoothingAlpha`** (настраивается в Настройки → Фильтры → Дополнительно); вертикальная скорость в этом потоке считается по сглаженной высоте. Главный экран по-прежнему использует **`observeLiveAltitude()`**; запись в **`raw_data`** идёт с «живой» высотой общего пайплайна.

---

## 4. Путь до UI (пример: `HomeScreen`)

Экран подписывается на **`BarometerRepository`**:

| Метод репозитория | Назначение на UI |
|-------------------|------------------|
| **`observeLivePressure()`** | Крупное давление, дуга тренда (после локального EMA на UI при отсутствии шока) |
| **`observeLiveAltitude()`** | Режим Alt, подписи по высоте |
| **`observeCalibration()`** | MSL/AGL, калибровочные диалоги |
| **`observeTrend(windowHours)`** | Чип тренда за выбранный интервал |

Типичная цепочка до числа на экране:

```text
Sensor.TYPE_PRESSURE
  → PressureReading
  → RunningFilterPipeline
  → FilteredPressureSample
  → (опционально: UI EMA на Home)
  → отрисовка Compose
```

Для высоты между **`FilteredPressureSample`** и UI вставлена калибровка:

```text
FilteredPressureSample + CalibrationState
  → altitudeMetersFromCalibration
  → AltitudeSample
  → отрисовка Compose
```

---

## 5. Запись в «лог» (Room, `raw_data`)

### Когда пишется

В **`init`** блоке **`DefaultBarometerRepository`** запускается **`combine`**:

- отфильтрованное давление (**`filteredShared`**);
- высота (**`altitudeShared`**);
- **`ropeSessionController.activeSessionId`**.

Запись в буфер выполняется **только если** **`fp.timestampMillis == alt.timestampMillis`**, чтобы строка БД соответствовала одному такту пайплайна.

### Сущность `RawDataEntity`

Поля (смысл):

- **`timestampMillis`** — время сэмпла;
- **`pressureHpa`** / **`filteredPressureHpa`** — в текущей реализации для записи оба берутся из отфильтрованного значения;
- **`altitudeMeters`**, **`verticalSpeedMps`**;
- **`shockFlag`** — из **`FilteredPressureSample.shockContaminated`**;
- **`sessionId`** — идентификатор активной сессии верёвки или `null`.

### `RawDataWriteBuffer`

- **`append`** вызывается с **`Dispatchers.IO`**.
- В памяти накапливается пакет; при достижении **`maxBatchSize`** (по умолчанию **50**) выполняется **`dao.insertAll(batch)`** в таблицу **`raw_data`**.

Таким образом «лог» — это не отдельный текстовый файл, а **непрерывная запись сэмплов в Room**, от которой дальше строятся агрегаты графика (**`aggregated_data`**) и экран Log.

---

## 6. Сводная схема (end-to-end)

```text
┌─────────────────────────────────────────────────────────────────────────┐
│  AndroidBarometerDataSource                                              │
│  SensorManager + TYPE_PRESSURE → Flow<PressureReading>                 │
└───────────────────────────────────┬─────────────────────────────────────┘
                                    │
                                    ▼
┌─────────────────────────────────────────────────────────────────────────┐
│  DefaultPressureFilter + RunningFilterPipeline                           │
│  pressure-driven + motion + median + Butterworth(Alt) + ARMA(1,1) Δp + baro IIR │
└───────────────┬───────────────────────────────┬───────────────────────┘
                │                               │
                │ shareIn                       │ combine + calibration
                ▼                               ▼
┌───────────────────────────┐     ┌──────────────────────────────────────┐
│ observeLivePressure()     │     │ AltitudeSample (shareIn)              │
│ observeTrend()            │     │ observeLiveAltitude()                   │
└─────────────┬─────────────┘     └──────────────────┬───────────────────┘
              │                                      │
              │         LaunchedEffect / collect     │
              ▼                                      ▼
┌─────────────────────────────────────────────────────────────────────────┐
│  Compose UI (Home, Rope, …)                                              │
└─────────────────────────────────────────────────────────────────────────┘

                combine(filtered, altitude, sessionId)
                              │
                              ▼
┌─────────────────────────────────────────────────────────────────────────┐
│  RawDataEntity → RawDataWriteBuffer → RawDataDao.insertAll → raw_data   │
└─────────────────────────────────────────────────────────────────────────┘
```

---

## 7. Связанные файлы (ориентир по репозиторию)

| Файл | Роль |
|------|------|
| `core/sensor/AndroidBarometerDataSource.kt` | Подписка на барометр |
| `core/sensor/SensorDelayMapper.kt` | Задержка сенсора от `PollingMode` |
| `core/repository/DefaultPressureFilter.kt` | Объединение потоков в фильтр |
| `core/repository/RunningFilterPipeline.kt` | Медиана, IIR, шок |
| `core/repository/DefaultBarometerRepository.kt` | Тренд, высота, запись, публичные Flow |
| `core/math/CalibrationAltitude.kt` | Высота от калибровки |
| `core/database/RawDataWriteBuffer.kt` | Батчинг записи |
| `core/database/RawDataEntity.kt` | Схема строки лога |
| `feature/home/HomeScreen.kt` | Подписка UI на репозиторий |

---

*Документ соответствует описанию из обсуждения потока данных барометра; при изменении кода пайплайна разделы 2–5 и схему следует обновить.*
