package com.yanlisdefteri.app.ui.navigation

import com.yanlisdefteri.app.share.QuestionSharer
import com.yanlisdefteri.app.ui.edit.EditGateway
import com.yanlisdefteri.app.ui.results.ResultsGateway
import com.yanlisdefteri.app.ui.tagging.TaggingGateway

class CorrectionDependencies(
    val edit: EditGateway,
    val tagging: TaggingGateway,
    val results: ResultsGateway,
    val sharer: QuestionSharer,
    val releaseCaches: suspend () -> Unit = {},
)
