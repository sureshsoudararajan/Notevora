package com.notevora.notely.feature.ocr

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.NoteAdd
import androidx.compose.material.icons.automirrored.outlined.RotateRight
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Contrast
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.ExternalPickerLockGuard

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrScannerScreen(
    noteId: String?,
    viewModel: OcrViewModel,
    onBack: () -> Unit,
    onOpenResults: () -> Unit,
) {
    LaunchedEffect(noteId) {
        viewModel.setTargetNoteId(noteId)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val snackbarHostState = remember { SnackbarHostState() }

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var showCameraPreview by remember { mutableStateOf(true) }
    val imageCapture = remember { ImageCapture.Builder().build() }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            viewModel.addImageFromUri(uri)
            showCameraPreview = false
        }
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    val selectedPage = state.pages.getOrNull(state.selectedPageIndex)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("On-Device OCR Scanner") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = {
                        ExternalPickerLockGuard.markLaunchingPicker()
                        galleryLauncher.launch(arrayOf("image/*"))
                    }) {
                        Icon(Icons.Outlined.PhotoLibrary, contentDescription = "Import image")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.isProcessing) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text(
                    text = "Powered by on-device ML Kit Text Recognition (Latin script bundled offline). Images never leave your device.",
                    style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(12.dp),
                )
            }

            if (showCameraPreview && hasCameraPerm) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(18.dp)),
                ) {
                    AndroidView(
                        factory = { ctx ->
                            val previewView = PreviewView(ctx)
                            val future = ProcessCameraProvider.getInstance(ctx)
                            future.addListener({
                                val provider = future.get()
                                val preview = Preview.Builder().build().also {
                                    it.surfaceProvider = previewView.surfaceProvider
                                }
                                runCatching {
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector.DEFAULT_BACK_CAMERA,
                                        preview,
                                        imageCapture,
                                    )
                                }
                            }, ContextCompat.getMainExecutor(ctx))
                            previewView
                        },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            } else if (!hasCameraPerm && showCameraPreview) {
                Card(shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Camera permission not granted", style = MaterialTheme.typography.titleSmall)
                        Text("Grant camera access to capture document pages, or import an image from storage.")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(onClick = { permLauncher.launch(Manifest.permission.CAMERA) }) { Text("Grant Camera") }
                            OutlinedButton(onClick = { galleryLauncher.launch(arrayOf("image/*")) }) { Text("Import Image") }
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        if (!hasCameraPerm) {
                            permLauncher.launch(Manifest.permission.CAMERA)
                            return@Button
                        }
                        imageCapture.takePicture(
                            ContextCompat.getMainExecutor(context),
                            object : ImageCapture.OnImageCapturedCallback() {
                                override fun onCaptureSuccess(image: ImageProxy) {
                                    val buffer = image.planes[0].buffer
                                    val bytes = ByteArray(buffer.remaining())
                                    buffer.get(bytes)
                                    val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                    image.close()
                                    if (bmp != null) {
                                        viewModel.addCapturedBitmap(bmp)
                                        showCameraPreview = false
                                    }
                                }

                                override fun onError(exception: ImageCaptureException) {
                                    // Handled silently or user can import image
                                }
                            },
                        )
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.CameraAlt, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Capture Page")
                }

                FilledTonalButton(
                    onClick = { galleryLauncher.launch(arrayOf("image/*")) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.PhotoLibrary, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Import Image")
                }
            }

            if (state.pages.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    state.pages.forEachIndexed { idx, _ ->
                        FilterChip(
                            selected = idx == state.selectedPageIndex,
                            onClick = { viewModel.selectPage(idx); showCameraPreview = false },
                            label = { Text("Page ${idx + 1}") },
                        )
                    }
                    FilterChip(
                        selected = showCameraPreview,
                        onClick = { showCameraPreview = !showCameraPreview },
                        label = { Text(if (showCameraPreview) "Hide Camera" else "+ Camera") },
                    )
                }

                selectedPage?.let { page ->
                    val previewBmp = remember(page.id, page.rotationDegrees, page.cropInsetFraction, page.contrastEnhanced) {
                        viewModel.applyTransformations(page)
                    }
                    Image(
                        bitmap = previewBmp.asImageBitmap(),
                        contentDescription = "Scanned page preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(240.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(onClick = viewModel::rotateSelected90, modifier = Modifier.weight(1f)) {
                            Icon(Icons.AutoMirrored.Outlined.RotateRight, null, Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Rotate")
                        }
                        FilterChip(
                            selected = page.contrastEnhanced,
                            onClick = viewModel::toggleSelectedContrastBoost,
                            leadingIcon = { Icon(Icons.Outlined.Contrast, null, Modifier.size(16.dp)) },
                            label = { Text("Enhance") },
                        )
                        IconButton(onClick = viewModel::removeSelectedPage) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove page")
                        }
                    }

                    Text("Crop Margin: ${(page.cropInsetFraction * 100).toInt()}%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = page.cropInsetFraction,
                        onValueChange = viewModel::setSelectedCropInset,
                        valueRange = 0f..0.25f,
                    )
                }

                Button(
                    onClick = { viewModel.runOnDeviceOcr(onOpenResults) },
                    enabled = !state.isProcessing,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Icon(Icons.Outlined.DocumentScanner, null)
                    Spacer(Modifier.width(8.dp))
                    Text("Extract Text (${state.pages.size} Page${if (state.pages.size > 1) "s" else ""})")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OcrResultsScreen(
    viewModel: OcrViewModel,
    onBack: () -> Unit,
    onOpenNote: (String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val clipboard = LocalClipboardManager.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showNotePicker by remember { mutableStateOf(false) }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text("OCR Extracted Text") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = { clipboard.setText(AnnotatedString(state.combinedExtractedText)) }) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy text")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.combinedExtractedText,
                onValueChange = viewModel::updateCombinedText,
                label = { Text("Extracted & Editable Document Text") },
                modifier = Modifier.fillMaxWidth().weight(1f),
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                FilledTonalButton(
                    onClick = {
                        val target = state.targetNoteId
                        if (target != null) {
                            viewModel.insertIntoNote(target, onOpenNote)
                        } else {
                            showNotePicker = true
                        }
                    },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Outlined.NoteAdd, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Insert in Note")
                }

                Button(
                    onClick = { viewModel.createNewNoteFromScan(onOpenNote) },
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Outlined.NoteAdd, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("New Note")
                }
            }
        }
    }

    if (showNotePicker) {
        AlertDialog(
            onDismissRequest = { showNotePicker = false },
            title = { Text("Insert into Existing Note") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.notes.forEach { n ->
                        Text(
                            text = n.title.ifBlank { "Untitled Note" },
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showNotePicker = false
                                    viewModel.insertIntoNote(n.id, onOpenNote)
                                }
                                .padding(vertical = 8.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showNotePicker = false }) { Text("Cancel") }
            },
        )
    }
}
