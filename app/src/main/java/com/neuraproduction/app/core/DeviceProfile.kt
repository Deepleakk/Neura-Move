package com.neuraproduction.app.core

import android.content.Context
import java.io.File

/**
 * Hasil pengukuran perangkat dan rencana export yang dipilih dari hasil itu.
 *
 * Kenapa disimpan ke file: probe MediaCodecList murah, tapi keputusan codec harus
 * konsisten antara sesi preview dan sesi export. Sekali diukur, dipakai terus,
 * sampai user minta probe ulang atau perangkat berubah.
 */
data class DeviceProfile(
    val deviceLines: List<String>,
    val codecLines: List<String>,
    val sizeLines: List<String>,
    val plan: ExportPlan?,
    val failure: String?,
) {

    fun toReport(): String {
        val out = StringBuilder()
        out.append("DEVICE\n")
        deviceLines.forEach { out.append("  ").append(it).append('\n') }
        out.append('\n').append("CODEC YANG DIPERTIMBANGKAN\n")
        if (codecLines.isEmpty()) out.append("  (no video encoder detected)\n")
        codecLines.forEach { out.append("  ").append(it).append('\n') }
        out.append('\n').append("RENCANA EXPORT\n")
        val p = plan
        if (p == null) {
            out.append("  not determined yet\n")
        } else {
            out.append("  encoder   : ").append(p.codecName).append('\n')
            out.append("  format    : ").append(p.mime).append('\n')
            out.append("  size      : ").append(p.width).append(" x ").append(p.height).append('\n')
            out.append("  fps       : ").append(p.frameRate).append('\n')
            out.append("  bitrate   : ").append(p.bitrate / 1_000_000).append(" Mbps\n")
            out.append("  supported : ").append(p.supported).append('\n')
            out.append("  reason    : ").append(p.reason).append('\n')
        }
        failure?.let { out.append('\n').append("NOTE: ").append(it).append('\n') }
        return out.toString()
    }

    fun save(context: Context) {
        runCatching {
            File(context.filesDir, FILE_NAME).writeText(toReport())
        }
        // The plan is also saved as values, so a screen that shows one number from
        // it does not have to read that number back out of this text.
        plan?.let { PlanSummary.save(context, PlanSummary.of(it)) }
    }

    companion object {
        private const val FILE_NAME = "device-profile.txt"

        fun cachedReport(context: Context): String? =
            runCatching {
                val f = File(context.filesDir, FILE_NAME)
                if (f.exists()) f.readText() else null
            }.getOrNull()
    }
}

/**
 * Target export yang sudah dipastikan didukung perangkat ini.
 * Tidak ada angka yang ditulis tangan di tempat lain: semuanya berasal dari sini.
 */
data class ExportPlan(
    val codecName: String,
    val mime: String,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val bitrate: Int,
    val fpsMin: Int,
    val fpsMax: Int,
    val bitrateMin: Int,
    val bitrateMax: Int,
    val fpsCeiling: Int,
    val bitrateCeiling: Int,
    val supported: String,
    val reason: String,
)
