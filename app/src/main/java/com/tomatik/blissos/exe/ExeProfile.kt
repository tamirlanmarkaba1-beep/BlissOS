package com.tomatik.blissos.exe

enum class Renderer(val title: String, val wrapper: String) {
    DXVK("DXVK (Vulkan)", "dxvk"), VKD3D("VKD3D (DX12)", "dxvk"), WINED3D("WineD3D (OpenGL)", "wined3d")
}

enum class Resolution(val w: Int, val h: Int) {
    R640(640, 480), R800(800, 600), R960(960, 544), R1280(1280, 720), R1600(1600, 900), R1920(1920, 1080);
    val title get() = "${w}×$h"
}

data class ExeProfile(
    val renderer: Renderer = Renderer.DXVK,
    val resolution: Resolution = Resolution.R1280,
    val cpuThreads: Int = 4,
    /** KEY=VALUE, по одной в строке. */
    val env: String = "",
)

data class ExeEntry(
    val id: String,
    val name: String,
    val path: String,
    val autoConfigure: Boolean = true,
    val manual: ExeProfile = ExeProfile(),
)
