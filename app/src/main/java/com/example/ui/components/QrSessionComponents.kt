package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.StopCircle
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.ActiveWorkspace
import com.example.data.AttendanceRecord
import com.example.data.DeviceLocationState
import com.example.data.QrCheckInSession
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocationHelper
import com.example.util.QrAndGeoUtils
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val DURATION_OPTIONS = listOf(30, 60, 120, 240)

@Composable
fun ShowQrSessionDialog(
    workspace: ActiveWorkspace,
    availableClasses: List<String>,
    qrSessions: List<QrCheckInSession>,
    records: List<AttendanceRecord>,
    currentUid: String,
    isBusy: Boolean,
    onCreateSession: (targetClass: String, requireGps: Boolean, durationMinutes: Int, onDone: (QrCheckInSession) -> Unit) -> Unit,
    onRotateSession: (session: QrCheckInSession, durationMinutes: Int, onDone: (QrCheckInSession) -> Unit) -> Unit,
    onUpdateOptions: (session: QrCheckInSession, targetClass: String, requireGps: Boolean, durationMinutes: Int, onDone: (QrCheckInSession) -> Unit) -> Unit,
    onCloseSession: (session: QrCheckInSession, onDone: () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val todayKey = remember { QrAndGeoUtils.todayDateKey() }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val scopedClasses = remember(workspace.isClassScopedOfficer, workspace.assignedClass) {
        if (workspace.isClassScopedOfficer) QrAndGeoUtils.parseClassList(workspace.assignedClass) else emptyList()
    }
    val classOptions = remember(workspace.isClassScopedOfficer, scopedClasses, availableClasses) {
        if (workspace.isClassScopedOfficer && scopedClasses.isNotEmpty()) {
            scopedClasses
        } else {
            listOf("ALL") + availableClasses.distinct().sorted()
        }
    }

    val activeSession = remember(qrSessions, currentUid, todayKey, nowMs) {
        val todaySessions = qrSessions.filter {
            it.active && it.dateKey == todayKey && !it.isExpired(nowMs)
        }
        todaySessions.firstOrNull { it.createdByUid == currentUid }
            ?: todaySessions.firstOrNull()
    }

    var selectedClass by remember(activeSession?.targetClass, classOptions) {
        mutableStateOf(
            activeSession?.targetClass?.takeIf { it.isNotBlank() && it in classOptions }
                ?: classOptions.firstOrNull()
                ?: "ALL"
        )
    }
    var requireGps by remember(activeSession?.requireGps) {
        mutableStateOf(activeSession?.requireGps ?: false)
    }
    var durationMinutes by remember { mutableIntStateOf(120) }

    val qrPayload = remember(activeSession?.ownerId, activeSession?.effectiveId, activeSession?.token) {
        activeSession?.buildQrPayload().orEmpty()
    }
    val qrBitmap = remember(qrPayload) {
        if (qrPayload.isNotBlank()) QrAndGeoUtils.generateQrBitmap(qrPayload, 640) else null
    }
    val checkedInCount = remember(records, activeSession?.effectiveId, todayKey) {
        if (activeSession == null) 0
        else records.count { it.dateKey == todayKey && it.qrSessionId == activeSession.effectiveId }
    }
    val expiryText = remember(activeSession?.expiresAtMs, nowMs) {
        val exp = activeSession?.expiresAtMs ?: 0L
        if (exp <= 0L) "-"
        else {
            val sdf = SimpleDateFormat("HH:mm", Locale.forLanguageTag("id-ID"))
            val remainMin = ((exp - nowMs) / 60_000L).coerceAtLeast(0L)
            "${sdf.format(Date(exp))} WIB ($remainMin mnt lagi)"
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Tampilkan QR Absensi",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Siswa scan kode ini dari akun mereka",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }

                // Target class selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Sasaran Kelas",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        classOptions.forEach { cls ->
                            val label = if (cls.equals("ALL", ignoreCase = true)) "Semua Kelas" else cls
                            FilterChip(
                                selected = selectedClass.equals(cls, ignoreCase = true),
                                onClick = {
                                    selectedClass = cls
                                    if (activeSession != null) {
                                        onUpdateOptions(activeSession, cls, requireGps, durationMinutes) {}
                                    }
                                },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                // Duration selector
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Masa Berlaku Sesi",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        DURATION_OPTIONS.forEach { mins ->
                            val label = if (mins >= 60) "${mins / 60} jam" else "$mins mnt"
                            FilterChip(
                                selected = durationMinutes == mins,
                                onClick = { durationMinutes = mins },
                                label = { Text(label) }
                            )
                        }
                    }
                }

                // GPS requirement switch
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Wajib GPS dalam radius sekolah",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = if (requireGps) "Siswa harus berada di area sekolah" else "Siswa dapat absen dari mana saja selama punya QR",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = requireGps,
                            onCheckedChange = { checked ->
                                requireGps = checked
                                if (activeSession != null) {
                                    onUpdateOptions(activeSession, selectedClass, checked, durationMinutes) {}
                                }
                            }
                        )
                    }
                }

                if (activeSession == null) {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCode2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(52.dp)
                            )
                            Text(
                                text = "Belum ada sesi QR aktif hari ini",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                textAlign = TextAlign.Center
                            )
                            Text(
                                text = "Buat sesi QR agar siswa bisa langsung memindai layar ini untuk mencatat kehadiran.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = {
                                    onCreateSession(selectedClass, requireGps, durationMinutes) {}
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("create_qr_session_button")
                            ) {
                                if (isBusy) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text("Tampilkan QR Sekarang")
                                }
                            }
                        }
                    }
                } else {
                    // Active QR display card
                    Surface(
                        shape = MaterialTheme.shapes.extraLarge,
                        color = Color.White,
                        tonalElevation = 1.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.extraLarge)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(16.dp)
                        ) {
                            if (qrBitmap != null) {
                                Image(
                                    bitmap = qrBitmap.asImageBitmap(),
                                    contentDescription = "Kode QR Absensi Petugas",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(240.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White)
                                )
                            } else {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.size(240.dp)
                                ) {
                                    CircularProgressIndicator()
                                }
                            }
                            Text(
                                text = if (activeSession.targetClass.equals("ALL", ignoreCase = true)) {
                                    "Semua Kelas • ${activeSession.dateKey}"
                                } else {
                                    "Kelas ${activeSession.targetClass} • ${activeSession.dateKey}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFF0F172A)
                            )
                            Text(
                                text = "Token: ${activeSession.token}",
                                fontFamily = JetBrainsMonoFontFamily,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF475569)
                            )
                        }
                    }

                    // Stats row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.People,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "$checkedInCount siswa",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                    Text(
                                        text = "Sudah scan QR ini",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier.weight(1f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(10.dp)
                            ) {
                                Icon(
                                    Icons.Rounded.Schedule,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column {
                                    Text(
                                        text = "Berlaku s/d",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                    Text(
                                        text = expiryText,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = { onRotateSession(activeSession, durationMinutes) {} },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("rotate_qr_session_button")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Perbarui QR", maxLines = 1, softWrap = false)
                        }
                        OutlinedButton(
                            onClick = { onCloseSession(activeSession) {} },
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("close_qr_session_button")
                        ) {
                            Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tutup Sesi", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun StudentScanQrDialog(
    locationState: DeviceLocationState,
    isBusy: Boolean,
    onRequestLocation: () -> Unit,
    onScanQr: (raw: String, onDone: (Result<AttendanceRecord>) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var hasLocationPermission by remember {
        mutableStateOf(LocationHelper.hasLocationPermission(context))
    }
    var manualCode by remember { mutableStateOf("") }
    var lastScannedRaw by remember { mutableStateOf("") }
    var lastScanTime by remember { mutableLongStateOf(0L) }
    var submitting by remember { mutableStateOf(false) }
    var resultMessage by remember { mutableStateOf<String?>(null) }
    var resultSuccess by remember { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasCameraPermission = granted }

    val locationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        val granted = perms[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            perms[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (granted) onRequestLocation()
    }

    LaunchedEffect(hasLocationPermission) {
        if (hasLocationPermission && locationState.latitude == null && !locationState.locating) {
            onRequestLocation()
        }
    }

    val submitPayload: (String) -> Unit = { raw ->
        val trimmed = raw.trim()
        if (trimmed.isNotBlank() && !submitting && !isBusy) {
            submitting = true
            resultMessage = null
            onScanQr(trimmed) { res ->
                submitting = false
                res.fold(
                    onSuccess = { rec ->
                        resultSuccess = true
                        resultMessage = "Berhasil absen! Status ${rec.parsedStatus.label} pukul ${rec.timeText}."
                    },
                    onFailure = { e ->
                        resultSuccess = false
                        resultMessage = e.message ?: "Gagal memproses kode QR."
                    }
                )
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 24.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QrCodeScanner,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = "Scan QR Petugas",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Arahkan kamera ke QR absensi di layar petugas",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup")
                    }
                }

                // GPS status strip
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = if (locationState.withinRadius) {
                        MaterialTheme.colorScheme.tertiaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerLow
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MyLocation,
                            contentDescription = null,
                            tint = if (locationState.withinRadius) {
                                MaterialTheme.colorScheme.onTertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = when {
                                locationState.locating -> "Mencari lokasi GPS…"
                                locationState.latitude != null && locationState.withinRadius ->
                                    "Dalam radius sekolah (${locationState.distanceToSchoolMeters ?: 0} m)"
                                locationState.latitude != null ->
                                    "Di luar radius sekolah (${locationState.distanceToSchoolMeters ?: 0} m)"
                                else -> "GPS belum aktif (opsional kecuali diwajibkan petugas)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (hasLocationPermission) onRequestLocation()
                                else locationLauncher.launch(
                                    arrayOf(
                                        Manifest.permission.ACCESS_FINE_LOCATION,
                                        Manifest.permission.ACCESS_COARSE_LOCATION
                                    )
                                )
                            }
                        ) {
                            Text("Perbarui")
                        }
                    }
                }

                // Camera Scanner
                if (hasCameraPermission) {
                    QrScannerView(
                        onQrDetected = { raw ->
                            val now = System.currentTimeMillis()
                            if (raw != lastScannedRaw || now - lastScanTime > 4000L) {
                                lastScannedRaw = raw
                                lastScanTime = now
                                submitPayload(raw)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(270.dp)
                            .clip(MaterialTheme.shapes.large)
                    )
                } else {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(36.dp)
                            )
                            Text(
                                text = "Izinkan akses kamera untuk memindai QR Absensi petugas.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            Button(
                                onClick = { cameraLauncher.launch(Manifest.permission.CAMERA) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Aktifkan Kamera")
                            }
                        }
                    }
                }

                if (submitting || isBusy) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Text("Memverifikasi kode QR & mencatat kehadiran…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                if (resultMessage != null) {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (resultSuccess) {
                            MaterialTheme.colorScheme.tertiaryContainer
                        } else {
                            MaterialTheme.colorScheme.errorContainer
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(12.dp)
                        ) {
                            Icon(
                                imageVector = if (resultSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (resultSuccess) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                }
                            )
                            Text(
                                text = resultMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Medium,
                                color = if (resultSuccess) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onErrorContainer
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // Manual fallback input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Atau tempel kode QR secara manual",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = manualCode,
                        onValueChange = { manualCode = it },
                        placeholder = { Text("HADIRKU_CHECKIN:...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("student_manual_qr_input")
                    )
                    Button(
                        onClick = { submitPayload(manualCode) },
                        enabled = manualCode.isNotBlank() && !submitting && !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("student_manual_qr_submit")
                    ) {
                        Text("Kirim Absensi")
                    }
                }
            }
        }
    }
}
