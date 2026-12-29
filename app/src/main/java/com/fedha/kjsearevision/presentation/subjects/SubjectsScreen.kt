package com.fedha.kjsearevision.presentation.subjects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import com.fedha.kjsearevision.domain.model.CatalogInfo
import com.fedha.kjsearevision.domain.model.LearningArea
import com.fedha.kjsearevision.domain.repository.CatalogRepository
import com.fedha.kjsearevision.domain.usecase.RefreshCatalogUseCase
import com.fedha.kjsearevision.presentation.components.EmptyStateView
import com.fedha.kjsearevision.presentation.components.StatusBanner
import com.fedha.kjsearevision.presentation.components.SubjectCard
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SubjectsUiState(
    val catalogInfo: CatalogInfo = CatalogInfo(null, null, 0L),
    val allLearningAreas: List<LearningArea> = emptyList(),
    val categories: List<String> = emptyList(),
    val selectedCategory: String? = null
) {
    val visibleLearningAreas: List<LearningArea>
        get() = if (selectedCategory == null) allLearningAreas
        else allLearningAreas.filter { it.category.equals(selectedCategory, ignoreCase = true) }
}

@HiltViewModel
class SubjectsViewModel @Inject constructor(
    catalogRepository: CatalogRepository,
    private val refreshCatalogUseCase: RefreshCatalogUseCase
) : ViewModel() {

    private val selectedCategory = MutableStateFlow<String?>(null)

    val uiState: StateFlow<SubjectsUiState> = combine(
        catalogRepository.observeCatalogInfo(),
        catalogRepository.observeLearningAreas(),
        selectedCategory
    ) { info, areas, category ->
        val categories = areas.mapNotNull { it.category?.trim()?.takeIf { c -> c.isNotEmpty() } }
            .distinct()
            .sorted()
        val effectiveCategory = category?.takeIf { it in categories }
        SubjectsUiState(
            catalogInfo = info,
            allLearningAreas = areas,
            categories = categories,
            selectedCategory = effectiveCategory
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SubjectsUiState()
    )

    fun selectCategory(category: String?) {
        selectedCategory.value = category
    }

    fun refresh() {
        viewModelScope.launch { refreshCatalogUseCase(force = true) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubjectsScreen(
    onSearchClick: () -> Unit,
    onLearningAreaClick: (LearningArea) -> Unit,
    viewModel: SubjectsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = "Learning Areas",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
            },
            actions = {
                IconButton(onClick = onSearchClick) {
                    Icon(Icons.Outlined.Search, contentDescription = "Search papers")
                }
                IconButton(
                    onClick = viewModel::refresh,
                    enabled = !state.catalogInfo.isRefreshing
                ) {
                    if (state.catalogInfo.isRefreshing) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Outlined.Refresh, contentDescription = "Refresh catalogue")
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        if (state.catalogInfo.isRefreshing && state.allLearningAreas.isNotEmpty()) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp))
        }

        if (state.categories.size > 1) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = state.selectedCategory == null,
                        onClick = { viewModel.selectCategory(null) },
                        label = { Text("All (${state.allLearningAreas.size})") }
                    )
                }
                items(state.categories) { category ->
                    FilterChip(
                        selected = state.selectedCategory == category,
                        onClick = {
                            viewModel.selectCategory(
                                if (state.selectedCategory == category) null else category
                            )
                        },
                        label = { Text(category) }
                    )
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val statusMsg = state.catalogInfo.statusMessage
            if (!statusMsg.isNullOrBlank()) {
                item {
                    StatusBanner(
                        message = statusMsg,
                        isOffline = state.catalogInfo.isOffline,
                        onRetry = viewModel::refresh
                    )
                }
            }

            if (state.visibleLearningAreas.isEmpty()) {
                item {
                    EmptyStateView(
                        icon = Icons.Outlined.CloudOff,
                        title = "No learning areas found",
                        message = "Refresh the catalogue when connected to load available subjects.",
                        actionLabel = "Refresh",
                        onAction = viewModel::refresh
                    )
                }
            } else {
                items(state.visibleLearningAreas, key = { it.id }) { area ->
                    SubjectCard(
                        learningArea = area,
                        onClick = { onLearningAreaClick(area) }
                    )
                }
            }
        }
    }
}
