package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.model.ImportantDate
import com.example.model.ImportantDateType
import com.example.model.JournalEntry
import com.example.model.JournalMood
import com.example.model.MemoryPhoto
import com.example.model.Relationship
import com.example.model.RelationshipCategory
import com.example.model.RelationshipStatus
import com.example.model.TimelineEvent
import com.example.model.TimelineEventType
import com.example.model.VaultDateUtils
import com.example.security.VaultPhotoStorage
import com.example.ui.components.VaultDatePickerDialog
import java.time.LocalDate

@Composable
fun RelationshipEditorDialog(
    existing: Relationship?,
    photoStorage: VaultPhotoStorage,
    decryptText: (String?) -> String,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        nickname: String?,
        category: RelationshipCategory,
        status: RelationshipStatus,
        startEpochDay: Long,
        endEpochDay: Long?,
        locationStarted: String?,
        description: String?,
        privateNotesPlain: String?,
        profilePhotoUri: Uri?,
        coverPhotoUri: Uri?,
        favorite: Boolean
    ) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var nickname by remember { mutableStateOf(existing?.nickname ?: "") }
    var category by remember { mutableStateOf(existing?.categoryEnum ?: RelationshipCategory.PARTNER) }
    var status by remember { mutableStateOf(existing?.statusEnum ?: RelationshipStatus.CURRENT) }
    var startEpochDay by remember { mutableLongStateOf(existing?.startDateEpochDay ?: VaultDateUtils.todayEpochDay()) }
    var endEpochDay by remember { mutableStateOf(existing?.endDateEpochDay) }
    var locationStarted by remember { mutableStateOf(existing?.locationStarted ?: "") }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var privateNotes by remember { mutableStateOf(decryptText(existing?.privateNotesEnc)) }
    var profilePhotoUri by remember { mutableStateOf<Uri?>(null) }
    var coverPhotoUri by remember { mutableStateOf<Uri?>(null) }
    var favorite by remember { mutableStateOf(existing?.favoriteFlag ?: false) }

    var showStartDatePicker by remember { mutableStateOf(false) }
    var showEndDatePicker by remember { mutableStateOf(false) }
    var pendingCameraTarget by remember { mutableStateOf<String?>(null) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }

    val profilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) profilePhotoUri = uri }
    )
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) coverPhotoUri = uri }
    )
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            if (success && cameraTempUri != null) {
                if (pendingCameraTarget == "profile") profilePhotoUri = cameraTempUri
                else if (pendingCameraTarget == "cover") coverPhotoUri = cameraTempUri
            }
        }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Relationship Profile" else "Edit Profile") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text("Full Name *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rel_name_input")
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { nickname = it.take(60) },
                    label = { Text("Preferred Nickname") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Status", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RelationshipStatus.entries.forEach { st ->
                        FilterChip(
                            selected = status == st,
                            onClick = {
                                status = st
                                if (st == RelationshipStatus.CURRENT) endEpochDay = null
                                else if (endEpochDay == null) endEpochDay = VaultDateUtils.todayEpochDay()
                            },
                            label = { Text(st.label) }
                        )
                    }
                }

                Text("Category", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RelationshipCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showStartDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Start Date: ${VaultDateUtils.formatEpochDay(startEpochDay)}")
                }

                if (status != RelationshipStatus.CURRENT) {
                    OutlinedButton(
                        onClick = { showEndDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            endEpochDay?.let { "End Date: ${VaultDateUtils.formatEpochDay(it)}" }
                                ?: "Select End Date (Optional)"
                        )
                    }
                }

                OutlinedTextField(
                    value = locationStarted,
                    onValueChange = { locationStarted = it.take(120) },
                    label = { Text("Location Started") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(1000) },
                    label = { Text("Personal Description") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = privateNotes,
                    onValueChange = { privateNotes = it.take(4000) },
                    label = { Text("Private Notes (Encrypted)") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Profile & Cover Photos", style = MaterialTheme.typography.labelMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            profilePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(if (profilePhotoUri != null) "Portrait Ready" else "Portrait")
                    }
                    OutlinedButton(
                        onClick = {
                            val tempUri = photoStorage.createTempCameraUri()
                            cameraTempUri = tempUri
                            pendingCameraTarget = "profile"
                            cameraLauncher.launch(tempUri)
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Camera")
                    }
                }

                OutlinedButton(
                    onClick = {
                        coverPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (coverPhotoUri != null) "Cover Photo Selected" else "Select Cover Photo")
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.clickable { favorite = !favorite }
                ) {
                    Checkbox(checked = favorite, onCheckedChange = { favorite = it })
                    Text("Mark as cherished favorite", style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            name,
                            nickname.takeIf { it.isNotBlank() },
                            category,
                            status,
                            startEpochDay,
                            endEpochDay,
                            locationStarted.takeIf { it.isNotBlank() },
                            description.takeIf { it.isNotBlank() },
                            privateNotes.takeIf { it.isNotBlank() },
                            profilePhotoUri,
                            coverPhotoUri,
                            favorite
                        )
                    }
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("rel_save_button")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showStartDatePicker) {
        VaultDatePickerDialog(
            initialEpochDay = startEpochDay,
            onDateSelected = { picked ->
                startEpochDay = picked
                if (endEpochDay != null && endEpochDay!! < picked) endEpochDay = picked
            },
            onDismiss = { showStartDatePicker = false }
        )
    }

    if (showEndDatePicker) {
        VaultDatePickerDialog(
            initialEpochDay = endEpochDay ?: startEpochDay,
            onDateSelected = { picked ->
                endEpochDay = maxOf(picked, startEpochDay)
            },
            onDismiss = { showEndDatePicker = false }
        )
    }
}

@Composable
fun AddPhotosDialog(
    relationships: List<Relationship>,
    preselectedRelationshipId: String?,
    photoStorage: VaultPhotoStorage,
    onDismiss: () -> Unit,
    onUpload: (relationshipId: String, uris: List<Uri>, albumName: String, caption: String?, photoDateEpochDay: Long) -> Unit
) {
    var selectedRelId by remember { mutableStateOf(preselectedRelationshipId ?: relationships.firstOrNull()?.id.orEmpty()) }
    var albumName by remember { mutableStateOf("Moments") }
    var caption by remember { mutableStateOf("") }
    var dateEpochDay by remember { mutableLongStateOf(VaultDateUtils.todayEpochDay()) }
    var pickedUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var showDatePicker by remember { mutableStateOf(false) }
    var cameraTempUri by remember { mutableStateOf<Uri?>(null) }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(10),
        onResult = { uris -> if (uris.isNotEmpty()) pickedUris = pickedUris + uris }
    )
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { ok ->
            if (ok && cameraTempUri != null) {
                pickedUris = pickedUris + cameraTempUri!!
            }
        }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to Memory Vault") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (relationships.isEmpty()) {
                    Text(
                        "Create a relationship profile first before uploading photographs.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                } else {
                    Text("Associate With", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        relationships.forEach { rel ->
                            FilterChip(
                                selected = selectedRelId == rel.id,
                                onClick = { selectedRelId = rel.id },
                                label = { Text(rel.name) }
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                multiPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Gallery")
                        }
                        OutlinedButton(
                            onClick = {
                                val temp = photoStorage.createTempCameraUri()
                                cameraTempUri = temp
                                cameraLauncher.launch(temp)
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Camera")
                        }
                    }

                    if (pickedUris.isNotEmpty()) {
                        Text(
                            "${pickedUris.size} photograph${if (pickedUris.size == 1) "" else "s"} ready to encrypt",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    OutlinedTextField(
                        value = albumName,
                        onValueChange = { albumName = it.take(80) },
                        label = { Text("Album Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = caption,
                        onValueChange = { caption = it.take(500) },
                        label = { Text("Caption / Memory Note") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedButton(
                        onClick = { showDatePicker = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Date: ${VaultDateUtils.formatEpochDay(dateEpochDay)}")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (selectedRelId.isNotBlank() && pickedUris.isNotEmpty()) {
                        onUpload(selectedRelId, pickedUris, albumName.ifBlank { "Moments" }, caption.takeIf { it.isNotBlank() }, dateEpochDay)
                    }
                },
                enabled = selectedRelId.isNotBlank() && pickedUris.isNotEmpty()
            ) {
                Text("Encrypt & Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        VaultDatePickerDialog(
            initialEpochDay = dateEpochDay,
            onDateSelected = { dateEpochDay = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun EditMemoryDialog(
    memory: MemoryPhoto,
    onDismiss: () -> Unit,
    onSave: (albumName: String, caption: String?, photoDateEpochDay: Long) -> Unit
) {
    var albumName by remember { mutableStateOf(memory.albumName) }
    var caption by remember { mutableStateOf(memory.caption ?: "") }
    var dateEpochDay by remember { mutableLongStateOf(memory.photoDateEpochDay) }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit Photograph Details") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = albumName,
                    onValueChange = { albumName = it.take(80) },
                    label = { Text("Album Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = caption,
                    onValueChange = { caption = it.take(500) },
                    label = { Text("Caption") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Date: ${VaultDateUtils.formatEpochDay(dateEpochDay)}")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(albumName.ifBlank { "Moments" }, caption.takeIf { it.isNotBlank() }, dateEpochDay) }
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        VaultDatePickerDialog(
            initialEpochDay = dateEpochDay,
            onDateSelected = { dateEpochDay = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun TimelineEventEditorDialog(
    existing: TimelineEvent?,
    photoStorage: VaultPhotoStorage,
    decryptText: (String?) -> String,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        eventType: TimelineEventType,
        eventDateEpochDay: Long,
        description: String?,
        privateNotesPlain: String?,
        newPhotoUri: Uri?
    ) -> Unit
) {
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var eventType by remember { mutableStateOf(existing?.eventTypeEnum ?: TimelineEventType.MILESTONE) }
    var eventDate by remember { mutableLongStateOf(existing?.eventDateEpochDay ?: VaultDateUtils.todayEpochDay()) }
    var description by remember { mutableStateOf(existing?.description ?: "") }
    var privateNotes by remember { mutableStateOf(decryptText(existing?.privateNotesEnc)) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) photoUri = uri }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Timeline Milestone" else "Edit Milestone") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Event Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Milestone Type", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TimelineEventType.entries.forEach { type ->
                        FilterChip(
                            selected = eventType == type,
                            onClick = { eventType = type },
                            label = { Text(type.label) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Date: ${VaultDateUtils.formatEpochDay(eventDate)}")
                }

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it.take(2000) },
                    label = { Text("Story & Details") },
                    minLines = 2,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = privateNotes,
                    onValueChange = { privateNotes = it.take(2000) },
                    label = { Text("Personal Notes (Encrypted)") },
                    minLines = 2,
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (photoUri != null) "Photo Attached" else "Attach Optional Photograph")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            title,
                            eventType,
                            eventDate,
                            description.takeIf { it.isNotBlank() },
                            privateNotes.takeIf { it.isNotBlank() },
                            photoUri
                        )
                    }
                },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        VaultDatePickerDialog(
            initialEpochDay = eventDate,
            onDateSelected = { eventDate = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun JournalEditorDialog(
    existing: JournalEntry?,
    relationships: List<Relationship>,
    preselectedRelationshipId: String?,
    decryptText: (String?) -> String,
    onDismiss: () -> Unit,
    onSave: (
        relationshipId: String?,
        title: String,
        contentPlain: String,
        mood: JournalMood,
        entryDateEpochDay: Long,
        newPhotoUri: Uri?
    ) -> Unit
) {
    var relationshipId by remember { mutableStateOf(existing?.relationshipId ?: preselectedRelationshipId) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var content by remember { mutableStateOf(decryptText(existing?.contentEnc)) }
    var mood by remember { mutableStateOf(existing?.moodEnum ?: JournalMood.REFLECTIVE) }
    var entryDate by remember { mutableLongStateOf(existing?.entryDateEpochDay ?: VaultDateUtils.todayEpochDay()) }
    var photoUri by remember { mutableStateOf<Uri?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
        onResult = { uri -> if (uri != null) photoUri = uri }
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "New Journal Reflection" else "Edit Reflection") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(140) },
                    label = { Text("Title *") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_title_input")
                )

                Text("Link to Relationship (Optional)", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = relationshipId == null,
                        onClick = { relationshipId = null },
                        label = { Text("Personal Only") }
                    )
                    relationships.forEach { rel ->
                        FilterChip(
                            selected = relationshipId == rel.id,
                            onClick = { relationshipId = rel.id },
                            label = { Text(rel.name) }
                        )
                    }
                }

                Text("Mood / Reflection Theme", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    JournalMood.entries.forEach { m ->
                        FilterChip(
                            selected = mood == m,
                            onClick = { mood = m },
                            label = { Text(m.label) }
                        )
                    }
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Date: ${VaultDateUtils.formatEpochDay(entryDate)}")
                }

                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(10000) },
                    label = { Text("Your Private Reflection *") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("journal_body_input")
                )

                OutlinedButton(
                    onClick = {
                        picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (photoUri != null) "Photograph Attached" else "Attach Photograph")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && content.isNotBlank()) {
                        onSave(relationshipId, title, content, mood, entryDate, photoUri)
                    }
                },
                enabled = title.isNotBlank() && content.isNotBlank(),
                modifier = Modifier.testTag("journal_save_button")
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        VaultDatePickerDialog(
            initialEpochDay = entryDate,
            onDateSelected = { entryDate = it },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun ImportantDateEditorDialog(
    existing: ImportantDate?,
    relationships: List<Relationship>,
    preselectedRelationshipId: String?,
    onDismiss: () -> Unit,
    onSave: (
        relationshipId: String?,
        title: String,
        dateType: ImportantDateType,
        month: Int,
        dayOfMonth: Int,
        year: Int?,
        recurringYearly: Boolean,
        reminderEnabled: Boolean,
        notes: String?
    ) -> Unit
) {
    val today = LocalDate.now()
    var relationshipId by remember { mutableStateOf(existing?.relationshipId ?: preselectedRelationshipId) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var dateType by remember { mutableStateOf(existing?.dateTypeEnum ?: ImportantDateType.ANNIVERSARY) }
    var month by remember { mutableIntStateOf(existing?.month?.toInt() ?: today.monthValue) }
    var dayOfMonth by remember { mutableIntStateOf(existing?.dayOfMonth?.toInt() ?: today.dayOfMonth) }
    var year by remember { mutableStateOf(existing?.year?.toInt()) }
    var recurring by remember { mutableStateOf(existing?.recurringYearly ?: true) }
    var reminderEnabled by remember { mutableStateOf(existing?.reminderEnabled ?: true) }
    var notes by remember { mutableStateOf(existing?.notes ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "Add Important Date" else "Edit Important Date") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text("Event Title *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ImportantDateType.entries.forEach { t ->
                        FilterChip(
                            selected = dateType == t,
                            onClick = { dateType = t },
                            label = { Text(t.label) }
                        )
                    }
                }

                if (relationships.isNotEmpty()) {
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = relationshipId == null,
                            onClick = { relationshipId = null },
                            label = { Text("General") }
                        )
                        relationships.forEach { rel ->
                            FilterChip(
                                selected = relationshipId == rel.id,
                                onClick = { relationshipId = rel.id },
                                label = { Text(rel.name) }
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showDatePicker = true },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("${VaultDateUtils.formatMonthDay(month, dayOfMonth)}${year?.let { ", $it" } ?: ""}")
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Repeat Yearly", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = recurring, onCheckedChange = { recurring = it })
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Send Notification Reminder", style = MaterialTheme.typography.bodyMedium)
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text("Notes") },
                    maxLines = 3,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank()) {
                        onSave(
                            relationshipId,
                            title,
                            dateType,
                            month,
                            dayOfMonth,
                            year,
                            recurring,
                            reminderEnabled,
                            notes.takeIf { it.isNotBlank() }
                        )
                    }
                },
                enabled = title.isNotBlank()
            ) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )

    if (showDatePicker) {
        val current = LocalDate.of(year ?: today.year, month.coerceIn(1, 12), dayOfMonth.coerceIn(1, 28))
        VaultDatePickerDialog(
            initialEpochDay = current.toEpochDay(),
            onDateSelected = { epoch ->
                val d = LocalDate.ofEpochDay(epoch)
                month = d.monthValue
                dayOfMonth = d.dayOfMonth
                year = d.year
            },
            onDismiss = { showDatePicker = false }
        )
    }
}

@Composable
fun SetupPinDialog(
    onDismiss: () -> Unit,
    onPinConfirmed: (String) -> Unit
) {
    var pin by remember { mutableStateOf("") }
    var confirmPin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configure 4-Digit Vault PIN") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Choose a 4-digit PIN to protect your Relationship Vault when opening the app or after inactivity.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin = it },
                    label = { Text("4-Digit PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = confirmPin,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) confirmPin = it },
                    label = { Text("Confirm PIN") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (error != null) {
                    Text(error ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                when {
                    pin.length != 4 -> error = "PIN must be exactly 4 digits."
                    pin != confirmPin -> error = "PIN entries do not match."
                    else -> onPinConfirmed(pin)
                }
            }) {
                Text("Save PIN")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
