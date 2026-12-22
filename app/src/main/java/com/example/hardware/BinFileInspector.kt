package com.example.hardware

import java.security.MessageDigest
import java.util.zip.CRC32

data class BinInspectionResult(
    val fileName: String,
    val sizeBytes: Int,
    val sizeCategory: String,
    val sha256Short: String,
    val sha256Full: String,
    val crc32Hex: String,
    val additiveSum16Hex: String,
    val complement8Hex: String,
    val ffBytePct: Float,
    val zeroBytePct: Float,
    val detectedIdentifiers: List<String>,
    val headerHexPreview: String,
    val safetyNote: String,
    val isSuspiciousDump: Boolean
)

/**
 * Pure read-only analyzer for user-supplied motorcycle ECU .BIN ROM files (64KB–2MB).
 * Calculates real cryptographic/arithmetic checksums and extracts ASCII ECM identifiers.
 */
object BinFileInspector {

    const val MAX_INSPECT_BYTES = 2 * 1024 * 1024 // 2 MB cap to protect memory

    fun inspect(fileName: String, rawBytes: ByteArray): BinInspectionResult {
        val size = rawBytes.size
        val sizeCategory = when (size) {
            65_536 -> "64 KB (Keihin รุ่นเก่า / กล่องเล็ก)"
            131_072 -> "128 KB (Keihin / Shindengen ยอดฮิต)"
            262_144 -> "256 KB (Euro 5 / SH725xx / รุ่นใหม่)"
            524_288 -> "512 KB (Full MCU Flash / Big Bike)"
            1_048_576 -> "1 MB (Full Flash Modern ECU)"
            else -> "${size / 1024} KB (ขนาดไม่ตรงมาตรฐาน 64/128/256/512KB)"
        }

        val sha256Bytes = MessageDigest.getInstance("SHA-256").digest(rawBytes)
        val sha256Full = sha256Bytes.joinToString("") { "%02X".format(it) }
        val sha256Short = sha256Full.take(16)

        val crc = CRC32().apply { update(rawBytes) }.value
        val crc32Hex = "%08X".format(crc)

        var sum8 = 0
        var sum16 = 0
        var ffCount = 0
        var zeroCount = 0
        for (b in rawBytes) {
            val u = b.toInt() and 0xFF
            sum8 = (sum8 + u) and 0xFF
            sum16 = (sum16 + u) and 0xFFFF
            if (u == 0xFF) ffCount++
            if (u == 0x00) zeroCount++
        }
        val complement8 = (0x100 - sum8) and 0xFF
        val ffPct = if (size > 0) (ffCount * 100f) / size else 0f
        val zeroPct = if (size > 0) (zeroCount * 100f) / size else 0f

        val identifiers = extractEcmIdentifiers(rawBytes)
        val headerHex = rawBytes.take(48)
            .map { "%02X".format(it.toInt() and 0xFF) }
            .chunked(8)
            .joinToString("\n") { it.joinToString(" ") }

        val isSuspicious = size < 1024 || ffPct > 92f || zeroPct > 92f
        val safetyNote = when {
            size < 1024 -> "ไฟล์เล็กผิดปกติ — อาจไม่ใช่ไฟล์ ROM กล่อง ECU ที่สมบูรณ์"
            ffPct > 92f -> "พบไบต์ 0xFF เกิน 92% — อาจดูดไฟล์ไม่ติดหรือกล่องถูกล็อก"
            zeroPct > 92f -> "พบไบต์ 0x00 เกิน 92% — ไฟล์อาจเสียหาย/ว่างเปล่า"
            size !in listOf(65_536, 131_072, 262_144, 524_288, 1_048_576) ->
                "ขนาดไฟล์ไม่มาตรฐาน กรุณาตรวจสอบกับไฟล์ .XDF ก่อนนำไปใช้งานจริง"
            else -> "โครงสร้างไฟล์ปกติ (ใช้เพื่อตรวจสอบ Hash/Checksum แบบ Read-Only เท่านั้น — โปรดแก้ Checksum ภายในให้ตรงรุ่นด้วยโปรแกรมเฉพาะทางก่อนแฟลช)"
        }

        return BinInspectionResult(
            fileName = fileName,
            sizeBytes = size,
            sizeCategory = sizeCategory,
            sha256Short = sha256Short,
            sha256Full = sha256Full,
            crc32Hex = crc32Hex,
            additiveSum16Hex = "%04X".format(sum16),
            complement8Hex = "%02X".format(complement8),
            ffBytePct = ffPct,
            zeroBytePct = zeroPct,
            detectedIdentifiers = identifiers,
            headerHexPreview = headerHex,
            safetyNote = safetyNote,
            isSuspiciousDump = isSuspicious
        )
    }

    /** Extracts probable Honda/Yamaha ECM codes or firmware ASCII tags from a ROM binary. */
    private fun extractEcmIdentifiers(rawBytes: ByteArray): List<String> {
        val ascii = buildString {
            for (b in rawBytes) {
                val c = b.toInt() and 0xFF
                append(if (c in 32..126) c.toChar() else ' ')
            }
        }
        val hondaPartRegex = Regex("""38770[-_]?[A-Z0-9]{3}[-_]?[A-Z0-9]{2,4}""")
        val chipTagRegex = Regex("""\b(KEIHIN|SHINDENGEN|SH725\d\d|RH850|K73|K1Z|K1M|K2J|K97|K36|K03|K58|KPP|K56|K1B|B65|BBP)\b""")

        val found = linkedSetOf<String>()
        hondaPartRegex.findAll(ascii).take(6).forEach { found.add(it.value) }
        chipTagRegex.findAll(ascii).take(6).forEach { found.add(it.value) }
        return found.toList()
    }
}
