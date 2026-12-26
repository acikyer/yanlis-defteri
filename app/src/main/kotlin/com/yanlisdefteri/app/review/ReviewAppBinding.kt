package com.yanlisdefteri.app.review

import android.content.Context
import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.navigation.NavController
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraphBuilder
import com.yanlisdefteri.app.review.reminder.EXTRA_OPEN_REVIEW
import com.yanlisdefteri.app.review.reminder.ReviewDependencies
import com.yanlisdefteri.app.review.reminder.ReviewReminderScheduler
import com.yanlisdefteri.app.ui.navigation.CardReviewRoute
import com.yanlisdefteri.app.ui.navigation.GalleryRoute
import com.yanlisdefteri.app.ui.navigation.PdfPagesRoute
import com.yanlisdefteri.app.ui.navigation.SharedPhotosRoute
import com.yanlisdefteri.app.ui.reportFailure
import com.yanlisdefteri.core.review.ReviewSchedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Clock
import java.time.ZonedDateTime
import kotlin.coroutines.cancellation.CancellationException

fun NavGraphBuilder.dataReviewGraph(
    context: Context,
    dependencies: ReviewDependencies,
    clock: Clock,
    onHome: () -> Unit,
    onClose: () -> Unit,
) {
    val scheduler = reminderScheduler(context, dependencies)
    reviewGraph(
        dependencies = dependencies,
        rescheduleReminder = scheduler::sync,
        intervalDays = ReviewSchedule.intervalsInDays.map { it.toInt() },
        clock = clock,
        onClose = onClose,
        onHome = onHome,
    )
}

private fun reminderScheduler(
    context: Context,
    dependencies: ReviewDependencies,
) = ReviewReminderScheduler(context, dependencies.reviewSettingsGateway) { ZonedDateTime.now(dependencies.clock) }

/** Açılışta bildirim işini ayara uydurur; hata uygulamayı düşürmez. */
@Suppress("TooGenericExceptionCaught") // WorkManager ve ayar deposunun hata türleri sözleşmede yok.
suspend fun syncReviewReminder(
    context: Context,
    dependencies: ReviewDependencies,
) = withContext(Dispatchers.IO) {
    try {
        reminderScheduler(context, dependencies).sync()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        reportFailure(e)
    }
}

/** Son uygulamalardan yeniden açılışta eski bildirim isteği yinelenmez. */
fun Intent.asksForReview(): Boolean =
    getBooleanExtra(EXTRA_OPEN_REVIEW, false) && flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY == 0

@Composable
fun OpenReviewEffect(
    navController: NavController,
    requested: Boolean,
    onOpened: () -> Unit,
) {
    LaunchedEffect(requested) {
        if (!requested) return@LaunchedEffect
        // Yığındaki kart oturumuna dönülür; yoksa açık ekran kaybolmasın diye üstüne açılır.
        if (navController.holdsUnsavedPhotos() || !navController.popBackStack<CardReviewRoute>(inclusive = false)) {
            navController.navigate(CardReviewRoute) { launchSingleTop = true }
        }
        onOpened()
    }
}

// Eklenmemiş paylaşım, galeri ve PDF seçimi ekran yığından çıkınca silinir.
private fun NavController.holdsUnsavedPhotos(): Boolean =
    currentDestination?.run { hasRoute<SharedPhotosRoute>() || hasRoute<GalleryRoute>() || hasRoute<PdfPagesRoute>() } == true
