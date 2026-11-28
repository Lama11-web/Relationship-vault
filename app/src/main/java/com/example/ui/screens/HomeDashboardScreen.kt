package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForwardIos
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.HeartBroken
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MemoryPhoto
import com.example.model.Relationship
import com.example.model.VaultDateUtils
import com.example.security.VaultPhotoStorage
import com.example.ui.DashboardSummary
import com.example.ui.UiState
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultPhotoImage
import com.example.ui.components.VaultStatCard
import com.example.ui.theme.BurgundyDeep
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.PureIvory

@Composable
fun HomeDashboardScreen(
    displayName: String,
    dashboardState: UiState<DashboardSummary>,
    photoStorage: VaultPhotoStorage,
    uid: String,
    onOpenSearch: () -> Unit,
    onOpenCalendar: () -> Unit,
    onLockVault: () -> Unit,
    onAddRelationship: () -> Unit,
    onOpenRelationshipsTab: () -> Unit,
    onOpenMemoriesTab: () -> Unit,
    onOpenRelationshipDetail: (String) -> Unit,
    onOpenMemoryLightbox: (MemoryPhoto) -> Unit
) {
    when (dashboardState) {
        is UiState.Loading -> {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }
        is UiState.Error -> {
            EditorialEmptyState(
                icon = Icons.Default.Lock,
                title = "Unable to Open Vault",
                subtitle = dashboardState.message
            )
        }
        is UiState.Success -> {
            val summary = dashboardState.data
            val relationshipNameById = summary.recentRelationships.associate { it.id to it.name }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Editorial Dark Burgundy Hero Header
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(BurgundyDeep, BurgundyPrimary, Color(0xFF421C25))
                                )
                            )
                            .padding(horizontal = 20.dp, vertical = 20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "RELATIONSHIP VAULT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PureIvory.copy(alpha = 0.75f)
                                )
                                Row {
                                    IconButton(
                                        onClick = onOpenSearch,
                                        modifier = Modifier.testTag("home_search_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Search,
                                            contentDescription = "Global search",
                                            tint = PureIvory
                                        )
                                    }
                                    IconButton(
                                        onClick = onOpenCalendar,
                                        modifier = Modifier.testTag("home_calendar_button")
                                    ) {
                                        Icon(
                                            Icons.Default.CalendarMonth,
                                            contentDescription = "Important dates calendar",
                                            tint = PureIvory
                                        )
                                    }
                                    IconButton(
                                        onClick = onLockVault,
                                        modifier = Modifier.testTag("home_lock_button")
                                    ) {
                                        Icon(
                                            Icons.Default.Lock,
                                            contentDescription = "Lock vault",
                                            tint = PureIvory
                                        )
                                    }
                                }
                            }

                            Text(
                                text = VaultDateUtils.timeGreeting(displayName),
                                style = MaterialTheme.typography.displayMedium,
                                color = PureIvory
                            )
                            Text(
                                text = "Your memories. Your story.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PureIvory.copy(alpha = 0.82f)
                            )

                            Button(
                                onClick = onAddRelationship,
                                modifier = Modifier
                                    .padding(top = 4.dp)
                                    .testTag("home_add_relationship_button"),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = PureIvory,
                                    contentColor = BurgundyDeep
                                )
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Relationship", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }

                // 2x2 Statistics Grid
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VaultStatCard(
                                value = summary.totalRelationships.toString(),
                                label = "Total Relationships",
                                icon = Icons.Default.Favorite,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenRelationshipsTab
                            )
                            VaultStatCard(
                                value = summary.currentRelationships.toString(),
                                label = "Current",
                                icon = Icons.Default.History,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenRelationshipsTab
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            VaultStatCard(
                                value = summary.pastRelationships.toString(),
                                label = "Past",
                                icon = Icons.Default.HeartBroken,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenRelationshipsTab
                            )
                            VaultStatCard(
                                value = summary.totalPhotos.toString(),
                                label = "Photos",
                                icon = Icons.Default.PhotoCamera,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenMemoriesTab
                            )
                        }
                    }
                }

                // Next Important Date Burgundy Card
                item {
                    val nextDate = summary.nextImportantDate
                    val daysAway = summary.nextDateDaysAway
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .clickable(onClick = onOpenCalendar)
                            .testTag("next_important_date_card"),
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = BurgundyPrimary)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(CircleShape)
                                        .background(PureIvory.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.CalendarMonth,
                                        contentDescription = "Next important date",
                                        tint = PureIvory
                                    )
                                }
                                Column {
                                    Text(
                                        text = "Next Important Date",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = PureIvory.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = if (nextDate != null && daysAway != null) {
                                            val whenLabel = when (daysAway) {
                                                0L -> "today"
                                                1L -> "tomorrow"
                                                else -> "in $daysAway days"
                                            }
                                            "${nextDate.title} $whenLabel"
                                        } else {
                                            "Add birthdays & anniversaries"
                                        },
                                        style = MaterialTheme.typography.titleMedium,
                                        color = PureIvory,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForwardIos,
                                contentDescription = "Open calendar",
                                tint = PureIvory.copy(alpha = 0.8f),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Recent Memories Section
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recent Memories",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            TextButton(onClick = onOpenMemoriesTab) {
                                Text("See All")
                            }
                        }

                        if (summary.recentMemories.isEmpty()) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp),
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            ) {
                                Text(
                                    text = "Photographs added to any Memory Vault will appear here.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(18.dp)
                                )
                            }
                        } else {
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = 20.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(summary.recentMemories, key = { it.id }) { memory ->
                                    Box(
                                        modifier = Modifier
                                            .size(width = 210.dp, height = 132.dp)
                                            .clip(MaterialTheme.shapes.medium)
                                            .clickable { onOpenMemoryLightbox(memory) }
                                    ) {
                                        VaultPhotoImage(
                                            photoStorage = photoStorage,
                                            uid = uid,
                                            fileName = memory.localFileName,
                                            contentDescription = memory.caption ?: memory.albumName,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .background(
                                                    Brush.verticalGradient(
                                                        colors = listOf(
                                                            Color.Transparent,
                                                            Color.Black.copy(alpha = 0.68f)
                                                        )
                                                    )
                                                )
                                        )
                                        Column(
                                            modifier = Modifier
                                                .align(Alignment.BottomStart)
                                                .padding(12.dp)
                                        ) {
                                            Text(
                                                text = memory.caption ?: relationshipNameById[memory.relationshipId] ?: memory.albumName,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = PureIvory,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = VaultDateUtils.formatEpochDay(memory.photoDateEpochDay),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = PureIvory.copy(alpha = 0.8f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Recently Updated Relationship Profiles
                item {
                    Column(
                        modifier = Modifier.padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Recently Updated Profiles",
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            if (summary.recentRelationships.isNotEmpty()) {
                                TextButton(onClick = onOpenRelationshipsTab) {
                                    Text("Browse All")
                                }
                            }
                        }

                        if (summary.recentRelationships.isEmpty()) {
                            EditorialEmptyState(
                                icon = Icons.Default.Favorite,
                                title = "Begin Your Archive",
                                subtitle = "Create your first dedicated Memory Vault for someone meaningful in your story.",
                                actionLabel = "Create First Profile",
                                onAction = onAddRelationship
                            )
                        } else {
                            summary.recentRelationships.forEach { rel ->
                                RelationshipSummaryRowCard(
                                    relationship = rel,
                                    photoStorage = photoStorage,
                                    uid = uid,
                                    onClick = { onOpenRelationshipDetail(rel.id) }
                                )
                                Spacer(Modifier.height(10.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RelationshipSummaryRowCard(
    relationship: Relationship,
    photoStorage: VaultPhotoStorage,
    uid: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val duration = VaultDateUtils.calculateDuration(
        startEpochDay = relationship.startDateEpochDay,
        endEpochDay = relationship.endDateEpochDay,
        status = relationship.statusEnum
    )
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("relationship_card_${relationship.id}"),
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f), MaterialTheme.shapes.medium)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            VaultPhotoImage(
                photoStorage = photoStorage,
                uid = uid,
                fileName = relationship.profilePhotoFile,
                contentDescription = relationship.name,
                fallbackInitials = relationship.name,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(14.dp))
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = relationship.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    StatusPill(status = relationship.statusEnum)
                }
                Text(
                    text = VaultDateUtils.formatDateRange(
                        relationship.startDateEpochDay,
                        relationship.endDateEpochDay,
                        relationship.statusEnum
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${duration.compactText} • ${relationship.categoryEnum.label}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForwardIos,
                contentDescription = "Open profile",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
