package com.katami.app.ui

import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.katami.app.di.AppContainer
import com.katami.app.ui.catalog.CatalogScreen
import com.katami.app.ui.catalog.CatalogViewModel
import com.katami.app.ui.catalog.NodeDetailScreen
import com.katami.app.ui.catalog.NodeDetailViewModel
import com.katami.app.ui.catalog.NodeEditorScreen
import com.katami.app.ui.catalog.NodeEditorViewModel
import com.katami.app.ui.components.ArchiveNavigation
import com.katami.app.ui.components.BootScreen
import com.katami.app.ui.components.Scanlines
import com.katami.app.ui.components.TerminalBackdrop

private const val Catalog = "catalog"
private const val Detail = "item/{id}"
private const val Editor = "editor/{id}"
private const val Id = "id"

@Composable
fun KatamiApp(container: AppContainer) {
    var bootComplete by rememberSaveable { mutableStateOf(false) }
    if (!bootComplete) {
        BootScreen(onComplete = { bootComplete = true })
        return
    }

    val navController = rememberNavController()
    val destination by navController.currentBackStackEntryAsState()
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (destination?.destination?.route == Catalog) ArchiveNavigation()
        }
    ) { insets ->
        Box(Modifier.fillMaxSize()) {
            TerminalBackdrop()
            NavHost(
                navController = navController,
                startDestination = Catalog,
                modifier = Modifier.fillMaxSize().padding(insets).consumeWindowInsets(insets),
                enterTransition = { fadeIn(tween(190)) + slideInVertically(tween(190)) { it / 60 } },
                exitTransition = { fadeOut(tween(120)) + slideOutVertically(tween(120)) { -it / 100 } }
            ) {
                composable(Catalog) {
                    val model = viewModel<CatalogViewModel> { CatalogViewModel(container.nodes) }
                    val state by model.state.collectAsStateWithLifecycle()
                    CatalogScreen(
                        state = state,
                        onAdd = { navController.navigate("editor/0") { launchSingleTop = true } },
                        onOpen = { navController.navigate("item/$it") { launchSingleTop = true } }
                    )
                }
                composable(Detail, arguments = listOf(navArgument(Id) { type = NavType.LongType })) { entry ->
                    val id = checkNotNull(entry.arguments).getLong(Id)
                    val model = viewModel<NodeDetailViewModel> { NodeDetailViewModel(container.nodes, id) }
                    val state by model.state.collectAsStateWithLifecycle()
                    NodeDetailScreen(
                        id = id,
                        state = state,
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate("editor/$id") { launchSingleTop = true } }
                    )
                }
                composable(Editor, arguments = listOf(navArgument(Id) { type = NavType.LongType })) { entry ->
                    val id = checkNotNull(entry.arguments).getLong(Id)
                    val model = viewModel<NodeEditorViewModel> {
                        NodeEditorViewModel(container.nodes, container.photos, createSavedStateHandle(), id)
                    }
                    val state by model.state.collectAsStateWithLifecycle()
                    LaunchedEffect(state.savedId) {
                        val savedId = state.savedId ?: return@LaunchedEffect
                        if (id == 0L) {
                            navController.navigate("item/$savedId") {
                                popUpTo(Catalog)
                                launchSingleTop = true
                            }
                        } else {
                            navController.popBackStack()
                        }
                    }
                    NodeEditorScreen(
                        editing = id != 0L,
                        state = state,
                        model = model,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
            Scanlines()
        }
    }
}
