# BarRa — Start Here (10 minutes)

Этот файл для нового разработчика: что открыть, что запустить, что проверить в первую очередь.

Полная документация состояния проекта:
- `docs/ONBOARDING_CURRENT_STATE_2026-04-13.md`

---

## 1) Что это за проект

`BarRa` — Android-приложение (Kotlin + Compose) для барометра/высоты и Rope-сценариев:

- поток давления и расчёт высоты;
- калибровка MSL/AGL;
- Rope: здания, этажи, цели, сессии, фоновой мониторинг;
- режимы обработки `ECO` / `PRECISION`.

---

## 2) Быстрый старт

1. Открой проект `BarRa` в Cursor/Android Studio.
2. Дождись Gradle sync.
3. Собери debug:
   - `./gradlew :app:assembleDebug`
4. Запусти приложение на устройстве/эмуляторе с barometer support (желательно реальное устройство).

---

## 3) Куда смотреть в коде в первую очередь

- Граф приложения и сборка зависимостей:
  - `app/src/main/java/com/barra/app/BarRaAppGraph.kt`
- Навигация/жизненный цикл/foreground service orchestration:
  - `app/src/main/java/com/barra/app/MainActivity.kt`
- Главный пайплайн барометра и профили `ECO/PRECISION`:
  - `core/repository/src/main/java/com/barra/core/repository/DefaultBarometerRepository.kt`
- Доменные настройки:
  - `core/model/src/main/java/com/barra/core/model/AppSettings.kt`
  - `core/model/src/main/java/com/barra/core/model/SettingsRepository.kt`
- Persist настроек:
  - `core/datastore/src/main/java/com/barra/core/datastore/DataStoreSettingsRepository.kt`
- Rope UI:
  - `feature/rope/src/main/java/com/barra/feature/rope/RopeScreen.kt`
  - `feature/rope/src/main/java/com/barra/feature/rope/RopeBuildingAccessContent.kt`
  - `feature/rope/src/main/java/com/barra/feature/rope/RopeNewBuildingWizard.kt`

---

## 4) Что уже важно знать про текущую версию

- Есть рабочий dual-profile pipeline:
  - `ECO` — энергоэффективный фон;
  - `PRECISION` — повышенная точность для активных сценариев.
- В Rope добавлены:
  - унифицированная калибровка (`calibrateProfile`);
  - унифицированные POI (`RopePoi`);
  - статусные индикаторы (saved/dirty, tracking/service, alarm);
  - стабилизация (hysteresis/debounce/clamp/anti-flap) и тюнинг в Settings.

---

## 5) Минимальный smoke-check после запуска

1. `Settings`:
   - включи `backgroundTrackingEnabled`;
   - выбери `backgroundEcoSamplePeriodMs`;
   - переключи `altPrecisionEnabled`/`ropePrecisionEnabled`.
2. `Rope`:
   - открой/создай здание;
   - проверь статусы tracking/service/save;
   - проверь калибровку на текущей высоте (ground/roof/floor).
3. Убедись, что foreground service стартует/останавливается от настроек.

---

## 6) Документация

- Полная картина проекта:
  - `docs/ONBOARDING_CURRENT_STATE_2026-04-13.md`
- Базовое архитектурное описание:
  - `PROJECT.md`
- Детальный план/история по Rope:
  - `docs/PROJECT_STATE_AND_ROPE_TZ_PLAN.md`

