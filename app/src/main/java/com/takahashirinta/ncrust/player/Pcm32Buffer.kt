package com.takahashirinta.ncrust.player

import java.nio.ByteBuffer
import java.nio.ByteOrder

// The 201 output expects signed integers. Passing float bit patterns through
// unchanged would produce loud noise. Both formats occupy four bytes per sample.
internal class Pcm32Buffer {
    private val scratch = ByteBuffer.allocateDirect(16 * 1024).order(ByteOrder.nativeOrder())

    fun write(input: ByteBuffer, size: Int, output: (ByteBuffer, Int) -> Int): Int {
        val count = minOf(size, input.remaining(), scratch.capacity())
        require(count >= 0 && count % Float.SIZE_BYTES == 0)
        if (count == 0) return 0

        val start = input.position()
        val src = input.duplicate().order(ByteOrder.nativeOrder())
        scratch.clear()
        repeat(count / Float.SIZE_BYTES) {
            val value = src.float
            // Powers of two preserve every significant bit in 16/24-bit FLAC.
            // JVM float-to-int conversion saturates at the signed endpoints.
            scratch.putInt(if (value.isFinite()) (value * 2147483648f).toInt() else 0)
        }
        scratch.flip()
        val written = output(scratch, count)
        // A non-blocking AudioTrack may accept only a prefix, or nothing.
        if (written > 0) input.position(start + written)
        return written
    }
}

internal fun isM6Pro21(device: String, model: String, sdk: Int): Boolean =
    sdk == 25 && device == "Shanling_M6Pro_21" && model == "Shanling M6 Pro(21)"
