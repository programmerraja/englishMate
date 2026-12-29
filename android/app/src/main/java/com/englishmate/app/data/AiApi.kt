package com.englishmate.app.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import java.net.HttpURLConnection
import java.net.URL

/** Kept outside englishMateDB.json so the key never ends up in an export. */
object AiSettings {
    const val PREFS_NAME = "ai_settings"
    private const val GEMINI_KEY = "gemini_api_key"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun geminiKey(context: Context): String = prefs(context).getString(GEMINI_KEY, "").orEmpty()

    fun setGeminiKey(context: Context, key: String) {
        prefs(context).edit().putString(GEMINI_KEY, key.trim()).apply()
    }
}

object AiApi {
    private const val ENDPOINT =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent"

    private const val INSTRUCTIONS = """You help a Tamil speaker learn English vocabulary.
The input is an English word, a phrase, slang, or a question or description.
If it is a word or phrase, explain it. Fix obvious spelling or speech-recognition mistakes.
If it is a question or description, find the English word or phrase that best answers it.
Return:
- word: the English word or phrase only
- phonetic: IPA, or an empty string for long phrases
- partOfSpeech: noun, verb, idiom, etc.
- meaning: one or two short sentences in simple English
- tamil: a short, natural Tamil meaning in Tamil script
- example: one natural everyday sentence using it"""

    private val fields = listOf("word", "phonetic", "partOfSpeech", "meaning", "tamil", "example")
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Answer(
        val word: String,
        val phonetic: String = "",
        val partOfSpeech: String = "",
        val meaning: String,
        val tamil: String = "",
        val example: String = "",
    )

    suspend fun explain(context: Context, input: String): Result<DictionaryResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val key = AiSettings.geminiKey(context)
                check(key.isNotBlank()) { "Add your Gemini API key in EnglishMate Settings first" }

                val body = buildJsonObject {
                    putJsonObject("systemInstruction") {
                        putJsonArray("parts") { add(buildJsonObject { put("text", INSTRUCTIONS) }) }
                    }
                    putJsonArray("contents") {
                        add(
                            buildJsonObject {
                                put("role", "user")
                                putJsonArray("parts") {
                                    add(buildJsonObject { put("text", input.trim()) })
                                }
                            },
                        )
                    }
                    putJsonObject("generationConfig") {
                        put("responseMimeType", "application/json")
                        putJsonObject("responseSchema") {
                            put("type", "OBJECT")
                            putJsonObject("properties") {
                                fields.forEach { name -> putJsonObject(name) { put("type", "STRING") } }
                            }
                            putJsonArray("required") { fields.forEach { add(it) } }
                        }
                    }
                }

                val answer = json.decodeFromString<Answer>(request(key, body.toString()))
                check(answer.word.isNotBlank() && answer.meaning.isNotBlank()) {
                    "AI returned an empty answer. Try again."
                }
                DictionaryResult(
                    word = answer.word.trim(),
                    phonetic = answer.phonetic,
                    partOfSpeech = answer.partOfSpeech,
                    definition = listOf(answer.meaning, answer.tamil)
                        .filter { it.isNotBlank() }
                        .joinToString("\n"),
                    example = answer.example,
                    audio = "",
                )
            }
        }

    private fun request(key: String, body: String): String {
        val conn = (URL(ENDPOINT).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 10_000
            readTimeout = 45_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            setRequestProperty("x-goog-api-key", key)
        }
        try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            if (code !in 200..299) {
                val raw = conn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                val message = runCatching {
                    json.parseToJsonElement(raw).jsonObject["error"]
                        ?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
                }.getOrNull()
                error("AI error ($code): ${message ?: "request failed"}")
            }
            val raw = conn.inputStream.bufferedReader().use { it.readText() }
            val parts = json.parseToJsonElement(raw).jsonObject["candidates"]
                ?.jsonArray?.firstOrNull()?.jsonObject?.get("content")
                ?.jsonObject?.get("parts")?.jsonArray.orEmpty()
            return parts
                .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }
                .joinToString("")
                .ifBlank { error("AI returned no answer. Try rephrasing.") }
        } finally {
            conn.disconnect()
        }
    }
}
