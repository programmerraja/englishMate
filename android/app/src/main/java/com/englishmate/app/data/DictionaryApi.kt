package com.englishmate.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

object DictionaryApi {
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun fetchDefinition(word: String): Result<DictionaryResult> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = word.trim()
            require(clean.isNotEmpty()) { "Enter a word to look up" }

            val encoded = URLEncoder.encode(clean, "UTF-8").replace("+", "%20")
            val url = URL("https://api.dictionaryapi.dev/api/v2/entries/en/$encoded")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
            }

            try {
                val code = conn.responseCode
                if (code == 404) {
                    throw IllegalStateException("Word not found")
                }
                if (code !in 200..299) {
                    throw IllegalStateException("Network error ($code)")
                }

                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val root = json.parseToJsonElement(body).jsonArray
                val entry = root.first().jsonObject

                val resolvedWord = entry["word"]?.jsonPrimitive?.content ?: clean
                val phonetics = entry["phonetics"]?.jsonArray.orEmpty()
                val phonetic = entry["phonetic"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() }
                    ?: phonetics.firstNotNullOfOrNull {
                        it.jsonObject["text"]?.jsonPrimitive?.content?.takeIf { t -> t.isNotBlank() }
                    }.orEmpty()
                val audio = phonetics.firstNotNullOfOrNull {
                    it.jsonObject["audio"]?.jsonPrimitive?.content?.takeIf { a -> a.isNotBlank() }
                }.orEmpty()

                val firstMeaning = entry["meanings"]?.jsonArray?.firstOrNull()?.jsonObject
                val partOfSpeech = firstMeaning?.get("partOfSpeech")?.jsonPrimitive?.content ?: ""
                val firstDef = firstMeaning?.get("definitions")?.jsonArray?.firstOrNull()?.jsonObject
                val definition = firstDef?.get("definition")?.jsonPrimitive?.content
                    ?: "No definition available"
                val example = firstDef?.get("example")?.jsonPrimitive?.content ?: ""

                DictionaryResult(
                    word = resolvedWord,
                    phonetic = phonetic,
                    partOfSpeech = partOfSpeech,
                    definition = definition,
                    example = example,
                    audio = audio,
                )
            } finally {
                conn.disconnect()
            }
        }
    }
}
