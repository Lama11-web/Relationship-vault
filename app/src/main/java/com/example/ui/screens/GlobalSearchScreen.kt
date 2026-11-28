package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.model.MemoryPhoto
import com.example.model.VaultDateUtils
import com.example.security.VaultPhotoStorage
import com.example.ui.UiState
import com.example.ui.VaultDataSnapshot
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.VaultPhotoImage

private enum class SearchScope(val label: String) {
    ALL("All"),
    PEOPLE("People"),
    PHOTOS("Photos"),
    TIMELINE("Timeline"),
    JOURNAL("Journal")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlobalSearchScreen(
    vaultState: UiState<VaultDataSnapshot>,
    photoStorage: VaultPhotoStorage,
    uid: String,
    decryptText: (String?) -> String,
    onBack: () -> Unit,
    onOpenRelationshipDetail: (String) -> Unit,
    onOpenMemoryLightbox: (MemoryPhoto) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var scope by rememberSaveable { mutableStateOf(SearchScope.ALL) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Search Vault") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("global_search_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search names, captions, milestones, reflections...") },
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
                    .testTag("global_search_input")
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SearchScope.entries.forEach { item ->
                    FilterChip(
                        selected = scope == item,
                        onClick = { scope = item },
                        label = { Text(item.label) }
                    )
                }
            }

            if (vaultState is UiState.Success) {
                val data = vaultState.data
                val relNames = remember(data.relationships) {
                    data.relationships.associate { it.id to it.name }
                }
                val q = query.trim()

                val matchedPeople = remember(data.relationships, q, scope) {
                    if (scope != SearchScope.ALL && scope != SearchScope.PEOPLE) emptyList()
                    else data.relationships.filter {
                        q.isEmpty() ||
                            it.name.contains(q, true) ||
                            (it.nickname?.contains(q, true) == true) ||
                            (it.locationStarted?.contains(q, true) == true) ||
                            (it.description?.contains(q, true) == true) ||
                            decryptText(it.privateNotesEnc).contains(q, true)
                    }
                }

                val matchedPhotos = remember(data.memories, q, scope) {
                    if (scope != SearchScope.ALL && scope != SearchScope.PHOTOS) emptyList()
                    else data.memories.filter {
                        q.isEmpty() ||
                            it.albumName.contains(q, true) ||
                            (it.caption?.contains(q, true) == true) ||
                            (relNames[it.relationshipId]?.contains(q, true) == true)
                    }
                }

                val matchedEvents = remember(data.timelineEvents, q, scope) {
                    if (scope != SearchScope.ALL && scope != SearchScope.TIMELINE) emptyList()
                    else data.timelineEvents.filter {
                        q.isEmpty() ||
                            it.title.contains(q, true) ||
                            (it.description?.contains(q, true) == true) ||
                            decryptText(it.privateNotesEnc).contains(q, true) ||
                            (relNames[it.relationshipId]?.contains(q, true) == true)
                    }
                }

                val matchedJournal = remember(data.journalEntries, q, scope) {
                    if (scope != SearchScope.ALL && scope != SearchScope.JOURNAL) emptyList()
                    else data.journalEntries.filter {
                        q.isEmpty() ||
                            it.title.contains(q, true) ||
                            decryptText(it.contentEnc).contains(q, true) ||
                            it.moodEnum.label.contains(q, true)
                    }
                }

                if (matchedPeople.isEmpty() && matchedPhotos.isEmpty() && matchedEvents.isEmpty() && matchedJournal.isEmpty()) {
                    EditorialEmptyState(
                        icon = Icons.Default.Search,
                        title = "No Matches Found",
                        subtitle = "Try another keyword, person name, or filter category."
                    )
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (matchedPeople.isNotEmpty()) {
                            item {
                                Text("Relationships (${matchedPeople.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            items(matchedPeople, key = { "rel_${it.id}" }) { rel ->
                                RelationshipSummaryRowCard(
                                    relationship = rel,
                                    photoStorage = photoStorage,
                                    uid = uid,
                                    onClick = { onOpenRelationshipDetail(rel.id) }
                                )
                            }
                        }

                        if (matchedPhotos.isNotEmpty()) {
                            item {
                                Text("Photographs (${matchedPhotos.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            items(matchedPhotos, key = { "mem_${it.id}" }) { mem ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenMemoryLightbox(mem) },
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        VaultPhotoImage(
                                            photoStorage = photoStorage,
                                            uid = uid,
                                            fileName = mem.localFileName,
                                            contentDescription = mem.caption ?: mem.albumName,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Column(Modifier.weight(1f)) {
                                            Text(mem.caption ?: mem.albumName, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                "${relNames[mem.relationshipId] ?: "Memory"} • ${VaultDateUtils.formatEpochDay(mem.photoDateEpochDay)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (matchedEvents.isNotEmpty()) {
                            item {
                                Text("Timeline Milestones (${matchedEvents.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            items(matchedEvents, key = { "evt_${it.id}" }) { evt ->
                                Card(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onOpenRelationshipDetail(evt.relationshipId) },
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                            .padding(14.dp)
                                    ) {
                                        Text(evt.title, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${relNames[evt.relationshipId] ?: ""} • ${VaultDateUtils.formatEpochDay(evt.eventDateEpochDay)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }

                        if (matchedJournal.isNotEmpty()) {
                            item {
                                Text("Journal Reflections (${matchedJournal.size})", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            }
                            items(matchedJournal, key = { "jrn_${it.id}" }) { entry ->
                                JournalEntryCard(
                                    entry = entry,
                                    personName = entry.relationshipId?.let { relNames[it] },
                                    previewText = decryptText(entry.contentEnc),
                                    photoStorage = photoStorage,
                                    uid = uid,
                                    onClick = {
                                        val targetRel = entry.relationshipId
                                        if (targetRel != null) onOpenRelationshipDetail(targetRel)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
