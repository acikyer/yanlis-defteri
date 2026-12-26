package com.yanlisdefteri.app.ui.navigation

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.model.NotebookEntry
import kotlinx.coroutines.flow.Flow

class TopicsSources(
    val curriculum: Flow<Curriculum>,
    val entries: Flow<List<NotebookEntry>>,
)
