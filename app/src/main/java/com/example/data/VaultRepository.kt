package com.example.data

import android.content.Context
import com.example.R
import com.example.model.ImportantDate
import com.example.model.ImportantDateType
import com.example.model.JournalEntry
import com.example.model.JournalMood
import com.example.model.MemoryPhoto
import com.example.model.Relationship
import com.example.model.RelationshipCategory
import com.example.model.RelationshipStatus
import com.example.model.ThemePreference
import com.example.model.TimelineEvent
import com.example.model.TimelineEventType
import com.example.model.UserProfile
import com.example.security.VaultCryptoManager
import com.example.security.VaultPhotoStorage
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.CollectionReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

class VaultRepository(
    private val db: FirebaseFirestore,
    val crypto: VaultCryptoManager,
    val photoStorage: VaultPhotoStorage,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        crypto = VaultCryptoManager(),
        photoStorage = VaultPhotoStorage(context.applicationContext, VaultCryptoManager())
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Relationship Vault.")
        if (expectedUid != null) {
            check(uid == expectedUid) { "Signed-in user changed; refusing cross-user access." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun relationshipsCol(uid: String) = userDoc(uid).collection("relationships")
    private fun memoriesCol(uid: String) = userDoc(uid).collection("memories")
    private fun timelineCol(uid: String) = userDoc(uid).collection("timeline_events")
    private fun journalCol(uid: String) = userDoc(uid).collection("journal_entries")
    private fun datesCol(uid: String) = userDoc(uid).collection("important_dates")

    private inline fun <reified T> observeCollection(
        uid: String,
        path: String,
        crossinline collectionProvider: (String) -> CollectionReference
    ): Flow<List<T>> = flow {
        requireUserId(uid)
        emitAll(
            collectionProvider(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        T::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserProfile(uid: String): Flow<UserProfile?> = flow {
        requireUserId(uid)
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snap ->
                    if (snap.exists()) {
                        snap.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exToLog = firestoreError ?: (error as? Exception)
                    if (exToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRelationships(uid: String): Flow<List<Relationship>> =
        observeCollection(uid, "users/$uid/relationships", ::relationshipsCol)

    fun observeMemories(uid: String): Flow<List<MemoryPhoto>> =
        observeCollection(uid, "users/$uid/memories", ::memoriesCol)

    fun observeTimelineEvents(uid: String): Flow<List<TimelineEvent>> =
        observeCollection(uid, "users/$uid/timeline_events", ::timelineCol)

    fun observeJournalEntries(uid: String): Flow<List<JournalEntry>> =
        observeCollection(uid, "users/$uid/journal_entries", ::journalCol)

    fun observeImportantDates(uid: String): Flow<List<ImportantDate>> =
        observeCollection(uid, "users/$uid/important_dates", ::datesCol)

    suspend fun ensureUserProfile(
        uid: String,
        displayName: String,
        email: String?,
        themePreference: ThemePreference
    ): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId(uid)
            val docRef = userDoc(uid)
            val existing = docRef.get().await()
            val safeName = displayName.trim().ifBlank { "Vault Owner" }.take(80)
            val safeEmail = email?.trim()?.takeIf { it.isNotBlank() }?.take(120)
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail,
                    "themePreference" to themePreference.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mutableMapOf<String, Any>(
                    "displayName" to safeName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (safeEmail != null) updates["email"] = safeEmail
                docRef.update(updates).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateThemePreference(uid: String, theme: ThemePreference): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId(uid)
            userDoc(uid).update(
                mapOf(
                    "themePreference" to theme.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun saveRelationship(
        uid: String,
        existingId: String? = null,
        name: String,
        nickname: String?,
        category: RelationshipCategory,
        status: RelationshipStatus,
        startDateEpochDay: Long,
        endDateEpochDay: Long?,
        locationStarted: String?,
        description: String?,
        privateNotesPlain: String?,
        profilePhotoFile: String?,
        coverPhotoFile: String?,
        favoriteFlag: Boolean
    ): Result<String> {
        val col = relationshipsCol(uid)
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        val path = docRef.path
        return try {
            requireUserId(uid)
            val safeName = name.trim().take(80)
            require(safeName.isNotEmpty()) { "Name is required." }
            val safeEnd = endDateEpochDay?.takeIf { it >= startDateEpochDay }
            val safeNotesEnc = privateNotesPlain?.trim()?.takeIf { it.isNotEmpty() }
                ?.take(5000)
                ?.let { crypto.encryptString(it) }
                ?.take(8000)

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "name" to safeName,
                    "nickname" to nickname?.trim()?.takeIf { it.isNotEmpty() }?.take(60),
                    "category" to category.name,
                    "status" to status.name,
                    "startDateEpochDay" to startDateEpochDay,
                    "endDateEpochDay" to safeEnd,
                    "locationStarted" to locationStarted?.trim()?.takeIf { it.isNotEmpty() }?.take(120),
                    "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(1000),
                    "privateNotesEnc" to safeNotesEnc,
                    "profilePhotoFile" to profilePhotoFile?.takeIf { it.isNotBlank() }?.take(200),
                    "coverPhotoFile" to coverPhotoFile?.takeIf { it.isNotBlank() }?.take(200),
                    "favoriteFlag" to favoriteFlag,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                val updates = mapOf<String, Any>(
                    "name" to safeName,
                    "nickname" to (nickname?.trim()?.takeIf { it.isNotEmpty() }?.take(60) ?: FieldValue.delete()),
                    "category" to category.name,
                    "status" to status.name,
                    "startDateEpochDay" to startDateEpochDay,
                    "endDateEpochDay" to (safeEnd ?: FieldValue.delete()),
                    "locationStarted" to (locationStarted?.trim()?.takeIf { it.isNotEmpty() }?.take(120) ?: FieldValue.delete()),
                    "description" to (description?.trim()?.takeIf { it.isNotEmpty() }?.take(1000) ?: FieldValue.delete()),
                    "privateNotesEnc" to (safeNotesEnc ?: FieldValue.delete()),
                    "profilePhotoFile" to (profilePhotoFile?.takeIf { it.isNotBlank() }?.take(200) ?: FieldValue.delete()),
                    "coverPhotoFile" to (coverPhotoFile?.takeIf { it.isNotBlank() }?.take(200) ?: FieldValue.delete()),
                    "favoriteFlag" to favoriteFlag,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(updates).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateRelationshipStatus(
        uid: String,
        relationshipId: String,
        status: RelationshipStatus,
        endDateEpochDay: Long?
    ): Result<Unit> {
        val docRef = relationshipsCol(uid).document(relationshipId)
        return try {
            requireUserId(uid)
            val updates = mutableMapOf<String, Any>(
                "status" to status.name,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (endDateEpochDay != null) {
                updates["endDateEpochDay"] = endDateEpochDay
            } else if (status == RelationshipStatus.CURRENT) {
                updates["endDateEpochDay"] = FieldValue.delete()
            }
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteRelationship(uid: String, relationship: Relationship): Result<Unit> {
        val docRef = relationshipsCol(uid).document(relationship.id)
        return try {
            requireUserId(uid)
            // Delete linked memories, timeline events, and important dates cleanly
            val memories = memoriesCol(uid).whereEqualTo("relationshipId", relationship.id).get().await()
            memories.documents.forEach { doc ->
                doc.getString("localFileName")?.let { photoStorage.deletePhotoFile(uid, it) }
                doc.reference.delete().await()
            }
            val events = timelineCol(uid).whereEqualTo("relationshipId", relationship.id).get().await()
            events.documents.forEach { doc ->
                doc.getString("photoFileName")?.let { photoStorage.deletePhotoFile(uid, it) }
                doc.reference.delete().await()
            }
            val dates = datesCol(uid).whereEqualTo("relationshipId", relationship.id).get().await()
            dates.documents.forEach { it.reference.delete().await() }

            photoStorage.deletePhotoFile(uid, relationship.profilePhotoFile)
            photoStorage.deletePhotoFile(uid, relationship.coverPhotoFile)
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveMemoryPhoto(
        uid: String,
        existingId: String? = null,
        relationshipId: String,
        albumName: String,
        caption: String?,
        localFileName: String,
        photoDateEpochDay: Long,
        favoriteFlag: Boolean = false
    ): Result<String> {
        val col = memoriesCol(uid)
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            requireUserId(uid)
            require(relationshipId.isNotBlank()) { "Relationship ID is required." }
            require(localFileName.isNotBlank()) { "Photo file is required." }
            val safeAlbum = albumName.trim().ifBlank { "Moments" }.take(80)
            val safeCaption = caption?.trim()?.takeIf { it.isNotEmpty() }?.take(500)

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "relationshipId" to relationshipId,
                    "albumName" to safeAlbum,
                    "caption" to safeCaption,
                    "localFileName" to localFileName.take(200),
                    "photoDateEpochDay" to photoDateEpochDay,
                    "favoriteFlag" to favoriteFlag,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf<String, Any>(
                        "relationshipId" to relationshipId,
                        "albumName" to safeAlbum,
                        "caption" to (safeCaption ?: FieldValue.delete()),
                        "localFileName" to localFileName.take(200),
                        "photoDateEpochDay" to photoDateEpochDay,
                        "favoriteFlag" to favoriteFlag,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemoryPhoto(uid: String, memory: MemoryPhoto): Result<Unit> {
        val docRef = memoriesCol(uid).document(memory.id)
        return try {
            requireUserId(uid)
            docRef.delete().await()
            photoStorage.deletePhotoFile(uid, memory.localFileName)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveTimelineEvent(
        uid: String,
        existingId: String? = null,
        relationshipId: String,
        title: String,
        eventType: TimelineEventType,
        eventDateEpochDay: Long,
        description: String?,
        privateNotesPlain: String?,
        photoFileName: String?
    ): Result<String> {
        val col = timelineCol(uid)
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            requireUserId(uid)
            val safeTitle = title.trim().take(120)
            require(safeTitle.isNotEmpty()) { "Event title is required." }
            val safeNotesEnc = privateNotesPlain?.trim()?.takeIf { it.isNotEmpty() }
                ?.take(2500)
                ?.let { crypto.encryptString(it) }
                ?.take(4000)

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "relationshipId" to relationshipId,
                    "title" to safeTitle,
                    "eventType" to eventType.name,
                    "eventDateEpochDay" to eventDateEpochDay,
                    "description" to description?.trim()?.takeIf { it.isNotEmpty() }?.take(2000),
                    "privateNotesEnc" to safeNotesEnc,
                    "photoFileName" to photoFileName?.takeIf { it.isNotBlank() }?.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf<String, Any>(
                        "relationshipId" to relationshipId,
                        "title" to safeTitle,
                        "eventType" to eventType.name,
                        "eventDateEpochDay" to eventDateEpochDay,
                        "description" to (description?.trim()?.takeIf { it.isNotEmpty() }?.take(2000) ?: FieldValue.delete()),
                        "privateNotesEnc" to (safeNotesEnc ?: FieldValue.delete()),
                        "photoFileName" to (photoFileName?.takeIf { it.isNotBlank() }?.take(200) ?: FieldValue.delete()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteTimelineEvent(uid: String, event: TimelineEvent): Result<Unit> {
        val docRef = timelineCol(uid).document(event.id)
        return try {
            requireUserId(uid)
            docRef.delete().await()
            photoStorage.deletePhotoFile(uid, event.photoFileName)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveJournalEntry(
        uid: String,
        existingId: String? = null,
        relationshipId: String?,
        title: String,
        contentPlain: String,
        mood: JournalMood,
        entryDateEpochDay: Long,
        photoFileName: String?
    ): Result<String> {
        val col = journalCol(uid)
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            requireUserId(uid)
            val safeTitle = title.trim().take(140)
            val safeBody = contentPlain.trim().take(12000)
            require(safeTitle.isNotEmpty() && safeBody.isNotEmpty()) {
                "Title and reflection content are required."
            }
            val encryptedBody = crypto.encryptString(safeBody).take(20000)
            val linkedRel = relationshipId?.takeIf { it.isNotBlank() }

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "relationshipId" to linkedRel,
                    "title" to safeTitle,
                    "contentEnc" to encryptedBody,
                    "moodTag" to mood.name,
                    "entryDateEpochDay" to entryDateEpochDay,
                    "photoFileName" to photoFileName?.takeIf { it.isNotBlank() }?.take(200),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf<String, Any>(
                        "relationshipId" to (linkedRel ?: FieldValue.delete()),
                        "title" to safeTitle,
                        "contentEnc" to encryptedBody,
                        "moodTag" to mood.name,
                        "entryDateEpochDay" to entryDateEpochDay,
                        "photoFileName" to (photoFileName?.takeIf { it.isNotBlank() }?.take(200) ?: FieldValue.delete()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteJournalEntry(uid: String, entry: JournalEntry): Result<Unit> {
        val docRef = journalCol(uid).document(entry.id)
        return try {
            requireUserId(uid)
            docRef.delete().await()
            photoStorage.deletePhotoFile(uid, entry.photoFileName)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun saveImportantDate(
        uid: String,
        existingId: String? = null,
        relationshipId: String?,
        title: String,
        dateType: ImportantDateType,
        month: Int,
        dayOfMonth: Int,
        year: Int?,
        recurringYearly: Boolean,
        reminderEnabled: Boolean,
        notes: String?
    ): Result<String> {
        val col = datesCol(uid)
        val docRef = if (existingId.isNullOrBlank()) col.document() else col.document(existingId)
        return try {
            requireUserId(uid)
            val safeTitle = title.trim().take(120)
            require(safeTitle.isNotEmpty()) { "Title is required." }
            val safeMonth = month.coerceIn(1, 12).toLong()
            val safeDay = dayOfMonth.coerceIn(1, 31).toLong()
            val safeYear = year?.coerceIn(1900, 2150)?.toLong()
            val linkedRel = relationshipId?.takeIf { it.isNotBlank() }

            if (existingId.isNullOrBlank()) {
                val payload = mapOf(
                    "userId" to uid,
                    "relationshipId" to linkedRel,
                    "title" to safeTitle,
                    "dateType" to dateType.name,
                    "month" to safeMonth,
                    "dayOfMonth" to safeDay,
                    "year" to safeYear,
                    "recurringYearly" to recurringYearly,
                    "reminderEnabled" to reminderEnabled,
                    "notes" to notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf<String, Any>(
                        "relationshipId" to (linkedRel ?: FieldValue.delete()),
                        "title" to safeTitle,
                        "dateType" to dateType.name,
                        "month" to safeMonth,
                        "dayOfMonth" to safeDay,
                        "year" to (safeYear ?: FieldValue.delete()),
                        "recurringYearly" to recurringYearly,
                        "reminderEnabled" to reminderEnabled,
                        "notes" to (notes?.trim()?.takeIf { it.isNotEmpty() }?.take(500) ?: FieldValue.delete()),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteImportantDate(uid: String, date: ImportantDate): Result<Unit> {
        val docRef = datesCol(uid).document(date.id)
        return try {
            requireUserId(uid)
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun exportVaultJson(
        uid: String,
        relationships: List<Relationship>,
        memories: List<MemoryPhoto>,
        events: List<TimelineEvent>,
        journal: List<JournalEntry>,
        dates: List<ImportantDate>
    ): String {
        requireUserId(uid)
        val root = JSONObject().apply {
            put("app", "Relationship Vault")
            put("version", 1)
            put("exportedAtEpochMs", System.currentTimeMillis())
            put("relationships", JSONArray().apply {
                relationships.forEach { r ->
                    put(JSONObject().apply {
                        put("id", r.id)
                        put("name", r.name)
                        put("nickname", r.nickname)
                        put("category", r.category)
                        put("status", r.status)
                        put("startDateEpochDay", r.startDateEpochDay)
                        put("endDateEpochDay", r.endDateEpochDay)
                        put("locationStarted", r.locationStarted)
                        put("description", r.description)
                        put("privateNotes", crypto.decryptString(r.privateNotesEnc))
                        put("favoriteFlag", r.favoriteFlag)
                    })
                }
            })
            put("memories", JSONArray().apply {
                memories.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("relationshipId", m.relationshipId)
                        put("albumName", m.albumName)
                        put("caption", m.caption)
                        put("photoDateEpochDay", m.photoDateEpochDay)
                    })
                }
            })
            put("timelineEvents", JSONArray().apply {
                events.forEach { e ->
                    put(JSONObject().apply {
                        put("id", e.id)
                        put("relationshipId", e.relationshipId)
                        put("title", e.title)
                        put("eventType", e.eventType)
                        put("eventDateEpochDay", e.eventDateEpochDay)
                        put("description", e.description)
                        put("privateNotes", crypto.decryptString(e.privateNotesEnc))
                    })
                }
            })
            put("journalEntries", JSONArray().apply {
                journal.forEach { j ->
                    put(JSONObject().apply {
                        put("id", j.id)
                        put("relationshipId", j.relationshipId)
                        put("title", j.title)
                        put("content", crypto.decryptString(j.contentEnc))
                        put("moodTag", j.moodTag)
                        put("entryDateEpochDay", j.entryDateEpochDay)
                    })
                }
            })
            put("importantDates", JSONArray().apply {
                dates.forEach { d ->
                    put(JSONObject().apply {
                        put("id", d.id)
                        put("relationshipId", d.relationshipId)
                        put("title", d.title)
                        put("dateType", d.dateType)
                        put("month", d.month)
                        put("dayOfMonth", d.dayOfMonth)
                        put("year", d.year)
                        put("recurringYearly", d.recurringYearly)
                        put("reminderEnabled", d.reminderEnabled)
                        put("notes", d.notes)
                    })
                }
            })
        }
        return root.toString(2)
    }

    suspend fun restoreVaultFromJson(uid: String, jsonString: String): Result<Int> {
        return try {
            requireUserId(uid)
            val root = JSONObject(jsonString)
            var restoredCount = 0
            val idMap = mutableMapOf<String, String>()

            val rels = root.optJSONArray("relationships") ?: JSONArray()
            for (i in 0 until rels.length()) {
                val obj = rels.getJSONObject(i)
                val oldId = obj.optString("id")
                val res = saveRelationship(
                    uid = uid,
                    name = obj.getString("name"),
                    nickname = obj.optString("nickname").takeIf { it.isNotBlank() },
                    category = RelationshipCategory.fromRaw(obj.optString("category")),
                    status = RelationshipStatus.fromRaw(obj.optString("status")),
                    startDateEpochDay = obj.getLong("startDateEpochDay"),
                    endDateEpochDay = if (obj.has("endDateEpochDay") && !obj.isNull("endDateEpochDay")) obj.getLong("endDateEpochDay") else null,
                    locationStarted = obj.optString("locationStarted").takeIf { it.isNotBlank() },
                    description = obj.optString("description").takeIf { it.isNotBlank() },
                    privateNotesPlain = obj.optString("privateNotes").takeIf { it.isNotBlank() },
                    profilePhotoFile = null,
                    coverPhotoFile = null,
                    favoriteFlag = obj.optBoolean("favoriteFlag", false)
                )
                res.getOrNull()?.let { newId ->
                    if (oldId.isNotBlank()) idMap[oldId] = newId
                    restoredCount++
                }
            }

            val events = root.optJSONArray("timelineEvents") ?: JSONArray()
            for (i in 0 until events.length()) {
                val obj = events.getJSONObject(i)
                val mappedRel = idMap[obj.optString("relationshipId")] ?: continue
                saveTimelineEvent(
                    uid = uid,
                    relationshipId = mappedRel,
                    title = obj.getString("title"),
                    eventType = TimelineEventType.fromRaw(obj.optString("eventType")),
                    eventDateEpochDay = obj.getLong("eventDateEpochDay"),
                    description = obj.optString("description").takeIf { it.isNotBlank() },
                    privateNotesPlain = obj.optString("privateNotes").takeIf { it.isNotBlank() },
                    photoFileName = null
                ).onSuccess { restoredCount++ }
            }

            val journals = root.optJSONArray("journalEntries") ?: JSONArray()
            for (i in 0 until journals.length()) {
                val obj = journals.getJSONObject(i)
                val mappedRel = obj.optString("relationshipId").takeIf { it.isNotBlank() }?.let { idMap[it] }
                saveJournalEntry(
                    uid = uid,
                    relationshipId = mappedRel,
                    title = obj.getString("title"),
                    contentPlain = obj.getString("content"),
                    mood = JournalMood.fromRaw(obj.optString("moodTag")),
                    entryDateEpochDay = obj.getLong("entryDateEpochDay"),
                    photoFileName = null
                ).onSuccess { restoredCount++ }
            }

            val dates = root.optJSONArray("importantDates") ?: JSONArray()
            for (i in 0 until dates.length()) {
                val obj = dates.getJSONObject(i)
                val mappedRel = obj.optString("relationshipId").takeIf { it.isNotBlank() }?.let { idMap[it] }
                saveImportantDate(
                    uid = uid,
                    relationshipId = mappedRel,
                    title = obj.getString("title"),
                    dateType = ImportantDateType.fromRaw(obj.optString("dateType")),
                    month = obj.getInt("month"),
                    dayOfMonth = obj.getInt("dayOfMonth"),
                    year = if (obj.has("year") && !obj.isNull("year")) obj.getInt("year") else null,
                    recurringYearly = obj.optBoolean("recurringYearly", true),
                    reminderEnabled = obj.optBoolean("reminderEnabled", true),
                    notes = obj.optString("notes").takeIf { it.isNotBlank() }
                ).onSuccess { restoredCount++ }
            }

            Result.success(restoredCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteEntireAccountData(uid: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            requireUserId(uid)
            listOf(
                relationshipsCol(uid),
                memoriesCol(uid),
                timelineCol(uid),
                journalCol(uid),
                datesCol(uid)
            ).forEach { col ->
                val docs = col.get().await().documents
                docs.forEach { it.reference.delete().await() }
            }
            userDoc(uid).delete().await()
            photoStorage.deleteAllUserPhotos(uid)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
