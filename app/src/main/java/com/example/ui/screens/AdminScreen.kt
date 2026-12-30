package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Laptop
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeviceLocationState
import com.example.data.InitialStudentData
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.StudentSeedRow
import com.example.data.Teacher
import com.example.data.TeacherRole
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.WorkHistory
import com.example.data.ExamSchedule
import com.example.data.MessagePriority
import com.example.data.Officer
import com.example.data.OfficerSeedRow
import com.example.data.OfficerTitle
import com.example.data.SchoolMessage
import com.example.data.StudentEmailSeedRow
import com.example.data.Subject
import com.example.data.TeacherSeedRow
import com.example.data.UserPresence
import com.example.ui.components.BannerImageView
import com.example.ui.components.CampusMapView
import com.example.ui.components.ExamCardDialog
import com.example.ui.components.QrCardDialog
import com.example.ui.components.SchoolLetterheadCard
import com.example.ui.components.StudentAvatarView
import com.example.ui.components.StudentFormDialog
import com.example.ui.components.TeacherFormDialog
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.CsvAndReportUtils
import com.example.util.LocationHelper
import com.example.util.QrAndGeoUtils

@Composable
fun AdminScreen(
    userEmail: String,
    schoolCode: String,
    isOwner: Boolean,
    settings: SchoolSettings,
    students: List<Student>,
    teachers: List<Teacher>,
    officers: List<Officer>,
    subjects: List<Subject>,
    examSchedules: List<ExamSchedule>,
    locationState: DeviceLocationState,
    isBusy: Boolean,
    onSaveSettings: (SchoolSettings) -> Unit,
    onAddStudent: (String, String?, String, String, String, String?, String?, String?, String?, () -> Unit) -> Unit,
    onUpdateStudent: (Student, String, String?, String, String, String, String?, String?, String?, String?, () -> Unit) -> Unit,
    onDeleteStudent: (Student) -> Unit,
    onResetStudentLink: (Student) -> Unit,
    onSetStudentAccountEmail: (Student, String, () -> Unit) -> Unit,
    onLoadInitialStudents: () -> Unit,
    onImportStudents: (List<StudentSeedRow>) -> Unit,
    onBulkPrelinkStudentEmails: (List<StudentEmailSeedRow>) -> Unit,
    onAddTeacher: (String, String, TeacherRole, String?, String?, String?, String?, () -> Unit) -> Unit,
    onUpdateTeacher: (Teacher, String, String, TeacherRole, String?, String?, String?, String?, () -> Unit) -> Unit,
    onDeleteTeacher: (Teacher) -> Unit,
    onImportTeachers: (List<TeacherSeedRow>) -> Unit,
    onSaveSubject: (String?, String, String, String?, String?, Int, String?, () -> Unit) -> Unit,
    onDeleteSubject: (Subject) -> Unit,
    onSaveExamSchedule: (String?, String, String?, String, String, String, String, String, String, String?, String?, () -> Unit) -> Unit,
    onDeleteExamSchedule: (ExamSchedule) -> Unit,
    onEnsureSchoolCode: () -> Unit,
    onRegenerateSchoolCode: () -> Unit,
    onAddOfficer: (String, String, OfficerTitle, String?, String?, () -> Unit) -> Unit,
    onBulkImportOfficers: (List<OfficerSeedRow>) -> Unit,
    onToggleOfficerActive: (Officer) -> Unit,
    onDeleteOfficer: (Officer) -> Unit,
    onNotify: (String) -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
    onBulkAssignExamRoom: ((List<Student>, String) -> Unit)? = null,
    onBulkDistributeExamRooms: ((Map<String, String>, String) -> Unit)? = null,
    onSyncStudentEmailInvites: (() -> Unit)? = null,
    onSyncTeacherEmailInvites: (() -> Unit)? = null,
    presences: List<UserPresence> = emptyList(),
    messages: List<SchoolMessage> = emptyList(),
    currentUid: String = "",
    onSendMessage: (
        recipientUid: String,
        recipientName: String,
        recipientTitle: String?,
        recipientClass: String?,
        title: String,
        body: String,
        priority: MessagePriority,
        allowReply: Boolean,
        onDone: () -> Unit
    ) -> Unit = { _, _, _, _, _, _, _, _, onDone -> onDone() },
    onReplyMessage: (SchoolMessage) -> Unit = {},
    onMarkReadMessage: (SchoolMessage) -> Unit = {},
    onDeleteMessage: (SchoolMessage) -> Unit = {},
    ownerId: String = "",
    attendanceRecords: List<com.example.data.AttendanceRecord> = emptyList(),
    onRestoreBackup: (com.example.util.SchoolBackupData, Boolean, Boolean, () -> Unit) -> Unit = { _, _, _, onDone -> onDone() },
    onRefreshData: () -> Unit = {}
) {
    var selectedSection by remember { mutableIntStateOf(0) } // 0=Sekolah, 1=Siswa, 2=Guru, 3=Mapel, 4=Ujian, 5=Petugas, 6=Kalender, 7=Pesan, 8=PKL
    val availableClasses = remember(students) {
        (InitialStudentData.distinctClasses + students.map { it.className }).distinct().sorted()
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(12.dp))
        Text(
            text = "Panel Admin",
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
        Text(
            text = "Kelola sekolah, siswa, guru, mapel, ujian, petugas, kalender, pesan & PKL",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))

        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            item {
                AdminTabPill(
                    label = "Sekolah",
                    icon = Icons.Rounded.School,
                    selected = selectedSection == 0,
                    onClick = { selectedSection = 0 },
                    modifier = Modifier
                        .width(76.dp)
                        .testTag("admin_tab_school")
                )
            }
            item {
                AdminTabPill(
                    label = "Siswa",
                    icon = Icons.Rounded.Groups,
                    selected = selectedSection == 1,
                    onClick = { selectedSection = 1 },
                    modifier = Modifier
                        .width(76.dp)
                        .testTag("admin_tab_students")
                )
            }
            item {
                AdminTabPill(
                    label = "Guru",
                    icon = Icons.Rounded.Badge,
                    selected = selectedSection == 2,
                    onClick = { selectedSection = 2 },
                    modifier = Modifier
                        .width(76.dp)
                        .testTag("admin_tab_teachers")
                )
            }
            item {
                AdminTabPill(
                    label = "Mapel",
                    icon = Icons.Rounded.Book,
                    selected = selectedSection == 3,
                    onClick = { selectedSection = 3 },
                    modifier = Modifier
                        .width(76.dp)
                        .testTag("admin_tab_subjects")
                )
            }
            item {
                AdminTabPill(
                    label = "Ujian",
                    icon = Icons.Rounded.EventNote,
                    selected = selectedSection == 4,
                    onClick = { selectedSection = 4 },
                    modifier = Modifier
                        .width(76.dp)
                        .testTag("admin_tab_exams")
                )
            }
            item {
                AdminTabPill(
                    label = "Petugas",
                    icon = Icons.Rounded.GroupAdd,
                    selected = selectedSection == 5,
                    onClick = { selectedSection = 5 },
                    modifier = Modifier
                        .width(76.dp)
                        .testTag("admin_tab_officers")
                )
            }
            item {
                AdminTabPill(
                    label = "Kalender",
                    icon = Icons.Rounded.CalendarMonth,
                    selected = selectedSection == 6,
                    onClick = { selectedSection = 6 },
                    modifier = Modifier
                        .width(76.dp)
                        .testTag("admin_tab_calendar")
                )
            }
            item {
                AdminTabPill(
                    label = "Pesan",
                    icon = Icons.Rounded.Mail,
                    selected = selectedSection == 7,
                    onClick = { selectedSection = 7 },
                    modifier = Modifier
                        .width(76.dp)
                        .testTag("admin_tab_messages")
                )
            }
            item {
                AdminTabPill(
                    label = "PKL",
                    icon = Icons.Rounded.WorkHistory,
                    selected = selectedSection == 8,
                    onClick = { selectedSection = 8 },
                    modifier = Modifier
                        .width(76.dp)
                        .testTag("admin_tab_pkl")
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        when (selectedSection) {
            0 -> AdminSchoolSection(
                userEmail = userEmail,
                ownerId = ownerId,
                settings = settings,
                students = students,
                teachers = teachers,
                subjects = subjects,
                examSchedules = examSchedules,
                officers = officers,
                attendanceRecords = attendanceRecords,
                locationState = locationState,
                isBusy = isBusy,
                onSaveSettings = onSaveSettings,
                onRestoreBackup = onRestoreBackup,
                onRefreshData = onRefreshData,
                onNotify = onNotify,
                onSignOut = onSignOut
            )
            1 -> AdminStudentsSection(
                schoolName = settings.schoolName,
                schoolCode = schoolCode,
                settings = settings,
                students = students,
                examSchedules = examSchedules,
                isBusy = isBusy,
                onAddStudent = onAddStudent,
                onUpdateStudent = onUpdateStudent,
                onDeleteStudent = onDeleteStudent,
                onResetStudentLink = onResetStudentLink,
                onSetStudentAccountEmail = onSetStudentAccountEmail,
                onLoadInitialStudents = onLoadInitialStudents,
                onImportStudents = onImportStudents,
                onBulkPrelinkStudentEmails = onBulkPrelinkStudentEmails,
                onSyncStudentEmailInvites = onSyncStudentEmailInvites,
                onNotify = onNotify
            )
            2 -> AdminTeachersSection(
                teachers = teachers,
                availableClasses = availableClasses,
                isBusy = isBusy,
                onAddTeacher = onAddTeacher,
                onUpdateTeacher = onUpdateTeacher,
                onDeleteTeacher = onDeleteTeacher,
                onImportTeachers = onImportTeachers,
                onSyncTeacherEmailInvites = onSyncTeacherEmailInvites,
                onNotify = onNotify
            )
            3 -> AdminSubjectsSection(
                subjects = subjects,
                teachers = teachers,
                availableClasses = availableClasses,
                isBusy = isBusy,
                onSaveSubject = onSaveSubject,
                onDeleteSubject = onDeleteSubject
            )
            4 -> AdminExamSchedulesSection(
                settings = settings,
                students = students,
                teachers = teachers,
                subjects = subjects,
                examSchedules = examSchedules,
                availableClasses = availableClasses,
                isBusy = isBusy,
                onSaveExamSchedule = onSaveExamSchedule,
                onDeleteExamSchedule = onDeleteExamSchedule,
                onNotify = onNotify,
                onSaveSettings = onSaveSettings,
                onBulkAssignExamRoom = onBulkAssignExamRoom,
                onBulkDistributeExamRooms = onBulkDistributeExamRooms
            )
            5 -> AdminOfficersSection(
                schoolName = settings.schoolName,
                schoolCode = schoolCode,
                isOwner = isOwner,
                students = students,
                officers = officers,
                availableClasses = availableClasses,
                isBusy = isBusy,
                onEnsureSchoolCode = onEnsureSchoolCode,
                onRegenerateSchoolCode = onRegenerateSchoolCode,
                onAddOfficer = onAddOfficer,
                onBulkImportOfficers = onBulkImportOfficers,
                onToggleActive = onToggleOfficerActive,
                onDeleteOfficer = onDeleteOfficer,
                onNotify = onNotify
            )
            6 -> AdminCalendarSection(
                settings = settings,
                isBusy = isBusy,
                onSaveSettings = onSaveSettings,
                onNotify = onNotify
            )
            7 -> AdminMessagesSection(
                presences = presences,
                messages = messages,
                currentUid = currentUid,
                isBusy = isBusy,
                onSendMessage = onSendMessage,
                onReplyMessage = onReplyMessage,
                onMarkRead = onMarkReadMessage,
                onDeleteMessage = onDeleteMessage,
                onNotify = onNotify
            )
            8 -> AdminPklSection(
                settings = settings,
                availableClasses = availableClasses,
                isBusy = isBusy,
                onSaveSettings = onSaveSettings,
                onNotify = onNotify
            )
        }
    }
}

@Composable
private fun AdminTabPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    Surface(
        color = if (selected) cs.primary else cs.surfaceContainerLow,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .height(50.dp)
            .clickable(onClick = onClick)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) cs.onPrimary else cs.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                color = if (selected) cs.onPrimary else cs.onSurfaceVariant,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun AdminSchoolSection(
    userEmail: String,
    ownerId: String,
    settings: SchoolSettings,
    students: List<Student>,
    teachers: List<Teacher>,
    subjects: List<Subject>,
    examSchedules: List<ExamSchedule>,
    officers: List<Officer>,
    attendanceRecords: List<com.example.data.AttendanceRecord>,
    locationState: DeviceLocationState,
    isBusy: Boolean,
    onSaveSettings: (SchoolSettings) -> Unit,
    onRestoreBackup: (com.example.util.SchoolBackupData, Boolean, Boolean, () -> Unit) -> Unit,
    onRefreshData: () -> Unit,
    onNotify: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    var schoolName by remember(settings.schoolName) { mutableStateOf(settings.schoolName) }
    var lat by remember(settings.latitude) { mutableDoubleStateOf(settings.latitude) }
    var lon by remember(settings.longitude) { mutableDoubleStateOf(settings.longitude) }
    var radiusSlider by remember(settings.radiusMeters) { mutableFloatStateOf(settings.radiusInt().toFloat()) }
    var lateHour by remember(settings.lateAfterHour) { mutableIntStateOf(settings.lateHourInt()) }
    var lateMinute by remember(settings.lateAfterMinute) { mutableIntStateOf(settings.lateMinuteInt()) }
    var logoDataUrl by remember(settings.logoDataUrl) { mutableStateOf(settings.logoDataUrl) }
    var foundationLogoDataUrl by remember(settings.foundationLogoDataUrl) { mutableStateOf(settings.foundationLogoDataUrl) }
    var letterheadHeader by remember(settings.letterheadHeader) { mutableStateOf(settings.letterheadHeader) }
    var letterheadAddress by remember(settings.letterheadAddress) { mutableStateOf(settings.letterheadAddress) }
    var letterheadContact by remember(settings.letterheadContact) { mutableStateOf(settings.letterheadContact) }
    var departments by remember(settings.departments) { mutableStateOf(settings.departments) }
    var fontFamily by remember(settings.fontFamily) { mutableStateOf(settings.fontFamily) }
    var fontScaleSlider by remember(settings.fontScalePercent) { mutableFloatStateOf(settings.fontScaleInt().toFloat()) }
    var homeHeadline by remember(settings.homeHeadline) { mutableStateOf(settings.homeHeadline) }
    var homeSubtitle by remember(settings.homeSubtitle) { mutableStateOf(settings.homeSubtitle) }
    var homeBannerNote by remember(settings.homeBannerNote) { mutableStateOf(settings.homeBannerNote) }
    var homeBannerUrl by remember(settings.homeBannerUrl) { mutableStateOf(settings.homeBannerUrl) }
    var loginBannerUrl by remember(settings.loginBannerUrl) { mutableStateOf(settings.loginBannerUrl) }

    val logoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = QrAndGeoUtils.encodeLogoDataUrl(context, uri)
            if (encoded != null) {
                logoDataUrl = encoded
                onNotify("Logo sekolah siap disimpan.")
            } else {
                onNotify("Gagal memproses logo sekolah. Pilih PNG/JPG yang lebih kecil.")
            }
        }
    }

    val foundationLogoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = QrAndGeoUtils.encodeLogoDataUrl(context, uri)
            if (encoded != null) {
                foundationLogoDataUrl = encoded
                onNotify("Logo yayasan siap disimpan.")
            } else {
                onNotify("Gagal memproses logo yayasan. Pilih PNG/JPG yang lebih kecil.")
            }
        }
    }

    val homeBannerPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = QrAndGeoUtils.encodeBannerDataUrl(context, uri)
            if (encoded != null) {
                homeBannerUrl = encoded
                onNotify("Foto banner beranda siap disimpan.")
            } else {
                onNotify("Gagal memproses foto beranda. Pilih gambar JPG/PNG lain.")
            }
        }
    }

    val loginBannerPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = QrAndGeoUtils.encodeBannerDataUrl(context, uri)
            if (encoded != null) {
                loginBannerUrl = encoded
                onNotify("Foto halaman login siap disimpan.")
            } else {
                onNotify("Gagal memproses foto login. Pilih gambar JPG/PNG lain.")
            }
        }
    }

    val locPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (granted) {
            LocationHelper.fetchCurrentLocation(
                context = context,
                onResult = { newLat, newLon, _ ->
                    lat = newLat
                    lon = newLon
                },
                onError = {}
            )
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(bottom = 24.dp)
    ) {
        OutlinedTextField(
            value = schoolName,
            onValueChange = { schoolName = it.take(100) },
            label = { Text("Nama Sekolah") },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("admin_school_name_input")
        )

        CampusMapView(
            schoolLat = lat,
            schoolLon = lon,
            schoolName = schoolName.ifBlank { "Sekolah" },
            radiusMeters = radiusSlider.toInt(),
            userLat = locationState.latitude,
            userLon = locationState.longitude,
            allowTapToMoveSchool = true,
            onSchoolLocationPicked = { pLat, pLon ->
                lat = pLat
                lon = pLon
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        )

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "%.5f, %.5f".format(lat, lon),
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary
            )
            OutlinedButton(
                onClick = {
                    if (LocationHelper.hasLocationPermission(context)) {
                        LocationHelper.fetchCurrentLocation(
                            context = context,
                            onResult = { nLat, nLon, _ -> lat = nLat; lon = nLon },
                            onError = {}
                        )
                    } else {
                        locPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    }
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Lokasi Saya")
            }
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Radius Geofence", style = MaterialTheme.typography.titleSmall)
                    Text(
                        text = "${radiusSlider.toInt()} m",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = radiusSlider,
                    onValueChange = { radiusSlider = it },
                    valueRange = 20f..1000f,
                    steps = 19
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Jam Batas", style = MaterialTheme.typography.labelSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { lateHour = (lateHour + 23) % 24 }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Kurangi jam")
                            }
                            Text(
                                text = "%02d".format(lateHour),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.titleLarge
                            )
                            IconButton(onClick = { lateHour = (lateHour + 1) % 24 }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Tambah jam")
                            }
                        }
                    }
                    Text(":", style = MaterialTheme.typography.headlineSmall)
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("Menit Batas", style = MaterialTheme.typography.labelSmall)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = { lateMinute = (lateMinute + 55) % 60 }) {
                                Icon(Icons.Rounded.Remove, contentDescription = "Kurangi menit")
                            }
                            Text(
                                text = "%02d".format(lateMinute),
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.titleLarge
                            )
                            IconButton(onClick = { lateMinute = (lateMinute + 5) % 60 }) {
                                Icon(Icons.Rounded.Add, contentDescription = "Tambah menit")
                            }
                        }
                    }
                }
            }
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Text("Logo Sekolah, Logo Yayasan, Kop & Jurusan", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Logo Sekolah di kiri dan Logo Yayasan di kanan pada Kop Surat, Kartu QR Siswa, Laporan HTML/PDF, serta tersinkron ke web.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                SchoolLetterheadCard(
                    schoolName = schoolName,
                    logoDataUrl = logoDataUrl,
                    foundationLogoDataUrl = foundationLogoDataUrl,
                    letterheadHeader = letterheadHeader,
                    letterheadAddress = letterheadAddress,
                    letterheadContact = letterheadContact,
                    departments = departments
                )
                Text("Logo Sekolah (Kiri)", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            logoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_pick_logo_button")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Logo Sekolah", maxLines = 1)
                    }
                    if (logoDataUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = { logoDataUrl = "" },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("admin_remove_logo_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus logo sekolah", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Hapus")
                        }
                    }
                }
                OutlinedTextField(
                    value = if (logoDataUrl.startsWith("data:")) "" else logoDataUrl,
                    onValueChange = { logoDataUrl = it.trim().take(200) },
                    label = { Text("URL Logo Sekolah (opsional, https://)") },
                    placeholder = {
                        Text(if (logoDataUrl.startsWith("data:")) "Logo sekolah terpasang" else "https://sekolah.sch.id/logo.png")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Logo Yayasan (Kanan)", style = MaterialTheme.typography.labelLarge)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            foundationLogoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_pick_foundation_logo_button")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Logo Yayasan", maxLines = 1)
                    }
                    if (foundationLogoDataUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = { foundationLogoDataUrl = "" },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("admin_remove_foundation_logo_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus logo yayasan", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Hapus")
                        }
                    }
                }
                OutlinedTextField(
                    value = if (foundationLogoDataUrl.startsWith("data:")) "" else foundationLogoDataUrl,
                    onValueChange = { foundationLogoDataUrl = it.trim().take(200) },
                    label = { Text("URL Logo Yayasan (opsional, https://)") },
                    placeholder = {
                        Text(if (foundationLogoDataUrl.startsWith("data:")) "Logo yayasan terpasang" else "https://yayasan.sch.id/logo.png")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = letterheadHeader,
                    onValueChange = { letterheadHeader = it.take(120) },
                    label = { Text("Baris Atas Kop / Yayasan / Instansi") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_letterhead_header_input")
                )
                OutlinedTextField(
                    value = departments,
                    onValueChange = { departments = it.take(200) },
                    label = { Text("Daftar Jurusan (pisahkan dengan koma)") },
                    placeholder = { Text("Mis. Asisten Keperawatan, Asisten Farmasi") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_departments_input")
                )
                OutlinedTextField(
                    value = letterheadAddress,
                    onValueChange = { letterheadAddress = it.take(200) },
                    label = { Text("Alamat Sekolah") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_letterhead_address_input")
                )
                OutlinedTextField(
                    value = letterheadContact,
                    onValueChange = { letterheadContact = it.take(150) },
                    label = { Text("Kontak / Email / Website / NPSN") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_letterhead_contact_input")
                )
            }
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Text("Pengaturan Huruf", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Pilih gaya huruf & ukuran teks aplikasi. Berlaku langsung di Android, Web, dan laporan HTML.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    val options = listOf(
                        "SANS" to "Sans",
                        "SERIF" to "Serif",
                        "MONO" to "Mono",
                        "ROUNDED" to "Rounded"
                    )
                    items(options) { (key, label) ->
                        FilterChip(
                            selected = fontFamily.equals(key, ignoreCase = true),
                            onClick = { fontFamily = key },
                            label = { Text(label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ukuran Huruf", style = MaterialTheme.typography.labelLarge)
                    Text(
                        text = "${fontScaleSlider.toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = fontScaleSlider,
                    onValueChange = { fontScaleSlider = (it / 5f).toInt() * 5f },
                    valueRange = 85f..125f,
                    steps = 7
                )
            }
        }

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Text("Pengaturan Halaman Utama", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = "Sesuaikan judul sambutan, subjudul, dan pengumuman di Beranda staf dan portal Siswa.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = homeHeadline,
                    onValueChange = { homeHeadline = it.take(100) },
                    label = { Text("Judul Utama Beranda (opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_home_headline_input")
                )
                OutlinedTextField(
                    value = homeSubtitle,
                    onValueChange = { homeSubtitle = it.take(200) },
                    label = { Text("Subjudul Beranda (opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_home_subtitle_input")
                )
                OutlinedTextField(
                    value = homeBannerNote,
                    onValueChange = { homeBannerNote = it.take(220) },
                    label = { Text("Pengumuman / Banner Beranda (opsional)") },
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().testTag("admin_home_banner_input")
                )

                Spacer(Modifier.height(4.dp))
                Text("Foto Banner Beranda", style = MaterialTheme.typography.labelLarge)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    BannerImageView(
                        imageUrl = homeBannerUrl,
                        fallbackResId = R.drawable.img_smk_students_banner_1797995896628,
                        contentDescription = "Pratinjau foto banner beranda",
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            homeBannerPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_pick_home_banner_button")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih Foto", maxLines = 1)
                    }
                    if (homeBannerUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = { homeBannerUrl = "" },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("admin_reset_home_banner_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Pakai foto default beranda", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pakai Default")
                        }
                    }
                }
                OutlinedTextField(
                    value = if (homeBannerUrl.startsWith("data:")) "" else homeBannerUrl,
                    onValueChange = { homeBannerUrl = it.trim().take(200) },
                    label = { Text("URL Foto Beranda (opsional, https://)") },
                    placeholder = {
                        Text(if (homeBannerUrl.startsWith("data:")) "Foto beranda terpasang" else "https://sekolah.sch.id/banner-beranda.jpg")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(Modifier.height(4.dp))
                Text("Foto Halaman Login", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = "Otomatis disimpan di perangkat agar tetap tampil di halaman login sebelum masuk akun Google.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(124.dp)
                        .clip(RoundedCornerShape(14.dp))
                ) {
                    BannerImageView(
                        imageUrl = loginBannerUrl,
                        fallbackResId = R.drawable.img_smk_login_banner_1797996304042,
                        contentDescription = "Pratinjau foto halaman login",
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = {
                            loginBannerPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("admin_pick_login_banner_button")
                    ) {
                        Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Pilih Foto", maxLines = 1)
                    }
                    if (loginBannerUrl.isNotBlank()) {
                        OutlinedButton(
                            onClick = { loginBannerUrl = "" },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("admin_reset_login_banner_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Pakai foto default login", modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Pakai Default")
                        }
                    }
                }
                OutlinedTextField(
                    value = if (loginBannerUrl.startsWith("data:")) "" else loginBannerUrl,
                    onValueChange = { loginBannerUrl = it.trim().take(200) },
                    label = { Text("URL Foto Login (opsional, https://)") },
                    placeholder = {
                        Text(if (loginBannerUrl.startsWith("data:")) "Foto login terpasang" else "https://sekolah.sch.id/banner-login.jpg")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Button(
            onClick = {
                val safeSchoolName = schoolName.trim().ifBlank { "HadirKu" }
                QrAndGeoUtils.saveLoginBrandingCache(context, loginBannerUrl, safeSchoolName)
                onSaveSettings(
                    settings.copy(
                        schoolName = safeSchoolName,
                        latitude = lat,
                        longitude = lon,
                        radiusMeters = radiusSlider.toLong(),
                        lateAfterHour = lateHour.toLong(),
                        lateAfterMinute = lateMinute.toLong(),
                        logoDataUrl = logoDataUrl,
                        foundationLogoDataUrl = foundationLogoDataUrl,
                        letterheadHeader = letterheadHeader,
                        letterheadAddress = letterheadAddress,
                        letterheadContact = letterheadContact,
                        departments = departments,
                        fontFamily = fontFamily,
                        fontScalePercent = fontScaleSlider.toLong().coerceIn(85L, 125L),
                        homeHeadline = homeHeadline,
                        homeSubtitle = homeSubtitle,
                        homeBannerNote = homeBannerNote,
                        homeBannerUrl = homeBannerUrl,
                        loginBannerUrl = loginBannerUrl
                    )
                )
            },
            enabled = !isBusy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("admin_save_school_button")
        ) {
            if (isBusy) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = MaterialTheme.colorScheme.onPrimary,
                    strokeWidth = 2.dp
                )
            } else {
                Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Simpan Pengaturan Sekolah")
            }
        }

        // Info Akses Laptop / PC Web
        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Laptop,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Akses Laptop / PC (Web)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = "Di tab Laporan, gunakan Ekspor Web (HTML) untuk membuka rekap absensi interaktif di browser laptop/PC. Tampilan aplikasi juga otomatis melebar di tablet & ChromeOS.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                    )
                }
            }
        }

        // Backup & Update Data
        AdminBackupCard(
            ownerId = ownerId,
            settings = settings,
            students = students,
            teachers = teachers,
            subjects = subjects,
            examSchedules = examSchedules,
            officers = officers,
            attendance = attendanceRecords,
            isBusy = isBusy,
            onRestoreBackup = onRestoreBackup,
            onRefreshData = onRefreshData,
            onNotify = onNotify
        )

        Card(
            shape = MaterialTheme.shapes.large,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(14.dp)
            ) {
                Text("Akun Google Terhubung", style = MaterialTheme.typography.titleSmall)
                Text(
                    text = userEmail.ifBlank { "Terhubung" },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.sign_out))
                }
            }
        }
    }
}

@Composable
private fun AdminStudentsSection(
    schoolName: String,
    schoolCode: String,
    settings: SchoolSettings,
    students: List<Student>,
    examSchedules: List<ExamSchedule>,
    isBusy: Boolean,
    onAddStudent: (String, String?, String, String, String, String?, String?, String?, String?, () -> Unit) -> Unit,
    onUpdateStudent: (Student, String, String?, String, String, String, String?, String?, String?, String?, () -> Unit) -> Unit,
    onDeleteStudent: (Student) -> Unit,
    onResetStudentLink: (Student) -> Unit,
    onSetStudentAccountEmail: (Student, String, () -> Unit) -> Unit,
    onLoadInitialStudents: () -> Unit,
    onImportStudents: (List<StudentSeedRow>) -> Unit,
    onBulkPrelinkStudentEmails: (List<StudentEmailSeedRow>) -> Unit,
    onSyncStudentEmailInvites: (() -> Unit)? = null,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var selectedClass by remember { mutableStateOf("Semua") }
    var accountFilter by remember { mutableStateOf("ALL") } // ALL | LINKED | READY | NONE
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Student?>(null) }
    var accountTarget by remember { mutableStateOf<Student?>(null) }
    var qrPreview by remember { mutableStateOf<Student?>(null) }
    var examCardPreview by remember { mutableStateOf<Student?>(null) }
    var deleteTarget by remember { mutableStateOf<Student?>(null) }
    var resetLinkTarget by remember { mutableStateOf<Student?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val rows = CsvAndReportUtils.parseStudentsCsv(text)
                onImportStudents(rows)
            } catch (e: Exception) {
                onNotify("Gagal membaca file CSV siswa: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    val prelinkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val rows = CsvAndReportUtils.parseStudentEmailsCsv(text)
                onBulkPrelinkStudentEmails(rows)
            } catch (e: Exception) {
                onNotify("Gagal membaca CSV email siswa: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = CsvAndReportUtils.exportStudentsCsv(students)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
                onNotify("Data ${students.size} siswa berhasil diekspor ke CSV.")
            } catch (e: Exception) {
                onNotify("Gagal ekspor CSV siswa: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    val emailTemplateLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = buildString {
                    appendLine("NIPD,Email")
                    students.take(3).forEachIndexed { idx, stu ->
                        appendLine("${stu.nis},siswa${idx + 1}@gmail.com")
                    }
                    if (students.isEmpty()) {
                        appendLine("24.25.10.001,siswa1@gmail.com")
                    }
                }
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
                onNotify("Contoh template CSV email siswa disimpan.")
            } catch (e: Exception) {
                onNotify("Gagal menyimpan contoh CSV: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    val linkedCount = remember(students) { students.count { !it.linkedUid.isNullOrBlank() } }
    val readyCount = remember(students) { students.count { it.linkedUid.isNullOrBlank() && !it.linkedEmail.isNullOrBlank() } }
    val noneCount = remember(students) { students.count { it.linkedUid.isNullOrBlank() && it.linkedEmail.isNullOrBlank() } }

    val classes = remember(students) {
        listOf("Semua") + students.map { it.className }.distinct().sorted()
    }
    val filtered = remember(students, search, selectedClass, accountFilter) {
        val q = search.trim().lowercase()
        students.filter { s ->
            val okClass = selectedClass == "Semua" || s.className == selectedClass
            val okAccount = when (accountFilter) {
                "LINKED" -> !s.linkedUid.isNullOrBlank()
                "READY" -> s.linkedUid.isNullOrBlank() && !s.linkedEmail.isNullOrBlank()
                "NONE" -> s.linkedUid.isNullOrBlank() && s.linkedEmail.isNullOrBlank()
                else -> true
            }
            val okQuery = q.isEmpty() ||
                s.name.lowercase().contains(q) ||
                s.nis.lowercase().contains(q) ||
                (s.nisn?.lowercase()?.contains(q) == true) ||
                s.className.lowercase().contains(q) ||
                (s.linkedEmail?.lowercase()?.contains(q) == true) ||
                (s.examNumber?.lowercase()?.contains(q) == true) ||
                (s.examRoom?.lowercase()?.contains(q) == true)
            okClass && okAccount && okQuery
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Action row: Seed 78, Import CSV, Export CSV, Tambah
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { editing = null; showForm = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("admin_add_student_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tambah", maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = {
                    importLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain"))
                },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("import_students_csv_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Impor", maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = { exportLauncher.launch("data_siswa_hadirku.csv") },
                enabled = students.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("export_students_csv_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ekspor", maxLines = 1, softWrap = false)
            }
        }

        // One-tap seed card for the 78 students from the user's spreadsheet
        Card(
            shape = MaterialTheme.shapes.medium,
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Data Bawaan (${InitialStudentData.students.size} Siswa)",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "Kelas X Kesehatan, XI & XII Farmasi/Keperawatan",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = onLoadInitialStudents,
                    enabled = !isBusy,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("seed_students_button")
                ) {
                    Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Muat", maxLines = 1, softWrap = false)
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedButton(
                onClick = {
                    prelinkLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain"))
                },
                enabled = !isBusy && students.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("prelink_student_emails_csv_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Email Siswa Massal (CSV)", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { emailTemplateLauncher.launch("contoh_email_siswa.csv") },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("download_student_email_template_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Contoh", maxLines = 1, softWrap = false)
            }
        }
        if (onSyncStudentEmailInvites != null && students.any { !it.linkedEmail.isNullOrBlank() }) {
            OutlinedButton(
                onClick = onSyncStudentEmailInvites,
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sync_student_email_invites_button")
            ) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sinkron Ulang Akun Email Siswa", maxLines = 1, softWrap = false)
            }
        }

        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            placeholder = { Text("Cari nama, NIPD, NISN, kelas, email…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            trailingIcon = {
                if (search.isNotEmpty()) {
                    IconButton(onClick = { search = "" }) {
                        Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_search_clear))
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item {
                FilterChip(
                    selected = accountFilter == "ALL",
                    onClick = { accountFilter = "ALL" },
                    label = { Text("Semua (${students.size})", maxLines = 1, softWrap = false) }
                )
            }
            item {
                FilterChip(
                    selected = accountFilter == "LINKED",
                    onClick = { accountFilter = "LINKED" },
                    label = { Text("Tertaut ($linkedCount)", maxLines = 1, softWrap = false) }
                )
            }
            item {
                FilterChip(
                    selected = accountFilter == "READY",
                    onClick = { accountFilter = "READY" },
                    label = { Text("Siap ($readyCount)", maxLines = 1, softWrap = false) }
                )
            }
            item {
                FilterChip(
                    selected = accountFilter == "NONE",
                    onClick = { accountFilter = "NONE" },
                    label = { Text("Belum ($noneCount)", maxLines = 1, softWrap = false) }
                )
            }
        }

        if (classes.size > 1) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(classes) { cls ->
                    FilterChip(
                        selected = selectedClass == cls,
                        onClick = { selectedClass = cls },
                        label = { Text(cls, maxLines = 1, softWrap = false) }
                    )
                }
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
        ) {
            items(filtered, key = { it.id }) { s ->
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { qrPreview = s }
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            StudentAvatarView(
                                photoUrl = s.photoUrl,
                                name = s.name,
                                sizeDp = 44.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = s.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (s.faceEnrolled) {
                                        Icon(
                                            imageVector = Icons.Rounded.Face,
                                            contentDescription = "Wajah terdaftar",
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = s.className,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append("NIPD ${s.nis}")
                                        if (!s.nisn.isNullOrBlank()) append(" • NISN ${s.nisn}")
                                    },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!s.examNumber.isNullOrBlank() || !s.examRoom.isNullOrBlank()) {
                                    Text(
                                        text = buildString {
                                            if (!s.examNumber.isNullOrBlank()) append("No. ${s.examNumber}")
                                            if (!s.examNumber.isNullOrBlank() && !s.examRoom.isNullOrBlank()) append(" • ")
                                            if (!s.examRoom.isNullOrBlank()) append(s.examRoom)
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                val accountLabel = when {
                                    !s.linkedUid.isNullOrBlank() -> "Akun tertaut: ${s.linkedEmail.orEmpty().ifBlank { "Google" }}"
                                    !s.linkedEmail.isNullOrBlank() -> "Siap auto-login: ${s.linkedEmail}"
                                    else -> "Akun siswa belum diatur"
                                }
                                Text(
                                    text = accountLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        !s.linkedUid.isNullOrBlank() -> MaterialTheme.colorScheme.tertiary
                                        !s.linkedEmail.isNullOrBlank() -> MaterialTheme.colorScheme.secondary
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        androidx.compose.material3.HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                        ) {
                            androidx.compose.material3.FilledTonalButton(
                                onClick = { accountTarget = s },
                                modifier = Modifier.testTag("student_manage_account_${s.nis}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ManageAccounts,
                                    contentDescription = "Atur akun siswa",
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Atur Akun")
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { examCardPreview = s }) {
                                    Icon(
                                        imageVector = Icons.Rounded.CreditCard,
                                        contentDescription = stringResource(R.string.cd_exam_card),
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                IconButton(onClick = { qrPreview = s }) {
                                    Icon(
                                        Icons.Rounded.QrCode2,
                                        contentDescription = stringResource(R.string.cd_qr_code),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                                IconButton(onClick = { editing = s; showForm = true }) {
                                    Icon(
                                        Icons.Rounded.Edit,
                                        contentDescription = stringResource(R.string.cd_edit_student),
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                                IconButton(onClick = { deleteTarget = s }) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.cd_delete_student),
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        StudentFormDialog(
            initialStudent = editing,
            onDismiss = { showForm = false },
            onSave = { nis, nisn, name, cls, qr, examRoom, examNumber, linkedEmail, photoUrl ->
                val target = editing
                if (target == null) onAddStudent(nis, nisn, name, cls, qr, examRoom, examNumber, linkedEmail, photoUrl) { showForm = false }
                else onUpdateStudent(target, nis, nisn, name, cls, qr, examRoom, examNumber, linkedEmail, photoUrl) { showForm = false }
            }
        )
    }

    accountTarget?.let { student ->
        StudentAccountDialog(
            student = student,
            schoolName = schoolName,
            schoolCode = schoolCode,
            isBusy = isBusy,
            onDismiss = { accountTarget = null },
            onSaveEmail = { newEmail ->
                onSetStudentAccountEmail(student, newEmail) { accountTarget = null }
            },
            onResetLink = {
                accountTarget = null
                resetLinkTarget = student
            },
            onNotify = onNotify
        )
    }

    qrPreview?.let { student ->
        QrCardDialog(student = student, schoolName = schoolName, settings = settings, onDismiss = { qrPreview = null })
    }

    examCardPreview?.let { student ->
        ExamCardDialog(
            student = student,
            settings = settings,
            examSchedules = examSchedules,
            onNotify = onNotify,
            onDismiss = { examCardPreview = null }
        )
    }

    deleteTarget?.let { student ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus Siswa?") },
            text = { Text("Data \"${student.name}\" akan dihapus.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteStudent(student); deleteTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.btn_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.btn_cancel)) }
            }
        )
    }

    resetLinkTarget?.let { student ->
        AlertDialog(
            onDismissRequest = { resetLinkTarget = null },
            title = { Text("Reset Tautan Akun?") },
            text = {
                Text("Tautan akun Google \"${student.linkedEmail.orEmpty()}\" dari siswa \"${student.name}\" akan dilepas sehingga siswa dapat menautkan akun Google baru.")
            },
            confirmButton = {
                Button(
                    onClick = { onResetStudentLink(student); resetLinkTarget = null }
                ) { Text("Reset Tautan") }
            },
            dismissButton = {
                TextButton(onClick = { resetLinkTarget = null }) { Text(stringResource(R.string.btn_cancel)) }
            }
        )
    }
}

@Composable
private fun AdminTeachersSection(
    teachers: List<Teacher>,
    availableClasses: List<String>,
    isBusy: Boolean,
    onAddTeacher: (String, String, TeacherRole, String?, String?, String?, String?, () -> Unit) -> Unit,
    onUpdateTeacher: (Teacher, String, String, TeacherRole, String?, String?, String?, String?, () -> Unit) -> Unit,
    onDeleteTeacher: (Teacher) -> Unit,
    onImportTeachers: (List<TeacherSeedRow>) -> Unit,
    onSyncTeacherEmailInvites: (() -> Unit)? = null,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var showForm by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Teacher?>(null) }
    var deleteTarget by remember { mutableStateOf<Teacher?>(null) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
                val rows = CsvAndReportUtils.parseTeachersCsv(text)
                onImportTeachers(rows)
            } catch (e: Exception) {
                onNotify("Gagal membaca file CSV guru: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            try {
                val csv = CsvAndReportUtils.exportTeachersCsv(teachers)
                context.contentResolver.openOutputStream(uri)?.bufferedWriter()?.use { it.write(csv) }
                onNotify("Data ${teachers.size} guru berhasil diekspor ke CSV.")
            } catch (e: Exception) {
                onNotify("Gagal ekspor CSV guru: ${e.localizedMessage ?: "error"}")
            }
        }
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Button(
                onClick = { editing = null; showForm = true },
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("admin_add_teacher_button")
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Tambah", maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = {
                    importLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain"))
                },
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("import_teachers_csv_button")
            ) {
                Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Impor", maxLines = 1, softWrap = false)
            }
            OutlinedButton(
                onClick = { exportLauncher.launch("data_guru_hadirku.csv") },
                enabled = teachers.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("export_teachers_csv_button")
            ) {
                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Ekspor", maxLines = 1, softWrap = false)
            }
        }
        if (onSyncTeacherEmailInvites != null && teachers.any { !it.email.isNullOrBlank() && it.email.contains("@") }) {
            OutlinedButton(
                onClick = onSyncTeacherEmailInvites,
                enabled = !isBusy,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sync_teacher_email_invites_button")
            ) {
                Icon(Icons.Rounded.CloudUpload, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Sinkron Akun Guru", maxLines = 1, softWrap = false)
            }
        }

        if (teachers.isEmpty()) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Badge,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(Modifier.height(8.dp))
                    Text("Belum ada data guru", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Tambah guru/wali kelas secara manual atau impor file CSV (NIP,Nama Guru,Role,Kelas Binaan,Email).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(teachers, key = { it.id }) { t ->
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Text(
                                    text = QrAndGeoUtils.initials(t.name),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = t.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(t.parsedRole.label)
                                        if (!t.homeroomClass.isNullOrBlank()) append(" • ${QrAndGeoUtils.formatClassList(t.homeroomClass)}")
                                        if (!t.subject.isNullOrBlank()) append(" • ${t.subject}")
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append("NIP ${t.nip}")
                                        if (!t.phone.isNullOrBlank()) append(" • ${t.phone}")
                                        if (!t.email.isNullOrBlank()) append(" • ${t.email}")
                                    },
                                    fontFamily = JetBrainsMonoFontFamily,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { editing = t; showForm = true }) {
                                Icon(Icons.Rounded.Edit, contentDescription = stringResource(R.string.cd_edit_teacher), modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { deleteTarget = t }) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_teacher), tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showForm) {
        TeacherFormDialog(
            initialTeacher = editing,
            availableClasses = availableClasses,
            onDismiss = { showForm = false },
            onSave = { nip, name, role, cls, email, subject, phone ->
                val target = editing
                if (target == null) onAddTeacher(nip, name, role, cls, email, subject, phone) { showForm = false }
                else onUpdateTeacher(target, nip, name, role, cls, email, subject, phone) { showForm = false }
            }
        )
    }

    deleteTarget?.let { t ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus Guru?") },
            text = { Text("Data \"${t.name}\" akan dihapus.") },
            confirmButton = {
                Button(
                    onClick = { onDeleteTeacher(t); deleteTarget = null },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text(stringResource(R.string.btn_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text(stringResource(R.string.btn_cancel)) }
            }
        )
    }
}
