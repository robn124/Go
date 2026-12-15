package com.example.data

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

object WavUtils {

    private const val DEFAULT_MAX_CHUNK_CHARS = 850

    fun splitTextIntoChunks(
        text: String,
        maxChunkLength: Int = DEFAULT_MAX_CHUNK_CHARS,
    ): List<String> {
        val normalized = text.trim()
        if (normalized.isEmpty()) return emptyList()
        if (normalized.length <= maxChunkLength) return listOf(normalized)

        val chunks = mutableListOf<String>()
        var start = 0
        while (start < normalized.length) {
            val remaining = normalized.length - start
            if (remaining <= maxChunkLength) {
                chunks.add(normalized.substring(start).trim())
                break
            }

            val windowEnd = (start + maxChunkLength).coerceAtMost(normalized.length)
            val slice = normalized.substring(start, windowEnd)

            // Prefer splitting at paragraph, sentence punctuation, comma, or whitespace
            val breakOffset = listOf('\n', '۔', '.', '!', '؟', '?', '؛', ';', '،', ',')
                .map { delimiter -> slice.lastIndexOf(delimiter) }
                .filter { idx -> idx >= maxChunkLength / 3 }
                .maxOrNull()
                ?.let { it + 1 }
                ?: slice.lastIndexOf(' ').takeIf { it >= maxChunkLength / 3 }?.let { it + 1 }
                ?: maxChunkLength

            val piece = normalized.substring(start, start + breakOffset).trim()
            if (piece.isNotEmpty()) {
                chunks.add(piece)
            }
            start += breakOffset
            while (start < normalized.length && normalized[start].isWhitespace()) {
                start++
            }
        }
        return chunks
    }

    fun mergeWavFiles(wavChunks: List<ByteArray>): ByteArray {
        require(wavChunks.isNotEmpty()) { "Cannot merge empty audio chunk list." }
        if (wavChunks.size == 1) return wavChunks.first()

        val firstWav = wavChunks.first()
        val firstDataInfo = findDataChunk(firstWav) ?: return firstWav
        val headerPrefixLength = firstDataInfo.dataOffset
        val headerBytes = firstWav.copyOf(headerPrefixLength)

        val pcmStream = ByteArrayOutputStream()
        for (chunk in wavChunks) {
            val info = findDataChunk(chunk)
            if (info != null && info.dataLength > 0) {
                val safeLen = info.dataLength.coerceAtMost(chunk.size - info.dataOffset)
                if (safeLen > 0) {
                    pcmStream.write(chunk, info.dataOffset, safeLen)
                }
            } else if (chunk.size > 44) {
                pcmStream.write(chunk, 44, chunk.size - 44)
            }
        }

        val combinedPcm = pcmStream.toByteArray()
        val totalDataSize = combinedPcm.size
        val riffChunkSize = (headerPrefixLength - 8) + totalDataSize

        // Update RIFF chunk size (bytes 4..7) and data subchunk size (bytes dataSizeOffset..+3)
        putLittleEndianInt(headerBytes, 4, riffChunkSize)
        putLittleEndianInt(headerBytes, firstDataInfo.sizeFieldOffset, totalDataSize)

        return ByteArrayOutputStream(headerBytes.size + combinedPcm.size).apply {
            write(headerBytes)
            write(combinedPcm)
        }.toByteArray()
    }

    private data class DataChunkInfo(
        val sizeFieldOffset: Int,
        val dataOffset: Int,
        val dataLength: Int,
    )

    private fun findDataChunk(wav: ByteArray): DataChunkInfo? {
        if (wav.size < 44) return null
        // Verify "RIFF" and "WAVE"
        if (wav[0] != 'R'.code.toByte() ||
            wav[1] != 'I'.code.toByte() ||
            wav[2] != 'F'.code.toByte() ||
            wav[3] != 'F'.code.toByte()
        ) {
            return null
        }

        var offset = 12
        while (offset + 8 <= wav.size) {
            val isData = wav[offset] == 'd'.code.toByte() &&
                wav[offset + 1] == 'a'.code.toByte() &&
                wav[offset + 2] == 't'.code.toByte() &&
                wav[offset + 3] == 'a'.code.toByte()
            val subchunkSize = readLittleEndianInt(wav, offset + 4)
            if (isData) {
                return DataChunkInfo(
                    sizeFieldOffset = offset + 4,
                    dataOffset = offset + 8,
                    dataLength = subchunkSize,
                )
            }
            if (subchunkSize < 0) break
            offset += 8 + subchunkSize
            if (subchunkSize % 2 == 1) offset += 1
        }
        return null
    }

    private fun readLittleEndianInt(bytes: ByteArray, offset: Int): Int =
        ByteBuffer.wrap(bytes, offset, 4).order(ByteOrder.LITTLE_ENDIAN).int

    private fun putLittleEndianInt(bytes: ByteArray, offset: Int, value: Int) {
        val encoded = ByteBuffer.allocate(4).order(ByteOrder.LITTLE_ENDIAN).putInt(value).array()
        System.arraycopy(encoded, 0, bytes, offset, 4)
    }
}
