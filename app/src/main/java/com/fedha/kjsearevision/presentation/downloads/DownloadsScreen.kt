package com.fedha.kjsearevision.presentation.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fedha.kjsearevision.core.common.FormatUtils
import com.fedha.kjsearevision.domain.model.Document
import com.fedha.kjsearevision.domain.model.DownloadState
import com.fedha.kjsearevision.domain.model.StorageSummary
import com.fedha.kjsearevision.domain.repository.DownloadRepository
import com.fedha.kjsearevision.domain.usecase.CancelDownloadUseCase
import com.fedha.kjsearevision.domain.usecase.ClearAllDownloadsUseCase
import com.fedha.kjsearevision.domain.usecase.DeleteDownloadUseCase
import com.fedha.kjsearevision.domain.usecase.DownloadDocumentUseCase
import com.fedha.kjsearevision.presentation.components.ConfirmActionDialog
import com.fedha.kjsearevision.presentation.components.DocumentTypePill
import com.fedha.kjsearevision.presentation.components.DownloadStatusBadge
import com.fedha.kjsearevision.presentation.components.EmptyStateView
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class DownloadsUiState(
    val downloads: List<Document> = emptyList(),
    val storageSummary: StorageSummary = StorageSummary(0, 0L)
)

@HiltViewModel
class DownloadsViewModel @Inject constructor(
    downloadRepository: DownloadRepository,
    private val downloadDocumentUseCase: DownloadDocumentUseCase,
    private val cancelDownloadUseCase: CancelDownloadUseCase,
    private val deleteDownloadUseCase: DeleteDownloadUseCase,
    private val clearAllDownloadsUseCase: ClearAllDownloadsUseCase
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    val uiState: StateFlow<DownloadsUiState> = combine(
        downloadRepository.observeDownloads(),
        downloadRepository.observeStorageSummary()
    ) { docs, summary ->
        DownloadsUiState(downloads = docs, storageSummary = summary)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DownloadsUiState()
    )

    fun retry(documentId: String) {
        viewModelScope.launch { downloadDocumentUseCase(documentId) }
    }

    fun cancel(documentId: String) {
        viewModelScope.launch { cancelDownloadUseCase(documentId) }
    }

    fun deleteOne(documentId: String) {
        viewModelScope.launch {
            val ok = deleteDownloadUseCase(documentId)
            _messages.tryEmit(
                if (ok) "Removed offline copy. Bookmarks are kept."
                else "Close the document before deleting its offline copy."
            )
        }
    }

    fun clearAll() {
        viewModelScope.launch {
            val count = clearAllDownloadsUseCase()
            _messages.tryEmit(
                if (count > 0) "Deleted $count offline ${if (count == 1) "file" else "files"}. Bookmarks are kept."
                else "No downloaded files could be removed right now."
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DownloadsScreen(
    onBrowseSubjects: () -> Unit,
    onOpenDocument: (Document) -> Unit,
    viewModel: DownloadsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var pendingDeleteDoc by remember { mutableStateOf<Document?>(null) }
    var showClearAllDialog by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        viewModel.messages.collect { msg -> snackbarHostState.showSnackbar(msg) }
    }

    pendingDeleteDoc?.let { doc ->
        ConfirmActionDialog(
            title = "Delete offline copy?",
            message = "Remove \"${doc.learningAreaName} ${doc.year} ${doc.paperTitle} (${doc.type.displayLabel})\" from device storage? Any bookmark will be preserved.",
            confirmLabel = "Delete",
            onConfirm = {
                viewModel.deleteOne(doc.id)
                pendingDeleteDoc = null
            },
            onDismiss = { pendingDeleteDoc = null }
        )
    }

    if (showClearAllDialog) {
        ConfirmActionDialog(
            title = "Clear all downloads?",
            message = "This removes all ${state.storageSummary.downloadedCount} offline PDF files (${FormatUtils.formatFileSize(state.storageSummary.totalBytes)}). Your bookmarks and reading history will be kept.",
            confirmLabel = "Clear all",
            onConfirm = {
                viewModel.clearAll()
                showClearAllDialog = false
            },
            onDismiss = { showClearAllDialog = false }
        )
    }

    androidx.compose.material3.Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Downloads",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                actions = {
                    if (state.storageSummary.downloadedCount > 0) {
                        IconButton(onClick = { showClearAllDialog = true }) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = "Clear all downloads"
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (state.storageSummary.downloadedCount > 0 || state.downloads.isNotEmpty()) {
                item {
                    StorageSummaryCard(
                        summary = state.storageSummary,
                        onClearAll = if (state.storageSummary.downloadedCount > 0) {
                            { showClearAllDialog = true }
                        } else null
                    )
                }
            }

            if (state.downloads.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Outlined.DownloadForOffline,
                        title = "No offline papers yet",
                        message = "Download question papers or marking schemes to revise anytime without internet access.",
                        actionLabel = "Browse subjects",
                        onAction = onBrowseSubjects
                    )
                }
            } else {
                items(state.downloads, key = { it.id }) { doc ->
                    DownloadItemCard(
                        document = doc,
                        onOpen = { onOpenDocument(doc) },
                        onRetry = { viewModel.retry(doc.id) },
                        onCancel = { viewModel.cancel(doc.id) },
                        onDelete = { pendingDeleteDoc = doc }
                    )
                }
            }
        }
    }
}

@Composable
private fun StorageSummaryCard(
    summary: StorageSummary,
    onClearAll: (() -> Unit)?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Storage,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${summary.downloadedCount} offline ${if (summary.downloadedCount == 1) "file" else "files"}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Using ${FormatUtils.formatFileSize(summary.totalBytes)} of app storage",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (onClearAll != null) {
                TextButton(onClick = onClearAll) {
                    Text("Clear all")
                }
            }
        }
    }
}

@Composable
private fun DownloadItemCard(
    document: Document,
    onOpen: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(enabled = document.downloadState == DownloadState.DOWNLOADED || document.isListedOnline, onClick = onOpen),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        DocumentTypePill(type = document.type)
                        DownloadStatusBadge(
                            state = document.downloadState,
                            progress = document.downloadProgress,
                            isListedOnline = document.isListedOnline
                        )
                    }
                    Text(
                        text = document.learningAreaName,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildList {
                        add(document.year.toString())
                        add(document.paperTitle)
                        document.fileSizeBytes?.takeIf { it > 0L }?.let {
                            add(FormatUtils.formatFileSize(it))
                        }
                    }.joinToString(" · ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!document.isListedOnline) {
                        Text(
                            text = "No longer listed online — offline copy still readable",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (document.downloadState == DownloadState.FAILED && !document.downloadError.isNullOrBlank()) {
                        Text(
                            text = document.downloadError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                when {
                    document.downloadState.isActive -> {
                        IconButton(onClick = onCancel) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Cancel download"
                            )
                        }
                    }
                    document.downloadState == DownloadState.FAILED -> {
                        IconButton(onClick = onRetry) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = "Retry download",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(onClick = onCancel) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Dismiss failed download",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    else -> {
                        IconButton(onClick = onDelete) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete offline copy",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (document.downloadState.isActive) {
                if (document.downloadProgress > 0) {
                    LinearProgressIndicator(
                        progress = { document.downloadProgress / 100f },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                    )
                }
            }
        }
    }
}
