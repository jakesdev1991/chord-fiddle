package com.jacob.chordfiddle

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class DecodedAudio(val pcm: FloatArray, val sampleRate: Int, val durationSec: Double)

/** Growable short buffer — avoids boxing millions of Short objects. */
private class ShortBuffer {
    private var data = ShortArray(1 shl 20)
    var size = 0
        private set

    fun add(v: Short) {
        if (size == data.size) data = data.copyOf(data.size * 2)
        data[size++] = v
    }

    fun addAll(src: ShortArray, count: Int) {
        if (size + count > data.size) {
            var cap = data.size
            while (cap < size + count) cap *= 2
            data = data.copyOf(cap)
        }
        src.copyInto(data, size, 0, count)
        size += count
    }

    fun toFloatArray(): FloatArray {
        val out = FloatArray(size)
        for (i in 0 until size) out[i] = data[i] / 32768f
        return out
    }
}

/**
 * Decodes an audio file (MP3, M4A, WAV, ...) to mono float PCM
 * using MediaExtractor + MediaCodec. No external libraries.
 */
object AudioDecoder {

    fun decode(context: Context, uri: Uri): DecodedAudio {
        val extractor = MediaExtractor()
        try {
            extractor.setDataSource(context, uri, null)
            var track = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val f = extractor.getTrackFormat(i)
                val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    track = i
                    format = f
                    break
                }
            }
            require(track >= 0) { "No audio track found in this file" }
            format = format!!
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            val channelCount = format.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            val mime = format.getString(MediaFormat.KEY_MIME)!!
            val durationUs = try {
                format.getLong(MediaFormat.KEY_DURATION)
            } catch (e: Exception) {
                0L
            }

            val codec = MediaCodec.createDecoderByType(mime)
            try {
                codec.configure(format, null, null, 0)
                codec.start()
                extractor.selectTrack(track)

                val out = ShortBuffer()
                val info = MediaCodec.BufferInfo()
                var inputDone = false
                var outputDone = false
                val tmp = ShortArray(8192)
                while (!outputDone) {
                    if (!inputDone) {
                        val inIndex = codec.dequeueInputBuffer(10_000)
                        if (inIndex >= 0) {
                            val inBuf = codec.getInputBuffer(inIndex)!!
                            val n = extractor.readSampleData(inBuf, 0)
                            if (n < 0) {
                                codec.queueInputBuffer(inIndex, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                                inputDone = true
                            } else {
                                codec.queueInputBuffer(inIndex, 0, n, extractor.sampleTime, 0)
                                extractor.advance()
                            }
                        }
                    }
                    val outIndex = codec.dequeueOutputBuffer(info, 10_000)
                    when {
                        outIndex >= 0 -> {
                            val outBuf = codec.getOutputBuffer(outIndex)!!
                            if (info.size > 0) {
                                val isFloat = try {
                                    val enc = codec.outputFormat.getInteger(MediaFormat.KEY_PCM_ENCODING)
                                    enc == android.media.AudioFormat.ENCODING_PCM_FLOAT
                                } catch (e: Exception) {
                                    false
                                }
                                val bytes = ByteArray(info.size)
                                outBuf.position(info.offset)
                                outBuf.get(bytes)
                                if (isFloat) {
                                    val floats = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asFloatBuffer()
                                    val frames = info.size / 4 / channelCount
                                    for (f in 0 until frames) {
                                        var sum = 0f
                                        for (c in 0 until channelCount) sum += floats.get(f * channelCount + c)
                                        tmp[0] = (sum / channelCount * 32767f).toInt().coerceIn(-32768, 32767).toShort()
                                        out.add(tmp[0])
                                    }
                                } else {
                                    val shorts = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                                    val frames = info.size / 2 / channelCount
                                    for (f in 0 until frames) {
                                        var sum = 0
                                        for (c in 0 until channelCount) sum += shorts.get(f * channelCount + c)
                                        out.add((sum / channelCount).toShort())
                                    }
                                }
                            }
                            codec.releaseOutputBuffer(outIndex, false)
                            if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
                        }
                        outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> { /* ignore */ }
                        outIndex == MediaCodec.INFO_TRY_AGAIN_LATER -> { /* loop */ }
                    }
                }
                val pcm = out.toFloatArray()
                val durationSec = if (durationUs > 0) durationUs / 1_000_000.0 else pcm.size.toDouble() / sampleRate
                return DecodedAudio(pcm, sampleRate, durationSec)
            } finally {
                codec.stop()
                codec.release()
            }
        } finally {
            extractor.release()
        }
    }
}
