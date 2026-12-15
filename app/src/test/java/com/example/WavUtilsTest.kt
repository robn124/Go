package com.example

import com.example.data.WavUtils
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.ByteBuffer
import java.nio.ByteOrder

class WavUtilsTest {

    @Test
    fun splitTextIntoChunks_splitsOnArabicPunctuationWithinLimit() {
        val sentence1 = "مرحباً بكم في تطبيق صوت، هذا نص تجريبي باللهجة العراقية."
        val sentence2 = "الجو اليوم جميل جداً وهادئ."
        val combined = "$sentence1 $sentence2"

        val chunks = WavUtils.splitTextIntoChunks(combined, maxChunkLength = 65)
        assertEquals(2, chunks.size)
        assertEquals(sentence1, chunks[0])
        assertEquals(sentence2, chunks[1])
    }

    @Test
    fun mergeWavFiles_combinesPcmAndUpdatesRiffSizes() {
        val pcm1 = byteArrayOf(1, 2, 3, 4)
        val pcm2 = byteArrayOf(5, 6, 7, 8, 9, 10)
        val wav1 = buildTestWav(pcm1)
        val wav2 = buildTestWav(pcm2)

        val merged = WavUtils.mergeWavFiles(listOf(wav1, wav2))

        assertEquals(44 + pcm1.size + pcm2.size, merged.size)
        val riffSize = ByteBuffer.wrap(merged, 4, 4).order(ByteOrder.LITTLE_ENDIAN).int
        val dataSize = ByteBuffer.wrap(merged, 40, 4).order(ByteOrder.LITTLE_ENDIAN).int
        assertEquals(36 + pcm1.size + pcm2.size, riffSize)
        assertEquals(pcm1.size + pcm2.size, dataSize)
        assertArrayEquals(pcm1 + pcm2, merged.copyOfRange(44, merged.size))
        assertTrue(String(merged, 0, 4) == "RIFF")
    }

    private fun buildTestWav(pcm: ByteArray): ByteArray {
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray())
        header.putInt(36 + pcm.size)
        header.put("WAVE".toByteArray())
        header.put("fmt ".toByteArray())
        header.putInt(16)
        header.putShort(1) // PCM
        header.putShort(1) // Mono
        header.putInt(24000)
        header.putInt(48000)
        header.putShort(2)
        header.putShort(16)
        header.put("data".toByteArray())
        header.putInt(pcm.size)
        return header.array() + pcm
    }
}
