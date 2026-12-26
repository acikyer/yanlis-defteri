package com.yanlisdefteri.app.ui.topics

import com.yanlisdefteri.core.curriculum.CurriculumParser
import com.yanlisdefteri.core.model.NotebookEntry
import com.yanlisdefteri.core.model.Subject
import java.time.LocalDate

const val FACTORS = "mat.carpanlar-ve-katlar"
const val EXPONENTS = "mat.uslu-ifadeler"
const val ROOTS = "mat.karekoklu-ifadeler"
const val DATA_ANALYSIS = "mat.veri-analizi"
const val PROBABILITY = "mat.basit-olaylarin-olma-olasiligi"
const val ALGEBRA = "mat.cebirsel-ifadeler-ve-ozdeslikler"
const val TRIANGLES = "mat.ucgenler"
const val PRESSURE = "fen.basinc"
const val TEEN_LIFE = "ing.teen-life"

const val PROBABILITY_NAME = "Basit Olayların Olma Olasılığı"

val curriculum = CurriculumParser.bundled()

private var nextId = 0

fun entry(
    topicId: String? = null,
    subject: Subject? = Subject.MATH,
    book: String = "",
    test: String = "",
    createdOn: String = "2026-12-10",
    learned: Boolean = false,
) = NotebookEntry("${nextId++}", LocalDate.parse(createdOn), subject, topicId, book, test, learned = learned)

fun entries(
    count: Int,
    topicId: String,
    subject: Subject = Subject.MATH,
    book: String = "",
    test: String = "",
) = List(count) { entry(topicId, subject, book, test) }

private const val MATH_BOOK = "Matematik soru bankası"
private const val SCIENCE_BOOK = "Fen soru bankası"

val fixtureEntries: List<NotebookEntry> =
    entries(5, PROBABILITY, book = MATH_BOOK, test = "62") +
        entries(4, ALGEBRA, book = MATH_BOOK, test = "58") +
        entries(3, EXPONENTS, book = MATH_BOOK, test = "41") +
        entries(2, ROOTS, book = "Yeni nesil deneme", test = "Deneme 3") +
        entries(1, DATA_ANALYSIS, book = "Yeni nesil deneme", test = "Deneme 2") +
        entries(2, TRIANGLES, book = MATH_BOOK) +
        entry(FACTORS, learned = true) +
        entries(4, PRESSURE, Subject.SCIENCE, SCIENCE_BOOK, "20")

fun content(entries: List<NotebookEntry> = fixtureEntries) = topicsContent(curriculum, entries)
