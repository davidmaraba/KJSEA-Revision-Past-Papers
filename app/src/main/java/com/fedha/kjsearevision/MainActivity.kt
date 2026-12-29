package com.fedha.kjsearevision

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.fedha.kjsearevision.core.ads.AdConsentManager
import com.fedha.kjsearevision.core.designsystem.KjseaRevisionTheme
import com.fedha.kjsearevision.domain.model.ThemeMode
import com.fedha.kjsearevision.domain.repository.SettingsRepository
import com.fedha.kjsearevision.presentation.bookmarks.BookmarksScreen
import com.fedha.kjsearevision.presentation.downloads.DownloadsScreen
import com.fedha.kjsearevision.presentation.home.HomeScreen
import com.fedha.kjsearevision.presentation.navigation.BottomNavTab
import com.fedha.kjsearevision.presentation.navigation.KjseaRoutes
import com.fedha.kjsearevision.presentation.papers.PapersScreen
import com.fedha.kjsearevision.presentation.search.SearchScreen
import com.fedha.kjsearevision.presentation.settings.SettingsScreen
import com.fedha.kjsearevision.presentation.subjects.SubjectsScreen
import com.fedha.kjsearevision.presentation.viewer.PdfViewerScreen
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var adConsentManager: AdConsentManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        adConsentManager.gatherConsentAndInitialize(this)

        setContent {
            val themeMode by settingsRepository.observeThemeMode()
                .collectAsStateWithLifecycle(initialValue = ThemeMode.SYSTEM)
            val canRequestAds by adConsentManager.canRequestAds
                .collectAsStateWithLifecycle(initialValue = false)

            KjseaRevisionTheme(themeMode = themeMode) {
                KjseaApp(canRequestAds = canRequestAds)
            }
        }
    }
}

@Composable
private fun KjseaApp(canRequestAds: Boolean) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val showBottomBar = BottomNavTab.entries.any { it.route == currentRoute }

    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    BottomNavTab.entries.forEach { tab ->
                        val selected = currentRoute == tab.route
                        NavigationBarItem(
                            selected = selected,
                            onClick = { navigateToTab(tab.route) },
                            icon = {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label
                                )
                            },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        val contentModifier = if (showBottomBar) {
            val bottomPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding())
            Modifier
                .padding(bottomPadding)
                .consumeWindowInsets(bottomPadding)
        } else {
            Modifier
        }
        Box(modifier = contentModifier) {
            NavHost(
                navController = navController,
                startDestination = KjseaRoutes.HOME
            ) {
                composable(KjseaRoutes.HOME) {
                    HomeScreen(
                        canRequestAds = canRequestAds,
                        onSearchClick = { navController.navigate(KjseaRoutes.SEARCH) },
                        onSubjectsClick = { navigateToTab(KjseaRoutes.SUBJECTS) },
                        onDownloadsClick = { navigateToTab(KjseaRoutes.DOWNLOADS) },
                        onSavedClick = { navigateToTab(KjseaRoutes.SAVED) },
                        onSettingsClick = { navController.navigate(KjseaRoutes.SETTINGS) },
                        onLearningAreaClick = { area ->
                            navController.navigate(KjseaRoutes.papers(area.id, area.name))
                        },
                        onOpenDocument = { doc ->
                            navController.navigate(KjseaRoutes.viewer(doc.id))
                        }
                    )
                }

                composable(KjseaRoutes.SUBJECTS) {
                    SubjectsScreen(
                        onSearchClick = { navController.navigate(KjseaRoutes.SEARCH) },
                        onLearningAreaClick = { area ->
                            navController.navigate(KjseaRoutes.papers(area.id, area.name))
                        }
                    )
                }

                composable(KjseaRoutes.DOWNLOADS) {
                    DownloadsScreen(
                        onBrowseSubjects = { navigateToTab(KjseaRoutes.SUBJECTS) },
                        onOpenDocument = { doc ->
                            navController.navigate(KjseaRoutes.viewer(doc.id))
                        }
                    )
                }

                composable(KjseaRoutes.SAVED) {
                    BookmarksScreen(
                        onBrowseSubjects = { navigateToTab(KjseaRoutes.SUBJECTS) },
                        onOpenDocument = { doc ->
                            navController.navigate(KjseaRoutes.viewer(doc.id))
                        }
                    )
                }

                composable(KjseaRoutes.SEARCH) {
                    SearchScreen(
                        onBack = { navController.popBackStack() },
                        onOpenDocument = { doc ->
                            navController.navigate(KjseaRoutes.viewer(doc.id))
                        }
                    )
                }

                composable(KjseaRoutes.SETTINGS) {
                    SettingsScreen(
                        onBack = { navController.popBackStack() },
                        onManageDownloads = { navigateToTab(KjseaRoutes.DOWNLOADS) }
                    )
                }

                composable(
                    route = KjseaRoutes.PAPERS,
                    arguments = listOf(
                        navArgument(KjseaRoutes.ARG_LEARNING_AREA_ID) { type = NavType.StringType },
                        navArgument(KjseaRoutes.ARG_LEARNING_AREA_NAME) {
                            type = NavType.StringType
                            defaultValue = ""
                        }
                    )
                ) {
                    PapersScreen(
                        onBack = { navController.popBackStack() },
                        onOpenDocument = { doc ->
                            navController.navigate(KjseaRoutes.viewer(doc.id))
                        }
                    )
                }

                composable(
                    route = KjseaRoutes.VIEWER,
                    arguments = listOf(
                        navArgument(KjseaRoutes.ARG_DOCUMENT_ID) { type = NavType.StringType }
                    )
                ) {
                    PdfViewerScreen(
                        onBack = { navController.popBackStack() },
                        onSwitchDocument = { companionId ->
                            navController.navigate(KjseaRoutes.viewer(companionId)) {
                                popUpTo(KjseaRoutes.VIEWER) { inclusive = true }
                            }
                        }
                    )
                }
            }
        }
    }
}
