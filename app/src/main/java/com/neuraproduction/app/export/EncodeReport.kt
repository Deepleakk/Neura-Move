package com.neuraproduction.app.export

import android.content.Context
import java.io.File
import java.util.Locale

/**
 * What one timed run through the export path actually measured.
 *
 * Why these numbers and not a single score: one number cannot be checked. Frames
 * sent against frames encoded shows whether the encoder kept up or quietly threw
 * work away, and the first frame time shows how much of the result is startup
 * cost. A score that hides those is a score nobody can trust.
 */
data class EncodeReport(
    val codecName: String,
    val mime: String,
    val width: Int,
    val height: Int,
    val frameRate: Int,
    val bitrate: Int,
    val framesSent: Int,
    val framesEncoded: Int,
    val encodeMs: Long,
    val firstFrameMs: Long,
    val finishMs: Long,
    val droppedFrames: Int,
    val outputPath: String,
    val outputBytes: Long,
) {

    /** Building the frames plus finishing the file. The last frames an encoder
     * holds internally are real work, so they are counted in the speed instead of
     * being hidden in a separate step that looks free. */
    val totalMs: Long
        get() = encodeMs + finishMs

    /** How fast the phone accepted frames. Frames sent, not frames kept: the wall
     * time was spent on all of them, so this is the rate a real export runs at. */
    val achievedFps: Double
        get() = if (totalMs <= 0L) 0.0 else framesSent * 1000.0 / totalMs

    /** Above 1 means faster than the video's own length. Below 1 means an export
     * of a one minute clip takes more than one minute. */
    val realtimeFactor: Double
        get() = if (frameRate <= 0) 0.0 else achievedFps / frameRate

    /** Below 1 means the encoder did not keep every frame it was given. */
    val keptRatio: Double
        get() = if (framesSent <= 0) 0.0 else framesEncoded.toDouble() / framesSent

    fun headline(): String = String.format(
        Locale.US, "%.1f fps, %.2f times realtime", achievedFps, realtimeFactor
    )

    fun toReport(): String = StringBuilder().apply {
        append("SPEED TEST\n")
        append("  result   : ").append(headline()).append('\n')
        append("  encoder  : ").append(codecName).append('\n')
        append("  format   : ").append(mime).append('\n')
        append("  size     : ").append(width).append(" x ").append(height).append('\n')
        append("  fps asked: ").append(frameRate).append('\n')
        append("  bitrate  : ").append(bitrate / 1_000_000).append(" Mbps\n")
        append("\nDETAIL\n")
        append("  frames sent    : ").append(framesSent).append('\n')
        append("  frames encoded : ").append(framesEncoded)
            .append(String.format(Locale.US, " (%.0f%%)", keptRatio * 100)).append('\n')
        append("  total time     : ").append(totalMs).append(" ms\n")
        append("  building frames: ").append(encodeMs).append(" ms\n")
        append("  first frame    : ").append(firstFrameMs).append(" ms\n")
        append("  finish and write: ").append(finishMs).append(" ms\n")
        append("  dropped frames : ").append(droppedFrames).append('\n')
        append("  file           : ").append(outputPath).append('\n')
        append("  file size      : ")
            .append(String.format(Locale.US, "%.1f MB", outputBytes / 1_048_576.0)).append('\n')
        append("\nNOTES\n")
        append("  The test scene is one gradient and one moving shape, so this is the ceiling of\n")
        append("  the export path at these settings, not the speed of a finished project.\n")
        append("  A short run does not show heat. A long export slows down as the phone warms up.\n")
    }.toString()

    fun save(context: Context) {
        runCatching { File(context.filesDir, FILE_NAME).writeText(toReport()) }
    }

    companion object {
        private const val FILE_NAME = "speed-report.txt"

        fun cached(context: Context): String? = runCatching {
            val f = File(context.filesDir, FILE_NAME)
            if (f.exists()) f.readText() else null
        }.getOrNull()
    }
}
