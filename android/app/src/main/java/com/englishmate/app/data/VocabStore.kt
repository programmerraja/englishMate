package com.englishmate.app.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.util.UUID

object VocabStore {
    private const val FILE_NAME = "englishMateDB.json"

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private val _vocabulary = MutableStateFlow<List<VocabItem>>(emptyList())
    val vocabulary: StateFlow<List<VocabItem>> = _vocabulary.asStateFlow()

    private fun dbFile(context: Context): File = File(context.applicationContext.filesDir, FILE_NAME)

    @Synchronized
    fun load(context: Context): EnglishMateDB {
        val file = dbFile(context)
        val db = if (file.exists()) {
            runCatching { json.decodeFromString<EnglishMateDB>(file.readText()) }
                .getOrElse { EnglishMateDB() }
        } else {
            EnglishMateDB()
        }
        _vocabulary.value = db.vocabulary
        return db
    }

    @Synchronized
    private fun persist(context: Context, db: EnglishMateDB) {
        val file = dbFile(context)
        val tmp = File(file.parentFile, "$FILE_NAME.tmp")
        tmp.writeText(json.encodeToString(db))
        tmp.renameTo(file)
        _vocabulary.value = db.vocabulary
    }

    @Synchronized
    fun saveWord(
        context: Context,
        word: String,
        meaning: String,
        example: String = "",
        notes: String = "",
        phonetic: String = "",
        partOfSpeech: String = "",
        audio: String = "",
    ): Result<VocabItem> {
        val cleanWord = word.trim()
        if (cleanWord.isEmpty()) return Result.failure(IllegalArgumentException("Word cannot be empty"))

        val db = load(context)
        if (db.vocabulary.any { it.word.equals(cleanWord, ignoreCase = true) }) {
            return Result.failure(IllegalStateException("\"$cleanWord\" is already saved"))
        }

        val nowIso = Instant.now().toString()
        val today = LocalDate.now().toString()
        val newItem = VocabItem(
            id = UUID.randomUUID().toString(),
            word = cleanWord,
            meaning = meaning.trim(),
            definition = meaning.trim(),
            phonetic = phonetic,
            partOfSpeech = partOfSpeech,
            example = example.trim(),
            notes = notes.trim(),
            audio = audio,
            stats = VocabStats(
                practicedAt = nowIso,
                nextReviewDate = nowIso,
                confidenceLevel = 1,
            ),
        )

        val updatedHistory = db.stats.wordsLearnedHistory.toMutableMap()
        updatedHistory[today] = (updatedHistory[today] ?: 0) + 1

        val updatedDb = db.copy(
            vocabulary = listOf(newItem) + db.vocabulary,
            stats = db.stats.copy(wordsLearnedHistory = updatedHistory),
        )
        persist(context, updatedDb)
        return Result.success(newItem)
    }

    @Synchronized
    fun updateWord(
        context: Context,
        id: String,
        meaning: String,
        example: String,
        notes: String,
    ) {
        val db = load(context)
        val updated = db.vocabulary.map { item ->
            if (item.id == id) {
                item.copy(
                    meaning = meaning.trim(),
                    definition = meaning.trim(),
                    example = example.trim(),
                    notes = notes.trim(),
                )
            } else {
                item
            }
        }
        persist(context, db.copy(vocabulary = updated))
    }

    @Synchronized
    fun updateReviewResult(context: Context, id: String, known: Boolean) {
        val db = load(context)
        val updated = db.vocabulary.map { item ->
            if (item.id == id) {
                val newConfidence = if (known) item.stats.confidenceLevel + 1 else 1
                val daysToAdd = if (known) newConfidence.toLong() else 1L
                val now = Instant.now()
                val nextReview = now.plusSeconds(daysToAdd * 86_400L)
                item.copy(
                    stats = VocabStats(
                        practicedAt = now.toString(),
                        nextReviewDate = nextReview.toString(),
                        confidenceLevel = newConfidence,
                    ),
                )
            } else {
                item
            }
        }
        persist(context, db.copy(vocabulary = updated))
    }

    @Synchronized
    fun deleteWord(context: Context, id: String) {
        val db = load(context)
        persist(context, db.copy(vocabulary = db.vocabulary.filterNot { it.id == id }))
    }

    @Synchronized
    fun exportJson(context: Context): String {
        val db = load(context)
        return json.encodeToString(db)
    }

    @Synchronized
    fun importJson(context: Context, rawJson: String): Result<Int> {
        return runCatching {
            val incoming = json.decodeFromString<EnglishMateDB>(rawJson)
            val current = load(context)

            val mergedVocab = current.vocabulary.toMutableList()
            var added = 0
            for (item in incoming.vocabulary) {
                val exists = mergedVocab.any {
                    (item.id.isNotBlank() && it.id == item.id) ||
                        it.word.equals(item.word, ignoreCase = true)
                }
                if (!exists && item.word.isNotBlank()) {
                    val normalized = item.copy(
                        id = item.id.ifBlank { UUID.randomUUID().toString() },
                        meaning = item.displayMeaning,
                    )
                    mergedVocab.add(normalized)
                    added++
                }
            }

            val mergedHistory = current.stats.wordsLearnedHistory.toMutableMap()
            mergedHistory.putAll(incoming.stats.wordsLearnedHistory)

            val updatedDb = current.copy(
                vocabulary = mergedVocab,
                stats = current.stats.copy(wordsLearnedHistory = mergedHistory),
                systemPrompt = incoming.systemPrompt ?: current.systemPrompt,
            )
            persist(context, updatedDb)
            added
        }
    }
}
