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
import com.yanlisdefteri.app.exam.ExamSetupViewModel
import com.yanlisdefteri.app.exam.ExamSource
import com.yanlisdefteri.app.exam.ExamUiState
import com.yanlisdefteri.app.exam.ExamViewModel
import com.yanlisdefteri.app.ui.components.ConfirmDialog
import java.time.Clock

@Composable
internal fun ExamSetupDestination(
    source: ExamSource,
    onClose: () -> Unit,
    onOpenExam: () -> Unit,
) {
    val viewModel = viewModel { ExamSetupViewModel(createSavedStateHandle(), source.exams) }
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
    source: ExamSource,
    clock: Clock,
    onBackToSetup: () -> Unit,
    onLeave: () -> Unit,
    onSaved: () -> Unit,
) {
    val viewModel = viewModel { ExamViewModel(createSavedStateHandle(), source, clock) }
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
    // Kayıt sürerken "kaydedilmez" sözü verilemez.
    val canQuit = state is ExamUiState.Solving || (marking != null && !marking.saving)
    // Kurma ekranı yarım denemeyi yeniden açacağı için buradan özelliğin tamamından çıkılır.
    BackHandler {
        when {
            canQuit -> askQuit = true
            state == ExamUiState.LoadFailed -> onLeave()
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
