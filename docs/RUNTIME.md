# Подключение рантайма .exe

Без этих файлов проект собирается и работает, а запуск .exe показывает диагностику (коды -100/-101).

| Что | Куда |
|---|---|
| Box64, собранный под Android (bionic) | `app/src/main/jniLibs/arm64-v8a/libbox64.so` (нужна пересборка APK) |
| Box86 (только если есть 32-битный ABI) | `jniLibs/armeabi-v7a/libbox86.so`, добавить ABI в `abiFilters` и поправить путь |
| Wine x86_64 | `Android/data/com.tomatik.blissos/files/runtime/wine/` (`bin/wine64`, `lib/`) |
| glibc и x86_64-библиотеки для Wine | `.../runtime/lib/` |
| DXVK / VKD3D DLL | скопировать в `.../runtime/prefix/drive_c/windows/system32` и `syswow64` |
| Turnip (только Adreno) | `.../runtime/turnip/icd.json` + `libvulkan_freedreno.so` |

## Что ещё нужно для картинки
1. **X-сервер.** Wine рисует в `DISPLAY=:0`. В BlissOS его нет: нужен Termux:X11 (с доступом к TCP/сокету) или встроенный X-сервер, как в Winlator.
2. **glibc-окружение.** Обычные сборки Wine рассчитаны на Linux, а не на Android; как правило нужен proot или патченый rootfs.
3. **Ввод.** `InputSink.send` в `ExeApps.kt` пока только пишет в лог.
4. **32-битные игры.** Многие новые телефоны не запускают armeabi-v7a; тогда нужен Box64 с Box32.

Другую реализацию запуска (proot, JNI, сервис) подключают через интерфейс `WineRuntime` в `BlissApp.onCreate`.
Box64, Wine, DXVK и Mesa распространяются по своим лицензиям — проверьте их перед публикацией APK.
