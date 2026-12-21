package com.takahashirinta.ncrust.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class Pcm32BufferTest {
    private val converter = Pcm32Buffer()

    @Test fun preservesEverySigned16And24BitValue() {
        val input = ByteBuffer.allocateDirect(16 * 1024).order(ByteOrder.nativeOrder())
        for (bits in listOf(16, 24)) {
            val halfRange = 1 shl (bits - 1)
            var value = -halfRange
            while (value < halfRange) {
                val start = value
                input.clear()
                while (input.hasRemaining()) input.putFloat(value++.toFloat() / halfRange)
                input.flip()
                val bytes = converter.write(input, input.remaining()) { data, size ->
                    var sample = start
                    while (data.hasRemaining()) {
                        val expected = sample++ shl (32 - bits)
                        val actual = data.int
                        if (actual != expected) assertEquals(expected, actual)
                    }
                    size
                }
                assertEquals(input.capacity(), bytes)
                assertFalse(input.hasRemaining())
            }
        }
    }

    @Test fun handlesClippingAndNonFiniteInput() {
        val input = ByteBuffer.allocate(28).order(ByteOrder.nativeOrder())
        for (x in floatArrayOf(-1.2f, -1f, Float.NaN, Float.POSITIVE_INFINITY, 0f, 1f, 2f)) {
            input.putFloat(x)
        }
        input.flip()
        converter.write(input, input.remaining()) { data, count ->
            val expected = intArrayOf(Int.MIN_VALUE, Int.MIN_VALUE, 0, 0, 0, Int.MAX_VALUE, Int.MAX_VALUE)
            expected.forEach { assertEquals(it, data.int) }
            count
        }
    }

    @Test fun advancesOnlyByAcceptedBytesAndRetriesFromTheSameSource() {
        val input = ByteBuffer.allocate(32).order(ByteOrder.nativeOrder())
        for (i in 0 until 8) input.putFloat(i / 8f)
        input.flip()
        input.position(8)
        val readOnly = input.asReadOnlyBuffer()
        for (result in listOf(0, -6, 8)) {
            assertEquals(result, converter.write(readOnly, 16) { data, count ->
                assertEquals(16, count)
                assertEquals(16, data.remaining())
                assertEquals(1 shl 29, data.int)
                result
            })
            assertEquals(if (result > 0) 16 else 8, readOnly.position())
        }
        converter.write(readOnly, 8) { data, count ->
            assertEquals(1 shl 30, data.int)
            count
        }
        assertEquals(24, readOnly.position())
        assertEquals(8, input.position())
        assertEquals(0.25f, input.getFloat(8), 0f)
    }

    @Test fun chunksLargeBuffersAndSkipsEmptyWrites() {
        val input = ByteBuffer.allocateDirect(64 * 1024)
        val written = converter.write(input, input.remaining()) { _, n -> n }
        assertTrue(written in 8 until input.capacity())
        assertEquals(0, written % 8)
        assertEquals(written, input.position())
        assertEquals(0, converter.write(input, 0) { _, _ -> error("unexpected write") })
    }

    @Test fun restrictsVendorFormatToTheVerifiedFirmwareFamily() {
        val model = "Shanling M6 Pro(21)"
        val device = "Shanling_M6Pro_21"
        assertTrue(isM6Pro21(device, model, 25))
        assertFalse(isM6Pro21(device, model, 31))
        assertFalse(isM6Pro21("another_device", model, 25))
        assertFalse(isM6Pro21(device, "Shanling M6 Pro", 25))
    }
}
