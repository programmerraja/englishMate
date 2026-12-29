package com.englishmate.app.data

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement

@Serializable
data class VocabStats(
    val practicedAt: String = "",
    val nextReviewDate: String = "",
    val confidenceLevel: Int = 1,
)

@Serializable
data class VocabItem(
    val id: String = "",
    val word: String = "",
    val meaning: String = "",
    val definition: String = "",
    val phonetic: String = "",
    val partOfSpeech: String = "",
    val example: String = "",
    val notes: String = "",
    val tags: List<String> = emptyList(),
    val audio: String = "",
    val stats: VocabStats = VocabStats(),
) {
    val displayMeaning: String
        get() = meaning.ifBlank { definition }
}

@Serializable
data class AppStats(
    val streak: Int = 0,
    val lastPracticeDate: String? = null,
    val wordsLearnedHistory: Map<String, Int> = emptyMap(),
)

@Serializable
data class EnglishMateDB(
    val vocabulary: List<VocabItem> = emptyList(),
    val sentences: List<JsonElement> = emptyList(),
    val chatSessions: List<JsonElement> = emptyList(),
    val stats: AppStats = AppStats(),
    val systemPrompt: String? = null,
)

data class DictionaryResult(
    val word: String,
    val phonetic: String,
    val partOfSpeech: String,
    val definition: String,
    val example: String,
    val audio: String,
)
