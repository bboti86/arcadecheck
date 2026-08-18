package net.bboti86.arcadecheck.core

import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

data class ZipEntryInfo(
    val name: String,
    val crc32: Long,
    val size: Long
)

class ZipHeaderReader {

    fun getEntries(file: File): List<ZipEntryInfo> {
        val raf = RandomAccessFile(file, "r")
        try {
            val eocdOffset = findEOCD(raf)
            if (eocdOffset == -1L) return emptyList()

            raf.seek(eocdOffset + 10)
            val buffer = ByteArray(2)
            raf.readFully(buffer)
            val totalEntries = ByteBuffer.wrap(buffer).order(ByteOrder.LITTLE_ENDIAN).short.toInt() and 0xFFFF

            raf.seek(eocdOffset + 16)
            val offsetBuffer = ByteArray(4)
            raf.readFully(offsetBuffer)
            val cdOffset = ByteBuffer.wrap(offsetBuffer).order(ByteOrder.LITTLE_ENDIAN).int.toLong() and 0xFFFFFFFFL

            raf.seek(cdOffset)
            val entries = mutableListOf<ZipEntryInfo>()
            repeat(totalEntries) {
                val entry = readCentralDirectoryEntry(raf)
                if (entry != null) {
                    entries.add(entry)
                }
            }
            return entries
        } finally {
            raf.close()
        }
    }

    private fun findEOCD(raf: RandomAccessFile): Long {
        val fileLength = raf.length()
        val maxSearch = minOf(fileLength, 65535L + 22L)
        val buffer = ByteArray(minOf(maxSearch, 4096L).toInt())
        
        var pos = fileLength - buffer.size
        while (pos >= fileLength - maxSearch) {
            raf.seek(pos)
            val read = raf.read(buffer)
            for (i in read - 4 downTo 0) {
                if (buffer[i] == 0x50.toByte() && buffer[i+1] == 0x4B.toByte() && 
                    buffer[i+2] == 0x05.toByte() && buffer[i+3] == 0x06.toByte()) {
                    return pos + i
                }
            }
            pos -= (buffer.size - 3)
            if (pos < 0) break
        }
        return -1L
    }

    private fun readCentralDirectoryEntry(raf: RandomAccessFile): ZipEntryInfo? {
        val signatureBuffer = ByteArray(4)
        raf.readFully(signatureBuffer)
        if (ByteBuffer.wrap(signatureBuffer).order(ByteOrder.LITTLE_ENDIAN).int != 0x02014b50) return null

        val header = ByteArray(42)
        raf.readFully(header)
        val wrap = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN)
        
        val crc32 = wrap.getInt(12).toLong() and 0xFFFFFFFFL
        val uncompressedSize = wrap.getInt(20).toLong() and 0xFFFFFFFFL
        val fileNameLength = wrap.getShort(24).toInt() and 0xFFFF
        val extraFieldLength = wrap.getShort(26).toInt() and 0xFFFF
        val fileCommentLength = wrap.getShort(28).toInt() and 0xFFFF

        val nameBuffer = ByteArray(fileNameLength)
        raf.readFully(nameBuffer)
        val name = String(nameBuffer)

        raf.skipBytes(extraFieldLength + fileCommentLength)

        return ZipEntryInfo(name, crc32, uncompressedSize)
    }
}
