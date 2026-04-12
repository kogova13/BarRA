# Точка отката (baseline)

Зафиксированное состояние исходников для возможности вернуться к нему вручную или через Git.

| Поле | Значение |
|------|----------|
| **versionName** | 0.1.0 |
| **versionCode** | 1 |
| **Дата снимка** | 2026-04-11 |
| **Метка** | `baseline-ui-docs-network-calibration` |

Корневой файл **`VERSION`** дублирует эти поля в машиночитаемом виде.

## Если установлен Git

В каталоге репозитория:

```bash
cd путь/к/BarRa
git init
git add -A
git commit -m "baseline: BarRa 0.1.0 (2026-04-11)"
git tag -a v0.1.0-baseline -m "точка отката"
```

**Откат к этой точке:**

```bash
git checkout v0.1.0-baseline
```

**Откат с сохранением текущих правок в ветке:**

```bash
git branch backup-before-rollback
git checkout v0.1.0-baseline
```

## Архив-снимок (без сборки)

При необходимости можно создать zip только исходников (без `build/`, `.gradle/`), например:

```powershell
# из родительской папки BarRa
robocopy BarRa BarRa-snapshot-temp /E /XD build .gradle .idea
Compress-Archive -Path BarRa-snapshot-temp\* -DestinationPath BarRa-0.1.0-baseline-20260411-src.zip
Remove-Item -Recurse -Force BarRa-snapshot-temp
```

Восстановление: распаковать архив поверх или в новую папку и открыть проект в IDE.

## Что вошло в этот baseline (ориентир)

- Модули `:network` (Ktor), калибровки MSL/AGL на Home, документация `PROJECT.md`, `docs/BAROMETER_DATA_PIPELINE.md`.
- Правки темы / статус-бара / графика (читаемость, ось X).
- См. историю коммитов после инициализации Git для точного diff.

---

*Обновляйте этот файл и `VERSION`, когда сознательно фиксируете новую точку отката.*
