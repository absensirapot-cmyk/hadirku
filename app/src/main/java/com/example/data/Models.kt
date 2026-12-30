package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AttendanceStatus(val label: String) {
    HADIR("Hadir"),
    TERLAMBAT("Terlambat"),
    IZIN("Izin"),
    SAKIT("Sakit"),
    ALPA("Alpa");

    companion object {
        fun fromRaw(raw: String?): AttendanceStatus =
            entries.firstOrNull { it.name == raw } ?: HADIR
    }
}

enum class CheckInMethod(val label: String) {
    QR("QR Code"),
    FACE("Wajah"),
    MAP("Peta GPS"),
    QR_MAP_FACE("QR + Peta + Wajah"),
    MANUAL("Manual");

    companion object {
        fun fromRaw(raw: String?): CheckInMethod =
            entries.firstOrNull { it.name == raw } ?: MANUAL
    }
}

enum class TeacherRole(val label: String) {
    ADMIN("Admin"),
    WALAS("Wali Kelas"),
    GURU("Guru");

    companion object {
        fun fromRaw(raw: String?): TeacherRole =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: GURU
    }
}

enum class OfficerTitle(val label: String) {
    ADMIN("Admin"),
    WALAS("Wali Kelas"),
    KETUA_KELAS("Ketua Kelas"),
    WAKIL_KETUA("Wakil Ketua"),
    SEKRETARIS("Sekretaris"),
    PENGURUS("Petugas Kelas"),
    SISWA("Siswa");

    val isAdmin: Boolean get() = this == ADMIN
    val isWalas: Boolean get() = this == WALAS
    val isStudent: Boolean get() = this == SISWA
    val isStudentOfficer: Boolean
        get() = this == KETUA_KELAS || this == WAKIL_KETUA || this == SEKRETARIS || this == PENGURUS
    val requiresClass: Boolean get() = this != ADMIN && this != SISWA

    companion object {
        fun fromRaw(raw: String?): OfficerTitle =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: PENGURUS
    }
}

enum class AppMode(val label: String) {
    ADMIN("Panel Admin"),
    WALAS("Panel Walas")
}

enum class ReportRange(val label: String) {
    TODAY("Hari Ini"),
    WEEK("7 Hari"),
    MONTH("Bulan Ini"),
    ALL("Semua"),
    CUSTOM("Rentang")
}

@Keep
@IgnoreExtraProperties
data class SchoolSettings(
    val userId: String = "",
    val schoolName: String = "HadirKu",
    val latitude: Double = -6.2088,
    val longitude: Double = 106.8456,
    val radiusMeters: Long = 150L,
    val lateAfterHour: Long = 7L,
    val lateAfterMinute: Long = 15L,
    val logoDataUrl: String = "",
    val foundationLogoDataUrl: String = "",
    val letterheadHeader: String = "",
    val letterheadAddress: String = "",
    val letterheadContact: String = "",
    val departments: String = "Asisten Keperawatan, Asisten Farmasi",
    val fontFamily: String = "SANS",
    val fontScalePercent: Long = 100L,
    val homeHeadline: String = "",
    val homeSubtitle: String = "",
    val homeBannerNote: String = "",
    val homeBannerUrl: String = "",
    val loginBannerUrl: String = "",
    val academicYear: String = "2026/2027",
    val defaultExamTitle: String = "PAS Ganjil",
    val defaultExamRoom: String = "",
    val examCardPublished: Boolean = false,
    val weekendDaysOff: String = "6,7",
    val holidaysText: String = "",
    val pklEnabled: Boolean = false,
    val pklTargetClasses: String = "",
    val pklStartDate: String = "",
    val pklEndDate: String = "",
    val pklAllowStudentSelfCheckIn: Boolean = false,
    val pklShiftsJson: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun radiusInt(): Int = radiusMeters.toInt().coerceIn(20, 5000)
    fun lateHourInt(): Int = lateAfterHour.toInt().coerceIn(0, 23)
    fun lateMinuteInt(): Int = lateAfterMinute.toInt().coerceIn(0, 59)
    fun fontScaleInt(): Int = fontScalePercent.toInt().coerceIn(85, 125)
    fun departmentList(): List<String> =
        departments.split(",", ";", "\n").map { it.trim() }.filter { it.isNotEmpty() }
}

@Keep
@IgnoreExtraProperties
data class Student(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nis: String = "",
    val nisn: String? = null,
    val name: String = "",
    val className: String = "",
    val qrCode: String = "",
    val faceEnrolled: Boolean = false,
    val linkedUid: String? = null,
    val linkedEmail: String? = null,
    val phone: String? = null,
    val parentPhone: String? = null,
    val address: String? = null,
    val bio: String? = null,
    val examRoom: String? = null,
    val examNumber: String? = null,
    val photoUrl: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Teacher(
    @DocumentId val id: String = "",
    val userId: String = "",
    val nip: String = "",
    val name: String = "",
    val role: String = TeacherRole.GURU.name,
    val homeroomClass: String? = null,
    val email: String? = null,
    val subject: String? = null,
    val phone: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedRole: TeacherRole get() = TeacherRole.fromRaw(role)
}

@Keep
@IgnoreExtraProperties
data class Subject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val code: String = "",
    val name: String = "",
    val className: String? = null,
    val teacherName: String? = null,
    val kkm: Long = 75L,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExamSchedule(
    @DocumentId val id: String = "",
    val userId: String = "",
    val examTitle: String = "",
    val subjectCode: String? = null,
    val subjectName: String = "",
    val className: String = "Semua Kelas",
    val dateKey: String = "",
    val startTime: String = "07:30",
    val endTime: String = "09:30",
    val room: String = "",
    val proctorName: String? = null,
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AttendanceRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentId: String = "",
    val studentName: String = "",
    val studentNis: String = "",
    val className: String = "",
    val dateKey: String = "",
    val timeText: String = "",
    val status: String = AttendanceStatus.HADIR.name,
    val method: String = CheckInMethod.MANUAL.name,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val distanceMeters: Long? = null,
    val locationVerified: Boolean = false,
    val faceVerified: Boolean = false,
    val qrVerified: Boolean = false,
    val notes: String? = null,
    val recordedByUid: String? = null,
    val recordedByName: String? = null,
    val recordedByRole: String? = null,
    val qrSessionId: String? = null,
    val qrSessionToken: String? = null,
    val pklShiftId: String? = null,
    val pklShiftName: String? = null,
    val attendanceType: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedStatus: AttendanceStatus get() = AttendanceStatus.fromRaw(status)
    val parsedMethod: CheckInMethod get() = CheckInMethod.fromRaw(method)
}

@Keep
data class PklShift(
    val id: String = "",
    val name: String = "",
    val startTime: String = "07:00",
    val lateAfterTime: String = "07:15",
    val endTime: String = "15:00",
    val activeDays: String = "1,2,3,4,5,6",
    val classes: String = "",
    val enabled: Boolean = true
)

@Keep
@IgnoreExtraProperties
data class Officer(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val email: String = "",
    val title: String = OfficerTitle.KETUA_KELAS.name,
    val assignedClass: String? = null,
    val studentId: String? = null,
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedTitle: OfficerTitle get() = OfficerTitle.fromRaw(title)
}

@Keep
@IgnoreExtraProperties
data class WorkspaceProfile(
    val userId: String = "",
    val activeOwnerId: String = "",
    val schoolCode: String = "",
    val officerId: String = "",
    val officerName: String = "",
    val title: String = OfficerTitle.ADMIN.name,
    val assignedClass: String? = null,
    val studentId: String? = null,
    val studentNis: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedTitle: OfficerTitle get() = OfficerTitle.fromRaw(title)
}

data class ActiveWorkspace(
    val ownerId: String,
    val isOwner: Boolean,
    val schoolCode: String,
    val officerName: String,
    val title: OfficerTitle,
    val assignedClass: String?,
    val studentId: String? = null,
    val studentNis: String? = null
) {
    val isStudentPortal: Boolean get() = !isOwner && title.isStudent && !studentId.isNullOrBlank()
    val canManageSchool: Boolean get() = isOwner || title.isAdmin
    val canViewReports: Boolean get() = isOwner || title.isAdmin || title.isWalas
    val isClassScopedOfficer: Boolean get() = !isOwner && !title.isAdmin && !title.isStudent
}

@Keep
@IgnoreExtraProperties
data class UserPresence(
    val uid: String = "",
    val ownerId: String = "",
    val displayName: String = "",
    val email: String = "",
    val title: String = OfficerTitle.ADMIN.name,
    val assignedClass: String? = null,
    val photoUrl: String? = null,
    val platform: String = "ANDROID",
    val online: Boolean = false,
    @ServerTimestamp val lastLoginAt: Timestamp? = null,
    @ServerTimestamp val lastSeenAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedTitle: OfficerTitle get() = OfficerTitle.fromRaw(title)
}

@Keep
@IgnoreExtraProperties
data class QrCheckInSession(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val sessionId: String = "",
    val token: String = "",
    val createdByUid: String = "",
    val createdByName: String = "",
    val createdByRole: String = "ADMIN",
    val targetClass: String = "ALL",
    val dateKey: String = "",
    val active: Boolean = true,
    val requireGps: Boolean = false,
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectiveId: String get() = sessionId.ifBlank { id }
    fun buildQrPayload(): String = "HADIRKU_CHECKIN:$ownerId:$effectiveId:$token"
    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean = expiresAtMs > 0L && nowMs > expiresAtMs
}

enum class MessagePriority(val label: String) {
    NORMAL("Normal"),
    PENTING("Penting");

    companion object {
        fun fromRaw(raw: String?): MessagePriority =
            entries.firstOrNull { it.name == raw?.trim()?.uppercase() } ?: NORMAL
    }
}

@Keep
@IgnoreExtraProperties
data class SchoolMessage(
    @DocumentId val id: String = "",
    val ownerId: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val senderRole: String = "ADMIN",
    val senderClass: String? = null,
    val recipientUid: String = "",
    val recipientName: String = "",
    val recipientTitle: String? = null,
    val recipientClass: String? = null,
    val replyToMessageId: String? = null,
    val replyToTitle: String? = null,
    val title: String = "",
    val body: String = "",
    val priority: String = MessagePriority.NORMAL.name,
    val allowReply: Boolean = true,
    val readByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val parsedPriority: MessagePriority get() = MessagePriority.fromRaw(priority)
    val isBroadcast: Boolean get() = recipientUid == BROADCAST_UID
    val isReply: Boolean get() = !replyToMessageId.isNullOrBlank()
    val canBeReplied: Boolean get() = allowReply
    fun isReadBy(uid: String): Boolean = uid.isNotBlank() && readByUids.contains(uid)

    companion object {
        const val BROADCAST_UID = "ALL"
    }
}

data class StudentSeedRow(
    val nipd: String,
    val nisn: String,
    val name: String,
    val className: String,
    val email: String? = null
)

data class StudentEmailSeedRow(
    val nipd: String,
    val email: String
)

data class OfficerSeedRow(
    val name: String,
    val email: String,
    val title: OfficerTitle,
    val assignedClass: String?
)

data class TeacherSeedRow(
    val nip: String,
    val name: String,
    val role: TeacherRole,
    val homeroomClass: String?,
    val email: String?
)

data class StudentReportRow(
    val student: Student,
    val hadir: Int,
    val terlambat: Int,
    val izin: Int,
    val sakit: Int,
    val alpa: Int
) {
    val total: Int get() = hadir + terlambat + izin + sakit + alpa
    val presentTotal: Int get() = hadir + terlambat
    val attendancePercent: Float
        get() = if (total == 0) 0f else (presentTotal.toFloat() / total.toFloat()) * 100f
}

data class ClassReportSummary(
    val className: String,
    val studentCount: Int,
    val hadir: Int,
    val terlambat: Int,
    val izin: Int,
    val sakit: Int,
    val alpa: Int
) {
    val totalRecords: Int get() = hadir + terlambat + izin + sakit + alpa
    val attendancePercent: Float
        get() = if (totalRecords == 0) 0f else ((hadir + terlambat).toFloat() / totalRecords.toFloat()) * 100f
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class DeviceLocationState(
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val distanceToSchoolMeters: Int? = null,
    val withinRadius: Boolean = false,
    val locating: Boolean = false,
    val errorMessage: String? = null
)

data class FaceTelemetry(
    val faceDetected: Boolean = false,
    val faceCount: Int = 0,
    val eyesOpen: Boolean = false,
    val smiling: Boolean = false,
    val headStraight: Boolean = false,
    val smileProbability: Float = 0f,
    val readyToVerify: Boolean = false
)
