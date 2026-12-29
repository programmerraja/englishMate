package com.englishmate.app.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.englishmate.app.data.AiApi
import com.englishmate.app.data.VocabItem
import com.englishmate.app.data.VocabStore
import kotlinx.coroutines.launch

@Composable
fun LibraryScreen() {
    val context = LocalContext.current
    val words by VocabStore.vocabulary.collectAsState()
    var search by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var editingItem by remember { mutableStateOf<VocabItem?>(null) }

    val filtered = remember(words, search) {
        if (search.isBlank()) words
        else words.filter {
            it.word.contains(search, ignoreCase = true) ||
                it.displayMeaning.contains(search, ignoreCase = true) ||
                it.notes.contains(search, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            OutlinedTextField(
                value = search,
                onValueChange = { search = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Search ${words.size} words...") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
            )
            FilledTonalButton(onClick = { showAddDialog = true }) {
                Icon(Icons.Default.Add, contentDescription = "Add")
            }
        }

        if (filtered.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = if (words.isEmpty()) "No words yet. Tap + or use the floating bubble!" else "No matches.",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                items(filtered, key = { it.id }) { item ->
                    Card(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.word,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    if (item.phonetic.isNotBlank() || item.partOfSpeech.isNotBlank()) {
                                        Text(
                                            text = listOf(item.phonetic, item.partOfSpeech)
                                                .filter { it.isNotBlank() }
                                                .joinToString(" · "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Row {
                                    IconButton(onClick = { editingItem = item }) {
                                        Icon(Icons.Default.Edit, contentDescription = "Edit")
                                    }
                                    IconButton(onClick = {
                                        VocabStore.deleteWord(context, item.id)
                                        Toast.makeText(context, "Deleted \"${item.word}\"", Toast.LENGTH_SHORT).show()
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = "Delete")
                                    }
                                }
                            }
                            if (item.displayMeaning.isNotBlank()) {
                                Text(
                                    text = item.displayMeaning,
                                    style = MaterialTheme.typography.bodyMedium,
                                )
                            }
                            if (item.example.isNotBlank()) {
                                Text(
                                    text = "\"${item.example}\"",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontStyle = FontStyle.Italic,
                                )
                            }
                            if (item.notes.isNotBlank()) {
                                Text(
                                    text = "Note: ${item.notes}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        WordFormDialog(
            title = "Add Word",
            initialWord = "",
            wordEditable = true,
            initialMeaning = "",
            initialExample = "",
            initialNotes = "",
            onDismiss = { showAddDialog = false },
            onSave = { word, meaning, example, notes ->
                VocabStore.saveWord(context, word, meaning, example, notes)
                    .onSuccess {
                        Toast.makeText(context, "Added \"${it.word}\"", Toast.LENGTH_SHORT).show()
                        showAddDialog = false
                    }
                    .onFailure {
                        Toast.makeText(context, it.message ?: "Error", Toast.LENGTH_SHORT).show()
                    }
            },
        )
    }

    editingItem?.let { item ->
        WordFormDialog(
            title = "Edit \"${item.word}\"",
            initialWord = item.word,
            wordEditable = false,
            initialMeaning = item.displayMeaning,
            initialExample = item.example,
            initialNotes = item.notes,
            onDismiss = { editingItem = null },
            onSave = { _, meaning, example, notes ->
                VocabStore.updateWord(context, item.id, meaning, example, notes)
                Toast.makeText(context, "Updated", Toast.LENGTH_SHORT).show()
                editingItem = null
            },
        )
    }
}

@Composable
private fun WordFormDialog(
    title: String,
    initialWord: String,
    wordEditable: Boolean,
    initialMeaning: String,
    initialExample: String,
    initialNotes: String,
    onDismiss: () -> Unit,
    onSave: (word: String, meaning: String, example: String, notes: String) -> Unit,
) {
    var word by remember { mutableStateOf(initialWord) }
    var meaning by remember { mutableStateOf(initialMeaning) }
    var example by remember { mutableStateOf(initialExample) }
    var notes by remember { mutableStateOf(initialNotes) }
    var asking by remember { mutableStateOf(false) }
    var aiError by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (wordEditable) {
                    OutlinedTextField(
                        value = word,
                        onValueChange = { word = it },
                        label = { Text("Word") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                FilledTonalButton(
                    onClick = {
                        scope.launch {
                            asking = true
                            aiError = null
                            AiApi.explain(context, word)
                                .onSuccess {
                                    // Keep anything already written; the user reviews before saving.
                                    meaning = listOf(meaning.trim(), it.definition)
                                        .filter(String::isNotBlank)
                                        .joinToString("\n")
                                    if (example.isBlank()) example = it.example
                                }
                                .onFailure { aiError = it.message ?: "AI request failed" }
                            asking = false
                        }
                    },
                    enabled = word.isNotBlank() && !asking,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(if (asking) "Asking AI..." else "Ask AI for meaning")
                }
                aiError?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                OutlinedTextField(
                    value = meaning,
                    onValueChange = { meaning = it },
                    label = { Text("Meaning") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = example,
                    onValueChange = { example = it },
                    label = { Text("Example (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(modifier = Modifier.height(2.dp))
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(word, meaning, example, notes) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}
