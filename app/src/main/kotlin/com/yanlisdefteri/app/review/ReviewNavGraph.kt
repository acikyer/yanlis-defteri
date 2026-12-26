package com.yanlisdefteri.app.review

import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraphBuilder
import androidx.navigation.compose.composable
import com.yanlisdefteri.app.ui.navigation.CardReviewRoute
import kotlinx.serialization.Serializable
import java.time.LocalDate

@Serializable
data object ReviewSettingsRoute

fun NavGraphBuilder.reviewGraph(
    gateway: ReviewGateway,
    settings: ReviewSettingsGateway,
    rescheduleReminder: suspend () -> Unit,
    intervalDays: List<Int>,
    onClose: () -> Unit,
) {
    composable<CardReviewRoute> {
        val factory =
            viewModelFactory {
                initializer { CardReviewViewModel(createSavedStateHandle(), gateway, settings) { LocalDate.now() } }
            }
        CardReviewDestination(viewModel(factory = factory), onClose)
    }
    composable<ReviewSettingsRoute> {
        val factory =
            viewModelFactory {
                initializer { ReviewSettingsViewModel(createSavedStateHandle(), settings, rescheduleReminder) }
            }
        ReviewSettingsDestination(viewModel(factory = factory), intervalDays, onClose)
    }
}
