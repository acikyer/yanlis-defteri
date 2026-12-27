package com.yanlisdefteri.app.e2e

import com.yanlisdefteri.core.model.MistakeReason
import com.yanlisdefteri.core.model.Subject

internal val subjectValues = Subject.entries.flatMap { listOf(it.shortName, it.displayName) }.toSet()
internal val reasonValues = MistakeReason.entries.map { it.displayName }.toSet()
