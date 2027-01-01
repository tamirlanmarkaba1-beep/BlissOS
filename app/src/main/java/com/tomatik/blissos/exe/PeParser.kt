package com.tomatik.blissos.exe

import java.io.File
import java.io.RandomAccessFile

enum class Arch(val title: String) { X86("x86 (PE32)"), X64("x86-64 (PE32+)"), ARM64("ARM64"), OTHER("неизвестная") }

data class PeInfo(
    val arch: Arch,
    val is64Bit: Boolean,
    val gui: Boolean,
    val dotNet: Boolean,
    val imports: Set<String>,
)

class PeFormatException(message: String) : Exception(message)

/** Читает только заголовки и таблицу импорта PE, файл целиком в память не грузится. */
object PeParser {
    fun parse(file: File): PeInfo = RandomAccessFile(file, "r").use { f ->
        val size = f.length()
        fun u8(at: Long): Int {
            if (at < 0 || at >= size) throw PeFormatException("Файл обрезан или повреждён")
            f.seek(at)
            return f.read()
        }
        fun u16(at: Long) = u8(at) or (u8(at + 1) shl 8)
        fun u32(at: Long) = u16(at).toLong() or (u16(at + 2).toLong() shl 16)

        if (size < 64 || u16(0) != 0x5A4D) throw PeFormatException("Нет сигнатуры MZ — это не Windows-программа")
        val pe = u32(0x3C)
        if (u32(pe) != 0x4550L) throw PeFormatException("Нет сигнатуры PE (возможно, DOS-программа)")

        val machine = u16(pe + 4)
        val sectionCount = u16(pe + 6).coerceAtMost(96)
        val optionalSize = u16(pe + 20)
        val opt = pe + 24
        val plus = when (u16(opt)) {
            0x10B -> false
            0x20B -> true
            else -> throw PeFormatException("Неизвестный формат optional header")
        }
        val arch = when (machine) {
            0x014C -> Arch.X86
            0x8664 -> Arch.X64
            0xAA64 -> Arch.ARM64
            else -> Arch.OTHER
        }
        val gui = u16(opt + 68) == 2
        val dirs = opt + if (plus) 112 else 96
        val dirCount = u32(dirs - 4)
        val importRva = if (dirCount > 1) u32(dirs + 8) else 0L
        val dotNet = dirCount > 14 && u32(dirs + 14 * 8) != 0L

        val sections = (0 until sectionCount).map { i ->
            val s = opt + optionalSize + i * 40L
            Section(rva = u32(s + 12), span = maxOf(u32(s + 8), u32(s + 16)), raw = u32(s + 20))
        }
        fun offset(rva: Long): Long? =
            sections.firstOrNull { rva >= it.rva && rva < it.rva + it.span }?.let { rva - it.rva + it.raw }

        val imports = mutableSetOf<String>()
        var descriptor = if (importRva != 0L) offset(importRva) else null
        var guard = 0
        while (descriptor != null && descriptor + 20 <= size && guard++ < 512) {
            val nameRva = u32(descriptor + 12)
            if (nameRva == 0L) break
            var p = offset(nameRva) ?: break
            val name = StringBuilder()
            while (p < size && name.length < 128) {
                val c = u8(p++)
                if (c == 0) break
                name.append(c.toChar())
            }
            imports += name.toString().lowercase()
            descriptor += 20
        }
        PeInfo(arch, plus, gui, dotNet, imports)
    }

    private data class Section(val rva: Long, val span: Long, val raw: Long)
}
