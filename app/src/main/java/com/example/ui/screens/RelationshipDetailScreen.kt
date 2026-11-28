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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SecondaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.ImportantDate
import com.example.model.JournalEntry
import com.example.model.MemoryPhoto
import com.example.model.Relationship
import com.example.model.RelationshipStatus
import com.example.model.TimelineEvent
import com.example.model.VaultDateUtils
import com.example.security.VaultPhotoStorage
import com.example.ui.components.EditorialEmptyState
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultPhotoImage
import com.example.ui.theme.BurgundyDeep
import com.example.ui.theme.BurgundyPrimary
import com.example.ui.theme.PureIvory

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RelationshipDetailScreen(
    relationship: Relationship,
    memories: List<MemoryPhoto>,
    timelineEvents: List<TimelineEvent>,
    journalEntries: List<JournalEntry>,
    importantDates: List<ImportantDate>,
    photoStorage: VaultPhotoStorage,
    uid: String,
    decryptText: (String?) -> String,
    onBack: () -> Unit,
    onEditRelationship: () -> Unit,
    onDeleteRelationship: () -> Unit,
    onChangeStatus: (RelationshipStatus, Long?) -> Unit,
    onAddPhotos: () -> Unit,
    onOpenMemoryLightbox: (MemoryPhoto) -> Unit,
    onAddTimelineEvent: () -> Unit,
    onEditTimelineEvent: (TimelineEvent) -> Unit,
    onDeleteTimelineEvent: (TimelineEvent) -> Unit,
    onAddJournalEntry: () -> Unit,
    onOpenJournalEntry: (JournalEntry) -> Unit,
    onAddImportantDate: () -> Unit,
    onToggleDateReminder: (ImportantDate) -> Unit,
    onDeleteImportantDate: (ImportantDate) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val duration = remember(relationship) {
        VaultDateUtils.calculateDuration(
            startEpochDay = relationship.startDateEpochDay,
            endEpochDay = relationship.endDateEpochDay,
            status = relationship.statusEnum
        )
    }

    val tabs = listOf("Gallery", "Timeline", "Journal", "More")

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Cover + Overlapping Portrait Header
        item {
            Box(modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(210.dp)
                ) {
                    if (!relationship.coverPhotoFile.isNullOrBlank()) {
                        VaultPhotoImage(
                            photoStorage = photoStorage,
                            uid = uid,
                            fileName = relationship.coverPhotoFile,
                            contentDescription = "Cover photo for ${relationship.name}",
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(BurgundyDeep, BurgundyPrimary, Color(0xFF47202B))
                                    )
                                )
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Black.copy(alpha = 0.35f),
                                        Color.Transparent,
                                        Color.Black.copy(alpha = 0.45f)
                                    )
                                )
                            )
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(Color.Black.copy(alpha = 0.38f))
                                .testTag("detail_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = PureIvory)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            IconButton(
                                onClick = onEditRelationship,
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.38f))
                                    .testTag("detail_edit_button")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = "Edit profile", tint = PureIvory)
                            }
                        }
                    }
                }

                // White / Surface Curve Card Overlap
                Surface(
                    shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 182.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 56.dp, start = 20.dp, end = 20.dp, bottom = 12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = relationship.name,
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (!relationship.nickname.isNullOrBlank()) {
                            Text(
                                text = "\"${relationship.nickname}\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 2.dp)
                        ) {
                            StatusPill(status = relationship.statusEnum)
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = relationship.categoryEnum.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Dates & Duration Summary Row
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 12.dp),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (relationship.statusEnum == RelationshipStatus.CURRENT) "Since" else "Timeline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = VaultDateUtils.formatDateRange(
                                        relationship.startDateEpochDay,
                                        relationship.endDateEpochDay,
                                        relationship.statusEnum
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = "Duration",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = duration.compactText,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            if (!relationship.locationStarted.isNullOrBlank()) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = "Where We Met",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            Icons.Default.Place,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = relationship.locationStarted,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onBackground,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        if (!relationship.description.isNullOrBlank()) {
                            Text(
                                text = relationship.description,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 10.dp)
                            )
                        }
                    }
                }

                // Overlapping Circular Avatar
                VaultPhotoImage(
                    photoStorage = photoStorage,
                    uid = uid,
                    fileName = relationship.profilePhotoFile,
                    contentDescription = relationship.name,
                    fallbackInitials = relationship.name,
                    modifier = Modifier
                        .size(98.dp)
                        .align(Alignment.TopCenter)
                        .offset(y = 132.dp)
                        .clip(CircleShape)
                        .border(4.dp, MaterialTheme.colorScheme.background, CircleShape)
                )
            }
        }

        // Sub-navigation Tabs
        item {
            SecondaryTabRow(
                selectedTabIndex = selectedTab,
                containerColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.padding(top = 8.dp)
            ) {
                tabs.forEachIndexed { index, title ->
                    Tab(
                        selected = selectedTab == index,
                        onClick = { selectedTab = index },
                        text = { Text(title, maxLines = 1) },
                        modifier = Modifier.testTag("profile_tab_${title.lowercase()}")
                    )
                }
            }
        }

        when (selectedTab) {
            0 -> {
                // GALLERY TAB
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${memories.size} Photograph${if (memories.size == 1) "" else "s"}",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = onAddPhotos,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("profile_add_photo_button")
                        ) {
                            Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Add Photos")
                        }
                    }
                }
                if (memories.isEmpty()) {
                    item {
                        EditorialEmptyState(
                            icon = Icons.Outlined.PhotoLibrary,
                            title = "No Photographs Yet",
                            subtitle = "Add your favorite photos together—stored privately with AES encryption.",
                            actionLabel = "Add First Photo",
                            onAction = onAddPhotos
                        )
                    }
                } else {
                    val rows = memories.chunked(3)
                    items(rows) { rowItems ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowItems.forEach { photo ->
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
                                )
                            }
                            repeat(3 - rowItems.size) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            1 -> {
                // TIMELINE TAB
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Relationship Timeline",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = onAddTimelineEvent,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("profile_add_event_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Add Event")
                        }
                    }
                }
                if (timelineEvents.isEmpty()) {
                    item {
                        EditorialEmptyState(
                            icon = Icons.Outlined.EventNote,
                            title = "Start Your Timeline",
                            subtitle = "Record your first meeting, first date, trips, milestones, and special occasions.",
                            actionLabel = "Record Milestone",
                            onAction = onAddTimelineEvent
                        )
                    }
                } else {
                    val chronological = timelineEvents.sortedBy { it.eventDateEpochDay }
                    items(chronological, key = { it.id }) { event ->
                        TimelineEventRow(
                            event = event,
                            photoStorage = photoStorage,
                            uid = uid,
                            decryptText = decryptText,
                            onEdit = { onEditTimelineEvent(event) },
                            onDelete = { onDeleteTimelineEvent(event) }
                        )
                    }
                }
            }

            2 -> {
                // JOURNAL TAB
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Linked Reflections",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Button(
                            onClick = onAddJournalEntry,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("profile_add_journal_button")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Write Entry")
                        }
                    }
                }
                if (journalEntries.isEmpty()) {
                    item {
                        EditorialEmptyState(
                            icon = Icons.Outlined.AutoStories,
                            title = "No Reflections Yet",
                            subtitle = "Capture private thoughts, lessons learned, and cherished memories with ${relationship.name}.",
                            actionLabel = "Write Reflection",
                            onAction = onAddJournalEntry
                        )
                    }
                } else {
                    items(journalEntries, key = { it.id }) { entry ->
                        JournalEntryCard(
                            entry = entry,
                            personName = relationship.name,
                            previewText = decryptText(entry.contentEnc),
                            photoStorage = photoStorage,
                            uid = uid,
                            onClick = { onOpenJournalEntry(entry) },
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            else -> {
                // MORE / OVERVIEW TAB
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Duration breakdown card
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text("Relationship Duration", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(duration.verboseText, style = MaterialTheme.typography.titleLarge, color = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = "Started ${VaultDateUtils.formatEpochDay(relationship.startDateEpochDay)}" +
                                        (relationship.endDateEpochDay?.let { " • Ended ${VaultDateUtils.formatEpochDay(it)}" } ?: " • Ongoing"),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Encrypted Personal Notes
                        val plainNotes = decryptText(relationship.privateNotesEnc)
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                                    Text("Encrypted Personal Notes", style = MaterialTheme.typography.titleSmall)
                                }
                                Text(
                                    text = plainNotes.ifBlank { "No private notes recorded yet. Tap Edit Profile to add personal reflections." },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Important Dates for this person
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Important Dates", style = MaterialTheme.typography.titleMedium)
                            TextButton(onClick = onAddImportantDate) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Add Date")
                            }
                        }

                        if (importantDates.isEmpty()) {
                            Text(
                                text = "No birthdays or anniversaries saved for ${relationship.name}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            importantDates.forEach { date ->
                                Card(
                                    shape = MaterialTheme.shapes.small,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column {
                                                Text(date.title, style = MaterialTheme.typography.titleSmall)
                                                Text(
                                                    "${date.dateTypeEnum.label} • ${VaultDateUtils.formatMonthDay(date.month.toInt(), date.dayOfMonth.toInt())}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        IconButton(onClick = { onToggleDateReminder(date) }) {
                                            Icon(
                                                imageVector = if (date.reminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                                contentDescription = "Toggle reminder",
                                                tint = if (date.reminderEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onDeleteImportantDate(date) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = "Delete date", tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }

                        // Status & Lifecycle Actions
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val nextStatus = if (relationship.statusEnum == RelationshipStatus.ARCHIVED) {
                                        RelationshipStatus.PAST
                                    } else {
                                        RelationshipStatus.ARCHIVED
                                    }
                                    onChangeStatus(nextStatus, relationship.endDateEpochDay ?: VaultDateUtils.todayEpochDay())
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Icon(Icons.Default.Archive, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (relationship.statusEnum == RelationshipStatus.ARCHIVED) "Unarchive" else "Archive")
                            }
                            Button(
                                onClick = { showDeleteConfirm = true },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("delete_relationship_button"),
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            ) {
                                Icon(Icons.Default.DeleteOutline, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Delete")
                            }
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete ${relationship.name}'s Vault?") },
            text = {
                Text("This permanently deletes this relationship profile, linked photographs, timeline milestones, and important dates.")
            },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    onDeleteRelationship()
                }) {
                    Text("Delete Permanently", color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
fun TimelineEventRow(
    event: TimelineEvent,
    photoStorage: VaultPhotoStorage,
    uid: String,
    decryptText: (String?) -> String,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Vertical timeline rail + dot
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(top = 6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary)
            )
            Box(
                modifier = Modifier
                    .width(2.dp)
                    .height(84.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant)
            )
        }

        Card(
            modifier = Modifier
                .weight(1f)
                .clickable(onClick = onEdit),
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                    .padding(14.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = event.eventTypeEnum.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = VaultDateUtils.formatEpochDay(event.eventDateEpochDay),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = event.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (!event.description.isNullOrBlank()) {
                        Text(
                            text = event.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    val note = decryptText(event.privateNotesEnc)
                    if (note.isNotBlank()) {
                        Text(
                            text = note,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (!event.photoFileName.isNullOrBlank()) {
                        VaultPhotoImage(
                            photoStorage = photoStorage,
                            uid = uid,
                            fileName = event.photoFileName,
                            contentDescription = event.title,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Delete event",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
