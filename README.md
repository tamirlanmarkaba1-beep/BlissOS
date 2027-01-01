# BlissOS

Лаунчер-«ОС» для Android: Kotlin + Jetpack Compose, minSdk 26, targetSdk 35.

## Структура (один модуль `:app`, пакет `com.tomatik.blissos`)
- `LauncherActivity`, `BlissApp` — HOME, ориентация, общее состояние
- `window/` — `WindowManagerState`, рамка окна, кнопки — □ ×
- `theme/` — три темы, Unbounded, метаболы, стекло
- `ui/` — рабочий стол, капсула, «Пуск»
- `apps/` — браузер, файлы, настройки, диспетчер, игры
- `exe/` — разбор PE, автопроверка, профили, рантайм
- `data/` — настройки, библиотека, система

## Сборка
- GitHub: загрузить содержимое папки в репозиторий (с `.github/`) → Actions → Build BlissOS → артефакт `BlissOS-debug`.
- Локально: Android Studio или `gradle assembleDebug` (JDK 17, Gradle 8.10.2, SDK 35).

## Чек-лист после установки
1. Настройки → «Сделать BlissOS главным экраном».
2. Настройки → «Доступ к файлам».
3. Для `.exe` — файлы по `docs/RUNTIME.md`.

## Ограничения
- Чужие Android-приложения нельзя встроить в окна лаунчера без системных прав; они открываются средствами Android (окном — только где включён freeform).
- Настоящий рендер DirectX/x86 требует сторонних Box64, Wine, DXVK/Turnip и X-сервера — их в репозитории нет.
- Системные AppWidget не поддерживаются; есть виджет часов и заметки.
- «Стекло» размывает обои, а не окна под панелью.
- `QUERY_ALL_PACKAGES` и `MANAGE_EXTERNAL_STORAGE` для Google Play требуют отдельного обоснования.
