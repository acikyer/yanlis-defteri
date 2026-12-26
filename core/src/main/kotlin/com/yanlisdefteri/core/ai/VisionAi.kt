package com.yanlisdefteri.core.ai

import com.yanlisdefteri.core.curriculum.Curriculum
import com.yanlisdefteri.core.text.TurkishText
import java.util.Base64

/** [allowInsecureLocalhost] yalnız testlerde http://localhost için açılır. */
class VisionAi(
    settings: AiSettings,
    curriculum: Curriculum,
    allowInsecureLocalhost: Boolean = false,
    timeouts: AiTimeouts = AiTimeouts(),
) {
    private val client = ChatClient(settings, allowInsecureLocalhost, timeouts)
    private val parser = AnalysisParser(curriculum)
    private val analysisPrompt = Prompts.analysis(curriculum)

    suspend fun analyze(jpeg: ByteArray): AiResult<PhotoAnalysis> =
        ask(analysisPrompt, ChatImage(jpeg, JPEG, HIGH), parser::analysis)

    suspend fun check(jpeg: ByteArray): AiResult<CorrectionCheck> {
        val image = ChatImage(jpeg, JPEG, HIGH)
        return ask(Prompts.check, image, parser::check)
    }

    /** Ayarlardaki "Dene": küçük bir kırmızı kare gönderip modelin görseli gördüğünü sınar. */
    suspend fun testConnection(): AiResult<Unit> {
        val image = ChatImage(Base64.getDecoder().decode(RED_SQUARE_PNG), "image/png", "low")
        return when (val reply = client.complete(Prompts.TEST, image)) {
            is AiResult.Failure -> {
                reply
            }

            is AiResult.Success -> {
                val answer = TurkishText.matchKey(reply.value)
                if (redNames.containsMatchIn(answer)) AiResult.Success(Unit) else AiResult.Failure(AiError.NoVision)
            }
        }
    }

    private suspend fun <T : Any> ask(
        prompt: String,
        image: ChatImage,
        parse: (String) -> T?,
    ): AiResult<T> =
        when (val reply = client.complete(prompt, image)) {
            is AiResult.Failure -> {
                reply
            }

            is AiResult.Success -> {
                val value = parse(reply.value)
                if (value == null) AiResult.Failure(AiError.BadResponse) else AiResult.Success(value)
            }
        }

    private companion object {
        const val JPEG = "image/jpeg"
        const val HIGH = "high"

        // "red" tek başına aranır; İngilizce ret cümlelerindeki sözcük parçaları sayılmaz.
        val redNames = Regex("kirmizi|\\bred\\b")
        const val RED_SQUARE_PNG =
            "iVBORw0KGgoAAAANSUhEUgAAAEAAAABACAIAAAAlC+aJAAAAUElEQVR42u3PQREAAAQAMGTQP5kwUni42xospzs+q3hOQEBA" +
                "QEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBA4N4CQ5MBhMgt2OkAAAAASUVORK5CYII="
    }
}
