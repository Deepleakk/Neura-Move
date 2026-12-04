package com.neuraproduction.app.core

import android.app.ActivityManager
import android.content.Context
import android.content.pm.ConfigurationInfo
import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build
import android.util.Log
import java.util.Locale

/**
 * Mengukur kemampuan perangkat sebelum ada satu frame pun di-encode.
 *
 * Kenapa ini ada: codec tidak boleh di-hardcode. HP yang tidak punya encoder H.264
 * hardware, atau yang encoder-nya tidak menerima Surface, akan crash atau
 * menghasilkan frame hijau kalau kita asal pilih. Probe ini memilih dari bukti
 * dan menurunkan resolusi/fps/bitrate ke batas yang benar-benar didukung.
 *
 * Batas yang disengaja: ini probe KEMAMPUAN, bukan benchmark kecepatan. Tidak ada
 * codec yang di-instansiasi di sini, jadi tidak ada klaim "lebih cepat" yang
 * belum diukur.
 */
object DeviceProbe {

    private const val TAG = "NeuraProbe"

    private const val MAX_LONG_EDGE = 1920
    private const val MAX_SHORT_EDGE = 1080
    private const val MAX_FPS = 60
    private const val MIN_FPS = 24
    private const val TARGET_FPS = 30

    // Urutan preferensi: AVC hardware dulu karena paling aman diputar dan
    // di-edit di mana saja, baru HEVC hardware kalau AVC tidak ada.
    private val MIME_PREFERENCE = listOf("video/avc", "video/hevc")

    fun run(context: Context): DeviceProfile {
        val device = deviceLines(context)
        val candidates = mutableListOf<String>()
        var failure: String? = null

        val plan = runCatching { choosePlan(candidates) }
            .onFailure {
                Log.w(TAG, "probe gagal", it)
                failure = "probe codec gagal: " + (it.message ?: it.javaClass.simpleName)
            }
            .getOrNull()

        if (plan == null && failure == null) {
            failure = "tidak ada encoder hardware yang menerima Surface di perangkat ini"
        }

        val profile = DeviceProfile(device, candidates, plan, failure)
        profile.save(context)
        return profile
    }

    private fun deviceLines(context: Context): List<String> {
        val lines = mutableListOf<String>()
        lines += "model      : " + Build.MANUFACTURER + " " + Build.MODEL
        lines += "android    : " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
        lines += "abi        : " + Build.SUPPORTED_ABIS.joinToString(", ")
        lines += "cpu core   : " + Runtime.getRuntime().availableProcessors()

        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            lines += "ram total  : " + gb(info.totalMem)
            lines += "ram bebas  : " + gb(info.availMem)
            lines += "heap app   : " + am.memoryClass + " MB"
        }

        runCatching {
            val ce = context.packageManager.systemAvailableFeatures
                .firstOrNull { it.name == "android.hardware.opengles.aep" }
            lines += "gles aep   : " + (ce != null)
        }

        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val ci: ConfigurationInfo = am.deviceConfigurationInfo
            val v = ci.reqGlEsVersion
            lines += "gles       : " + (v shr 16) + "." + (v and 0xffff)
        }

        return lines
    }

    private fun gb(bytes: Long): String =
        String.format(Locale.US, "%.1f GB", bytes.toDouble() / (1024 * 1024 * 1024))

    private fun choosePlan(log: MutableList<String>): ExportPlan? {
        val codecs = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
            .filter { it.isEncoder }
            .filter { info -> MIME_PREFERENCE.any { info.supportedTypes.contains(it) } }

        data class Candidate(
            val info: MediaCodecInfo,
            val mime: String,
            val hardware: Boolean,
            val surface: Boolean,
            val caps: MediaCodecInfo.CodecCapabilities,
        )

        val candidates = mutableListOf<Candidate>()
        for (info in codecs) {
            for (mime in MIME_PREFERENCE) {
                if (!info.supportedTypes.contains(mime)) continue
                val caps = runCatching { info.getCapabilitiesForType(mime) }.getOrNull() ?: continue
                val hw = isHardware(info)
                val surface = caps.colorFormats.contains(
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                candidates += Candidate(info, mime, hw, surface, caps)
                log += info.name + " [" + mime + "] " +
                    (if (hw) "hardware" else "software") +
                    (if (surface) ", surface OK" else ", surface tidak didukung")
            }
        }

        // Hanya kandidat hardware + surface yang boleh dipakai untuk export.
        val usable = candidates.filter { it.hardware && it.surface }
        if (usable.isEmpty()) return null

        val pick = usable.sortedWith(
            compareBy({ MIME_PREFERENCE.indexOf(it.mime) }, { it.info.name })
        ).first()

        val vc = pick.caps.videoCapabilities
        val size = bestSize(vc) ?: return null
        val fps = bestFps(vc, size.first, size.second)
        val bitrate = bestBitrate(vc)

        val reason = StringBuilder()
        reason.append(if (pick.hardware) "encoder hardware" else "encoder software")
        reason.append(", menerima Surface, ukuran dan fps dicek ke VideoCapabilities")

        return ExportPlan(
            codecName = pick.info.name,
            mime = pick.mime,
            width = size.first,
            height = size.second,
            frameRate = fps,
            bitrate = bitrate,
            reason = reason.toString(),
        )
    }

    /**
     * Hardware atau bukan. MediaCodecInfo.isHardwareAccelerated baru ada di API 29,
     * jadi di bawah itu dipakai pola nama yang dipakai AOSP: encoder software
     * biasanya mengandung "sw" atau berasal dari google/android.
     */
    private fun isHardware(info: MediaCodecInfo): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            return runCatching { info.isHardwareAccelerated }.getOrDefault(false)
        }
        val n = info.name.lowercase(Locale.US)
        return !(n.contains(".sw.") || n.startsWith("omx.google.") || n.startsWith("c2.android."))
    }

    private fun bestSize(vc: MediaCodecInfo.VideoCapabilities): Pair<Int, Int>? {
        val ladder = listOf(1920 to 1080, 1280 to 720, 854 to 480)
        for ((w, h) in ladder) {
            if (vc.isSizeSupported(w, h)) return w to h
        }
        // Tidak ada ukuran umum yang didukung: pakai batas atas codec lalu turunkan
        // ke kelipatan alignment-nya, supaya tidak menebak angka yang tidak valid.
        val range = vc.supportedWidths
        val w = minOf(MAX_LONG_EDGE, range.upper)
        val h = minOf(MAX_SHORT_EDGE, vc.supportedHeights.upper)
        val aw = vc.widthAlignment
        val ah = vc.heightAlignment
        val ww = (w / aw) * aw
        val hh = (h / ah) * ah
        return if (ww > 0 && hh > 0 && vc.isSizeSupported(ww, hh)) ww to hh else null
    }

    private fun bestFps(vc: MediaCodecInfo.VideoCapabilities, w: Int, h: Int): Int {
        val range = runCatching { vc.getSupportedFrameRatesFor(w, h) }.getOrNull()
        val upper = range?.upper?.toInt() ?: TARGET_FPS
        return when {
            upper >= MAX_FPS -> MAX_FPS
            upper >= TARGET_FPS -> TARGET_FPS
            upper >= MIN_FPS -> upper
            else -> MIN_FPS
        }
    }

    private fun bestBitrate(vc: MediaCodecInfo.VideoCapabilities): Int {
        val range = vc.bitrateRange
        // 12 Mbps cukup untuk 1080p30 dengan gerakan berat; kalau codec tidak
        // sanggup, turun ke batas atasnya, tidak dipaksa.
        val wanted = 12_000_000
        return when {
            range.contains(wanted) -> wanted
            wanted > range.upper -> range.upper
            else -> range.lower
        }
    }
}
