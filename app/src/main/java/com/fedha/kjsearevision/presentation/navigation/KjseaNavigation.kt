package com.fedha.kjsearevision.presentation.navigation

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.ui.graphics.vector.ImageVector

object KjseaRoutes {
    const val HOME = "home"
    const val SUBJECTS = "subjects"
    const val DOWNLOADS = "downloads"
    const val SAVED = "saved"
    const val SEARCH = "search"
    const val SETTINGS = "settings"

    const val ARG_LEARNING_AREA_ID = "learningAreaId"
    const val ARG_LEARNING_AREA_NAME = "learningAreaName"
    const val PAPERS = "papers/{$ARG_LEARNING_AREA_ID}?name={$ARG_LEARNING_AREA_NAME}"

    const val ARG_DOCUMENT_ID = "documentId"
    const val VIEWER = "viewer/{$ARG_DOCUMENT_ID}"

    fun papers(learningAreaId: String, learningAreaName: String): String =
        "papers/${Uri.encode(learningAreaId)}?name=${Uri.encode(learningAreaName)}"

    fun viewer(documentId: String): String =
        "viewer/${Uri.encode(documentId)}"
}

enum class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME(
        route = KjseaRoutes.HOME,
        label = "Home",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home
    ),
    SUBJECTS(
        route = KjseaRoutes.SUBJECTS,
        label = "Subjects",
        selectedIcon = Icons.AutoMirrored.Filled.MenuBook,
        unselectedIcon = Icons.AutoMirrored.Outlined.MenuBook
    ),
    DOWNLOADS(
        route = KjseaRoutes.DOWNLOADS,
        label = "Downloads",
        selectedIcon = Icons.Filled.DownloadDone,
        unselectedIcon = Icons.Outlined.DownloadForOffline
    ),
    SAVED(
        route = KjseaRoutes.SAVED,
        label = "Saved",
        selectedIcon = Icons.Filled.Bookmark,
        unselectedIcon = Icons.Outlined.BookmarkBorder
    )
}
