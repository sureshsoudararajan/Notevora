package com.notevora.notely.feature.editor

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.ui.PlayerView
import com.notevora.notely.core.common.AppResult
import com.notevora.notely.domain.model.AttachmentCategory
import com.notevora.notely.domain.model.AttachmentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun EncryptedAttachmentViewerDialog(
    attachment: AttachmentItem,
    viewModel: NoteEditorViewModel,
    onExport: (AttachmentItem) -> Unit,
    onDismiss: () -> Unit,
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(attachment.displayName, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                        Text(attachment.mimeType, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row {
                        IconButton(onClick = { onExport(attachment) }) {
                            Icon(Icons.Outlined.Download, contentDescription = "Export attachment")
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Outlined.Close, contentDescription = "Close preview")
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize().weight(1f).padding(8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    when (attachment.category) {
                        AttachmentCategory.IMAGE -> EncryptedImageViewer(attachment.id, viewModel)
                        AttachmentCategory.VIDEO -> EncryptedVideoViewer(attachment, viewModel)
                        AttachmentCategory.PDF -> EncryptedPdfViewer(attachment.id, viewModel)
                        AttachmentCategory.DOCUMENT -> EncryptedTextDocumentViewer(attachment.id, viewModel)
                        else -> Text(
                            text = "This encrypted file (${attachment.mimeType}) cannot be rendered inline. Tap the download icon above to export a copy.",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EncryptedImageViewer(
    attachmentId: String,
    viewModel: NoteEditorViewModel,
) {
    var bitmap by remember(attachmentId) { mutableStateOf<ImageBitmap?>(null) }
    var errorMsg by remember(attachmentId) { mutableStateOf<String?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(attachmentId) {
        when (val res = viewModel.loadAttachmentBytes(attachmentId)) {
            is AppResult.Success -> {
                val bmp = withContext(Dispatchers.Default) {
                    BitmapFactory.decodeByteArray(res.data, 0, res.data.size)?.asImageBitmap()
                }
                if (bmp != null) bitmap = bmp else errorMsg = "Unsupported or corrupt image data"
            }
            is AppResult.Error -> errorMsg = res.error.message
        }
    }

    when {
        errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
        bitmap == null -> CircularProgressIndicator()
        else -> Image(
            bitmap = bitmap!!,
            contentDescription = "Encrypted image preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(attachmentId) {
                    detectTransformGestures { _, pan, zoom, _ ->
                        val nextScale = (scale * zoom).coerceIn(1f, 5f)
                        scale = nextScale
                        if (nextScale > 1f) {
                            offsetX += pan.x
                            offsetY += pan.y
                        } else {
                            offsetX = 0f
                            offsetY = 0f
                        }
                    }
                }
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offsetX,
                    translationY = offsetY,
                ),
        )
    }
}

@Composable
private fun EncryptedVideoViewer(
    attachment: AttachmentItem,
    viewModel: NoteEditorViewModel,
) {
    val player = remember(attachment.id) { viewModel.buildVideoPlayerForAttachment(attachment) }
    DisposableEffect(attachment.id) {
        onDispose {
            player.release()
        }
    }
    AndroidView(
        factory = { ctx ->
            PlayerView(ctx).apply {
                this.player = player
                useController = true
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 240.dp, max = 520.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Color.Black),
    )
}

@Composable
private fun EncryptedPdfViewer(
    attachmentId: String,
    viewModel: NoteEditorViewModel,
) {
    var pages by remember(attachmentId) { mutableStateOf<List<ImageBitmap>>(emptyList()) }
    var tempFile by remember(attachmentId) { mutableStateOf<File?>(null) }
    var errorMsg by remember(attachmentId) { mutableStateOf<String?>(null) }

    LaunchedEffect(attachmentId) {
        when (val res = viewModel.loadAttachmentTempFile(attachmentId)) {
            is AppResult.Success -> {
                tempFile = res.data
                runCatching {
                    withContext(Dispatchers.IO) {
                        val pfd = ParcelFileDescriptor.open(res.data, ParcelFileDescriptor.MODE_READ_ONLY)
                        pfd.use { fd ->
                            PdfRenderer(fd).use { renderer ->
                                val list = mutableListOf<ImageBitmap>()
                                val maxPages = minOf(renderer.pageCount, 30)
                                for (i in 0 until maxPages) {
                                    renderer.openPage(i).use { page ->
                                        val w = (page.width * 2).coerceIn(600, 1800)
                                        val h = (page.height * (w.toFloat() / page.width.coerceAtLeast(1))).toInt().coerceIn(400, 2600)
                                        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                                        bmp.eraseColor(AndroidColor.WHITE)
                                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                        list.add(bmp.asImageBitmap())
                                    }
                                }
                                list
                            }
                        }
                    }
                }.onSuccess { pages = it }
                    .onFailure { errorMsg = it.message ?: "Unable to render PDF" }
            }
            is AppResult.Error -> errorMsg = res.error.message
        }
    }

    DisposableEffect(attachmentId) {
        onDispose {
            tempFile?.delete()
        }
    }

    when {
        errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
        pages.isEmpty() -> CircularProgressIndicator()
        else -> LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            itemsIndexed(pages) { idx, bmp ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Page ${idx + 1} / ${pages.size}", style = MaterialTheme.typography.labelSmall)
                    Image(
                        bitmap = bmp,
                        contentDescription = "PDF page ${idx + 1}",
                        contentScale = ContentScale.FillWidth,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(bmp.width.toFloat() / bmp.height.coerceAtLeast(1))
                            .clip(RoundedCornerShape(8.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun EncryptedTextDocumentViewer(
    attachmentId: String,
    viewModel: NoteEditorViewModel,
) {
    var content by remember(attachmentId) { mutableStateOf<String?>(null) }
    var errorMsg by remember(attachmentId) { mutableStateOf<String?>(null) }

    LaunchedEffect(attachmentId) {
        when (val res = viewModel.loadAttachmentBytes(attachmentId)) {
            is AppResult.Success -> {
                content = withContext(Dispatchers.Default) {
                    res.data.toString(Charsets.UTF_8)
                }
            }
            is AppResult.Error -> errorMsg = res.error.message
        }
    }

    when {
        errorMsg != null -> Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
        content == null -> CircularProgressIndicator()
        else -> Box(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(12.dp),
        ) {
            Text(
                text = content!!,
                style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            )
        }
    }
}
