package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ThemePreference(val label: String) {
    SYSTEM("System Default"),
    LIGHT("Warm Cream"),
    DARK("Espresso Dark");

    companion object {
        fun fromRaw(raw: String?): ThemePreference =
            entries.firstOrNull { it.name == raw } ?: SYSTEM
    }
}

enum class RelationshipStatus(val label: String) {
    CURRENT("Current"),
    PAST("Past"),
    ON_HOLD("On Hold"),
    ARCHIVED("Archived");

    companion object {
        fun fromRaw(raw: String?): RelationshipStatus =
            entries.firstOrNull { it.name == raw } ?: CURRENT
    }
}

enum class RelationshipCategory(val label: String) {
    PARTNER("Partner"),
    SPOUSE("Spouse"),
    FIRST_LOVE("First Love"),
    LONG_TERM("Long-Term"),
    SHORT_TERM("Short-Term"),
    CRUSH("Admiration"),
    OTHER("Other");

    companion object {
        fun fromRaw(raw: String?): RelationshipCategory =
            entries.firstOrNull { it.name == raw } ?: PARTNER
    }
}

enum class TimelineEventType(val label: String) {
    FIRST_MEETING("First Meeting"),
    FIRST_CONVERSATION("First Conversation"),
    FIRST_DATE("First Date"),
    ANNIVERSARY("Anniversary"),
    BIRTHDAY("Birthday"),
    TRIP("Trip & Adventure"),
    SPECIAL_OCCASION("Special Occasion"),
    IMPORTANT_CONVERSATION("Important Conversation"),
    MILESTONE("Milestone"),
    ENDING("Relationship Ending"),
    OTHER("Memory");

    companion object {
        fun fromRaw(raw: String?): TimelineEventType =
            entries.firstOrNull { it.name == raw } ?: MILESTONE
    }
}

enum class JournalMood(val label: String) {
    GRATEFUL("Grateful"),
    REFLECTIVE("Reflective"),
    NOSTALGIC("Nostalgic"),
    JOYFUL("Joyful"),
    LESSON("Lesson Learned"),
    HEALING("Healing"),
    PEACEFUL("Peaceful");

    companion object {
        fun fromRaw(raw: String?): JournalMood =
            entries.firstOrNull { it.name == raw } ?: REFLECTIVE
    }
}

enum class ImportantDateType(val label: String) {
    BIRTHDAY("Birthday"),
    ANNIVERSARY("Anniversary"),
    MILESTONE("Milestone"),
    SPECIAL_OCCASION("Special Occasion"),
    CUSTOM("Custom Reminder");

    companion object {
        fun fromRaw(raw: String?): ImportantDateType =
            entries.firstOrNull { it.name == raw } ?: CUSTOM
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val themePreference: String = ThemePreference.SYSTEM.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Relationship(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val nickname: String? = null,
    val category: String = RelationshipCategory.PARTNER.name,
    val status: String = RelationshipStatus.CURRENT.name,
    val startDateEpochDay: Long = 0L,
    val endDateEpochDay: Long? = null,
    val locationStarted: String? = null,
    val description: String? = null,
    val privateNotesEnc: String? = null,
    val profilePhotoFile: String? = null,
    val coverPhotoFile: String? = null,
    val favoriteFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val statusEnum: RelationshipStatus get() = RelationshipStatus.fromRaw(status)
    val categoryEnum: RelationshipCategory get() = RelationshipCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class MemoryPhoto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val relationshipId: String = "",
    val albumName: String = "Moments",
    val caption: String? = null,
    val localFileName: String = "",
    val photoDateEpochDay: Long = 0L,
    val favoriteFlag: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TimelineEvent(
    @DocumentId val id: String = "",
    val userId: String = "",
    val relationshipId: String = "",
    val title: String = "",
    val eventType: String = TimelineEventType.MILESTONE.name,
    val eventDateEpochDay: Long = 0L,
    val description: String? = null,
    val privateNotesEnc: String? = null,
    val photoFileName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val eventTypeEnum: TimelineEventType get() = TimelineEventType.fromRaw(eventType)
}

@Keep
@IgnoreExtraProperties
data class JournalEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val relationshipId: String? = null,
    val title: String = "",
    val contentEnc: String = "",
    val moodTag: String = JournalMood.REFLECTIVE.name,
    val entryDateEpochDay: Long = 0L,
    val photoFileName: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val moodEnum: JournalMood get() = JournalMood.fromRaw(moodTag)
}

@Keep
@IgnoreExtraProperties
data class ImportantDate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val relationshipId: String? = null,
    val title: String = "",
    val dateType: String = ImportantDateType.ANNIVERSARY.name,
    val month: Long = 1L,
    val dayOfMonth: Long = 1L,
    val year: Long? = null,
    val recurringYearly: Boolean = true,
    val reminderEnabled: Boolean = true,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val dateTypeEnum: ImportantDateType get() = ImportantDateType.fromRaw(dateType)
}
