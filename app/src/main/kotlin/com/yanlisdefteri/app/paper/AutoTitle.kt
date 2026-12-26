package com.yanlisdefteri.app.paper

private const val MIXED_TITLE = "Yanlış sorularım"

/** Kâğıdın, kullanıcı başlık yazmadığında kullanılan başlığı. */
fun autoTitle(questions: List<PaperQuestion>): String {
    val subject = questions.map { it.subjectName }.distinct().singleOrNull()
    return if (subject == null) MIXED_TITLE else "$subject yanlışları"
}
