package com.tomatik.blissos.exe

import java.io.File
import kotlin.concurrent.thread

data class RunRequest(val exe: File, val profile: ExeProfile, val is64Bit: Boolean)

/** Коды ошибок самого BlissOS (отрицательные, чтобы не путать с кодами Wine). */
object RuntimeError {
    const val NO_EMULATOR = -100
    const val NO_WINE = -101
    const val SPAWN_FAILED = -102
    const val PREFLIGHT = -103
}

interface RunningProcess { fun stop() }

interface InputSink { fun send(key: String, pressed: Boolean) }

/** Точка подключения рантайма. Другая реализация (JNI, proot, внешний сервис) ставится сюда же. */
interface WineRuntime {
    fun missing(is64Bit: Boolean): Pair<Int, String>?
    fun start(request: RunRequest, onLog: (String) -> Unit, onExit: (Int) -> Unit): RunningProcess?
}

/**
 * Запуск внешних бинарников.
 * nativeDir: jniLibs/arm64-v8a/libbox64.so (и libbox86.so). Android 10+ запрещает exec из каталога данных,
 * поэтому эмулятор обязан лежать именно в nativeLibraryDir.
 * rootDir: files/runtime — wine/bin/wine(64), dxvk/, turnip/icd.json, prefix/.
 */
class ExternalWineRuntime(private val nativeDir: File, private val rootDir: File) : WineRuntime {

    private fun emulator(is64: Boolean) = File(nativeDir, if (is64) "libbox64.so" else "libbox86.so")

    private fun wine(is64: Boolean): File {
        val wine64 = File(rootDir, "wine/bin/wine64")
        return if (is64 && wine64.exists()) wine64 else File(rootDir, "wine/bin/wine")
    }

    override fun missing(is64Bit: Boolean): Pair<Int, String>? = when {
        !emulator(is64Bit).exists() -> RuntimeError.NO_EMULATOR to
            "Не найден эмулятор ${emulator(is64Bit).name}.\nДобавьте его в app/src/main/jniLibs/arm64-v8a/ и пересоберите APK (см. docs/RUNTIME.md)."
        !wine(is64Bit).exists() -> RuntimeError.NO_WINE to
            "Не найден Wine: ${wine(is64Bit).path}\nРаспакуйте сборку Wine в эту папку (см. docs/RUNTIME.md)."
        else -> null
    }

    fun environment(p: ExeProfile): Map<String, String> = buildMap {
        put("WINEPREFIX", File(rootDir, "prefix").path)
        put("HOME", rootDir.path)
        put("TMPDIR", File(rootDir, "tmp").path)
        put("DISPLAY", ":0")
        put("BOX64_LD_LIBRARY_PATH", File(rootDir, "wine/lib/wine/x86_64-unix").path + ":" + File(rootDir, "lib").path)
        put("WINE_CPU_TOPOLOGY", "${p.cpuThreads}:" + (0 until p.cpuThreads).joinToString(","))
        when (p.renderer) {
            Renderer.DXVK -> { put("WINEDLLOVERRIDES", "d3d9,d3d10core,d3d11,dxgi=n,b"); put("DXVK_STATE_CACHE_PATH", File(rootDir, "cache").path) }
            Renderer.VKD3D -> put("WINEDLLOVERRIDES", "d3d12,d3d12core,dxgi=n,b")
            Renderer.WINED3D -> put("WINEDLLOVERRIDES", "d3d9,d3d11,dxgi=b")
            Renderer.SOFTWARE -> { put("WINEDLLOVERRIDES", "d3d9,d3d11,dxgi=b"); put("GALLIUM_DRIVER", "llvmpipe") }
        }
        when (p.driver) {
            GpuDriver.TURNIP -> { put("VK_ICD_FILENAMES", File(rootDir, "turnip/icd.json").path); put("MESA_VK_WSI_PRESENT_MODE", "mailbox") }
            GpuDriver.VIRGL -> put("GALLIUM_DRIVER", if (p.renderer == Renderer.SOFTWARE) "llvmpipe" else "virpipe")
            GpuDriver.SYSTEM -> Unit
        }
        // Пользовательские переменные имеют приоритет
        p.env.lineSequence().map { it.trim() }.filter { !it.startsWith("#") && it.indexOf('=') > 0 }.forEach {
            put(it.substringBefore('=').trim(), it.substringAfter('=').trim())
        }
    }

    fun command(r: RunRequest): List<String> = listOf(
        emulator(r.is64Bit).path, wine(r.is64Bit).path,
        "explorer", "/desktop=BlissOS,${r.profile.resolution.w}x${r.profile.resolution.h}", r.exe.absolutePath,
    )

    override fun start(request: RunRequest, onLog: (String) -> Unit, onExit: (Int) -> Unit): RunningProcess? {
        missing(request.is64Bit)?.let { (code, text) -> onLog(text); onExit(code); return null }
        return try {
            listOf("prefix", "tmp", "cache").forEach { File(rootDir, it).mkdirs() }
            val builder = ProcessBuilder(command(request)).directory(request.exe.parentFile).redirectErrorStream(true)
            builder.environment().putAll(environment(request.profile))
            val process = builder.start()
            thread(name = "wine-log") {
                runCatching { process.inputStream.bufferedReader().forEachLine(onLog) }
                onExit(process.waitFor())
            }
            object : RunningProcess { override fun stop() = process.destroy() }
        } catch (e: Exception) {
            onLog("Не удалось запустить процесс: ${e.message}")
            onExit(RuntimeError.SPAWN_FAILED)
            null
        }
    }
}
