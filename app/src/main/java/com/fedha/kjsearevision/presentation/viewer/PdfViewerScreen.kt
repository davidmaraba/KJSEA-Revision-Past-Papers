package com.fedha.kjsearevision.presentation.viewer

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fedha.kjsearevision.core.common.FormatUtils
import com.fedha.kjsearevision.core.common.SafeUrlResolver
import com.fedha.kjsearevision.core.util.AnalyticsTracker
import com.fedha.kjsearevision.core.util.PdfFileValidator
import com.fedha.kjsearevision.core.util.ShareUtils
import com.fedha.kjsearevision.data.download.FileStorageManager
import com.fedha.kjsearevision.di.DownloadClient
import com.fedha.kjsearevision.domain.model.Document
import com.fedha.kjsearevision.domain.model.DocumentType
import com.fedha.kjsearevision.domain.model.DownloadState
import com.fedha.kjsearevision.domain.repository.CatalogRepository
import com.fedha.kjsearevision.domain.repository.DownloadRepository
import com.fedha.kjsearevision.domain.usecase.DownloadDocumentUseCase
import com.fedha.kjsearevision.domain.usecase.RecordRecentViewUseCase
import com.fedha.kjsearevision.domain.usecase.ToggleBookmarkUseCase
import com.fedha.kjsearevision.presentation.components.EmptyStateView
import com.fedha.kjsearevision.presentation.navigation.KjseaRoutes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.UnknownHostException
import javax.inject.Inject

sealed interface PdfLoadState {
    data class Loading(val message: String, val progressPercent: Int? = null) : PdfLoadState
    data class Ready(val file: File, val pageCount: Int, val isOfflineCopy: Boolean) : PdfLoadState
    data class Error(val title: String, val message: String, val isOfflineError: Boolean = false) : PdfLoadState
}

data class PdfViewerUiState(
    val document: Document? = null,
    val companionDocument: Document? = null,
    val loadState: PdfLoadState = PdfLoadState.Loading("Opening document…")
)

@HiltViewModel
class PdfViewerViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: CatalogRepository,
    private val downloadRepository: DownloadRepository,
    private val fileStorageManager: FileStorageManager,
    @param:DownloadClient private val okHttpClient: OkHttpClient,
    private val downloadDocumentUseCase: DownloadDocumentUseCase,
    private val toggleBookmarkUseCase: ToggleBookmarkUseCase,
    private val recordRecentViewUseCase: RecordRecentViewUseCase,
    private val analyticsTracker: AnalyticsTracker
) : ViewModel() {

    private val documentId: String = savedStateHandle.get<String>(KjseaRoutes.ARG_DOCUMENT_ID).orEmpty()

    private val _uiState = MutableStateFlow(PdfViewerUiState())
    val uiState: StateFlow<PdfViewerUiState> = _uiState.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    private var pdfSourceFile: File? = null
    private var lastLoadedOffline: Boolean = false

    init {
        downloadRepository.markDocumentOpen(documentId)
        viewModelScope.launch {
            catalogRepository.observeDocument(documentId).collectLatest { doc ->
                val companion = doc?.let { catalogRepository.getCompanionDocument(it) }
                _uiState.value = _uiState.value.copy(
                    document = doc,
                    companionDocument = companion
                )
            }
        }
        loadDocument()
    }

    fun loadDocument(forceRedownload: Boolean = false) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                loadState = PdfLoadState.Loading("Preparing document…")
            )
            val doc = catalogRepository.getDocumentById(documentId)
            if (doc == null) {
                _uiState.value = _uiState.value.copy(
                    loadState = PdfLoadState.Error(
                        title = "Document not found",
                        message = "This paper is no longer available on this device or in the catalogue."
                    )
                )
                return@launch
            }

            val companion = catalogRepository.getCompanionDocument(doc)
            _uiState.value = _uiState.value.copy(document = doc, companionDocument = companion)

            // 1. Prefer verified offline downloaded file
            val localFile = doc.localPath?.let { File(it) }
            if (!forceRedownload && localFile != null && localFile.exists() && PdfFileValidator.hasPdfHeader(localFile)) {
                openLocalPdfFile(doc, localFile, isOfflineCopy = true)
                return@launch
            }

            // 2. If offline copy missing and no longer listed online
            if (!doc.isListedOnline) {
                _uiState.value = _uiState.value.copy(
                    loadState = PdfLoadState.Error(
                        title = "No longer listed online",
                        message = "This document was removed from the online catalogue and no offline copy is saved."
                    )
                )
                return@launch
            }

            // 3. Check viewer cache (avoids re-downloading while revising)
            val cacheFile = fileStorageManager.viewerCacheFileFor(doc.id)
            if (!forceRedownload && cacheFile.exists() && PdfFileValidator.hasPdfHeader(cacheFile)) {
                openLocalPdfFile(doc, cacheFile, isOfflineCopy = false)
                return@launch
            }

            // 4. Validate HTTPS URL before streaming
            if (!SafeUrlResolver.isSafeHttpsUrl(doc.remoteUrl)) {
                _uiState.value = _uiState.value.copy(
                    loadState = PdfLoadState.Error(
                        title = "Invalid document link",
                        message = "The link for this document is not a safe HTTPS address."
                    )
                )
                return@launch
            }

            // 5. Stream PDF into viewer cache file (never loads entire PDF into memory)
            fetchToCacheAndOpen(doc, cacheFile)
        }
    }

    private suspend fun fetchToCacheAndOpen(doc: Document, cacheFile: File) {
        val tempFile = File(cacheFile.parentFile, cacheFile.name + ".tmp")
        val fetchResult = withContext(Dispatchers.IO) {
            try {
                val request = Request.Builder().url(doc.remoteUrl).get().build()
                okHttpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        val msg = if (response.code == 404) {
                            "This PDF is currently unavailable on the server (404)."
                        } else {
                            "Server returned HTTP ${response.code}. Please try again."
                        }
                        return@withContext PdfLoadState.Error("Unable to load PDF", msg)
                    }
                    val body = response.body
                        ?: return@withContext PdfLoadState.Error("Empty document", "The server returned an empty PDF file.")

                    val contentLength = body.contentLength().takeIf { it > 0L }
                    if (!fileStorageManager.hasSufficientSpace(contentLength)) {
                        return@withContext PdfLoadState.Error(
                            title = "Low storage space",
                            message = "Free up space in Downloads before opening this PDF (${FormatUtils.formatFileSize(contentLength)})."
                        )
                    }

                    fileStorageManager.deleteFileQuietly(tempFile)
                    var totalRead = 0L
                    var lastPercent = -1

                    body.byteStream().use { input ->
                        FileOutputStream(tempFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var read: Int
                            while (input.read(buffer).also { read = it } != -1) {
                                output.write(buffer, 0, read)
                                totalRead += read
                                if (contentLength != null) {
                                    val percent = ((totalRead * 100L) / contentLength).toInt().coerceIn(0, 100)
                                    if (percent != lastPercent && (percent - lastPercent >= 3 || percent == 100)) {
                                        lastPercent = percent
                                        _uiState.value = _uiState.value.copy(
                                            loadState = PdfLoadState.Loading(
                                                message = "Loading PDF… ${FormatUtils.formatFileSize(totalRead)} / ${FormatUtils.formatFileSize(contentLength)}",
                                                progressPercent = percent
                                            )
                                        )
                                    }
                                }
                            }
                            output.flush()
                        }
                    }

                    if (!PdfFileValidator.isValidPdfFile(tempFile, expectedContentLength = contentLength)) {
                        fileStorageManager.deleteFileQuietly(tempFile)
                        return@withContext PdfLoadState.Error(
                            title = "Corrupt or unsupported PDF",
                            message = "The downloaded file did not appear to be a valid PDF. Tap retry to load again."
                        )
                    }

                    if (cacheFile.exists()) cacheFile.delete()
                    if (!tempFile.renameTo(cacheFile)) {
                        fileStorageManager.deleteFileQuietly(tempFile)
                        return@withContext PdfLoadState.Error(
                            title = "Could not open PDF",
                            message = "Unable to store a temporary copy of this document."
                        )
                    }
                    fileStorageManager.pruneOldViewerCache()
                    null
                }
            } catch (e: UnknownHostException) {
                fileStorageManager.deleteFileQuietly(tempFile)
                PdfLoadState.Error(
                    title = "You are offline",
                    message = "Connect to the internet to open this PDF, or open a downloaded paper from Downloads.",
                    isOfflineError = true
                )
            } catch (e: IOException) {
                fileStorageManager.deleteFileQuietly(tempFile)
                PdfLoadState.Error(
                    title = "Network error",
                    message = "Could not finish loading this PDF. Check your connection and retry.",
                    isOfflineError = true
                )
            }
        }

        if (fetchResult != null) {
            _uiState.value = _uiState.value.copy(loadState = fetchResult)
        } else {
            openLocalPdfFile(doc, cacheFile, isOfflineCopy = false)
        }
    }

    private suspend fun openLocalPdfFile(doc: Document, file: File, isOfflineCopy: Boolean) {
        val pageCountResult = withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer -> renderer.pageCount }
                }
            }
        }

        pageCountResult.onSuccess { count ->
            if (count <= 0) {
                _uiState.value = _uiState.value.copy(
                    loadState = PdfLoadState.Error(
                        title = "Empty document",
                        message = "This PDF contains no readable pages."
                    )
                )
            } else {
                pdfSourceFile = file
                lastLoadedOffline = isOfflineCopy
                _uiState.value = _uiState.value.copy(
                    loadState = PdfLoadState.Ready(
                        file = file,
                        pageCount = count,
                        isOfflineCopy = isOfflineCopy
                    )
                )
                recordRecentViewUseCase(doc.id)
                analyticsTracker.trackDocumentOpened(doc.id, doc.type.wireValue, offline = isOfflineCopy)
            }
        }.onFailure {
            if (!isOfflineCopy) {
                fileStorageManager.deleteFileQuietly(file)
            }
            _uiState.value = _uiState.value.copy(
                loadState = PdfLoadState.Error(
                    title = "Unable to display PDF",
                    message = "This file may be corrupt or unsupported on this Android version. Try reloading."
                )
            )
        }
    }

    fun downloadForOffline() {
        viewModelScope.launch {
            downloadDocumentUseCase(documentId)
            _messages.tryEmit("Downloading for offline reading…")
        }
    }

    fun toggleBookmark() {
        viewModelScope.launch {
            val added = toggleBookmarkUseCase(documentId)
            _messages.tryEmit(if (added) "Added to Saved" else "Removed from Saved")
        }
    }

    fun share(context: android.content.Context) {
        val doc = _uiState.value.document ?: return
        val file = pdfSourceFile
        if (file != null && file.exists()) {
            val ok = ShareUtils.sharePdfFile(context, file, doc.title)
            if (!ok) _messages.tryEmit("Unable to share this PDF.")
        } else {
            val ok = ShareUtils.shareDocumentLink(context, doc.remoteUrl, doc.title)
            if (!ok) _messages.tryEmit("Unable to share this document.")
        }
    }

    override fun onCleared() {
        downloadRepository.markDocumentClosed(documentId)
        super.onCleared()
    }
}

/**
 * Thread-safe, memory-bounded wrapper around Android's PdfRenderer.
 * Never loads full PDF bytes into memory; caches rendered page bitmaps in an LRU cache.
 */
private class SafePdfPageRenderer(
    private val file: File
) : AutoCloseable {
    private val mutex = Mutex()
    private val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(pfd)
    val pageCount: Int = renderer.pageCount

    private val pageAspectRatios = FloatArray(pageCount) { 0f }

    // Bound bitmap cache to ~20 MB (friendly for entry-level Android devices)
    private val maxCacheKb = 20 * 1024
    private val bitmapCache = object : LruCache<Int, Bitmap>(maxCacheKb) {
        override fun sizeOf(key: Int, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    suspend fun getPageAspectRatio(index: Int): Float {
        if (index !in 0 until pageCount) return 0.707f
        val cached = pageAspectRatios[index]
        if (cached > 0f) return cached
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                if (pageAspectRatios[index] > 0f) return@withLock pageAspectRatios[index]
                renderer.openPage(index).use { page ->
                    val ratio = if (page.height > 0) page.width.toFloat() / page.height.toFloat() else 0.707f
                    pageAspectRatios[index] = ratio
                    ratio
                }
            }
        }
    }

    suspend fun renderPage(index: Int, targetWidthPx: Int): Bitmap? {
        if (index !in 0 until pageCount) return null
        bitmapCache.get(index)?.let { if (!it.isRecycled) return it }
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                bitmapCache.get(index)?.let { if (!it.isRecycled) return@withLock it }
                runCatching {
                    renderer.openPage(index).use { page ->
                        val width = targetWidthPx.coerceIn(480, 1800)
                        val scale = width.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val height = (page.height * scale).toInt().coerceIn(200, 3200)
                        pageAspectRatios[index] = page.width.toFloat() / page.height.coerceAtLeast(1).toFloat()

                        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        Canvas(bitmap).drawColor(AndroidColor.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmapCache.put(index, bitmap)
                        bitmap
                    }
                }.getOrNull()
            }
        }
    }

    override fun close() {
        bitmapCache.evictAll()
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PdfViewerScreen(
    onBack: () -> Unit,
    onSwitchDocument: (String) -> Unit,
    viewModel: PdfViewerViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    var showJumpDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    val listState = rememberLazyListState()
    val currentPageIndex by remember {
        derivedStateOf { listState.firstVisibleItemIndex }
    }
    val scope = rememberCoroutineScope()

    val readyState = state.loadState as? PdfLoadState.Ready
    if (showJumpDialog && readyState != null) {
        JumpToPageDialog(
            pageCount = readyState.pageCount,
            currentPage = currentPageIndex + 1,
            onJump = { targetPage ->
                showJumpDialog = false
                scope.launch { listState.scrollToItem((targetPage - 1).coerceIn(0, readyState.pageCount - 1)) }
            },
            onDismiss = { showJumpDialog = false }
        )
    }

    // NO ADS anywhere in the PDF viewer (PRD Section 6.4 & 14.4)
    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        topBar = {
            TopAppBar(
                title = {
                    val doc = state.document
                    Column {
                        Text(
                            text = doc?.let { "${it.learningAreaName} ${it.year}" } ?: "PDF Viewer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (doc != null) {
                            Text(
                                text = "${doc.paperTitle} · ${doc.type.displayLabel}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    val doc = state.document
                    if (doc != null) {
                        when (doc.downloadState) {
                            DownloadState.DOWNLOADED -> {
                                IconButton(onClick = {}, enabled = false) {
                                    Icon(
                                        imageVector = Icons.Outlined.CheckCircle,
                                        contentDescription = "Downloaded for offline use",
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                            }
                            DownloadState.QUEUED, DownloadState.DOWNLOADING -> {
                                Box(
                                    modifier = Modifier.size(48.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp
                                    )
                                }
                            }
                            else -> {
                                IconButton(onClick = viewModel::downloadForOffline) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = "Download for offline use"
                                    )
                                }
                            }
                        }

                        IconButton(onClick = viewModel::toggleBookmark) {
                            Icon(
                                imageVector = if (doc.isBookmarked) Icons.Filled.Bookmark
                                else Icons.Outlined.BookmarkBorder,
                                contentDescription = if (doc.isBookmarked) "Remove bookmark" else "Bookmark document",
                                tint = if (doc.isBookmarked) MaterialTheme.colorScheme.secondary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }

                        IconButton(onClick = { viewModel.share(context) }) {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = "Share document"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        },
        floatingActionButton = {
            val companion = state.companionDocument
            if (companion != null && readyState != null) {
                ExtendedFloatingActionButton(
                    onClick = { onSwitchDocument(companion.id) },
                    icon = { Icon(Icons.Outlined.SwapHoriz, contentDescription = null) },
                    text = {
                        Text(
                            if (companion.type == DocumentType.MARKING_SCHEME) "Marking Scheme"
                            else "Question Paper"
                        )
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (val load = state.loadState) {
                is PdfLoadState.Loading -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator()
                        Text(
                            text = load.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        load.progressPercent?.let { pct ->
                            LinearProgressIndicator(
                                progress = { pct / 100f },
                                modifier = Modifier
                                    .width(220.dp)
                                    .height(4.dp)
                            )
                        }
                    }
                }

                is PdfLoadState.Error -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EmptyStateView(
                            icon = if (load.isOfflineError) Icons.Outlined.CloudOff else Icons.Outlined.ErrorOutline,
                            title = load.title,
                            message = load.message,
                            actionLabel = "Retry",
                            onAction = { viewModel.loadDocument(forceRedownload = true) }
                        )
                        val companion = state.companionDocument
                        if (companion != null) {
                            OutlinedButton(onClick = { onSwitchDocument(companion.id) }) {
                                Text(
                                    if (companion.type == DocumentType.MARKING_SCHEME) "Open Marking Scheme"
                                    else "Open Question Paper"
                                )
                            }
                        }
                    }
                }

                is PdfLoadState.Ready -> {
                    PdfCanvas(
                        file = load.file,
                        listState = listState
                    )

                    // Page counter pill (tap to jump to a specific page)
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(16.dp)
                            .clickable { showJumpDialog = true },
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.88f),
                        shadowElevation = 4.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Outlined.MenuBook,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "${(currentPageIndex + 1).coerceAtMost(load.pageCount)} / ${load.pageCount}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.inverseOnSurface
                            )
                            if (load.isOfflineCopy) {
                                Text(
                                    text = "· Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.inverseOnSurface.copy(alpha = 0.8f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfCanvas(
    file: File,
    listState: androidx.compose.foundation.lazy.LazyListState
) {
    val renderer = remember(file.absolutePath, file.lastModified()) {
        runCatching { SafePdfPageRenderer(file) }.getOrNull()
    }

    DisposableEffect(renderer) {
        onDispose { renderer?.close() }
    }

    if (renderer == null) {
        EmptyStateView(
            icon = Icons.Outlined.ErrorOutline,
            title = "Cannot render PDF",
            message = "This PDF file could not be opened on this device."
        )
        return
    }

    val config = LocalConfiguration.current
    val density = LocalDensity.current
    val targetWidthPx = remember(config.screenWidthDp, density) {
        with(density) { (config.screenWidthDp.dp.toPx() * 1.4f).toInt().coerceIn(720, 1600) }
    }

    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val newScale = (scale * zoomChange).coerceIn(1f, 3.5f)
        scale = newScale
        offset = if (newScale > 1.01f) {
            val maxPanX = (newScale - 1f) * 600f
            Offset(
                x = (offset.x + panChange.x).coerceIn(-maxPanX, maxPanX),
                y = offset.y
            )
        } else {
            Offset.Zero
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.1f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.0f
                        }
                    }
                )
            }
            .transformable(state = transformState, canPan = { scale > 1.01f })
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                },
            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(count = renderer.pageCount, key = { it }) { pageIndex ->
                PdfPageItem(
                    renderer = renderer,
                    pageIndex = pageIndex,
                    targetWidthPx = targetWidthPx
                )
            }
            item { Spacer(modifier = Modifier.height(72.dp)) }
        }
    }
}

@Composable
private fun PdfPageItem(
    renderer: SafePdfPageRenderer,
    pageIndex: Int,
    targetWidthPx: Int
) {
    val aspectRatio by produceState(initialValue = 0.707f, key1 = renderer, key2 = pageIndex) {
        value = renderer.getPageAspectRatio(pageIndex)
    }
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = renderer, key2 = pageIndex, key3 = targetWidthPx) {
        value = renderer.renderPage(pageIndex, targetWidthPx)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio.coerceIn(0.4f, 2.0f)),
        shape = RoundedCornerShape(6.dp),
        color = Color.White,
        shadowElevation = 2.dp
    ) {
        val current = bitmap
        if (current != null && !current.isRecycled) {
            Image(
                bitmap = current.asImageBitmap(),
                contentDescription = "Page ${pageIndex + 1}",
                contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
            }
        }
    }
}

@Composable
private fun JumpToPageDialog(
    pageCount: Int,
    currentPage: Int,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf(currentPage.toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Go to page") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { if (it.all { ch -> ch.isDigit() }) input = it },
                label = { Text("Page (1–$pageCount)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
        },
        confirmButton = {
            Button(
                onClick = {
                    val target = input.toIntOrNull()
                    if (target != null && target in 1..pageCount) {
                        onJump(target)
                    } else {
                        onDismiss()
                    }
                }
            ) {
                Text("Go")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
