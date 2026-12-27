package com.yanlisdefteri.app.processing

import com.yanlisdefteri.core.ai.AiQuestion
import com.yanlisdefteri.core.model.TagField
import com.yanlisdefteri.data.question.AiTags

/** Emin olunmayan alan yalnız bir değeri varsa işaretlenir; boş konu, ders sonradan bilinebileceği için hep işaretli gider. */
internal fun AiQuestion.toTags(check: Boolean = false): AiTags {
    val certainNumber = number?.takeIf { isCertain(TagField.NUMBER) }
    val values =
        mapOf(
            TagField.SUBJECT to subject,
            TagField.TOPIC to topicId,
            TagField.KIND to kind,
            TagField.DIFFICULTY to difficulty,
            TagField.NUMBER to certainNumber,
        )
    val unsure = if (check) TagField.entries else uncertainFields
    return AiTags(
        subject = subject,
        topicId = topicId,
        kind = kind,
        difficulty = difficulty,
        questionNo = certainNumber,
        uncertain = unsure.filter { values[it] != null || it == TagField.TOPIC }.toSet(),
    )
}
