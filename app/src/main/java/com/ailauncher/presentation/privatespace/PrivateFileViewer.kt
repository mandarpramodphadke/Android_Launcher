package com.ailauncher.presentation.privatespace

import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.graphics.pdf.PdfRenderer
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.view.Surface
import android.view.TextureView
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.createBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.ailauncher.data.vault.PrivateMediaSource
import com.ailauncher.domain.util.bestEffort
import com.ailauncher.domain.vault.PrivateFile
import com.ailauncher.domain.vault.PrivateFileKind
import com.ailauncher.domain.vault.PrivateFileRules
import com.ailauncher.domain.vault.PrivateViewer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.asExecutor
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Shows private files without writing them out: photos are decoded from the encrypted file,
 * videos and songs stream through [PrivateMediaSource], PDFs render through a decrypting file
 * descriptor. Anything else opens in another app chosen by the user, through a link that stops
 * working when Private Space locks.
 */
@Composable
internal fun PrivateFileViewer(
    files: List<PrivateFile>,
    start: Int,
    viewModel: PrivateSpaceViewModel,
    onExport: (PrivateFile, Boolean) -> Unit,
    onDelete: (PrivateFile) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val pager = rememberPagerState(initialPage = start.coerceIn(0, (files.size - 1).coerceAtLeast(0))) { files.size }
    var zoomed by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<PrivateFile?>(null) }
    var deleting by remember { mutableStateOf<PrivateFile?>(null) }
    var openError by remember { mutableStateOf(false) }
    val current = files.getOrNull(pager.currentPage)
    BackHandler(onBack = onClose)
    LaunchedEffect(pager.currentPage) { zoomed = false }

    fun openWith(file: PrivateFile) {
        val intent = Intent(Intent.ACTION_VIEW)
            .setDataAndType(viewModel.shareUri(file), file.mimeType)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try {
            context.startActivity(Intent.createChooser(intent, "Open with"))
        } catch (_: ActivityNotFoundException) {
            openError = true
        }
    }

    Surface(color = Color.Black, contentColor = Color.White, modifier = Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize()) {
            HorizontalPager(state = pager, userScrollEnabled = !zoomed, beyondViewportPageCount = 0, key = { files[it].id }, modifier = Modifier.fillMaxSize()) { page ->
                val file = files[page]
                val active = page == pager.currentPage
                when (file.viewer) {
                    PrivateViewer.IMAGE -> ImagePage(file, viewModel, onZoomChanged = { if (active) zoomed = it })
                    PrivateViewer.MEDIA -> MediaPage(file, active, viewModel)
                    PrivateViewer.PDF -> PdfPage(file, viewModel, onOpenWith = { openWith(file) })
                    PrivateViewer.TEXT -> TextPage(file, viewModel, onOpenWith = { openWith(file) })
                    PrivateViewer.NONE -> OtherPage(file, onOpenWith = { openWith(file) })
                }
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black.copy(alpha = 0.55f))
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp),
            ) {
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Close", tint = Color.White) }
                Column(Modifier.weight(1f)) {
                    Text(current?.name.orEmpty(), style = MaterialTheme.typography.titleSmall, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (files.size > 1) Text("${pager.currentPage + 1} of ${files.size}", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.75f))
                }
                if (current != null) {
                    Box {
                        IconButton(onClick = { menu = true }) { Icon(Icons.Rounded.MoreVert, "More options", tint = Color.White) }
                        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                            DropdownMenuItem(text = { Text("Open with…") }, onClick = {
                                menu = false
                                openWith(current)
                            })
                            DropdownMenuItem(text = { Text("Save a copy to the phone") }, onClick = {
                                menu = false
                                onExport(current, false)
                            })
                            DropdownMenuItem(text = { Text("Move out to the phone") }, onClick = {
                                menu = false
                                onExport(current, true)
                            })
                            DropdownMenuItem(text = { Text("Rename") }, onClick = {
                                menu = false
                                renaming = current
                            })
                            DropdownMenuItem(text = { Text("Delete", color = MaterialTheme.colorScheme.error) }, onClick = {
                                menu = false
                                deleting = current
                            })
                        }
                    }
                }
            }
        }
    }

    renaming?.let { file -> RenameDialog(file, onRename = { viewModel.rename(file, it) }, onDismiss = { renaming = null }) }
    deleting?.let { file ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete ${file.name}?") },
            text = { Text("It is deleted for good: Private Space keeps no other copy.") },
            confirmButton = {
                TextButton(onClick = {
                    deleting = null
                    onDelete(file)
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { deleting = null }) { Text("Cancel") } },
        )
    }
    if (openError) {
        AlertDialog(
            onDismissRequest = { openError = false },
            title = { Text("No app can open this file") },
            text = { Text("Save a copy to the phone and open it from your files app, or install an app for this kind of file.") },
            confirmButton = { TextButton(onClick = { openError = false }) { Text("OK") } },
        )
    }
}

@Composable
private fun RenameDialog(file: PrivateFile, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    val ext = PrivateFileRules.extensionOf(file.name)
    var text by remember(file.id) { mutableStateOf(if (ext.isEmpty()) file.name else file.name.removeSuffix(".$ext")) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename") },
        text = {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                singleLine = true,
                suffix = if (ext.isEmpty()) null else ({ Text(".$ext") }),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(enabled = text.isNotBlank(), onClick = {
                onRename(text)
                onDismiss()
            }) { Text("Rename") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

@Composable
private fun Loading() {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) }
}

@Composable
private fun Problem(text: String, onOpenWith: (() -> Unit)? = null) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(text, textAlign = TextAlign.Center, color = Color.White)
        if (onOpenWith != null) {
            Spacer(Modifier.height(16.dp))
            Button(onClick = onOpenWith) { Text("Open with another app") }
        }
    }
}

// ------------------------------------------------------------------------------------ photos

@Composable
private fun ImagePage(file: PrivateFile, viewModel: PrivateSpaceViewModel, onZoomChanged: (Boolean) -> Unit) {
    val window = LocalWindowInfo.current.containerSize
    val maxSide = maxOf(window.width, window.height) * 2
    val bitmap by produceState<Result<Bitmap?>?>(null, file.id, maxSide) {
        value = runCatching { viewModel.image(file, maxSide.coerceAtMost(4096)) }
    }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    fun clamp(value: Offset, zoom: Float): Offset {
        val maxX = size.width * (zoom - 1f) / 2f
        val maxY = size.height * (zoom - 1f) / 2f
        return Offset(value.x.coerceIn(-maxX, maxX), value.y.coerceIn(-maxY, maxY))
    }
    when (val result = bitmap) {
        null -> Loading()
        else -> {
            val image = result.getOrNull()
            if (image == null) {
                Problem("This photo can't be shown here.")
            } else {
                Image(
                    image.asImageBitmap(),
                    contentDescription = file.name,
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { size = it }
                        .pointerInput(file.id) {
                            detectTapGestures(onDoubleTap = {
                                scale = if (scale > 1f) 1f else 2.5f
                                offset = Offset.Zero
                                onZoomChanged(scale > 1f)
                            })
                        }
                        .pointerInput(file.id) {
                            awaitEachGesture {
                                awaitFirstDown(requireUnconsumed = false)
                                do {
                                    val event = awaitPointerEvent()
                                    if (event.changes.size > 1 || scale > 1f) {
                                        val zoom = (scale * event.calculateZoom()).coerceIn(1f, 5f)
                                        offset = if (zoom <= 1f) Offset.Zero else clamp(offset + event.calculatePan(), zoom)
                                        scale = zoom
                                        onZoomChanged(zoom > 1f)
                                        event.changes.forEach { if (it.positionChanged()) it.consume() }
                                    }
                                } while (event.changes.any { it.pressed })
                            }
                        }
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        },
                )
            }
        }
    }
}

// ------------------------------------------------------------------------------ video, audio

@Composable
private fun MediaPage(file: PrivateFile, active: Boolean, viewModel: PrivateSpaceViewModel) {
    val video = file.kind == PrivateFileKind.VIDEO
    var player by remember { mutableStateOf<MediaPlayer?>(null) }
    var prepared by remember { mutableStateOf(false) }
    var playing by remember { mutableStateOf(false) }
    var failed by remember { mutableStateOf(false) }
    var duration by remember { mutableIntStateOf(0) }
    var position by remember { mutableIntStateOf(0) }
    var videoSize by remember { mutableStateOf(IntSize.Zero) }
    var surface by remember { mutableStateOf<Surface?>(null) }
    var dragging by remember { mutableStateOf(false) }

    DisposableEffect(file.id) {
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(if (video) AudioAttributes.CONTENT_TYPE_MOVIE else AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            mp.setDataSource(PrivateMediaSource(viewModel.reader(file)))
            mp.setOnPreparedListener {
                prepared = true
                duration = it.duration.coerceAtLeast(0)
            }
            mp.setOnVideoSizeChangedListener { _, w, h -> videoSize = IntSize(w, h) }
            mp.setOnCompletionListener { playing = false }
            mp.setOnErrorListener { _, _, _ ->
                failed = true
                playing = false
                true
            }
            mp.prepareAsync()
            player = mp
        } catch (_: Exception) {
            failed = true
            mp.release()
        }
        onDispose {
            player = null
            mp.release()
        }
    }
    LaunchedEffect(player, surface) { bestEffort { player?.setSurface(surface) } }
    LaunchedEffect(active) {
        if (!active && playing) {
            bestEffort { player?.pause() }
            playing = false
        }
    }
    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        if (playing) {
            bestEffort { player?.pause() }
            playing = false
        }
    }
    LaunchedEffect(playing, player) {
        while (playing) {
            if (!dragging) position = runCatching { player?.currentPosition ?: 0 }.getOrDefault(0)
            delay(250)
        }
    }

    if (failed) {
        Problem("This ${if (video) "video" else "file"} can't be played here.")
        return
    }
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        if (video) {
            val ratio = if (videoSize.width > 0 && videoSize.height > 0) videoSize.width.toFloat() / videoSize.height else 16f / 9f
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                // Released in onSurfaceTextureDestroyed, which TextureView calls when it leaves.
                                @SuppressLint("Recycle")
                                override fun onSurfaceTextureAvailable(texture: SurfaceTexture, width: Int, height: Int) {
                                    surface = Surface(texture)
                                }

                                override fun onSurfaceTextureSizeChanged(texture: SurfaceTexture, width: Int, height: Int) = Unit

                                override fun onSurfaceTextureDestroyed(texture: SurfaceTexture): Boolean {
                                    bestEffort { player?.setSurface(null) }
                                    surface?.release()
                                    surface = null
                                    return true
                                }

                                override fun onSurfaceTextureUpdated(texture: SurfaceTexture) = Unit
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().aspectRatio(ratio),
                )
                if (!prepared) CircularProgressIndicator(color = Color.White)
            }
        } else {
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                Icon(kindIcon(file.kind), null, Modifier.size(96.dp), tint = Color.White.copy(alpha = 0.85f))
            }
        }
        Column(Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            // Follows playback; dragging it seeks (the state's value is a fraction of the length).
            val seek = remember { SliderState(0f) }
            LaunchedEffect(position, duration) { if (duration > 0) seek.value = position.toFloat() / duration }
            Slider(
                state = seek,
                enabled = prepared && duration > 0,
                onValueChange = { fraction ->
                    dragging = true
                    seek.value = fraction
                    position = (fraction * duration).toInt()
                },
                onValueChangeFinished = {
                    dragging = false
                    bestEffort { player?.seekTo(position) }
                },
                modifier = Modifier.fillMaxWidth(),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(PrivateFileRules.duration(position.toLong()), style = MaterialTheme.typography.labelMedium, color = Color.White)
                Spacer(Modifier.weight(1f))
                FilledIconButton(
                    enabled = prepared,
                    onClick = {
                        val mp = player ?: return@FilledIconButton
                        bestEffort {
                            if (playing) mp.pause() else mp.start()
                            playing = !playing
                        }
                    },
                    modifier = Modifier.size(56.dp),
                ) { Icon(if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, if (playing) "Pause" else "Play") }
                Spacer(Modifier.weight(1f))
                Text(PrivateFileRules.duration(duration.toLong()), style = MaterialTheme.typography.labelMedium, color = Color.White)
            }
        }
    }
}

// -------------------------------------------------------------------------------------- PDF

/** A PDF open through a decrypting descriptor. PdfRenderer allows one page at a time. */
private class OpenPdf(private val descriptor: ParcelFileDescriptor, private val renderer: PdfRenderer) {
    private val lock = Any()
    private var closed = false
    val pageCount: Int get() = renderer.pageCount

    fun render(index: Int, widthPx: Int): Bitmap? = synchronized(lock) {
        if (closed) return null
        renderer.openPage(index).use { page ->
            val width = widthPx.coerceIn(200, MAX_PDF_WIDTH)
            val height = (width.toLong() * page.height / page.width.coerceAtLeast(1)).toInt().coerceIn(1, MAX_PDF_WIDTH * 4)
            val bitmap = createBitmap(width, height)
            bitmap.eraseColor(android.graphics.Color.WHITE)
            page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
            bitmap
        }
    }

    fun close() {
        Dispatchers.IO.asExecutor().execute {
            synchronized(lock) {
                if (closed) return@execute
                closed = true
                bestEffort { renderer.close() }
                bestEffort { descriptor.close() }
            }
        }
    }

    companion object {
        const val MAX_PDF_WIDTH = 1440
    }
}

@Composable
private fun PdfPage(file: PrivateFile, viewModel: PrivateSpaceViewModel, onOpenWith: () -> Unit) {
    val pdf by produceState<Result<OpenPdf>?>(null, file.id) {
        val opened = withContext(Dispatchers.IO) {
            runCatching {
                val descriptor = viewModel.descriptor(file)
                try {
                    OpenPdf(descriptor, PdfRenderer(descriptor))
                } catch (e: Exception) {
                    descriptor.close()
                    throw e
                }
            }
        }
        value = opened
        awaitDispose { opened.getOrNull()?.close() }
    }
    when (val result = pdf) {
        null -> Loading()
        else -> {
            val doc = result.getOrNull()
            if (doc == null) {
                Problem("This PDF can't be shown here (it may have a password).", onOpenWith)
            } else {
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val widthPx = with(LocalDensity.current) { maxWidth.roundToPx() }
                    LazyColumn(
                        contentPadding = PaddingValues(top = 72.dp, bottom = 24.dp, start = 8.dp, end = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        items(doc.pageCount, key = { it }) { index ->
                            val page by produceState<Bitmap?>(null, doc, index, widthPx) {
                                value = withContext(Dispatchers.IO) { runCatching { doc.render(index, widthPx) }.getOrNull() }
                            }
                            val bitmap = page
                            if (bitmap == null) {
                                Box(Modifier.fillMaxWidth().aspectRatio(0.707f).background(Color.White.copy(alpha = 0.1f)))
                            } else {
                                Image(
                                    bitmap.asImageBitmap(),
                                    contentDescription = "Page ${index + 1} of ${doc.pageCount}",
                                    modifier = Modifier.fillMaxWidth().aspectRatio(bitmap.width.toFloat() / bitmap.height),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

// ------------------------------------------------------------------------------- text, other

@Composable
private fun TextPage(file: PrivateFile, viewModel: PrivateSpaceViewModel, onOpenWith: () -> Unit) {
    val text by produceState<Result<String?>?>(null, file.id) { value = runCatching { viewModel.text(file) } }
    when (val result = text) {
        null -> Loading()
        else -> {
            val body = result.getOrNull()
            if (body == null) {
                Problem("This file is too large to show here.", onOpenWith)
            } else {
                Text(
                    body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = 64.dp, bottom = 24.dp)
                        .navigationBarsPadding(),
                )
            }
        }
    }
}

@Composable
private fun OtherPage(file: PrivateFile, onOpenWith: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(32.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(kindIcon(file.kind), null, Modifier.size(72.dp), tint = Color.White.copy(alpha = 0.85f))
        Spacer(Modifier.height(16.dp))
        Text(file.name, style = MaterialTheme.typography.titleMedium, color = Color.White, textAlign = TextAlign.Center)
        Text(PrivateFileRules.size(file.size), style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.75f))
        Spacer(Modifier.height(24.dp))
        Text(
            "AI Launcher can't show this kind of file. Another app can open it while Private Space is unlocked; it can't open it again after Private Space locks.",
            style = MaterialTheme.typography.bodySmall,
            color = Color.White.copy(alpha = 0.75f),
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onOpenWith) { Text("Open with another app") }
    }
}
