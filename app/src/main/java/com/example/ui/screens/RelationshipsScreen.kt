package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.Relationship
import com.example.model.RelationshipStatus
import com.example.security.VaultPhotoStorage
import com.example.ui.RelationshipSortOrder
import com.example.ui.UiState
import com.example.ui.VaultDataSnapshot
import com.example.ui.components.EditorialEmptyState

@Composable
fun RelationshipsScreen(
    vaultState: UiState<VaultDataSnapshot>,
    photoStorage: VaultPhotoStorage,
    uid: String,
    onAddRelationship: () -> Unit,
    onOpenRelationshipDetail: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf<RelationshipStatus?>(null) }
    var sortOrder by rememberSaveable { mutableStateOf(RelationshipSortOrder.NEWEST) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Relationships",
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Box {
                IconButton(
                    onClick = { sortMenuExpanded = true },
                    modifier = Modifier.testTag("relationships_sort_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Sort,
                        contentDescription = "Sort relationships"
                    )
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    RelationshipSortOrder.entries.forEach { order ->
                        DropdownMenuItem(
                            text = { Text(order.label) },
                            onClick = {
                                sortOrder = order
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // Search Bar
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search by name, location, or note...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { query = "" }) {
                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("relationships_search_input")
        )

        // Status Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { selectedFilter = null },
                label = { Text("All") },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                )
            )
            RelationshipStatus.entries.forEach { status ->
                FilterChip(
                    selected = selectedFilter == status,
                    onClick = { selectedFilter = if (selectedFilter == status) null else status },
                    label = { Text(status.label) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )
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
                    icon = Icons.Default.Favorite,
                    title = "Could Not Load Relationships",
                    subtitle = vaultState.message
                )
            }
            is UiState.Success -> {
                val filtered = remember(vaultState.data.relationships, query, selectedFilter, sortOrder) {
                    val base = vaultState.data.relationships.filter { rel ->
                        val matchesStatus = selectedFilter == null || rel.statusEnum == selectedFilter
                        val q = query.trim()
                        val matchesQuery = q.isEmpty() ||
                            rel.name.contains(q, ignoreCase = true) ||
                            (rel.nickname?.contains(q, ignoreCase = true) == true) ||
                            (rel.locationStarted?.contains(q, ignoreCase = true) == true) ||
                            (rel.description?.contains(q, ignoreCase = true) == true)
                        matchesStatus && matchesQuery
                    }
                    when (sortOrder) {
                        RelationshipSortOrder.NEWEST -> base.sortedByDescending { it.startDateEpochDay }
                        RelationshipSortOrder.OLDEST -> base.sortedBy { it.startDateEpochDay }
                        RelationshipSortOrder.ALPHABETICAL -> base.sortedBy { it.name.lowercase() }
                    }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    if (filtered.isEmpty()) {
                        EditorialEmptyState(
                            icon = Icons.Default.Favorite,
                            title = if (vaultState.data.relationships.isEmpty()) {
                                "No Relationships Recorded"
                            } else {
                                "No Matching Profiles"
                            },
                            subtitle = if (vaultState.data.relationships.isEmpty()) {
                                "Document current and past chapters in your private history book."
                            } else {
                                "Try clearing your search or status filter."
                            },
                            actionLabel = if (vaultState.data.relationships.isEmpty()) "Add Relationship" else null,
                            onAction = onAddRelationship
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(
                                start = 20.dp,
                                end = 20.dp,
                                top = 4.dp,
                                bottom = 92.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(filtered, key = { it.id }) { rel: Relationship ->
                                RelationshipSummaryRowCard(
                                    relationship = rel,
                                    photoStorage = photoStorage,
                                    uid = uid,
                                    onClick = { onOpenRelationshipDetail(rel.id) }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = onAddRelationship,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("add_relationship_button"),
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Add Relationship", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}
