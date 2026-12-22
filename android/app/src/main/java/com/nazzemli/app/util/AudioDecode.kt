package com.nazzemli.app.util

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteOrder

/** بيحوّل أي صوت بيقدر أندرويد يفكّه (opus/ogg من واتساب، m4a...) لـ WAV أحادي 16 كيلوهرتز */
object AudioDecode {
    fun toWav(src: File, dst: File): File? = runCatching {
        val ex = MediaExtractor().apply { setDataSource(src.absolutePath) }
        val track = (0 until ex.trackCount).first { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true }
        ex.selectTrack(track)
        val fmt = ex.getTrackFormat(track)
        val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
        codec.configure(fmt, null, null, 0); codec.start()
        var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
        var channels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
        val out = RandomAccessFile(dst, "rw").apply { setLength(0); write(ByteArray(44)) }
        var written = 0L
        var acc = 0.0; var accN = 0.0; var phase = 0.0
        val info = MediaCodec.BufferInfo()
        var inDone = false; var outDone = false
        val buf = java.io.ByteArrayOutputStream()
        while (!outDone) {
            if (!inDone) {
                val i = codec.dequeueInputBuffer(10_000)
                if (i >= 0) {
                    val n = ex.readSampleData(codec.getInputBuffer(i)!!, 0)
                    if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                    else { codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                }
            }
            val o = codec.dequeueOutputBuffer(info, 10_000)
            if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                rate = codec.outputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE); channels = codec.outputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else if (o >= 0) {
                val bb = codec.getOutputBuffer(o)!!.order(ByteOrder.LITTLE_ENDIAN)
                bb.position(info.offset); bb.limit(info.offset + info.size)
                val step = rate / 16000.0
                buf.reset()
                while (bb.remaining() >= 2 * channels) {
                    var s = 0.0
                    repeat(channels) { s += bb.short }
                    acc += s / channels; accN++; phase++
                    if (phase >= step) {
                        val v = (acc / accN).toInt().coerceIn(-32768, 32767)
                        buf.write(v and 0xFF); buf.write((v shr 8) and 0xFF)
                        acc = 0.0; accN = 0.0; phase -= step
                    }
                }
                out.write(buf.toByteArray()); written += buf.size()
                codec.releaseOutputBuffer(o, false)
                if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
            }
        }
        codec.stop(); codec.release(); ex.release()
        out.seek(0); out.write(header(written)); out.close()
        dst
    }.getOrNull()

    private fun header(dataLen: Long): ByteArray {
        val b = java.nio.ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        b.put("RIFF".toByteArray()); b.putInt((36 + dataLen).toInt()); b.put("WAVE".toByteArray())
        b.put("fmt ".toByteArray()); b.putInt(16); b.putShort(1); b.putShort(1); b.putInt(16000); b.putInt(32000); b.putShort(2); b.putShort(16)
        b.put("data".toByteArray()); b.putInt(dataLen.toInt())
        return b.array()
    }
}
