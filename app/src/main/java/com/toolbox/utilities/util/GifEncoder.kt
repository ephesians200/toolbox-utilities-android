package com.toolbox.utilities.util

import android.graphics.Bitmap
import android.graphics.Color
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

/**
 * Minimal animated GIF encoder: quantizes every frame onto a fixed 216-color
 * "web safe" cube (plus a small grayscale ramp) and LZW-encodes each frame.
 * No external dependency – good enough for short utility clips, not photographic fidelity.
 */
class GifEncoder(private val out: OutputStream, private val width: Int, private val height: Int, private val delayCs: Int, private val loop: Boolean = true) {

    private val palette: IntArray = buildPalette()
    private var wroteHeader = false

    private fun buildPalette(): IntArray {
        val colors = mutableListOf<Int>()
        val steps = intArrayOf(0x00, 0x33, 0x66, 0x99, 0xCC, 0xFF)
        for (r in steps) for (g in steps) for (b in steps) colors += Color.rgb(r, g, b)
        for (i in 0..15) { val v = i * 17; colors += Color.rgb(v, v, v) }
        return colors.take(256).toIntArray()
    }

    private fun nearestIndex(color: Int): Int {
        var best = 0; var bestDist = Int.MAX_VALUE
        val r = Color.red(color); val g = Color.green(color); val b = Color.blue(color)
        for (i in palette.indices) {
            val pr = Color.red(palette[i]); val pg = Color.green(palette[i]); val pb = Color.blue(palette[i])
            val d = (r - pr) * (r - pr) + (g - pg) * (g - pg) + (b - pb) * (b - pb)
            if (d < bestDist) { bestDist = d; best = i; if (d == 0) break }
        }
        return best
    }

    private fun writeHeader() {
        out.write("GIF89a".toByteArray())
        writeShort(width); writeShort(height)
        out.write(0xF7); out.write(0); out.write(0) // global color table, 256 entries, bg=0
        palette.forEach { c -> out.write(Color.red(c)); out.write(Color.green(c)); out.write(Color.blue(c)) }
        repeat(256 - palette.size) { out.write(0); out.write(0); out.write(0) }
        if (loop) {
            out.write(0x21); out.write(0xFF); out.write(11)
            out.write("NETSCAPE2.0".toByteArray())
            out.write(3); out.write(1); writeShort(0); out.write(0)
        }
        wroteHeader = true
    }

    private fun writeShort(v: Int) { out.write(v and 0xFF); out.write((v shr 8) and 0xFF) }

    fun addFrame(bmp: Bitmap) {
        if (!wroteHeader) writeHeader()
        val scaled = if (bmp.width != width || bmp.height != height) Bitmap.createScaledBitmap(bmp, width, height, true) else bmp
        val indices = ByteArray(width * height)
        for (y in 0 until height) for (x in 0 until width) indices[y * width + x] = nearestIndex(scaled.getPixel(x, y)).toByte()

        out.write(0x21); out.write(0xF9); out.write(4)
        out.write(0x00) // no transparency / no disposal
        writeShort(delayCs)
        out.write(0); out.write(0)

        out.write(0x2C)
        writeShort(0); writeShort(0); writeShort(width); writeShort(height)
        out.write(0) // no local color table

        val minCodeSize = 8
        out.write(minCodeSize)
        val compressed = LzwEncoder.encode(indices, minCodeSize)
        var i = 0
        while (i < compressed.size) {
            val len = minOf(255, compressed.size - i)
            out.write(len)
            out.write(compressed, i, len)
            i += len
        }
        out.write(0)
    }

    fun finish() { out.write(0x3B); out.flush() }

    companion object {
        /** Convenience: writes a full animated GIF to [file] from a list of bitmaps. */
        fun write(file: File, frames: List<Bitmap>, width: Int, height: Int, delayCs: Int) {
            FileOutputStream(file).use { fos ->
                val enc = GifEncoder(fos, width, height, delayCs)
                frames.forEach { enc.addFrame(it) }
                enc.finish()
            }
        }
    }
}

/** Classic variable-width LZW encoder used by the GIF format. */
private object LzwEncoder {
    fun encode(data: ByteArray, minCodeSize: Int): ByteArray {
        val clearCode = 1 shl minCodeSize
        val endCode = clearCode + 1
        var nextCode = endCode + 1
        var codeSize = minCodeSize + 1
        var dict = HashMap<String, Int>()
        fun resetDict() { dict = HashMap(); for (i in 0 until clearCode) dict[i.toString()] = i; nextCode = endCode + 1; codeSize = minCodeSize + 1 }
        resetDict()

        val outBits = BitWriter()
        outBits.write(clearCode, codeSize)
        var w = ""
        for (byte in data) {
            val k = (byte.toInt() and 0xFF).toString()
            val wk = if (w.isEmpty()) k else "$w,$k"
            if (dict.containsKey(wk)) { w = wk } else {
                outBits.write(dict[w] ?: clearCode, codeSize)
                if (nextCode < 4096) {
                    dict[wk] = nextCode; nextCode++
                    if (nextCode > (1 shl codeSize) && codeSize < 12) codeSize++
                } else { outBits.write(clearCode, codeSize); resetDict() }
                w = k
            }
        }
        if (w.isNotEmpty()) outBits.write(dict[w] ?: clearCode, codeSize)
        outBits.write(endCode, codeSize)
        return outBits.toByteArray()
    }

    private class BitWriter {
        private val bytes = ArrayList<Byte>()
        private var current = 0
        private var bitsFilled = 0
        fun write(code: Int, size: Int) {
            var remainingBits = size
            var value = code
            while (remainingBits > 0) {
                val take = minOf(8 - bitsFilled, remainingBits)
                val mask = (1 shl take) - 1
                current = current or ((value and mask) shl bitsFilled)
                bitsFilled += take
                value = value ushr take
                remainingBits -= take
                if (bitsFilled == 8) { bytes.add(current.toByte()); current = 0; bitsFilled = 0 }
            }
        }
        fun toByteArray(): ByteArray { if (bitsFilled > 0) { bytes.add(current.toByte()); current = 0; bitsFilled = 0 }; return bytes.toByteArray() }
    }
}
