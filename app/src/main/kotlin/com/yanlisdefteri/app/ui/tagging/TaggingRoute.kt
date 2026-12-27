package com.yanlisdefteri.app.ui.tagging

import android.content.ActivityNotFoundException
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yanlisdefteri.app.share.SharedQuestion
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.io.FileNotFoundException

private const val LOG_TAG = "Tagging"
private const val SHARE_COOLDOWN_MILLIS = 1_000L

@Composable
fun TaggingRoute(
    viewModel: TaggingViewModel,
    capturedPhotoPath: StateFlow<String?>,
    onCapturedPhotoRead: () -> Unit,
    onBack: () -> Unit,
    onShare: suspend (SharedQuestion) -> Unit,
    onTakeSolutionPhoto: () -> Unit,
    onEditImage: () -> Unit,
    onDuplicate: () -> Unit,
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val captured by capturedPhotoPath.collectAsStateWithLifecycle()
    val picker =
        rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            if (uri != null) viewModel.onEvent(TaggingEvent.AttachSolution(SolutionSource.Gallery(uri)))
        }
    LaunchedEffect(captured) {
        captured?.let {
            // Önce saklanır, sonra gezinme kaydından silinir.
            viewModel.onEvent(TaggingEvent.AttachSolution(SolutionSource.CameraFile(it)))
            onCapturedPhotoRead()
        }
    }
    LaunchedEffect(state.finished) {
        if (state.finished) onBack()
    }
    val share = rememberShare(viewModel, onShare)
    TaggingScreen(
        state = state,
        onEvent = viewModel::onEvent,
        exits =
            TaggingExits(
                onBack = onBack,
                onEditImage = onEditImage,
                onDuplicate = onDuplicate,
                onShare = { share(state) },
                onTakePhoto = onTakeSolutionPhoto,
                onPickPhoto = {
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                },
            ),
    )
}

/** Pencere açılırken gelen ikinci dokunuş ikinci pencere açmaz. */
@Composable
private fun rememberShare(
    viewModel: TaggingViewModel,
    onShare: suspend (SharedQuestion) -> Unit,
): (TaggingUiState) -> Unit {
    val scope = rememberCoroutineScope()
    var running by remember { mutableStateOf<Job?>(null) }
    return share@{ state ->
        if (running?.isActive == true) return@share
        val question =
            SharedQuestion(viewModel.questionId, state.info.imagePath, state.tags.subject?.mediumName, state.topicName)
        running =
            scope.launch {
                viewModel.onEvent(TaggingEvent.ShareResult(null))
                viewModel.onEvent(TaggingEvent.ShareResult(shareFailure { onShare(question) }))
                delay(SHARE_COOLDOWN_MILLIS)
            }
    }
}

private suspend fun shareFailure(share: suspend () -> Unit): TaggingError? =
    try {
        share()
        null
    } catch (e: CancellationException) {
        throw e
    } catch (e: FileNotFoundException) {
        Log.w(LOG_TAG, "share", e)
        TaggingError.SHARE_MISSING
    } catch (e: ActivityNotFoundException) {
        Log.w(LOG_TAG, "share", e)
        TaggingError.SHARE_APP
    } catch (
        // Kopyalama ve sağlayıcı hataları türce çeşitli; kullanıcıya iletilir.
        @Suppress("TooGenericExceptionCaught") e: Exception,
    ) {
        Log.w(LOG_TAG, "share", e)
        TaggingError.SHARE_COPY
    }
