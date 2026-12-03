package com.notevora.notely.feature.handwriting

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.Redo
import androidx.compose.material.icons.automirrored.outlined.Undo
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AutoFixHigh
import androidx.compose.material.icons.outlined.BorderColor
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Create
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.notevora.notely.core.common.ExternalPickerLockGuard
import com.notevora.notely.core.ui.components.InteractiveColorPicker
import com.notevora.notely.domain.model.DrawingStroke
import com.notevora.notely.domain.model.DrawingTool
import com.notevora.notely.domain.model.StrokePoint
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandwritingDrawingScreen(
    noteId: String?,
    drawingId: String?,
    isHandwritingMode: Boolean,
    viewModel: HandwritingViewModel,
    onBack: () -> Unit,
) {
    LaunchedEffect(noteId, drawingId) {
        viewModel.load(noteId, drawingId)
    }

    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val activePoints = remember { mutableStateListOf<StrokePoint>() }
    var showCustomColorDialog by remember { mutableStateOf(false) }

    val pngLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) viewModel.exportAsPng(uri.toString())
    }
    val pdfLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        if (uri != null) viewModel.exportAsPdf(uri.toString())
    }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearStatusMessage()
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            viewModel.saveToVault(showNotice = false)
        }
    }

    val currentPage = state.pages.getOrNull(state.currentPageIndex)

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (isHandwritingMode) "Handwriting Editor" else "Drawing Canvas", style = MaterialTheme.typography.titleMedium)
                        Text("Page ${state.currentPageIndex + 1} / ${state.pages.size}", style = MaterialTheme.typography.labelSmall)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        viewModel.saveToVault(showNotice = false)
                        onBack()
                    }) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(onClick = viewModel::undo, enabled = state.canUndo) {
                        Icon(Icons.AutoMirrored.Outlined.Undo, contentDescription = "Undo")
                    }
                    IconButton(onClick = viewModel::redo, enabled = state.canRedo) {
                        Icon(Icons.AutoMirrored.Outlined.Redo, contentDescription = "Redo")
                    }
                    IconButton(onClick = viewModel::clearCurrentPage) {
                        Icon(Icons.Outlined.CleaningServices, contentDescription = "Clear page")
                    }
                    IconButton(onClick = {
                        ExternalPickerLockGuard.markLaunchingPicker()
                        pngLauncher.launch("${state.title}.png")
                    }) {
                        Icon(Icons.Outlined.Image, contentDescription = "Export PNG")
                    }
                    IconButton(onClick = {
                        ExternalPickerLockGuard.markLaunchingPicker()
                        pdfLauncher.launch("${state.title}.pdf")
                    }) {
                        Icon(Icons.Outlined.PictureAsPdf, contentDescription = "Export PDF")
                    }
                    IconButton(onClick = { viewModel.saveToVault(showNotice = true) }) {
                        Icon(Icons.Outlined.Save, contentDescription = "Save drawing")
                    }
                },
            )
        },
        bottomBar = {
            Surface(tonalElevation = 4.dp) {
                Column(modifier = Modifier.fillMaxWidth().padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Tool & Palm Rejection & Page controls
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilterChip(
                            selected = state.selectedTool == DrawingTool.PEN,
                            onClick = { viewModel.selectTool(DrawingTool.PEN) },
                            leadingIcon = { Icon(Icons.Outlined.Create, null, Modifier.size(16.dp)) },
                            label = { Text("Pen") },
                        )
                        FilterChip(
                            selected = state.selectedTool == DrawingTool.PENCIL,
                            onClick = { viewModel.selectTool(DrawingTool.PENCIL) },
                            leadingIcon = { Icon(Icons.Outlined.Brush, null, Modifier.size(16.dp)) },
                            label = { Text("Pencil") },
                        )
                        FilterChip(
                            selected = state.selectedTool == DrawingTool.HIGHLIGHTER,
                            onClick = { viewModel.selectTool(DrawingTool.HIGHLIGHTER) },
                            leadingIcon = { Icon(Icons.Outlined.BorderColor, null, Modifier.size(16.dp)) },
                            label = { Text("Highlighter") },
                        )
                        FilterChip(
                            selected = state.selectedTool == DrawingTool.ERASER,
                            onClick = { viewModel.selectTool(DrawingTool.ERASER) },
                            leadingIcon = { Icon(Icons.Outlined.AutoFixHigh, null, Modifier.size(16.dp)) },
                            label = { Text("Eraser") },
                        )
                        FilterChip(
                            selected = state.palmRejectionEnabled,
                            onClick = viewModel::togglePalmRejection,
                            leadingIcon = { Icon(Icons.Outlined.Gesture, null, Modifier.size(16.dp)) },
                            label = { Text("Palm Reject") },
                        )
                        FilterChip(
                            selected = state.stylusOnlyMode,
                            onClick = viewModel::toggleStylusOnlyMode,
                            leadingIcon = { Icon(Icons.Outlined.Draw, null, Modifier.size(16.dp)) },
                            label = { Text("Stylus Only") },
                        )
                    }

                    // Brush Sizes, Colors, and Pages
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        listOf(4f, 8f, 16f, 28f).forEach { sz ->
                            FilterChip(
                                selected = state.strokeWidth == sz,
                                onClick = { viewModel.selectStrokeWidth(sz) },
                                label = { Text("${sz.toInt()}px") },
                            )
                        }
                        Spacer(Modifier.width(4.dp))
                        val quickColors = listOf(0xFF1E1E1E, 0xFF1E63E9, 0xFFC62828, 0xFF2E7D32, 0xFFE65100, 0xFF7C4DFF)
                        quickColors.forEach { argb ->
                            Box(
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color(argb))
                                    .border(
                                        width = if (state.selectedColorArgb == argb) 2.5.dp else 1.dp,
                                        color = if (state.selectedColorArgb == argb) MaterialTheme.colorScheme.primary else Color.Gray,
                                        shape = CircleShape,
                                    )
                                    .clickable { viewModel.selectColor(argb) },
                            )
                        }
                        TextButton(onClick = { showCustomColorDialog = true }) { Text("Custom") }

                        IconButton(
                            onClick = { viewModel.goToPage(state.currentPageIndex - 1) },
                            enabled = state.currentPageIndex > 0,
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, contentDescription = "Previous page")
                        }
                        IconButton(
                            onClick = { viewModel.goToPage(state.currentPageIndex + 1) },
                            enabled = state.currentPageIndex < state.pages.lastIndex,
                        ) {
                            Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, contentDescription = "Next page")
                        }
                        IconButton(onClick = viewModel::addPage) {
                            Icon(Icons.Outlined.Add, contentDescription = "Add page")
                        }
                    }
                }
            }
        },
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(Color(currentPage?.backgroundColorArgb ?: 0xFFFFFFFF)),
        ) {
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onSizeChanged { viewModel.updateCanvasSize(it.width, it.height) }
                    .pointerInput(
                        state.selectedTool,
                        state.selectedColorArgb,
                        state.strokeWidth,
                        state.palmRejectionEnabled,
                        state.stylusOnlyMode,
                        state.currentPageIndex,
                    ) {
                        awaitPointerEventScope {
                            var activePointerId: Long? = null
                            var activePointerType: PointerType? = null
                            var lastStylusUptimeMs = 0L

                            while (true) {
                                val event = awaitPointerEvent()
                                val nowMs = event.changes.firstOrNull()?.uptimeMillis ?: 0L
                                val stylusInEvent = event.changes.any {
                                    it.type == PointerType.Stylus || it.type == PointerType.Eraser
                                }
                                if (stylusInEvent) {
                                    lastStylusUptimeMs = nowMs
                                }
                                val stylusRecentlyActive = stylusInEvent || (lastStylusUptimeMs > 0L && (nowMs - lastStylusUptimeMs) < 1200L)
                                val touchCount = event.changes.count { it.type == PointerType.Touch && it.pressed }

                                fun isPointerAllowed(type: PointerType): Boolean {
                                    val isStylusOrMouse = type == PointerType.Stylus || type == PointerType.Eraser || type == PointerType.Mouse
                                    if (state.stylusOnlyMode) return isStylusOrMouse
                                    if (state.palmRejectionEnabled) {
                                        if (isStylusOrMouse) return true
                                        // Reject finger/palm touch while hardware stylus is active or multi-finger palm rest occurs
                                        if (stylusRecentlyActive || touchCount > 1) return false
                                        return type == PointerType.Touch
                                    }
                                    return isStylusOrMouse || type == PointerType.Touch
                                }

                                // If tracking an active stroke, check its state first so lift-off never gets lost
                                val tracked = activePointerId?.let { id -> event.changes.firstOrNull { it.id.value == id } }
                                if (tracked != null) {
                                    // If a palm stroke just started <120ms before stylus took over, drop the palm stroke
                                    if (state.palmRejectionEnabled &&
                                        activePointerType == PointerType.Touch &&
                                        (stylusInEvent || touchCount > 1) &&
                                        activePoints.size <= 6
                                    ) {
                                        activePointerId = null
                                        activePointerType = null
                                        activePoints.clear()
                                        tracked.consume()
                                        continue
                                    }

                                    if (tracked.pressed) {
                                        activePoints.add(StrokePoint(tracked.position.x, tracked.position.y, tracked.pressure))
                                        tracked.consume()
                                    } else {
                                        activePointerId = null
                                        activePointerType = null
                                        if (activePoints.isNotEmpty()) {
                                            val effectiveTool = if (tracked.type == PointerType.Eraser) DrawingTool.ERASER else state.selectedTool
                                            val alpha = when (effectiveTool) {
                                                DrawingTool.HIGHLIGHTER -> 0.35f
                                                DrawingTool.PENCIL -> 0.72f
                                                else -> 1.0f
                                            }
                                            val width = when (effectiveTool) {
                                                DrawingTool.HIGHLIGHTER -> state.strokeWidth * 2.4f
                                                DrawingTool.ERASER -> state.strokeWidth * 2.2f
                                                else -> state.strokeWidth
                                            }
                                            viewModel.addStroke(
                                                DrawingStroke(
                                                    id = UUID.randomUUID().toString(),
                                                    tool = effectiveTool,
                                                    colorArgb = state.selectedColorArgb,
                                                    strokeWidth = width,
                                                    alpha = alpha,
                                                    points = activePoints.toList(),
                                                ),
                                            )
                                            activePoints.clear()
                                        }
                                        tracked.consume()
                                    }
                                    continue
                                }

                                val candidate = event.changes.firstOrNull { ch ->
                                    ch.pressed && isPointerAllowed(ch.type)
                                }
                                if (candidate != null) {
                                    activePointerId = candidate.id.value
                                    activePointerType = candidate.type
                                    activePoints.clear()
                                    activePoints.add(StrokePoint(candidate.position.x, candidate.position.y, candidate.pressure))
                                    candidate.consume()
                                }
                            }
                        }
                    },
            ) {
                val bgColor = Color(currentPage?.backgroundColorArgb ?: 0xFFFFFFFF)
                currentPage?.strokes?.forEach { stroke ->
                    drawStroke(stroke, bgColor)
                }
                if (activePoints.isNotEmpty()) {
                    val previewAlpha = when (state.selectedTool) {
                        DrawingTool.HIGHLIGHTER -> 0.35f
                        DrawingTool.PENCIL -> 0.72f
                        else -> 1.0f
                    }
                    val previewWidth = when (state.selectedTool) {
                        DrawingTool.HIGHLIGHTER -> state.strokeWidth * 2.4f
                        DrawingTool.ERASER -> state.strokeWidth * 2.2f
                        else -> state.strokeWidth
                    }
                    drawStroke(
                        DrawingStroke(
                            id = "live",
                            tool = state.selectedTool,
                            colorArgb = state.selectedColorArgb,
                            strokeWidth = previewWidth,
                            alpha = previewAlpha,
                            points = activePoints,
                        ),
                        bgColor,
                    )
                }
            }

            if (state.stylusOnlyMode) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.92f),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 10.dp, start = 16.dp, end = 16.dp)
                        .clickable { viewModel.toggleStylusOnlyMode() },
                ) {
                    Text(
                        text = "Stylus-Only Mode active · Finger touch ignored (tap to allow touch)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }

    if (showCustomColorDialog) {
        AlertDialog(
            onDismissRequest = { showCustomColorDialog = false },
            title = { Text("Custom Brush Color") },
            text = {
                InteractiveColorPicker(
                    selectedColorArgb = state.selectedColorArgb,
                    onColorSelected = viewModel::selectColor,
                )
            },
            confirmButton = {
                TextButton(onClick = { showCustomColorDialog = false }) { Text("Done") }
            },
        )
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStroke(
    stroke: DrawingStroke,
    backgroundColor: Color,
) {
    if (stroke.points.isEmpty()) return
    val color = if (stroke.tool == DrawingTool.ERASER) backgroundColor else Color(stroke.colorArgb).copy(alpha = stroke.alpha)
    if (stroke.points.size == 1) {
        drawCircle(color = color, radius = stroke.strokeWidth / 2f, center = androidx.compose.ui.geometry.Offset(stroke.points[0].x, stroke.points[0].y))
        return
    }
    val path = Path().apply {
        moveTo(stroke.points[0].x, stroke.points[0].y)
        for (i in 1 until stroke.points.size) {
            val prev = stroke.points[i - 1]
            val cur = stroke.points[i]
            quadraticTo(prev.x, prev.y, (prev.x + cur.x) / 2f, (prev.y + cur.y) / 2f)
        }
        lineTo(stroke.points.last().x, stroke.points.last().y)
    }
    drawPath(
        path = path,
        color = color,
        style = Stroke(width = stroke.strokeWidth, cap = StrokeCap.Round, join = StrokeJoin.Round),
    )
}
