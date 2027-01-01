package com.tomatik.blissos.exe

enum class Renderer(val title: String) {
    DXVK("DXVK (Vulkan)"), VKD3D("VKD3D-Proton (DX12)"), WINED3D("WineD3D (OpenGL)"), SOFTWARE("Программный (llvmpipe)")
}
enum class GpuDriver(val title: String) { TURNIP("Turnip (Adreno)"), SYSTEM("Системный Vulkan"), VIRGL("VirGL") }
enum class Resolution(val w: Int, val h: Int) {
    R640(640, 480), R800(800, 600), R960(960, 544), R1280(1280, 720), R1600(1600, 900), R1920(1920, 1080);
    val title get() = "${w}×$h"
}
enum class Controls(val title: String) { MOUSE("Тач как мышь"), GAMEPAD("Геймпад"), KEYBOARD("WASD + мышь"), NONE("Без оверлея") }

/** Кнопка оверлея; x/y — доли от размера окна. */
data class OverlayButton(val label: String, val key: String, val x: Float, val y: Float)

fun defaultOverlay(controls: Controls): List<OverlayButton> {
    fun b(label: String, key: String, x: Float, y: Float) = OverlayButton(label, key, x, y)
    return when (controls) {
        Controls.MOUSE -> listOf(b("ЛКМ", "MOUSE_LEFT", .82f, .75f), b("ПКМ", "MOUSE_RIGHT", .91f, .58f), b("Esc", "ESC", .02f, .02f))
        Controls.GAMEPAD -> listOf(
            b("▲", "PAD_UP", .10f, .52f), b("▼", "PAD_DOWN", .10f, .80f), b("◀", "PAD_LEFT", .03f, .66f), b("▶", "PAD_RIGHT", .17f, .66f),
            b("A", "PAD_A", .85f, .80f), b("B", "PAD_B", .92f, .66f), b("X", "PAD_X", .78f, .66f), b("Y", "PAD_Y", .85f, .52f),
        )
        Controls.KEYBOARD -> listOf(
            b("W", "W", .10f, .52f), b("A", "A", .03f, .70f), b("S", "S", .10f, .70f), b("D", "D", .17f, .70f),
            b("␣", "SPACE", .80f, .80f), b("E", "E", .90f, .62f), b("Esc", "ESC", .02f, .02f),
        )
        Controls.NONE -> emptyList()
    }
}

data class ExeProfile(
    val renderer: Renderer = Renderer.DXVK,
    val driver: GpuDriver = GpuDriver.SYSTEM,
    val resolution: Resolution = Resolution.R1280,
    val cpuThreads: Int = 4,
    val controls: Controls = Controls.MOUSE,
    val env: String = "",
    val overlay: List<OverlayButton> = defaultOverlay(Controls.MOUSE),
)

data class ExeEntry(
    val id: String,
    val name: String,
    val path: String,
    val autoConfigure: Boolean = true,
    val manual: ExeProfile = ExeProfile(),
)
