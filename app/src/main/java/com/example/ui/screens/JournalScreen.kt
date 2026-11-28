package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.JournalEntry
import com.example.model.VaultDateUtils
import com.example.security.VaultPhotoStorage
import com.example.ui.UiState
import com.example.ui.VaultDataSnapshot
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.VaultPhotoImage

@Composable
fun JournalScreen(
    vaultState: UiState<VaultDataSnapshot>,
    photoStorage: VaultPhotoStorage,
    uid: String,
    decryptText: (String?) -> String,
    onNewEntry: () -> Unit,
    onEditEntry: (JournalEntry) -> Unit,
    onDeleteEntry: (JournalEntry) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var filterRelId by rememberSaveable { mutableStateOf<String?>(null) } // null = All, "PERSONAL" = Standalone
    var readingEntry by remember { mutableStateOf<JournalEntry?>(null) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "My Journal",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Button(
                onClick = onNewEntry,
                shape = RoundedCornerShape(50),
                modifier = Modifier.testTag("journal_new_entry_button")
            ) {
                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(4.dp))
                Text("New Entry")
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search reflections and thoughts...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("journal_search_input")
        )

        when (vaultState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                EditorialEmptyState(
                    icon = Icons.Outlined.AutoStories,
                    title = "Could Not Load Journal",
                    subtitle = vaultState.message
                )
            }
            is UiState.Success -> {
                val data = vaultState.data
                val relNames = remember(data.relationships) {
                    data.relationships.associate { it.id to it.name }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = filterRelId == null,
                        onClick = { filterRelId = null },
                        label = { Text("All") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                    FilterChip(
                        selected = filterRelId == "PERSONAL",
                        onClick = { filterRelId = if (filterRelId == "PERSONAL") null else "PERSONAL" },
                        label = { Text("Personal Only") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                    data.relationships.forEach { rel ->
                        FilterChip(
                            selected = filterRelId == rel.id,
                            onClick = { filterRelId = if (filterRelId == rel.id) null else rel.id },
                            label = { Text(rel.name) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            )
                        )
                    }
                }

                val filtered = remember(data.journalEntries, query, filterRelId) {
                    val q = query.trim()
                    data.journalEntries.filter { entry ->
                        val matchesRel = when (filterRelId) {
                            null -> true
                            "PERSONAL" -> entry.relationshipId.isNullOrBlank()
                            else -> entry.relationshipId == filterRelId
                        }
                        val decrypted = decryptText(entry.contentEnc)
                        val matchesQuery = q.isEmpty() ||
                            entry.title.contains(q, ignoreCase = true) ||
                            decrypted.contains(q, ignoreCase = true) ||
                            entry.moodEnum.label.contains(q, ignoreCase = true)
                        matchesRel && matchesQuery
                    }
                }

                if (filtered.isEmpty()) {
                    EditorialEmptyState(
                        icon = Icons.Outlined.AutoStories,
                        title = "A Quiet Page Awaits",
                        subtitle = "Write encrypted personal reflections, lessons learned, or moments tied to someone special.",
                        actionLabel = "Write First Reflection",
                        onAction = onNewEntry
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(filtered, key = { it.id }) { entry ->
                            JournalEntryCard(
                                entry = entry,
                                personName = entry.relationshipId?.let { relNames[it] },
                                previewText = decryptText(entry.contentEnc),
                                photoStorage = photoStorage,
                                uid = uid,
                                onClick = { readingEntry = entry }
                            )
                        }
                    }
                }
            }
        }
    }

    val openEntry = readingEntry
    if (openEntry != null) {
        val plainBody = remember(openEntry) { decryptText(openEntry.contentEnc) }
        AlertDialog(
            onDismissRequest = { readingEntry = null },
            title = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(openEntry.title, style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "${VaultDateUtils.formatEpochDay(openEntry.entryDateEpochDay)} • ${openEntry.moodEnum.label}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    if (!openEntry.photoFileName.isNullOrBlank()) {
                        VaultPhotoImage(
                            photoStorage = photoStorage,
                            uid = uid,
                            fileName = openEntry.photoFileName,
                            contentDescription = openEntry.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp)
                                .clip(MaterialTheme.shapes.small)
                        )
                    }
                    Text(
                        text = plainBody,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val target = openEntry
                    readingEntry = null
                    onEditEntry(target)
                }) {
                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Edit")
                }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = {
                        val target = openEntry
                        readingEntry = null
                        onDeleteEntry(target)
                    }) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                        Spacer(Modifier.width(4.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                    TextButton(onClick = { readingEntry = null }) {
                        Text("Close")
                    }
                }
            }
        )
    }
}

@Composable
fun JournalEntryCard(
    entry: JournalEntry,
    personName: String?,
    previewText: String,
    photoStorage: VaultPhotoStorage,
    uid: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("journal_card_${entry.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                .padding(14.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!entry.photoFileName.isNullOrBlank()) {
                VaultPhotoImage(
                    photoStorage = photoStorage,
                    uid = uid,
                    fileName = entry.photoFileName,
                    contentDescription = entry.title,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = entry.moodEnum.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (!personName.isNullOrBlank()) {
                        Text(
                            text = personName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.weight(1f))
                    Icon(
                        Icons.Default.Lock,
                        contentDescription = "Encrypted reflection",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(13.dp)
                    )
                }
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = VaultDateUtils.formatEpochDay(entry.entryDateEpochDay),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = previewText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
