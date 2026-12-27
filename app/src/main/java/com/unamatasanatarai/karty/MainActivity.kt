package com.unamatasanatarai.karty

import android.content.ActivityNotFoundException
import android.net.Uri
import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.LifecycleResumeEffect
import coil3.compose.AsyncImage
import com.unamatasanatarai.karty.ui.theme.KartyTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KartyTheme {
                KartyApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KartyApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var folder by remember { mutableStateOf(loadFolder(context)) }
    var images by remember { mutableStateOf(emptyList<Pair<String, Uri>>()) }
    var enlarged by rememberSaveable { mutableStateOf<String?>(null) }
    var menuFor by rememberSaveable { mutableStateOf<String?>(null) }
    var renaming by remember { mutableStateOf<Pair<String, Uri>?>(null) }
    var deleting by remember { mutableStateOf<Pair<String, Uri>?>(null) }

    fun refresh() {
        val dir = folder ?: return run { images = emptyList() }
        scope.launch { images = withContext(Dispatchers.IO) { listImages(context, dir) } }
    }

    fun saveAll(sources: List<Uri>, name: String? = null) {
        val dir = folder ?: return
        scope.launch {
            val failed = withContext(Dispatchers.IO) {
                sources.count { !copyIntoFolder(context, dir, it, name) }
            }
            if (failed > 0) {
                Toast.makeText(context, context.getString(R.string.save_failed, failed), Toast.LENGTH_LONG).show()
            }
            refresh()
        }
    }

    // Runs a file operation off the main thread, reports failure, then re-reads the folder.
    fun fileOp(failMessage: Int, op: () -> Boolean) {
        scope.launch {
            if (!withContext(Dispatchers.IO) { op() }) {
                Toast.makeText(context, failMessage, Toast.LENGTH_LONG).show()
            }
            refresh()
        }
    }

    // Re-read the folder whenever the app comes to the front, so images added
    // with a file manager or from a computer show up too.
    LifecycleResumeEffect(folder) {
        refresh()
        onPauseOrDispose { }
    }

    val pickFolder = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            saveFolder(context, uri)
            folder = uri
        }
    }
    val pickImages = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) saveAll(uris)
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        if (taken) saveAll(listOf(cameraUri(context)), photoName())
    }

    Box(Modifier.fillMaxSize()) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(stringResource(R.string.app_name)) },
                    actions = {
                        if (folder != null) {
                            IconButton(onClick = { pickFolder.launch(null) }) {
                                Icon(painterResource(R.drawable.ic_folder), stringResource(R.string.change_folder))
                            }
                        }
                    },
                )
            },
            floatingActionButton = {
                if (folder != null) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        SmallFloatingActionButton(onClick = {
                            try {
                                takePhoto.launch(cameraUri(context))
                            } catch (_: ActivityNotFoundException) {
                                Toast.makeText(context, R.string.no_camera, Toast.LENGTH_LONG).show()
                            }
                        }) {
                            Icon(painterResource(R.drawable.ic_camera), stringResource(R.string.take_photo))
                        }
                        FloatingActionButton(onClick = { pickImages.launch(arrayOf("image/*")) }) {
                            Icon(painterResource(R.drawable.ic_add), stringResource(R.string.add_image))
                        }
                    }
                }
            },
        ) { padding ->
            when {
                folder == null -> Message(stringResource(R.string.no_folder), padding) {
                    Button(onClick = { pickFolder.launch(null) }) { Text(stringResource(R.string.choose_folder)) }
                }
                images.isEmpty() -> Message(stringResource(R.string.no_images), padding)
                else -> LazyVerticalGrid(
                    columns = GridCells.Adaptive(160.dp),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = padding.calculateTopPadding() + 8.dp,
                        // Leave room so the last row can scroll clear of the buttons.
                        bottom = padding.calculateBottomPadding() + 152.dp,
                    ),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(images, key = { it.second.toString() }) { image ->
                        val (name, uri) = image
                        Box {
                            Card(
                                modifier = Modifier
                                    .clip(CardDefaults.shape)
                                    .combinedClickable(
                                        onClick = { enlarged = uri.toString() },
                                        onLongClick = { menuFor = uri.toString() },
                                    ),
                            ) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = null,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.6f)
                                        .background(Color.White)
                                        .padding(8.dp),
                                )
                                Text(
                                    text = name.substringBeforeLast('.'),
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                )
                            }
                            DropdownMenu(
                                expanded = menuFor == uri.toString(),
                                onDismissRequest = { menuFor = null },
                            ) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.rename)) },
                                    onClick = { menuFor = null; renaming = image },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.delete)) },
                                    onClick = { menuFor = null; deleting = image },
                                )
                            }
                        }
                    }
                }
            }
        }

        enlarged?.let { EnlargedImage(it.toUri(), onClose = { enlarged = null }) }

        renaming?.let { (name, uri) ->
            RenameDialog(
                name = name,
                onRename = { newName ->
                    renaming = null
                    fileOp(R.string.rename_failed) { renameImage(context, uri, newName) }
                },
                onDismiss = { renaming = null },
            )
        }

        deleting?.let { (name, uri) ->
            AlertDialog(
                onDismissRequest = { deleting = null },
                title = { Text(stringResource(R.string.delete_title, name.substringBeforeLast('.'))) },
                text = { Text(stringResource(R.string.delete_text)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            deleting = null
                            fileOp(R.string.delete_failed) { deleteImage(context, uri) }
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) { Text(stringResource(R.string.delete)) }
                },
                dismissButton = {
                    TextButton(onClick = { deleting = null }) { Text(stringResource(R.string.cancel)) }
                },
            )
        }
    }
}

/** Edits the file name; the extension is kept and shown as a fixed suffix. */
@Composable
private fun RenameDialog(name: String, onRename: (String) -> Unit, onDismiss: () -> Unit) {
    val ext = name.substringAfterLast('.', "").let { if (it.isEmpty()) "" else ".$it" }
    val base = name.removeSuffix(ext)
    var field by remember { mutableStateOf(TextFieldValue(base, TextRange(0, base.length))) }
    val newBase = field.text.trim()
    val valid = newBase.isNotEmpty() && '/' !in newBase && newBase != base
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { focus.requestFocus() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename)) },
        text = {
            OutlinedTextField(
                value = field,
                onValueChange = { field = it },
                label = { Text(stringResource(R.string.name)) },
                suffix = if (ext.isEmpty()) null else ({ Text(ext) }),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(onDone = { if (valid) onRename(newBase + ext) }),
                modifier = Modifier.focusRequester(focus),
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(newBase + ext) }, enabled = valid) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}

@Composable
private fun Message(text: String, padding: PaddingValues, action: @Composable () -> Unit = {}) {
    Column(
        modifier = Modifier.fillMaxSize().padding(padding).padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
        action()
    }
}

/**
 * Full-screen view for scanning: system bars hidden, maximum brightness, screen kept
 * on, and a white margin around the image so barcodes and QR codes keep the blank
 * "quiet zone" scanners need. Pinch to zoom (up to 5x), drag to move while zoomed.
 * Tap anywhere or press back to close.
 */
@Composable
internal fun EnlargedImage(uri: Uri, onClose: () -> Unit) {
    val window = LocalActivity.current?.window
    BackHandler(onBack = onClose)
    DisposableEffect(window) {
        if (window == null) return@DisposableEffect onDispose { }
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        window.attributes = window.attributes.apply {
            screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_FULL
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            bars.show(WindowInsetsCompat.Type.systemBars())
            window.attributes = window.attributes.apply {
                screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            }
            window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }
    // Zoom state: screen point = content point * scale + offset (origin top-left).
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    val zoom = rememberTransformableState { centroid, zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 5f)
        // Zoom around the point between the fingers, then apply the drag.
        val moved = centroid - (centroid - offset) * (newScale / scale) + panChange
        // Never let the zoomed image leave a gap at the screen edges.
        offset = Offset(
            moved.x.coerceIn(size.width * (1f - newScale), 0f),
            moved.y.coerceIn(size.height * (1f - newScale), 0f),
        )
        scale = newScale
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.White)
            .onSizeChanged { size = it }
            .transformable(zoom, canPan = { scale > 1f })
            .clickable(interactionSource = null, indication = null, onClick = onClose),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
                .windowInsetsPadding(WindowInsets.displayCutout),
            contentAlignment = Alignment.Center,
        ) {
            // The image may fill at most 80% each way, so it gets a white margin of at
            // least 10% on each side. That margin scales with the image and covers the
            // widest common quiet zone (EAN-13: 11 of 113 modules, about 9.7% a side).
            AsyncImage(
                model = uri,
                contentDescription = stringResource(R.string.enlarged_image),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(0.8f),
            )
        }
    }
}
