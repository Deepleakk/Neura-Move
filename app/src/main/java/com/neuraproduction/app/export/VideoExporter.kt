package com.neuraproduction.app.export

import android.content.Context
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.os.SystemClock
import android.util.Log
import android.view.Surface
import com.neuraproduction.app.core.Clip
import com.neuraproduction.app.effect.ActiveEffect
import com.neuraproduction.app.render.EglWindowSurface
import com.neuraproduction.app.render.SceneComposer
import java.io.File

/**
 * Draws frames straight into a hardware encoder and writes a real video file.
 *
 * Why surface input: the frames never travel through the CPU. The graphics chip
 * draws into a buffer the encoder reads directly, which is the fastest path this
 * phone has and the same path a real export will use.
 *
 * Why frames are pushed as fast as the phone allows: the file's timeline comes
 * from the timestamp attached to each frame, not from wall clock time, so an
 * export can finish faster than the video is long. Measuring that wall clock time
 * is the whole point of the speed test.
 */
class VideoExporter(
    private val target: ExportTarget,
    private val durationMs: Int,
    private val effects: List<ActiveEffect> = emptyList(),
    private val context: Context? = null,
    private val clip: Clip? = null,
) {

    fun run(output: File, onProgress: (sent: Int, total: Int) -> Unit = { _, _ -> }): EncodeReport {
        val frameCount = ((durationMs.toLong() * target.frameRate) / 1000L).toInt().coerceAtLeast(1)
        val frameIntervalNs = 1_000_000_000L / target.frameRate
        val frameIntervalUs = 1_000_000L / target.frameRate

        var encoder: MediaCodec? = null
        var inputSurface: Surface? = null
        var muxer: MediaMuxer? = null
        var renderSurface: EglWindowSurface? = null
        var retriever: MediaMetadataRetriever? = null
        val composer = SceneComposer()

        try {
            val format = MediaFormat.createVideoFormat(target.mime, target.width, target.height).apply {
                setInteger(
                    MediaFormat.KEY_COLOR_FORMAT,
                    MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface
                )
                setInteger(MediaFormat.KEY_BIT_RATE, target.bitrate)
                setInteger(MediaFormat.KEY_FRAME_RATE, target.frameRate)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, KEYFRAME_SECONDS)
            }

            val enc = if (target.codecName.isEmpty()) {
                MediaCodec.createEncoderByType(target.mime)
            } else {
                MediaCodec.createByCodecName(target.codecName)
            }
            encoder = enc
            enc.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)

            val surface = enc.createInputSurface()
            inputSurface = surface
            enc.start()

            val mux = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = mux

            val egl = EglWindowSurface(surface)
            renderSurface = egl
            // Same order the preview uses: connect the surface, then build the
            // shaders that will draw into it.
            egl.connect()
            egl.makeCurrent()

            // The clip is read on this thread, which is the thread that draws: no frame
            // queue and no second decoder to keep in step with the encoder.
            retriever = clip?.let { c ->
                context?.let { ctx ->
                    runCatching {
                        MediaMetadataRetriever().apply { setDataSource(ctx, Clip.uri(c)) }
                    }.getOrNull()
                }
            }

            composer.apply(effects)
            composer.create()
            // The export surface is exactly the picture, so the grey frame around it
            // can never appear in the file.
            composer.resize(target.width, target.height, target.width, target.height)
            check(composer.sceneReady) { "the scene shaders did not compile, see logcat tag NeuraScene" }

            val info = MediaCodec.BufferInfo()
            var track = -1
            var muxerStarted = false
            var framesEncoded = 0
            var dropped = 0
            var lastPtsUs = -1L

            fun drain(endOfStream: Boolean) {
                var stalls = 0
                while (true) {
                    val index = enc.dequeueOutputBuffer(info, DRAIN_TIMEOUT_US)
                    if (index == MediaCodec.INFO_TRY_AGAIN_LATER) {
                        if (!endOfStream) return
                        stalls++
                        check(stalls < MAX_DRAIN_STALLS) {
                            "the encoder stopped answering while finishing the file"
                        }
                        continue
                    }
                    if (index == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        check(!muxerStarted) { "the encoder changed format after the file was opened" }
                        track = mux.addTrack(enc.outputFormat)
                        mux.start()
                        muxerStarted = true
                        continue
                    }
                    if (index < 0) continue

                    val buffer = enc.getOutputBuffer(index)
                    if (info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG != 0) info.size = 0
                    if (info.size > 0 && muxerStarted && buffer != null) {
                        buffer.position(info.offset)
                        buffer.limit(info.offset + info.size)
                        mux.writeSampleData(track, buffer, info)
                    }
                    if (info.size > 0) {
                        framesEncoded++
                        if (lastPtsUs >= 0L) {
                            val gap = info.presentationTimeUs - lastPtsUs
                            if (gap > frameIntervalUs * 3 / 2) {
                                dropped += (gap / frameIntervalUs).toInt() - 1
                            }
                        }
                        lastPtsUs = info.presentationTimeUs
                    }
                    enc.releaseOutputBuffer(index, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }

            val startNs = SystemClock.elapsedRealtimeNanos()
            var firstFrameMs = -1L

            for (frame in 0 until frameCount) {
                val frameMs = frame * 1000L / target.frameRate
                // Exactly the frame the timeline is showing, so the file matches the
                // preview instead of quietly falling back to the test pattern.
                retriever?.let { r ->
                    runCatching {
                        r.getFrameAtTime(
                            frameMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST
                        )
                    }.getOrNull()?.let { composer.offerVideoFrame(it) }
                }
                composer.drawFrame(frameMs)
                egl.setPresentationTime(frame * frameIntervalNs)
                if (!egl.swap()) throw IllegalStateException("eglSwapBuffers failed at frame $frame")

                drain(false)

                if (firstFrameMs < 0L && framesEncoded > 0) {
                    firstFrameMs = (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L
                }
                onProgress(frame + 1, frameCount)
            }
            val encodeMs = (SystemClock.elapsedRealtimeNanos() - startNs) / 1_000_000L

            val finishStartNs = SystemClock.elapsedRealtimeNanos()
            enc.signalEndOfInputStream()
            drain(true)
            check(framesEncoded > 0) { "the encoder wrote no frames at all" }
            mux.stop()
            val finishMs = (SystemClock.elapsedRealtimeNanos() - finishStartNs) / 1_000_000L

            Log.i(
                TAG,
                "encoded $framesEncoded frames in ${encodeMs + finishMs} ms" +
                    " with " + (enc.name ?: target.codecName)
            )

            return EncodeReport(
                codecName = enc.name ?: target.codecName,
                mime = target.mime,
                width = target.width,
                height = target.height,
                frameRate = target.frameRate,
                bitrate = target.bitrate,
                framesSent = frameCount,
                framesEncoded = framesEncoded,
                encodeMs = encodeMs,
                finishMs = finishMs,
                firstFrameMs = if (firstFrameMs < 0L) encodeMs else firstFrameMs,
                droppedFrames = dropped,
                outputPath = output.absolutePath,
                outputBytes = output.length(),
            )
        } catch (e: Exception) {
            runCatching { output.delete() }
            if (e is MediaCodec.CodecException) {
                throw IllegalStateException(
                    "encoder failed: " + e.diagnosticInfo + " (code " + e.errorCode + ")", e
                )
            }
            throw e
        } finally {
            runCatching { retriever?.release() }
            runCatching { composer.release() }
            runCatching { renderSurface?.release() }
            runCatching { inputSurface?.release() }
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching { muxer?.release() }
        }
    }

    private companion object {
        const val TAG = "NeuraExport"

        // One keyframe per second: seekable preview without paying for keyframes
        // the export does not need.
        const val KEYFRAME_SECONDS = 1

        const val DRAIN_TIMEOUT_US = 10_000L

        // 500 empty polls at 10 ms each is five seconds with no frame at all,
        // which means the encoder is stuck rather than slow.
        const val MAX_DRAIN_STALLS = 500
    }
}
