package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.model.ImportantDate
import com.example.model.VaultDateUtils
import com.example.ui.UiState
import com.example.ui.VaultDataSnapshot
import com.example.ui.components.EditorialEmptyState
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ImportantDatesScreen(
    vaultState: UiState<VaultDataSnapshot>,
    onBack: () -> Unit,
    onAddImportantDate: () -> Unit,
    onEditImportantDate: (ImportantDate) -> Unit,
    onToggleReminder: (ImportantDate) -> Unit,
    onDeleteImportantDate: (ImportantDate) -> Unit
) {
    val context = LocalContext.current
    var currentMonth by remember { mutableStateOf(YearMonth.now()) }
    var selectedDay by remember { mutableStateOf<Int?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { /* Handled gracefully */ }
    )

    val ensureNotificationPermission: (() -> Unit) -> Unit = { action ->
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        action()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Important Dates & Reminders") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("calendar_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddImportantDate,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("add_important_date_fab")
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add important date")
            }
        }
    ) { padding ->
        when (vaultState) {
            is UiState.Loading -> Box(Modifier.fillMaxSize().padding(padding))
            is UiState.Error -> EditorialEmptyState(
                icon = Icons.Default.CalendarMonth,
                title = "Error Loading Dates",
                subtitle = vaultState.message,
                modifier = Modifier.padding(padding)
            )
            is UiState.Success -> {
                val dates = vaultState.data.importantDates
                val relNames = vaultState.data.relationships.associate { it.id to it.name }
                val monthDates = dates.filter { it.month.toInt() == currentMonth.monthValue }
                val highlightedDays = monthDates.map { it.dayOfMonth.toInt() }.toSet()

                val visibleDates = if (selectedDay != null) {
                    monthDates.filter { it.dayOfMonth.toInt() == selectedDay }
                } else {
                    dates
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .background(MaterialTheme.colorScheme.background),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Calendar Month Card
                    item {
                        Card(
                            shape = MaterialTheme.shapes.medium,
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(onClick = {
                                        currentMonth = currentMonth.minusMonths(1)
                                        selectedDay = null
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Previous month")
                                    }
                                    Text(
                                        text = "${currentMonth.month.getDisplayName(TextStyle.FULL, Locale.getDefault())} ${currentMonth.year}",
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    IconButton(onClick = {
                                        currentMonth = currentMonth.plusMonths(1)
                                        selectedDay = null
                                    }) {
                                        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Next month")
                                    }
                                }

                                // Day of week header
                                Row(modifier = Modifier.fillMaxWidth()) {
                                    DayOfWeek.entries.forEach { dow ->
                                        Text(
                                            text = dow.getDisplayName(TextStyle.SHORT, Locale.getDefault()).take(2),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }

                                // Calendar grid
                                val firstDayOffset = currentMonth.atDay(1).dayOfWeek.value - 1
                                val totalDays = currentMonth.lengthOfMonth()
                                val cells = List(firstDayOffset) { null } + (1..totalDays).toList()
                                cells.chunked(7).forEach { week ->
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        week.forEach { dayNum ->
                                            if (dayNum == null) {
                                                Spacer(Modifier.weight(1f))
                                            } else {
                                                val isMarked = dayNum in highlightedDays
                                                val isSelected = selectedDay == dayNum
                                                val isToday = currentMonth == YearMonth.now() && LocalDate.now().dayOfMonth == dayNum
                                                Box(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .aspectRatio(1f)
                                                        .padding(2.dp)
                                                        .clip(CircleShape)
                                                        .background(
                                                            when {
                                                                isSelected -> MaterialTheme.colorScheme.primary
                                                                isMarked -> MaterialTheme.colorScheme.primaryContainer
                                                                isToday -> MaterialTheme.colorScheme.secondaryContainer
                                                                else -> MaterialTheme.colorScheme.surface
                                                            }
                                                        )
                                                        .clickable {
                                                            selectedDay = if (selectedDay == dayNum) null else dayNum
                                                        },
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Text(
                                                        text = dayNum.toString(),
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = when {
                                                            isSelected -> MaterialTheme.colorScheme.onPrimary
                                                            isMarked -> MaterialTheme.colorScheme.onPrimaryContainer
                                                            else -> MaterialTheme.colorScheme.onSurface
                                                        },
                                                        fontWeight = if (isMarked || isSelected) FontWeight.Bold else FontWeight.Normal
                                                    )
                                                }
                                            }
                                        }
                                        repeat(7 - week.size) {
                                            Spacer(Modifier.weight(1f))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = if (selectedDay != null) {
                                "Events on ${VaultDateUtils.formatMonthDay(currentMonth.monthValue, selectedDay!!)}"
                            } else {
                                "All Upcoming Milestones"
                            },
                            style = MaterialTheme.typography.titleMedium
                        )
                    }

                    if (visibleDates.isEmpty()) {
                        item {
                            EditorialEmptyState(
                                icon = Icons.Default.CalendarMonth,
                                title = "No Dates Recorded",
                                subtitle = "Add birthdays, anniversaries, and custom reminders to receive private notifications.",
                                actionLabel = "Add Important Date",
                                onAction = onAddImportantDate
                            )
                        }
                    } else {
                        items(visibleDates, key = { it.id }) { date ->
                            val daysAway = VaultDateUtils.daysUntil(date)
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onEditImportantDate(date) },
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), MaterialTheme.shapes.medium)
                                        .padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Surface(
                                                color = MaterialTheme.colorScheme.primaryContainer,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = date.dateTypeEnum.label,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                            Text(
                                                text = when (daysAway) {
                                                    0L -> "Today"
                                                    1L -> "Tomorrow"
                                                    else -> "In $daysAway days"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        }
                                        Text(date.title, style = MaterialTheme.typography.titleMedium)
                                        val person = date.relationshipId?.let { relNames[it] }
                                        Text(
                                            text = VaultDateUtils.formatMonthDay(date.month.toInt(), date.dayOfMonth.toInt()) +
                                                (person?.let { " • $it" } ?: ""),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }

                                    Row {
                                        IconButton(onClick = {
                                            ensureNotificationPermission { onToggleReminder(date) }
                                        }) {
                                            Icon(
                                                imageVector = if (date.reminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsOff,
                                                contentDescription = "Toggle notification reminder",
                                                tint = if (date.reminderEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onDeleteImportantDate(date) }) {
                                            Icon(
                                                Icons.Default.DeleteOutline,
                                                contentDescription = "Delete date",
                                                tint = MaterialTheme.colorScheme.error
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
    }
}
