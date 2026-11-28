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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MemoryPhoto
import com.example.model.VaultDateUtils
import com.example.security.VaultPhotoStorage
import com.example.ui.UiState
import com.example.ui.VaultDataSnapshot
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.VaultPhotoImage

@Composable
fun MemoriesScreen(
    vaultState: UiState<VaultDataSnapshot>,
    photoStorage: VaultPhotoStorage,
    uid: String,
    decryptText: (String?) -> String,
    onAddPhotos: () -> Unit,
    onOpenMemoryLightbox: (MemoryPhoto) -> Unit,
    onOpenRelationshipDetail: (String) -> Unit
) {
    var selectedSegment by rememberSaveable { mutableIntStateOf(0) } // 0 = Photos, 1 = Albums, 2 = Timeline
    var selectedRelId by rememberSaveable { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Text(
                text = "Memories",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 10.dp)
            )

            val segments = listOf("Photos", "Albums", "Timeline")
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
            ) {
                segments.forEachIndexed { index, label ->
                    SegmentedButton(
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = segments.size),
                        onClick = { selectedSegment = index },
                        selected = selectedSegment == index,
                        modifier = Modifier.testTag("memories_segment_${label.lowercase()}")
                    ) {
                        Text(label)
                    }
                }
            }

            when (vaultState) {
                is UiState.Loading -> {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                is UiState.Error -> {
                    EditorialEmptyState(
                        icon = Icons.Outlined.PhotoLibrary,
                        title = "Unable to Load Memories",
                        subtitle = vaultState.message
                    )
                }
                is UiState.Success -> {
                    val data = vaultState.data
                    val relNames = remember(data.relationships) {
                        data.relationships.associate { it.id to it.name }
                    }

                    // Filter by person row
                    if (data.relationships.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(horizontal = 20.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedRelId == null,
                                onClick = { selectedRelId = null },
                                label = { Text("Everyone") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                )
                            )
                            data.relationships.forEach { rel ->
                                FilterChip(
                                    selected = selectedRelId == rel.id,
                                    onClick = { selectedRelId = if (selectedRelId == rel.id) null else rel.id },
                                    label = { Text(rel.name) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                    )
                                )
                            }
                        }
                    }

                    val filteredPhotos = remember(data.memories, selectedRelId) {
                        if (selectedRelId == null) data.memories
                        else data.memories.filter { it.relationshipId == selectedRelId }
                    }

                    when (selectedSegment) {
                        0 -> {
                            // PHOTOS GRID
                            if (filteredPhotos.isEmpty()) {
                                EditorialEmptyState(
                                    icon = Icons.Outlined.PhotoLibrary,
                                    title = "Your Photo Vault Is Empty",
                                    subtitle = if (data.relationships.isEmpty()) {
                                        "Create a relationship profile first, then preserve your cherished photos privately."
                                    } else {
                                        "Tap the camera button to add photographs from your gallery or camera."
                                    },
                                    actionLabel = if (data.relationships.isNotEmpty()) "Upload Photographs" else null,
                                    onAction = onAddPhotos
                                )
                            } else {
                                val rows = filteredPhotos.chunked(3)
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 92.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    items(rows) { rowPhotos ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            rowPhotos.forEach { photo ->
                                                VaultPhotoImage(
                                                    photoStorage = photoStorage,
                                                    uid = uid,
                                                    fileName = photo.localFileName,
                                                    contentDescription = photo.caption ?: photo.albumName,
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .aspectRatio(1f)
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .clickable { onOpenMemoryLightbox(photo) }
                                                        .testTag("memory_grid_item_${photo.id}")
                                                )
                                            }
                                            repeat(3 - rowPhotos.size) {
                                                Spacer(Modifier.weight(1f))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            // ALBUMS VIEW
                            val groupedAlbums = remember(filteredPhotos) {
                                filteredPhotos.groupBy { it.relationshipId to it.albumName }.entries.toList()
                            }
                            if (groupedAlbums.isEmpty()) {
                                EditorialEmptyState(
                                    icon = Icons.Outlined.PhotoLibrary,
                                    title = "No Photo Albums Yet",
                                    subtitle = "Organize photos by trips, anniversaries, or moments when uploading."
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 4.dp, bottom = 92.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    items(groupedAlbums) { (key, albumPhotos) ->
                                        val (relId, albumName) = key
                                        val cover = albumPhotos.first()
                                        Card(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable { onOpenRelationshipDetail(relId) },
                                            shape = MaterialTheme.shapes.medium,
                                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                                    .padding(12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                                            ) {
                                                VaultPhotoImage(
                                                    photoStorage = photoStorage,
                                                    uid = uid,
                                                    fileName = cover.localFileName,
                                                    contentDescription = albumName,
                                                    modifier = Modifier
                                                        .size(74.dp)
                                                        .clip(RoundedCornerShape(14.dp))
                                                )
                                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    Text(
                                                        text = albumName,
                                                        style = MaterialTheme.typography.titleLarge,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = relNames[relId] ?: "Memory Archive",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.Medium
                                                    )
                                                    Text(
                                                        text = "${albumPhotos.size} photograph${if (albumPhotos.size == 1) "" else "s"} • Updated ${VaultDateUtils.formatEpochDay(cover.photoDateEpochDay)}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        else -> {
                            // GLOBAL CHRONOLOGICAL TIMELINE VIEW
                            val events = remember(data.timelineEvents, selectedRelId) {
                                val base = if (selectedRelId == null) data.timelineEvents
                                else data.timelineEvents.filter { it.relationshipId == selectedRelId }
                                base.sortedByDescending { it.eventDateEpochDay }
                            }
                            if (events.isEmpty()) {
                                EditorialEmptyState(
                                    icon = Icons.Outlined.PhotoLibrary,
                                    title = "No Timeline Events Yet",
                                    subtitle = "Open any relationship profile to record milestones, trips, and special dates."
                                )
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(top = 4.dp, bottom = 92.dp)
                                ) {
                                    items(events, key = { it.id }) { event ->
                                        Column {
                                            Text(
                                                text = relNames[event.relationshipId] ?: "",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.padding(start = 46.dp, top = 4.dp)
                                            )
                                            TimelineEventRow(
                                                event = event,
                                                photoStorage = photoStorage,
                                                uid = uid,
                                                decryptText = decryptText,
                                                onEdit = { onOpenRelationshipDetail(event.relationshipId) },
                                                onDelete = { /* Manage inside profile */ }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = onAddPhotos,
            shape = CircleShape,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(20.dp)
                .testTag("memories_upload_fab")
        ) {
            Icon(Icons.Default.PhotoCamera, contentDescription = "Upload photograph")
        }
    }
}
