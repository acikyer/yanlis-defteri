package com.yanlisdefteri.app.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.ui.notebook.BulkStatus
import com.yanlisdefteri.app.ui.notebook.BulkTagScreen
import com.yanlisdefteri.app.ui.notebook.FilterScreen
import com.yanlisdefteri.app.ui.notebook.NotebookActions
import com.yanlisdefteri.app.ui.notebook.NotebookError
import com.yanlisdefteri.app.ui.notebook.NotebookFilter
import com.yanlisdefteri.app.ui.notebook.NotebookLoading
import com.yanlisdefteri.app.ui.notebook.NotebookScreen
import com.yanlisdefteri.app.ui.notebook.NotebookSource
import com.yanlisdefteri.app.ui.notebook.NotebookUiState
import com.yanlisdefteri.app.ui.notebook.NotebookViewModel
import com.yanlisdefteri.app.ui.notebook.SearchScreen
import com.yanlisdefteri.app.ui.notebook.TeacherActions
import com.yanlisdefteri.app.ui.notebook.TeacherListScreen
import com.yanlisdefteri.app.ui.notebook.TeacherListViewModel
import com.yanlisdefteri.app.ui.notebook.decodeFilter
import com.yanlisdefteri.app.ui.notebook.encode
import java.time.Clock

private val FilterSaver = listSaver<NotebookFilter, String>(save = { it.encode() }, restore = { decodeFilter(it) })

private class NotebookGraph(
    val navController: NavHostController,
    val source: NotebookSource,
    val clock: Clock,
    val onOpenQuestion: (Long) -> Unit,
)

fun NavGraphBuilder.notebookGraph(
    navController: NavHostController,
    source: NotebookSource,
    onOpenQuestion: (Long) -> Unit,
    onMakeA4: (List<Long>) -> Unit,
    onSendAsPdf: (List<Long>) -> Unit = onMakeA4,
    clock: Clock = Clock.systemDefaultZone(),
) {
    val graph = NotebookGraph(navController, source, clock, onOpenQuestion)
    composable<NotebookRoute> { entry -> graph.Notebook(entry, onMakeA4) }
    composable<NotebookFilterRoute> { entry -> graph.Filter(entry) }
    composable<NotebookSearchRoute> { entry -> graph.Search(entry) }
    composable<BulkTagRoute> { entry -> graph.BulkTag(entry) }
    composable<TeacherListRoute> { graph.TeacherList(onSendAsPdf) }
}

@Composable
private fun NotebookGraph.sharedViewModel(entry: NavBackStackEntry): NotebookViewModel {
    val owner = remember(entry) { navController.getBackStackEntry<NotebookRoute>() }
    return viewModel(owner) { NotebookViewModel(createSavedStateHandle(), source, clock) }
}

@Composable
private fun NotebookGraph.Notebook(
    entry: NavBackStackEntry,
    onMakeA4: (List<Long>) -> Unit,
) {
    val model = sharedViewModel(entry)
    val state by model.state.collectAsStateWithLifecycle()
    LifecycleResumeEffect(model) {
        model.refreshToday()
        onPauseOrDispose {}
    }
    NotebookScreen(
        state = state,
        actions =
            NotebookActions(
                onSearch = { navController.navigate(NotebookSearchRoute) { launchSingleTop = true } },
                onFilter = { navController.navigate(NotebookFilterRoute) { launchSingleTop = true } },
                onTeacherList = { navController.navigate(TeacherListRoute) { launchSingleTop = true } },
                onSelectSubject = model::setFilter,
                onOpenQuestion = onOpenQuestion,
                onToggle = model::toggleSelection,
                onSelectAll = model::selectAll,
                onClearSelection = model::clearSelection,
                onTag = {
                    model.resetBulk()
                    navController.navigate(BulkTagRoute) { launchSingleTop = true }
                },
                onMakeA4 = onMakeA4,
                onRetry = model::retry,
                onDismissNotice = model::dismissNotice,
            ),
    )
}

/** Defter alt ekranları veri gelene kadar yükleniyor ya da hata gösterir. */
@Composable
private fun NotebookViewModel.WhenReady(content: @Composable (NotebookUiState.Ready) -> Unit) {
    val current by state.collectAsStateWithLifecycle()
    when (val value = current) {
        NotebookUiState.Loading -> NotebookLoading()
        NotebookUiState.Failed -> NotebookError(::retry)
        is NotebookUiState.Ready -> content(value)
    }
}

@Composable
private fun NotebookGraph.Filter(entry: NavBackStackEntry) {
    val model = sharedViewModel(entry)
    var draft by rememberSaveable(stateSaver = FilterSaver) { mutableStateOf(model.filter) }
    model.WhenReady { ready ->
        FilterScreen(
            filter = draft,
            questions = ready.all,
            today = ready.today,
            onFilterChange = { draft = it },
            onApply = {
                model.setFilter(draft)
                navController.popBackStack<NotebookFilterRoute>(inclusive = true)
            },
            onBack = { navController.popBackStack<NotebookFilterRoute>(inclusive = true) },
        )
    }
}

@Composable
private fun NotebookGraph.Search(entry: NavBackStackEntry) {
    val model = sharedViewModel(entry)
    model.WhenReady { ready ->
        SearchScreen(
            questions = ready.all,
            today = ready.today,
            onOpenQuestion = onOpenQuestion,
            onBack = { navController.popBackStack<NotebookSearchRoute>(inclusive = true) },
        )
    }
}

@Composable
private fun NotebookGraph.BulkTag(entry: NavBackStackEntry) {
    val model = sharedViewModel(entry)
    val status by model.bulk.collectAsStateWithLifecycle()
    val leave: () -> Unit = { navController.popBackStack<BulkTagRoute>(inclusive = true) }
    model.WhenReady { ready ->
        val selected = ready.selection.mapNotNull { id -> ready.all.firstOrNull { it.id == id } }
        // Kayıt bitince ya da seçili soruların hepsi silinince deftere dönülür.
        LaunchedEffect(status, selected.isEmpty()) {
            if (status == BulkStatus.DONE || selected.isEmpty()) {
                model.resetBulk()
                leave()
            }
        }
        BulkTagScreen(
            selected = selected,
            all = ready.all,
            topics = model.topics,
            status = status,
            onApply = model::applyTags,
            onBack = leave,
        )
    }
}

@Composable
private fun NotebookGraph.TeacherList(onSendAsPdf: (List<Long>) -> Unit) {
    val model = viewModel { TeacherListViewModel(createSavedStateHandle(), source, clock) }
    val state by model.state.collectAsStateWithLifecycle()
    TeacherListScreen(
        state = state,
        actions =
            TeacherActions(
                onBack = { navController.popBackStack<TeacherListRoute>(inclusive = true) },
                onOpenQuestion = onOpenQuestion,
                onAsked = model::markAsked,
                onUndo = model::undo,
                onDismissUndo = model::dismissUndo,
                onDismissError = model::dismissError,
                onSendAsPdf = onSendAsPdf,
                onRetry = model::retry,
            ),
    )
}
