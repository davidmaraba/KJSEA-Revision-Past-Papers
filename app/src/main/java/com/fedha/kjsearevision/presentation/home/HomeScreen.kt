package com.fedha.kjsearevision.presentation.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.DownloadDone
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fedha.kjsearevision.core.common.FormatUtils
import com.fedha.kjsearevision.domain.model.CatalogInfo
import com.fedha.kjsearevision.domain.model.Document
import com.fedha.kjsearevision.domain.model.LearningArea
import com.fedha.kjsearevision.domain.model.RecentItem
import com.fedha.kjsearevision.domain.model.StorageSummary
import com.fedha.kjsearevision.domain.repository.BookmarkRepository
import com.fedha.kjsearevision.domain.repository.CatalogRepository
import com.fedha.kjsearevision.domain.repository.DownloadRepository
import com.fedha.kjsearevision.domain.repository.RecentHistoryRepository
import com.fedha.kjsearevision.domain.usecase.RefreshCatalogUseCase
import com.fedha.kjsearevision.presentation.components.AdBannerSlot
import com.fedha.kjsearevision.presentation.components.DocumentTypePill
import com.fedha.kjsearevision.presentation.components.DownloadStatusBadge
import com.fedha.kjsearevision.presentation.components.EmptyStateView
import com.fedha.kjsearevision.presentation.components.StatusBanner
import com.fedha.kjsearevision.presentation.components.SubjectCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class HomeUiState(
    val catalogInfo: CatalogInfo = CatalogInfo(null, null, 0L),
    val learningAreas: List<LearningArea> = emptyList(),
    val recentItems: List<RecentItem> = emptyList(),
    val storageSummary: StorageSummary = StorageSummary(0, 0L),
    val bookmarkCount: Int = 0
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    catalogRepository: CatalogRepository,
    downloadRepository: DownloadRepository,
    bookmarkRepository: BookmarkRepository,
    recentHistoryRepository: RecentHistoryRepository,
    private val refreshCatalogUseCase: RefreshCatalogUseCase
) : ViewModel() {

    val uiState: StateFlow<HomeUiState> = combine(
        catalogRepository.observeCatalogInfo(),
        catalogRepository.observeLearningAreas(),
        recentHistoryRepository.observeRecentItems(limit = 6),
        downloadRepository.observeStorageSummary(),
        bookmarkRepository.observeBookmarks()
    ) { info, areas, recents, storage, bookmarks ->
        HomeUiState(
            catalogInfo = info,
            learningAreas = areas,
            recentItems = recents,
            storageSummary = storage,
            bookmarkCount = bookmarks.size
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState()
    )

    init {
        // Non-blocking background refresh on launch; cached DB content displays immediately
        refreshCatalog(force = false)
    }

    fun refreshCatalog(force: Boolean = true) {
        viewModelScope.launch {
            refreshCatalogUseCase(force = force)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    canRequestAds: Boolean,
    onSearchClick: () -> Unit,
    onSubjectsClick: () -> Unit,
    onDownloadsClick: () -> Unit,
    onSavedClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onLearningAreaClick: (LearningArea) -> Unit,
    onOpenDocument: (Document) -> Unit,
    viewModel: HomeViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = "KJSEA Revision",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Grade 9 Past Papers & Marking Schemes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            actions = {
                IconButton(
                    onClick = { viewModel.refreshCatalog(force = true) },
                    enabled = !state.catalogInfo.isRefreshing
                ) {
                    if (state.catalogInfo.isRefreshing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Refresh catalogue"
                        )
                    }
                }
                IconButton(onClick = onSettingsClick) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        if (state.catalogInfo.isRefreshing && state.learningAreas.isNotEmpty()) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
            )
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Concise hero revision banner with prominent search bar
            item {
                HomeHeroSearchCard(
                    onSearchClick = onSearchClick,
                    lastUpdated = FormatUtils.formatIsoDate(state.catalogInfo.lastUpdated),
                    subjectCount = state.learningAreas.size
                )
            }

            // Non-blocking offline / stale-content notice
            val statusMsg = state.catalogInfo.statusMessage
            if (!statusMsg.isNullOrBlank()) {
                item {
                    StatusBanner(
                        message = statusMsg,
                        isOffline = state.catalogInfo.isOffline,
                        onRetry = { viewModel.refreshCatalog(force = true) }
                    )
                }
            } else if (state.catalogInfo.isOffline && state.learningAreas.isNotEmpty()) {
                item {
                    StatusBanner(
                        message = "Offline mode — browsing saved catalogue and downloads.",
                        isOffline = true
                    )
                }
            }

            // Shortcuts: Downloads & Saved
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    ShortcutCard(
                        title = "Downloads",
                        subtitle = if (state.storageSummary.downloadedCount > 0) {
                            "${state.storageSummary.downloadedCount} · ${FormatUtils.formatFileSize(state.storageSummary.totalBytes)}"
                        } else {
                            "Offline papers"
                        },
                        icon = Icons.Outlined.DownloadDone,
                        onClick = onDownloadsClick,
                        modifier = Modifier.weight(1f)
                    )
                    ShortcutCard(
                        title = "Saved",
                        subtitle = if (state.bookmarkCount > 0) {
                            "${state.bookmarkCount} bookmarked"
                        } else {
                            "Quick access"
                        },
                        icon = Icons.Outlined.BookmarkBorder,
                        onClick = onSavedClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Continue reading / Recently viewed
            if (state.recentItems.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.History,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Continue reading",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(state.recentItems, key = { it.document.id }) { item ->
                                RecentDocumentCard(
                                    document = item.document,
                                    onClick = { onOpenDocument(item.document) }
                                )
                            }
                        }
                    }
                }
            }

            // Learning Areas section header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Learning areas",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (state.learningAreas.isNotEmpty()) {
                        TextButton(onClick = onSubjectsClick) {
                            Text("View all")
                        }
                    }
                }
            }

            if (state.learningAreas.isEmpty()) {
                item {
                    if (state.catalogInfo.isRefreshing) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator()
                                Text(
                                    text = "Loading KJSEA catalogue…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    } else {
                        EmptyStateView(
                            icon = Icons.Outlined.CloudOff,
                            title = "Catalogue unavailable",
                            message = state.catalogInfo.statusMessage
                                ?: "Connect to the internet to fetch the latest KJSEA past papers and marking schemes.",
                            actionLabel = "Try again",
                            onAction = { viewModel.refreshCatalog(force = true) }
                        )
                    }
                }
            } else {
                // Clean 2-column grid rows (scales cleanly with dynamic catalogue items)
                val rows = state.learningAreas.chunked(2)
                items(rows) { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SubjectCard(
                            learningArea = pair[0],
                            onClick = { onLearningAreaClick(pair[0]) },
                            compact = true,
                            modifier = Modifier.weight(1f)
                        )
                        if (pair.size > 1) {
                            SubjectCard(
                                learningArea = pair[1],
                                onClick = { onLearningAreaClick(pair[1]) },
                                compact = true,
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }

            // Non-disruptive ad slot strictly outside the PDF viewer
            item {
                AdBannerSlot(
                    canRequestAds = canRequestAds,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun HomeHeroSearchCard(
    onSearchClick: () -> Unit,
    lastUpdated: String?,
    subjectCount: Int
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = Color.Transparent
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(
                            Color(0xFF123A63),
                            Color(0xFF164C74)
                        )
                    )
                )
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Prepare with confidence",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                val subtitle = buildString {
                    if (subjectCount > 0) {
                        append("Browse $subjectCount learning areas")
                        if (!lastUpdated.isNullOrBlank()) append(" · Updated $lastUpdated")
                    } else {
                        append("Browse papers, read offline, and track marking schemes.")
                    }
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.86f)
                )
            }

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onSearchClick),
                shape = RoundedCornerShape(14.dp),
                color = Color.White
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = null,
                        tint = Color(0xFF4B5B6E)
                    )
                    Text(
                        text = "Search subjects, year, paper or scheme…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color(0xFF4B5B6E),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun ShortcutCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(MaterialTheme.colorScheme.secondaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun RecentDocumentCard(
    document: Document,
    onClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .width(236.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                DocumentTypePill(type = document.type)
                DownloadStatusBadge(
                    state = document.downloadState,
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
            Text(
                text = "${document.year} · ${document.paperTitle}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
