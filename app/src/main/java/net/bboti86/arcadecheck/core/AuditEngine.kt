package net.bboti86.arcadecheck.core

import net.bboti86.arcadecheck.data.*
import java.io.File

class AuditEngine(private val zipReader: ZipHeaderReader) {

    fun auditGame(game: Game, romDirectory: File): AuditResult {
        // Most arcade ZIPs are named after the game
        val zipFile = File(romDirectory, "${game.name}.zip")
        if (!zipFile.exists()) {
            return AuditResult(game, game.roms.map { RomAuditResult(it, AuditStatus.MISSING) })
        }

        val zipEntries = try {
            zipReader.getEntries(zipFile).associateBy { it.name }
        } catch (e: Exception) {
            return AuditResult(game, game.roms.map { RomAuditResult(it, AuditStatus.BAD_DUMP) })
        }

        val romResults = game.roms.map { rom ->
            val entry = zipEntries[rom.name]
            when {
                entry == null -> RomAuditResult(rom, AuditStatus.MISSING)
                entry.crc32.toString(16).lowercase().padStart(8, '0') == rom.crc.lowercase().padStart(8, '0') -> 
                    RomAuditResult(rom, AuditStatus.VALID, entry.crc32.toString(16))
                else -> RomAuditResult(rom, AuditStatus.BAD_DUMP, entry.crc32.toString(16))
            }
        }

        return AuditResult(game, romResults)
    }
}
