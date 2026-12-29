package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Assessment
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material3.OutlinedButton
import com.example.data.ActiveWorkspace
import com.example.data.AppMode
import com.example.data.AttendanceRecord
import com.example.data.AttendanceStatus
import com.example.data.DeviceLocationState
import com.example.data.SchoolMessage
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.UserPresence
import com.example.ui.components.AttendanceProgressRing
import com.example.ui.components.BannerImageView
import com.example.ui.components.InboxSummaryCard
import com.example.ui.components.LoginGreetingBanner
import com.example.ui.components.MetricCard
import com.example.ui.components.OnlinePresenceSummaryCard
import com.example.ui.components.SchoolLogoView
import com.example.ui.components.StatusBadge
import com.example.ui.components.TodayScheduleBanner
import com.example.ui.components.VerificationSummaryRow
import com.example.util.QrAndGeoUtils

@Composable
fun DashboardScreen(
    userName: String,
    userPhotoUrl: String?,
    workspace: ActiveWorkspace,
    appMode: AppMode,
    onChangeMode: (AppMode) -> Unit,
    settings: SchoolSettings,
    students: List<Student>,
    records: List<AttendanceRecord>,
    locationState: DeviceLocationState,
    onStartCheckIn: () -> Unit,
    onOpenKiosk: () -> Unit,
    onOpenPanel: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
    onJoinSchoolClick: () -> Unit,
    onLeaveSchoolClick: () -> Unit,
    presences: List<UserPresence> = emptyList(),
    currentUid: String = "",
    welcomeTitle: String? = null,
    welcomeSubtitle: String? = null,
    onDismissWelcome: () -> Unit = {},
    onOpenPresence: () -> Unit = {},
    messages: List<SchoolMessage> = emptyList(),
    onOpenInbox: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val todayKey = remember { QrAndGeoUtils.todayDateKey() }
    val todayLabel = remember { QrAndGeoUtils.formatGreetingDate() }
    val greetingWord = remember { QrAndGeoUtils.timeGreetingId() }

    val todayRecords = remember(records, todayKey) {
        records.filter { it.dateKey == todayKey }
    }
    val hadirCount = remember(todayRecords) {
        todayRecords.count { it.parsedStatus == AttendanceStatus.HADIR }
    }
    val terlambatCount = remember(todayRecords) {
        todayRecords.count { it.parsedStatus == AttendanceStatus.TERLAMBAT }
    }
    val izinSakitCount = remember(todayRecords) {
        todayRecords.count {
            it.parsedStatus == AttendanceStatus.IZIN || it.parsedStatus == AttendanceStatus.SAKIT
        }
    }
    val checkedInStudentIds = remember(todayRecords) {
        todayRecords.map { it.studentId }.toSet()
    }
    val progress = if (students.isNotEmpty()) {
        checkedInStudentIds.size.toFloat() / students.size.toFloat()
    } else 0f

    LazyColumn(
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Greeting Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (!userPhotoUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = userPhotoUrl,
                        contentDescription = stringResource(R.string.cd_profile_avatar),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                    )
                } else {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer)
                    ) {
                        Text(
                            text = QrAndGeoUtils.initials(userName),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = todayLabel,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "$greetingWord, $userName",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                val unreadInboxCount = remember(messages, currentUid) {
                    messages.count {
                        (it.isBroadcast || it.recipientUid == currentUid) &&
                            it.senderUid != currentUid &&
                            !it.isReadBy(currentUid)
                    }
                }
                IconButton(
                    onClick = onOpenInbox,
                    modifier = Modifier.testTag("dashboard_inbox_button")
                ) {
                    BadgedBox(
                        badge = {
                            if (unreadInboxCount > 0) {
                                Badge {
                                    Text(if (unreadInboxCount > 99) "99+" else unreadInboxCount.toString())
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mail,
                            contentDescription = stringResource(R.string.cd_messages_inbox),
                            tint = if (unreadInboxCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onOpenSettings,
                    modifier = Modifier.testTag("dashboard_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (!welcomeTitle.isNullOrBlank()) {
            item {
                val holidayGreeting = remember(settings.weekendDaysOff, settings.holidaysText) {
                    com.example.util.SchoolCalendarUtils.getHolidayGreeting(
                        QrAndGeoUtils.todayDateKey(),
                        settings
                    )
                }
                LoginGreetingBanner(
                    visible = true,
                    greetingTitle = welcomeTitle,
                    greetingSubtitle = welcomeSubtitle.orEmpty(),
                    onDismiss = onDismissWelcome,
                    holidayGreeting = holidayGreeting
                )
            }
        }

        item {
            OnlinePresenceSummaryCard(
                presences = presences,
                currentUid = currentUid,
                onClick = onOpenPresence
            )
        }

        item {
            InboxSummaryCard(
                messages = messages,
                currentUid = currentUid,
                onClick = onOpenInbox
            )
        }

        item {
            TodayScheduleBanner(settings = settings)
        }

        // Active Role & Multi-Device School Workspace Row
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (workspace.canManageSchool) {
                    FilterChip(
                        selected = appMode == AppMode.ADMIN,
                        onClick = { onChangeMode(AppMode.ADMIN) },
                        leadingIcon = {
                            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        label = { Text("Admin", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("mode_admin_chip")
                    )
                    FilterChip(
                        selected = appMode == AppMode.WALAS,
                        onClick = { onChangeMode(AppMode.WALAS) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Badge, contentDescription = null, modifier = Modifier.size(18.dp))
                        },
                        label = { Text("Walas", maxLines = 1, softWrap = false) },
                        modifier = Modifier.testTag("mode_walas_chip")
                    )
                } else {
                    Surface(
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        shape = RoundedCornerShape(50)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Badge,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = buildString {
                                    append(workspace.title.label)
                                    if (!workspace.assignedClass.isNullOrBlank()) append(" • ${QrAndGeoUtils.formatClassList(workspace.assignedClass)}")
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Spacer(Modifier.weight(1f))
                if (workspace.isOwner) {
                    OutlinedButton(
                        onClick = onJoinSchoolClick,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("join_school_button")
                    ) {
                        Icon(Icons.Rounded.Key, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Gabung", maxLines = 1, softWrap = false)
                    }
                } else {
                    OutlinedButton(
                        onClick = onLeaveSchoolClick,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("leave_school_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Keluar", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // School & Geofence Pill
        item {
            val deptList = remember(settings.departments) { settings.departmentList() }
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    color = if (locationState.withinRadius) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable(onClick = onOpenSettings)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                    ) {
                        if (settings.logoDataUrl.isNotBlank()) {
                            SchoolLogoView(
                                logoDataUrl = settings.logoDataUrl,
                                schoolName = settings.schoolName,
                                sizeDp = 24.dp
                            )
                        }
                        if (settings.foundationLogoDataUrl.isNotBlank()) {
                            SchoolLogoView(
                                logoDataUrl = settings.foundationLogoDataUrl,
                                schoolName = "Yayasan",
                                sizeDp = 24.dp
                            )
                        }
                        if (settings.foundationLogoDataUrl.isBlank() && settings.logoDataUrl.isBlank()) {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = if (locationState.withinRadius) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Text(
                            text = buildString {
                                append(settings.schoolName)
                                append(" • Radius ${settings.radiusInt()}m")
                                if (locationState.distanceToSchoolMeters != null) {
                                    append(" (${QrAndGeoUtils.formatDistance(locationState.distanceToSchoolMeters)})")
                                }
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = if (locationState.withinRadius) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (deptList.isNotEmpty()) {
                    androidx.compose.foundation.lazy.LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(deptList) { dept ->
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = dept,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (settings.homeBannerNote.isNotBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = settings.homeBannerNote,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    )
                }
            }
        }

        // Hero Action Card with Completion Ring
        item {
            val headlineText = settings.homeHeadline.trim().ifBlank { "Presensi Hari Ini" }
            val subtitleText = settings.homeSubtitle.trim().ifBlank {
                "Batas tepat waktu %02d:%02d".format(
                    settings.lateHourInt(),
                    settings.lateMinuteInt()
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.extraLarge)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.primary,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.88f)
                            )
                        )
                    )
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(158.dp)
                ) {
                    BannerImageView(
                        imageUrl = settings.homeBannerUrl,
                        fallbackResId = R.drawable.img_smk_students_banner_1797995896628,
                        contentDescription = "Siswa SMK di halaman sekolah",
                        alignment = Alignment.TopCenter,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color.Transparent,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.96f)
                                    )
                                )
                            )
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.94f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(12.dp)
                    ) {
                        Text(
                            text = if (settings.schoolName.contains("SMK", ignoreCase = true)) {
                                settings.schoolName
                            } else {
                                "SMK • ${settings.schoolName}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = headlineText,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.9f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = "${checkedInStudentIds.size} dari ${students.size} siswa",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = subtitleText,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.82f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        AttendanceProgressRing(
                            progress = progress,
                            label = "Hadir",
                            size = 86.dp
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        onClick = onStartCheckIn,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("hero_start_checkin_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Mulai Absensi QR, Peta & Wajah",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = onOpenKiosk,
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = Color.White.copy(alpha = 0.14f),
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("hero_open_kiosk_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Mode Kios (Absen Cepat)",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        // 2x2 KPI Grid
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetricCard(
                        title = "Hadir",
                        value = hadirCount.toString(),
                        subtitle = "Tepat waktu",
                        icon = Icons.Rounded.CheckCircle,
                        containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCard(
                        title = "Terlambat",
                        value = terlambatCount.toString(),
                        subtitle = "Lewat batas jam",
                        icon = Icons.Rounded.Schedule,
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    MetricCard(
                        title = "Izin / Sakit",
                        value = izinSakitCount.toString(),
                        subtitle = if (workspace.canViewReports) "Lihat laporan & %" else "Rekap hari ini",
                        icon = Icons.Rounded.Assessment,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.large)
                            .clickable(onClick = {
                                if (workspace.canViewReports) onOpenReports() else onOpenHistory()
                            })
                    )
                    MetricCard(
                        title = "Total Siswa",
                        value = students.size.toString(),
                        subtitle = when {
                            workspace.canManageSchool && appMode == AppMode.ADMIN -> "Buka Panel Admin"
                            workspace.canViewReports -> "Buka Panel Walas"
                            else -> QrAndGeoUtils.formatClassList(workspace.assignedClass).ifBlank { "Kelas tugas" }
                        },
                        icon = Icons.Rounded.Groups,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .weight(1f)
                            .clip(MaterialTheme.shapes.large)
                            .clickable(onClick = {
                                if (workspace.canViewReports) onOpenPanel() else onStartCheckIn()
                            })
                    )
                }
            }
        }

        // Recent Activity header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                Text(
                    text = "Aktivitas Terbaru",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.clickable(onClick = onOpenHistory)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = "Semua",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        if (todayRecords.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.EventNote,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = if (students.isEmpty()) {
                                "Muat 78 data siswa di Panel Admin"
                            } else {
                                "Belum ada absensi hari ini"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (students.isEmpty()) {
                                "Buka Panel Admin → Siswa → Muat untuk langsung memasukkan seluruh data siswa."
                            } else {
                                "Ketuk Mulai Absensi untuk memindai QR, peta, atau wajah."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(todayRecords.take(6), key = { it.id }) { rec ->
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = rec.studentName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${rec.className} • ${rec.timeText}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            StatusBadge(rec.parsedStatus)
                        }
                        Spacer(Modifier.height(8.dp))
                        VerificationSummaryRow(
                            qrVerified = rec.qrVerified,
                            locationVerified = rec.locationVerified,
                            faceVerified = rec.faceVerified
                        )
                    }
                }
            }
        }

        item { Spacer(Modifier.height(8.dp)) }
    }
}
