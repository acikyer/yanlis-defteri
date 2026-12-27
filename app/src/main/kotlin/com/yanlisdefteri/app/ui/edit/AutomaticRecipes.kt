package com.yanlisdefteri.app.ui.edit

import android.content.SharedPreferences
import android.util.Log
import com.yanlisdefteri.core.edit.EditRecipe
import com.yanlisdefteri.data.db.QuestionEntity
import com.yanlisdefteri.data.question.QuestionRepository
import kotlinx.serialization.json.Json

private const val TAG = "AutomaticRecipes"

/** Elle değiştirilen soruların otomatik tarifleri; uygulama yeniden açılınca da durur. */
interface AutomaticRecipes {
    fun ids(): Set<String>

    fun get(questionId: String): EditRecipe?

    fun put(
        questionId: String,
        recipe: EditRecipe,
    )

    fun remove(questionIds: Collection<String>)
}

class PreferencesAutomaticRecipes(
    private val preferences: SharedPreferences,
) : AutomaticRecipes {
    override fun ids(): Set<String> = preferences.all.keys.toSet()

    override fun get(questionId: String): EditRecipe? {
        val text = preferences.getString(questionId, null) ?: return null
        return try {
            Json.decodeFromString<EditRecipe>(text)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "Bozuk otomatik tarif kaydı silindi", e)
            remove(listOf(questionId))
            null
        }
    }

    override fun put(
        questionId: String,
        recipe: EditRecipe,
    ) {
        preferences.edit().putString(questionId, Json.encodeToString(recipe)).apply()
    }

    override fun remove(questionIds: Collection<String>) {
        val editor = preferences.edit()
        questionIds.forEach(editor::remove)
        editor.apply()
    }
}

/** Kayıt yoksa güncel tarif, elle değiştirilmiş görünmüyorsa otomatiktir. */
internal fun AutomaticRecipes.of(question: QuestionEntity): EditRecipe? =
    get(question.id) ?: question.recipe.takeIf { !it.isOriginal() && !it.cropExact }

/** Otomatik tarifin üstüne yazılmadan önce çağrılır. */
internal suspend fun AutomaticRecipes.remember(
    question: QuestionEntity,
    questions: QuestionRepository,
) {
    if (get(question.id) != null) return
    val recipe = of(question) ?: return
    remove(ids().filter { questions.get(it) == null })
    put(question.id, recipe)
}
