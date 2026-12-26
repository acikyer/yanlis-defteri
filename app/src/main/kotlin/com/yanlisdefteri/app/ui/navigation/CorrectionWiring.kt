package com.yanlisdefteri.app.ui.navigation

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavDestination
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavHostController
import com.yanlisdefteri.app.AppContainer
import com.yanlisdefteri.app.processing.ProcessingContainer
import com.yanlisdefteri.app.share.QuestionImageSharer
import com.yanlisdefteri.app.ui.edit.DataEditGateway
import com.yanlisdefteri.app.ui.edit.DataPhotoLookup
import com.yanlisdefteri.app.ui.edit.PreferencesAutomaticRecipes
import com.yanlisdefteri.app.ui.edit.QuestionImageWriter
import com.yanlisdefteri.app.ui.results.DataResultsGateway
import com.yanlisdefteri.app.ui.results.PhotoResubmit
import com.yanlisdefteri.app.ui.tagging.DataTaggingGateway
import com.yanlisdefteri.imaging.ImagingEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Düzeltme grafının ekranlarını gerçek depolara, görüntü motoruna ve işlem sırasına bağlar. */
internal fun correctionDependencies(
    container: AppContainer,
    processing: ProcessingContainer = container.processing,
    imaging: () -> ImagingEngine = { container.imaging },
): CorrectionDependencies {
    val data = container.data
    val edit = editGateway(container, processing, LazyImagingEngine(imaging))
    val results =
        DataResultsGateway(
            questions = data.questions,
            photoQueue = data.photoQueue,
            reviews = data.reviews,
            files = data.files,
            curriculum = container.curriculum,
            resubmit = resubmit(processing),
            clock = container.clock,
        )
    val tagging =
        DataTaggingGateway(
            questions = data.questions,
            bookRepository = data.books,
            settings = data.settings,
            files = data.files,
            resolver = container.appContext.contentResolver,
            curriculum = container.curriculum,
            savedDraftPreferences = container.preferences("saved_drafts"),
        )
    return CorrectionDependencies(edit, tagging, results, QuestionImageSharer(container.appContext), edit::close)
}

private fun editGateway(
    container: AppContainer,
    processing: ProcessingContainer,
    engine: LazyImagingEngine,
): DataEditGateway {
    val data = container.data
    val opener = StoredPhotoOpener(engine::load)
    val requeue =
        QueuePhotoRequeue(
            photoQueue = data.photoQueue,
            files = data.files,
            requeue = { photoId, regions -> processing.importService.reprocess(photoId, regions) },
            startProcessing = { processing.scheduler.startProcessing() },
        )
    val writer =
        QuestionImageWriter { image, recipe ->
            withContext(Dispatchers.IO) { processing.imageWriter.write(image, recipe) }
        }
    return DataEditGateway(
        questions = data.questions,
        files = data.files,
        imaging = engine,
        photos = DataPhotoLookup(data.photoQueue),
        opener = opener,
        writer = writer,
        requeue = requeue,
        automatic = PreferencesAutomaticRecipes(container.preferences("edit_automatic_recipes")),
    )
}

private fun AppContainer.preferences(name: String) = appContext.getSharedPreferences(name, Context.MODE_PRIVATE)

private fun resubmit(processing: ProcessingContainer) =
    object : PhotoResubmit {
        override suspend fun forceKeep(photoId: String): Boolean = processing.importService.forceKeep(photoId)

        override suspend fun retry(photoId: String): Boolean = processing.importService.retry(photoId)
    }

/** Düzeltme ekranlarının tümünden çıkılınca önizleme fotoğrafı bellekte kalmasın. */
@Composable
internal fun ReleaseCorrectionCaches(
    navController: NavHostController,
    dependencies: CorrectionDependencies,
) {
    LaunchedEffect(navController, dependencies) {
        navController.currentBackStackEntryFlow.collect {
            if (!it.destination.isCorrection()) dependencies.releaseCaches()
        }
    }
}

private fun NavDestination.isCorrection(): Boolean =
    hasRoute<ResultsRoute>() ||
        hasRoute<DuplicateRoute>() ||
        hasRoute<QuestionInfoRoute>() ||
        hasRoute<EditRoute>() ||
        hasRoute<CropRoute>()
