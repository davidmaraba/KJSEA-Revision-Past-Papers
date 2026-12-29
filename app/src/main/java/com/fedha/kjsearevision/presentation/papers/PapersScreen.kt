package com.fedha.kjsearevision.presentation.papers

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fedha.kjsearevision.core.util.AnalyticsTracker
import com.fedha.kjsearevision.domain.model.Document
import com.fedha.kjsearevision.domain.model.Paper
import com.fedha.kjsearevision.domain.repository.CatalogRepository
import com.fedha.kjsearevision.domain.usecase.DownloadDocumentUseCase
import com.fedha.kjsearevision.domain.usecase.ToggleBookmarkUseCase
import com.fedha.kjsearevision.presentation.components.DocumentActionCard
import com.fedha.kjsearevision.presentation.components.EmptyStateView
import com.fedha.kjsearevision.presentation.navigation.KjseaRoutes
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PapersUiState(
    val learningAreaId: String = "",
    val learningAreaName: String = "",
    val papers: List<Paper> = emptyList(),
    val years: List<Int> = emptyList(),
    val selectedYear: Int? = null
) {
    val groupedByYear: List<Pair<Int, List<Paper>>>
        get() {
            val filtered = if (selectedYear == null) papers else papers.filter { it.year == selectedYear }
            return filtered.groupBy { it.year }
                .entries
                .sortedByDescending { it.key }
                .map { it.key to it.value.sortedBy { p -> p.paperNumber } }
        }
}

@HiltViewModel
class PapersViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    catalogRepository: CatalogRepository,
    private val downloadDocumentUseCase: DownloadDocumentUseCase,
    private val toggleBookmarkUseCase: ToggleBookmarkUseCase,
    private val analyticsTracker: AnalyticsTracker
) : ViewModel() {

    private val learningAreaId: String = savedStateHandle.get<String>(KjseaRoutes.ARG_LEARNING_AREA_ID).orEmpty()
    private val learningAreaNameArg: String = savedStateHandle.get<String>(KjseaRoutes.ARG_LEARNING_AREA_NAME).orEmpty()
    private val selectedYear = MutableStateFlow<Int?>(null)

    init {
        if (learningAreaId.isNotBlank()) {
            analyticsTracker.trackLearningAreaOpened(learningAreaId)
        }
    }

    val uiState: StateFlow<PapersUiState> = combine(
        catalogRepository.observePapersForLearningArea(learningAreaId),
        selectedYear
    ) { papers, year ->
        val years = papers.map { it.year }.distinct().sortedDescending()
        val effectiveYear = year?.takeIf { it in years }
        PapersUiState(
            learningAreaId = learningAreaId,
            learningAreaName = papers.firstOrNull()?.learningAreaName ?: learningAreaNameArg,
            papers = papers,
            years = years,
            selectedYear = effectiveYear
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = PapersUiState(learningAreaId = learningAreaId, learningAreaName = learningAreaNameArg)
    )

    fun selectYear(year: Int?) {
        selectedYear.value = year
    }

    fun onPaperOpened(paperId: String) {
        analyticsTracker.trackPaperOpened(paperId)
    }

    fun download(documentId: String) {
        viewModelScope.launch { downloadDocumentUseCase(documentId) }
    }

    fun toggleBookmark(documentId: String) {
        viewModelScope.launch { toggleBookmarkUseCase(documentId) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PapersScreen(
    onBack: () -> Unit,
    onOpenDocument: (Document) -> Unit,
    viewModel: PapersViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = state.learningAreaName.ifBlank { "Papers" },
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (state.papers.isNotEmpty()) {
                        Text(
                            text = "${state.papers.size} ${if (state.papers.size == 1) "paper" else "papers"} available",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            navigationIcon = {
                IconButton(onClick = onBack) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = "Back"
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        if (state.years.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = state.selectedYear == null,
                        onClick = { viewModel.selectYear(null) },
                        label = { Text("All years") }
                    )
                }
                items(state.years) { year ->
                    FilterChip(
                        selected = state.selectedYear == year,
                        onClick = { viewModel.selectYear(if (state.selectedYear == year) null else year) },
                        label = { Text(year.toString()) }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (state.groupedByYear.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Outlined.FolderOpen,
                        title = "No papers available yet",
                        message = "Papers for this learning area will appear here once added to the catalogue."
                    )
                }
            } else {
                state.groupedByYear.forEach { (year, yearPapers) ->
                    item(key = "year_$year") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 4.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = MaterialTheme.shapes.small
                            ) {
                                Text(
                                    text = year.toString(),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                            Text(
                                text = "${yearPapers.size} ${if (yearPapers.size == 1) "paper" else "papers"}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    items(yearPapers, key = { it.id }) { paper ->
                        PaperCard(
                            paper = paper,
                            onOpenDocument = { doc ->
                                viewModel.onPaperOpened(paper.id)
                                onOpenDocument(doc)
                            },
                            onDownload = { docId -> viewModel.download(docId) },
                            onToggleBookmark = { docId -> viewModel.toggleBookmark(docId) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PaperCard(
    paper: Paper,
    onOpenDocument: (Document) -> Unit,
    onDownload: (String) -> Unit,
    onToggleBookmark: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = paper.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!paper.paperCode.isNullOrBlank()) {
                        Text(
                            text = "Code: ${paper.paperCode}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Show Question Paper and Marking Scheme as separate actions; omit missing types (PRD 6.3)
            paper.questionPaper?.let { qp ->
                DocumentActionCard(
                    document = qp,
                    onOpen = { onOpenDocument(qp) },
                    onDownload = { onDownload(qp.id) },
                    onToggleBookmark = { onToggleBookmark(qp.id) }
                )
            }
            paper.markingScheme?.let { ms ->
                DocumentActionCard(
                    document = ms,
                    onOpen = { onOpenDocument(ms) },
                    onDownload = { onDownload(ms.id) },
                    onToggleBookmark = { onToggleBookmark(ms.id) }
                )
            }
        }
    }
}
