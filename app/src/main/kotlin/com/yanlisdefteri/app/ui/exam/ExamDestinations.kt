package com.yanlisdefteri.app.ui.exam

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.yanlisdefteri.app.R
import com.yanlisdefteri.app.exam.ExamGateway
import com.yanlisdefteri.app.exam.ExamSetupViewModel
import com.yanlisdefteri.app.exam.ExamStore
import com.yanlisdefteri.app.exam.ExamUiState
import com.yanlisdefteri.app.exam.ExamViewModel
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import java.time.Clock
import kotlin.random.Random

@Composable
internal fun ExamSetupDestination(
    gateway: ExamGateway,
    store: ExamStore,
    clock: Clock,
    onClose: () -> Unit,
    onOpenExam: () -> Unit,
) {
    val viewModel = viewModel { ExamSetupViewModel(createSavedStateHandle(), gateway, store, clock, Random.Default) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    LaunchedEffect(viewModel) { viewModel.enter() }
    LaunchedEffect(state.openExam) {
        if (state.openExam) {
            viewModel.examOpened()
            onOpenExam()
        }
    }
    ExamSetupScreen(
        state = state,
        onBack = onClose,
        onSubject = viewModel::selectSubject,
        onCount = viewModel::setCount,
        onMinutes = viewModel::setMinutes,
        onStart = viewModel::start,
        onRetry = viewModel::retry,
    )
}

@Composable
internal fun ExamDestination(
    gateway: ExamGateway,
    store: ExamStore,
    clock: Clock,
    onBackToSetup: () -> Unit,
    onLeave: () -> Unit,
    onSaved: () -> Unit,
) {
    val viewModel = viewModel { ExamViewModel(gateway, store, clock) }
    val state by viewModel.state.collectAsStateWithLifecycle()
    var askQuit by rememberSaveable { mutableStateOf(false) }
    LeaveWhenOver(state, onBackToSetup, onSaved)
    val running = state is ExamUiState.Solving || state is ExamUiState.Marking
    // Kurma ekranı yarım denemeyi yeniden açacağı için açılamayan denemeden özelliğin tamamından çıkılır.
    BackHandler {
        when {
            running -> askQuit = true
            state == ExamUiState.LoadFailed -> onLeave()
            state == ExamUiState.AllDeleted -> onBackToSetup()
        }
    }
    when (val current = state) {
        is ExamUiState.Solving -> {
            ExamSolvingScreen(current, onSelect = viewModel::select, onFinish = viewModel::finish)
        }

        is ExamUiState.Marking -> {
            ExamMarkingScreen(current, onMark = viewModel::mark, onSave = viewModel::save)
        }

        ExamUiState.LoadFailed -> {
            ExamLoadFailedScreen(onBack = onLeave, onRetry = viewModel::load)
        }

        ExamUiState.AllDeleted -> {
            ExamDeletedScreen(onBack = onBackToSetup)
        }

        ExamUiState.Loading, ExamUiState.Closed, ExamUiState.Saved -> {
            ExamBusyScreen()
        }
    }
    if (askQuit && running) {
        QuitDialog(
            onConfirm = {
                askQuit = false
                viewModel.quit()
            },
            onDismiss = { askQuit = false },
        )
    }
}

@Composable
private fun LeaveWhenOver(
    state: ExamUiState,
    onBackToSetup: () -> Unit,
    onSaved: () -> Unit,
) {
    LaunchedEffect(state) {
        when (state) {
            ExamUiState.Closed -> onBackToSetup()
            ExamUiState.Saved -> onSaved()
            else -> Unit
        }
    }
}

@Composable
private fun QuitDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    ConfirmDialog(
        title = stringResource(R.string.exam_quit_title),
        message = stringResource(R.string.exam_quit_message),
        confirmText = stringResource(R.string.exam_quit_confirm),
        dismissText = stringResource(R.string.exam_continue),
        onConfirm = onConfirm,
        onDismiss = onDismiss,
        destructive = true,
    )
}
