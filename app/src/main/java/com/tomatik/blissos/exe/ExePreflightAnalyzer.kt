package com.tomatik.blissos.exe

import java.io.File

data class DeviceInfo(
    val totalRamMb: Long,
    val freeRamMb: Long,
    val cores: Int,
    val gpuName: String,
    val vulkan: Boolean,
) {
    val adreno get() = gpuName.contains("adreno", ignoreCase = true)
}

enum class Engine(val title: String) {
    UNITY("Unity"), UNREAL("Unreal Engine"), GODOT("Godot"), GAMEMAKER("GameMaker"),
    RENPY("Ren'Py"), RPGMAKER("RPG Maker"), UNKNOWN("не определён")
}

data class Preflight(
    val pe: PeInfo?,
    val engine: Engine,
    val profile: ExeProfile,
    val notes: List<String>,
    val blockers: List<String>,
) { val canRun get() = blockers.isEmpty() }

object ExePreflightAnalyzer {

    fun detectEngine(exe: File): Engine {
        val dir = exe.parentFile ?: return Engine.UNKNOWN
        val names = dir.list()?.map { it.lowercase() }?.toSet() ?: emptySet()
        val base = exe.nameWithoutExtension.lowercase()
        return when {
            "unityplayer.dll" in names || "${base}_data" in names -> Engine.UNITY
            base.endsWith("-shipping") || ("engine" in names && names.any { it == "content" || it == base }) -> Engine.UNREAL
            "renpy" in names -> Engine.RENPY
            "data.win" in names -> Engine.GAMEMAKER
            names.any { it.startsWith("rgss") || it.endsWith(".rgss3a") || it.endsWith(".rgssad") } || "nw.dll" in names && "www" in names -> Engine.RPGMAKER
            "$base.pck" in names -> Engine.GODOT
            else -> Engine.UNKNOWN
        }
    }

    /**
     * Автонастройка: override == null — профиль подбирается по файлу и устройству,
     * иначе используется ручной профиль, а проверки всё равно выполняются.
     */
    fun analyze(exe: File, device: DeviceInfo, override: ExeProfile? = null): Preflight {
        val notes = mutableListOf<String>()
        val blockers = mutableListOf<String>()

        if (!exe.isFile || !exe.canRead()) {
            return Preflight(null, Engine.UNKNOWN, override ?: ExeProfile(), notes,
                listOf("Файл не найден или нет доступа: ${exe.path}"))
        }
        val pe = try {
            PeParser.parse(exe)
        } catch (e: Exception) {
            return Preflight(null, Engine.UNKNOWN, override ?: ExeProfile(), notes, listOf(e.message ?: "Ошибка чтения PE"))
        }
        val engine = detectEngine(exe)
        notes += "Архитектура: ${pe.arch.title}"
        notes += "Движок: ${engine.title}"
        notes += "RAM: ${device.freeRamMb} из ${device.totalRamMb} МБ свободно"
        notes += "GPU: ${device.gpuName}, Vulkan: ${if (device.vulkan) "есть" else "нет"}"

        if (pe.arch == Arch.ARM64) notes += "ARM64-сборка: нужен Wine с поддержкой ARM64"
        if (pe.arch == Arch.OTHER) blockers += "Неподдерживаемая архитектура процессора в PE"
        if (pe.dotNet) notes += "Нужен .NET: установите wine-mono в префикс"
        if (device.freeRamMb < 700) notes += "Мало свободной памяти — закройте лишние окна"

        if (override != null) {
            if (!device.vulkan && (override.renderer == Renderer.DXVK || override.renderer == Renderer.VKD3D)) {
                notes += "Выбран Vulkan-рендерер, но Vulkan на устройстве не найден"
            }
            notes += "Используются ручные настройки"
            return Preflight(pe, engine, override, notes, blockers)
        }

        val imports = pe.imports
        val renderer = when {
            !device.vulkan -> Renderer.WINED3D
            "d3d12.dll" in imports -> Renderer.VKD3D
            // DirectDraw, D3D8 и OpenGL лучше идут через WineD3D
            imports.any { it == "ddraw.dll" || it == "d3d8.dll" || it == "opengl32.dll" } -> Renderer.WINED3D
            engine == Engine.RENPY || engine == Engine.RPGMAKER || engine == Engine.GAMEMAKER -> Renderer.WINED3D
            else -> Renderer.DXVK
        }
        val driver = when {
            device.adreno && device.vulkan -> GpuDriver.TURNIP
            device.vulkan -> GpuDriver.SYSTEM
            else -> GpuDriver.VIRGL
        }
        val heavy = engine == Engine.UNITY || engine == Engine.UNREAL
        val resolution = when {
            device.totalRamMb < 4000 -> Resolution.R800
            device.totalRamMb < 6500 -> if (heavy) Resolution.R960 else Resolution.R1280
            else -> if (engine == Engine.UNREAL) Resolution.R1280 else Resolution.R1600
        }
        val threads = (if (pe.is64Bit) device.cores - 2 else 4).coerceIn(2, 6).coerceAtMost(device.cores)
        val controls = when {
            engine == Engine.RENPY || engine == Engine.RPGMAKER -> Controls.MOUSE
            imports.any { it.startsWith("xinput") } || engine == Engine.UNITY -> Controls.GAMEPAD
            engine == Engine.UNREAL -> Controls.KEYBOARD
            else -> Controls.MOUSE
        }
        val env = buildList {
            if (renderer == Renderer.DXVK) add("DXVK_ASYNC=1")
            if (engine == Engine.UNITY) add("BOX64_DYNAREC_STRONGMEM=1")
            if (engine == Engine.UNREAL) add("BOX64_DYNAREC_BIGBLOCK=0")
        }.joinToString("\n")

        return Preflight(pe, engine, ExeProfile(renderer, driver, resolution, threads, controls, env, defaultOverlay(controls)), notes, blockers)
    }

    /** Следующий пресет для кнопки «Попробовать другой пресет». */
    fun fallback(current: ExeProfile, attempt: Int): ExeProfile = when (attempt % 3) {
        0 -> current.copy(renderer = Renderer.WINED3D, env = "BOX64_DYNAREC_STRONGMEM=1")
        1 -> current.copy(renderer = Renderer.DXVK, driver = GpuDriver.SYSTEM, resolution = Resolution.R800,
            env = "BOX64_DYNAREC_SAFEFLAGS=2\nBOX64_DYNAREC_BIGBLOCK=0")
        else -> current.copy(renderer = Renderer.SOFTWARE, driver = GpuDriver.VIRGL, resolution = Resolution.R640,
            cpuThreads = 2, env = "BOX64_DYNAREC=0\nLIBGL_ALWAYS_SOFTWARE=1")
    }
}
