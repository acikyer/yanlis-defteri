package com.yanlisdefteri.app.review

import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.review.reminder.ReviewDependencies
import com.yanlisdefteri.app.ui.navigation.CardReviewRoute
import com.yanlisdefteri.app.ui.navigation.ReviewSettingsRoute
import java.time.Clock
import java.time.LocalDate

fun NavGraphBuilder.reviewGraph(
    dependencies: ReviewDependencies,
    rescheduleReminder: suspend () -> Unit,
    intervalDays: List<Int>,
    clock: Clock,
    onClose: () -> Unit,
    onHome: () -> Unit = onClose,
) {
    val gateway = dependencies.reviewGateway
    val settings = dependencies.reviewSettingsGateway
    composable<CardReviewRoute> {
        val factory =
            viewModelFactory {
                initializer { CardReviewViewModel(createSavedStateHandle(), gateway, settings) { LocalDate.now(clock) } }
            }
        CardReviewDestination(viewModel(factory = factory), onHome, onClose)
    }
    composable<ReviewSettingsRoute> {
        val factory =
            viewModelFactory {
                initializer { ReviewSettingsViewModel(createSavedStateHandle(), settings, rescheduleReminder) }
            }
        ReviewSettingsDestination(viewModel(factory = factory), intervalDays, onClose)
    }
}
