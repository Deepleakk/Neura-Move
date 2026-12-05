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
 * Kenapa ini ada: tujuannya MERINGANKAN render di HP tempat app ini jalan, dan tiap HP
 * beda. Dua hal yang dikerjakan di sini: (1) memilih encoder yang benar-benar menerima
 * Surface, karena salah pilih berarti export gagal atau frame hijau, dan (2) menyiapkan
 * angka awal yang masuk akal supaya export tidak jadi bagian yang bikin berat. Probe ini
 * TIDAK membatasi pilihan user; angka yang dilaporkan cuma keterangan, dan yang benar
 * benar mengukur kemampuan HP adalah speed test.
 *
 * Angka yang disarankan dihitung dari ukuran dan fps, lalu dijepit ke rentang yang
 * dilaporkan codec. Slider-nya sendiri bebas: aplikasi tidak memutuskan apa yang
 * boleh diminta user, dan encoder yang benar-benar tidak sanggup akan menolak saat
 * export dimulai (dan speed test menunjukkan hasilnya).
 *
 * Batas yang disengaja: ini probe KEMAMPUAN, bukan benchmark kecepatan. Tidak ada
 * codec yang di-instansiasi di sini, jadi tidak ada klaim "lebih cepat" yang belum
 * diukur.
 */
object DeviceProbe {

    private const val TAG = "NeuraProbe"

    private const val MAX_LONG_EDGE = 1920
    private const val MAX_SHORT_EDGE = 1080

    /**
     * The range the sliders offer: 1 to 120 fps, 1 to 100 Mbps.
     *
     * Why these numbers and not a wider range: past 120 fps and 100 Mbps the export is
     * no longer the thing anybody is waiting for, so a longer track would only make the
     * useful part harder to hit with a thumb. They are the range of the control, not a
     * claim about the device.
     *
     * Why the app still does not cap at what the device reports: a phone is not always
     * right about itself, an encoder sometimes accepts more than its own list claims,
     * and the person using the app decides. What the device reports is shown next to the
     * slider, and what it MEASURED is shown next to that.
     */
    const val SLIDER_MAX_FPS = 120
    const val SLIDER_MAX_BITRATE = 100_000_000

    /**
     * Where a new export starts.
     *
     * Why thirty and not the device maximum: thirty is the usual rate for video, and
     * starting every export at the highest number the hardware lists made each one
     * heavier for no benefit. The slider is right there for anyone who wants more.
     */
    private const val DEFAULT_FPS = 30

    // Urutan preferensi format: AVC dulu (paling aman diputar dan di-edit),
    // HEVC kalau AVC tidak tersedia.
    private val MIME_PREFERENCE = listOf("video/avc", "video/hevc")

    fun run(context: Context): DeviceProfile {
        val device = deviceLines(context)
        val candidates = mutableListOf<String>()
        val sizes = mutableListOf<String>()
        var failure: String? = null

        val plan = runCatching { choosePlan(candidates) }
            .onFailure {
                Log.w(TAG, "probe gagal", it)
                failure = "codec probe failed: " + (it.message ?: it.javaClass.simpleName)
            }
            .getOrNull()

        runCatching { resolutionLines(sizes) }

        if (plan == null && failure == null) {
            failure = "no hardware encoder on this device accepts a Surface input"
        }

        val profile = DeviceProfile(device, candidates, sizes, plan, failure)
        profile.save(context)
        return profile
    }

    /**
     * Rentang fps yang dilaporkan perangkat untuk tiap resolusi yang masuk akal.
     *
     * Kenapa ini ditampilkan: fps maksimum bergantung pada ukuran. 1080p bisa
     * mentok di angka rendah sementara 720p sanggup jauh lebih tinggi, dan itu
     * keputusan user, bukan sesuatu yang boleh disembunyikan di dalam kode.
     */
    private fun resolutionLines(out: MutableList<String>) {
        val probes = listOf(1920 to 1080, 1280 to 720, 854 to 480)
        val infos = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { it.isEncoder }
        for ((w, h) in probes) {
            val best = infos
                .filter { it.supportedTypes.contains("video/avc") || it.supportedTypes.contains("video/hevc") }
                .filter { isHardware(it) }
                .sortedBy { if (it.name.startsWith("c2.")) 0 else 1 }
                .firstOrNull { info ->
                    MIME_PREFERENCE.any { mime ->
                        if (!info.supportedTypes.contains(mime)) return@any false
                        val caps = runCatching { info.getCapabilitiesForType(mime) }.getOrNull()
                            ?: return@any false
                        caps.videoCapabilities.isSizeSupported(w, h)
                    }
                } ?: continue
            val mime = MIME_PREFERENCE.first { it in best.supportedTypes }
            val vc = runCatching { best.getCapabilitiesForType(mime) }.getOrNull()?.videoCapabilities
                ?: continue
            val r = fpsRange(vc, w, h) ?: continue
            out += "$w x $h : ${r.first}-${r.second} fps"
        }
    }

    private fun deviceLines(context: Context): List<String> {
        val lines = mutableListOf<String>()
        lines += "model      : " + Build.MANUFACTURER + " " + Build.MODEL
        lines += "android    : " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")"
        lines += "abi        : " + Build.SUPPORTED_ABIS.joinToString(", ")
        lines += "cpu cores  : " + Runtime.getRuntime().availableProcessors()

        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            lines += "ram total  : " + gb(info.totalMem)
            lines += "ram free   : " + gb(info.availMem)
            lines += "app heap   : " + am.memoryClass + " MB"
        }

        runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
            val ci: ConfigurationInfo = am.deviceConfigurationInfo
            val v = ci.reqGlEsVersion
            lines += "gles       : " + (v shr 16) + "." + (v and 0xffff)
        }

        lines += "sliders    : 1 to " + SLIDER_MAX_FPS + " fps, 1 to " +
            (SLIDER_MAX_BITRATE / 1_000_000) + " Mbps (the app does not cap these)"
        return lines
    }

    private fun gb(bytes: Long): String =
        String.format(Locale.US, "%.1f GB", bytes.toDouble() / (1024 * 1024 * 1024))

    private fun choosePlan(log: MutableList<String>): ExportPlan? {
        data class Candidate(
            val info: MediaCodecInfo,
            val mime: String,
            val hardware: Boolean,
            val surface: Boolean,
            val caps: MediaCodecInfo.CodecCapabilities,
        )

        val candidates = mutableListOf<Candidate>()
        val infos = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos.filter { it.isEncoder }

        for (info in infos) {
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
                    (if (surface) ", surface OK" else ", surface not supported")
            }
        }

        // Hanya hardware + Surface yang boleh dipakai untuk export.
        val usable = candidates.filter { it.hardware && it.surface }
        if (usable.isEmpty()) return null

        // Codec2 (c2.*) diutamakan atas OMX lama: pipeline-nya yang aktif
        // dikembangkan, dan di perangkat ini keduanya sama-sama hardware.
        val pick = usable.sortedWith(
            compareBy(
                { MIME_PREFERENCE.indexOf(it.mime) },
                { if (it.info.name.startsWith("c2.")) 0 else 1 },
                { it.info.name },
            )
        ).first()

        val vc = pick.caps.videoCapabilities
        val size = bestSize(vc) ?: return null
        val range = fpsRange(vc, size.first, size.second)
        val fpsMin = range?.first ?: 24
        // What the codec says it can do. Reported, shown, never enforced.
        val fpsMax = range?.second ?: 30
        val fps = DEFAULT_FPS.coerceIn(fpsMin.coerceAtMost(DEFAULT_FPS), fpsMax.coerceAtLeast(DEFAULT_FPS))
        val bitrate = bestBitrate(vc, size.first, size.second, fps, pick.mime)
        val bitrateMin = vc.bitrateRange.lower
        val bitrateMax = vc.bitrateRange.upper

        val supported = StringBuilder()
        supported.append("size ").append(vc.supportedWidths.lower).append('-')
            .append(vc.supportedWidths.upper).append(" x ")
            .append(vc.supportedHeights.lower).append('-').append(vc.supportedHeights.upper)
        fpsRange(vc, size.first, size.second)?.let {
            supported.append(", fps ").append(it.first).append('-').append(it.second)
                .append(" @ ").append(size.first).append('x').append(size.second)
        }
        supported.append(", bitrate ").append(mbps(vc.bitrateRange.lower)).append('-')
            .append(mbps(vc.bitrateRange.upper)).append(" Mbps")

        val reason = StringBuilder()
        reason.append("hardware, accepts Surface")
        reason.append(", these are suggested values: frame rate starts at ")
        reason.append(DEFAULT_FPS).append(", bitrate is derived from size x frame rate,")
        reason.append(" and the sliders are free to go above what the codec reports")

        return ExportPlan(
            codecName = pick.info.name,
            mime = pick.mime,
            width = size.first,
            height = size.second,
            frameRate = fps,
            bitrate = bitrate,
            fpsMin = fpsMin,
            fpsMax = fpsMax,
            bitrateMin = bitrateMin,
            bitrateMax = bitrateMax,
            supported = supported.toString(),
            reason = reason.toString(),
        )
    }

    /**
     * Hardware atau bukan. MediaCodecInfo.isHardwareAccelerated baru ada di API 29,
     * jadi di bawah itu dipakai pola nama AOSP: encoder software biasanya
     * mengandung "sw" atau berasal dari google/android.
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
        val w = minOf(MAX_LONG_EDGE, vc.supportedWidths.upper)
        val h = minOf(MAX_SHORT_EDGE, vc.supportedHeights.upper)
        val aw = vc.widthAlignment
        val ah = vc.heightAlignment
        val ww = (w / aw) * aw
        val hh = (h / ah) * ah
        return if (ww > 0 && hh > 0 && vc.isSizeSupported(ww, hh)) ww to hh else null
    }

    private fun fpsRange(vc: MediaCodecInfo.VideoCapabilities, w: Int, h: Int): Pair<Int, Int>? {
        val r = runCatching { vc.getSupportedFrameRatesFor(w, h) }.getOrNull() ?: return null
        if (r.upper <= 0) return null
        return r.lower.toInt() to r.upper.toInt()
    }

    private fun bestBitrate(
        vc: MediaCodecInfo.VideoCapabilities,
        w: Int,
        h: Int,
        fps: Int,
        mime: String,
    ): Int {
        // bit per pixel per frame: HEVC lebih efisien dari AVC, jadi angkanya lebih kecil
        val bpp = if (mime == "video/hevc") 0.09 else 0.14
        val target = (w.toDouble() * h * fps * bpp).toLong()
            .coerceAtMost(Int.MAX_VALUE.toLong())
            .toInt()
        val range = vc.bitrateRange
        return target.coerceIn(range.lower, range.upper)
    }

    private fun mbps(bits: Int): String = String.format(Locale.US, "%.1f", bits / 1_000_000.0)
}
