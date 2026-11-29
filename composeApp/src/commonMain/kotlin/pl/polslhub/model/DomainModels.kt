package pl.polslhub.model

import kotlinx.serialization.Serializable

enum class PlanKind(val dbValue: String) {
    ME("me"),
    GROUP("group"),
    LECTURER("lecturer"),
    ROOM("room");

    companion object {
        fun fromDb(value: String): PlanKind =
            entries.firstOrNull { it.dbValue == value } ?: ME
    }
}

data class Plan(
    val id: String,
    val name: String,
    val kind: PlanKind,
    val source: String,
    val isActive: Boolean,
    val lastSyncedAtEpochMs: Long? = null,
)

@Serializable
data class Lesson(
    val id: String,
    val planId: String,
    val courseId: String? = null,
    val courseName: String,
    val classType: String? = null,
    val groupNo: Int? = null,
    val startEpochMs: Long,
    val endEpochMs: Long,
    val room: String? = null,
    val building: String? = null,
    val lecturers: String? = null,
    val unitId: String? = null,
    val fetchedAtEpochMs: Long,
)

enum class ChangeKind(val dbValue: String) {
    ADDED("added"),
    REMOVED("removed"),
    MOVED("moved"),
    ROOM("room");

    companion object {
        fun fromDb(value: String): ChangeKind =
            entries.firstOrNull { it.dbValue == value } ?: MOVED
    }
}

data class PlanChange(
    val id: Long,
    val planId: String,
    val kind: ChangeKind,
    val summary: String,
    val beforeJson: String? = null,
    val afterJson: String? = null,
    val detectedAtEpochMs: Long,
    val seen: Boolean,
)

data class UsosGrade(
    val id: String,
    val termId: String,
    val termName: String? = null,
    val courseId: String,
    val courseName: String,
    val examSessionNumber: Int? = null,
    val valueSymbol: String,
    val valueDescription: String? = null,
    val passes: Boolean? = null,
    val comment: String? = null,
    val dateModified: String? = null,
    val isNew: Boolean,
    val fetchedAtEpochMs: Long,
    val ects: Double? = null,
)

data class UsosTestNode(
    val id: String,
    val rootId: String,
    val termId: String,
    val termName: String? = null,
    val courseId: String? = null,
    val courseName: String,
    val parentId: String? = null,
    val nodeOrder: Int = 0,
    val name: String,
    val nodeType: String, // root | folder | task | grade
    val points: Double? = null,
    val maxPoints: Double? = null,
    val gradeSymbol: String? = null,
    val comment: String? = null,
    val lastChanged: String? = null,
    val fetchedAtEpochMs: Long,
)

@Serializable
data class StudentNote(
    val id: String,
    val title: String,
    val body: String,
    val lessonId: String? = null,
    val courseId: String? = null,
    val courseName: String? = null,
    val pinned: Boolean = false,
    val updatedAtEpochMs: Long,
    val deleted: Boolean = false,
    val syncedAtEpochMs: Long? = null,
)

data class MoodleInstance(
    val id: String,
    val slug: String,
    val displayName: String,
    val baseUrl: String,
    val userId: Long? = null,
    val fullName: String? = null,
    val username: String? = null,
    val lastSyncedAtEpochMs: Long? = null,
)

data class MoodleCourse(
    val id: String,
    val instanceId: String,
    val courseId: Long,
    val shortName: String,
    val fullName: String,
    val visible: Boolean,
    val fetchedAtEpochMs: Long,
)

enum class MoodleAssignmentSource(val dbValue: String) {
    CALENDAR("calendar"),
    ASSIGN("assign");

    companion object {
        fun fromDb(value: String): MoodleAssignmentSource =
            entries.firstOrNull { it.dbValue == value } ?: CALENDAR
    }
}

data class MoodleAssignment(
    val id: String,
    val instanceId: String,
    val courseId: Long,
    val courseName: String? = null,
    val assignmentId: Long? = null,
    val name: String,
    val description: String? = null,
    val dueEpochMs: Long,
    val cutoffEpochMs: Long? = null,
    val submitted: Boolean,
    val url: String? = null,
    val source: MoodleAssignmentSource,
    val fetchedAtEpochMs: Long,
)

data class MoodleGrade(
    val id: String,
    val instanceId: String,
    val courseId: Long,
    val courseName: String? = null,
    val itemName: String,
    val gradeFormatted: String? = null,
    val gradeRaw: Double? = null,
    val gradeMax: Double? = null,
    val percentage: String? = null,
    val feedback: String? = null,
    val fetchedAtEpochMs: Long,
)

data class MoodleModule(
    val id: String,
    val instanceId: String,
    val courseId: Long,
    val sectionId: Long,
    val sectionName: String,
    val sectionPosition: Int,
    val moduleId: Long,
    val moduleName: String,
    val modType: String,
    val description: String? = null,
    val url: String? = null,
    val fileName: String? = null,
    val fileUrl: String? = null,
    val fileSize: Long? = null,
    val mimeType: String? = null,
    val fetchedAtEpochMs: Long,
)

data class MailMessage(
    val id: String,
    val folder: String = "inbox",
    val subject: String,
    val senderName: String,
    val senderEmail: String,
    val preview: String,
    val bodyText: String? = null,
    val receivedEpochMs: Long,
    val isRead: Boolean = false,
    val hasAttachments: Boolean = false,
    val webLink: String? = null,
    val importance: String = "normal",
    val fetchedAtEpochMs: Long,
)

sealed interface SyncResult {
    data class Success(
        val syncedAtEpochMs: Long,
        val itemsUpdated: Int,
        val message: String? = null,
    ) : SyncResult

    data class Partial(
        val syncedAtEpochMs: Long,
        val itemsUpdated: Int,
        val warnings: List<String>,
    ) : SyncResult

    data class AuthRequired(
        val provider: String,
        val reason: String,
    ) : SyncResult

    data class Error(
        val message: String,
        val isNetworkOrServerError: Boolean = true,
    ) : SyncResult
}
