package com.example.util

import android.content.Context
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.CheckInMethod
import com.example.data.ExamSchedule
import com.example.data.Officer
import com.example.data.OfficerTitle
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.TeacherRole
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class SchoolBackupData(
    val format: String = BackupUtils.BACKUP_FORMAT,
    val exportedAt: String = "",
    val schoolName: String = "",
    val settings: SchoolSettings? = null,
    val students: List<Student> = emptyList(),
    val teachers: List<Teacher> = emptyList(),
    val subjects: List<Subject> = emptyList(),
    val examSchedules: List<ExamSchedule> = emptyList(),
    val officers: List<Officer> = emptyList(),
    val attendance: List<AttendanceRecord> = emptyList()
) {
    val totalItems: Int
        get() = students.size + teachers.size + subjects.size + examSchedules.size + officers.size + attendance.size
}

data class BackupRestoreSummary(
    val settingsUpdated: Boolean = false,
    val studentsCount: Int = 0,
    val teachersCount: Int = 0,
    val subjectsCount: Int = 0,
    val examsCount: Int = 0,
    val officersCount: Int = 0,
    val attendanceCount: Int = 0,
    val skippedCount: Int = 0
)

object BackupUtils {
    const val BACKUP_FORMAT = "hadirku-backup-v1"
    private const val PREFS_BACKUP = "hadirku_backup_prefs"
    private const val KEY_LAST_BACKUP_PREFIX = "last_backup_"

    fun buildFileName(schoolName: String): String {
        val slug = schoolName.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(28)
            .ifBlank { "sekolah" }
        val datePart = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        return "hadirku_backup_${slug}_${datePart}.json"
    }

    fun saveLastBackupTimestamp(context: Context, ownerId: String, nowMs: Long = System.currentTimeMillis()) {
        runCatching {
            context.getSharedPreferences(PREFS_BACKUP, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_LAST_BACKUP_PREFIX + ownerId, nowMs)
                .apply()
        }
    }

    fun loadLastBackupLabel(context: Context, ownerId: String): String? {
        val ts = runCatching {
            context.getSharedPreferences(PREFS_BACKUP, Context.MODE_PRIVATE)
                .getLong(KEY_LAST_BACKUP_PREFIX + ownerId, 0L)
        }.getOrDefault(0L)
        if (ts <= 0L) return null
        return SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.forLanguageTag("id-ID")).format(Date(ts))
    }

    fun buildBackupJson(
        settings: SchoolSettings,
        students: List<Student>,
        teachers: List<Teacher>,
        subjects: List<Subject>,
        examSchedules: List<ExamSchedule>,
        officers: List<Officer>,
        attendance: List<AttendanceRecord>
    ): String {
        val isoNow = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date())
        val root = JSONObject().apply {
            put("format", BACKUP_FORMAT)
            put("app", "HadirKu")
            put("exportedAt", isoNow)
            put("schoolName", settings.schoolName)
            put("settings", JSONObject().apply {
                put("schoolName", settings.schoolName)
                put("latitude", settings.latitude)
                put("longitude", settings.longitude)
                put("radiusMeters", settings.radiusMeters)
                put("lateAfterHour", settings.lateAfterHour)
                put("lateAfterMinute", settings.lateAfterMinute)
                put("logoDataUrl", settings.logoDataUrl)
                put("foundationLogoDataUrl", settings.foundationLogoDataUrl)
                put("letterheadHeader", settings.letterheadHeader)
                put("letterheadAddress", settings.letterheadAddress)
                put("letterheadContact", settings.letterheadContact)
                put("departments", settings.departments)
                put("fontFamily", settings.fontFamily)
                put("fontScalePercent", settings.fontScalePercent)
                put("homeHeadline", settings.homeHeadline)
                put("homeSubtitle", settings.homeSubtitle)
                put("homeBannerNote", settings.homeBannerNote)
                put("homeBannerUrl", settings.homeBannerUrl)
                put("loginBannerUrl", settings.loginBannerUrl)
                put("academicYear", settings.academicYear)
                put("defaultExamTitle", settings.defaultExamTitle)
                put("defaultExamRoom", settings.defaultExamRoom)
                put("examCardPublished", settings.examCardPublished)
                put("weekendDaysOff", settings.weekendDaysOff)
                put("holidaysText", settings.holidaysText)
                put("pklEnabled", settings.pklEnabled)
                put("pklTargetClasses", settings.pklTargetClasses)
                put("pklStartDate", settings.pklStartDate)
                put("pklEndDate", settings.pklEndDate)
                put("pklAllowStudentSelfCheckIn", settings.pklAllowStudentSelfCheckIn)
                put("pklShiftsJson", settings.pklShiftsJson)
            })
            put("students", JSONArray().apply {
                students.forEach { s ->
                    put(JSONObject().apply {
                        put("id", s.id)
                        put("nis", s.nis)
                        putOptNonNull("nisn", s.nisn)
                        put("name", s.name)
                        put("className", s.className)
                        put("qrCode", s.qrCode)
                        put("faceEnrolled", s.faceEnrolled)
                        putOptNonNull("linkedEmail", s.linkedEmail)
                        putOptNonNull("phone", s.phone)
                        putOptNonNull("parentPhone", s.parentPhone)
                        putOptNonNull("address", s.address)
                        putOptNonNull("bio", s.bio)
                        putOptNonNull("examRoom", s.examRoom)
                        putOptNonNull("examNumber", s.examNumber)
                        putOptNonNull("photoUrl", s.photoUrl)
                    })
                }
            })
            put("teachers", JSONArray().apply {
                teachers.forEach { t ->
                    put(JSONObject().apply {
                        put("id", t.id)
                        put("nip", t.nip)
                        put("name", t.name)
                        put("role", t.role)
                        putOptNonNull("homeroomClass", t.homeroomClass)
                        putOptNonNull("email", t.email)
                        putOptNonNull("subject", t.subject)
                        putOptNonNull("phone", t.phone)
                    })
                }
            })
            put("subjects", JSONArray().apply {
                subjects.forEach { m ->
                    put(JSONObject().apply {
                        put("id", m.id)
                        put("code", m.code)
                        put("name", m.name)
                        putOptNonNull("className", m.className)
                        putOptNonNull("teacherName", m.teacherName)
                        put("kkm", m.kkm)
                        putOptNonNull("notes", m.notes)
                    })
                }
            })
            put("examSchedules", JSONArray().apply {
                examSchedules.forEach { ex ->
                    put(JSONObject().apply {
                        put("id", ex.id)
                        put("examTitle", ex.examTitle)
                        putOptNonNull("subjectCode", ex.subjectCode)
                        put("subjectName", ex.subjectName)
                        put("className", ex.className)
                        put("dateKey", ex.dateKey)
                        put("startTime", ex.startTime)
                        put("endTime", ex.endTime)
                        put("room", ex.room)
                        putOptNonNull("proctorName", ex.proctorName)
                        putOptNonNull("notes", ex.notes)
                    })
                }
            })
            put("officers", JSONArray().apply {
                officers.forEach { o ->
                    put(JSONObject().apply {
                        put("id", o.id)
                        put("name", o.name)
                        put("email", o.email)
                        put("title", o.title)
                        putOptNonNull("assignedClass", o.assignedClass)
                        putOptNonNull("studentId", o.studentId)
                        put("active", o.active)
                    })
                }
            })
            put("attendance", JSONArray().apply {
                attendance.forEach { a ->
                    put(JSONObject().apply {
                        put("id", a.id)
                        put("studentId", a.studentId)
                        put("studentName", a.studentName)
                        put("studentNis", a.studentNis)
                        put("className", a.className)
                        put("dateKey", a.dateKey)
                        put("timeText", a.timeText)
                        put("status", a.status)
                        put("method", a.method)
                        if (a.latitude != null) put("latitude", a.latitude)
                        if (a.longitude != null) put("longitude", a.longitude)
                        if (a.distanceMeters != null) put("distanceMeters", a.distanceMeters)
                        put("locationVerified", a.locationVerified)
                        put("faceVerified", a.faceVerified)
                        put("qrVerified", a.qrVerified)
                        putOptNonNull("notes", a.notes)
                        putOptNonNull("recordedByUid", a.recordedByUid)
                        putOptNonNull("recordedByName", a.recordedByName)
                        putOptNonNull("recordedByRole", a.recordedByRole)
                    })
                }
            })
        }
        return root.toString(2)
    }

    fun parseBackupJson(rawJson: String): Result<SchoolBackupData> {
        return try {
            val trimmed = rawJson.trim().removePrefix("\uFEFF")
            require(trimmed.startsWith("{")) { "File backup bukan format JSON HadirKu yang valid." }
            val root = JSONObject(trimmed)
            val format = root.optString("format", "").trim()
            val hasAnySection = root.has("settings") ||
                root.has("students") ||
                root.has("teachers") ||
                root.has("subjects") ||
                root.has("examSchedules") ||
                root.has("officers") ||
                root.has("attendance")
            require(format == BACKUP_FORMAT || hasAnySection) {
                "Format file backup tidak dikenali. Pastikan memilih file backup JSON HadirKu."
            }

            val settingsObj = root.optJSONObject("settings")
            val parsedSettings = settingsObj?.let { o ->
                val rawFont = o.optString("fontFamily", "SANS").uppercase(Locale.ROOT)
                val font = if (rawFont in listOf("SANS", "SERIF", "MONO", "ROUNDED")) rawFont else "SANS"
                SchoolSettings(
                    schoolName = o.optString("schoolName", "Sekolah").trim().take(100).ifBlank { "Sekolah" },
                    latitude = o.optDouble("latitude", -6.2088).takeIf { it.isFinite() && it in -90.0..90.0 } ?: -6.2088,
                    longitude = o.optDouble("longitude", 106.8456).takeIf { it.isFinite() && it in -180.0..180.0 } ?: 106.8456,
                    radiusMeters = o.optLong("radiusMeters", 150L).coerceIn(20L, 5000L),
                    lateAfterHour = o.optLong("lateAfterHour", 7L).coerceIn(0L, 23L),
                    lateAfterMinute = o.optLong("lateAfterMinute", 15L).coerceIn(0L, 59L),
                    logoDataUrl = QrAndGeoUtils.safeLogoUrl(o.optString("logoDataUrl", "")),
                    foundationLogoDataUrl = QrAndGeoUtils.safeLogoUrl(o.optString("foundationLogoDataUrl", "")),
                    letterheadHeader = o.optString("letterheadHeader", "").take(120),
                    letterheadAddress = o.optString("letterheadAddress", "").take(200),
                    letterheadContact = o.optString("letterheadContact", "").take(150),
                    departments = o.optString("departments", "").take(200),
                    fontFamily = font,
                    fontScalePercent = o.optLong("fontScalePercent", 100L).coerceIn(85L, 125L),
                    homeHeadline = o.optString("homeHeadline", "").take(100),
                    homeSubtitle = o.optString("homeSubtitle", "").take(200),
                    homeBannerNote = o.optString("homeBannerNote", "").take(220),
                    homeBannerUrl = QrAndGeoUtils.safeLogoUrl(o.optString("homeBannerUrl", "")),
                    loginBannerUrl = QrAndGeoUtils.safeLogoUrl(o.optString("loginBannerUrl", "")),
                    academicYear = o.optString("academicYear", "2026/2027").take(30),
                    defaultExamTitle = o.optString("defaultExamTitle", "PAS Ganjil").take(80),
                    defaultExamRoom = o.optString("defaultExamRoom", "").take(40),
                    examCardPublished = o.optBoolean("examCardPublished", false),
                    weekendDaysOff = o.optString("weekendDaysOff", "6,7").take(30),
                    holidaysText = o.optString("holidaysText", "").take(16000),
                    pklEnabled = o.optBoolean("pklEnabled", false),
                    pklTargetClasses = o.optString("pklTargetClasses", "").take(500),
                    pklStartDate = o.optString("pklStartDate", "").take(10),
                    pklEndDate = o.optString("pklEndDate", "").take(10),
                    pklAllowStudentSelfCheckIn = o.optBoolean("pklAllowStudentSelfCheckIn", false),
                    pklShiftsJson = o.optString("pklShiftsJson", "").take(16000)
                )
            }

            val students = parseArray(root.optJSONArray("students")) { o ->
                val nis = o.optString("nis", "").trim().take(30)
                val name = o.optString("name", "").trim().take(80)
                val className = o.optString("className", "").trim().take(40)
                if (nis.isEmpty() || name.length < 2 || className.isEmpty()) return@parseArray null
                val rawQr = o.optString("qrCode", "").trim().take(80)
                val qr = QrAndGeoUtils.effectiveQrCode(rawQr, nis).take(80).let {
                    if (it.length >= 3) it else "${it}000".take(3.coerceAtLeast(it.length))
                }
                Student(
                    id = o.optString("id", "").trim(),
                    nis = nis,
                    nisn = o.optNullable("nisn", 30),
                    name = name,
                    className = className,
                    qrCode = qr,
                    faceEnrolled = o.optBoolean("faceEnrolled", false),
                    linkedEmail = o.optNullable("linkedEmail", 100)?.lowercase(Locale.ROOT)?.takeIf { it.contains("@") && it.length >= 5 },
                    phone = o.optNullable("phone", 30),
                    parentPhone = o.optNullable("parentPhone", 30),
                    address = o.optNullable("address", 200),
                    bio = o.optNullable("bio", 200),
                    examRoom = o.optNullable("examRoom", 40),
                    examNumber = o.optNullable("examNumber", 40),
                    photoUrl = o.optNullable("photoUrl", 150000)?.let { QrAndGeoUtils.safeLogoUrl(it).ifBlank { null } }
                )
            }

            val teachers = parseArray(root.optJSONArray("teachers")) { o ->
                val nip = o.optString("nip", "").trim().take(40)
                val name = o.optString("name", "").trim().take(80)
                if (nip.isEmpty() || name.length < 2) return@parseArray null
                Teacher(
                    id = o.optString("id", "").trim(),
                    nip = nip,
                    name = name,
                    role = TeacherRole.fromRaw(o.optString("role", "GURU")).name,
                    homeroomClass = o.optNullable("homeroomClass", 240)?.let { QrAndGeoUtils.normalizeClassList(it).ifBlank { null } },
                    email = o.optNullable("email", 100)?.lowercase(Locale.ROOT),
                    subject = o.optNullable("subject", 80),
                    phone = o.optNullable("phone", 30)
                )
            }

            val subjects = parseArray(root.optJSONArray("subjects")) { o ->
                val code = o.optString("code", "").trim().take(20)
                val name = o.optString("name", "").trim().take(80)
                if (code.isEmpty() || name.length < 2) return@parseArray null
                Subject(
                    id = o.optString("id", "").trim(),
                    code = code,
                    name = name,
                    className = o.optNullable("className", 40),
                    teacherName = o.optNullable("teacherName", 80),
                    kkm = o.optLong("kkm", 75L).coerceIn(0L, 100L),
                    notes = o.optNullable("notes", 200)
                )
            }

            val dateRegex = Regex("^\\d{4}-\\d{2}-\\d{2}$")
            val timeRegex = Regex("^\\d{2}:\\d{2}$")
            val examSchedules = parseArray(root.optJSONArray("examSchedules")) { o ->
                val examTitle = o.optString("examTitle", "").trim().take(80)
                val subjectName = o.optString("subjectName", "").trim().take(80)
                val className = o.optString("className", "").trim().take(40)
                val dateKey = o.optString("dateKey", "").trim()
                val startTime = o.optString("startTime", "").trim()
                val endTime = o.optString("endTime", "").trim()
                val room = o.optString("room", "").trim().take(40)
                if (examTitle.length < 2 || subjectName.length < 2 || className.isEmpty() ||
                    !dateRegex.matches(dateKey) || !timeRegex.matches(startTime) ||
                    !timeRegex.matches(endTime) || room.isEmpty()
                ) return@parseArray null
                ExamSchedule(
                    id = o.optString("id", "").trim(),
                    examTitle = examTitle,
                    subjectCode = o.optNullable("subjectCode", 20),
                    subjectName = subjectName,
                    className = className,
                    dateKey = dateKey,
                    startTime = startTime,
                    endTime = endTime,
                    room = room,
                    proctorName = o.optNullable("proctorName", 80),
                    notes = o.optNullable("notes", 200)
                )
            }

            val officers = parseArray(root.optJSONArray("officers")) { o ->
                val name = o.optString("name", "").trim().take(80)
                val email = o.optString("email", "").trim().lowercase(Locale.ROOT).take(100)
                val parsedTitle = OfficerTitle.fromRaw(o.optString("title", "PENGURUS"))
                val safeTitle = if (parsedTitle == OfficerTitle.SISWA) OfficerTitle.PENGURUS else parsedTitle
                if (name.length < 2 || !email.contains("@") || email.length < 5) return@parseArray null
                Officer(
                    id = o.optString("id", "").trim(),
                    name = name,
                    email = email,
                    title = safeTitle.name,
                    assignedClass = o.optNullable("assignedClass", 240)?.let { QrAndGeoUtils.normalizeClassList(it).ifBlank { null } },
                    studentId = o.optNullable("studentId", 100)?.takeIf { it.matches(Regex("^[a-zA-Z0-9_\\-]+$")) },
                    active = o.optBoolean("active", true)
                )
            }

            val attendance = parseArray(root.optJSONArray("attendance")) { o ->
                val studentId = o.optString("studentId", "").trim()
                val studentName = o.optString("studentName", "").trim().take(80)
                val studentNis = o.optString("studentNis", "").trim().take(30)
                val className = o.optString("className", "").trim().take(40)
                val dateKey = o.optString("dateKey", "").trim()
                val timeText = o.optString("timeText", "").trim()
                if (studentId.isEmpty() || !studentId.matches(Regex("^[a-zA-Z0-9_\\-]+$")) ||
                    studentName.isEmpty() || studentNis.isEmpty() || className.isEmpty() ||
                    !dateRegex.matches(dateKey) || !timeRegex.matches(timeText)
                ) return@parseArray null
                AttendanceRecord(
                    id = o.optString("id", "").trim(),
                    studentId = studentId,
                    studentName = studentName,
                    studentNis = studentNis,
                    className = className,
                    dateKey = dateKey,
                    timeText = timeText,
                    status = AttendanceStatus.fromRaw(o.optString("status", "HADIR")).name,
                    method = CheckInMethod.fromRaw(o.optString("method", "MANUAL")).name,
                    latitude = if (o.has("latitude") && !o.isNull("latitude")) o.optDouble("latitude").takeIf { it.isFinite() && it in -90.0..90.0 } else null,
                    longitude = if (o.has("longitude") && !o.isNull("longitude")) o.optDouble("longitude").takeIf { it.isFinite() && it in -180.0..180.0 } else null,
                    distanceMeters = if (o.has("distanceMeters") && !o.isNull("distanceMeters")) o.optLong("distanceMeters").coerceIn(0L, 20000000L) else null,
                    locationVerified = o.optBoolean("locationVerified", false),
                    faceVerified = o.optBoolean("faceVerified", false),
                    qrVerified = o.optBoolean("qrVerified", false),
                    notes = o.optNullable("notes", 200),
                    recordedByUid = o.optNullable("recordedByUid", 128),
                    recordedByName = o.optNullable("recordedByName", 80),
                    recordedByRole = o.optNullable("recordedByRole", 40)
                )
            }

            Result.success(
                SchoolBackupData(
                    format = format.ifBlank { BACKUP_FORMAT },
                    exportedAt = root.optString("exportedAt", ""),
                    schoolName = root.optString("schoolName", parsedSettings?.schoolName ?: "Sekolah"),
                    settings = parsedSettings,
                    students = students,
                    teachers = teachers,
                    subjects = subjects,
                    examSchedules = examSchedules,
                    officers = officers,
                    attendance = attendance
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun JSONObject.putOptNonNull(key: String, value: String?) {
        if (!value.isNullOrBlank()) put(key, value)
    }

    private fun JSONObject.optNullable(key: String, maxLen: Int): String? {
        if (!has(key) || isNull(key)) return null
        val s = optString(key, "").trim().take(maxLen)
        return s.ifBlank { null }
    }

    private fun <T> parseArray(arr: JSONArray?, mapper: (JSONObject) -> T?): List<T> {
        if (arr == null) return emptyList()
        val out = ArrayList<T>(arr.length())
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            mapper(obj)?.let(out::add)
        }
        return out
    }
}
