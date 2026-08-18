package net.bboti86.arcadecheck.core

import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ZipHeaderReaderTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    @Test
    fun testRealZipFromTestData() {
        val zipFile = File("/home/bboti86/Project/ArcadeCheck/test_data/1941.zip")
        if (!zipFile.exists()) {
            println("Skipping test: Real test data not found at ${zipFile.absolutePath}")
            return
        }

        val reader = ZipHeaderReader()
        val result = reader.getEntries(zipFile)

        println("Found ${result.size} entries in 1941.zip")
        result.forEach { 
            println("Entry: ${it.name}, CRC: ${it.crc32.toString(16)}, Size: ${it.size}")
        }
        
        assert(result.isNotEmpty())
    }
}
