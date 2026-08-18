package net.bboti86.arcadecheck.data

data class DatProfile(
    val header: DatHeader,
    val games: List<Game>
)

data class DatHeader(
    val name: String,
    val description: String,
    val version: String,
    val author: String
)

data class Game(
    val name: String,
    val description: String,
    val roms: List<Rom>
)

data class Rom(
    val name: String,
    val size: Long,
    val crc: String // Hex string
)

enum class AuditStatus {
    VALID,
    MISSING,
    BAD_DUMP,
    NOT_FOUND_IN_DAT
}

data class AuditResult(
    val game: Game,
    val romResults: List<RomAuditResult>
) {
    val status: AuditStatus
        get() {
            if (romResults.isEmpty()) return AuditStatus.MISSING
            // If every single ROM is missing, the whole game is missing (likely the ZIP is gone)
            if (romResults.all { it.status == AuditStatus.MISSING }) return AuditStatus.MISSING
            // If some are found but some are missing or wrong, it's a bad dump
            if (romResults.any { it.status == AuditStatus.BAD_DUMP || it.status == AuditStatus.MISSING }) return AuditStatus.BAD_DUMP
            return AuditStatus.VALID
        }
}

data class RomAuditResult(
    val rom: Rom,
    val status: AuditStatus,
    val actualCrc: String? = null
)
