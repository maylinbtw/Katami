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
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.katami.app.R
import com.katami.app.di.AppContainer
import com.katami.app.ui.catalog.CatalogScreen
import com.katami.app.ui.catalog.CatalogViewModel
import com.katami.app.ui.catalog.NodeDetailScreen
import com.katami.app.ui.catalog.NodeDetailViewModel
import com.katami.app.ui.catalog.NodeEditorScreen
import com.katami.app.ui.catalog.NodeEditorViewModel
import com.katami.app.ui.components.ArchiveNavigation
import com.katami.app.ui.components.ArchiveTab
import com.katami.app.ui.components.BootScreen
import com.katami.app.ui.components.Scanlines
import com.katami.app.ui.components.TerminalBackdrop
import com.katami.app.ui.logs.LogEditorScreen
import com.katami.app.ui.logs.LogEditorViewModel
import com.katami.app.ui.family.FamilyScreen
import com.katami.app.ui.family.FamilyViewModel
import com.katami.app.ui.family.OwnershipSection
import com.katami.app.ui.family.PersonScreen
import com.katami.app.ui.family.PersonSelection
import com.katami.app.ui.marks.MarkEditor
import com.katami.app.ui.marks.MarkedPhoto
import com.katami.app.ui.marks.PhotoMarksViewModel
import com.katami.app.ui.interview.InterviewScreen
import com.katami.app.ui.search.SearchScreen
import com.katami.app.ui.transfer.TransferScreen
import com.katami.app.ui.transfer.TransferViewModel
import com.katami.app.ui.timeline.TimelineScreen
import com.katami.app.ui.timeline.TimelineViewModel

private val Catalog = ArchiveTab.CATALOG.route
private val Timeline = ArchiveTab.TIMELINE.route
private val Family = ArchiveTab.FAMILY.route
private val Search = ArchiveTab.SEARCH.route
private const val PersonDetail = "person/{id}"
private const val PhotoMarkEditor = "item/{id}/mark/{x}/{y}"
private const val Interview = "item/{id}/interview"
private const val Transfer = "transfer/{id}"
private const val Detail = "item/{id}"
private const val Editor = "editor/{id}"
private const val LogEditor = "item/{id}/log/new"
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
    val selectedTab = ArchiveTab.entries.firstOrNull { it.route == destination?.destination?.route }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            if (selectedTab != null) {
                ArchiveNavigation(selectedTab) { tab ->
                    if (tab != selectedTab) {
                        navController.navigate(tab.route) {
                            popUpTo(Catalog) { saveState = true }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                }
            }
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
                        onTransfer = { navController.navigate("transfer/0") { launchSingleTop = true } },
                        onOpen = { navController.navigate("item/$it") { launchSingleTop = true } }
                    )
                }
                composable(Timeline) {
                    val model = viewModel<TimelineViewModel> { TimelineViewModel(container.nodes) }
                    val state by model.state.collectAsStateWithLifecycle()
                    TimelineScreen(
                        state = state,
                        onOpen = { navController.navigate("item/$it") { launchSingleTop = true } }
                    )
                }
                composable(Family) {
                    val model = viewModel<FamilyViewModel> {
                        FamilyViewModel(container.family, container.nodes, container.logs)
                    }
                    FamilyScreen(
                        model,
                        onOpenPerson = { navController.navigate("person/$it") { launchSingleTop = true } },
                        onOpenItem = { navController.navigate("item/$it") { launchSingleTop = true } }
                    )
                }
                composable(Search) {
                    val model = viewModel<FamilyViewModel> {
                        FamilyViewModel(container.family, container.nodes, container.logs)
                    }
                    SearchScreen(model) { navController.navigate("item/$it") { launchSingleTop = true } }
                }
                composable(PersonDetail, arguments = listOf(navArgument(Id) { type = NavType.LongType })) { entry ->
                    val id = checkNotNull(entry.arguments).getLong(Id)
                    val model = viewModel<FamilyViewModel> {
                        FamilyViewModel(container.family, container.nodes, container.logs)
                    }
                    PersonScreen(
                        id,
                        model,
                        onBack = { navController.popBackStack() },
                        onOpenPerson = { navController.navigate("person/$it") { launchSingleTop = true } },
                        onOpenItem = { navController.navigate("item/$it") { launchSingleTop = true } }
                    )
                }
                composable(Detail, arguments = listOf(navArgument(Id) { type = NavType.LongType })) { entry ->
                    val id = checkNotNull(entry.arguments).getLong(Id)
                    val model = viewModel<NodeDetailViewModel> {
                        NodeDetailViewModel(
                            container.nodes, container.logs, container.voices, container.createVoicePlayer(), id
                        )
                    }
                    val state by model.state.collectAsStateWithLifecycle()
                    val records by model.records.collectAsStateWithLifecycle()
                    val playback by model.playback.collectAsStateWithLifecycle()
                    val people by container.family.people.collectAsStateWithLifecycle(initialValue = emptyList())
                    val photoMarks = viewModel<PhotoMarksViewModel> {
                        PhotoMarksViewModel(container.marks, container.voices, container.createVoicePlayer(), id)
                    }
                    val backLabel = remember(entry) {
                        when (navController.previousBackStackEntry?.destination?.route) {
                            Timeline -> R.string.back_to_timeline
                            Catalog -> R.string.back_to_catalog
                            else -> R.string.back
                        }
                    }
                    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.stopPlayback() }
                    NodeDetailScreen(
                        id = id,
                        state = state,
                        records = records,
                        playback = playback,
                        backLabel = backLabel,
                        people = people,
                        photo = { node ->
                            MarkedPhoto(node, photoMarks) { x, y ->
                                navController.navigate("item/$id/mark/$x/$y") { launchSingleTop = true }
                            }
                        },
                        ownership = { node ->
                            OwnershipSection(node.id, container.family) {
                                navController.navigate("person/$it") { launchSingleTop = true }
                            }
                        },
                        onBack = { navController.popBackStack() },
                        onEdit = { navController.navigate("editor/$id") { launchSingleTop = true } },
                        onAddLog = { navController.navigate("item/$id/log/new") { launchSingleTop = true } },
                        onInterview = { navController.navigate("item/$id/interview") { launchSingleTop = true } },
                        onExportCard = { navController.navigate("transfer/$id") { launchSingleTop = true } },
                        onPlayback = model::togglePlayback
                    )
                }
                composable(Transfer, arguments = listOf(navArgument(Id) { type = NavType.LongType })) { entry ->
                    val model = viewModel<TransferViewModel> { TransferViewModel(container.transfer) }
                    TransferScreen(
                        checkNotNull(entry.arguments).getLong(Id), model,
                        onBack = { navController.popBackStack() },
                        onOpenItem = {
                            navController.popBackStack()
                            navController.navigate("item/$it") { launchSingleTop = true }
                        }
                    )
                }
                composable(Interview, arguments = listOf(navArgument(Id) { type = NavType.LongType })) { entry ->
                    InterviewScreen(container, checkNotNull(entry.arguments).getLong(Id)) {
                        navController.popBackStack()
                    }
                }
                composable(PhotoMarkEditor, arguments = listOf(
                    navArgument(Id) { type = NavType.LongType },
                    navArgument("x") { type = NavType.FloatType },
                    navArgument("y") { type = NavType.FloatType }
                )) { entry ->
                    val args = checkNotNull(entry.arguments)
                    MarkEditor(container, args.getLong(Id), args.getFloat("x"), args.getFloat("y")) {
                        navController.popBackStack()
                    }
                }
                composable(LogEditor, arguments = listOf(navArgument(Id) { type = NavType.LongType })) { entry ->
                    val id = checkNotNull(entry.arguments).getLong(Id)
                    val model = viewModel<LogEditorViewModel> {
                        LogEditorViewModel(
                            container.logs,
                            container.voices,
                            container.createVoiceRecorder(),
                            container.createVoicePlayer(),
                            createSavedStateHandle(),
                            id
                        )
                    }
                    val state by model.state.collectAsStateWithLifecycle()
                    val family = viewModel<FamilyViewModel> {
                        FamilyViewModel(container.family, container.nodes, container.logs)
                    }
                    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { model.onHidden() }
                    LaunchedEffect(state.saved) {
                        if (state.saved) navController.popBackStack()
                    }
                    LogEditorScreen(
                        state = state,
                        model = model,
                        onBack = { navController.popBackStack() },
                        introduction = {
                            PersonSelection(stringResource(R.string.log_narrator), family, state.personId, model::setNarrator)
                        }
                    )
                }
                composable(Editor, arguments = listOf(navArgument(Id) { type = NavType.LongType })) { entry ->
                    val id = checkNotNull(entry.arguments).getLong(Id)
                    val model = viewModel<NodeEditorViewModel> {
                        NodeEditorViewModel(container.nodes, container.photos, container.voices, createSavedStateHandle(), id)
                    }
                    val family = viewModel<FamilyViewModel> {
                        FamilyViewModel(container.family, container.nodes, container.logs)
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
                        family = family,
                        onBack = { navController.popBackStack() }
                    )
                }
            }
            Scanlines()
        }
    }
}
