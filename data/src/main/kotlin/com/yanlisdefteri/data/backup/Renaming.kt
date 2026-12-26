package com.yanlisdefteri.data.backup

import com.yanlisdefteri.data.settings.UserPreferences

internal fun NotebookData.renamed(paths: Map<String, String>): NotebookData =
    copy(
        photos = photos.map { it.copy(originalFile = paths.getValue(it.originalFile)) },
        questions =
            questions.map {
                it.copy(
                    imageFile = paths.getValue(it.imageFile),
                    thumbFile = paths.getValue(it.thumbFile),
                    solutionFile = it.solutionFile?.let(paths::getValue),
                )
            },
    )

internal fun UserPreferences.renamed(paths: Map<String, String>): UserPreferences =
    copy(
        sheet = sheet.copy(logoFile = sheet.logoFile?.let(paths::getValue)),
        curriculumFile = curriculumFile?.let(paths::getValue),
    )
