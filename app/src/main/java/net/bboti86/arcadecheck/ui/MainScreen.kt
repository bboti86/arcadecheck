package net.bboti86.arcadecheck.ui

import android.os.Environment
import androidx.compose.foundation.clickable
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import net.bboti86.arcadecheck.data.AuditResult
import net.bboti86.arcadecheck.data.AuditStatus
import java.io.File

@Composable
fun MainScreen(viewModel: ScannerViewModel = viewModel()) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    
    val cacheFile = File(context.getExternalFilesDir(null) ?: context.cacheDir, "fbneo_arcade.dat")
    
    // Default URL
    var datUrl by remember { mutableStateOf("https://raw.githubusercontent.com/libretro/FBNeo/master/dats/FinalBurn%20Neo%20(ClrMame%20Pro%20XML%2C%20Arcade%20only).dat") }

    var showFolderPicker by remember { mutableStateOf(false) }
    var showArchiveDialog by remember { mutableStateOf(false) }

    // Load cached DAT on startup if available
    LaunchedEffect(Unit) {
        if (cacheFile.exists()) {
            viewModel.loadDat(cacheFile)
        }
    }

    if (showFolderPicker) {
        FolderPickerDialog(
            initialDir = File(state.romPath).let { if (it.exists()) it else Environment.getExternalStorageDirectory() },
            onDismiss = { showFolderPicker = false },
            onFolderSelected = {
                viewModel.updateRomPath(it.absolutePath)
                showFolderPicker = false
            }
        )
    }

    Row(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        // Left Column: Controls (Scrollable)
        val scrollState = rememberScrollState()
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(scrollState)
                .padding(end = 8.dp)
        ) {
            Text("ArcadeCheck", style = MaterialTheme.typography.headlineSmall)
            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                OutlinedTextField(
                    value = datUrl,
                    onValueChange = { datUrl = it },
                    label = { Text("DAT Source URL") },
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodySmall
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { viewModel.downloadDat(datUrl, cacheFile) },
                    enabled = !state.isDownloading
                ) {
                    Text(if (cacheFile.exists()) "Update" else "Download", style = MaterialTheme.typography.labelSmall)
                }
            }

            if (state.isDownloading) {
                Spacer(modifier = Modifier.height(4.dp))
                LinearProgressIndicator(
                    progress = { state.downloadProgress },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Checking for updates...", style = MaterialTheme.typography.bodySmall)
            }

            state.datProfile?.let { profile ->
                Spacer(modifier = Modifier.height(4.dp))
                Text("Profile: ${profile.header.name}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                Text("Version: ${profile.header.version}", style = MaterialTheme.typography.labelSmall)
            }

            Spacer(modifier = Modifier.height(8.dp))
            HorizontalDivider()
            Spacer(modifier = Modifier.height(8.dp))
            
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                OutlinedTextField(
                    value = state.romPath,
                    onValueChange = { viewModel.updateRomPath(it) },
                    label = { Text("ROM Directory") },
                    modifier = Modifier.weight(1f),
                    textStyle = MaterialTheme.typography.bodySmall,
                    trailingIcon = {
                        TextButton(onClick = { showFolderPicker = true }) {
                            Text("Browse", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                )
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { viewModel.startScan(File(state.romPath)) },
                    enabled = state.datProfile != null && !state.isScanning
                ) {
                    Text("Audit", style = MaterialTheme.typography.labelSmall)
                }
            }
            
            if (state.isScanning) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { state.progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Scanning: ${state.currentFileName}", style = MaterialTheme.typography.bodySmall)
                Button(
                    onClick = { viewModel.cancelScan() },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Cancel")
                }
            }
            
            state.error?.let {
                Spacer(modifier = Modifier.height(8.dp))
                Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }
        }
        
        Spacer(modifier = Modifier.width(16.dp))
        
        // Right Column: Results Summary
        Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
            Text("Audit Results", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(4.dp))
            
            if (state.results.isEmpty()) {
                Text("No results yet. Load a DAT and start a scan.", style = MaterialTheme.typography.bodySmall)
            } else {
                val valid = state.results.count { it.status == AuditStatus.VALID }
                val bad = state.results.count { it.status == AuditStatus.BAD_DUMP }
                
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                        Text("Valid: $valid", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Text("Bad: $bad", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.tertiary)
                        if (bad > 0 && !state.isScanning) {
                            TextButton(onClick = { showArchiveDialog = true }) {
                                Text("Archive Bad", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    Text("Showing only found ROMs", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.secondary)
                }

                if (showArchiveDialog) {
                    AlertDialog(
                        onDismissRequest = { showArchiveDialog = false },
                        title = { Text("Archive Bad ROMs?") },
                        text = { Text("This will move all $bad identified bad ROMs into an '_archive' subfolder. Continue?") },
                        confirmButton = {
                            Button(onClick = { 
                                viewModel.archiveBadRoms(File(state.romPath))
                                showArchiveDialog = false 
                            }) {
                                Text("Archive")
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showArchiveDialog = false }) {
                                Text("Cancel")
                            }
                        }
                    )
                }
                
                Spacer(modifier = Modifier.height(8.dp))
                
                val displayResults = remember(state.results) {
                    state.results
                        .filter { it.status != AuditStatus.MISSING }
                        .sortedByDescending { it.status == AuditStatus.VALID }
                }

                val listState = rememberLazyListState()
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithContent {
                            drawContent()
                            val firstVisibleElementIndex = listState.layoutInfo.visibleItemsInfo.firstOrNull()?.index
                            val totalElements = listState.layoutInfo.totalItemsCount
                            if (firstVisibleElementIndex != null && totalElements > 0) {
                                val scrollbarHeight = size.height * listState.layoutInfo.visibleItemsInfo.size / totalElements
                                val scrollbarOffsetY = size.height * firstVisibleElementIndex / totalElements
                                drawRect(
                                    color = Color.Gray.copy(alpha = 0.5f),
                                    topLeft = Offset(size.width - 4.dp.toPx(), scrollbarOffsetY),
                                    size = Size(4.dp.toPx(), scrollbarHeight)
                                )
                            }
                        }
                ) {
                    items(displayResults) { result ->
                        ResultItem(result)
                    }
                }
            }
        }
    }
}

@Composable
fun FolderPickerDialog(
    initialDir: File,
    onDismiss: () -> Unit,
    onFolderSelected: (File) -> Unit
) {
    var currentDir by remember { mutableStateOf(initialDir) }
    val folders = remember(currentDir) {
        currentDir.listFiles { file -> file.isDirectory }?.toList()?.sortedBy { it.name } ?: emptyList()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Select ROM Folder") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text("Current: ${currentDir.absolutePath}", style = MaterialTheme.typography.labelSmall)
                Spacer(modifier = Modifier.height(4.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 200.dp)) {
                    item {
                        ListItem(
                            headlineContent = { Text(".. (Go Up)") },
                            modifier = Modifier.clickable {
                                currentDir.parentFile?.let { currentDir = it }
                            }
                        )
                    }
                    items(folders) { folder ->
                        ListItem(
                            headlineContent = { Text(folder.name) },
                            modifier = Modifier.clickable { currentDir = folder }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = { onFolderSelected(currentDir) }) {
                Text("Select")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun ResultItem(result: AuditResult) {
    Card(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        colors = CardDefaults.cardColors(
            containerColor = when (result.status) {
                AuditStatus.VALID -> MaterialTheme.colorScheme.primaryContainer
                AuditStatus.MISSING -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.tertiaryContainer
            }
        )
    ) {
        Column(modifier = Modifier.padding(6.dp)) {
            Text(result.game.description.ifEmpty { result.game.name }, style = MaterialTheme.typography.titleSmall)
            Text(
                result.status.name, 
                style = MaterialTheme.typography.labelSmall, 
                color = if (result.status == AuditStatus.VALID) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.tertiary
            )
        }
    }
}
