package com.yanlisdefteri.core.curriculum

import com.yanlisdefteri.core.model.Subject
import com.yanlisdefteri.core.text.TurkishText
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

class CurriculumException(
    message: String,
    cause: Throwable? = null,
) : IllegalArgumentException(message, cause)

object CurriculumParser {
    private const val RESOURCE = "/curriculum.json"
    private val json = Json { ignoreUnknownKeys = true }

    fun bundled(): Curriculum {
        val stream =
            CurriculumParser::class.java.getResourceAsStream(RESOURCE)
                ?: throw CurriculumException("Konu listesi uygulamada bulunamadı.")
        return parse(stream.bufferedReader(Charsets.UTF_8).use { it.readText() })
    }

    fun parse(text: String): Curriculum {
        val file =
            try {
                json.decodeFromString<FileDto>(text)
            } catch (e: SerializationException) {
                throw CurriculumException("Konu listesi dosyası okunamadı: biçim hatalı.", e)
            }
        return validate(file)
    }

    private fun validate(file: FileDto): Curriculum {
        check(file.version >= 1) { "Konu listesi sürümü geçersiz." }
        check(file.subjects.isNotEmpty()) { "Konu listesinde ders yok." }
        val ids = mutableSetOf<String>()
        val subjects = mutableSetOf<Subject>()
        val parsed =
            file.subjects.map { dto ->
                val subject =
                    Subject.entries.firstOrNull { it.name == dto.id }
                        ?: throw CurriculumException("Bilinmeyen ders: ${dto.id}")
                check(subjects.add(subject)) { "Ders iki kez yazılmış: ${dto.id}" }
                SubjectCurriculum(subject, parseUnits(dto, ids))
            }
        return Curriculum(file.version, parsed)
    }

    private fun parseUnits(
        subject: SubjectDto,
        ids: MutableSet<String>,
    ): List<CurriculumUnit> {
        check(subject.units.isNotEmpty()) { "Derste ünite yok: ${subject.id}" }
        val names = mutableSetOf<String>()
        return subject.units.map { unit ->
            checkEntry(unit.id, unit.name, ids)
            check(unit.topics.isNotEmpty()) { "Ünitede konu yok: ${unit.id}" }
            val topics =
                unit.topics.map { topic ->
                    checkEntry(topic.id, topic.name, ids)
                    check(names.add(TurkishText.matchKey(topic.name))) { "Yinelenen konu adı: ${topic.name}" }
                    Topic(topic.id, topic.name)
                }
            CurriculumUnit(unit.id, unit.name, topics)
        }
    }

    private fun checkEntry(
        id: String,
        name: String,
        ids: MutableSet<String>,
    ) {
        check(id.isNotBlank()) { "Boş kimlik var." }
        check(name.isNotBlank()) { "Boş ad var: $id" }
        check(ids.add(id)) { "Yinelenen kimlik: $id" }
    }

    private inline fun check(
        condition: Boolean,
        message: () -> String,
    ) {
        if (!condition) throw CurriculumException(message())
    }

    @Serializable
    private data class FileDto(
        val version: Int,
        val subjects: List<SubjectDto>,
    )

    @Serializable
    private data class SubjectDto(
        val id: String,
        val units: List<UnitDto>,
    )

    @Serializable
    private data class UnitDto(
        val id: String,
        val name: String,
        val topics: List<TopicDto>,
    )

    @Serializable
    private data class TopicDto(
        val id: String,
        val name: String,
    )
}
