package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOut
import com.example.data.AppMode
import com.example.data.AttendanceRepository
import com.example.data.CheckInMethod
import com.example.data.SchoolSettings
import com.example.data.UiState
import com.example.ui.AttendanceViewModel
import com.example.ui.screens.AdminScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CheckInScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.JoinSchoolDialog
import com.example.ui.screens.KioskScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudentExamCardTab
import com.example.ui.screens.StudentHomeTab
import com.example.ui.screens.StudentProfileTab
import com.example.ui.screens.StudentQrTab
import com.example.ui.screens.UnregisteredAccountScreen
import com.example.ui.screens.WalasScreen
import com.example.data.SchoolMessage
import com.example.data.UserPresence
import com.example.ui.components.ComposeMessageDialog
import com.example.ui.components.InboxDialog
import com.example.ui.components.OnlinePresenceDialog
import com.example.ui.components.ShowQrSessionDialog
import com.example.ui.components.StudentPklCheckInDialog
import com.example.ui.components.StudentScanQrDialog
import com.example.ui.components.ReplyMessageDialog
import com.example.ui.theme.HadirKuTheme
import com.example.util.LocationHelper
import com.example.util.QrAndGeoUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.config.Configuration

private data class NavDestination(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val osmConfig = Configuration.getInstance()
        osmConfig.load(applicationContext, getSharedPreferences("osmdroid", MODE_PRIVATE))
        osmConfig.userAgentValue = packageName

        setContent {
            HadirKuTheme {
                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.fillMaxSize()
                ) {
                    AppContent()
                }
            }
        }
    }
}

@Composable
private fun AppContent() {
    val appContext = LocalContext.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = {
            val signedInUid = Firebase.auth.currentUser?.uid.orEmpty()
            if (signedInUid.isNotBlank()) {
                QrAndGeoUtils.saveAutoJoinDismissed(appContext, signedInUid, false)
            }
            currentUser = Firebase.auth.currentUser
        })
    } else {
        key(user.uid) {
            AuthenticatedShell(
                currentUserId = user.uid,
                userName = user.displayName ?: user.email?.substringBefore("@") ?: "Guru",
                userEmail = user.email ?: "",
                userPhotoUrl = user.photoUrl?.toString()
            )
        }
    }
}

@Composable
private fun AuthenticatedShell(
    currentUserId: String,
    userName: String,
    userEmail: String,
    userPhotoUrl: String?
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AttendanceViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                AttendanceViewModel(AttendanceRepository(db), currentUserId, userName)
            }
        }
    )

    val workspace by viewModel.activeWorkspace.collectAsStateWithLifecycle()
    val settingsState by viewModel.settingsState.collectAsStateWithLifecycle()
    val studentsState by viewModel.studentsState.collectAsStateWithLifecycle()
    val teachersState by viewModel.teachersState.collectAsStateWithLifecycle()
    val officersState by viewModel.officersState.collectAsStateWithLifecycle()
    val subjectsState by viewModel.subjectsState.collectAsStateWithLifecycle()
    val examSchedulesState by viewModel.examSchedulesState.collectAsStateWithLifecycle()
    val attendanceState by viewModel.attendanceState.collectAsStateWithLifecycle()
    val currentStudentUiState by viewModel.currentStudentUiState.collectAsStateWithLifecycle()
    val currentStudent = (currentStudentUiState as? UiState.Success)?.data
    val currentStudentRecords by viewModel.currentStudentAttendanceState.collectAsStateWithLifecycle()
    val locationState by viewModel.locationState.collectAsStateWithLifecycle()
    val appMode by viewModel.appMode.collectAsStateWithLifecycle()
    val homeroomClass by viewModel.selectedHomeroomClass.collectAsStateWithLifecycle()
    val isBusy by viewModel.busy.collectAsStateWithLifecycle()
    val isResolvingRole by viewModel.isResolvingRole.collectAsStateWithLifecycle()
    val needsSchoolAccess by viewModel.needsSchoolAccess.collectAsStateWithLifecycle()
    val presences by viewModel.presenceState.collectAsStateWithLifecycle()
    val messages by viewModel.messagesState.collectAsStateWithLifecycle()
    val customAvatarUrl by viewModel.customAvatarUrlState.collectAsStateWithLifecycle()
    val qrSessions by viewModel.qrSessionsState.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var selectedTab by remember { mutableIntStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    var showJoinDialog by remember { mutableStateOf(false) }
    var showKiosk by remember { mutableStateOf(false) }
    var showQrSessionDialog by remember { mutableStateOf(false) }
    var showStudentScanQrDialog by remember { mutableStateOf(false) }
    var showStudentPklDialog by remember { mutableStateOf(false) }
    var showPresenceDialog by remember { mutableStateOf(false) }
    var showInboxDialog by remember { mutableStateOf(false) }
    var showComposeDialog by remember { mutableStateOf(false) }
    var composeTarget by remember { mutableStateOf<UserPresence?>(null) }
    var replyTarget by remember { mutableStateOf<SchoolMessage?>(null) }
    var welcomeDismissed by remember { mutableStateOf(false) }
    var greetingToastShownKey by remember { mutableStateOf("") }
    var lastPresenceKey by remember { mutableStateOf("") }
    var seenMessageIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var messagesInitialized by remember { mutableStateOf(false) }

    val settings = (settingsState as? UiState.Success)?.data
        ?: SchoolSettings(userId = workspace.ownerId)
    val allStudents = (studentsState as? UiState.Success)?.data ?: emptyList()
    val teachers = (teachersState as? UiState.Success)?.data ?: emptyList()
    val officers = (officersState as? UiState.Success)?.data ?: emptyList()
    val subjects = (subjectsState as? UiState.Success)?.data ?: emptyList()
    val examSchedules = (examSchedulesState as? UiState.Success)?.data ?: emptyList()
    val allRecords = (attendanceState as? UiState.Success)?.data ?: emptyList()

    val students = remember(allStudents, workspace) {
        if (workspace.isClassScopedOfficer && !workspace.assignedClass.isNullOrBlank()) {
            allStudents.filter { QrAndGeoUtils.matchesAssignedClass(workspace.assignedClass, it.className) }
        } else allStudents
    }
    val records = remember(allRecords, workspace) {
        if (workspace.isClassScopedOfficer && !workspace.assignedClass.isNullOrBlank()) {
            allRecords.filter { QrAndGeoUtils.matchesAssignedClass(workspace.assignedClass, it.className) }
        } else allRecords
    }

    val effectiveAppMode = if (workspace.canManageSchool) appMode else AppMode.WALAS

    val destinations = remember(workspace, effectiveAppMode) {
        when {
            workspace.isStudentPortal -> listOf(
                NavDestination(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
                NavDestination(R.string.nav_qr, Icons.Rounded.QrCode2, Icons.Outlined.QrCode2),
                NavDestination(R.string.nav_exam, Icons.Rounded.EventNote, Icons.Outlined.EventNote),
                NavDestination(R.string.nav_profile, Icons.Rounded.Person, Icons.Outlined.Person)
            )
            workspace.canViewReports -> listOf(
                NavDestination(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
                NavDestination(R.string.nav_checkin, Icons.Rounded.QrCodeScanner, Icons.Outlined.QrCodeScanner),
                if (effectiveAppMode == AppMode.ADMIN) {
                    NavDestination(R.string.nav_admin, Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings)
                } else {
                    NavDestination(R.string.nav_walas, Icons.Rounded.Badge, Icons.Outlined.Badge)
                },
                NavDestination(R.string.nav_reports, Icons.Rounded.Assessment, Icons.Outlined.Assessment),
                NavDestination(R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History)
            )
            else -> listOf(
                NavDestination(R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
                NavDestination(R.string.nav_checkin, Icons.Rounded.QrCodeScanner, Icons.Outlined.QrCodeScanner),
                NavDestination(R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History)
            )
        }
    }

    LaunchedEffect(destinations.size) {
        if (selectedTab >= destinations.size) {
            selectedTab = 0
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(workspace.ownerId) {
        messagesInitialized = false
        seenMessageIds = emptySet()
    }

    LaunchedEffect(messages, currentUserId, isResolvingRole, needsSchoolAccess) {
        if (isResolvingRole || needsSchoolAccess) return@LaunchedEffect
        val inbox = messages.filter { it.isBroadcast || it.recipientUid == currentUserId }
        val currentIds = inbox.map { it.id }.toSet()
        if (!messagesInitialized) {
            seenMessageIds = currentIds
            messagesInitialized = true
        } else {
            val newlyArrived = inbox.firstOrNull {
                it.id.isNotBlank() && it.id !in seenMessageIds && !it.isReadBy(currentUserId) && it.senderUid != currentUserId
            }
            seenMessageIds = currentIds
            if (newlyArrived != null) {
                snackbarHostState.showSnackbar("Pesan baru dari ${newlyArrived.senderName}: ${newlyArrived.title}")
            }
        }
    }

    LaunchedEffect(settings.latitude, settings.longitude, settings.radiusMeters) {
        viewModel.recomputeDistanceForSettings(settings)
    }

    LaunchedEffect(settingsState, settings.loginBannerUrl, settings.schoolName, needsSchoolAccess) {
        if (settingsState is UiState.Success && !needsSchoolAccess) {
            QrAndGeoUtils.saveLoginBrandingCache(context, settings.loginBannerUrl, settings.schoolName)
        }
    }

    val fetchLocation: () -> Unit = {
        if (LocationHelper.hasLocationPermission(context)) {
            viewModel.updateLocationLoading(true)
            LocationHelper.fetchCurrentLocation(
                context = context,
                onResult = { lat, lon, acc ->
                    viewModel.updateDeviceLocation(lat, lon, acc, settings)
                },
                onError = { err ->
                    viewModel.updateLocationError(err)
                }
            )
        } else {
            viewModel.updateLocationError("Izin lokasi GPS belum diberikan.")
        }
    }

    LaunchedEffect(Unit) {
        if (LocationHelper.hasLocationPermission(context)) {
            fetchLocation()
        }
        val dismissed = QrAndGeoUtils.isAutoJoinDismissed(context, currentUserId)
        viewModel.tryAutoJoin(forceManual = false, isDismissed = dismissed)
    }

    LaunchedEffect(workspace.isStudentPortal, workspace.ownerId, workspace.studentId, currentStudentUiState) {
        if (!workspace.isStudentPortal) return@LaunchedEffect
        val isMissingOrError = currentStudentUiState is UiState.Error ||
            (currentStudentUiState is UiState.Success && (currentStudentUiState as UiState.Success<com.example.data.Student?>).data == null)
        if (isMissingOrError) {
            viewModel.maybeSelfHealStudentLink(workspace.ownerId, workspace.studentId)
        }
    }

    val effectiveDisplayName = currentStudent?.name?.takeIf { workspace.isStudentPortal && it.isNotBlank() }
        ?: workspace.officerName.ifBlank { userName }
    val welcomeTitle = remember(effectiveDisplayName) {
        val full = effectiveDisplayName.trim().ifBlank { "Pengguna" }
        "${QrAndGeoUtils.timeGreetingId()}, $full!"
    }
    val welcomeSubtitle = remember(workspace, settings.schoolName, effectiveDisplayName, userEmail) {
        val cls = QrAndGeoUtils.formatClassList(workspace.assignedClass)
        val roleText = if (cls.isNotBlank()) "${workspace.title.label} ($cls)" else workspace.title.label
        val emailPart = userEmail.trim().takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        "Login sebagai: $effectiveDisplayName$emailPart • $roleText di ${settings.schoolName.ifBlank { "HadirKu" }}."
    }

    val effectiveStaffPhoto = if (workspace.isStudentPortal) {
        currentStudent?.photoUrl.orEmpty()
    } else {
        customAvatarUrl.ifBlank { userPhotoUrl.orEmpty() }
    }

    LaunchedEffect(
        isResolvingRole,
        needsSchoolAccess,
        workspace.ownerId,
        workspace.title,
        workspace.assignedClass,
        effectiveDisplayName,
        effectiveStaffPhoto
    ) {
        if (isResolvingRole || needsSchoolAccess) return@LaunchedEffect
        val key = "${currentUserId}_${workspace.ownerId}_${workspace.title.name}_${workspace.assignedClass.orEmpty()}_${effectiveStaffPhoto.hashCode()}"
        if (lastPresenceKey != key) {
            lastPresenceKey = key
            viewModel.recordLoginPresence(userEmail, effectiveDisplayName, fallbackPhotoUrl = effectiveStaffPhoto.ifBlank { null })
        }
        val toastKey = "${currentUserId}_${workspace.ownerId}_${workspace.title.name}"
        if (greetingToastShownKey != toastKey) {
            greetingToastShownKey = toastKey
            welcomeDismissed = false
            val holidayGreeting = com.example.util.SchoolCalendarUtils.getHolidayGreeting(
                QrAndGeoUtils.todayDateKey(),
                settings
            )
            snackbarHostState.showSnackbar(
                QrAndGeoUtils.buildLoginGreeting(
                    name = effectiveDisplayName,
                    roleLabel = workspace.title.label,
                    schoolName = settings.schoolName,
                    assignedClass = workspace.assignedClass,
                    email = userEmail,
                    holidayGreeting = holidayGreeting
                )
            )
        }
    }

    LaunchedEffect(isResolvingRole, needsSchoolAccess, workspace.ownerId, workspace.title, workspace.assignedClass, effectiveStaffPhoto) {
        if (isResolvingRole || needsSchoolAccess) return@LaunchedEffect
        while (true) {
            delay(120_000L)
            viewModel.heartbeatPresence(userEmail, effectiveDisplayName, fallbackPhotoUrl = effectiveStaffPhoto.ifBlank { null })
        }
    }

    val handleSignOut: () -> Unit = {
        scope.launch {
            try {
                viewModel.markPresenceOfflineNow()
            } catch (_: Exception) {}
            signOut(credentialManager = credentialManager, scope = scope)
        }
    }

    if (isResolvingRole) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(24.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Memeriksa peran akun…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                androidx.compose.material3.TextButton(
                    onClick = { viewModel.skipRoleResolution() }
                ) {
                    Text("Lewati")
                }
            }
        }
        return
    }

    if (needsSchoolAccess) {
        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing
        ) { innerPadding ->
            UnregisteredAccountScreen(
                userName = userName,
                userEmail = userEmail,
                isBusy = isBusy,
                onRetryCheck = {
                    QrAndGeoUtils.saveAutoJoinDismissed(context, currentUserId, false)
                    viewModel.tryAutoJoin(forceManual = true) { joined ->
                        if (joined) {
                            viewModel.markJoinedSchool()
                            selectedTab = 0
                        }
                    }
                },
                onOpenJoinDialog = { showJoinDialog = true },
                onCreateSchool = { schoolName, onDone ->
                    viewModel.createOwnSchool(schoolName, onDone)
                },
                onSignOut = {
                    signOut(credentialManager = credentialManager, scope = scope)
                },
                modifier = Modifier.padding(innerPadding)
            )
        }
        if (showJoinDialog) {
            JoinSchoolDialog(
                userEmail = userEmail,
                isBusy = isBusy,
                onDismiss = { showJoinDialog = false },
                onJoin = { code ->
                    viewModel.joinSchool(code) {
                        viewModel.markJoinedSchool()
                        showJoinDialog = false
                        selectedTab = 0
                    }
                },
                onJoinAsStudent = { code, nipd, nisn ->
                    viewModel.joinAsStudent(code, nipd, nisn) {
                        viewModel.markJoinedSchool()
                        showJoinDialog = false
                        selectedTab = 0
                    }
                },
                onCheckAutoJoin = {
                    QrAndGeoUtils.saveAutoJoinDismissed(context, currentUserId, false)
                    viewModel.tryAutoJoin(forceManual = true) { joined ->
                        if (joined) {
                            viewModel.markJoinedSchool()
                            showJoinDialog = false
                            selectedTab = 0
                        }
                    }
                }
            )
        }
        return
    }

    if (showSettings) {
        SettingsScreen(
            userEmail = userEmail,
            settings = settings,
            locationState = locationState,
            isBusy = isBusy,
            onBack = { showSettings = false },
            onSave = { name, lat, lon, radius, hour, minute ->
                viewModel.saveSchoolSettings(
                    settings.copy(
                        schoolName = name,
                        latitude = lat,
                        longitude = lon,
                        radiusMeters = radius.toLong(),
                        lateAfterHour = hour.toLong(),
                        lateAfterMinute = minute.toLong()
                    )
                ) {
                    showSettings = false
                }
            },
            onSignOut = handleSignOut,
            canEditSchool = workspace.canManageSchool,
            userName = effectiveDisplayName,
            userRoleLabel = workspace.title.label,
            profilePhotoUrl = effectiveStaffPhoto,
            onSaveProfilePhoto = { photoUrl ->
                viewModel.saveStaffProfilePhoto(photoUrl)
            }
        )
        return
    }

    if (showKiosk && !workspace.isStudentPortal) {
        HadirKuTheme(
            fontFamilyKey = settings.fontFamily,
            fontScalePercent = settings.fontScaleInt()
        ) {
            KioskScreen(
                settings = settings,
                students = students,
                records = records,
                locationState = locationState,
                assignedClassFilter = if (workspace.isClassScopedOfficer) workspace.assignedClass else null,
                onRecordKiosk = { student, status, locOk, onResult ->
                    viewModel.recordKioskAttendance(student, status, locOk, onResult)
                },
                onExit = { showKiosk = false }
            )
        }
        return
    }

    if (selectedTab != 0) {
        BackHandler { selectedTab = 0 }
    }

    val initialLoading = if (workspace.isStudentPortal) {
        currentStudent == null && settingsState is UiState.Loading
    } else {
        settingsState is UiState.Loading &&
            studentsState is UiState.Loading &&
            attendanceState is UiState.Loading
    }

    HadirKuTheme(
        fontFamilyKey = settings.fontFamily,
        fontScalePercent = settings.fontScaleInt()
    ) {
    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        destinations.forEachIndexed { index, dest ->
                            NavigationBarItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == index) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        destinations.forEachIndexed { index, dest ->
                            NavigationRailItem(
                                selected = selectedTab == index,
                                onClick = { selectedTab = index },
                                icon = {
                                    Icon(
                                        imageVector = if (selectedTab == index) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            )
                        }
                    }
                }

                Box(
                    contentAlignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 960.dp)
                    ) {
                        if (initialLoading) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.fillMaxSize()
                            ) {
                                CircularProgressIndicator()
                            }
                        } else if (workspace.isStudentPortal) {
                            val stu = currentStudent
                            if (stu == null) {
                                val isLoadingStudent = currentStudentUiState is UiState.Loading
                                val studentErrorMsg = (currentStudentUiState as? UiState.Error)?.message
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(12.dp),
                                        modifier = Modifier.padding(24.dp)
                                    ) {
                                        if (isLoadingStudent) {
                                            CircularProgressIndicator()
                                            Text(
                                                text = "Memuat profil siswa...",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        } else {
                                            Text(
                                                text = "Profil siswa belum bisa dimuat",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Text(
                                                text = studentErrorMsg
                                                    ?: "Tautan akun mungkin direset oleh Admin, dipindahkan ke siswa lain, atau data siswa telah dihapus.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            androidx.compose.material3.TextButton(
                                                onClick = {
                                                    viewModel.resetStudentSelfHeal()
                                                    QrAndGeoUtils.saveAutoJoinDismissed(context, currentUserId, false)
                                                    viewModel.tryAutoJoin(forceManual = true, isDismissed = false)
                                                }
                                            ) {
                                                Text("Muat Ulang")
                                            }
                                            androidx.compose.material3.TextButton(
                                                onClick = { viewModel.leaveSchool { selectedTab = 0 } }
                                            ) {
                                                Text("Keluar dari Sekolah")
                                            }
                                        }
                                    }
                                }
                            } else {
                                when (selectedTab) {
                                    0 -> StudentHomeTab(
                                        student = stu,
                                        schoolName = settings.schoolName,
                                        schoolCode = workspace.schoolCode,
                                        records = currentStudentRecords,
                                        settings = settings,
                                        onOpenQr = { selectedTab = 1 },
                                        onOpenExamCard = { selectedTab = 2 },
                                        onOpenProfile = { selectedTab = 3 },
                                        presences = presences,
                                        currentUid = currentUserId,
                                        welcomeTitle = if (!welcomeDismissed) welcomeTitle else null,
                                        welcomeSubtitle = welcomeSubtitle,
                                        onDismissWelcome = { welcomeDismissed = true },
                                        onOpenPresence = { showPresenceDialog = true },
                                        messages = messages,
                                        onOpenInbox = { showInboxDialog = true },
                                        onOpenScanQr = { showStudentScanQrDialog = true },
                                        onOpenPklCheckIn = {
                                            if (LocationHelper.hasLocationPermission(context) && locationState.latitude == null) {
                                                fetchLocation()
                                            }
                                            showStudentPklDialog = true
                                        },
                                        onLeaveSchool = {
                                            scope.launch {
                                                try { viewModel.markPresenceOfflineNow() } catch (_: Exception) {}
                                                QrAndGeoUtils.saveAutoJoinDismissed(context, currentUserId, true)
                                                viewModel.leaveSchool { selectedTab = 0 }
                                            }
                                        }
                                    )
                                    1 -> StudentQrTab(
                                        student = stu,
                                        schoolName = settings.schoolName,
                                        settings = settings,
                                        onNotify = viewModel::emitMessage,
                                        onOpenScanQr = { showStudentScanQrDialog = true }
                                    )
                                    2 -> StudentExamCardTab(
                                        student = stu,
                                        settings = settings,
                                        examSchedules = examSchedules,
                                        onNotify = viewModel::emitMessage
                                    )
                                    else -> StudentProfileTab(
                                        student = stu,
                                        userEmail = userEmail,
                                        schoolName = settings.schoolName,
                                        isBusy = isBusy,
                                        onSaveProfile = { name, phone, parentPhone, address, bio, photoUrl ->
                                            viewModel.updateOwnStudentProfile(
                                                name = name,
                                                phone = phone,
                                                parentPhone = parentPhone,
                                                address = address,
                                                bio = bio,
                                                photoUrl = photoUrl
                                            )
                                        },
                                        onLeaveSchool = {
                                            viewModel.leaveSchool { selectedTab = 0 }
                                        },
                                        onSignOut = handleSignOut
                                    )
                                }
                            }
                        } else {
                            when (selectedTab) {
                                0 -> DashboardScreen(
                                    userName = userName,
                                    userPhotoUrl = effectiveStaffPhoto.ifBlank { null },
                                    workspace = workspace,
                                    appMode = effectiveAppMode,
                                    onChangeMode = viewModel::setAppMode,
                                    settings = settings,
                                    students = students,
                                    records = records,
                                    locationState = locationState,
                                    onStartCheckIn = { selectedTab = 1 },
                                    onOpenKiosk = { showKiosk = true },
                                    onOpenPanel = { selectedTab = if (workspace.canViewReports) 2 else 1 },
                                    onOpenReports = { selectedTab = if (workspace.canViewReports) 3 else 2 },
                                    onOpenHistory = { selectedTab = if (workspace.canViewReports) 4 else 2 },
                                    onOpenSettings = { showSettings = true },
                                    onJoinSchoolClick = { showJoinDialog = true },
                                    presences = presences,
                                    currentUid = currentUserId,
                                    welcomeTitle = if (!welcomeDismissed) welcomeTitle else null,
                                    welcomeSubtitle = welcomeSubtitle,
                                    onDismissWelcome = { welcomeDismissed = true },
                                    onOpenPresence = { showPresenceDialog = true },
                                    messages = messages,
                                    onOpenInbox = { showInboxDialog = true },
                                    onLeaveSchoolClick = {
                                        scope.launch {
                                            try { viewModel.markPresenceOfflineNow() } catch (_: Exception) {}
                                            QrAndGeoUtils.saveAutoJoinDismissed(context, currentUserId, true)
                                            viewModel.leaveSchool { selectedTab = 0 }
                                        }
                                    }
                                )

                                1 -> CheckInScreen(
                                    settings = settings,
                                    students = students,
                                    locationState = locationState,
                                    isBusy = isBusy,
                                    records = records,
                                    onRequestLocation = fetchLocation,
                                    onSaveAttendance = { student, status, qrOk, locOk, faceOk, notes, onDone ->
                                        val method = QrAndGeoUtils.computeMethod(qrOk, locOk, faceOk)
                                        viewModel.recordAttendance(
                                            student = student,
                                            status = status,
                                            method = method,
                                            qrVerified = qrOk,
                                            locationVerified = locOk,
                                            faceVerified = faceOk,
                                            notes = notes,
                                            onDone = onDone
                                        )
                                    },
                                    onOpenStudents = { selectedTab = if (workspace.canViewReports) 2 else 0 },
                                    onOpenKiosk = { showKiosk = true },
                                    onOpenShowQr = { showQrSessionDialog = true },
                                    assignedClassFilter = if (workspace.isClassScopedOfficer) workspace.assignedClass else null,
                                    onSaveAttendanceWithPkl = { student, status, qrOk, locOk, faceOk, notes, pklShiftId, pklShiftName, attendanceType, onDone ->
                                        val method = QrAndGeoUtils.computeMethod(qrOk, locOk, faceOk)
                                        viewModel.recordAttendance(
                                            student = student,
                                            status = status,
                                            method = method,
                                            qrVerified = qrOk,
                                            locationVerified = locOk,
                                            faceVerified = faceOk,
                                            notes = notes,
                                            pklShiftId = pklShiftId,
                                            pklShiftName = pklShiftName,
                                            attendanceType = attendanceType,
                                            onDone = onDone
                                        )
                                    }
                                )

                                2 -> if (!workspace.canViewReports) {
                                    HistoryScreen(
                                        records = records,
                                        students = students,
                                        currentUid = currentUserId,
                                        isAdmin = workspace.canManageSchool,
                                        isWalas = workspace.title.isWalas,
                                        assignedClass = workspace.assignedClass,
                                        onDeleteRecord = { rec -> viewModel.deleteAttendance(rec) },
                                        onEditRecord = { rec, dKey, tText, st, nts, onDone ->
                                            viewModel.updateAttendance(rec, dKey, tText, st, nts, onDone)
                                        },
                                        onDeleteAllRecords = { list -> viewModel.deleteAttendanceBatch(list) },
                                        onBulkRecordAttendance = { targets, statusMap, dKey, tText, nts, onlyUnchecked, onDone ->
                                            viewModel.bulkRecordAttendanceWithStatuses(targets, statusMap, records, dKey, tText, nts, onlyUnchecked, onDone)
                                        },
                                        onOpenSettings = { showSettings = true }
                                    )
                                } else if (effectiveAppMode == AppMode.ADMIN) {
                                    AdminScreen(
                                        userEmail = userEmail,
                                        schoolCode = workspace.schoolCode,
                                        isOwner = workspace.isOwner,
                                        settings = settings,
                                        students = allStudents,
                                        teachers = teachers,
                                        officers = officers,
                                        subjects = subjects,
                                        examSchedules = examSchedules,
                                        locationState = locationState,
                                        isBusy = isBusy,
                                        onSaveSettings = { updated ->
                                            viewModel.saveSchoolSettings(updated)
                                        },
                                        onAddStudent = { nis, nisn, name, cls, qr, examRoom, examNumber, linkedEmail, photoUrl, onDone ->
                                            viewModel.addStudent(nis, nisn, name, cls, qr, examRoom, examNumber, linkedEmail, photoUrl, onDone)
                                        },
                                        onUpdateStudent = { student, nis, nisn, name, cls, qr, examRoom, examNumber, linkedEmail, photoUrl, onDone ->
                                            viewModel.updateStudent(student, nis, nisn, name, cls, qr, examRoom, examNumber, linkedEmail, photoUrl, onDone)
                                        },
                                        onDeleteStudent = viewModel::deleteStudent,
                                        onResetStudentLink = viewModel::resetStudentAccountLink,
                                        onSetStudentAccountEmail = { student, email, onDone ->
                                            viewModel.setStudentAccountEmail(student, email, onDone)
                                        },
                                        onLoadInitialStudents = viewModel::loadInitialStudents,
                                        onImportStudents = { rows -> viewModel.importStudentsBatch(rows, "CSV") },
                                        onBulkPrelinkStudentEmails = { rows -> viewModel.bulkPrelinkStudentEmails(rows, allStudents) },
                                        onAddTeacher = { nip, name, role, cls, email, subject, phone, onDone ->
                                            viewModel.addTeacher(nip, name, role, cls, email, subject, phone, onDone)
                                        },
                                        onUpdateTeacher = { teacher, nip, name, role, cls, email, subject, phone, onDone ->
                                            viewModel.updateTeacher(teacher, nip, name, role, cls, email, subject, phone, onDone)
                                        },
                                        onDeleteTeacher = viewModel::deleteTeacher,
                                        onImportTeachers = viewModel::importTeachersBatch,
                                        onSaveSubject = { existingId, code, name, cls, teacherName, kkm, notes, onDone ->
                                            viewModel.saveSubject(existingId, code, name, cls, teacherName, kkm, notes, onDone)
                                        },
                                        onDeleteSubject = viewModel::deleteSubject,
                                        onSaveExamSchedule = { existingId, title, subjectCode, subjectName, cls, dateKey, start, end, room, proctor, notes, onDone ->
                                            viewModel.saveExamSchedule(existingId, title, subjectCode, subjectName, cls, dateKey, start, end, room, proctor, notes, onDone)
                                        },
                                        onDeleteExamSchedule = viewModel::deleteExamSchedule,
                                        onEnsureSchoolCode = { viewModel.ensureSchoolCode(settings.schoolName) },
                                        onRegenerateSchoolCode = { viewModel.regenerateSchoolCode(settings.schoolName) },
                                        onAddOfficer = { name, email, title, cls, stuId, onDone ->
                                            viewModel.addOfficer(name, email, title, cls, stuId, onDone)
                                        },
                                        onBulkImportOfficers = viewModel::bulkAddOfficers,
                                        onToggleOfficerActive = viewModel::toggleOfficerActive,
                                        onDeleteOfficer = viewModel::deleteOfficer,
                                        onNotify = viewModel::emitMessage,
                                        onSignOut = {
                                            signOut(credentialManager = credentialManager, scope = scope)
                                        },
                                        onBulkAssignExamRoom = { targets, room ->
                                            viewModel.bulkAssignExamRoom(targets, room)
                                        },
                                        onBulkDistributeExamRooms = { assignments, summary ->
                                            viewModel.bulkDistributeExamRooms(assignments, summary)
                                        },
                                        onSyncStudentEmailInvites = {
                                            viewModel.syncStudentEmailInvites(allStudents)
                                        },
                                        onSyncTeacherEmailInvites = {
                                            viewModel.syncTeacherEmailInvites(teachers)
                                        },
                                        presences = presences,
                                        messages = messages,
                                        currentUid = currentUserId,
                                        onSendMessage = { recUid, recName, recTitle, recClass, title, body, priority, allowReply, onDone ->
                                            viewModel.sendSchoolMessage(
                                                recipientUid = recUid,
                                                recipientName = recName,
                                                recipientTitle = recTitle,
                                                recipientClass = recClass,
                                                title = title,
                                                body = body,
                                                priority = priority,
                                                allowReply = allowReply,
                                                onDone = onDone
                                            )
                                        },
                                        onReplyMessage = { msg ->
                                            viewModel.markMessageRead(msg)
                                            replyTarget = msg
                                        },
                                        onMarkReadMessage = viewModel::markMessageRead,
                                        onDeleteMessage = viewModel::deleteSchoolMessage,
                                        ownerId = workspace.ownerId,
                                        attendanceRecords = records,
                                        onRestoreBackup = { backup, incSet, incAtt, onDone ->
                                            viewModel.restoreSchoolBackup(backup, incSet, incAtt) { onDone() }
                                        },
                                        onRefreshData = viewModel::refreshWorkspaceData
                                    )
                                } else {
                                    val assignedClassList = remember(workspace.assignedClass) {
                                        QrAndGeoUtils.parseClassList(workspace.assignedClass)
                                    }
                                    val scopedWalasClasses = if (workspace.isClassScopedOfficer && assignedClassList.isNotEmpty()) {
                                        assignedClassList
                                    } else null
                                    val activeWalasSelection = if (scopedWalasClasses != null) {
                                        if (scopedWalasClasses.any { it.equals(homeroomClass, ignoreCase = true) }) {
                                            scopedWalasClasses.first { it.equals(homeroomClass, ignoreCase = true) }
                                        } else {
                                            scopedWalasClasses.first()
                                        }
                                    } else homeroomClass
                                    WalasScreen(
                                        settings = settings,
                                        students = students,
                                        teachers = teachers,
                                        records = records,
                                        examSchedules = examSchedules,
                                        assignedClasses = scopedWalasClasses,
                                        selectedClass = activeWalasSelection,
                                        onSelectClass = { cls ->
                                            if (scopedWalasClasses == null || scopedWalasClasses.any { it.equals(cls, ignoreCase = true) }) {
                                                viewModel.setHomeroomClass(cls)
                                            }
                                        },
                                        onQuickMark = { student, status ->
                                            viewModel.recordAttendance(
                                                student = student,
                                                status = status,
                                                method = CheckInMethod.MANUAL,
                                                qrVerified = false,
                                                locationVerified = false,
                                                faceVerified = false,
                                                notes = "Dicatat oleh ${workspace.title.label}"
                                            )
                                        },
                                        onBulkMark = { targets, statusMap, dKey, tText, nts, onlyUnchecked, onDone ->
                                            viewModel.bulkRecordAttendanceWithStatuses(targets, statusMap, records, dKey, tText, nts, onlyUnchecked, onDone)
                                        },
                                        onNotify = viewModel::emitMessage
                                    )
                                }

                                3 -> ReportsScreen(
                                    settings = settings,
                                    students = students,
                                    records = records,
                                    onNotify = viewModel::emitMessage
                                )

                                4 -> HistoryScreen(
                                    records = records,
                                    students = if (workspace.canManageSchool) allStudents else students,
                                    currentUid = currentUserId,
                                    isAdmin = workspace.canManageSchool,
                                    isWalas = workspace.title.isWalas,
                                    assignedClass = workspace.assignedClass,
                                    onDeleteRecord = { rec -> viewModel.deleteAttendance(rec) },
                                    onEditRecord = { rec, dKey, tText, st, nts, onDone ->
                                        viewModel.updateAttendance(rec, dKey, tText, st, nts, onDone)
                                    },
                                    onDeleteAllRecords = { list -> viewModel.deleteAttendanceBatch(list) },
                                    onBulkRecordAttendance = { targets, statusMap, dKey, tText, nts, onlyUnchecked, onDone ->
                                        viewModel.bulkRecordAttendanceWithStatuses(targets, statusMap, records, dKey, tText, nts, onlyUnchecked, onDone)
                                    },
                                    onOpenSettings = { showSettings = true }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showJoinDialog) {
            JoinSchoolDialog(
                userEmail = userEmail,
                isBusy = isBusy,
                onDismiss = { showJoinDialog = false },
                onJoin = { code ->
                    viewModel.joinSchool(code) {
                        showJoinDialog = false
                        selectedTab = 0
                    }
                },
                onJoinAsStudent = { code, nipd, nisn ->
                    viewModel.joinAsStudent(code, nipd, nisn) {
                        showJoinDialog = false
                        selectedTab = 0
                    }
                },
                onCheckAutoJoin = {
                    QrAndGeoUtils.saveAutoJoinDismissed(context, currentUserId, false)
                    viewModel.tryAutoJoin(forceManual = true) { joined ->
                        if (joined) {
                            showJoinDialog = false
                            selectedTab = 0
                        }
                    }
                }
            )
        }

        if (showPresenceDialog) {
            OnlinePresenceDialog(
                presences = presences,
                currentUid = currentUserId,
                canSeeEmail = !workspace.isStudentPortal,
                canSendMessage = workspace.canManageSchool,
                onSendMessageTo = { target ->
                    showPresenceDialog = false
                    composeTarget = target
                    showComposeDialog = true
                },
                onDismiss = { showPresenceDialog = false }
            )
        }

        if (showInboxDialog) {
            InboxDialog(
                messages = messages,
                currentUid = currentUserId,
                canCompose = workspace.canManageSchool,
                onMarkRead = viewModel::markMessageRead,
                onMarkAllRead = viewModel::markAllMessagesRead,
                onOpenCompose = {
                    showInboxDialog = false
                    composeTarget = null
                    showComposeDialog = true
                },
                onReplyMessage = { msg ->
                    viewModel.markMessageRead(msg)
                    replyTarget = msg
                },
                onDismiss = { showInboxDialog = false }
            )
        }

        replyTarget?.let { parentMsg ->
            ReplyMessageDialog(
                parent = parentMsg,
                isBusy = isBusy,
                onSendReply = { body, priority, onDone ->
                    viewModel.replyToMessage(
                        parent = parentMsg,
                        body = body,
                        priority = priority,
                        onDone = onDone
                    )
                },
                onDismiss = { replyTarget = null }
            )
        }

        if (showComposeDialog && workspace.canManageSchool) {
            ComposeMessageDialog(
                presences = presences,
                currentUid = currentUserId,
                initialRecipient = composeTarget,
                isBusy = isBusy,
                onSend = { recUid, recName, recTitle, recClass, title, body, priority, allowReply, onDone ->
                    viewModel.sendSchoolMessage(
                        recipientUid = recUid,
                        recipientName = recName,
                        recipientTitle = recTitle,
                        recipientClass = recClass,
                        title = title,
                        body = body,
                        priority = priority,
                        allowReply = allowReply,
                        onDone = onDone
                    )
                },
                onDismiss = {
                    showComposeDialog = false
                    composeTarget = null
                }
            )
        }

        if (showQrSessionDialog && !workspace.isStudentPortal) {
            val availableClasses = remember(allStudents) {
                allStudents.map { it.className.trim() }.filter { it.isNotBlank() }.distinct().sorted()
            }
            ShowQrSessionDialog(
                workspace = workspace,
                availableClasses = availableClasses,
                qrSessions = qrSessions,
                records = records,
                currentUid = currentUserId,
                isBusy = isBusy,
                onCreateSession = { targetClass, requireGps, durationMinutes, onDone ->
                    viewModel.createQrSession(targetClass, requireGps, durationMinutes, onDone)
                },
                onRotateSession = { session, durationMinutes, onDone ->
                    viewModel.rotateQrSession(session, durationMinutes, onDone)
                },
                onUpdateOptions = { session, targetClass, requireGps, durationMinutes, onDone ->
                    viewModel.updateQrSessionOptions(session, targetClass, requireGps, durationMinutes, onDone)
                },
                onCloseSession = { session, onDone ->
                    viewModel.closeQrSession(session, onDone)
                },
                onDismiss = { showQrSessionDialog = false }
            )
        }

        if (showStudentScanQrDialog && workspace.isStudentPortal) {
            val stu = currentStudent
            if (stu != null) {
                StudentScanQrDialog(
                    locationState = locationState,
                    isBusy = isBusy,
                    onRequestLocation = fetchLocation,
                    onScanQr = { raw, onDone ->
                        viewModel.studentScanQrSession(
                            rawQr = raw,
                            student = stu,
                            settings = settings,
                            locationState = locationState,
                            onResult = onDone
                        )
                    },
                    onDismiss = { showStudentScanQrDialog = false }
                )
            }
        }

        if (showStudentPklDialog && workspace.isStudentPortal) {
            val stu = currentStudent
            if (stu != null) {
                StudentPklCheckInDialog(
                    settings = settings,
                    className = stu.className,
                    locationState = locationState,
                    isBusy = isBusy,
                    onRequestLocation = fetchLocation,
                    onSubmit = { shift, notes ->
                        viewModel.studentSelfCheckInPkl(
                            student = stu,
                            shift = shift,
                            locationState = locationState,
                            notes = notes
                        ) { res ->
                            if (res.isSuccess) showStudentPklDialog = false
                        }
                    },
                    onDismiss = { showStudentPklDialog = false }
                )
            }
        }
    }
    }
}
