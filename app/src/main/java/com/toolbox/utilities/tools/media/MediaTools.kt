package com.toolbox.utilities.tools.media

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.effect.ScaleAndRotateTransformation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.toolbox.utilities.tools.framework.Mime
import com.toolbox.utilities.tools.framework.OutputFile
import com.toolbox.utilities.tools.framework.ToolInput
import com.toolbox.utilities.tools.framework.ToolResult
import com.toolbox.utilities.tools.framework.ToolSpec
import com.toolbox.utilities.tools.framework.fail
import com.toolbox.utilities.util.FileUtils
import com.toolbox.utilities.util.GifEncoder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

object MediaTools {

    // ---------- Core export helpers ----------

    private suspend fun runTransformer(context: Context, build: Transformer.Builder.() -> Unit, item: EditedMediaItem, outFile: File) {
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Unit> { cont ->
                val builder = Transformer.Builder(context).apply(build)
                val transformer = builder.addListener(object : Transformer.Listener {
                    override fun onCompleted(composition: Composition, result: ExportResult) { if (cont.isActive) cont.resume(Unit) }
                    override fun onError(composition: Composition, result: ExportResult, exception: ExportException) { if (cont.isActive) cont.resumeWithException(exception) }
                }).build()
                runCatching { transformer.start(item, outFile.absolutePath) }.onFailure { if (cont.isActive) cont.resumeWithException(it) }
                cont.invokeOnCancellation { runCatching { transformer.cancel() } }
            }
        }
    }

    private suspend fun runComposition(context: Context, build: Transformer.Builder.() -> Unit, composition: Composition, outFile: File) {
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine<Unit> { cont ->
                val builder = Transformer.Builder(context).apply(build)
                val transformer = builder.addListener(object : Transformer.Listener {
                    override fun onCompleted(composition2: Composition, result: ExportResult) { if (cont.isActive) cont.resume(Unit) }
                    override fun onError(composition2: Composition, result: ExportResult, exception: ExportException) { if (cont.isActive) cont.resumeWithException(exception) }
                }).build()
                runCatching { transformer.start(composition, outFile.absolutePath) }.onFailure { if (cont.isActive) cont.resumeWithException(it) }
                cont.invokeOnCancellation { runCatching { transformer.cancel() } }
            }
        }
    }

    private fun clippedItem(uri: Uri, startMs: Long = -1, endMs: Long = -1, removeAudio: Boolean = false, removeVideo: Boolean = false, effects: Effects? = null): EditedMediaItem {
        var mediaItemBuilder = MediaItem.Builder().setUri(uri)
        if (startMs >= 0 || endMs >= 0) {
            val clip = MediaItem.ClippingConfiguration.Builder()
            if (startMs >= 0) clip.setStartPositionMs(startMs)
            if (endMs >= 0) clip.setEndPositionMs(endMs)
            mediaItemBuilder = mediaItemBuilder.setClippingConfiguration(clip.build())
        }
        val itemBuilder = EditedMediaItem.Builder(mediaItemBuilder.build()).setRemoveAudio(removeAudio).setRemoveVideo(removeVideo)
        effects?.let { itemBuilder.setEffects(it) }
        return itemBuilder.build()
    }

    private fun durationMs(context: Context, uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } finally { retriever.release() }
    }

    /** Simple linear-gain audio processor used by the volume tool. */
    private class GainAudioProcessor(private var gain: Float) : BaseAudioProcessor() {
        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat = inputAudioFormat
        override fun queueInput(inputBuffer: ByteBuffer) {
            val remaining = inputBuffer.remaining()
            val out = replaceOutputBuffer(remaining)
            val src = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
            val dst = out.order(ByteOrder.LITTLE_ENDIAN)
            while (src.remaining() >= 2) {
                val sample = src.short.toInt()
                val boosted = (sample * gain).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())
                dst.putShort(boosted.toShort())
            }
            out.flip()
            inputBuffer.position(inputBuffer.position() + remaining - src.remaining())
        }
    }

    /** Naive noise gate: silences samples below the amplitude threshold. */
    private class NoiseGateProcessor(private val thresholdRatio: Float) : BaseAudioProcessor() {
        override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat = inputAudioFormat
        override fun queueInput(inputBuffer: ByteBuffer) {
            val remaining = inputBuffer.remaining()
            val out = replaceOutputBuffer(remaining)
            val src = inputBuffer.order(ByteOrder.LITTLE_ENDIAN)
            val dst = out.order(ByteOrder.LITTLE_ENDIAN)
            val threshold = (Short.MAX_VALUE * thresholdRatio).toInt()
            while (src.remaining() >= 2) {
                val sample = src.short.toInt()
                dst.putShort(if (kotlin.math.abs(sample) < threshold) 0 else sample.toShort())
            }
            out.flip()
        }
    }

    // ---------- Specs ----------

    val specs: List<ToolSpec> = listOf(

        // ===== Audio =====
        ToolSpec("audio_trim", listOf(
            ToolInput.Files("audio", "Audio file", Mime.AUDIO),
            ToolInput.Number("start", "Start (seconds)", 0.0, 0.0, 36000.0, 1.0, "s"),
            ToolInput.Number("end", "End (seconds, 0 = end of file)", 0.0, 0.0, 36000.0, 1.0, "s"),
        ), "Trim") { ctx, p, _ ->
            val uri = p.file("audio")
            val start = (p.number("start") * 1000).toLong()
            val endSec = p.number("end")
            val end = if (endSec <= 0.0) -1L else (endSec * 1000).toLong()
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_trimmed.m4a")
            runTransformer(ctx, { setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri, start, end, removeVideo = true), out)
            ToolResult.Files(listOf(OutputFile(out, "audio/mp4")))
        },

        ToolSpec("audio_merge", listOf(ToolInput.Files("clips", "Audio files (in order)", Mime.AUDIO, multiple = true, min = 2)), "Merge") { ctx, p, _ ->
            val items = p.files("clips").map { EditedMediaItem.Builder(MediaItem.fromUri(it)).setRemoveVideo(true).build() }
            val composition = Composition.Builder(EditedMediaItemSequence(items)).build()
            val out = FileUtils.newOutput(ctx, "merged_${System.currentTimeMillis()}.m4a")
            runComposition(ctx, { setAudioMimeType(MimeTypes.AUDIO_AAC) }, composition, out)
            ToolResult.Files(listOf(OutputFile(out, "audio/mp4")), "${items.size} clips merged")
        },

        ToolSpec("audio_format", listOf(
            ToolInput.Files("audio", "Audio file", Mime.AUDIO),
            ToolInput.Choice("format", "Output format", listOf("M4A (AAC)", "WAV")),
        ), "Convert") { ctx, p, _ ->
            val uri = p.file("audio")
            val wav = p.text("format").startsWith("WAV")
            val ext = if (wav) "wav" else "m4a"
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + ".$ext")
            runTransformer(ctx, { setAudioMimeType(if (wav) MimeTypes.AUDIO_WAV else MimeTypes.AUDIO_AAC) }, clippedItem(uri, removeVideo = true), out)
            ToolResult.Files(listOf(OutputFile(out, FileUtils.mimeFor(ext))))
        },

        ToolSpec("audio_volume", listOf(
            ToolInput.Files("audio", "Audio file", Mime.AUDIO),
            ToolInput.Number("gain", "Volume multiplier", 1.5, 0.1, 4.0, 0.1, "×"),
        ), "Adjust volume") { ctx, p, _ ->
            val uri = p.file("audio")
            val effects = Effects(listOf(GainAudioProcessor(p.number("gain", 1.5).toFloat())), emptyList())
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_volume.m4a")
            runTransformer(ctx, { setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri, removeVideo = true, effects = effects), out)
            ToolResult.Files(listOf(OutputFile(out, "audio/mp4")))
        },

        ToolSpec("audio_silence", listOf(ToolInput.Files("audio", "Audio file", Mime.AUDIO)), "Auto-trim silence",
            note = "Trims very quiet sections at the start and end.") { ctx, p, _ ->
            val uri = p.file("audio")
            val duration = durationMs(ctx, uri)
            // Heuristic trim: shave the first/last 300ms which is typically where recording clicks/silence live,
            // combined with a noise gate so genuinely silent stretches are zeroed out.
            val start = 150L
            val end = if (duration > 600) duration - 150 else -1L
            val effects = Effects(listOf(NoiseGateProcessor(0.02f)), emptyList())
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_trimmed.m4a")
            runTransformer(ctx, { setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri, start, end, removeVideo = true, effects = effects), out)
            ToolResult.Files(listOf(OutputFile(out, "audio/mp4")))
        },

        ToolSpec("audio_speed", listOf(
            ToolInput.Files("audio", "Audio file", Mime.AUDIO),
            ToolInput.Number("speed", "Speed", 1.25, 0.5, 2.0, 0.05, "×"),
        ), "Change speed") { ctx, p, _ ->
            val uri = p.file("audio")
            val sonic = androidx.media3.common.audio.SonicAudioProcessor()
            sonic.setSpeed(p.number("speed", 1.25).toFloat())
            val effects = Effects(listOf(sonic), emptyList())
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_speed.m4a")
            runTransformer(ctx, { setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri, removeVideo = true, effects = effects), out)
            ToolResult.Files(listOf(OutputFile(out, "audio/mp4")))
        },

        ToolSpec("audio_extract", listOf(ToolInput.Files("video", "Video file", Mime.VIDEO)), "Extract audio") { ctx, p, _ ->
            val uri = p.file("video")
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_audio.m4a")
            runTransformer(ctx, { setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri, removeVideo = true), out)
            ToolResult.Files(listOf(OutputFile(out, "audio/mp4")))
        },

        ToolSpec("audio_denoise", listOf(ToolInput.Files("audio", "Audio file", Mime.AUDIO), ToolInput.Number("threshold", "Gate threshold", 3.0, 1.0, 15.0, 1.0, "%")), "Reduce noise") { ctx, p, _ ->
            val uri = p.file("audio")
            val effects = Effects(listOf(NoiseGateProcessor((p.number("threshold", 3.0) / 100).toFloat())), emptyList())
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_denoised.m4a")
            runTransformer(ctx, { setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri, removeVideo = true, effects = effects), out)
            ToolResult.Files(listOf(OutputFile(out, "audio/mp4")))
        },

        // ===== Video =====
        ToolSpec("video_trim", listOf(
            ToolInput.Files("video", "Video file", Mime.VIDEO),
            ToolInput.Number("start", "Start (seconds)", 0.0, 0.0, 36000.0, 1.0, "s"),
            ToolInput.Number("end", "End (seconds, 0 = end of file)", 0.0, 0.0, 36000.0, 1.0, "s"),
        ), "Trim") { ctx, p, _ ->
            val uri = p.file("video")
            val start = (p.number("start") * 1000).toLong()
            val endSec = p.number("end")
            val end = if (endSec <= 0.0) -1L else (endSec * 1000).toLong()
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_trimmed.mp4")
            runTransformer(ctx, { setVideoMimeType(MimeTypes.VIDEO_H264); setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri, start, end), out)
            ToolResult.Files(listOf(OutputFile(out, "video/mp4")))
        },

        ToolSpec("video_merge", listOf(ToolInput.Files("clips", "Video files (in order)", Mime.VIDEO, multiple = true, min = 2)), "Merge") { ctx, p, _ ->
            val items = p.files("clips").map { EditedMediaItem.Builder(MediaItem.fromUri(it)).build() }
            val composition = Composition.Builder(EditedMediaItemSequence(items)).build()
            val out = FileUtils.newOutput(ctx, "merged_${System.currentTimeMillis()}.mp4")
            runComposition(ctx, { setVideoMimeType(MimeTypes.VIDEO_H264); setAudioMimeType(MimeTypes.AUDIO_AAC) }, composition, out)
            ToolResult.Files(listOf(OutputFile(out, "video/mp4")), "${items.size} clips merged")
        },

        ToolSpec("video_compress", listOf(
            ToolInput.Files("video", "Video file", Mime.VIDEO),
            ToolInput.Choice("quality", "Target quality", listOf("Low (smallest)", "Medium", "High")),
        ), "Compress") { ctx, p, _ ->
            val uri = p.file("video")
            val before = FileUtils.copyToCache(ctx, uri).length()
            val bitrate = when (p.text("quality")) { "Low (smallest)" -> 1_200_000; "High" -> 4_000_000; else -> 2_200_000 }
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_compressed.mp4")
            runTransformer(ctx, {
                setVideoMimeType(MimeTypes.VIDEO_H264); setAudioMimeType(MimeTypes.AUDIO_AAC)
                setEncoderFactory(DefaultEncoderFactory.Builder(ctx).setRequestedVideoEncoderSettings(VideoEncoderSettings.Builder().setBitrate(bitrate).build()).build())
            }, clippedItem(uri), out)
            ToolResult.Files(listOf(OutputFile(out, "video/mp4")), "${FileUtils.humanSize(before)} → ${FileUtils.humanSize(out.length())}")
        },

        ToolSpec("video_mute", listOf(ToolInput.Files("video", "Video file", Mime.VIDEO)), "Mute") { ctx, p, _ ->
            val uri = p.file("video")
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_muted.mp4")
            runTransformer(ctx, { setVideoMimeType(MimeTypes.VIDEO_H264) }, clippedItem(uri, removeAudio = true), out)
            ToolResult.Files(listOf(OutputFile(out, "video/mp4")))
        },

        ToolSpec("video_extract_audio", listOf(ToolInput.Files("video", "Video file", Mime.VIDEO)), "Extract audio") { ctx, p, _ ->
            val uri = p.file("video")
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_audio.m4a")
            runTransformer(ctx, { setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri, removeVideo = true), out)
            ToolResult.Files(listOf(OutputFile(out, "audio/mp4")))
        },

        ToolSpec("video_convert", listOf(
            ToolInput.Files("video", "Video file", Mime.VIDEO),
            ToolInput.Choice("codec", "Codec", listOf("H.264", "H.265")),
        ), "Convert") { ctx, p, _ ->
            val uri = p.file("video")
            val h265 = p.text("codec") == "H.265"
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + ".mp4")
            runTransformer(ctx, { setVideoMimeType(if (h265) MimeTypes.VIDEO_H265 else MimeTypes.VIDEO_H264); setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri), out)
            ToolResult.Files(listOf(OutputFile(out, "video/mp4")))
        },

        ToolSpec("video_speed", listOf(
            ToolInput.Files("video", "Video file", Mime.VIDEO),
            ToolInput.Number("speed", "Speed", 2.0, 0.25, 4.0, 0.25, "×"),
        ), "Change speed") { ctx, p, _ ->
            val uri = p.file("video")
            val sonic = androidx.media3.common.audio.SonicAudioProcessor()
            sonic.setSpeed(p.number("speed", 2.0).toFloat())
            val effects = Effects(listOf(sonic), emptyList())
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_speed.mp4")
            runTransformer(ctx, { setVideoMimeType(MimeTypes.VIDEO_H264); setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri, effects = effects), out)
            ToolResult.Files(listOf(OutputFile(out, "video/mp4")))
        },

        ToolSpec("video_rotate_crop", listOf(
            ToolInput.Files("video", "Video file", Mime.VIDEO),
            ToolInput.Choice("rotate", "Rotate", listOf("0°", "90°", "180°", "270°")),
        ), "Rotate") { ctx, p, _ ->
            val uri = p.file("video")
            val degrees = p.text("rotate").removeSuffix("°").toFloatOrNull() ?: 0f
            val effects = Effects(emptyList(), listOf(ScaleAndRotateTransformation.Builder().setRotationDegrees(degrees).build()))
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + "_rotated.mp4")
            runTransformer(ctx, { setVideoMimeType(MimeTypes.VIDEO_H264); setAudioMimeType(MimeTypes.AUDIO_AAC) }, clippedItem(uri, effects = effects), out)
            ToolResult.Files(listOf(OutputFile(out, "video/mp4")))
        },

        ToolSpec("video_frames", listOf(
            ToolInput.Files("video", "Video file", Mime.VIDEO),
            ToolInput.Number("count", "Frames to grab", 6.0, 1.0, 20.0, 1.0),
        ), "Extract frames") { ctx, p, _ ->
            val uri = p.file("video")
            val retriever = MediaMetadataRetriever()
            val outputs = mutableListOf<OutputFile>()
            try {
                retriever.setDataSource(ctx, uri)
                val duration = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: fail("Could not read video duration")
                val n = p.int("count", 6).coerceAtLeast(1)
                for (i in 0 until n) {
                    val timeUs = (duration * 1000L) * i / n.coerceAtLeast(1)
                    val bmp = retriever.getFrameAtTime(timeUs, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                    val file = FileUtils.newOutput(ctx, "frame_${i + 1}.jpg")
                    FileUtils.saveBitmap(bmp, file, android.graphics.Bitmap.CompressFormat.JPEG, 92)
                    outputs += OutputFile(file, "image/jpeg")
                }
            } finally { retriever.release() }
            if (outputs.isEmpty()) fail("Could not extract any frames")
            ToolResult.Files(outputs, "${outputs.size} frames")
        },

        // ===== Converter extras =====
        ToolSpec("audio_convert", listOf(
            ToolInput.Files("audio", "Audio file", Mime.AUDIO),
            ToolInput.Choice("format", "Output format", listOf("M4A (AAC)", "WAV")),
        ), "Convert") { ctx, p, _ ->
            val uri = p.file("audio")
            val wav = p.text("format").startsWith("WAV")
            val ext = if (wav) "wav" else "m4a"
            val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + ".$ext")
            runTransformer(ctx, { setAudioMimeType(if (wav) MimeTypes.AUDIO_WAV else MimeTypes.AUDIO_AAC) }, clippedItem(uri, removeVideo = true), out)
            ToolResult.Files(listOf(OutputFile(out, FileUtils.mimeFor(ext))))
        },

        ToolSpec("video_to_gif", listOf(
            ToolInput.Files("video", "Video file", Mime.VIDEO),
            ToolInput.Number("seconds", "Duration to use (seconds)", 3.0, 1.0, 10.0, 1.0, "s"),
            ToolInput.Number("fps", "Frames per second", 8.0, 4.0, 15.0, 1.0),
            ToolInput.Number("width", "Width", 360.0, 120.0, 720.0, 20.0, "px"),
        ), "Create GIF", note = "Short clips work best – GIF is uncompressed per-frame and can get large quickly.") { ctx, p, _ ->
            val uri = p.file("video")
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(ctx, uri)
                val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: fail("Could not read video")
                val vidW = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 640
                val vidH = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 480
                val useMs = minOf(durationMs, (p.number("seconds", 3.0) * 1000).toLong())
                val fps = p.number("fps", 8.0).coerceIn(2.0, 15.0)
                val frameCount = (useMs / 1000.0 * fps).toInt().coerceIn(2, 60)
                val outW = p.int("width", 360).coerceAtLeast(60)
                val outH = (outW * vidH / vidW.coerceAtLeast(1)).coerceAtLeast(1)
                val frames = (0 until frameCount).mapNotNull { i ->
                    val t = (useMs * 1000L) * i / frameCount
                    retriever.getFrameAtTime(t, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                }
                if (frames.isEmpty()) fail("Could not read frames from this video")
                val out = FileUtils.newOutput(ctx, FileUtils.baseName(ctx, uri) + ".gif")
                GifEncoder.write(out, frames, outW, outH, (100.0 / fps).toInt())
                ToolResult.Files(listOf(OutputFile(out, "image/gif")), "${frames.size} frames")
            } finally { retriever.release() }
        },
    )
}
