package com.fedha.kjsearevision.presentation.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.fedha.kjsearevision.BuildConfig
import com.fedha.kjsearevision.R
import com.fedha.kjsearevision.core.common.FormatUtils
import com.fedha.kjsearevision.core.util.ShareUtils
import com.fedha.kjsearevision.domain.model.CatalogInfo
import com.fedha.kjsearevision.domain.model.CatalogRefreshResult
import com.fedha.kjsearevision.domain.model.StorageSummary
import com.fedha.kjsearevision.domain.model.ThemeMode
import com.fedha.kjsearevision.domain.repository.CatalogRepository
import com.fedha.kjsearevision.domain.repository.DownloadRepository
import com.fedha.kjsearevision.domain.repository.RecentHistoryRepository
import com.fedha.kjsearevision.domain.repository.SettingsRepository
import com.fedha.kjsearevision.domain.usecase.RefreshCatalogUseCase
import com.fedha.kjsearevision.presentation.components.ConfirmActionDialog
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val catalogInfo: CatalogInfo = CatalogInfo(null, null, 0L),
    val storageSummary: StorageSummary = StorageSummary(0, 0L)
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    catalogRepository: CatalogRepository,
    downloadRepository: DownloadRepository,
    private val recentHistoryRepository: RecentHistoryRepository,
    private val refreshCatalogUseCase: RefreshCatalogUseCase
) : ViewModel() {

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val messages = _messages.asSharedFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.observeThemeMode(),
        catalogRepository.observeCatalogInfo(),
        downloadRepository.observeStorageSummary()
    ) { theme, info, storage ->
        SettingsUiState(themeMode = theme, catalogInfo = info, storageSummary = storage)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun refreshCatalog() {
        viewModelScope.launch {
            when (val result = refreshCatalogUseCase(force = true)) {
                is CatalogRefreshResult.Success -> {
                    _messages.tryEmit(
                        if (result.notModified) "Catalogue is already up to date."
                        else "Catalogue updated (${result.subjectCount} learning areas)."
                    )
                }
                is CatalogRefreshResult.Failure -> {
                    _messages.tryEmit(result.message)
                }
            }
        }
    }

    fun clearHistory() {
        viewModelScope.launch {
            recentHistoryRepository.clearHistory()
            _messages.tryEmit("Recently viewed history cleared.")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onManageDownloads: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showThemeDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { snackbarHostState.showSnackbar(it) }
    }

    if (showThemeDialog) {
        AlertDialog(
            onDismissRequest = { showThemeDialog = false },
            title = { Text("Appearance") },
            text = {
                Column {
                    ThemeMode.entries.forEach { mode ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.setThemeMode(mode)
                                    showThemeDialog = false
                                }
                                .padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            RadioButton(
                                selected = state.themeMode == mode,
                                onClick = {
                                    viewModel.setThemeMode(mode)
                                    showThemeDialog = false
                                }
                            )
                            Text(mode.label, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showThemeDialog = false }) { Text("Done") }
            }
        )
    }

    if (showClearHistoryDialog) {
        ConfirmActionDialog(
            title = "Clear recently viewed?",
            message = "This removes your local list of recently opened papers. Your downloads and bookmarks will not be affected.",
            confirmLabel = "Clear",
            onConfirm = {
                viewModel.clearHistory()
                showClearHistoryDialog = false
            },
            onDismiss = { showClearHistoryDialog = false }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy Policy") },
            text = {
                Text(
                    text = stringResource(R.string.privacy_policy_summary),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            dismissButton = {
                TextButton(onClick = {
                    ShareUtils.openExternalHttpsUrl(context, BuildConfig.PRIVACY_POLICY_URL)
                }) {
                    Text("Open web page")
                }
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = "Settings",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Back")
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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                SettingsSection(title = "Preferences & Storage") {
                    SettingsRow(
                        icon = Icons.Outlined.Palette,
                        title = "Theme",
                        subtitle = state.themeMode.label,
                        onClick = { showThemeDialog = true },
                        trailing = {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Outlined.Storage,
                        title = "Manage downloaded files",
                        subtitle = "${state.storageSummary.downloadedCount} files · ${FormatUtils.formatFileSize(state.storageSummary.totalBytes)}",
                        onClick = onManageDownloads,
                        trailing = {
                            Icon(Icons.Outlined.ChevronRight, contentDescription = null)
                        }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Outlined.DeleteOutline,
                        title = "Clear recently viewed history",
                        subtitle = "Removes your local reading history",
                        onClick = { showClearHistoryDialog = true }
                    )
                }
            }

            item {
                SettingsSection(title = "Catalogue") {
                    val lastSync = if (state.catalogInfo.lastSuccessfulFetchAt > 0L) {
                        "Last checked ${FormatUtils.formatEpochMillis(state.catalogInfo.lastSuccessfulFetchAt)}"
                    } else {
                        "Not checked yet"
                    }
                    val subtitle = buildString {
                        append(lastSync)
                        FormatUtils.formatIsoDate(state.catalogInfo.lastUpdated)?.let {
                            append(" · Updated $it")
                        }
                    }
                    SettingsRow(
                        icon = Icons.Outlined.Refresh,
                        title = "Refresh catalogue now",
                        subtitle = subtitle,
                        onClick = { if (!state.catalogInfo.isRefreshing) viewModel.refreshCatalog() },
                        trailing = {
                            if (state.catalogInfo.isRefreshing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp
                                )
                            }
                        }
                    )
                }
            }

            item {
                SettingsSection(title = "About & Sources") {
                    SettingsRow(
                        icon = Icons.Outlined.PrivacyTip,
                        title = "Privacy policy",
                        subtitle = "How data is handled on this device",
                        onClick = { showPrivacyDialog = true },
                        trailing = { Icon(Icons.Outlined.ChevronRight, contentDescription = null) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        title = "KNEC Official Website",
                        subtitle = BuildConfig.KNEC_URL,
                        onClick = { ShareUtils.openExternalHttpsUrl(context, BuildConfig.KNEC_URL) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.AutoMirrored.Outlined.OpenInNew,
                        title = "Ministry of Education Kenya",
                        subtitle = BuildConfig.MOE_URL,
                        onClick = { ShareUtils.openExternalHttpsUrl(context, BuildConfig.MOE_URL) }
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    SettingsRow(
                        icon = Icons.Outlined.Info,
                        title = "App version",
                        subtitle = "${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        onClick = {}
                    )
                }
            }

            // Independent-app disclaimer per PRD Section 14.2
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Independent app disclaimer",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = stringResource(R.string.disclaimer_text),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                content()
            }
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(22.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing?.invoke()
    }
}
