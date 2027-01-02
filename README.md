# BlissOS 0.3

Два режима: BlissOS и оконный в духе 11 (Настройки → Персонализация → Оболочка системы, затем перезапуск).
Значки: «Windows 11 Icons Theme» by niivu (app/src/main/assets/icons.zip), для личного использования.

Лаунчер-«ОС» для Android: Kotlin 2.2 + Jetpack Compose, minSdk 26.

## Сборка
GitHub: содержимое папки (вместе с `.github/`) в репозиторий → Actions → Build BlissOS → артефакт `BlissOS-debug`.
Локально: JDK 17, Gradle 8.11.1+, SDK 36.

## Запуск .exe
1. Установить Winlator Cmod: https://github.com/coffincolors/winlator/releases
2. Открыть его, дождаться распаковки, создать контейнер (обычно номер 1) и дать доступ к файлам.
3. Положить игру в `Download` (это диск D:).
4. В BlissOS: Файлы → нажать на `.exe`.

BlissOS анализирует файл, подбирает разрешение, DXVK/WineD3D, потоки и переменные, пишет ярлык в
`Download/BlissOS/` и запускает `XServerDisplayActivity`. Игра открывается на весь экран в Winlator, а не в окне.
Код выхода игры Winlator не возвращает.

## Структура (`com.tomatik.blissos`)
`window/` окна · `theme/` темы, чернила, контур «Пуска» · `ui/` рабочий стол, капсула, «Пуск», обои ·
`apps/` браузер, файлы, настройки, игры · `exe/` разбор PE, автопроверка, ярлык Winlator · `data/` настройки и система

## Сторонние компоненты
- Backdrop (жидкое стекло), Apache-2.0: https://github.com/Kyant0/AndroidLiquidGlass — подключён зависимостью.
- Winlator Cmod, MIT: отдельное приложение, в APK не входит.
- Unbounded, OFL: `licenses/`.

## Ограничения
- Чужие Android-приложения в окна лаунчера не встраиваются.
- Преломление стекла — с Android 13, размытие — с Android 12.
- Системные AppWidget не поддерживаются.
