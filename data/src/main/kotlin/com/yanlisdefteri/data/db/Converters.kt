package com.yanlisdefteri.data.db

import androidx.room.TypeConverter
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.core.edit.NormRect
import com.yanlisdefteri.core.model.TagField
import kotlinx.serialization.json.Json

internal class Converters {
    @TypeConverter
    fun recipeToText(recipe: EditRecipe): String = json.encodeToString(recipe)

    @TypeConverter
    fun textToRecipe(text: String): EditRecipe = json.decodeFromString(text)

    @TypeConverter
    fun regionsToText(regions: List<NormRect>?): String? = regions?.let { json.encodeToString(it) }

    @TypeConverter
    fun textToRegions(text: String?): List<NormRect>? = text?.let { json.decodeFromString<List<NormRect>>(it) }

    @TypeConverter
    fun fieldsToText(fields: Set<TagField>): String = fields.sorted().joinToString(",") { it.name }

    @TypeConverter
    fun textToFields(text: String): Set<TagField> =
        text
            .split(',')
            .filter { it.isNotEmpty() }
            .map(TagField::valueOf)
            .toSet()

    private companion object {
        val json =
            Json {
                ignoreUnknownKeys = true
                encodeDefaults = true
            }
    }
}
