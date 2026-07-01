package com.example.ui

import android.content.Context
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.database.ConversionHistoryItem
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConversionDashboard(viewModel: ConversionViewModel) {
    val context = LocalContext.current
    val history by viewModel.history.collectAsStateWithLifecycle()
    val isConverting by viewModel.isConverting.collectAsStateWithLifecycle()
    val conversionError by viewModel.conversionError.collectAsStateWithLifecycle()
    
    val activePreviewItem by viewModel.activePreviewItem.collectAsStateWithLifecycle()
    val activeTableData by viewModel.activeTableData.collectAsStateWithLifecycle()
    val isEditingEnabled by viewModel.isEditing.collectAsStateWithLifecycle()

    var useAiForTxt by remember { mutableStateOf(false) }
    var editingCell by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var cellEditValue by remember { mutableStateOf("") }
    
    var showAddColDialog by remember { mutableStateOf(false) }
    var newColName by remember { mutableStateOf("") }
    
    var showClearHistoryConfirm by remember { mutableStateOf(false) }

    // Activity launcher for selecting files
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val cursor = context.contentResolver.query(uri, null, null, null, null)
            var displayName = "selected_file.txt"
            var fileSize = 0L
            cursor?.use {
                if (it.moveToFirst()) {
                    val nameIndex = it.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                    val sizeIndex = it.getColumnIndex(android.provider.OpenableColumns.SIZE)
                    if (nameIndex >= 0) displayName = it.getString(nameIndex)
                    if (sizeIndex >= 0) fileSize = it.getLong(sizeIndex)
                }
            }
            val mimeType = context.contentResolver.getType(uri) ?: ""
            viewModel.convertFile(context, uri, displayName, fileSize, mimeType, useAiForTxt)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.GridOn,
                            contentDescription = "Excel Icon",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "File to Excel",
                            fontWeight = FontWeight.Bold,
                            fontFamily = FontFamily.SansSerif
                        )
                    }
                },
                actions = {
                    if (history.isNotEmpty() && activePreviewItem == null) {
                        IconButton(onClick = { showClearHistoryConfirm = true }) {
                            Icon(
                                imageVector = Icons.Default.DeleteSweep,
                                contentDescription = "Clear all conversions history"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp)
                )
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (activePreviewItem == null) {
                // Primary dashboard view
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Modern Hero / Upload Section from Design HTML
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color(0xFFF3EDF7))
                            .border(
                                BorderStroke(
                                    width = 2.dp,
                                    color = Color(0xFF6750A4).copy(alpha = 0.3f)
                                ),
                                shape = RoundedCornerShape(28.dp)
                            )
                            .clickable(enabled = !isConverting) {
                                filePickerLauncher.launch("*/*")
                            }
                            .testTag("upload_dropzone")
                            .padding(vertical = 32.dp, horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            // Icon Container from design HTML
                            Box(
                                modifier = Modifier
                                    .size(64.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Color(0xFFD0BCFF)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Description,
                                    contentDescription = "File Icon",
                                    tint = Color(0xFF6750A4),
                                    modifier = Modifier.size(32.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "Convert New File",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF21005D),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "PDF, CSV, JSON, TXT, or Image to .xlsx",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF49454F),
                                textAlign = TextAlign.Center
                            )
                            Spacer(modifier = Modifier.height(16.dp))
                            // Premium button mimicking Tailwind style
                            Button(
                                onClick = {
                                    if (!isConverting) {
                                        filePickerLauncher.launch("*/*")
                                    }
                                },
                                shape = RoundedCornerShape(24.dp), // rounded-full
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF6750A4),
                                    contentColor = Color.White
                                ),
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                                elevation = ButtonDefaults.buttonElevation(defaultElevation = 2.dp)
                            ) {
                                Text(
                                    text = "Select File",
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 14.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Conversion Control Options
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = Color.White
                        ),
                        border = BorderStroke(1.dp, Color(0xFFCAC4D0).copy(alpha = 0.3f)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Settings,
                                    contentDescription = "Settings Icon",
                                    tint = Color(0xFF6750A4),
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Parsing Settings",
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color(0xFF1D1B20)
                                )
                            }
                            Spacer(modifier = Modifier.height(12.dp))
                            
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { useAiForTxt = !useAiForTxt }
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = useAiForTxt,
                                    onCheckedChange = { useAiForTxt = it },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = Color(0xFF6750A4),
                                        checkmarkColor = Color.White
                                    )
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "AI Text Structuring",
                                        fontWeight = FontWeight.SemiBold,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color(0xFF1D1B20)
                                    )
                                    Text(
                                        text = "Use Gemini AI to extract matrices from messy unformatted plain text logs",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFF49454F)
                                    )
                                }
                            }
                        }
                    }

                    // Progress Indicator overlay / block
                    AnimatedVisibility(
                        visible = isConverting,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(24.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                                Spacer(modifier = Modifier.width(16.dp))
                                Column {
                                    Text(
                                        text = "Converting file...",
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = "Running local parser or contacting Gemini AI...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                    }

                    // Conversion Error Display
                    AnimatedVisibility(
                        visible = conversionError != null,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        if (conversionError != null) {
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 16.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Warning,
                                        contentDescription = "Error icon",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(modifier = Modifier.width(16.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Conversion Failed",
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                        Text(
                                            text = conversionError ?: "",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                    IconButton(onClick = { viewModel.conversionError.value = null }) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Dismiss error",
                                            tint = MaterialTheme.colorScheme.onErrorContainer
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(24.dp))

                    // Conversion History Section Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 4.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "RECENT ACTIVITY",
                            style = MaterialTheme.typography.labelLarge.copy(
                                letterSpacing = 1.sp
                            ),
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF49454F)
                        )
                        Text(
                            text = "${history.size} items",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF6750A4),
                            fontWeight = FontWeight.Medium
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (history.isEmpty()) {
                        // Empty State Graphic
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 16.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = Color.Transparent
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Inbox,
                                    contentDescription = "Empty Box icon",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "No Excel spreadsheets converted yet",
                                    fontWeight = FontWeight.Medium,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Upload a file above to begin conversion",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                                )
                            }
                        }
                    } else {
                        // History list
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            history.forEach { item ->
                                HistoryCard(
                                    item = item,
                                    onView = { viewModel.loadItemForViewing(item) },
                                    onDelete = { viewModel.deleteHistoryItem(item) },
                                    onShare = {
                                        shareExcelFile(context, item.outputFilePath, item.originalFileName)
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Interactive Grid Excel Viewer and Cell Editor overlay
                val previewItem = activePreviewItem!!
                val tableData = activeTableData

                Column(modifier = Modifier.fillMaxSize()) {
                    // Header Bar for editor
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceColorAtElevation(1.dp))
                            .border(width = 1.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Column {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    IconButton(onClick = { viewModel.closeTableViewer() }) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowBack,
                                            contentDescription = "Go back"
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Column {
                                        Text(
                                            text = previewItem.originalFileName,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 16.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Excel Spreadsheet Output",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Medium
                                        )
                                    }
                                }

                                Row {
                                    IconButton(
                                        onClick = {
                                            shareExcelFile(context, previewItem.outputFilePath, previewItem.originalFileName)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Share,
                                            contentDescription = "Share Excel file"
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Stats row + Actions
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                                    Column {
                                        Text(
                                            text = "ROWS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${previewItem.rowCount}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "COLUMNS",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${previewItem.columnCount}",
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "ORIGINAL FORMAT",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = previewItem.fileType,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = getFileTypeColor(previewItem.fileType)
                                        )
                                    }
                                }

                                // Toggle Edit Mode / View Mode
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = if (isEditingEnabled) "Edit Mode" else "View Mode",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Medium,
                                        color = if (isEditingEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Switch(
                                        checked = isEditingEnabled,
                                        onCheckedChange = { viewModel.isEditing.value = it },
                                        modifier = Modifier.scale(0.8f)
                                    )
                                }
                            }
                        }
                    }

                    // Grid Toolbar
                    AnimatedVisibility(
                        visible = isEditingEnabled,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f))
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Button(
                                onClick = { viewModel.addNewRow() },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Row", fontSize = 12.sp)
                            }

                            OutlinedButton(
                                onClick = { showAddColDialog = true },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.height(36.dp)
                            ) {
                                Icon(Icons.Default.PlaylistAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Column", fontSize = 12.sp)
                            }
                        }
                    }

                    // Dual-scroll table grid
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .weight(1f)
                            .background(Color(0xFFF9F9F9))
                    ) {
                        if (tableData != null && tableData.isNotEmpty()) {
                            val maxCols = tableData.maxOf { it.size }
                            
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                LazyColumn(
                                    modifier = Modifier.fillMaxHeight(),
                                    contentPadding = PaddingValues(bottom = 80.dp)
                                ) {
                                    itemsIndexed(tableData) { rIndex, row ->
                                        Row {
                                            // Optional Row Number Index indicator
                                            Box(
                                                modifier = Modifier
                                                    .width(40.dp)
                                                    .height(44.dp)
                                                    .background(Color(0xFFEEEEEE))
                                                    .border(0.5.dp, Color(0xFFCCCCCC))
                                                    .padding(4.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = if (rIndex == 0) "#" else "$rIndex",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.Gray
                                                )
                                            }

                                            for (cIndex in 0 until maxCols) {
                                                val cellValue = row.getOrNull(cIndex) ?: ""
                                                val isHeader = (rIndex == 0)

                                                Box(
                                                    modifier = Modifier
                                                        .width(150.dp)
                                                        .height(44.dp)
                                                        .background(
                                                            if (isHeader) MaterialTheme.colorScheme.primaryContainer
                                                            else if (rIndex % 2 == 0) Color(0xFFF5F8FC)
                                                            else Color.White
                                                        )
                                                        .border(0.5.dp, Color(0xFFD0D0D0))
                                                        .clickable {
                                                            if (isEditingEnabled) {
                                                                editingCell = Pair(rIndex, cIndex)
                                                                cellEditValue = cellValue
                                                            }
                                                        }
                                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                                    contentAlignment = Alignment.CenterStart
                                                ) {
                                                    Text(
                                                        text = cellValue,
                                                        fontSize = if (isHeader) 13.sp else 12.sp,
                                                        fontWeight = if (isHeader) FontWeight.Bold else FontWeight.Normal,
                                                        color = if (isHeader) MaterialTheme.colorScheme.onPrimaryContainer else Color.Black,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator()
                            }
                        }
                    }
                }
            }
        }
    }

    // Cell Edit dialog
    if (editingCell != null) {
        val (rowIdx, colIdx) = editingCell!!
        val isHeader = (rowIdx == 0)
        
        AlertDialog(
            onDismissRequest = { editingCell = null },
            title = {
                Text(
                    text = if (isHeader) "Edit Table Header Column" else "Edit Cell [Row $rowIdx, Col ${colIdx + 1}]",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = cellEditValue,
                    onValueChange = { cellEditValue = it },
                    label = { Text("Cell Text") },
                    singleLine = false,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateActiveTableCell(rowIdx, colIdx, cellEditValue)
                        editingCell = null
                    }
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { editingCell = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Add Column Dialog
    if (showAddColDialog) {
        AlertDialog(
            onDismissRequest = { showAddColDialog = false },
            title = {
                Text(
                    text = "Add New Column",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = newColName,
                    onValueChange = { newColName = it },
                    label = { Text("Column Header Name") },
                    singleLine = true,
                    placeholder = { Text("e.g. Total, Phone, Email") },
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.addNewColumn(newColName)
                        newColName = ""
                        showAddColDialog = false
                    }
                ) {
                    Text("Add Column")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        newColName = ""
                        showAddColDialog = false
                    }
                ) {
                    Text("Cancel")
                }
            }
        )
    }

    // Clear history confirm dialog
    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text("Clear All Conversions?") },
            text = { Text("This will permanently remove your entire conversion history and all local output spreadsheet files. This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.clearAllHistory()
                        showClearHistoryConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun HistoryCard(
    item: ConversionHistoryItem,
    onView: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current
    val readableDate = remember(item.timestamp) {
        val sdf = SimpleDateFormat("MMM d, yyyy h:mm a", Locale.getDefault())
        sdf.format(Date(item.timestamp))
    }
    val readableSize = remember(item.originalFileSize) {
        Formatter.formatShortFileSize(context, item.originalFileSize)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onView() },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        border = BorderStroke(1.dp, Color(0xFFCAC4D0).copy(alpha = 0.3f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Formatting-specific Pill/Icon in standard premium color matching design HTML
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0xFFE8DEF8)),
                    contentAlignment = Alignment.Center
                ) {
                    val abbreviation = remember(item.fileType) {
                        when (item.fileType.uppercase()) {
                            "PDF" -> "PDF"
                            "CSV" -> "CSV"
                            "TSV" -> "TSV"
                            "JSON" -> "JSON"
                            "TXT" -> "TXT"
                            "PNG", "JPG", "JPEG", "WEBP" -> "IMG"
                            else -> "FILE"
                        }
                    }
                    Text(
                        text = abbreviation,
                        color = Color(0xFF6750A4),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.originalFileName,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = Color(0xFF1D1B20)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$readableSize • $readableDate",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF49454F)
                    )
                }

                // Share icon action
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = "Share Excel",
                        tint = Color(0xFF6750A4),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Info rows + Actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Table details
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.TableRows,
                            contentDescription = "Rows Icon",
                            tint = Color(0xFF49454F),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${item.rowCount} rows",
                            fontSize = 12.sp,
                            color = Color(0xFF49454F)
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.ViewColumn,
                            contentDescription = "Columns Icon",
                            tint = Color(0xFF49454F),
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${item.columnCount} cols",
                            fontSize = 12.sp,
                            color = Color(0xFF49454F)
                        )
                    }
                }

                // Action buttons
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    IconButton(
                        onClick = onView,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "View or Edit Spreadsheet",
                            tint = Color(0xFF625B71),
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(32.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete",
                            tint = Color(0xFFB3261E),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

/**
 * Returns clean semantic category colors based on file extension
 */
fun getFileTypeColor(type: String): Color {
    return when (type.uppercase()) {
        "PDF" -> Color(0xFFD32F2F)      // PDF Red
        "CSV", "TSV" -> Color(0xFF2E7D32) // CSV Green
        "JSON" -> Color(0xFF1976D2)     // JSON Blue
        "TXT" -> Color(0xFFF57C00)      // Text Orange
        "PNG", "JPG", "JPEG", "WEBP" -> Color(0xFF7B1FA2) // Image Purple
        else -> Color(0xFF607D8B)       // Gray default
    }
}

/**
 * Extension helper to scale modifier components
 */
fun Modifier.scale(scale: Float): Modifier = this.then(
    object : androidx.compose.ui.layout.LayoutModifier {
        override fun androidx.compose.ui.layout.MeasureScope.measure(
            measurable: androidx.compose.ui.layout.Measurable,
            constraints: androidx.compose.ui.unit.Constraints
        ): androidx.compose.ui.layout.MeasureResult {
            val placeable = measurable.measure(constraints)
            return layout(placeable.width, placeable.height) {
                placeable.placeWithLayer(0, 0) {
                    scaleX = scale
                    scaleY = scale
                }
            }
        }
    }
)

/**
 * Shares an Excel file using safe, standard Android Intents.
 */
fun shareExcelFile(context: Context, filePath: String, originalFileName: String) {
    try {
        val file = File(filePath)
        if (!file.exists()) return

        val uri = FileProvider.getUriForFile(
            context,
            "com.aistudio.filetoexcel.vbtqpx.fileprovider",
            file
        )

        val intent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            putExtra(android.content.Intent.EXTRA_SUBJECT, "Converted Excel: ${originalFileName.substringBeforeLast(".")}")
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(android.content.Intent.createChooser(intent, "Share Excel Spreadsheet"))
    } catch (e: Exception) {
        e.printStackTrace()
    }
}
