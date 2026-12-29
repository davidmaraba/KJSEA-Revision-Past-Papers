package com.fedha.kjsearevision.presentation.bookmarks

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fedha.kjsearevision.domain.model.BookmarkItem
import com.fedha.kjsearevision.domain.model.Document
import com.fedha.kjsearevision.domain.repository.BookmarkRepository
import com.fedha.kjsearevision.domain.usecase.DownloadDocumentUseCase
import com.fedha.kjsearevision.domain.usecase.ToggleBookmarkUseCase
import com.fedha.kjsearevision.presentation.components.DocumentActionCard
import com.fedha.kjsearevision.presentation.components.EmptyStateView
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class BookmarksViewModel @Inject constructor(
    bookmarkRepository: BookmarkRepository,
    private val downloadDocumentUseCase: DownloadDocumentUseCase,
    private val toggleBookmarkUseCase: ToggleBookmarkUseCase
) : ViewModel() {

    val bookmarks: StateFlow<List<BookmarkItem>> = bookmarkRepository.observeBookmarks()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    fun download(documentId: String) {
        viewModelScope.launch { downloadDocumentUseCase(documentId) }
    }

    fun removeBookmark(documentId: String) {
        viewModelScope.launch { toggleBookmarkUseCase(documentId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BookmarksScreen(
    onBrowseSubjects: () -> Unit,
    onOpenDocument: (Document) -> Unit,
    viewModel: BookmarksViewModel = hiltViewModel()
) {
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = "Saved",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (bookmarks.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Outlined.BookmarkBorder,
                        title = "No saved papers yet",
                        message = "Tap the bookmark icon on any question paper or marking scheme to keep it here for quick revision.",
                        actionLabel = "Browse subjects",
                        onAction = onBrowseSubjects
                    )
                }
            } else {
                items(bookmarks, key = { it.document.id }) { item ->
                    DocumentActionCard(
                        document = item.document,
                        onOpen = { onOpenDocument(item.document) },
                        onDownload = { viewModel.download(item.document.id) },
                        onToggleBookmark = { viewModel.removeBookmark(item.document.id) },
                        showContextSubtitle = true
                    )
                }
            }
        }
    }
}
