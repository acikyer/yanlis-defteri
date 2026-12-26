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
import com.yanlisdefteri.app.ui.navigation.HomeRoute
import com.yanlisdefteri.app.ui.reportFailure
import com.yanlisdefteri.core.review.ReviewSchedule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.Clock
import kotlin.coroutines.cancellation.CancellationException

fun NavGraphBuilder.dataReviewGraph(
    context: Context,
    dependencies: ReviewDependencies,
    clock: Clock,
    onClose: () -> Unit,
) {
    val scheduler = ReviewReminderScheduler(context, dependencies.reviewSettingsGateway)
    reviewGraph(
        dependencies = dependencies,
        rescheduleReminder = scheduler::sync,
        intervalDays = ReviewSchedule.intervalsInDays.map { it.toInt() },
        clock = clock,
        onClose = onClose,
    )
}

/** Açılışta bildirim işini ayara uydurur; hata uygulamayı düşürmez. */
@Suppress("TooGenericExceptionCaught") // WorkManager ve ayar deposunun hata türleri sözleşmede yok.
suspend fun syncReviewReminder(
    context: Context,
    dependencies: ReviewDependencies,
) = withContext(Dispatchers.IO) {
    try {
        ReviewReminderScheduler(context, dependencies.reviewSettingsGateway).sync()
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
        // Açık kart oturumu yeniden kurulmaz; kapatınca ana ekrana dönülür.
        if (navController.currentDestination?.hasRoute<CardReviewRoute>() != true) {
            navController.navigate(CardReviewRoute) { popUpTo<HomeRoute> { saveState = true } }
        }
        onOpened()
    }
}
