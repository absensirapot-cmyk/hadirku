package com.example.data

import android.content.Context
import com.example.R
import com.example.util.QrAndGeoUtils
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AttendanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
        }
        return uid
    }

    private fun sanitizeDocId(prefix: String, raw: String): String {
        val cleaned = raw.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_")
            .trim('_')
            .take(100)
        return if (cleaned.isNotEmpty()) "${prefix}_$cleaned" else "${prefix}_${System.currentTimeMillis()}"
    }

    private fun profileDoc(uid: String) =
        db.collection("users").document(uid).collection("profile").document("workspace")

    private fun settingsDoc(uid: String) =
        db.collection("users").document(uid).collection("settings").document("school")

    private fun studentsCollection(uid: String) =
        db.collection("users").document(uid).collection("students")

    private fun teachersCollection(uid: String) =
        db.collection("users").document(uid).collection("teachers")

    private fun officersCollection(uid: String) =
        db.collection("users").document(uid).collection("officers")

    private fun membersCollection(uid: String) =
        db.collection("users").document(uid).collection("members")

    private fun studentRegistryCollection(uid: String) =
        db.collection("users").document(uid).collection("studentRegistry")

    private fun studentMembersCollection(uid: String) =
        db.collection("users").document(uid).collection("studentMembers")

    private fun attendanceCollection(uid: String) =
        db.collection("users").document(uid).collection("attendance")

    private fun subjectsCollection(uid: String) =
        db.collection("users").document(uid).collection("subjects")

    private fun examSchedulesCollection(uid: String) =
        db.collection("users").document(uid).collection("examSchedules")

    private fun studentRegistryKey(nipd: String, nisn: String): String {
        val cleanNis = nipd.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").trim('_')
        val cleanNisn = nisn.trim().replace(Regex("[^a-zA-Z0-9_\\-]"), "_").trim('_')
        return "reg_${cleanNis}__${cleanNisn}".take(120)
    }

    private fun schoolCodeDoc(code: String) =
        db.collection("schoolCodes").document(code.trim().uppercase())

    private fun emailInviteDoc(email: String) =
        db.collection("emailInvites").document(QrAndGeoUtils.emailInviteId(email))

    private fun normalizedSchoolCode(raw: String): String {
        val clean = raw.trim().uppercase()
        return if (clean.length in 4..16 && clean.matches(Regex("^[A-Z0-9]+$"))) clean else "AUTO"
    }

    private suspend fun upsertEmailInvite(
        ownerId: String,
        schoolCode: String,
        schoolName: String,
        email: String,
        role: String,
        title: OfficerTitle,
        displayName: String,
        officerId: String? = null,
        studentId: String? = null,
        studentNis: String? = null,
        assignedClass: String? = null,
        active: Boolean = true
    ) {
        val cleanEmail = email.trim().lowercase().take(100)
        if (!cleanEmail.contains("@") || cleanEmail.length < 5) return
        val docRef = emailInviteDoc(cleanEmail)
        val safeCode = normalizedSchoolCode(schoolCode)
        val safeSchoolName = schoolName.trim().take(100).ifBlank { "Sekolah HadirKu" }
        val safeName = displayName.trim().take(80).ifBlank { "Pengguna" }
        val existing = runCatching { docRef.get().await() }.getOrNull()
        @Suppress("UNCHECKED_CAST")
        val payload = mutableMapOf<String, Any?>(
            "ownerId" to ownerId,
            "schoolCode" to safeCode,
            "schoolName" to safeSchoolName,
            "email" to cleanEmail,
            "role" to role,
            "title" to title.name,
            "displayName" to safeName,
            "officerId" to officerId?.takeIf { it.isNotBlank() },
            "studentId" to studentId?.takeIf { it.isNotBlank() },
            "studentNis" to studentNis?.trim()?.take(30)?.ifBlank { null },
            "assignedClass" to QrAndGeoUtils.normalizeClassList(assignedClass).ifBlank { null },
            "active" to active,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null } as Map<String, Any>
        if (existing?.exists() == true) {
            val existingOwner = existing.getString("ownerId").orEmpty()
            if (existingOwner.isNotBlank() && existingOwner != ownerId) {
                throw IllegalStateException("Email $cleanEmail sudah terdaftar di sekolah lain.")
            }
            docRef.update(payload - "createdAt" - "ownerId").await()
        } else {
            docRef.set(payload).await()
        }
    }

    private suspend fun deleteEmailInvite(email: String?) {
        val clean = email?.trim()?.lowercase().orEmpty()
        if (!clean.contains("@") || clean.length < 5) return
        runCatching { emailInviteDoc(clean).delete().await() }
    }

    private fun generateRandomSchoolCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val random = java.security.SecureRandom()
        return buildString {
            repeat(6) { append(chars[random.nextInt(chars.length)]) }
        }
    }

    fun observeWorkspaceProfile(userId: String): Flow<WorkspaceProfile?> = flow {
        require(userId.isNotBlank()) { "UID tidak boleh kosong" }
        val docRef = profileDoc(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            WorkspaceProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    throw error
                }
        )
    }

    fun observeOfficers(ownerId: String): Flow<List<Officer>> = flow {
        require(ownerId.isNotBlank()) { "Owner ID tidak boleh kosong" }
        val col = officersCollection(ownerId)
        emitAll(
            col.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Officer::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ !it.active }, { it.assignedClass ?: "" }, { it.name.lowercase() }))
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
        )
    }

    fun observeSingleStudent(ownerId: String, studentId: String): Flow<Student?> = flow {
        require(ownerId.isNotBlank() && studentId.isNotBlank()) { "ID tidak boleh kosong" }
        val docRef = studentsCollection(ownerId).document(studentId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            Student::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    throw error
                }
        )
    }

    fun observeStudentAttendance(ownerId: String, studentId: String): Flow<List<AttendanceRecord>> = flow {
        require(ownerId.isNotBlank() && studentId.isNotBlank()) { "ID tidak boleh kosong" }
        val query = attendanceCollection(ownerId).whereEqualTo("studentId", studentId)
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    throw error
                }
        )
    }

    fun observeSchoolSettings(userId: String): Flow<SchoolSettings> = flow {
        require(userId.isNotBlank()) { "UID tidak boleh kosong" }
        val docRef = settingsDoc(userId)
        emitAll(
            docRef.snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            SchoolSettings::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        ) ?: SchoolSettings(userId = userId)
                    } else {
                        SchoolSettings(userId = userId)
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, docRef.path)
                    }
                    throw error
                }
        )
    }

    fun observeStudents(userId: String): Flow<List<Student>> = flow {
        require(userId.isNotBlank()) { "UID tidak boleh kosong" }
        val col = studentsCollection(userId)
        emitAll(
            col.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Student::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.className }, { it.name.lowercase() }))
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    fun observeTeachers(userId: String): Flow<List<Teacher>> = flow {
        require(userId.isNotBlank()) { "UID tidak boleh kosong" }
        val col = teachersCollection(userId)
        emitAll(
            col.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Teacher::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy { it.name.lowercase() }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    fun observeSubjects(userId: String): Flow<List<Subject>> = flow {
        require(userId.isNotBlank()) { "UID tidak boleh kosong" }
        val col = subjectsCollection(userId)
        emitAll(
            col.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Subject::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.code.lowercase() }, { it.name.lowercase() }))
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    fun observeExamSchedules(userId: String): Flow<List<ExamSchedule>> = flow {
        require(userId.isNotBlank()) { "UID tidak boleh kosong" }
        val col = examSchedulesCollection(userId)
        emitAll(
            col.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ExamSchedule::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy({ it.dateKey }, { it.startTime }, { it.subjectName.lowercase() }))
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    fun observeAttendance(userId: String): Flow<List<AttendanceRecord>> = flow {
        require(userId.isNotBlank()) { "UID tidak boleh kosong" }
        val col = attendanceCollection(userId)
        emitAll(
            col.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AttendanceRecord::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, col.path)
                    }
                    throw error
                }
        )
    }

    private fun isValidLogoField(raw: String): Boolean =
        raw.isEmpty() ||
            (raw.length <= 150000 &&
                (raw.startsWith("data:image/png;base64,") ||
                    raw.startsWith("data:image/jpeg;base64,") ||
                    raw.startsWith("data:image/webp;base64,") ||
                    raw.startsWith("https://")))

    suspend fun saveSchoolSettings(
        settings: SchoolSettings,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        var docPath = "users/$ownerId/settings/school"
        return try {
            requireUserId()
            val uid = ownerId
            val cleanName = settings.schoolName.trim().take(100)
            require(cleanName.isNotEmpty()) { "Nama sekolah tidak boleh kosong." }
            require(settings.latitude in -90.0..90.0) { "Latitude tidak valid." }
            require(settings.longitude in -180.0..180.0) { "Longitude tidak valid." }
            val safeRadius = settings.radiusInt().toLong()
            val safeHour = settings.lateHourInt().toLong()
            val safeMinute = settings.lateMinuteInt().toLong()
            val cleanLogo = settings.logoDataUrl.trim()
            val cleanFoundationLogo = settings.foundationLogoDataUrl.trim()
            val cleanHomeBanner = settings.homeBannerUrl.trim()
            val cleanLoginBanner = settings.loginBannerUrl.trim()
            require(
                isValidLogoField(cleanLogo) &&
                    isValidLogoField(cleanFoundationLogo) &&
                    isValidLogoField(cleanHomeBanner) &&
                    isValidLogoField(cleanLoginBanner)
            ) {
                "Logo/foto banner harus berupa gambar (< 110 KB) atau URL https:// yang valid."
            }
            val safeFont = settings.fontFamily.trim().uppercase().let {
                if (it in listOf("SANS", "SERIF", "MONO", "ROUNDED")) it else "SANS"
            }
            val payload = mutableMapOf<String, Any>(
                "schoolName" to cleanName,
                "latitude" to settings.latitude,
                "longitude" to settings.longitude,
                "radiusMeters" to safeRadius,
                "lateAfterHour" to safeHour,
                "lateAfterMinute" to safeMinute,
                "logoDataUrl" to cleanLogo,
                "foundationLogoDataUrl" to cleanFoundationLogo,
                "letterheadHeader" to settings.letterheadHeader.trim().take(120),
                "letterheadAddress" to settings.letterheadAddress.trim().take(200),
                "letterheadContact" to settings.letterheadContact.trim().take(150),
                "departments" to settings.departments.trim().take(200),
                "fontFamily" to safeFont,
                "fontScalePercent" to settings.fontScaleInt().toLong(),
                "homeHeadline" to settings.homeHeadline.trim().take(100),
                "homeSubtitle" to settings.homeSubtitle.trim().take(200),
                "homeBannerNote" to settings.homeBannerNote.trim().take(220),
                "homeBannerUrl" to cleanHomeBanner,
                "loginBannerUrl" to cleanLoginBanner,
                "academicYear" to settings.academicYear.trim().take(30),
                "defaultExamTitle" to settings.defaultExamTitle.trim().take(80),
                "defaultExamRoom" to settings.defaultExamRoom.trim().take(40),
                "examCardPublished" to settings.examCardPublished,
                "weekendDaysOff" to settings.weekendDaysOff.trim().take(30).ifBlank { "NONE" },
                "holidaysText" to settings.holidaysText.trim().take(16000),
                "pklEnabled" to settings.pklEnabled,
                "pklTargetClasses" to QrAndGeoUtils.normalizeClassList(settings.pklTargetClasses).take(500),
                "pklStartDate" to settings.pklStartDate.trim().take(10),
                "pklEndDate" to settings.pklEndDate.trim().take(10),
                "pklAllowStudentSelfCheckIn" to settings.pklAllowStudentSelfCheckIn,
                "pklShiftsJson" to settings.pklShiftsJson.trim().take(16000),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            val docRef = settingsDoc(uid)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(payload).await()
            } else {
                payload["userId"] = uid
                payload["createdAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSchoolSettings(
        schoolName: String,
        latitude: Double,
        longitude: Double,
        radiusMeters: Int,
        lateAfterHour: Int,
        lateAfterMinute: Int,
        logoDataUrl: String = "",
        letterheadHeader: String = "",
        letterheadAddress: String = "",
        letterheadContact: String = "",
        ownerId: String = requireUserId()
    ): Result<Unit> = saveSchoolSettings(
        settings = SchoolSettings(
            userId = ownerId,
            schoolName = schoolName,
            latitude = latitude,
            longitude = longitude,
            radiusMeters = radiusMeters.toLong(),
            lateAfterHour = lateAfterHour.toLong(),
            lateAfterMinute = lateAfterMinute.toLong(),
            logoDataUrl = logoDataUrl,
            letterheadHeader = letterheadHeader,
            letterheadAddress = letterheadAddress,
            letterheadContact = letterheadContact
        ),
        ownerId = ownerId
    )

    suspend fun addStudent(
        nis: String,
        nisn: String?,
        name: String,
        className: String,
        qrCode: String,
        faceEnrolled: Boolean = false,
        examRoom: String? = null,
        examNumber: String? = null,
        linkedEmail: String? = null,
        photoUrl: String? = null,
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu",
        ownerId: String = requireUserId()
    ): Result<String> {
        var docPath = "users/$ownerId/students"
        return try {
            requireUserId()
            val uid = ownerId
            val cleanNis = nis.trim().take(30)
            val cleanNisn = nisn?.trim()?.take(30)?.ifBlank { null }
            val cleanName = name.trim().take(80)
            val cleanClass = className.trim().take(40)
            val cleanQr = qrCode.trim().take(80).ifBlank { cleanNis }
            val cleanExamRoom = examRoom?.trim()?.take(40)?.ifBlank { null }
            val cleanExamNumber = examNumber?.trim()?.take(40)?.ifBlank { null }
            val cleanEmail = linkedEmail?.trim()?.lowercase()?.take(100)
                ?.takeIf { it.contains("@") && it.length >= 5 }
            val cleanPhoto = photoUrl?.trim().orEmpty()

            require(cleanNis.isNotEmpty()) { "NIPD / NIS wajib diisi." }
            require(cleanName.length >= 2) { "Nama siswa minimal 2 karakter." }
            require(cleanClass.isNotEmpty()) { "Kelas wajib diisi." }
            require(cleanQr.length >= 3) { "Kode QR minimal 3 karakter." }
            require(isValidLogoField(cleanPhoto)) {
                "Foto profil siswa harus berupa gambar PNG/JPG/WebP (< 110 KB) atau URL https:// yang valid."
            }
            val myEmailLower = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
            require(cleanEmail == null || cleanEmail != myEmailLower) {
                "Jangan gunakan email Admin sendiri untuk akun siswa."
            }

            val docRef = studentsCollection(uid).document()
            docPath = docRef.path
            @Suppress("UNCHECKED_CAST")
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "nis" to cleanNis,
                "nisn" to cleanNisn,
                "name" to cleanName,
                "className" to cleanClass,
                "qrCode" to cleanQr,
                "faceEnrolled" to faceEnrolled,
                "examRoom" to cleanExamRoom,
                "examNumber" to cleanExamNumber,
                "photoUrl" to cleanPhoto.ifBlank { null },
                "linkedEmail" to cleanEmail,
                "linkedUid" to if (cleanEmail != null) "" else null,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            if (!cleanNisn.isNullOrBlank()) {
                val regKey = studentRegistryKey(cleanNis, cleanNisn)
                studentRegistryCollection(uid).document(regKey).set(
                    mapOf(
                        "ownerId" to uid,
                        "studentId" to docRef.id,
                        "nis" to cleanNis,
                        "nisn" to cleanNisn,
                        "name" to cleanName,
                        "className" to cleanClass,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            if (cleanEmail != null) {
                upsertEmailInvite(
                    ownerId = uid,
                    schoolCode = schoolCode,
                    schoolName = schoolName,
                    email = cleanEmail,
                    role = "STUDENT",
                    title = OfficerTitle.SISWA,
                    displayName = cleanName,
                    studentId = docRef.id,
                    studentNis = cleanNis,
                    assignedClass = cleanClass,
                    active = true
                )
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateStudent(
        studentId: String,
        nis: String,
        nisn: String?,
        name: String,
        className: String,
        qrCode: String,
        faceEnrolled: Boolean,
        examRoom: String? = null,
        examNumber: String? = null,
        linkedEmail: String? = null,
        previousLinkedEmail: String? = null,
        hasLinkedUid: Boolean = false,
        photoUrl: String? = null,
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu",
        ownerId: String = requireUserId()
    ): Result<Unit> {
        var docPath = "users/$ownerId/students/$studentId"
        return try {
            requireUserId()
            val uid = ownerId
            require(studentId.isNotBlank()) { "ID siswa tidak valid." }
            val cleanNis = nis.trim().take(30)
            val cleanNisn = nisn?.trim()?.take(30)?.ifBlank { null }
            val cleanName = name.trim().take(80)
            val cleanClass = className.trim().take(40)
            val cleanQr = qrCode.trim().take(80).ifBlank { cleanNis }
            val cleanExamRoom = examRoom?.trim()?.take(40).orEmpty()
            val cleanExamNumber = examNumber?.trim()?.take(40).orEmpty()
            val cleanEmail = linkedEmail?.trim()?.lowercase()?.take(100)
                ?.takeIf { it.contains("@") && it.length >= 5 }
            val prevEmail = previousLinkedEmail?.trim()?.lowercase()?.takeIf { it.contains("@") }
            val cleanPhoto = photoUrl?.trim()

            require(cleanNis.isNotEmpty()) { "NIPD / NIS wajib diisi." }
            require(cleanName.length >= 2) { "Nama siswa minimal 2 karakter." }
            require(cleanClass.isNotEmpty()) { "Kelas wajib diisi." }
            require(cleanQr.length >= 3) { "Kode QR minimal 3 karakter." }
            if (cleanPhoto != null) {
                require(isValidLogoField(cleanPhoto)) {
                    "Foto profil siswa harus berupa gambar PNG/JPG/WebP (< 110 KB) atau URL https:// yang valid."
                }
            }
            val myEmailLower = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
            require(hasLinkedUid || cleanEmail == null || cleanEmail != myEmailLower) {
                "Jangan gunakan email Admin sendiri untuk akun siswa."
            }

            val docRef = studentsCollection(uid).document(studentId)
            docPath = docRef.path
            val updateMap = mutableMapOf<String, Any?>(
                "nis" to cleanNis,
                "name" to cleanName,
                "className" to cleanClass,
                "qrCode" to cleanQr,
                "faceEnrolled" to faceEnrolled,
                "examRoom" to cleanExamRoom,
                "examNumber" to cleanExamNumber,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanNisn != null) updateMap["nisn"] = cleanNisn
            if (cleanPhoto != null) updateMap["photoUrl"] = cleanPhoto
            if (!hasLinkedUid && linkedEmail != null) {
                updateMap["linkedEmail"] = cleanEmail.orEmpty()
                updateMap["linkedUid"] = ""
            }
            @Suppress("UNCHECKED_CAST")
            docRef.update(updateMap.filterValues { it != null } as Map<String, Any>).await()
            if (!cleanNisn.isNullOrBlank()) {
                val regKey = studentRegistryKey(cleanNis, cleanNisn)
                val regRef = studentRegistryCollection(uid).document(regKey)
                val regData = mapOf(
                    "ownerId" to uid,
                    "studentId" to studentId,
                    "nis" to cleanNis,
                    "nisn" to cleanNisn,
                    "name" to cleanName,
                    "className" to cleanClass,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (regRef.get().await().exists()) {
                    regRef.update(regData - "createdAt").await()
                } else {
                    regRef.set(regData).await()
                }
            }
            if (!hasLinkedUid && linkedEmail != null) {
                if (prevEmail != null && prevEmail != cleanEmail) {
                    deleteEmailInvite(prevEmail)
                }
                if (cleanEmail != null) {
                    upsertEmailInvite(
                        ownerId = uid,
                        schoolCode = schoolCode,
                        schoolName = schoolName,
                        email = cleanEmail,
                        role = "STUDENT",
                        title = OfficerTitle.SISWA,
                        displayName = cleanName,
                        studentId = studentId,
                        studentNis = cleanNis,
                        assignedClass = cleanClass,
                        active = true
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun importStudentsBatch(
        rows: List<StudentSeedRow>,
        ownerId: String = requireUserId(),
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu"
    ): Result<Int> {
        var colPath = "users/$ownerId/students"
        return try {
            requireUserId()
            val uid = ownerId
            if (rows.isEmpty()) return Result.success(0)
            val col = studentsCollection(uid)
            colPath = col.path

            val existingSnap = col.get().await()
            val existingByNis = existingSnap.documents.associateBy { it.getString("nis") ?: "" }

            var written = 0
            val pendingEmailInvites = mutableListOf<Triple<StudentSeedRow, String, String>>()
            rows.chunked(170).forEach { chunk ->
                val batch = db.batch()
                val regCol = studentRegistryCollection(uid)
                chunk.forEach { row ->
                    val cleanNis = row.nipd.trim().take(30)
                    val cleanNisn = row.nisn.trim().take(30).ifBlank { null }
                    val cleanName = row.name.trim().take(80)
                    val cleanClass = row.className.trim().take(40)
                    val cleanEmail = row.email?.trim()?.lowercase()?.take(100)
                        ?.takeIf { it.contains("@") && it.length >= 5 }
                    if (cleanNis.isEmpty() || cleanName.length < 2 || cleanClass.isEmpty()) return@forEach

                    val existingDoc = existingByNis[cleanNis]
                    val targetStudentId: String
                    if (existingDoc != null) {
                        targetStudentId = existingDoc.id
                        val existingLinkedUid = existingDoc.getString("linkedUid").orEmpty()
                        val updateData = mutableMapOf<String, Any>(
                            "nis" to cleanNis,
                            "name" to cleanName,
                            "className" to cleanClass,
                            "qrCode" to cleanNis,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (cleanNisn != null) updateData["nisn"] = cleanNisn
                        if (cleanEmail != null && existingLinkedUid.isBlank()) {
                            updateData["linkedEmail"] = cleanEmail
                            updateData["linkedUid"] = ""
                            pendingEmailInvites.add(Triple(row, targetStudentId, cleanEmail))
                        }
                        batch.update(existingDoc.reference, updateData)
                    } else {
                        val docRef = col.document(sanitizeDocId("stu", cleanNis))
                        targetStudentId = docRef.id
                        @Suppress("UNCHECKED_CAST")
                        val createData = mutableMapOf<String, Any?>(
                            "userId" to uid,
                            "nis" to cleanNis,
                            "nisn" to cleanNisn,
                            "name" to cleanName,
                            "className" to cleanClass,
                            "qrCode" to cleanNis,
                            "faceEnrolled" to false,
                            "linkedEmail" to cleanEmail,
                            "linkedUid" to if (cleanEmail != null) "" else null,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null } as Map<String, Any>
                        batch.set(docRef, createData)
                        if (cleanEmail != null) {
                            pendingEmailInvites.add(Triple(row, targetStudentId, cleanEmail))
                        }
                    }
                    if (!cleanNisn.isNullOrBlank()) {
                        val regRef = regCol.document(studentRegistryKey(cleanNis, cleanNisn))
                        batch.set(
                            regRef,
                            mapOf(
                                "ownerId" to uid,
                                "studentId" to targetStudentId,
                                "nis" to cleanNis,
                                "nisn" to cleanNisn,
                                "name" to cleanName,
                                "className" to cleanClass,
                                "createdAt" to FieldValue.serverTimestamp(),
                                "updatedAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                    written++
                }
                batch.commit().await()
            }
            pendingEmailInvites.forEach { (row, stuId, email) ->
                upsertEmailInvite(
                    ownerId = uid,
                    schoolCode = schoolCode,
                    schoolName = schoolName,
                    email = email,
                    role = "STUDENT",
                    title = OfficerTitle.SISWA,
                    displayName = row.name,
                    studentId = stuId,
                    studentNis = row.nipd,
                    assignedClass = row.className,
                    active = true
                )
            }
            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    suspend fun setFaceEnrolled(
        studentId: String,
        enrolled: Boolean,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        var docPath = "users/$ownerId/students/$studentId"
        return try {
            requireUserId()
            val uid = ownerId
            require(studentId.isNotBlank()) { "ID siswa tidak valid." }
            val docRef = studentsCollection(uid).document(studentId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "faceEnrolled" to enrolled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteStudent(
        studentId: String,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        var docPath = "users/$ownerId/students/$studentId"
        return try {
            requireUserId()
            val uid = ownerId
            require(studentId.isNotBlank()) { "ID siswa tidak valid." }
            val docRef = studentsCollection(uid).document(studentId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addTeacher(
        nip: String,
        name: String,
        role: TeacherRole,
        homeroomClass: String?,
        email: String?,
        ownerId: String = requireUserId(),
        subject: String? = null,
        phone: String? = null,
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu"
    ): Result<String> {
        var docPath = "users/$ownerId/teachers"
        return try {
            requireUserId()
            val uid = ownerId
            val cleanNip = nip.trim().take(40)
            val cleanName = name.trim().take(80)
            val cleanClass = QrAndGeoUtils.normalizeClassList(homeroomClass).ifBlank { null }
            val cleanEmail = email?.trim()?.lowercase()?.take(100)?.ifBlank { null }
            val cleanSubject = subject?.trim()?.take(80)?.ifBlank { null }
            val cleanPhone = phone?.trim()?.take(30)?.ifBlank { null }

            require(cleanNip.isNotEmpty()) { "NIP / NUPTK wajib diisi." }
            require(cleanName.length >= 2) { "Nama guru minimal 2 karakter." }

            val docRef = teachersCollection(uid).document()
            docPath = docRef.path
            @Suppress("UNCHECKED_CAST")
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "nip" to cleanNip,
                "name" to cleanName,
                "role" to role.name,
                "homeroomClass" to cleanClass,
                "email" to cleanEmail,
                "subject" to cleanSubject,
                "phone" to cleanPhone,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            if (cleanEmail != null && cleanEmail.contains("@")) {
                syncTeacherOfficerInvite(
                    ownerId = uid,
                    name = cleanName,
                    email = cleanEmail,
                    role = role,
                    homeroomClass = cleanClass,
                    schoolCode = schoolCode,
                    schoolName = schoolName
                )
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTeacher(
        teacherId: String,
        nip: String,
        name: String,
        role: TeacherRole,
        homeroomClass: String?,
        email: String?,
        ownerId: String = requireUserId(),
        subject: String? = null,
        phone: String? = null,
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu"
    ): Result<Unit> {
        var docPath = "users/$ownerId/teachers/$teacherId"
        return try {
            requireUserId()
            val uid = ownerId
            require(teacherId.isNotBlank()) { "ID guru tidak valid." }
            val cleanNip = nip.trim().take(40)
            val cleanName = name.trim().take(80)
            val cleanClass = QrAndGeoUtils.normalizeClassList(homeroomClass)
            val cleanEmail = email?.trim()?.lowercase()?.take(100).orEmpty()
            val cleanSubject = subject?.trim()?.take(80).orEmpty()
            val cleanPhone = phone?.trim()?.take(30).orEmpty()

            require(cleanNip.isNotEmpty()) { "NIP / NUPTK wajib diisi." }
            require(cleanName.length >= 2) { "Nama guru minimal 2 karakter." }

            val docRef = teachersCollection(uid).document(teacherId)
            docPath = docRef.path
            val updateData = mutableMapOf<String, Any>(
                "nip" to cleanNip,
                "name" to cleanName,
                "role" to role.name,
                "homeroomClass" to cleanClass,
                "email" to cleanEmail,
                "subject" to cleanSubject,
                "phone" to cleanPhone,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updateData).await()
            if (cleanEmail.contains("@")) {
                syncTeacherOfficerInvite(
                    ownerId = uid,
                    name = cleanName,
                    email = cleanEmail,
                    role = role,
                    homeroomClass = cleanClass.ifBlank { null },
                    schoolCode = schoolCode,
                    schoolName = schoolName
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun importTeachersBatch(
        rows: List<TeacherSeedRow>,
        ownerId: String = requireUserId(),
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu"
    ): Result<Int> {
        var colPath = "users/$ownerId/teachers"
        return try {
            requireUserId()
            val uid = ownerId
            if (rows.isEmpty()) return Result.success(0)
            val col = teachersCollection(uid)
            colPath = col.path
            val existingSnap = col.get().await()
            val existingByNipName = existingSnap.documents.associateBy {
                val nipKey = (it.getString("nip") ?: "").trim().lowercase()
                val nameKey = (it.getString("name") ?: "").trim().lowercase()
                "$nipKey||$nameKey"
            }
            val existingByUniqueNip = existingSnap.documents
                .groupBy { (it.getString("nip") ?: "").trim().lowercase() }
                .filter { (nip, docs) ->
                    val isPlaceholder = nip.isEmpty() || nip == "-" || nip.all { ch -> ch == '0' || ch == '-' || ch == '.' }
                    !isPlaceholder && docs.size == 1
                }
                .mapValues { it.value.first() }
                .toMutableMap()

            var written = 0
            val toSync = mutableListOf<Triple<String, TeacherRole, Pair<String, String?>>>()
            rows.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { row ->
                    val cleanNip = row.nip.trim().take(40)
                    val cleanName = row.name.trim().take(80)
                    val cleanClass = QrAndGeoUtils.normalizeClassList(row.homeroomClass).ifBlank { null }
                    val cleanEmail = row.email?.trim()?.lowercase()?.take(100)?.ifBlank { null }
                    if (cleanNip.isEmpty() || cleanName.length < 2) return@forEach

                    val nipKey = cleanNip.lowercase()
                    val nameKey = cleanName.lowercase()
                    val existingDoc = existingByNipName["$nipKey||$nameKey"]
                        ?: existingByUniqueNip[nipKey]?.takeIf {
                            (it.getString("name") ?: "").trim().equals(cleanName, ignoreCase = true)
                        }
                    if (existingDoc != null) {
                        val updateData = mutableMapOf<String, Any>(
                            "nip" to cleanNip,
                            "name" to cleanName,
                            "role" to row.role.name,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        if (cleanClass != null) updateData["homeroomClass"] = cleanClass
                        if (cleanEmail != null) updateData["email"] = cleanEmail
                        batch.update(existingDoc.reference, updateData)
                    } else {
                        val docRef = col.document()
                        @Suppress("UNCHECKED_CAST")
                        val createData = mutableMapOf<String, Any?>(
                            "userId" to uid,
                            "nip" to cleanNip,
                            "name" to cleanName,
                            "role" to row.role.name,
                            "homeroomClass" to cleanClass,
                            "email" to cleanEmail,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        ).filterValues { it != null } as Map<String, Any>
                        batch.set(docRef, createData)
                    }
                    if (cleanEmail != null && cleanEmail.contains("@")) {
                        toSync.add(Triple(cleanName, row.role, cleanEmail to cleanClass))
                    }
                    written++
                }
                batch.commit().await()
            }
            toSync.forEach { (name, role, emailAndClass) ->
                try {
                    syncTeacherOfficerInvite(
                        ownerId = uid,
                        name = name,
                        email = emailAndClass.first,
                        role = role,
                        homeroomClass = emailAndClass.second,
                        schoolCode = schoolCode,
                        schoolName = schoolName
                    )
                } catch (_: Exception) {
                }
            }
            Result.success(written)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, colPath)
            Result.failure(e)
        }
    }

    private suspend fun syncTeacherOfficerInvite(
        ownerId: String,
        name: String,
        email: String,
        role: TeacherRole,
        homeroomClass: String?,
        schoolCode: String,
        schoolName: String
    ): Boolean {
        val cleanEmail = email.trim().lowercase().take(100)
        if (!cleanEmail.contains("@") || cleanEmail.length < 5) return false
        val myEmailLower = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
        if (myEmailLower.isNotBlank() && cleanEmail == myEmailLower) return false

        val mappedTitle = if (role == TeacherRole.ADMIN) OfficerTitle.ADMIN else OfficerTitle.WALAS
        val cleanClass = if (mappedTitle != OfficerTitle.ADMIN) QrAndGeoUtils.normalizeClassList(homeroomClass).ifBlank { null } else null
        val cleanName = name.trim().take(80).ifBlank { "Guru" }
        val safeName = if (cleanName.length >= 2) cleanName else "Guru"

        val docRef = officersCollection(ownerId).document(sanitizeDocId("off", cleanEmail))
        val existing = docRef.get().await()
        if (existing.exists()) {
            val updateData = mutableMapOf<String, Any>(
                "name" to safeName,
                "email" to cleanEmail,
                "title" to mappedTitle.name,
                "active" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanClass != null) {
                updateData["assignedClass"] = cleanClass
            } else if (existing.contains("assignedClass")) {
                updateData["assignedClass"] = FieldValue.delete()
            }
            docRef.update(updateData).await()
        } else {
            @Suppress("UNCHECKED_CAST")
            val payload = mutableMapOf<String, Any?>(
                "userId" to ownerId,
                "name" to safeName,
                "email" to cleanEmail,
                "title" to mappedTitle.name,
                "assignedClass" to cleanClass,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
        }

        upsertEmailInvite(
            ownerId = ownerId,
            schoolCode = schoolCode,
            schoolName = schoolName,
            email = cleanEmail,
            role = "OFFICER",
            title = mappedTitle,
            displayName = safeName,
            officerId = docRef.id,
            assignedClass = cleanClass,
            active = true
        )
        return true
    }

    suspend fun syncTeacherEmailInvites(
        teachers: List<Teacher>,
        ownerId: String = requireUserId(),
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu"
    ): Result<Pair<Int, Int>> {
        return try {
            requireUserId()
            var synced = 0
            var skipped = 0
            teachers.forEach { t ->
                val rawEmail = t.email?.trim()?.lowercase().orEmpty()
                if (!rawEmail.contains("@")) {
                    skipped++
                    return@forEach
                }
                val ok = try {
                    syncTeacherOfficerInvite(
                        ownerId = ownerId,
                        name = t.name,
                        email = rawEmail,
                        role = t.parsedRole,
                        homeroomClass = t.homeroomClass,
                        schoolCode = schoolCode,
                        schoolName = schoolName
                    )
                } catch (_: Exception) {
                    false
                }
                if (ok) synced++ else skipped++
            }
            Result.success(synced to skipped)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteTeacher(
        teacherId: String,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        var docPath = "users/$ownerId/teachers/$teacherId"
        return try {
            requireUserId()
            val uid = ownerId
            require(teacherId.isNotBlank()) { "ID guru tidak valid." }
            val docRef = teachersCollection(uid).document(teacherId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveSubject(
        existingId: String?,
        code: String,
        name: String,
        className: String?,
        teacherName: String?,
        kkm: Int,
        notes: String?,
        ownerId: String = requireUserId()
    ): Result<String> {
        var docPath = "users/$ownerId/subjects"
        return try {
            requireUserId()
            val cleanCode = code.trim().uppercase().take(20)
            val cleanName = name.trim().take(80)
            val cleanClass = className?.trim()?.take(40).orEmpty()
            val cleanTeacher = teacherName?.trim()?.take(80).orEmpty()
            val safeKkm = kkm.coerceIn(0, 100).toLong()
            val cleanNotes = notes?.trim()?.take(200).orEmpty()
            require(cleanCode.isNotEmpty()) { "Kode mata pelajaran wajib diisi." }
            require(cleanName.length >= 2) { "Nama mata pelajaran minimal 2 karakter." }

            val col = subjectsCollection(ownerId)
            val docRef = if (!existingId.isNullOrBlank()) col.document(existingId) else col.document()
            docPath = docRef.path
            if (!existingId.isNullOrBlank()) {
                docRef.update(
                    mapOf(
                        "code" to cleanCode,
                        "name" to cleanName,
                        "className" to cleanClass,
                        "teacherName" to cleanTeacher,
                        "kkm" to safeKkm,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to ownerId,
                        "code" to cleanCode,
                        "name" to cleanName,
                        "className" to cleanClass,
                        "teacherName" to cleanTeacher,
                        "kkm" to safeKkm,
                        "notes" to cleanNotes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(
        subjectId: String,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        var docPath = "users/$ownerId/subjects/$subjectId"
        return try {
            requireUserId()
            require(subjectId.isNotBlank()) { "ID mata pelajaran tidak valid." }
            val docRef = subjectsCollection(ownerId).document(subjectId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun saveExamSchedule(
        existingId: String?,
        examTitle: String,
        subjectCode: String?,
        subjectName: String,
        className: String,
        dateKey: String,
        startTime: String,
        endTime: String,
        room: String,
        proctorName: String?,
        notes: String?,
        ownerId: String = requireUserId()
    ): Result<String> {
        var docPath = "users/$ownerId/examSchedules"
        return try {
            requireUserId()
            val cleanTitle = examTitle.trim().take(80)
            val cleanCode = subjectCode?.trim()?.uppercase()?.take(20).orEmpty()
            val cleanSubject = subjectName.trim().take(80)
            val cleanClass = className.trim().take(40).ifBlank { "Semua Kelas" }
            val cleanDate = dateKey.trim()
            val cleanStart = startTime.trim()
            val cleanEnd = endTime.trim()
            val cleanRoom = room.trim().take(40)
            val cleanProctor = proctorName?.trim()?.take(80).orEmpty()
            val cleanNotes = notes?.trim()?.take(200).orEmpty()

            require(cleanTitle.length >= 2) { "Nama ujian minimal 2 karakter." }
            require(cleanSubject.length >= 2) { "Nama mata pelajaran minimal 2 karakter." }
            require(cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Format tanggal harus YYYY-MM-DD." }
            require(cleanStart.matches(Regex("^\\d{2}:\\d{2}$"))) { "Format jam mulai harus HH:MM." }
            require(cleanEnd.matches(Regex("^\\d{2}:\\d{2}$"))) { "Format jam selesai harus HH:MM." }
            require(cleanRoom.isNotEmpty()) { "Ruang ujian wajib diisi." }

            val col = examSchedulesCollection(ownerId)
            val docRef = if (!existingId.isNullOrBlank()) col.document(existingId) else col.document()
            docPath = docRef.path
            if (!existingId.isNullOrBlank()) {
                docRef.update(
                    mapOf(
                        "examTitle" to cleanTitle,
                        "subjectCode" to cleanCode,
                        "subjectName" to cleanSubject,
                        "className" to cleanClass,
                        "dateKey" to cleanDate,
                        "startTime" to cleanStart,
                        "endTime" to cleanEnd,
                        "room" to cleanRoom,
                        "proctorName" to cleanProctor,
                        "notes" to cleanNotes,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to ownerId,
                        "examTitle" to cleanTitle,
                        "subjectCode" to cleanCode,
                        "subjectName" to cleanSubject,
                        "className" to cleanClass,
                        "dateKey" to cleanDate,
                        "startTime" to cleanStart,
                        "endTime" to cleanEnd,
                        "room" to cleanRoom,
                        "proctorName" to cleanProctor,
                        "notes" to cleanNotes,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExamSchedule(
        examId: String,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        var docPath = "users/$ownerId/examSchedules/$examId"
        return try {
            requireUserId()
            require(examId.isNotBlank()) { "ID jadwal ujian tidak valid." }
            val docRef = examSchedulesCollection(ownerId).document(examId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun ensureSchoolCode(ownerId: String, schoolName: String): Result<String> {
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Hanya Admin pemilik sekolah yang dapat membuat Kode Sekolah." }
            val pDoc = profileDoc(uid)
            val existingProfile = pDoc.get().await()
            val currentCode = existingProfile.getString("schoolCode")
            if (!currentCode.isNullOrBlank() && existingProfile.getString("activeOwnerId") == uid) {
                return Result.success(currentCode)
            }
            var newCode = ""
            repeat(8) {
                val candidate = generateRandomSchoolCode()
                val snap = schoolCodeDoc(candidate).get().await()
                if (!snap.exists()) {
                    newCode = candidate
                    return@repeat
                }
            }
            require(newCode.isNotEmpty()) { "Gagal membuat kode sekolah unik, coba lagi." }

            val safeSchoolName = schoolName.trim().take(100).ifBlank { "Sekolah HadirKu" }
            schoolCodeDoc(newCode).set(
                mapOf(
                    "ownerId" to uid,
                    "schoolName" to safeSchoolName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val profileMap = mapOf(
                "userId" to uid,
                "activeOwnerId" to uid,
                "schoolCode" to newCode,
                "officerId" to "owner",
                "officerName" to (auth.currentUser?.displayName?.take(80)?.ifBlank { "Admin" } ?: "Admin"),
                "title" to OfficerTitle.ADMIN.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (existingProfile.exists()) {
                pDoc.update(profileMap - "createdAt").await()
            } else {
                pDoc.set(profileMap).await()
            }
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun regenerateSchoolCode(ownerId: String, oldCode: String, schoolName: String): Result<String> {
        return try {
            val uid = requireUserId()
            require(uid == ownerId) { "Hanya Admin pemilik sekolah yang dapat memperbarui kode." }
            var newCode = ""
            repeat(8) {
                val candidate = generateRandomSchoolCode()
                if (candidate != oldCode && !schoolCodeDoc(candidate).get().await().exists()) {
                    newCode = candidate
                    return@repeat
                }
            }
            require(newCode.isNotEmpty()) { "Gagal membuat kode baru." }
            val safeSchoolName = schoolName.trim().take(100).ifBlank { "Sekolah HadirKu" }
            schoolCodeDoc(newCode).set(
                mapOf(
                    "ownerId" to uid,
                    "schoolName" to safeSchoolName,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (oldCode.isNotBlank()) {
                runCatching { schoolCodeDoc(oldCode).delete().await() }
            }
            profileDoc(uid).update(
                mapOf(
                    "schoolCode" to newCode,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(newCode)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun addOfficer(
        name: String,
        email: String,
        title: OfficerTitle,
        assignedClass: String?,
        studentId: String?,
        ownerId: String = requireUserId(),
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu"
    ): Result<String> {
        var docPath = "users/$ownerId/officers"
        return try {
            requireUserId()
            val cleanName = name.trim().take(80)
            val cleanEmail = email.trim().lowercase().take(100)
            val cleanClass = if (title.requiresClass) QrAndGeoUtils.normalizeClassList(assignedClass).ifBlank { null } else null
            val cleanStudentId = studentId?.trim()?.ifBlank { null }

            require(cleanName.length >= 2) { "Nama petugas minimal 2 karakter." }
            require(cleanEmail.contains("@") && cleanEmail.length >= 5) { "Email Google petugas wajib valid." }
            require(!title.requiresClass || !cleanClass.isNullOrBlank()) { "Pilih kelas tugas untuk ${title.label}." }

            val docRef = officersCollection(ownerId).document(sanitizeDocId("off", cleanEmail))
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                val updateData = mutableMapOf<String, Any>(
                    "name" to cleanName,
                    "email" to cleanEmail,
                    "title" to title.name,
                    "active" to true,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (cleanClass != null) updateData["assignedClass"] = cleanClass
                if (cleanStudentId != null) updateData["studentId"] = cleanStudentId
                docRef.update(updateData).await()
            } else {
                @Suppress("UNCHECKED_CAST")
                val payload = mutableMapOf<String, Any?>(
                    "userId" to ownerId,
                    "name" to cleanName,
                    "email" to cleanEmail,
                    "title" to title.name,
                    "assignedClass" to cleanClass,
                    "studentId" to cleanStudentId,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null } as Map<String, Any>
                docRef.set(payload).await()
            }
            upsertEmailInvite(
                ownerId = ownerId,
                schoolCode = schoolCode,
                schoolName = schoolName,
                email = cleanEmail,
                role = "OFFICER",
                title = title,
                displayName = cleanName,
                officerId = docRef.id,
                assignedClass = cleanClass,
                active = true
            )
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bulkAddOfficers(
        rows: List<OfficerSeedRow>,
        ownerId: String = requireUserId(),
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu"
    ): Result<Int> {
        return try {
            requireUserId()
            var count = 0
            rows.forEach { row ->
                val res = addOfficer(
                    name = row.name,
                    email = row.email,
                    title = row.title,
                    assignedClass = row.assignedClass,
                    studentId = null,
                    ownerId = ownerId,
                    schoolCode = schoolCode,
                    schoolName = schoolName
                )
                if (res.isSuccess) count++
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun toggleOfficerActive(
        officer: Officer,
        active: Boolean,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        return try {
            requireUserId()
            officersCollection(ownerId).document(officer.id).update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            runCatching {
                val invRef = emailInviteDoc(officer.email)
                if (invRef.get().await().exists()) {
                    invRef.update(
                        mapOf(
                            "active" to active,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteOfficer(
        officer: Officer,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        return try {
            requireUserId()
            officersCollection(ownerId).document(officer.id).delete().await()
            deleteEmailInvite(officer.email)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun bulkPrelinkStudentEmails(
        rows: List<StudentEmailSeedRow>,
        students: List<Student>,
        ownerId: String = requireUserId(),
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu"
    ): Result<Int> {
        return try {
            requireUserId()
            val byNipd = students.associateBy { it.nis.trim().lowercase() }
            var linked = 0
            rows.forEach { row ->
                val student = byNipd[row.nipd.trim().lowercase()] ?: return@forEach
                if (!student.linkedUid.isNullOrBlank()) return@forEach
                val cleanEmail = row.email.trim().lowercase().take(100)
                if (!cleanEmail.contains("@") || cleanEmail.length < 5) return@forEach
                val prevEmail = student.linkedEmail?.trim()?.lowercase()
                if (!prevEmail.isNullOrBlank() && prevEmail != cleanEmail) {
                    deleteEmailInvite(prevEmail)
                }
                studentsCollection(ownerId).document(student.id).update(
                    mapOf(
                        "linkedEmail" to cleanEmail,
                        "linkedUid" to "",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                upsertEmailInvite(
                    ownerId = ownerId,
                    schoolCode = schoolCode,
                    schoolName = schoolName,
                    email = cleanEmail,
                    role = "STUDENT",
                    title = OfficerTitle.SISWA,
                    displayName = student.name,
                    studentId = student.id,
                    studentNis = student.nis,
                    assignedClass = student.className,
                    active = true
                )
                linked++
            }
            Result.success(linked)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchWorkspaceProfileOnce(uid: String): WorkspaceProfile? {
        if (uid.isBlank()) return null
        return try {
            val snap = profileDoc(uid).get().await()
            if (snap.exists()) {
                snap.toObject(
                    WorkspaceProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            } else null
        } catch (_: Exception) {
            null
        }
    }

    suspend fun hasOwnSchoolData(uid: String): Boolean {
        return try {
            if (settingsDoc(uid).get().await().exists()) return true
            if (!studentsCollection(uid).limit(1).get().await().isEmpty) return true
            if (!officersCollection(uid).limit(1).get().await().isEmpty) return true
            if (!teachersCollection(uid).limit(1).get().await().isEmpty) return true
            false
        } catch (_: Exception) {
            false
        }
    }

    suspend fun autoJoinByRegisteredEmail(
        forceManualCheck: Boolean = false
    ): Result<WorkspaceProfile?> {
        return try {
            val uid = requireUserId()
            val myEmail = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
            if (!myEmail.contains("@") || myEmail.length < 5) {
                return Result.success(null)
            }
            if (!forceManualCheck) {
                val existingProf = runCatching { profileDoc(uid).get().await() }.getOrNull()
                val existingOwner = existingProf?.getString("activeOwnerId").orEmpty()
                if (existingProf?.exists() == true && existingOwner.isNotBlank() && existingOwner != uid) {
                    return Result.success(null)
                }
                if (hasOwnSchoolData(uid)) {
                    return Result.success(null)
                }
            }

            val inviteId = QrAndGeoUtils.emailInviteId(myEmail)
            val inviteSnap = emailInviteDoc(myEmail).get().await()
            if (!inviteSnap.exists() || inviteSnap.getBoolean("active") != true) {
                return Result.success(null)
            }
            val ownerId = inviteSnap.getString("ownerId")?.takeIf { it.isNotBlank() }
                ?: return Result.success(null)
            if (ownerId == uid) return Result.success(null)

            val role = inviteSnap.getString("role").orEmpty()
            val titleRaw = inviteSnap.getString("title") ?: OfficerTitle.PENGURUS.name
            val code = normalizedSchoolCode(inviteSnap.getString("schoolCode").orEmpty())
            val displayName = inviteSnap.getString("displayName")
                ?: (auth.currentUser?.displayName ?: "Pengguna")
            val assignedClass = inviteSnap.getString("assignedClass")?.ifBlank { null }

            if (role == "STUDENT") {
                val studentId = inviteSnap.getString("studentId")?.takeIf { it.isNotBlank() }
                    ?: return Result.success(null)
                val studentNis = inviteSnap.getString("studentNis").orEmpty()
                val existingMember = studentMembersCollection(ownerId).document(uid).get().await()
                if (existingMember.exists() && existingMember.getBoolean("active") == false) {
                    return Result.failure(IllegalStateException("Akun siswa ini sedang dinonaktifkan oleh Admin."))
                }
                val existingStudentId = existingMember.getString("studentId")
                val needsMemberRecreate = !existingMember.exists() || existingStudentId != studentId
                if (existingMember.exists() && existingStudentId != studentId) {
                    studentMembersCollection(ownerId).document(uid).delete().await()
                }
                if (needsMemberRecreate) {
                    val batch = db.batch()
                    val memberRef = studentMembersCollection(ownerId).document(uid)
                    val studentRef = studentsCollection(ownerId).document(studentId)
                    batch.set(
                        memberRef,
                        mapOf(
                            "ownerId" to ownerId,
                            "memberUid" to uid,
                            "regKey" to inviteId,
                            "studentId" to studentId,
                            "nis" to studentNis.take(30).ifBlank { "-" },
                            "name" to displayName.take(80),
                            "className" to (assignedClass ?: "-").take(40),
                            "email" to myEmail,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.update(
                        studentRef,
                        mapOf(
                            "linkedUid" to uid,
                            "linkedEmail" to myEmail,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    batch.commit().await()
                }

                val profileRef = profileDoc(uid)
                val profileData = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "activeOwnerId" to ownerId,
                    "schoolCode" to code,
                    "officerId" to "student_$uid".take(100),
                    "officerName" to displayName.take(80),
                    "title" to OfficerTitle.SISWA.name,
                    "assignedClass" to QrAndGeoUtils.normalizeClassList(assignedClass),
                    "studentId" to studentId,
                    "studentNis" to studentNis.take(30),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (profileRef.get().await().exists()) {
                    profileRef.update(profileData - "createdAt").await()
                } else {
                    profileRef.set(profileData).await()
                }
                return Result.success(
                    WorkspaceProfile(
                        userId = uid,
                        activeOwnerId = ownerId,
                        schoolCode = code,
                        officerId = "student_$uid".take(100),
                        officerName = displayName,
                        title = OfficerTitle.SISWA.name,
                        assignedClass = assignedClass,
                        studentId = studentId,
                        studentNis = studentNis
                    )
                )
            } else {
                val officerId = inviteSnap.getString("officerId")?.takeIf { it.isNotBlank() }
                    ?: sanitizeDocId("off", myEmail)
                val offSnap = officersCollection(ownerId).document(officerId).get().await()
                if (!offSnap.exists() || offSnap.getBoolean("active") != true) {
                    return Result.success(null)
                }
                val effTitle = offSnap.getString("title") ?: titleRaw
                val effClass = offSnap.getString("assignedClass")?.ifBlank { null }
                val effName = offSnap.getString("name") ?: displayName

                val memberRef = membersCollection(ownerId).document(uid)
                val existingMember = memberRef.get().await()
                if (existingMember.exists() && existingMember.getBoolean("active") == false) {
                    return Result.failure(IllegalStateException("Akun petugas/guru ini sedang dinonaktifkan oleh Admin."))
                }
                val existingClass = existingMember.getString("assignedClass")?.trim()?.ifBlank { null }
                val needsRecreate = !existingMember.exists() ||
                    existingMember.getString("officerId") != officerId ||
                    existingMember.getString("title") != effTitle ||
                    existingClass != effClass
                if (existingMember.exists() && needsRecreate) {
                    memberRef.delete().await()
                }
                if (needsRecreate) {
                    @Suppress("UNCHECKED_CAST")
                    val memberData = mutableMapOf<String, Any?>(
                        "ownerId" to ownerId,
                        "memberUid" to uid,
                        "officerId" to officerId,
                        "email" to myEmail,
                        "name" to effName.take(80),
                        "title" to effTitle,
                        "assignedClass" to effClass,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    memberRef.set(memberData).await()
                }

                val profileRef = profileDoc(uid)
                val existingProfile = profileRef.get().await()
                if (existingProfile.exists()) {
                    val profileUpdate = mutableMapOf<String, Any>(
                        "userId" to uid,
                        "activeOwnerId" to ownerId,
                        "schoolCode" to code,
                        "officerId" to officerId,
                        "officerName" to effName.take(80),
                        "title" to effTitle,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (effClass != null) {
                        profileUpdate["assignedClass"] = effClass
                    } else if (existingProfile.contains("assignedClass")) {
                        profileUpdate["assignedClass"] = FieldValue.delete()
                    }
                    profileRef.update(profileUpdate).await()
                } else {
                    @Suppress("UNCHECKED_CAST")
                    val profileData = mutableMapOf<String, Any?>(
                        "userId" to uid,
                        "activeOwnerId" to ownerId,
                        "schoolCode" to code,
                        "officerId" to officerId,
                        "officerName" to effName.take(80),
                        "title" to effTitle,
                        "assignedClass" to effClass,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null } as Map<String, Any>
                    profileRef.set(profileData).await()
                }
                return Result.success(
                    WorkspaceProfile(
                        userId = uid,
                        activeOwnerId = ownerId,
                        schoolCode = code,
                        officerId = officerId,
                        officerName = effName,
                        title = effTitle,
                        assignedClass = effClass
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun joinSchoolByCode(rawCode: String): Result<WorkspaceProfile> {
        return try {
            val uid = requireUserId()
            val myEmail = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
            require(myEmail.isNotBlank()) { "Akun Google tidak memiliki email terverifikasi." }
            val code = rawCode.trim().uppercase()
            require(code.length in 4..16 && code.matches(Regex("^[A-Z0-9]+$"))) {
                "Format Kode Sekolah tidak valid."
            }

            val codeSnap = schoolCodeDoc(code).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalArgumentException("Kode sekolah \"$code\" tidak ditemukan."))
            }
            val ownerId = codeSnap.getString("ownerId")
                ?: return Result.failure(IllegalStateException("Data kode sekolah tidak lengkap."))
            if (ownerId == uid) {
                return Result.failure(IllegalArgumentException("Anda adalah Admin pemilik sekolah ini."))
            }

            val inviteSnap = officersCollection(ownerId)
                .whereEqualTo("email", myEmail)
                .get()
                .await()
            val activeInvite = inviteSnap.documents.firstOrNull { it.getBoolean("active") == true }
                ?: return Result.failure(
                    IllegalStateException(
                        "Email $myEmail belum didaftarkan atau sedang dinonaktifkan oleh Admin sekolah."
                    )
                )

            val officerId = activeInvite.id
            val officerName = activeInvite.getString("name") ?: (auth.currentUser?.displayName ?: "Petugas")
            val title = activeInvite.getString("title") ?: OfficerTitle.PENGURUS.name
            val assignedClass = activeInvite.getString("assignedClass")?.ifBlank { null }

            val memberRef = membersCollection(ownerId).document(uid)
            val existingMember = memberRef.get().await()
            @Suppress("UNCHECKED_CAST")
            val memberData = mutableMapOf<String, Any?>(
                "ownerId" to ownerId,
                "memberUid" to uid,
                "officerId" to officerId,
                "email" to myEmail,
                "name" to officerName.take(80),
                "title" to title,
                "assignedClass" to assignedClass,
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            if (!existingMember.exists()) {
                memberRef.set(memberData).await()
            }

            val profileRef = profileDoc(uid)
            val existingProfile = profileRef.get().await()
            @Suppress("UNCHECKED_CAST")
            val profileData = mutableMapOf<String, Any?>(
                "userId" to uid,
                "activeOwnerId" to ownerId,
                "schoolCode" to code,
                "officerId" to officerId,
                "officerName" to officerName.take(80),
                "title" to title,
                "assignedClass" to assignedClass,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            if (existingProfile.exists()) {
                profileRef.update(profileData - "createdAt").await()
            } else {
                profileRef.set(profileData).await()
            }

            Result.success(
                WorkspaceProfile(
                    userId = uid,
                    activeOwnerId = ownerId,
                    schoolCode = code,
                    officerId = officerId,
                    officerName = officerName,
                    title = title,
                    assignedClass = assignedClass
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun leaveJoinedSchool(ownerId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            if (ownerId != uid) {
                runCatching { membersCollection(ownerId).document(uid).delete().await() }
                runCatching { studentMembersCollection(ownerId).document(uid).delete().await() }
            }
            profileDoc(uid).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun joinAsStudent(
        rawCode: String,
        rawNipd: String,
        rawNisn: String
    ): Result<WorkspaceProfile> {
        return try {
            val uid = requireUserId()
            val myEmail = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
            require(myEmail.isNotBlank()) { "Akun Google tidak memiliki email terverifikasi." }
            val code = rawCode.trim().uppercase()
            val nipd = rawNipd.trim()
            val nisn = rawNisn.trim()

            require(code.length in 4..16 && code.matches(Regex("^[A-Z0-9]+$"))) {
                "Format Kode Sekolah tidak valid."
            }
            require(nipd.isNotEmpty()) { "NIPD wajib diisi." }
            require(nisn.isNotEmpty()) { "NISN wajib diisi." }

            val codeSnap = schoolCodeDoc(code).get().await()
            if (!codeSnap.exists()) {
                return Result.failure(IllegalArgumentException("Kode sekolah \"$code\" tidak ditemukan."))
            }
            val ownerId = codeSnap.getString("ownerId")
                ?: return Result.failure(IllegalStateException("Data kode sekolah tidak lengkap."))
            if (ownerId == uid) {
                return Result.failure(IllegalArgumentException("Anda adalah Admin pemilik sekolah ini."))
            }

            val regKey = studentRegistryKey(nipd, nisn)
            val regSnap = studentRegistryCollection(ownerId).document(regKey).get().await()
            if (!regSnap.exists()) {
                return Result.failure(
                    IllegalArgumentException(
                        "Kombinasi NIPD & NISN tidak ditemukan. Pastikan Admin sudah memuat data siswa terbaru."
                    )
                )
            }

            val studentId = regSnap.getString("studentId")
                ?: return Result.failure(IllegalStateException("Data registrasi siswa tidak lengkap."))
            val studentName = regSnap.getString("name") ?: "Siswa"
            val className = regSnap.getString("className") ?: ""

            val existingMember = studentMembersCollection(ownerId).document(uid).get().await()
            if (!existingMember.exists()) {
                val batch = db.batch()
                val memberRef = studentMembersCollection(ownerId).document(uid)
                val studentRef = studentsCollection(ownerId).document(studentId)
                batch.set(
                    memberRef,
                    mapOf(
                        "ownerId" to ownerId,
                        "memberUid" to uid,
                        "regKey" to regKey,
                        "studentId" to studentId,
                        "nis" to nipd.take(30),
                        "name" to studentName.take(80),
                        "className" to className.take(40),
                        "email" to myEmail,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.update(
                    studentRef,
                    mapOf(
                        "linkedUid" to uid,
                        "linkedEmail" to myEmail,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                batch.commit().await()
            }

            val profileRef = profileDoc(uid)
            val profileData = mutableMapOf<String, Any>(
                "userId" to uid,
                "activeOwnerId" to ownerId,
                "schoolCode" to code,
                "officerId" to "student_$uid".take(100),
                "officerName" to studentName.take(80),
                "title" to OfficerTitle.SISWA.name,
                "assignedClass" to className.take(40),
                "studentId" to studentId,
                "studentNis" to nipd.take(30),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (profileRef.get().await().exists()) {
                profileRef.update(profileData - "createdAt").await()
            } else {
                profileRef.set(profileData).await()
            }

            Result.success(
                WorkspaceProfile(
                    userId = uid,
                    activeOwnerId = ownerId,
                    schoolCode = code,
                    officerId = "student_$uid".take(100),
                    officerName = studentName,
                    title = OfficerTitle.SISWA.name,
                    assignedClass = className,
                    studentId = studentId,
                    studentNis = nipd
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(
                if (e.message?.contains("PERMISSION_DENIED") == true) {
                    IllegalStateException("Akun NIPD ini sudah tertaut ke akun Google lain. Hubungi Admin untuk reset tautan.")
                } else e
            )
        }
    }

    suspend fun updateStudentProfile(
        ownerId: String,
        studentId: String,
        name: String,
        phone: String?,
        parentPhone: String?,
        address: String?,
        bio: String?,
        photoUrl: String? = null
    ): Result<Unit> {
        return try {
            requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.length >= 2) { "Nama minimal 2 karakter." }
            val cleanPhoto = photoUrl?.trim()
            if (cleanPhoto != null) {
                require(isValidLogoField(cleanPhoto)) {
                    "Foto profil siswa harus berupa gambar PNG/JPG/WebP (< 110 KB) atau URL https:// yang valid."
                }
            }
            val updateMap = mutableMapOf<String, Any>(
                "name" to cleanName,
                "phone" to (phone?.trim()?.take(30) ?: ""),
                "parentPhone" to (parentPhone?.trim()?.take(30) ?: ""),
                "address" to (address?.trim()?.take(200) ?: ""),
                "bio" to (bio?.trim()?.take(200) ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanPhoto != null) {
                updateMap["photoUrl"] = cleanPhoto
            }
            studentsCollection(ownerId).document(studentId).update(updateMap).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun resetStudentAccountLink(
        student: Student,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        return try {
            requireUserId()
            val oldUid = student.linkedUid
            if (!oldUid.isNullOrBlank()) {
                runCatching { studentMembersCollection(ownerId).document(oldUid).delete().await() }
            }
            studentsCollection(ownerId).document(student.id).update(
                mapOf(
                    "linkedUid" to "",
                    "linkedEmail" to "",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            deleteEmailInvite(student.linkedEmail)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun setStudentAccountEmail(
        student: Student,
        rawEmail: String,
        schoolCode: String,
        schoolName: String,
        ownerId: String = requireUserId()
    ): Result<String> {
        return try {
            requireUserId()
            val cleanEmail = rawEmail.trim().lowercase().take(100)
            if (cleanEmail.isBlank()) {
                val res = resetStudentAccountLink(student, ownerId)
                return res.map { "" }
            }
            require(cleanEmail.contains("@") && cleanEmail.length >= 5) {
                "Masukkan alamat email Google yang valid."
            }
            val myEmailLower = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
            require(cleanEmail != myEmailLower) {
                "Jangan gunakan email Admin sendiri untuk akun siswa."
            }
            val prevEmail = student.linkedEmail?.trim()?.lowercase().orEmpty()
            val oldUid = student.linkedUid.orEmpty()
            val emailChanged = prevEmail != cleanEmail

            if (emailChanged && oldUid.isNotBlank()) {
                runCatching { studentMembersCollection(ownerId).document(oldUid).delete().await() }
            }
            if (emailChanged && prevEmail.isNotBlank()) {
                deleteEmailInvite(prevEmail)
            }

            val updates = mutableMapOf<String, Any>(
                "linkedEmail" to cleanEmail,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (emailChanged || oldUid.isBlank()) {
                updates["linkedUid"] = ""
            }
            studentsCollection(ownerId).document(student.id).update(updates).await()

            upsertEmailInvite(
                ownerId = ownerId,
                schoolCode = schoolCode,
                schoolName = schoolName,
                email = cleanEmail,
                role = "STUDENT",
                title = OfficerTitle.SISWA,
                displayName = student.name,
                studentId = student.id,
                studentNis = student.nis,
                assignedClass = student.className,
                active = true
            )
            Result.success(cleanEmail)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncStudentEmailInvites(
        students: List<Student>,
        ownerId: String = requireUserId(),
        schoolCode: String = "",
        schoolName: String = "Sekolah HadirKu"
    ): Result<Int> {
        return try {
            requireUserId()
            val myEmailLower = auth.currentUser?.email?.trim()?.lowercase().orEmpty()
            var synced = 0
            students.forEach { stu ->
                val cleanEmail = stu.linkedEmail?.trim()?.lowercase()?.take(100).orEmpty()
                if (!cleanEmail.contains("@") || cleanEmail.length < 5) return@forEach
                if (myEmailLower.isNotBlank() && cleanEmail == myEmailLower) return@forEach
                upsertEmailInvite(
                    ownerId = ownerId,
                    schoolCode = schoolCode,
                    schoolName = schoolName,
                    email = cleanEmail,
                    role = "STUDENT",
                    title = OfficerTitle.SISWA,
                    displayName = stu.name,
                    studentId = stu.id,
                    studentNis = stu.nis,
                    assignedClass = stu.className,
                    active = true
                )
                synced++
            }
            Result.success(synced)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun recordAttendance(
        student: Student,
        dateKey: String,
        timeText: String,
        status: AttendanceStatus,
        method: CheckInMethod,
        latitude: Double?,
        longitude: Double?,
        distanceMeters: Int?,
        locationVerified: Boolean,
        faceVerified: Boolean,
        qrVerified: Boolean,
        notes: String? = null,
        ownerId: String = requireUserId(),
        recordedByName: String? = null,
        recordedByRole: String? = null,
        pklShiftId: String? = null,
        pklShiftName: String? = null,
        attendanceType: String? = null
    ): Result<String> {
        var docPath = "users/$ownerId/attendance"
        return try {
            val actorUid = requireUserId()
            val uid = ownerId
            require(student.id.isNotBlank()) { "Pilih siswa terlebih dahulu." }
            require(dateKey.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Format tanggal tidak valid." }
            require(timeText.matches(Regex("^\\d{2}:\\d{2}$"))) { "Format waktu tidak valid." }

            val attCol = attendanceCollection(uid)
            val detId = sanitizeDocId("att", "${dateKey}_${student.id}")
            val docRef = attCol.document(detId)
            docPath = docRef.path

            val existingSnap = attCol.whereEqualTo("studentId", student.id).get().await()
            val existingToday = existingSnap.documents.firstOrNull { it.getString("dateKey") == dateKey }
            if (existingToday != null) {
                val exStatus = existingToday.getString("status") ?: "HADIR"
                val exTime = existingToday.getString("timeText")?.takeIf { it.isNotBlank() }?.let { " pukul $it" }.orEmpty()
                return Result.failure(IllegalStateException("${student.name} sudah absen hari ini ($exStatus$exTime)."))
            }

            val rawMap = mutableMapOf<String, Any?>(
                "userId" to uid,
                "studentId" to student.id,
                "studentName" to student.name.trim().take(80),
                "studentNis" to student.nis.trim().take(30),
                "className" to student.className.trim().take(40),
                "dateKey" to dateKey,
                "timeText" to timeText,
                "status" to status.name,
                "method" to method.name,
                "latitude" to latitude?.coerceIn(-90.0, 90.0),
                "longitude" to longitude?.coerceIn(-180.0, 180.0),
                "distanceMeters" to distanceMeters?.coerceIn(0, 20000000)?.toLong(),
                "locationVerified" to locationVerified,
                "faceVerified" to faceVerified,
                "qrVerified" to qrVerified,
                "notes" to notes?.trim()?.take(200)?.ifBlank { null },
                "recordedByUid" to actorUid,
                "recordedByName" to recordedByName?.trim()?.take(80)?.ifBlank { null },
                "recordedByRole" to recordedByRole?.trim()?.take(40)?.ifBlank { null },
                "pklShiftId" to pklShiftId?.trim()?.take(40)?.ifBlank { null },
                "pklShiftName" to pklShiftName?.trim()?.take(60)?.ifBlank { null },
                "attendanceType" to attendanceType?.trim()?.uppercase()?.takeIf { it == "REGULER" || it == "PKL" },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawMap.filterValues { it != null } as Map<String, Any>
            db.runTransaction { tx ->
                val cur = tx.get(docRef)
                if (cur.exists()) {
                    val exStatus = cur.getString("status") ?: "HADIR"
                    val exTime = cur.getString("timeText")?.takeIf { it.isNotBlank() }?.let { " pukul $it" }.orEmpty()
                    throw IllegalStateException("${student.name} sudah absen hari ini ($exStatus$exTime).")
                }
                tx.set(docRef, payload)
            }.await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IllegalStateException) {
            Result.failure(e)
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAttendance(
        recordId: String,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        var docPath = "users/$ownerId/attendance/$recordId"
        return try {
            requireUserId()
            val uid = ownerId
            require(recordId.isNotBlank()) { "ID riwayat tidak valid." }
            val docRef = attendanceCollection(uid).document(recordId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateAttendance(
        recordId: String,
        dateKey: String,
        timeText: String,
        status: AttendanceStatus,
        notes: String?,
        ownerId: String = requireUserId()
    ): Result<Unit> {
        var docPath = "users/$ownerId/attendance/$recordId"
        return try {
            requireUserId()
            val cleanDate = dateKey.trim()
            val cleanTime = timeText.trim()
            require(recordId.isNotBlank()) { "ID riwayat tidak valid." }
            require(cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Format tanggal harus YYYY-MM-DD." }
            require(cleanTime.matches(Regex("^\\d{2}:\\d{2}$"))) { "Format jam harus HH:MM (mis. 07:15)." }
            val docRef = attendanceCollection(ownerId).document(recordId)
            docPath = docRef.path
            val payload = mutableMapOf<String, Any>(
                "dateKey" to cleanDate,
                "timeText" to cleanTime,
                "status" to status.name,
                "notes" to (notes?.trim()?.take(200) ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAttendanceBatch(
        recordIds: List<String>,
        ownerId: String = requireUserId()
    ): Result<Int> {
        val docPath = "users/$ownerId/attendance"
        return try {
            requireUserId()
            val ids = recordIds.filter { it.isNotBlank() }.distinct()
            if (ids.isEmpty()) return Result.success(0)
            var deleted = 0
            ids.chunked(380).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { id ->
                    batch.delete(attendanceCollection(ownerId).document(id))
                }
                batch.commit().await()
                deleted += chunk.size
            }
            Result.success(deleted)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bulkRecordAttendance(
        students: List<Student>,
        existingRecords: List<AttendanceRecord>,
        dateKey: String,
        timeText: String,
        status: AttendanceStatus,
        notes: String?,
        ownerId: String = requireUserId(),
        recordedByName: String? = null,
        recordedByRole: String? = null,
        allowedClass: String? = null,
        canUpdateOthers: Boolean = true,
        statusByStudentId: Map<String, AttendanceStatus> = emptyMap(),
        onlyUnchecked: Boolean = false
    ): Result<Int> {
        val docPath = "users/$ownerId/attendance"
        return try {
            val actorUid = requireUserId()
            val cleanDate = dateKey.trim()
            val cleanTime = timeText.trim()
            val scopedStudents = if (!allowedClass.isNullOrBlank()) {
                students.filter { QrAndGeoUtils.matchesAssignedClass(allowedClass, it.className) }
            } else students
            require(scopedStudents.isNotEmpty()) { "Pilih minimal 1 siswa." }
            require(cleanDate.matches(Regex("^\\d{4}-\\d{2}-\\d{2}$"))) { "Format tanggal harus YYYY-MM-DD." }
            require(cleanTime.matches(Regex("^\\d{2}:\\d{2}$"))) { "Format jam harus HH:MM (mis. 07:15)." }

            val existingByStudent = existingRecords
                .filter { it.dateKey == cleanDate }
                .associateBy { it.studentId }
            val cleanNotes = notes?.trim()?.take(200) ?: ""
            var saved = 0

            scopedStudents.distinctBy { it.id }.chunked(350).forEach { chunk ->
                val batch = db.batch()
                var chunkWrites = 0
                chunk.forEach { stu ->
                    val chosenStatus = statusByStudentId[stu.id] ?: status
                    val existing = existingByStudent[stu.id]
                    if (existing != null && existing.id.isNotBlank()) {
                        if (onlyUnchecked) return@forEach
                        if (!canUpdateOthers && !existing.recordedByUid.isNullOrBlank() && existing.recordedByUid != actorUid) {
                            return@forEach
                        }
                        val ref = attendanceCollection(ownerId).document(existing.id)
                        val upd = mutableMapOf<String, Any>(
                            "studentName" to stu.name.trim().take(80),
                            "studentNis" to stu.nis.trim().take(30),
                            "className" to stu.className.trim().take(40),
                            "dateKey" to cleanDate,
                            "timeText" to cleanTime,
                            "status" to chosenStatus.name,
                            "method" to CheckInMethod.MANUAL.name,
                            "notes" to cleanNotes,
                            "recordedByUid" to actorUid,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        recordedByName?.trim()?.take(80)?.ifBlank { null }?.let { upd["recordedByName"] = it }
                        recordedByRole?.trim()?.take(40)?.ifBlank { null }?.let { upd["recordedByRole"] = it }
                        batch.update(ref, upd)
                        chunkWrites++
                        saved++
                    } else {
                        val detId = sanitizeDocId("att", "${cleanDate}_${stu.id}")
                        val docRef = attendanceCollection(ownerId).document(detId)
                        val rawMap = mutableMapOf<String, Any?>(
                            "userId" to ownerId,
                            "studentId" to stu.id,
                            "studentName" to stu.name.trim().take(80),
                            "studentNis" to stu.nis.trim().take(30),
                            "className" to stu.className.trim().take(40),
                            "dateKey" to cleanDate,
                            "timeText" to cleanTime,
                            "status" to chosenStatus.name,
                            "method" to CheckInMethod.MANUAL.name,
                            "locationVerified" to false,
                            "faceVerified" to false,
                            "qrVerified" to false,
                            "notes" to cleanNotes.ifBlank { null },
                            "recordedByUid" to actorUid,
                            "recordedByName" to recordedByName?.trim()?.take(80)?.ifBlank { null },
                            "recordedByRole" to recordedByRole?.trim()?.take(40)?.ifBlank { null },
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                        @Suppress("UNCHECKED_CAST")
                        val payload = rawMap.filterValues { it != null } as Map<String, Any>
                        batch.set(docRef, payload)
                        chunkWrites++
                        saved++
                    }
                }
                if (chunkWrites > 0) {
                    batch.commit().await()
                }
            }
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bulkAssignExamRoom(
        students: List<Student>,
        room: String,
        ownerId: String = requireUserId()
    ): Result<Int> {
        val docPath = "users/$ownerId/students"
        return try {
            requireUserId()
            val cleanRoom = room.trim().take(40)
            require(students.isNotEmpty()) { "Tidak ada siswa pada filter saat ini." }
            var updated = 0
            students.distinctBy { it.id }.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { stu ->
                    batch.update(
                        studentsCollection(ownerId).document(stu.id),
                        mapOf(
                            "examRoom" to cleanRoom,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                updated += chunk.size
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun bulkAssignExamRoomMap(
        assignments: Map<String, String>,
        ownerId: String = requireUserId()
    ): Result<Int> {
        val docPath = "users/$ownerId/students"
        return try {
            requireUserId()
            val cleanEntries = assignments.entries
                .mapNotNull { (studentId, room) ->
                    val id = studentId.trim()
                    val rm = room.trim().take(40)
                    if (id.isNotEmpty() && rm.isNotEmpty()) id to rm else null
                }
            require(cleanEntries.isNotEmpty()) { "Tidak ada siswa untuk dibagi ruang." }
            var updated = 0
            cleanEntries.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { (studentId, room) ->
                    batch.update(
                        studentsCollection(ownerId).document(studentId),
                        mapOf(
                            "examRoom" to room,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                updated += chunk.size
            }
            Result.success(updated)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    private fun presenceCollection(ownerId: String) =
        db.collection("users").document(ownerId).collection("presence")

    fun observePresence(ownerId: String): Flow<List<UserPresence>> =
        presenceCollection(ownerId)
            .snapshots()
            .map { snapshot ->
                snapshot.documents.mapNotNull { doc ->
                    doc.toObject(UserPresence::class.java)?.copy(uid = doc.id)
                }.sortedWith(
                    compareByDescending<UserPresence> { it.online }
                        .thenByDescending { (it.lastSeenAt ?: it.updatedAt ?: it.lastLoginAt)?.toDate()?.time ?: 0L }
                )
            }
            .catch { emit(emptyList()) }

    suspend fun upsertPresenceLogin(
        ownerId: String,
        displayName: String,
        email: String,
        title: OfficerTitle,
        assignedClass: String?,
        photoUrl: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (ownerId.isBlank()) return Result.success(Unit)
        return try {
            val cleanName = displayName.trim().take(80).ifBlank { "Pengguna" }
            val cleanEmail = email.trim().lowercase().take(100)
            val cleanClass = QrAndGeoUtils.normalizeClassList(assignedClass).ifBlank { null }
            val safePhoto = photoUrl?.trim()?.let { QrAndGeoUtils.safeLogoUrl(it) }?.ifBlank { null }
            @Suppress("UNCHECKED_CAST")
            val payload = mutableMapOf<String, Any?>(
                "ownerId" to ownerId,
                "uid" to uid,
                "displayName" to cleanName,
                "email" to cleanEmail.ifBlank { null },
                "title" to title.name,
                "assignedClass" to cleanClass,
                "photoUrl" to safePhoto,
                "platform" to "ANDROID",
                "online" to true,
                "lastLoginAt" to FieldValue.serverTimestamp(),
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            presenceCollection(ownerId).document(uid).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun heartbeatPresence(
        ownerId: String,
        displayName: String,
        email: String,
        title: OfficerTitle,
        assignedClass: String?,
        photoUrl: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (ownerId.isBlank()) return Result.success(Unit)
        return try {
            val cleanName = displayName.trim().take(80).ifBlank { "Pengguna" }
            val cleanEmail = email.trim().lowercase().take(100)
            val cleanClass = QrAndGeoUtils.normalizeClassList(assignedClass).ifBlank { null }
            val updateData = mutableMapOf<String, Any>(
                "displayName" to cleanName,
                "title" to title.name,
                "platform" to "ANDROID",
                "online" to true,
                "lastSeenAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (cleanEmail.isNotBlank()) updateData["email"] = cleanEmail
            if (cleanClass != null) updateData["assignedClass"] = cleanClass
            if (photoUrl != null) {
                val safePhoto = QrAndGeoUtils.safeLogoUrl(photoUrl)
                updateData["photoUrl"] = safePhoto
            }
            presenceCollection(ownerId).document(uid).update(updateData).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            upsertPresenceLogin(ownerId, displayName, email, title, assignedClass, photoUrl)
        }
    }

    suspend fun markPresenceOffline(ownerId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (ownerId.isBlank()) return Result.success(Unit)
        return try {
            presenceCollection(ownerId).document(uid).update(
                mapOf(
                    "online" to false,
                    "lastSeenAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun messagesCollection(ownerId: String) =
        db.collection("users").document(ownerId).collection("messages")

    fun observeMessages(
        ownerId: String,
        currentUid: String,
        isAdmin: Boolean
    ): Flow<List<SchoolMessage>> = flow {
        require(ownerId.isNotBlank() && currentUid.isNotBlank()) { "ID pengguna tidak boleh kosong" }
        val col = messagesCollection(ownerId)
        val mapper: (List<DocumentSnapshot>) -> List<SchoolMessage> = { docs ->
            docs.associateBy { it.id }.values.mapNotNull { doc ->
                doc.toObject(
                    SchoolMessage::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )?.copy(id = doc.id)
            }.sortedByDescending {
                (it.createdAt ?: it.updatedAt)?.toDate()?.time ?: 0L
            }
        }
        val sourceFlow = if (isAdmin) {
            col.snapshots().map { mapper(it.documents) }
        } else {
            val receivedFlow = col
                .whereIn("recipientUid", listOf(currentUid, SchoolMessage.BROADCAST_UID))
                .snapshots()
                .map { it.documents }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
            val sentFlow = col
                .whereEqualTo("senderUid", currentUid)
                .snapshots()
                .map { it.documents }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    emit(emptyList())
                }
            combine(receivedFlow, sentFlow) { received, sent ->
                mapper(received + sent)
            }
        }
        emitAll(
            sourceFlow.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
        )
    }

    suspend fun sendSchoolMessage(
        ownerId: String,
        senderName: String,
        senderRole: String,
        senderClass: String? = null,
        recipientUid: String,
        recipientName: String,
        recipientTitle: String? = null,
        recipientClass: String? = null,
        replyToMessageId: String? = null,
        replyToTitle: String? = null,
        title: String,
        body: String,
        priority: MessagePriority = MessagePriority.NORMAL,
        allowReply: Boolean = true
    ): Result<String> {
        var docPath = "users/$ownerId/messages"
        return try {
            val senderUid = requireUserId()
            require(ownerId.isNotBlank()) { "Sekolah tidak valid." }
            val cleanRecipientUid = recipientUid.trim()
            require(
                cleanRecipientUid == SchoolMessage.BROADCAST_UID ||
                    cleanRecipientUid.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))
            ) { "Penerima tidak valid." }
            val cleanReplyId = replyToMessageId?.trim()?.take(128)?.ifBlank { null }
            if (cleanReplyId != null) {
                require(cleanReplyId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
                    "Referensi pesan balasan tidak valid."
                }
            }
            val cleanTitle = title.trim().take(100)
            val cleanBody = body.trim().take(1500)
            require(cleanTitle.isNotEmpty()) { "Judul pesan wajib diisi." }
            require(cleanBody.isNotEmpty()) { "Isi pesan tidak boleh kosong." }

            val docRef = messagesCollection(ownerId).document()
            docPath = docRef.path
            @Suppress("UNCHECKED_CAST")
            val payload = mutableMapOf<String, Any?>(
                "ownerId" to ownerId,
                "senderUid" to senderUid,
                "senderName" to senderName.trim().take(80).ifBlank { "Pengguna" },
                "senderRole" to senderRole.trim().take(40).ifBlank { "USER" },
                "senderClass" to QrAndGeoUtils.normalizeClassList(senderClass).take(240).ifBlank { null },
                "recipientUid" to cleanRecipientUid,
                "recipientName" to recipientName.trim().take(80).ifBlank {
                    if (cleanRecipientUid == SchoolMessage.BROADCAST_UID) "Semua Pengguna" else "Pengguna"
                },
                "recipientTitle" to recipientTitle?.trim()?.take(40)?.ifBlank { null },
                "recipientClass" to QrAndGeoUtils.normalizeClassList(recipientClass).take(240).ifBlank { null },
                "replyToMessageId" to cleanReplyId,
                "replyToTitle" to replyToTitle?.trim()?.take(100)?.ifBlank { null },
                "title" to cleanTitle,
                "body" to cleanBody,
                "priority" to priority.name,
                "allowReply" to allowReply,
                "readByUids" to emptyList<String>(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun markMessageRead(ownerId: String, messageId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        if (ownerId.isBlank() || messageId.isBlank()) return Result.success(Unit)
        val docRef = messagesCollection(ownerId).document(messageId)
        return try {
            docRef.update(
                mapOf(
                    "readByUids" to FieldValue.arrayUnion(uid),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun markAllMessagesRead(ownerId: String, messageIds: List<String>): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.success(0)
        if (ownerId.isBlank() || messageIds.isEmpty()) return Result.success(0)
        val docPath = "users/$ownerId/messages"
        return try {
            var count = 0
            messageIds.distinct().filter { it.isNotBlank() }.chunked(350).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { msgId ->
                    batch.update(
                        messagesCollection(ownerId).document(msgId),
                        mapOf(
                            "readByUids" to FieldValue.arrayUnion(uid),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                batch.commit().await()
                count += chunk.size
            }
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSchoolMessage(ownerId: String, messageId: String): Result<Unit> {
        var docPath = "users/$ownerId/messages/$messageId"
        return try {
            requireUserId()
            require(ownerId.isNotBlank() && messageId.isNotBlank()) { "ID pesan tidak valid." }
            val docRef = messagesCollection(ownerId).document(messageId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun restoreSchoolBackup(
        ownerId: String,
        backup: com.example.util.SchoolBackupData,
        includeSettings: Boolean = true,
        includeAttendance: Boolean = true
    ): Result<com.example.util.BackupRestoreSummary> {
        val docPath = "users/$ownerId"
        return try {
            requireUserId()
            require(ownerId.isNotBlank()) { "Sekolah tidak valid." }
            val idRegex = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
            var skipped = 0
            var settingsUpdated = false

            if (includeSettings && backup.settings != null) {
                val settingsRes = saveSchoolSettings(backup.settings, ownerId)
                if (settingsRes.isFailure) return Result.failure(settingsRes.exceptionOrNull() ?: IllegalStateException("Gagal memperbarui pengaturan sekolah."))
                settingsUpdated = true
            }

            // 1. Students & studentRegistry (must commit before attendance)
            val existingStudentsSnap = studentsCollection(ownerId).get().await()
            val existingStudentIds = mutableSetOf<String>()
            val existingStudentIdByNis = mutableMapOf<String, String>()
            val studentClassById = mutableMapOf<String, String>()
            existingStudentsSnap.documents.forEach { d ->
                existingStudentIds.add(d.id)
                val nis = d.getString("nis")?.trim().orEmpty()
                if (nis.isNotEmpty()) existingStudentIdByNis[nis.lowercase()] = d.id
                val cls = d.getString("className")?.trim().orEmpty()
                if (cls.isNotEmpty()) studentClassById[d.id] = cls
            }
            val existingRegIds = studentRegistryCollection(ownerId).get().await().documents.map { it.id }.toMutableSet()

            val studentOps = mutableListOf<Pair<Boolean, Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>>()
            val regOps = mutableListOf<Pair<Boolean, Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>>()
            val backupStudentIdRemap = mutableMapOf<String, String>()
            var studentsCount = 0

            backup.students.forEach { s ->
                val nis = s.nis.trim().take(30)
                val name = s.name.trim().take(80)
                val cls = s.className.trim().take(40)
                if (nis.isEmpty() || name.length < 2 || cls.isEmpty()) {
                    skipped++
                    return@forEach
                }
                val validBackupId = s.id.trim().takeIf { idRegex.matches(it) }
                val targetId = when {
                    validBackupId != null && validBackupId in existingStudentIds -> validBackupId
                    existingStudentIdByNis.containsKey(nis.lowercase()) -> existingStudentIdByNis[nis.lowercase()]!!
                    validBackupId != null -> validBackupId
                    else -> sanitizeDocId("stu", nis)
                }
                if (validBackupId != null) backupStudentIdRemap[validBackupId] = targetId
                existingStudentIdByNis[nis.lowercase()] = targetId
                studentClassById[targetId] = cls

                val safeQr = QrAndGeoUtils.effectiveQrCode(s.qrCode, nis).take(80).let {
                    if (it.length >= 3) it else "${it}000".take(maxOf(3, it.length))
                }
                val ref = studentsCollection(ownerId).document(targetId)
                val isUpdate = targetId in existingStudentIds
                @Suppress("UNCHECKED_CAST")
                val fields = mutableMapOf<String, Any?>(
                    "nis" to nis,
                    "nisn" to s.nisn?.trim()?.take(30)?.ifBlank { null },
                    "name" to name,
                    "className" to cls,
                    "qrCode" to safeQr,
                    "faceEnrolled" to s.faceEnrolled,
                    "linkedEmail" to s.linkedEmail?.trim()?.lowercase()?.take(100)?.takeIf { it.contains("@") && it.length >= 5 },
                    "phone" to s.phone?.trim()?.take(30)?.ifBlank { null },
                    "parentPhone" to s.parentPhone?.trim()?.take(30)?.ifBlank { null },
                    "address" to s.address?.trim()?.take(200)?.ifBlank { null },
                    "bio" to s.bio?.trim()?.take(200)?.ifBlank { null },
                    "examRoom" to s.examRoom?.trim()?.take(40)?.ifBlank { null },
                    "examNumber" to s.examNumber?.trim()?.take(40)?.ifBlank { null },
                    "photoUrl" to s.photoUrl?.trim()?.takeIf { isValidLogoField(it) && it.isNotEmpty() },
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.toMutableMap() as MutableMap<String, Any>

                if (!isUpdate) {
                    fields["userId"] = ownerId
                    fields["createdAt"] = FieldValue.serverTimestamp()
                    existingStudentIds.add(targetId)
                }
                studentOps.add(isUpdate to (ref to fields))
                studentsCount++

                val nisn = s.nisn?.trim()?.take(30).orEmpty()
                if (nisn.isNotEmpty()) {
                    val regKey = studentRegistryKey(nis, nisn)
                    val regRef = studentRegistryCollection(ownerId).document(regKey)
                    val regUpdate = regKey in existingRegIds
                    val regPayload = mutableMapOf<String, Any>(
                        "studentId" to targetId,
                        "nis" to nis,
                        "nisn" to nisn,
                        "name" to name,
                        "className" to cls,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                    if (!regUpdate) {
                        regPayload["ownerId"] = ownerId
                        regPayload["createdAt"] = FieldValue.serverTimestamp()
                        existingRegIds.add(regKey)
                    }
                    regOps.add(regUpdate to (regRef to regPayload))
                }
            }
            commitBatchedOps(studentOps)
            commitBatchedOps(regOps)

            // 2. Teachers
            val existingTeachersSnap = teachersCollection(ownerId).get().await()
            val existingTeacherIds = existingTeachersSnap.documents.map { it.id }.toMutableSet()
            val existingTeacherIdByNip = existingTeachersSnap.documents.mapNotNull { d ->
                val nip = d.getString("nip")?.trim()?.lowercase().orEmpty()
                if (nip.isNotEmpty()) nip to d.id else null
            }.toMap().toMutableMap()
            val teacherOps = mutableListOf<Pair<Boolean, Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>>()
            var teachersCount = 0
            backup.teachers.forEach { t ->
                val nip = t.nip.trim().take(40)
                val name = t.name.trim().take(80)
                if (nip.isEmpty() || name.length < 2) { skipped++; return@forEach }
                val validBackupId = t.id.trim().takeIf { idRegex.matches(it) }
                val targetId = when {
                    validBackupId != null && validBackupId in existingTeacherIds -> validBackupId
                    existingTeacherIdByNip.containsKey(nip.lowercase()) -> existingTeacherIdByNip[nip.lowercase()]!!
                    validBackupId != null -> validBackupId
                    else -> sanitizeDocId("tch", nip)
                }
                existingTeacherIdByNip[nip.lowercase()] = targetId
                val isUpdate = targetId in existingTeacherIds
                val ref = teachersCollection(ownerId).document(targetId)
                @Suppress("UNCHECKED_CAST")
                val fields = mutableMapOf<String, Any?>(
                    "nip" to nip,
                    "name" to name,
                    "role" to TeacherRole.fromRaw(t.role).name,
                    "homeroomClass" to QrAndGeoUtils.normalizeClassList(t.homeroomClass).ifBlank { null },
                    "email" to t.email?.trim()?.lowercase()?.take(100)?.ifBlank { null },
                    "subject" to t.subject?.trim()?.take(80)?.ifBlank { null },
                    "phone" to t.phone?.trim()?.take(30)?.ifBlank { null },
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.toMutableMap() as MutableMap<String, Any>
                if (!isUpdate) {
                    fields["userId"] = ownerId
                    fields["createdAt"] = FieldValue.serverTimestamp()
                    existingTeacherIds.add(targetId)
                }
                teacherOps.add(isUpdate to (ref to fields))
                teachersCount++
            }
            commitBatchedOps(teacherOps)

            // 3. Subjects
            val existingSubjectsSnap = subjectsCollection(ownerId).get().await()
            val existingSubjectIds = existingSubjectsSnap.documents.map { it.id }.toMutableSet()
            val existingSubjectIdByCode = existingSubjectsSnap.documents.mapNotNull { d ->
                val code = d.getString("code")?.trim()?.lowercase().orEmpty()
                if (code.isNotEmpty()) code to d.id else null
            }.toMap().toMutableMap()
            val subjectOps = mutableListOf<Pair<Boolean, Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>>()
            var subjectsCount = 0
            backup.subjects.forEach { m ->
                val code = m.code.trim().take(20)
                val name = m.name.trim().take(80)
                if (code.isEmpty() || name.length < 2) { skipped++; return@forEach }
                val validBackupId = m.id.trim().takeIf { idRegex.matches(it) }
                val targetId = when {
                    validBackupId != null && validBackupId in existingSubjectIds -> validBackupId
                    existingSubjectIdByCode.containsKey(code.lowercase()) -> existingSubjectIdByCode[code.lowercase()]!!
                    validBackupId != null -> validBackupId
                    else -> sanitizeDocId("sub", code)
                }
                existingSubjectIdByCode[code.lowercase()] = targetId
                val isUpdate = targetId in existingSubjectIds
                val ref = subjectsCollection(ownerId).document(targetId)
                @Suppress("UNCHECKED_CAST")
                val fields = mutableMapOf<String, Any?>(
                    "code" to code,
                    "name" to name,
                    "className" to m.className?.trim()?.take(40)?.ifBlank { null },
                    "teacherName" to m.teacherName?.trim()?.take(80)?.ifBlank { null },
                    "kkm" to m.kkm.coerceIn(0L, 100L),
                    "notes" to m.notes?.trim()?.take(200)?.ifBlank { null },
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.toMutableMap() as MutableMap<String, Any>
                if (!isUpdate) {
                    fields["userId"] = ownerId
                    fields["createdAt"] = FieldValue.serverTimestamp()
                    existingSubjectIds.add(targetId)
                }
                subjectOps.add(isUpdate to (ref to fields))
                subjectsCount++
            }
            commitBatchedOps(subjectOps)

            // 4. Exam Schedules
            val existingExamsIds = examSchedulesCollection(ownerId).get().await().documents.map { it.id }.toMutableSet()
            val examOps = mutableListOf<Pair<Boolean, Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>>()
            var examsCount = 0
            backup.examSchedules.forEach { ex ->
                val validBackupId = ex.id.trim().takeIf { idRegex.matches(it) }
                val targetId = validBackupId ?: sanitizeDocId("exm", "${ex.dateKey}_${ex.startTime}_${ex.subjectName}")
                val isUpdate = targetId in existingExamsIds
                val ref = examSchedulesCollection(ownerId).document(targetId)
                @Suppress("UNCHECKED_CAST")
                val fields = mutableMapOf<String, Any?>(
                    "examTitle" to ex.examTitle.trim().take(80),
                    "subjectCode" to ex.subjectCode?.trim()?.take(20)?.ifBlank { null },
                    "subjectName" to ex.subjectName.trim().take(80),
                    "className" to ex.className.trim().take(40),
                    "dateKey" to ex.dateKey.trim(),
                    "startTime" to ex.startTime.trim(),
                    "endTime" to ex.endTime.trim(),
                    "room" to ex.room.trim().take(40),
                    "proctorName" to ex.proctorName?.trim()?.take(80)?.ifBlank { null },
                    "notes" to ex.notes?.trim()?.take(200)?.ifBlank { null },
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.toMutableMap() as MutableMap<String, Any>
                if (!isUpdate) {
                    fields["userId"] = ownerId
                    fields["createdAt"] = FieldValue.serverTimestamp()
                    existingExamsIds.add(targetId)
                }
                examOps.add(isUpdate to (ref to fields))
                examsCount++
            }
            commitBatchedOps(examOps)

            // 5. Officers
            val existingOfficersSnap = officersCollection(ownerId).get().await()
            val existingOfficerIds = existingOfficersSnap.documents.map { it.id }.toMutableSet()
            val existingOfficerByEmail = existingOfficersSnap.documents.mapNotNull { d ->
                val em = d.getString("email")?.trim()?.lowercase().orEmpty()
                if (em.isNotEmpty()) em to d.id else null
            }.toMap().toMutableMap()
            val officerOps = mutableListOf<Pair<Boolean, Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>>()
            var officersCount = 0
            backup.officers.forEach { o ->
                val email = o.email.trim().lowercase().take(100)
                val name = o.name.trim().take(80)
                if (name.length < 2 || !email.contains("@") || email.length < 5) { skipped++; return@forEach }
                val safeTitle = OfficerTitle.fromRaw(o.title).let { if (it == OfficerTitle.SISWA) OfficerTitle.PENGURUS else it }
                val validBackupId = o.id.trim().takeIf { idRegex.matches(it) }
                val targetId = when {
                    validBackupId != null && validBackupId in existingOfficerIds -> validBackupId
                    existingOfficerByEmail.containsKey(email) -> existingOfficerByEmail[email]!!
                    validBackupId != null -> validBackupId
                    else -> sanitizeDocId("off", email)
                }
                existingOfficerByEmail[email] = targetId
                val isUpdate = targetId in existingOfficerIds
                val ref = officersCollection(ownerId).document(targetId)
                @Suppress("UNCHECKED_CAST")
                val fields = mutableMapOf<String, Any?>(
                    "name" to name,
                    "email" to email,
                    "title" to safeTitle.name,
                    "assignedClass" to QrAndGeoUtils.normalizeClassList(o.assignedClass).ifBlank { null },
                    "studentId" to o.studentId?.trim()?.takeIf { idRegex.matches(it) },
                    "active" to o.active,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }.toMutableMap() as MutableMap<String, Any>
                if (!isUpdate) {
                    fields["userId"] = ownerId
                    fields["createdAt"] = FieldValue.serverTimestamp()
                    existingOfficerIds.add(targetId)
                }
                officerOps.add(isUpdate to (ref to fields))
                officersCount++
            }
            commitBatchedOps(officerOps)

            // 6. Attendance (strictly match existing/restored studentId & className)
            var attendanceCount = 0
            if (includeAttendance && backup.attendance.isNotEmpty()) {
                val existingAttendanceIds = attendanceCollection(ownerId).get().await().documents.map { it.id }.toMutableSet()
                val attOps = mutableListOf<Pair<Boolean, Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>>()
                backup.attendance.forEach { a ->
                    val resolvedStudentId = backupStudentIdRemap[a.studentId]
                        ?: existingStudentIdByNis[a.studentNis.trim().lowercase()]
                        ?: a.studentId.takeIf { it in existingStudentIds }
                    if (resolvedStudentId == null || resolvedStudentId !in studentClassById) {
                        skipped++
                        return@forEach
                    }
                    val actualClass = studentClassById[resolvedStudentId] ?: a.className
                    val validBackupId = a.id.trim().takeIf { idRegex.matches(it) }
                    val targetId = validBackupId ?: sanitizeDocId("att", "${resolvedStudentId}_${a.dateKey}")
                    val isUpdate = targetId in existingAttendanceIds
                    val ref = attendanceCollection(ownerId).document(targetId)
                    @Suppress("UNCHECKED_CAST")
                    val fields = mutableMapOf<String, Any?>(
                        "studentName" to a.studentName.trim().take(80).ifBlank { "Siswa" },
                        "studentNis" to a.studentNis.trim().take(30),
                        "className" to actualClass.take(40),
                        "dateKey" to a.dateKey.trim(),
                        "timeText" to a.timeText.trim(),
                        "status" to AttendanceStatus.fromRaw(a.status).name,
                        "method" to CheckInMethod.fromRaw(a.method).name,
                        "latitude" to a.latitude,
                        "longitude" to a.longitude,
                        "distanceMeters" to a.distanceMeters?.coerceIn(0L, 20000000L),
                        "locationVerified" to a.locationVerified,
                        "faceVerified" to a.faceVerified,
                        "qrVerified" to a.qrVerified,
                        "notes" to a.notes?.trim()?.take(200)?.ifBlank { null },
                        "recordedByUid" to a.recordedByUid?.trim()?.take(128)?.ifBlank { null },
                        "recordedByName" to a.recordedByName?.trim()?.take(80)?.ifBlank { null },
                        "recordedByRole" to a.recordedByRole?.trim()?.take(40)?.ifBlank { null },
                        "updatedAt" to FieldValue.serverTimestamp()
                    ).filterValues { it != null }.toMutableMap() as MutableMap<String, Any>
                    if (!isUpdate) {
                        fields["userId"] = ownerId
                        fields["studentId"] = resolvedStudentId
                        fields["createdAt"] = FieldValue.serverTimestamp()
                        existingAttendanceIds.add(targetId)
                    }
                    attOps.add(isUpdate to (ref to fields))
                    attendanceCount++
                }
                commitBatchedOps(attOps)
            }

            Result.success(
                com.example.util.BackupRestoreSummary(
                    settingsUpdated = settingsUpdated,
                    studentsCount = studentsCount,
                    teachersCount = teachersCount,
                    subjectsCount = subjectsCount,
                    examsCount = examsCount,
                    officersCount = officersCount,
                    attendanceCount = attendanceCount,
                    skippedCount = skipped
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private suspend fun commitBatchedOps(
        ops: List<Pair<Boolean, Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>>
    ) {
        if (ops.isEmpty()) return
        ops.chunked(300).forEach { chunk ->
            val batch = db.batch()
            chunk.forEach { (isUpdate, pair) ->
                val (ref, data) = pair
                if (isUpdate) batch.update(ref, data) else batch.set(ref, data)
            }
            batch.commit().await()
        }
    }

    // ---- Staff Profile Avatar ----
    private fun avatarDoc(uid: String) =
        db.collection("users").document(uid).collection("profile").document("avatar")

    fun observeUserAvatar(uid: String): Flow<String> = flow {
        if (uid.isBlank()) {
            emit("")
            return@flow
        }
        emitAll(
            avatarDoc(uid).snapshots().map { snap ->
                QrAndGeoUtils.safeLogoUrl(snap.getString("photoUrl"))
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit("")
            }
        )
    }

    suspend fun saveUserAvatar(
        photoUrl: String,
        ownerIdForPresenceSync: String?
    ): Result<Unit> {
        var docPath = "users/unknown/profile/avatar"
        return try {
            val uid = requireUserId()
            val clean = photoUrl.trim()
            val safe = if (clean.isEmpty()) "" else QrAndGeoUtils.safeLogoUrl(clean)
            if (clean.isNotEmpty() && safe.isEmpty()) {
                return Result.failure(IllegalArgumentException("Foto profil harus berupa gambar PNG/JPG/WebP (< 145 KB) atau URL https:// yang valid."))
            }
            val ref = avatarDoc(uid)
            docPath = ref.path
            val snap = ref.get().await()
            val data = mapOf<String, Any>(
                "userId" to uid,
                "photoUrl" to safe,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (snap.exists()) {
                ref.update(mapOf("photoUrl" to safe, "updatedAt" to FieldValue.serverTimestamp())).await()
            } else {
                ref.set(data).await()
            }
            if (!ownerIdForPresenceSync.isNullOrBlank()) {
                try {
                    presenceCollection(ownerIdForPresenceSync).document(uid).update(
                        mapOf(
                            "photoUrl" to safe,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                } catch (_: Exception) {
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    // ---- Officer QR Check-In Sessions (Scanned by Students) ----
    private fun qrSessionsCollection(ownerId: String) =
        db.collection("users").document(ownerId).collection("qrSessions")

    fun observeQrSessions(ownerId: String): Flow<List<QrCheckInSession>> = flow {
        if (ownerId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        emitAll(
            qrSessionsCollection(ownerId).snapshots().map { snap ->
                snap.documents.mapNotNull { doc ->
                    doc.toObject(
                        QrCheckInSession::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )?.copy(id = doc.id)
                }.sortedByDescending {
                    (it.updatedAt ?: it.createdAt)?.toDate()?.time ?: 0L
                }
            }.catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                emit(emptyList())
            }
        )
    }

    suspend fun createQrSession(
        ownerId: String,
        createdByName: String,
        createdByRole: String,
        targetClass: String,
        requireGps: Boolean,
        durationMinutes: Int = 120
    ): Result<QrCheckInSession> {
        var docPath = "users/$ownerId/qrSessions"
        return try {
            val uid = requireUserId()
            require(ownerId.isNotBlank()) { "Sekolah tidak valid." }
            val cleanTarget = if (targetClass.isBlank() || targetClass.equals("ALL", ignoreCase = true)) {
                "ALL"
            } else {
                QrAndGeoUtils.normalizeClassList(targetClass).take(240).ifBlank { "ALL" }
            }
            val dateKey = QrAndGeoUtils.todayDateKey()
            val token = QrAndGeoUtils.generateQrSessionToken(16)
            val expiresAtMs = System.currentTimeMillis() + (durationMinutes.coerceIn(5, 720) * 60_000L)
            val docRef = qrSessionsCollection(ownerId).document()
            docPath = docRef.path
            val payload = mapOf<String, Any>(
                "ownerId" to ownerId,
                "sessionId" to docRef.id,
                "token" to token,
                "createdByUid" to uid,
                "createdByName" to createdByName.trim().take(80).ifBlank { "Petugas" },
                "createdByRole" to createdByRole.trim().take(40).ifBlank { "Petugas" },
                "targetClass" to cleanTarget,
                "dateKey" to dateKey,
                "active" to true,
                "requireGps" to requireGps,
                "expiresAtMs" to expiresAtMs,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(
                QrCheckInSession(
                    id = docRef.id,
                    ownerId = ownerId,
                    sessionId = docRef.id,
                    token = token,
                    createdByUid = uid,
                    createdByName = payload["createdByName"] as String,
                    createdByRole = payload["createdByRole"] as String,
                    targetClass = cleanTarget,
                    dateKey = dateKey,
                    active = true,
                    requireGps = requireGps,
                    expiresAtMs = expiresAtMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateQrSession(
        ownerId: String,
        session: QrCheckInSession,
        newToken: String = session.token,
        targetClass: String = session.targetClass,
        requireGps: Boolean = session.requireGps,
        active: Boolean = session.active,
        expiresAtMs: Long = session.expiresAtMs
    ): Result<QrCheckInSession> {
        val sid = session.effectiveId
        var docPath = "users/$ownerId/qrSessions/$sid"
        return try {
            requireUserId()
            val cleanTarget = if (targetClass.isBlank() || targetClass.equals("ALL", ignoreCase = true)) {
                "ALL"
            } else {
                QrAndGeoUtils.normalizeClassList(targetClass).take(240).ifBlank { "ALL" }
            }
            val dateKey = QrAndGeoUtils.todayDateKey()
            qrSessionsCollection(ownerId).document(sid).update(
                mapOf(
                    "token" to newToken,
                    "targetClass" to cleanTarget,
                    "dateKey" to dateKey,
                    "active" to active,
                    "requireGps" to requireGps,
                    "expiresAtMs" to expiresAtMs,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(
                session.copy(
                    id = sid,
                    sessionId = sid,
                    token = newToken,
                    targetClass = cleanTarget,
                    dateKey = dateKey,
                    active = active,
                    requireGps = requireGps,
                    expiresAtMs = expiresAtMs
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun studentCheckInByQrSession(
        ownerId: String,
        student: Student,
        parsedQr: QrAndGeoUtils.ParsedCheckInQr,
        settings: SchoolSettings,
        locationState: DeviceLocationState
    ): Result<AttendanceRecord> {
        var docPath = "users/$ownerId/qrSessions/${parsedQr.sessionId}"
        return try {
            val uid = requireUserId()
            if (parsedQr.ownerId != ownerId) {
                return Result.failure(IllegalArgumentException("QR Code ini berasal dari sekolah yang berbeda."))
            }
            val sessionSnap = qrSessionsCollection(ownerId).document(parsedQr.sessionId).get().await()
            if (!sessionSnap.exists()) {
                return Result.failure(IllegalArgumentException("Sesi QR absensi tidak ditemukan atau sudah dihapus."))
            }
            val session = sessionSnap.toObject(QrCheckInSession::class.java)?.copy(id = sessionSnap.id)
                ?: return Result.failure(IllegalArgumentException("Data sesi QR tidak valid."))
            if (!session.active) {
                return Result.failure(IllegalArgumentException("Sesi QR absensi sudah ditutup oleh petugas."))
            }
            if (session.token != parsedQr.token) {
                return Result.failure(IllegalArgumentException("Kode QR sudah diperbarui oleh petugas. Scan QR terbaru di layar petugas."))
            }
            val today = QrAndGeoUtils.todayDateKey()
            if (session.dateKey != today) {
                return Result.failure(IllegalArgumentException("QR Code ini untuk tanggal ${session.dateKey}, bukan hari ini."))
            }
            if (session.isExpired()) {
                return Result.failure(IllegalArgumentException("Sesi QR absensi sudah kedaluwarsa. Minta petugas membuat QR baru."))
            }
            if (session.targetClass != "ALL" && !QrAndGeoUtils.matchesAssignedClass(session.targetClass, student.className)) {
                return Result.failure(IllegalArgumentException("QR Code ini khusus kelas ${QrAndGeoUtils.formatClassList(session.targetClass)}."))
            }
            if (session.requireGps && !locationState.withinRadius) {
                return Result.failure(IllegalArgumentException("Sesi ini mewajibkan kamu berada di dalam radius GPS sekolah (${settings.radiusInt()} m). Periksa lokasi GPS lalu coba lagi."))
            }

            // Duplicate check for today
            val existingTodaySnap = attendanceCollection(ownerId)
                .whereEqualTo("studentId", student.id)
                .get()
                .await()
            val already = existingTodaySnap.documents
                .mapNotNull { it.toObject(AttendanceRecord::class.java)?.copy(id = it.id) }
                .firstOrNull { it.dateKey == today }
            if (already != null) {
                return Result.failure(
                    IllegalStateException("Kamu sudah absen hari ini (${already.parsedStatus.label} pukul ${already.timeText}).")
                )
            }

            val timeText = QrAndGeoUtils.currentTimeText()
            val status = QrAndGeoUtils.computeAttendanceStatus(settings)
            val locVerified = locationState.withinRadius
            val method = if (locVerified) CheckInMethod.QR_MAP_FACE else CheckInMethod.QR
            val noteText = "Scan QR Petugas: ${session.createdByName} (${session.createdByRole})".take(200)
            val detId = "qr_${today}_${student.id}".replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            val docRef = attendanceCollection(ownerId).document(detId)
            docPath = docRef.path
            @Suppress("UNCHECKED_CAST")
            val payload = mutableMapOf<String, Any?>(
                "userId" to ownerId,
                "studentId" to student.id,
                "studentName" to student.name.trim().take(80),
                "studentNis" to student.nis.trim().take(30),
                "className" to student.className.trim().take(40),
                "dateKey" to today,
                "timeText" to timeText,
                "status" to status.name,
                "method" to method.name,
                "latitude" to locationState.latitude,
                "longitude" to locationState.longitude,
                "distanceMeters" to locationState.distanceToSchoolMeters?.coerceIn(0, 20000000),
                "locationVerified" to locVerified,
                "faceVerified" to false,
                "qrVerified" to true,
                "notes" to noteText,
                "recordedByUid" to uid,
                "recordedByName" to student.name.trim().take(80),
                "recordedByRole" to "Siswa (Scan QR)",
                "qrSessionId" to session.effectiveId,
                "qrSessionToken" to session.token,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(
                AttendanceRecord(
                    id = docRef.id,
                    userId = ownerId,
                    studentId = student.id,
                    studentName = student.name,
                    studentNis = student.nis,
                    className = student.className,
                    dateKey = today,
                    timeText = timeText,
                    status = status.name,
                    method = method.name,
                    locationVerified = locVerified,
                    qrVerified = true,
                    notes = noteText,
                    recordedByUid = uid,
                    recordedByName = student.name,
                    recordedByRole = "Siswa (Scan QR)",
                    qrSessionId = session.effectiveId,
                    qrSessionToken = session.token
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}



