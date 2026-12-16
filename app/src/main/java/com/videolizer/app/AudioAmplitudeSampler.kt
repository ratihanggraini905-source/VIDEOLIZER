package com.videolizer.app

import android.content.Context
import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Build
import android.net.Uri
import java.nio.ByteOrder
import kotlin.math.sqrt

/** Decodes the selected audio and stores real PCM RMS levels in 100 ms buckets. */
object AudioAmplitudeSampler {
    fun sample(context: Context, uri: Uri): FloatArray {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        var codecStarted = false
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrack = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val candidate = extractor.getTrackFormat(i)
                if (candidate.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { audioTrack = i; format = candidate; break }
            }
            require(audioTrack >= 0) { "Audio tidak memiliki track yang dapat dibaca." }
            val audioFormat = format ?: throw IllegalArgumentException("Format audio tidak dapat dibaca.")
            extractor.selectTrack(audioTrack)
            codec = MediaCodec.createDecoderByType(audioFormat.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(audioFormat, null, null, 0)
            codec.start()
            codecStarted = true
            val info = MediaCodec.BufferInfo()
            val bucketValues = HashMap<Int, Float>()
            var inputDone = false
            var outputDone = false
            var outputFormat = audioFormat
            var loops = 0
            while (!outputDone && loops++ < 2_000_000) {
                if (!inputDone) {
                    val inputIndex = codec.dequeueInputBuffer(10_000L)
                    if (inputIndex >= 0) {
                        val input = codec.getInputBuffer(inputIndex) ?: throw IllegalStateException("Buffer audio tidak tersedia.")
                        val size = extractor.readSampleData(input, 0)
                        if (size < 0) {
                            codec.queueInputBuffer(inputIndex, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inputIndex, 0, size, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }
                val outputIndex = codec.dequeueOutputBuffer(info, 10_000L)
                when {
                    outputIndex >= 0 -> {
                        if (info.size > 0) {
                            val output = codec.getOutputBuffer(outputIndex)
                            if (output != null) {
                                output.position(info.offset)
                                output.limit(info.offset + info.size)
                                val pcm = output.slice().order(ByteOrder.LITTLE_ENDIAN)
                                val encoding = if (outputFormat.containsKey(MediaFormat.KEY_PCM_ENCODING)) outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING) else AudioFormat.ENCODING_PCM_16BIT
                                var sumSquares = 0.0
                                var count = 0
                                when (encoding) {
                                    AudioFormat.ENCODING_PCM_FLOAT -> {
                                        while (pcm.remaining() >= 4) {
                                            val v = pcm.float.toDouble().coerceIn(-1.0, 1.0)
                                            sumSquares += v * v
                                            count++
                                        }
                                    }
                                    AudioFormat.ENCODING_PCM_8BIT -> {
                                        while (pcm.remaining() >= 1) {
                                            val v = ((pcm.get().toInt() and 0xFF) - 128) / 128.0
                                            sumSquares += v * v
                                            count++
                                        }
                                    }
                                    AudioFormat.ENCODING_PCM_16BIT -> {
                                        while (pcm.remaining() >= 2) {
                                            val v = pcm.short.toDouble() / 32768.0
                                            sumSquares += v * v
                                            count++
                                        }
                                    }
                                    else -> {
                                        if (Build.VERSION.SDK_INT >= 31 && encoding == AudioFormat.ENCODING_PCM_24BIT_PACKED) {
                                            while (pcm.remaining() >= 3) {
                                                val b0 = pcm.get().toInt() and 0xFF
                                                val b1 = pcm.get().toInt() and 0xFF
                                                val b2 = pcm.get().toInt()
                                                val signed = (b2 shl 16) or (b1 shl 8) or b0
                                                val v = (if ((signed and 0x800000) != 0) signed or -0x1000000 else signed) / 8388608.0
                                                sumSquares += v * v
                                                count++
                                            }
                                        } else if (Build.VERSION.SDK_INT >= 31 && encoding == AudioFormat.ENCODING_PCM_32BIT) {
                                            while (pcm.remaining() >= 4) {
                                                val v = pcm.int.toDouble() / 2147483648.0
                                                sumSquares += v * v
                                                count++
                                            }
                                        } else {
                                            throw IllegalArgumentException("Format PCM keluaran decoder tidak didukung: $encoding")
                                        }
                                    }
                                }
                                if (count > 0) {
                                    val rms = sqrt(sumSquares / count.toDouble()).toFloat()
                                    val normalized = (rms * 2.2f).coerceIn(0f, 1f)
                                    val bucket = (info.presentationTimeUs / 100_000L).toInt().coerceAtLeast(0)
                                    bucketValues[bucket] = maxOf(bucketValues[bucket] ?: 0f, normalized)
                                }
                            }
                        }
                        if ((info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) outputDone = true
                        codec.releaseOutputBuffer(outputIndex, false)
                    }
                    outputIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> outputFormat = codec.outputFormat
                }
            }
            check(outputDone) { "Pembacaan audio terlalu lama atau tidak selesai." }
            val last = bucketValues.keys.maxOrNull() ?: 0
            return FloatArray(last + 1) { bucketValues[it] ?: 0f }
        } finally {
            if (codecStarted) runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }
}