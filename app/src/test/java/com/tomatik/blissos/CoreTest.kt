package com.tomatik.blissos

import com.tomatik.blissos.exe.*
import com.tomatik.blissos.window.Snap
import com.tomatik.blissos.window.WindowKind
import com.tomatik.blissos.window.WindowManagerState
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Минимальный PE с одной секцией и таблицей импорта. */
fun fakePe(file: File, machine: Int, plus: Boolean, dll: String): File {
    val b = ByteBuffer.allocate(0x600).order(ByteOrder.LITTLE_ENDIAN)
    b.putShort(0, 0x5A4D); b.putInt(0x3C, 0x80); b.putInt(0x80, 0x4550)
    b.putShort(0x84, machine.toShort()); b.putShort(0x86, 1); b.putShort(0x94, 0xF0.toShort())
    val opt = 0x98
    b.putShort(opt, (if (plus) 0x20B else 0x10B).toShort()); b.putShort(opt + 68, 2)
    val dirs = opt + if (plus) 112 else 96
    b.putInt(dirs - 4, 16); b.putInt(dirs + 8, 0x1000)
    val s = opt + 0xF0
    b.putInt(s + 8, 0x200); b.putInt(s + 12, 0x1000); b.putInt(s + 16, 0x200); b.putInt(s + 20, 0x400)
    b.putInt(0x400 + 12, 0x1040)
    dll.toByteArray().forEachIndexed { i, c -> b.put(0x440 + i, c) }
    file.writeBytes(b.array())
    return file
}

class CoreTest {
    private val device = DeviceInfo(6000, 2500, 8, "Mali-G57", true)

    private fun temp(name: String) = File(kotlin.io.path.createTempDirectory().toFile(), name)

    @Test fun parsesPeAndPicksRenderer() {
        val exe = fakePe(temp("game.exe"), 0x8664, true, "d3d12.dll")
        val r = ExePreflightAnalyzer.analyze(exe, device)
        assertTrue(r.canRun)
        assertEquals(Arch.X64, r.pe!!.arch)
        assertEquals(setOf("d3d12.dll"), r.pe!!.imports)
        assertEquals(Renderer.VKD3D, r.profile.renderer)
    }

    @Test fun manualOverrideWins() {
        val exe = fakePe(temp("old.exe"), 0x14C, false, "ddraw.dll")
        assertEquals(Renderer.WINED3D, ExePreflightAnalyzer.analyze(exe, device).profile.renderer)
        val manual = ExeProfile(renderer = Renderer.VKD3D)
        assertEquals(manual, ExePreflightAnalyzer.analyze(exe, device, manual).profile)
    }

    @Test fun rejectsNonPe() {
        val f = temp("fake.exe").apply { writeText("not an exe".repeat(20)) }
        assertFalse(ExePreflightAnalyzer.analyze(f, device).canRun)
    }

    @Test fun winlatorShortcut() {
        val drives = WinlatorShortcut.drives("F=/storage/emulated/0/Games/")
        assertEquals("D:\\My Game\\a.exe", WinlatorShortcut.windowsPath("/sdcard/Download/My Game/a.exe", drives))
        assertEquals("F:\\b.exe", WinlatorShortcut.windowsPath("/storage/emulated/0/Games/b.exe", drives))
        assertNull(WinlatorShortcut.windowsPath("/storage/emulated/0/DCIM/c.exe", drives))
        val text = WinlatorShortcut.content("a", "D:\\x\\a.exe", 2, ExeProfile(env = "A=1\n#B=2\nC=3"))
        assertTrue(text.contains("wine D:" + "\\".repeat(4) + "x" + "\\".repeat(4) + "a.exe\n"))
        assertTrue(text.contains("container_id=2\n"))
        assertTrue(text.contains("envVars=A=1 C=3\n"))
    }

    @Test fun windowButtons() {
        val wm = WindowManagerState()
        wm.setArea(900f, 400f)
        val a = wm.open(WindowKind.FILES, "a")
        val before = wm.visibleBounds(a)
        wm.toggleMaximize(a.id)
        assertEquals(900f, wm.visibleBounds(a).w, .1f)
        wm.toggleMaximize(a.id)
        assertEquals(before, wm.visibleBounds(a))
        wm.minimize(a.id)
        assertNull(wm.focused)
        wm.toggleFromTaskbar(a.id)
        assertFalse(a.minimized)
        wm.close(a.id)
        assertTrue(wm.windows.isEmpty())
    }

    @Test fun rotationKeepsWindowsInside() {
        val wm = WindowManagerState()
        wm.setArea(900f, 400f)
        val a = wm.open(WindowKind.BROWSER, "b")
        wm.moveBy(a.id, 500f, 0f)
        val saved = a.bounds
        wm.setArea(400f, 900f)
        val v = wm.visibleBounds(a)
        assertTrue(v.x >= 0 && v.x + v.w <= 400f)
        wm.setArea(900f, 400f)
        assertEquals(saved, wm.visibleBounds(a))
    }

    @Test fun snapAndVirtualDesktops() {
        val wm = WindowManagerState()
        wm.setArea(800f, 400f)
        val a = wm.open(WindowKind.FILES, "a")
        val normal = wm.visibleBounds(a)
        wm.snap(a.id, Snap.RIGHT)
        assertEquals(400f, wm.visibleBounds(a).x, .1f)
        wm.toggleMaximize(a.id)
        assertEquals(normal, wm.visibleBounds(a))
        wm.addDesktop()
        assertNull(wm.focused)
        val b = wm.open(WindowKind.BROWSER, "b")
        assertEquals(1, b.desktop)
        wm.restore(a.id)
        assertEquals(0, wm.current)
        wm.removeDesktop(0)
        assertEquals(0, a.desktop)
        assertEquals(0, b.desktop)
        assertEquals(1, wm.desktops)
    }
}
