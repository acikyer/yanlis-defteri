package com.yanlisdefteri.app.ui.exam

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.dropUnlessResumed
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
    // Ekrandan çıkılırken gelen sonuç yeni hedef açmasın.
    LifecycleResumeEffect(state.openExam) {
        if (state.openExam) {
            viewModel.examOpened()
            onOpenExam()
        }
        onPauseOrDispose {}
    }
    ExamSetupScreen(
        state = state,
        onBack = dropUnlessResumed(block = onClose),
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
    LeaveWhenOver(state, onBackToSetup, onSaved)
    ExamBack(state, viewModel::quit, dropUnlessResumed(block = onBackToSetup), dropUnlessResumed(block = onLeave))
    ExamContent(state, viewModel, dropUnlessResumed(block = onBackToSetup), dropUnlessResumed(block = onLeave))
}

@Composable
private fun ExamBack(
    state: ExamUiState,
    onQuit: () -> Unit,
    onBackToSetup: () -> Unit,
    onLeave: () -> Unit,
) {
    var askQuit by rememberSaveable { mutableStateOf(false) }
    val marking = state as? ExamUiState.Marking
    val recorded = marking?.recorded == true
    // Yazılan sonuç geri alınamaz; "kaydedilmez" sözü yalnız henüz yazılmamışken verilir.
    val canQuit = state is ExamUiState.Solving || (marking != null && !marking.saving && !recorded)
    // Kurma ekranı yarım denemeyi yeniden açacağı için buradan özelliğin tamamından çıkılır.
    BackHandler {
        when {
            canQuit -> askQuit = true
            state == ExamUiState.LoadFailed || (recorded && marking?.saving == false) -> onLeave()
            state == ExamUiState.AllDeleted -> onBackToSetup()
        }
    }
    if (askQuit && canQuit) {
        QuitDialog(
            onConfirm = {
                askQuit = false
                onQuit()
            },
            onDismiss = { askQuit = false },
        )
    }
}

@Composable
private fun ExamContent(
    state: ExamUiState,
    viewModel: ExamViewModel,
    onBackToSetup: () -> Unit,
    onLeave: () -> Unit,
) {
    when (state) {
        is ExamUiState.Solving -> {
            ExamSolvingScreen(state, onSelect = viewModel::select, onFinish = viewModel::finish)
        }

        is ExamUiState.Marking -> {
            ExamMarkingScreen(state, onMark = viewModel::mark, onSave = viewModel::save)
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
}

@Composable
private fun LeaveWhenOver(
    state: ExamUiState,
    onBackToSetup: () -> Unit,
    onSaved: () -> Unit,
) {
    // Arka planda biten geçiş düşmez, ekran öne gelince bir kez yapılır.
    LifecycleResumeEffect(state) {
        when (state) {
            ExamUiState.Closed -> onBackToSetup()
            ExamUiState.Saved -> onSaved()
            else -> Unit
        }
        onPauseOrDispose {}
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
