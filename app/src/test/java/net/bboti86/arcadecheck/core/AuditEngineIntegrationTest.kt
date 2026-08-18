package net.bboti86.arcadecheck.core

import net.bboti86.arcadecheck.data.AuditStatus
import net.bboti86.arcadecheck.data.DatParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.io.FileInputStream

class AuditEngineIntegrationTest {

    @Test
    fun testAuditRealRom() {
        val datFile = File("/home/bboti86/Project/ArcadeCheck/test_data/FinalBurn Neo (ClrMame Pro XML, Arcade only).dat")
        val romDir = File("/home/bboti86/Project/ArcadeCheck/test_data")
        
        if (!datFile.exists()) {
            println("Skipping test: DAT file not found")
            return
        }

        val parser = DatParser()
        val profile = FileInputStream(datFile).use { parser.parse(it) }
        
        val zipReader = ZipHeaderReader()
        val engine = AuditEngine(zipReader)

        // Test 1941
        val game1941 = profile.games.find { it.name == "1941" }
        if (game1941 != null) {
            val result = engine.auditGame(game1941, romDir)
            println("Audit result for 1941: ${result.status}")
            result.romResults.forEach { 
                println("  Rom: ${it.rom.name}, Status: ${it.status}, Actual CRC: ${it.actualCrc}")
            }
        } else {
            println("Game 1941 not found in DAT")
        }
    }
}
