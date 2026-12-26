package com.yanlisdefteri.app.ui.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.ui.components.TopHeader
import com.yanlisdefteri.app.ui.notebook.BulkStatus
import com.yanlisdefteri.app.ui.notebook.BulkTagScreen
import com.yanlisdefteri.app.ui.notebook.FilterScreen
import com.yanlisdefteri.app.ui.notebook.LocalFilterDispatcher
import com.yanlisdefteri.app.ui.notebook.NotebookActions
import com.yanlisdefteri.app.ui.notebook.NotebookError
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
import com.yanlisdefteri.core.notebook.EntryFilter
import java.time.Clock

private val FilterSaver = listSaver<EntryFilter, String>(save = { it.encode() }, restore = { decodeFilter(it) })

private class NotebookGraph(
    val navController: NavHostController,
    val source: NotebookSource,
    val clock: Clock,
    val onOpenQuestion: (String) -> Unit,
)

fun NavGraphBuilder.notebookGraph(
    navController: NavHostController,
    source: NotebookSource,
    onOpenQuestion: (String) -> Unit,
    onMakeA4: (List<String>) -> Unit,
    onSendAsPdf: (List<String>) -> Unit = onMakeA4,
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
    val dispatcher = LocalFilterDispatcher.current
    return viewModel(owner) { NotebookViewModel(createSavedStateHandle(), source, clock, dispatcher) }
}

@Composable
private fun NotebookGraph.Notebook(
    entry: NavBackStackEntry,
    onMakeA4: (List<String>) -> Unit,
) {
    val model = sharedViewModel(entry)
    val state by model.state.collectAsStateWithLifecycle()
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

/** Defter alt ekranları veri gelene kadar geri düğmeli başlıkla yükleniyor ya da hata gösterir. */
@Composable
private fun NotebookViewModel.WhenReady(
    title: String,
    onBack: () -> Unit,
    content: @Composable (NotebookUiState.Ready) -> Unit,
) {
    val current by state.collectAsStateWithLifecycle()
    val value = current
    if (value is NotebookUiState.Ready) {
        content(value)
        return
    }
    Column(Modifier.fillMaxSize()) {
        TopHeader(title = title, onBack = onBack)
        if (value == NotebookUiState.Failed) NotebookError(::retry) else NotebookLoading()
    }
}

@Composable
private fun NotebookGraph.Filter(entry: NavBackStackEntry) {
    val model = sharedViewModel(entry)
    var draft by rememberSaveable(stateSaver = FilterSaver) { mutableStateOf(model.filter) }
    val leave: () -> Unit = { navController.popBackStack<NotebookFilterRoute>(inclusive = true) }
    model.WhenReady(stringResource(R.string.filter_title), leave) { ready ->
        FilterScreen(
            filter = draft,
            questions = ready.all,
            today = ready.today,
            onFilterChange = { draft = it },
            onApply = {
                model.setFilter(draft)
                leave()
            },
            onBack = leave,
            curriculum = ready.curriculum,
        )
    }
}

@Composable
private fun NotebookGraph.Search(entry: NavBackStackEntry) {
    val model = sharedViewModel(entry)
    val leave: () -> Unit = { navController.popBackStack<NotebookSearchRoute>(inclusive = true) }
    model.WhenReady(stringResource(R.string.notebook_search), leave) { ready ->
        SearchScreen(
            questions = ready.all,
            curriculum = ready.curriculum,
            today = ready.today,
            onOpenQuestion = onOpenQuestion,
            onBack = leave,
        )
    }
}

@Composable
private fun NotebookGraph.BulkTag(entry: NavBackStackEntry) {
    val model = sharedViewModel(entry)
    val status by model.bulk.collectAsStateWithLifecycle()
    val leave: () -> Unit = { navController.popBackStack<BulkTagRoute>(inclusive = true) }
    model.WhenReady(stringResource(R.string.notebook_tag), leave) { ready ->
        val selected = ready.selection.mapNotNull { id -> ready.all.firstOrNull { it.id == id } }
        // Kayıt bitince ya da seçili soruların hepsi silinince deftere dönülür.
        LaunchedEffect(status, selected.isEmpty()) {
            if (status == BulkStatus.DONE || (selected.isEmpty() && status != BulkStatus.SAVING)) {
                model.resetBulk()
                leave()
            }
        }
        BulkTagScreen(
            selected = selected,
            all = ready.all,
            curriculum = ready.curriculum,
            status = status,
            onApply = model::applyTags,
            onBack = leave,
        )
    }
}

@Composable
private fun NotebookGraph.TeacherList(onSendAsPdf: (List<String>) -> Unit) {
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
