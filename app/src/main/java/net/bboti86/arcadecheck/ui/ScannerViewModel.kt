package net.bboti86.arcadecheck.ui

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import android.app.Application
import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.os.Environment
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.bboti86.arcadecheck.core.AuditEngine
import net.bboti86.arcadecheck.core.ZipHeaderReader
import net.bboti86.arcadecheck.data.*
import java.io.File

data class ScannerState(
    val isScanning: Boolean = false,
    val progress: Float = 0f,
    val currentFileName: String = "",
    val results: List<AuditResult> = emptyList(),
    val datProfile: DatProfile? = null,
    val error: String? = null,
    val isDownloading: Boolean = false,
    val downloadProgress: Float = 0f,
    val romPath: String = ""
)

class ScannerViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = application.getSharedPreferences("arcade_check", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(
        ScannerState(
            romPath = prefs.getString("rom_path", null) ?: Environment.getExternalStorageDirectory().absolutePath
        )
    )
    val state: StateFlow<ScannerState> = _state

    private val zipReader = ZipHeaderReader()
    private val auditEngine = AuditEngine(zipReader)
    private val datParser = DatParser()

    private var scanJob: Job? = null

    fun loadDat(file: File) {
        viewModelScope.launch {
            try {
                val profile = withContext(Dispatchers.IO) {
                    file.inputStream().use { datParser.parse(it) }
                }
                _state.value = _state.value.copy(datProfile = profile, error = null)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = "Failed to parse DAT: ${e.message}")
            }
        }
    }

    fun loadDat(uri: Uri, contentResolver: ContentResolver) {
        viewModelScope.launch {
            try {
                val profile = withContext(Dispatchers.IO) {
                    contentResolver.openInputStream(uri)?.use { datParser.parse(it) }
                        ?: throw Exception("Could not open stream from URI")
                }
                _state.value = _state.value.copy(datProfile = profile, error = null)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = "Failed to parse DAT: ${e.message}")
            }
        }
    }

    fun downloadDat(url: String, targetFile: File, force: Boolean = false) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isDownloading = true, downloadProgress = 0f, error = null)
            try {
                withContext(Dispatchers.IO) {
                    val connection = java.net.URL(url).openConnection() as java.net.HttpURLConnection
                    
                    if (!force && targetFile.exists()) {
                        connection.ifModifiedSince = targetFile.lastModified()
                    }
                    
                    connection.connect()
                    
                    if (connection.responseCode == java.net.HttpURLConnection.HTTP_NOT_MODIFIED) {
                        // Already have the latest version
                        return@withContext
                    }

                    if (connection.responseCode != java.net.HttpURLConnection.HTTP_OK) {
                        throw Exception("Server returned HTTP ${connection.responseCode}")
                    }

                    val fileLength = connection.contentLength
                    val input = connection.inputStream
                    val output = targetFile.outputStream()
                    
                    val data = ByteArray(8192)
                    var total = 0L
                    var count: Int
                    while (input.read(data).also { count = it } != -1) {
                        total += count
                        if (fileLength > 0) {
                            withContext(Dispatchers.Main) {
                                _state.value = _state.value.copy(downloadProgress = total.toFloat() / fileLength)
                            }
                        }
                        output.write(data, 0, count)
                    }
                    output.flush()
                    output.close()
                    input.close()
                    
                    // Update file timestamp to match server if provided
                    val lastModified = connection.lastModified
                    if (lastModified != 0L) {
                        targetFile.setLastModified(lastModified)
                    }
                }
                loadDat(targetFile)
            } catch (e: Exception) {
                _state.value = _state.value.copy(error = "Update failed: ${e.message}")
            } finally {
                _state.value = _state.value.copy(isDownloading = false)
            }
        }
    }

    fun startScan(romDirectory: File) {
        val profile = _state.value.datProfile ?: return
        
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _state.value = _state.value.copy(isScanning = true, progress = 0f, results = emptyList())
            
            val totalGames = profile.games.size
            val results = mutableListOf<AuditResult>()
            
            withContext(Dispatchers.IO) {
                profile.games.forEachIndexed { index, game ->
                    _state.value = _state.value.copy(
                        progress = index.toFloat() / totalGames,
                        currentFileName = game.name
                    )
                    
                    val result = auditEngine.auditGame(game, romDirectory)
                    results.add(result)
                }
            }
            
            _state.value = _state.value.copy(
                isScanning = false,
                progress = 1f,
                results = results
            )
        }
    }
    
    fun updateRomPath(path: String) {
        prefs.edit().putString("rom_path", path).apply()
        _state.value = _state.value.copy(romPath = path)
    }

    fun cancelScan() {
        scanJob?.cancel()
        _state.value = _state.value.copy(isScanning = false)
    }

    fun archiveBadRoms(romDirectory: File) {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                val archiveDir = File(romDirectory, "_archive")
                if (!archiveDir.exists()) {
                    archiveDir.mkdirs()
                }

                val badResults = _state.value.results.filter { it.status == AuditStatus.BAD_DUMP }
                badResults.forEach { result ->
                    val zipFile = File(romDirectory, "${result.game.name}.zip")
                    if (zipFile.exists()) {
                        val targetFile = File(archiveDir, zipFile.name)
                        zipFile.renameTo(targetFile)
                    }
                }
            }
            // Clear results or re-filter? Let's just update the results list in state
            val updatedResults = _state.value.results.map { result ->
                if (result.status == AuditStatus.BAD_DUMP) {
                    // Check if file still exists in main dir
                    val zipFile = File(romDirectory, "${result.game.name}.zip")
                    if (!zipFile.exists()) {
                        return@map result.copy(romResults = result.game.roms.map { RomAuditResult(it, AuditStatus.MISSING) })
                    }
                }
                result
            }
            _state.value = _state.value.copy(results = updatedResults)
        }
    }
}
