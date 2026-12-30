package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.ActiveWorkspace
import com.example.data.AppMode
import com.example.data.AttendanceRecord
import com.example.data.AttendanceRepository
import com.example.data.AttendanceStatus
import com.example.data.CheckInMethod
import com.example.data.DeviceLocationState
import com.example.data.ExamSchedule
import com.example.data.InitialStudentData
import com.example.data.MessagePriority
import com.example.data.Officer
import com.example.data.OfficerSeedRow
import com.example.data.OfficerTitle
import com.example.data.QrCheckInSession
import com.example.data.SchoolMessage
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.StudentEmailSeedRow
import com.example.data.StudentSeedRow
import com.example.data.Subject
import com.example.data.Teacher
import com.example.data.TeacherRole
import com.example.data.TeacherSeedRow
import com.example.data.UiState
import com.example.data.UserPresence
import com.example.data.WorkspaceProfile
import com.example.util.QrAndGeoUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

@OptIn(ExperimentalCoroutinesApi::class)
class AttendanceViewModel(
    private val repository: AttendanceRepository,
    private val currentUserId: String,
    private val currentUserDisplayName: String = "Admin"
) : ViewModel() {

    private val workspaceProfileState: StateFlow<WorkspaceProfile?> =
        repository.observeWorkspaceProfile(currentUserId)
            .catch { error ->
                Log.w(TAG, "Error observing workspace profile", error)
                emit(null)
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = null
            )

    val activeWorkspace: StateFlow<ActiveWorkspace> =
        workspaceProfileState
            .map { profile ->
                if (profile != null && profile.activeOwnerId.isNotBlank() && profile.activeOwnerId != currentUserId) {
                    ActiveWorkspace(
                        ownerId = profile.activeOwnerId,
                        isOwner = false,
                        schoolCode = profile.schoolCode,
                        officerName = profile.officerName.ifBlank { currentUserDisplayName },
                        title = profile.parsedTitle,
                        assignedClass = profile.assignedClass?.ifBlank { null },
                        studentId = profile.studentId?.ifBlank { null },
                        studentNis = profile.studentNis?.ifBlank { null }
                    )
                } else {
                    ActiveWorkspace(
                        ownerId = currentUserId,
                        isOwner = true,
                        schoolCode = profile?.schoolCode.orEmpty(),
                        officerName = currentUserDisplayName,
                        title = OfficerTitle.ADMIN,
                        assignedClass = null
                    )
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = ActiveWorkspace(
                    ownerId = currentUserId,
                    isOwner = true,
                    schoolCode = "",
                    officerName = currentUserDisplayName,
                    title = OfficerTitle.ADMIN,
                    assignedClass = null
                )
            )

    private val workspaceRefreshEpoch = MutableStateFlow(0)

    private val ownerIdFlow = combine(activeWorkspace, workspaceRefreshEpoch) { ws, epoch ->
        ws.ownerId to epoch
    }
        .distinctUntilChanged()
        .map { it.first }

    private val workspaceKeyFlow = combine(activeWorkspace, workspaceRefreshEpoch) { ws, epoch ->
        Pair(Triple(ws.ownerId, ws.isStudentPortal, ws.studentId), epoch)
    }
        .distinctUntilChanged()
        .map { it.first }

    val settingsState: StateFlow<UiState<SchoolSettings>> =
        ownerIdFlow.flatMapLatest { ownerId ->
            repository.observeSchoolSettings(ownerId)
                .map<SchoolSettings, UiState<SchoolSettings>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing school settings", rootError)
                    emit(UiState.Error(rootError.message ?: "Gagal memuat pengaturan sekolah."))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val studentsState: StateFlow<UiState<List<Student>>> =
        workspaceKeyFlow.flatMapLatest { (ownerId, isStudent, _) ->
            if (isStudent) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeStudents(ownerId)
                    .map<List<Student>, UiState<List<Student>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing students", rootError)
                        emit(UiState.Error(rootError.message ?: "Gagal memuat daftar siswa."))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val teachersState: StateFlow<UiState<List<Teacher>>> =
        workspaceKeyFlow.flatMapLatest { (ownerId, isStudent, _) ->
            if (isStudent) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeTeachers(ownerId)
                    .map<List<Teacher>, UiState<List<Teacher>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing teachers", rootError)
                        emit(UiState.Error(rootError.message ?: "Gagal memuat data guru."))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val subjectsState: StateFlow<UiState<List<Subject>>> =
        ownerIdFlow.flatMapLatest { ownerId ->
            repository.observeSubjects(ownerId)
                .map<List<Subject>, UiState<List<Subject>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing subjects", rootError)
                    emit(UiState.Success(emptyList()))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val examSchedulesState: StateFlow<UiState<List<ExamSchedule>>> =
        ownerIdFlow.flatMapLatest { ownerId ->
            repository.observeExamSchedules(ownerId)
                .map<List<ExamSchedule>, UiState<List<ExamSchedule>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing exam schedules", rootError)
                    emit(UiState.Success(emptyList()))
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val officersState: StateFlow<UiState<List<Officer>>> =
        workspaceKeyFlow.flatMapLatest { (ownerId, isStudent, _) ->
            if (isStudent) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeOfficers(ownerId)
                    .map<List<Officer>, UiState<List<Officer>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        emit(UiState.Success(emptyList()))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val presenceState: StateFlow<List<UserPresence>> =
        ownerIdFlow.flatMapLatest { ownerId ->
            repository.observePresence(ownerId)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Error observing presence", error)
                    emit(emptyList())
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val messagesState: StateFlow<List<SchoolMessage>> =
        combine(activeWorkspace, workspaceRefreshEpoch) { ws, _ ->
            ws.ownerId to ws.canManageSchool
        }.distinctUntilChanged().flatMapLatest { (ownerId, isAdmin) ->
            repository.observeMessages(ownerId = ownerId, currentUid = currentUserId, isAdmin = isAdmin)
                .catch { error ->
                    if (error is CancellationException) throw error
                    Log.w(TAG, "Error observing messages", error)
                    emit(emptyList())
                }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val attendanceState: StateFlow<UiState<List<AttendanceRecord>>> =
        workspaceKeyFlow.flatMapLatest { (ownerId, isStudent, _) ->
            if (isStudent) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeAttendance(ownerId)
                    .map<List<AttendanceRecord>, UiState<List<AttendanceRecord>>> { UiState.Success(it) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing attendance", rootError)
                        emit(UiState.Error(rootError.message ?: "Gagal memuat riwayat absensi."))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val currentStudentUiState: StateFlow<UiState<Student?>> =
        workspaceKeyFlow.flatMapLatest { (ownerId, isStudent, studentId) ->
            when {
                !isStudent -> flowOf(UiState.Success(null))
                studentId.isNullOrBlank() -> flowOf(UiState.Error("ID siswa belum tertaut pada akun ini."))
                else -> repository.observeSingleStudent(ownerId, studentId)
                    .map<Student?, UiState<Student?>> { student -> UiState.Success(student) }
                    .catch { error ->
                        val firestoreError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (firestoreError == null && error is CancellationException) throw error
                        val rootError = firestoreError ?: error
                        Log.w(TAG, "Error observing own student profile", rootError)
                        val msg = if (firestoreError?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                            "Akses profil siswa ditolak (tautan akun mungkin direset oleh Admin atau belum sinkron)."
                        } else {
                            rootError.message ?: "Gagal memuat profil siswa."
                        }
                        emit(UiState.Error(msg))
                    }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val currentStudentState: StateFlow<Student?> =
        currentStudentUiState
            .map { (it as? UiState.Success)?.data }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = null
            )

    val currentStudentAttendanceState: StateFlow<List<AttendanceRecord>> =
        workspaceKeyFlow.flatMapLatest { (ownerId, isStudent, studentId) ->
            if (isStudent && !studentId.isNullOrBlank()) {
                repository.observeStudentAttendance(ownerId, studentId)
                    .catch { error ->
                        Log.w(TAG, "Error observing own student attendance", error)
                        emit(emptyList())
                    }
            } else {
                flowOf(emptyList())
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val customAvatarUrlState: StateFlow<String> =
        repository.observeUserAvatar(currentUserId)
            .catch { error ->
                Log.w(TAG, "Error observing avatar", error)
                emit("")
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.Eagerly,
                initialValue = ""
            )

    val qrSessionsState: StateFlow<List<QrCheckInSession>> =
        workspaceKeyFlow.flatMapLatest { (ownerId, isStudent, _) ->
            if (ownerId.isNotBlank() && !isStudent) {
                repository.observeQrSessions(ownerId)
            } else {
                flowOf(emptyList())
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    private val _appMode = MutableStateFlow(AppMode.ADMIN)
    val appMode: StateFlow<AppMode> = _appMode.asStateFlow()

    private val _selectedHomeroomClass = MutableStateFlow(InitialStudentData.distinctClasses.first())
    val selectedHomeroomClass: StateFlow<String> = _selectedHomeroomClass.asStateFlow()

    private val _locationState = MutableStateFlow(DeviceLocationState())
    val locationState: StateFlow<DeviceLocationState> = _locationState.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private var autoJoinAttempted = false
    private var selfHealStudentKey: String? = null

    private val _isResolvingRole = MutableStateFlow(true)
    val isResolvingRole: StateFlow<Boolean> = _isResolvingRole.asStateFlow()

    private val _needsSchoolAccess = MutableStateFlow(false)
    val needsSchoolAccess: StateFlow<Boolean> = _needsSchoolAccess.asStateFlow()

    private fun currentOwnerId(): String = activeWorkspace.value.ownerId
    private fun currentSchoolCode(): String = activeWorkspace.value.schoolCode
    private fun currentSchoolName(): String =
        (settingsState.value as? UiState.Success)?.data?.schoolName ?: "HadirKu"

    fun skipRoleResolution() {
        _isResolvingRole.value = false
    }

    fun markJoinedSchool() {
        _needsSchoolAccess.value = false
    }

    fun createOwnSchool(schoolName: String, onDone: () -> Unit = {}) {
        val cleanName = schoolName.trim().take(100)
        if (cleanName.length < 3) {
            _events.tryEmit("Nama sekolah minimal 3 karakter.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.saveSchoolSettings(
                settings = SchoolSettings(
                    userId = currentUserId,
                    schoolName = cleanName
                ),
                ownerId = currentUserId
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _needsSchoolAccess.value = false
                    _appMode.value = AppMode.ADMIN
                    workspaceRefreshEpoch.value += 1
                    _events.tryEmit("Sekolah \"$cleanName\" berhasil dibuat. Anda masuk sebagai Admin.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal membuat sekolah baru.")
                }
            )
        }
    }

    fun maybeSelfHealStudentLink(ownerId: String, studentId: String?) {
        val key = "${currentUserId}_${ownerId}_${studentId.orEmpty()}"
        if (selfHealStudentKey == key) return
        selfHealStudentKey = key
        tryAutoJoin(forceManual = true, isDismissed = false)
    }

    fun resetStudentSelfHeal() {
        selfHealStudentKey = null
    }

    fun tryAutoJoin(
        forceManual: Boolean = false,
        isDismissed: Boolean = false,
        onResult: (Boolean) -> Unit = {}
    ) {
        if (!forceManual && autoJoinAttempted) {
            _isResolvingRole.value = false
            onResult(false)
            return
        }
        autoJoinAttempted = true
        viewModelScope.launch {
            if (forceManual) _busy.value = true
            val joinedProfile = if (isDismissed && !forceManual) {
                null
            } else {
                val result = withTimeoutOrNull(12_000L) {
                    repository.autoJoinByRegisteredEmail(forceManualCheck = forceManual)
                }
                if (result == null) {
                    _events.tryEmit("Pengecekan undangan email terlalu lama. Silakan coba lagi atau cek menu Gabung Sekolah.")
                    null
                } else {
                    result.fold(
                        onSuccess = { it },
                        onFailure = { e ->
                            Log.w(TAG, "Auto-join failed", e)
                            _events.tryEmit(e.message ?: "Gagal memeriksa undangan email.")
                            null
                        }
                    )
                }
            }

            if (joinedProfile != null) {
                joinedProfile.assignedClass?.takeIf { it.isNotBlank() }?.let { cls ->
                    _selectedHomeroomClass.value = cls
                }
                _appMode.value = if (joinedProfile.parsedTitle.isAdmin) AppMode.ADMIN else AppMode.WALAS
                _needsSchoolAccess.value = false
                workspaceRefreshEpoch.value += 1
                if (forceManual) _busy.value = false
                _isResolvingRole.value = false
                _events.tryEmit("Terhubung otomatis sebagai ${joinedProfile.parsedTitle.label}: ${joinedProfile.officerName}")
                onResult(true)
                return@launch
            }

            // No new invite found: verify directly from Firestore to avoid initial StateFlow race
            val savedProfile = repository.fetchWorkspaceProfileOnce(currentUserId)
            val alreadyMember = savedProfile != null &&
                savedProfile.activeOwnerId.isNotBlank() &&
                savedProfile.activeOwnerId != currentUserId
            val hasOwn = if (alreadyMember) false else repository.hasOwnSchoolData(currentUserId)
            val hasAccess = alreadyMember || hasOwn
            _needsSchoolAccess.value = !hasAccess

            if (forceManual) _busy.value = false
            _isResolvingRole.value = false
            if (forceManual && !hasAccess) {
                _events.tryEmit("Email ini belum terdaftar di sekolah mana pun. Hubungi Admin sekolah Anda.")
            }
            onResult(hasAccess)
        }
    }

    fun setAppMode(mode: AppMode) {
        if (activeWorkspace.value.canManageSchool || mode == AppMode.WALAS) {
            _appMode.value = mode
        }
    }

    fun setHomeroomClass(className: String) {
        _selectedHomeroomClass.value = className
    }

    fun emitMessage(message: String) {
        _events.tryEmit(message)
    }

    fun updateLocationLoading(loading: Boolean) {
        _locationState.value = _locationState.value.copy(
            locating = loading,
            errorMessage = if (loading) null else _locationState.value.errorMessage
        )
    }

    fun updateDeviceLocation(
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float?,
        settings: SchoolSettings
    ) {
        val distance = QrAndGeoUtils.calculateDistanceMeters(
            latitude, longitude,
            settings.latitude, settings.longitude
        )
        _locationState.value = DeviceLocationState(
            latitude = latitude,
            longitude = longitude,
            accuracyMeters = accuracyMeters,
            distanceToSchoolMeters = distance,
            withinRadius = distance <= settings.radiusInt(),
            locating = false,
            errorMessage = null
        )
    }

    fun updateLocationError(message: String) {
        _locationState.value = _locationState.value.copy(
            locating = false,
            errorMessage = message
        )
    }

    fun recomputeDistanceForSettings(settings: SchoolSettings) {
        val cur = _locationState.value
        val lat = cur.latitude ?: return
        val lon = cur.longitude ?: return
        val distance = QrAndGeoUtils.calculateDistanceMeters(
            lat, lon, settings.latitude, settings.longitude
        )
        _locationState.value = cur.copy(
            distanceToSchoolMeters = distance,
            withinRadius = distance <= settings.radiusInt()
        )
    }

    fun ensureSchoolCode(schoolName: String) {
        val ws = activeWorkspace.value
        if (!ws.isOwner) return
        viewModelScope.launch {
            val result = repository.ensureSchoolCode(currentUserId, schoolName)
            result.onFailure { e ->
                _events.tryEmit(e.message ?: "Gagal menyiapkan Kode Sekolah.")
            }
        }
    }

    fun regenerateSchoolCode(schoolName: String) {
        val ws = activeWorkspace.value
        if (!ws.isOwner) return
        viewModelScope.launch {
            _busy.value = true
            val result = repository.regenerateSchoolCode(currentUserId, ws.schoolCode, schoolName)
            _busy.value = false
            result.fold(
                onSuccess = { newCode -> _events.tryEmit("Kode Sekolah baru: $newCode") },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal memperbarui Kode Sekolah.") }
            )
        }
    }

    fun joinSchool(code: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.joinSchoolByCode(code)
            _busy.value = false
            result.fold(
                onSuccess = { profile ->
                    profile.assignedClass?.takeIf { it.isNotBlank() }?.let { cls ->
                        _selectedHomeroomClass.value = cls
                    }
                    _appMode.value = if (profile.parsedTitle.isAdmin) AppMode.ADMIN else AppMode.WALAS
                    _needsSchoolAccess.value = false
                    _events.tryEmit("Terhubung sebagai ${profile.parsedTitle.label} (${profile.schoolCode}).")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal bergabung ke sekolah.")
                }
            )
        }
    }

    fun leaveSchool(onDone: () -> Unit = {}) {
        val ownerId = currentOwnerId()
        viewModelScope.launch {
            _busy.value = true
            val result = repository.leaveJoinedSchool(ownerId)
            val hasOwn = if (result.isSuccess) repository.hasOwnSchoolData(currentUserId) else false
            _busy.value = false
            result.fold(
                onSuccess = {
                    _appMode.value = AppMode.ADMIN
                    _needsSchoolAccess.value = !hasOwn
                    _events.tryEmit("Berhasil keluar dari sekolah bersama.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal keluar dari sekolah.")
                }
            )
        }
    }

    fun joinAsStudent(code: String, nipd: String, nisn: String, onDone: () -> Unit = {}) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.joinAsStudent(code, nipd, nisn)
            _busy.value = false
            result.fold(
                onSuccess = { profile ->
                    _needsSchoolAccess.value = false
                    _events.tryEmit("Selamat datang, ${profile.officerName}!")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menghubungkan akun siswa.")
                }
            )
        }
    }

    fun updateOwnStudentProfile(
        name: String,
        phone: String?,
        parentPhone: String?,
        address: String?,
        bio: String?,
        photoUrl: String? = null,
        onDone: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value
        val studentId = ws.studentId ?: return
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateStudentProfile(
                ownerId = ws.ownerId,
                studentId = studentId,
                name = name,
                phone = phone,
                parentPhone = parentPhone,
                address = address,
                bio = bio,
                photoUrl = photoUrl
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Profil berhasil diperbarui.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal memperbarui profil.")
                }
            )
        }
    }

    fun resetStudentAccountLink(student: Student) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.resetStudentAccountLink(student, currentOwnerId())
            _busy.value = false
            result.fold(
                onSuccess = { _events.tryEmit("Tautan akun ${student.name} direset.") },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal reset tautan akun.") }
            )
        }
    }

    fun setStudentAccountEmail(
        student: Student,
        rawEmail: String,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.setStudentAccountEmail(
                student = student,
                rawEmail = rawEmail,
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName(),
                ownerId = currentOwnerId()
            )
            _busy.value = false
            result.fold(
                onSuccess = { saved ->
                    if (saved.isBlank()) {
                        _events.tryEmit("Akun siswa ${student.name} berhasil diputuskan.")
                    } else {
                        _events.tryEmit("Akun ${student.name} diatur ke $saved (siap auto-login).")
                    }
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal mengatur akun siswa.")
                }
            )
        }
    }

    fun addOfficer(
        name: String,
        email: String,
        title: OfficerTitle,
        assignedClass: String?,
        studentId: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.addOfficer(
                name = name,
                email = email,
                title = title,
                assignedClass = assignedClass,
                studentId = studentId,
                ownerId = currentOwnerId(),
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName()
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Petugas \"$name\" (${title.label}) disimpan & siap auto-login.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menyimpan petugas.")
                }
            )
        }
    }

    fun bulkAddOfficers(rows: List<OfficerSeedRow>) {
        if (rows.isEmpty()) {
            _events.tryEmit("Tidak ada baris petugas valid di file CSV.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.bulkAddOfficers(
                rows = rows,
                ownerId = currentOwnerId(),
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName()
            )
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit("Berhasil mendaftarkan $count petugas (siap auto-login).")
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal impor data petugas.")
                }
            )
        }
    }

    fun toggleOfficerActive(officer: Officer) {
        viewModelScope.launch {
            _busy.value = true
            val next = !officer.active
            val result = repository.toggleOfficerActive(officer, next, currentOwnerId())
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit(
                        if (next) "Akses ${officer.name} diaktifkan."
                        else "Akses ${officer.name} dinonaktifkan."
                    )
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal mengubah status petugas.")
                }
            )
        }
    }

    fun deleteOfficer(officer: Officer) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteOfficer(officer, currentOwnerId())
            _busy.value = false
            result.fold(
                onSuccess = { _events.tryEmit("Petugas \"${officer.name}\" dihapus.") },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal menghapus petugas.") }
            )
        }
    }

    fun saveSchoolSettings(
        settings: SchoolSettings,
        onDone: () -> Unit = {}
    ) {
        val ownerId = currentOwnerId()
        viewModelScope.launch {
            _busy.value = true
            val result = repository.saveSchoolSettings(settings = settings, ownerId = ownerId)
            _busy.value = false
            result.fold(
                onSuccess = {
                    recomputeDistanceForSettings(settings.copy(userId = ownerId))
                    _events.tryEmit("Pengaturan sekolah disimpan.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menyimpan pengaturan sekolah.")
                }
            )
        }
    }

    fun saveSchoolSettings(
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
        onDone: () -> Unit = {}
    ) = saveSchoolSettings(
        settings = SchoolSettings(
            userId = currentOwnerId(),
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
        onDone = onDone
    )

    fun addStudent(
        nis: String,
        nisn: String?,
        name: String,
        className: String,
        qrCode: String,
        examRoom: String? = null,
        examNumber: String? = null,
        linkedEmail: String? = null,
        photoUrl: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.addStudent(
                nis = nis,
                nisn = nisn,
                name = name,
                className = className,
                qrCode = qrCode,
                examRoom = examRoom,
                examNumber = examNumber,
                linkedEmail = linkedEmail,
                photoUrl = photoUrl,
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName(),
                ownerId = currentOwnerId()
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Siswa \"$name\" berhasil ditambahkan.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menambahkan siswa.")
                }
            )
        }
    }

    fun updateStudent(
        student: Student,
        nis: String,
        nisn: String?,
        name: String,
        className: String,
        qrCode: String,
        examRoom: String? = null,
        examNumber: String? = null,
        linkedEmail: String? = null,
        photoUrl: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateStudent(
                studentId = student.id,
                nis = nis,
                nisn = nisn,
                name = name,
                className = className,
                qrCode = qrCode,
                faceEnrolled = student.faceEnrolled,
                examRoom = examRoom,
                examNumber = examNumber,
                linkedEmail = linkedEmail,
                previousLinkedEmail = student.linkedEmail,
                hasLinkedUid = !student.linkedUid.isNullOrBlank(),
                photoUrl = photoUrl,
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName(),
                ownerId = currentOwnerId()
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Data siswa diperbarui.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal memperbarui data siswa.")
                }
            )
        }
    }

    fun deleteStudent(student: Student) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteStudent(student.id, currentOwnerId())
            _busy.value = false
            result.fold(
                onSuccess = { _events.tryEmit("Siswa \"${student.name}\" dihapus.") },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal menghapus siswa.") }
            )
        }
    }

    fun loadInitialStudents() {
        importStudentsBatch(InitialStudentData.students, "data bawaan (${InitialStudentData.students.size} siswa)")
    }

    fun importStudentsBatch(rows: List<StudentSeedRow>, sourceLabel: String = "CSV") {
        if (rows.isEmpty()) {
            _events.tryEmit("Tidak ada baris siswa valid di $sourceLabel.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.importStudentsBatch(
                rows = rows,
                ownerId = currentOwnerId(),
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName()
            )
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit("Berhasil menyimpan $count siswa dari $sourceLabel.")
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal impor data siswa.")
                }
            )
        }
    }

    fun bulkPrelinkStudentEmails(rows: List<StudentEmailSeedRow>, students: List<Student>) {
        if (rows.isEmpty()) {
            _events.tryEmit("Tidak ada baris NIPD + email valid di file CSV.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.bulkPrelinkStudentEmails(
                rows = rows,
                students = students,
                ownerId = currentOwnerId(),
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName()
            )
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit("Berhasil menautkan $count email siswa (siap auto-login).")
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menautkan email siswa massal.")
                }
            )
        }
    }

    fun syncStudentEmailInvites(students: List<Student>) {
        val withEmail = students.filter { !it.linkedEmail.isNullOrBlank() }
        if (withEmail.isEmpty()) {
            _events.tryEmit("Belum ada siswa yang memiliki email terdaftar.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.syncStudentEmailInvites(
                students = withEmail,
                ownerId = currentOwnerId(),
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName()
            )
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit("Berhasil menyinkronkan $count undangan email siswa.")
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menyinkronkan undangan email siswa.")
                }
            )
        }
    }

    fun addTeacher(
        nip: String,
        name: String,
        role: TeacherRole,
        homeroomClass: String?,
        email: String?,
        subject: String? = null,
        phone: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.addTeacher(
                nip = nip,
                name = name,
                role = role,
                homeroomClass = homeroomClass,
                email = email,
                ownerId = currentOwnerId(),
                subject = subject,
                phone = phone,
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName()
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val hasEmail = !email.isNullOrBlank() && email.contains("@")
                    _events.tryEmit(
                        if (hasEmail) "Guru \"$name\" ditambahkan & siap login."
                        else "Guru \"$name\" ditambahkan."
                    )
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menambahkan guru.")
                }
            )
        }
    }

    fun updateTeacher(
        teacher: Teacher,
        nip: String,
        name: String,
        role: TeacherRole,
        homeroomClass: String?,
        email: String?,
        subject: String? = null,
        phone: String? = null,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateTeacher(
                teacherId = teacher.id,
                nip = nip,
                name = name,
                role = role,
                homeroomClass = homeroomClass,
                email = email,
                ownerId = currentOwnerId(),
                subject = subject,
                phone = phone,
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName()
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val hasEmail = !email.isNullOrBlank() && email.contains("@")
                    _events.tryEmit(
                        if (hasEmail) "Data guru diperbarui & akun login disinkronkan."
                        else "Data guru diperbarui."
                    )
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal memperbarui data guru.")
                }
            )
        }
    }

    fun deleteTeacher(teacher: Teacher) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteTeacher(teacher.id, currentOwnerId())
            _busy.value = false
            result.fold(
                onSuccess = { _events.tryEmit("Guru \"${teacher.name}\" dihapus.") },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal menghapus guru.") }
            )
        }
    }

    fun saveSubject(
        existingId: String?,
        code: String,
        name: String,
        className: String?,
        teacherName: String?,
        kkm: Int,
        notes: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.saveSubject(
                existingId = existingId,
                code = code,
                name = name,
                className = className,
                teacherName = teacherName,
                kkm = kkm,
                notes = notes,
                ownerId = currentOwnerId()
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Mata pelajaran \"$name\" disimpan.")
                    onDone()
                },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal menyimpan mata pelajaran.") }
            )
        }
    }

    fun deleteSubject(subject: Subject) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteSubject(subject.id, currentOwnerId())
            _busy.value = false
            result.fold(
                onSuccess = { _events.tryEmit("Mata pelajaran \"${subject.name}\" dihapus.") },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal menghapus mata pelajaran.") }
            )
        }
    }

    fun saveExamSchedule(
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
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.saveExamSchedule(
                existingId = existingId,
                examTitle = examTitle,
                subjectCode = subjectCode,
                subjectName = subjectName,
                className = className,
                dateKey = dateKey,
                startTime = startTime,
                endTime = endTime,
                room = room,
                proctorName = proctorName,
                notes = notes,
                ownerId = currentOwnerId()
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Jadwal ujian \"$subjectName\" disimpan.")
                    onDone()
                },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal menyimpan jadwal ujian.") }
            )
        }
    }

    fun deleteExamSchedule(schedule: ExamSchedule) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteExamSchedule(schedule.id, currentOwnerId())
            _busy.value = false
            result.fold(
                onSuccess = { _events.tryEmit("Jadwal ujian \"${schedule.subjectName}\" dihapus.") },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal menghapus jadwal ujian.") }
            )
        }
    }

    fun importTeachersBatch(rows: List<TeacherSeedRow>) {
        if (rows.isEmpty()) {
            _events.tryEmit("Tidak ada baris guru valid di file CSV.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.importTeachersBatch(
                rows = rows,
                ownerId = currentOwnerId(),
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName()
            )
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit("Berhasil mengimpor $count data guru & akun email disinkronkan.")
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal impor data guru.")
                }
            )
        }
    }

    fun syncTeacherEmailInvites(teachers: List<Teacher>) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.syncTeacherEmailInvites(
                teachers = teachers,
                ownerId = currentOwnerId(),
                schoolCode = currentSchoolCode(),
                schoolName = currentSchoolName()
            )
            _busy.value = false
            result.fold(
                onSuccess = { (synced, skipped) ->
                    _events.tryEmit("Sinkron selesai: $synced akun guru siap login ($skipped dilewati).")
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menyinkronkan akun guru.")
                }
            )
        }
    }

    fun recordAttendance(
        student: Student,
        status: AttendanceStatus,
        method: CheckInMethod,
        qrVerified: Boolean,
        locationVerified: Boolean,
        faceVerified: Boolean,
        notes: String? = null,
        pklShiftId: String? = null,
        pklShiftName: String? = null,
        attendanceType: String? = null,
        onDone: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value
        viewModelScope.launch {
            _busy.value = true
            val loc = _locationState.value
            val result = repository.recordAttendance(
                student = student,
                dateKey = QrAndGeoUtils.todayDateKey(),
                timeText = QrAndGeoUtils.currentTimeText(),
                status = status,
                method = method,
                latitude = loc.latitude,
                longitude = loc.longitude,
                distanceMeters = loc.distanceToSchoolMeters,
                locationVerified = locationVerified,
                faceVerified = faceVerified,
                qrVerified = qrVerified,
                notes = notes,
                ownerId = ws.ownerId,
                recordedByName = ws.officerName,
                recordedByRole = ws.title.label,
                pklShiftId = pklShiftId,
                pklShiftName = pklShiftName,
                attendanceType = attendanceType
            )
            if (result.isSuccess && faceVerified && !student.faceEnrolled && ws.canManageSchool) {
                repository.setFaceEnrolled(student.id, true, ws.ownerId)
            }
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Absensi ${student.name} tercatat (${status.label}).")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menyimpan absensi.")
                }
            )
        }
    }

    fun recordKioskAttendance(
        student: Student,
        status: AttendanceStatus,
        locationVerified: Boolean,
        onResult: (ok: Boolean, message: String?) -> Unit
    ) {
        val ws = activeWorkspace.value
        val loc = _locationState.value
        viewModelScope.launch {
            val result = repository.recordAttendance(
                student = student,
                dateKey = QrAndGeoUtils.todayDateKey(),
                timeText = QrAndGeoUtils.currentTimeText(),
                status = status,
                method = QrAndGeoUtils.computeMethod(qr = true, location = locationVerified, face = false),
                latitude = loc.latitude,
                longitude = loc.longitude,
                distanceMeters = loc.distanceToSchoolMeters,
                locationVerified = locationVerified,
                faceVerified = false,
                qrVerified = true,
                notes = "Mode Kios",
                ownerId = ws.ownerId,
                recordedByName = ws.officerName,
                recordedByRole = ws.title.label
            )
            result.fold(
                onSuccess = { onResult(true, null) },
                onFailure = { e -> onResult(false, e.message ?: "Gagal menyimpan absensi.") }
            )
        }
    }

    fun deleteAttendance(record: AttendanceRecord) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteAttendance(record.id, currentOwnerId())
            _busy.value = false
            result.fold(
                onSuccess = { _events.tryEmit("Riwayat absensi dihapus.") },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal menghapus riwayat.") }
            )
        }
    }

    fun updateAttendance(
        record: AttendanceRecord,
        dateKey: String,
        timeText: String,
        status: AttendanceStatus,
        notes: String?,
        onDone: () -> Unit = {}
    ) {
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateAttendance(
                recordId = record.id,
                dateKey = dateKey,
                timeText = timeText,
                status = status,
                notes = notes,
                ownerId = currentOwnerId()
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Riwayat ${record.studentName} diperbarui.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal memperbarui absensi.")
                }
            )
        }
    }

    fun deleteAttendanceBatch(recordsToDelete: List<AttendanceRecord>) {
        if (recordsToDelete.isEmpty()) return
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteAttendanceBatch(
                recordIds = recordsToDelete.map { it.id },
                ownerId = currentOwnerId()
            )
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit("$count catatan absensi berhasil dihapus.")
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menghapus riwayat massal.")
                }
            )
        }
    }

    fun bulkRecordAttendance(
        targetStudents: List<Student>,
        existingRecords: List<AttendanceRecord>,
        dateKey: String,
        timeText: String,
        status: AttendanceStatus,
        notes: String?,
        onDone: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value
        if (targetStudents.isEmpty()) {
            _events.tryEmit("Pilih minimal 1 siswa.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val finalNotes = notes?.trim()?.takeIf { it.isNotEmpty() } ?: "Dicatat manual oleh ${ws.title.label}"
            val result = repository.bulkRecordAttendance(
                students = targetStudents,
                existingRecords = existingRecords,
                dateKey = dateKey,
                timeText = timeText,
                status = status,
                notes = finalNotes,
                ownerId = ws.ownerId,
                recordedByName = ws.officerName,
                recordedByRole = ws.title.label,
                allowedClass = if (!ws.canManageSchool && !ws.assignedClass.isNullOrBlank()) ws.assignedClass else null,
                canUpdateOthers = ws.canManageSchool || ws.title.isWalas
            )
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit("Absen manual berhasil disimpan untuk $count siswa (${status.label}).")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menyimpan absen manual.")
                }
            )
        }
    }

    fun bulkRecordAttendanceWithStatuses(
        targetStudents: List<Student>,
        statusByStudentId: Map<String, AttendanceStatus>,
        existingRecords: List<AttendanceRecord>,
        dateKey: String,
        timeText: String,
        notes: String?,
        onlyUnchecked: Boolean = true,
        onDone: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value
        if (targetStudents.isEmpty()) {
            _events.tryEmit("Pilih minimal 1 status H/S/I/A pada siswa.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val finalNotes = notes?.trim()?.takeIf { it.isNotEmpty() } ?: "Dicatat manual oleh ${ws.title.label}"
            val result = repository.bulkRecordAttendance(
                students = targetStudents,
                existingRecords = existingRecords,
                dateKey = dateKey,
                timeText = timeText,
                status = AttendanceStatus.HADIR,
                notes = finalNotes,
                ownerId = ws.ownerId,
                recordedByName = ws.officerName,
                recordedByRole = ws.title.label,
                allowedClass = if (!ws.canManageSchool && !ws.assignedClass.isNullOrBlank()) ws.assignedClass else null,
                canUpdateOthers = ws.canManageSchool || ws.title.isWalas,
                statusByStudentId = statusByStudentId,
                onlyUnchecked = onlyUnchecked
            )
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    val h = targetStudents.count { statusByStudentId[it.id] == AttendanceStatus.HADIR }
                    val s = targetStudents.count { statusByStudentId[it.id] == AttendanceStatus.SAKIT }
                    val i = targetStudents.count { statusByStudentId[it.id] == AttendanceStatus.IZIN }
                    val a = targetStudents.count { statusByStudentId[it.id] == AttendanceStatus.ALPA }
                    _events.tryEmit("Absen tersimpan untuk $count siswa (H:$h S:$s I:$i A:$a).")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menyimpan absen manual.")
                }
            )
        }
    }

    fun bulkAssignExamRoom(
        targetStudents: List<Student>,
        room: String,
        onDone: () -> Unit = {}
    ) {
        if (targetStudents.isEmpty()) {
            _events.tryEmit("Tidak ada siswa yang dipilih.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.bulkAssignExamRoom(
                students = targetStudents,
                room = room,
                ownerId = currentOwnerId()
            )
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    val label = if (room.trim().isEmpty()) "dikosongkan" else "diatur ke ${room.trim()}"
                    _events.tryEmit("Ruang ujian $count siswa berhasil $label.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal mengatur ruang ujian massal.")
                }
            )
        }
    }

    fun bulkDistributeExamRooms(
        assignments: Map<String, String>,
        summary: String,
        onDone: () -> Unit = {}
    ) {
        if (assignments.isEmpty()) {
            _events.tryEmit("Tidak ada siswa untuk dibagi ruang.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.bulkAssignExamRoomMap(
                assignments = assignments,
                ownerId = currentOwnerId()
            )
            _busy.value = false
            result.fold(
                onSuccess = { count ->
                    _events.tryEmit(summary.ifBlank { "Ruang ujian berhasil dibagi otomatis untuk $count siswa." })
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal membagi ruang ujian otomatis.")
                }
            )
        }
    }

    fun recordLoginPresence(email: String, overrideDisplayName: String? = null, fallbackPhotoUrl: String? = null) {
        val ws = activeWorkspace.value
        val name = overrideDisplayName?.takeIf { it.isNotBlank() } ?: ws.officerName.ifBlank { currentUserDisplayName }
        val photo = customAvatarUrlState.value.ifBlank { fallbackPhotoUrl.orEmpty() }.ifBlank { null }
        viewModelScope.launch {
            repository.upsertPresenceLogin(
                ownerId = ws.ownerId,
                displayName = name,
                email = email,
                title = ws.title,
                assignedClass = ws.assignedClass,
                photoUrl = photo
            )
        }
    }

    fun heartbeatPresence(email: String, overrideDisplayName: String? = null, fallbackPhotoUrl: String? = null) {
        val ws = activeWorkspace.value
        val name = overrideDisplayName?.takeIf { it.isNotBlank() } ?: ws.officerName.ifBlank { currentUserDisplayName }
        val photo = customAvatarUrlState.value.ifBlank { fallbackPhotoUrl.orEmpty() }.ifBlank { null }
        viewModelScope.launch {
            repository.heartbeatPresence(
                ownerId = ws.ownerId,
                displayName = name,
                email = email,
                title = ws.title,
                assignedClass = ws.assignedClass,
                photoUrl = photo
            )
        }
    }

    suspend fun markPresenceOfflineNow() {
        val ws = activeWorkspace.value
        repository.markPresenceOffline(ws.ownerId)
    }

    fun sendSchoolMessage(
        recipientUid: String,
        recipientName: String,
        recipientTitle: String? = null,
        recipientClass: String? = null,
        title: String,
        body: String,
        priority: MessagePriority = MessagePriority.NORMAL,
        allowReply: Boolean = true,
        onDone: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value
        if (!ws.canManageSchool) {
            _events.tryEmit("Hanya Admin yang dapat mengirim pesan.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.sendSchoolMessage(
                ownerId = ws.ownerId,
                senderName = ws.officerName.ifBlank { currentUserDisplayName },
                senderRole = ws.title.label,
                recipientUid = recipientUid,
                recipientName = recipientName,
                recipientTitle = recipientTitle,
                recipientClass = recipientClass,
                title = title,
                body = body,
                priority = priority,
                allowReply = allowReply
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    val label = if (recipientUid == SchoolMessage.BROADCAST_UID) "semua pengguna" else recipientName
                    _events.tryEmit("Pesan berhasil dikirim ke $label.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal mengirim pesan.")
                }
            )
        }
    }

    fun replyToMessage(
        parent: SchoolMessage,
        body: String,
        priority: MessagePriority = MessagePriority.NORMAL,
        onDone: () -> Unit = {}
    ) {
        val ws = activeWorkspace.value
        val myUid = currentUserId
        if (myUid.isBlank()) {
            _events.tryEmit("Silakan masuk terlebih dahulu.")
            return
        }
        if (parent.id.isBlank() || parent.senderUid.isBlank()) {
            _events.tryEmit("Pesan asal tidak valid untuk dibalas.")
            return
        }
        if (parent.senderUid == myUid) {
            _events.tryEmit("Tidak dapat membalas pesan sendiri.")
            return
        }
        if (!parent.allowReply) {
            _events.tryEmit("Pesan ini bersifat pemberitahuan dan tidak dapat dibalas.")
            return
        }
        val cleanBody = body.trim()
        if (cleanBody.isEmpty()) {
            _events.tryEmit("Isi balasan tidak boleh kosong.")
            return
        }
        val isStudent = ws.isStudentPortal || ws.title.isStudent
        val senderName = ws.officerName.ifBlank { currentUserDisplayName }
        val senderRole = if (isStudent) "Siswa" else ws.title.label
        val senderClass = ws.assignedClass
        val rawTitle = parent.title.trim().ifBlank { "Pesan" }
        val replyTitle = (if (rawTitle.startsWith("Re:", ignoreCase = true)) rawTitle else "Re: $rawTitle").take(100)
        val recipientClass = if (!parent.senderClass.isNullOrBlank()) parent.senderClass else null

        viewModelScope.launch {
            _busy.value = true
            val result = repository.sendSchoolMessage(
                ownerId = ws.ownerId,
                senderName = senderName.ifBlank { "Pengguna" },
                senderRole = senderRole,
                senderClass = senderClass,
                recipientUid = parent.senderUid,
                recipientName = parent.senderName.ifBlank { "Pengguna" },
                recipientTitle = parent.senderRole,
                recipientClass = recipientClass,
                replyToMessageId = parent.id,
                replyToTitle = rawTitle.take(100),
                title = replyTitle,
                body = cleanBody,
                priority = priority,
                allowReply = true
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    if (!parent.isReadBy(myUid)) {
                        repository.markMessageRead(ws.ownerId, parent.id)
                    }
                    _events.tryEmit("Balasan terkirim ke ${parent.senderName.ifBlank { "pengirim" }}.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal mengirim balasan.")
                }
            )
        }
    }

    fun markMessageRead(message: SchoolMessage) {
        if (message.id.isBlank() || message.senderUid == currentUserId || message.isReadBy(currentUserId)) return
        viewModelScope.launch {
            repository.markMessageRead(activeWorkspace.value.ownerId, message.id)
        }
    }

    fun markAllMessagesRead(messages: List<SchoolMessage>) {
        val unreadIds = messages
            .filter {
                (it.isBroadcast || it.recipientUid == currentUserId) &&
                    it.senderUid != currentUserId &&
                    !it.isReadBy(currentUserId)
            }
            .map { it.id }
        if (unreadIds.isEmpty()) return
        viewModelScope.launch {
            val result = repository.markAllMessagesRead(activeWorkspace.value.ownerId, unreadIds)
            result.onSuccess { count ->
                if (count > 0) _events.tryEmit("$count pesan ditandai sudah dibaca.")
            }
        }
    }

    fun deleteSchoolMessage(message: SchoolMessage) {
        val ws = activeWorkspace.value
        if (!ws.canManageSchool) return
        viewModelScope.launch {
            _busy.value = true
            val result = repository.deleteSchoolMessage(ws.ownerId, message.id)
            _busy.value = false
            result.fold(
                onSuccess = { _events.tryEmit("Pesan dihapus.") },
                onFailure = { e -> _events.tryEmit(e.message ?: "Gagal menghapus pesan.") }
            )
        }
    }

    fun restoreSchoolBackup(
        backup: com.example.util.SchoolBackupData,
        includeSettings: Boolean,
        includeAttendance: Boolean,
        onDone: (com.example.util.BackupRestoreSummary) -> Unit = {}
    ) {
        val ws = activeWorkspace.value
        if (!ws.canManageSchool) {
            _events.tryEmit("Hanya Admin yang dapat memulihkan atau memperbarui data dari backup.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.restoreSchoolBackup(
                ownerId = ws.ownerId,
                backup = backup,
                includeSettings = includeSettings,
                includeAttendance = includeAttendance
            )
            _busy.value = false
            result.fold(
                onSuccess = { sum ->
                    val parts = buildList {
                        if (sum.settingsUpdated) add("pengaturan")
                        if (sum.studentsCount > 0) add("${sum.studentsCount} siswa")
                        if (sum.teachersCount > 0) add("${sum.teachersCount} guru")
                        if (sum.subjectsCount > 0) add("${sum.subjectsCount} mapel")
                        if (sum.examsCount > 0) add("${sum.examsCount} ujian")
                        if (sum.officersCount > 0) add("${sum.officersCount} petugas")
                        if (sum.attendanceCount > 0) add("${sum.attendanceCount} absensi")
                    }
                    val skipNote = if (sum.skippedCount > 0) " (${sum.skippedCount} dilewati)" else ""
                    val msg = if (parts.isEmpty()) "Tidak ada data baru untuk diperbarui$skipNote."
                    else "Update backup selesai: ${parts.joinToString(", ")}$skipNote."
                    _events.tryEmit(msg)
                    workspaceRefreshEpoch.value += 1
                    onDone(sum)
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal memperbarui data dari file backup.")
                }
            )
        }
    }

    fun refreshWorkspaceData() {
        workspaceRefreshEpoch.value += 1
        _events.tryEmit("Data sekolah disegarkan dari server.")
    }

    fun saveStaffProfilePhoto(photoUrl: String, onDone: () -> Unit = {}) {
        val ws = activeWorkspace.value
        viewModelScope.launch {
            _busy.value = true
            val result = repository.saveUserAvatar(
                photoUrl = photoUrl,
                ownerIdForPresenceSync = if (!ws.isStudentPortal) ws.ownerId else null
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit(if (photoUrl.isBlank()) "Foto profil dihapus." else "Foto profil berhasil diperbarui.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menyimpan foto profil.")
                }
            )
        }
    }

    fun createQrSession(
        targetClass: String,
        requireGps: Boolean,
        durationMinutes: Int = 120,
        onDone: (QrCheckInSession) -> Unit = {}
    ) {
        val ws = activeWorkspace.value
        if (ws.isStudentPortal) {
            _events.tryEmit("Hanya Admin, Walas, atau Petugas yang dapat membuat QR absensi.")
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val effectiveTarget = if (ws.isClassScopedOfficer && !ws.assignedClass.isNullOrBlank()) {
                if (targetClass.equals("ALL", ignoreCase = true) || !QrAndGeoUtils.matchesAssignedClass(ws.assignedClass, targetClass)) {
                    ws.assignedClass
                } else {
                    targetClass
                }
            } else {
                targetClass
            }
            val result = repository.createQrSession(
                ownerId = ws.ownerId,
                createdByName = ws.officerName.ifBlank { currentUserDisplayName },
                createdByRole = ws.title.label,
                targetClass = effectiveTarget,
                requireGps = requireGps,
                durationMinutes = durationMinutes
            )
            _busy.value = false
            result.fold(
                onSuccess = { session ->
                    _events.tryEmit("QR Absensi siap ditampilkan untuk di-scan siswa.")
                    onDone(session)
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal membuat sesi QR absensi.")
                }
            )
        }
    }

    fun rotateQrSession(session: QrCheckInSession, durationMinutes: Int = 120, onDone: (QrCheckInSession) -> Unit = {}) {
        val ws = activeWorkspace.value
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateQrSession(
                ownerId = ws.ownerId,
                session = session,
                newToken = QrAndGeoUtils.generateQrSessionToken(16),
                active = true,
                expiresAtMs = System.currentTimeMillis() + (durationMinutes.coerceIn(5, 720) * 60_000L)
            )
            _busy.value = false
            result.fold(
                onSuccess = { updated ->
                    _events.tryEmit("Kode QR berhasil diperbarui.")
                    onDone(updated)
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal memperbarui kode QR.")
                }
            )
        }
    }

    fun updateQrSessionOptions(
        session: QrCheckInSession,
        targetClass: String,
        requireGps: Boolean,
        durationMinutes: Int = 120,
        onDone: (QrCheckInSession) -> Unit = {}
    ) {
        val ws = activeWorkspace.value
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateQrSession(
                ownerId = ws.ownerId,
                session = session,
                targetClass = targetClass,
                requireGps = requireGps,
                active = true,
                expiresAtMs = System.currentTimeMillis() + (durationMinutes.coerceIn(5, 720) * 60_000L)
            )
            _busy.value = false
            result.fold(
                onSuccess = { updated ->
                    onDone(updated)
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal mengubah pengaturan sesi QR.")
                }
            )
        }
    }

    fun closeQrSession(session: QrCheckInSession, onDone: () -> Unit = {}) {
        val ws = activeWorkspace.value
        viewModelScope.launch {
            _busy.value = true
            val result = repository.updateQrSession(
                ownerId = ws.ownerId,
                session = session,
                active = false
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Sesi QR absensi ditutup.")
                    onDone()
                },
                onFailure = { e ->
                    _events.tryEmit(e.message ?: "Gagal menutup sesi QR.")
                }
            )
        }
    }

    fun studentScanQrSession(
        rawQr: String,
        student: Student,
        settings: SchoolSettings,
        locationState: DeviceLocationState,
        onResult: (Result<AttendanceRecord>) -> Unit
    ) {
        val ws = activeWorkspace.value
        val parsed = QrAndGeoUtils.parseCheckInQrPayload(rawQr)
        if (parsed == null) {
            onResult(Result.failure(IllegalArgumentException("Format QR tidak dikenali. Pastikan scan QR Absensi dari layar petugas.")))
            return
        }
        viewModelScope.launch {
            _busy.value = true
            val result = repository.studentCheckInByQrSession(
                ownerId = ws.ownerId,
                student = student,
                parsedQr = parsed,
                settings = settings,
                locationState = locationState
            )
            _busy.value = false
            result.fold(
                onSuccess = { rec ->
                    _events.tryEmit("Absensi berhasil: ${rec.parsedStatus.label} pukul ${rec.timeText}.")
                    onResult(Result.success(rec))
                },
                onFailure = { e ->
                    val msg = e.message ?: "Gagal mencatat absensi dari QR."
                    _events.tryEmit(msg)
                    onResult(Result.failure(e))
                }
            )
        }
    }

    fun studentSelfCheckInPkl(
        student: Student,
        shift: com.example.data.PklShift,
        locationState: DeviceLocationState,
        notes: String?,
        onDone: (Result<AttendanceStatus>) -> Unit = {}
    ) {
        val ws = activeWorkspace.value
        val status = com.example.util.PklScheduleUtils.computePklStatus(shift)
        val locOk = locationState.withinRadius
        val noteClean = buildString {
            append("PKL ${shift.name} (${shift.startTime}–${shift.endTime})")
            val extra = notes?.trim().orEmpty()
            if (extra.isNotBlank()) append(" • $extra")
        }.take(200)
        viewModelScope.launch {
            _busy.value = true
            val result = repository.recordAttendance(
                student = student,
                dateKey = QrAndGeoUtils.todayDateKey(),
                timeText = QrAndGeoUtils.currentTimeText(),
                status = status,
                method = if (locOk) CheckInMethod.MAP else CheckInMethod.MANUAL,
                latitude = locationState.latitude,
                longitude = locationState.longitude,
                distanceMeters = locationState.distanceToSchoolMeters,
                locationVerified = locOk,
                faceVerified = false,
                qrVerified = false,
                notes = noteClean,
                ownerId = ws.ownerId,
                recordedByName = student.name,
                recordedByRole = "SISWA",
                pklShiftId = shift.id.ifBlank { com.example.util.PklScheduleUtils.sanitizeShiftId(shift.name) },
                pklShiftName = shift.name.take(60),
                attendanceType = "PKL"
            )
            _busy.value = false
            result.fold(
                onSuccess = {
                    _events.tryEmit("Absensi PKL ${shift.name} tercatat (${status.label}).")
                    onDone(Result.success(status))
                },
                onFailure = { e ->
                    val msg = e.message ?: "Gagal menyimpan absensi PKL."
                    _events.tryEmit(msg)
                    onDone(Result.failure(e))
                }
            )
        }
    }

    private companion object {
        const val TAG = "AttendanceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
