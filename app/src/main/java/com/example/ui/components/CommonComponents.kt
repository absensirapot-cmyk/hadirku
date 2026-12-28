package com.example.ui.components

import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.data.AttendanceStatus
import com.example.data.SchoolSettings
import com.example.data.Student
import com.example.data.Teacher
import com.example.data.TeacherRole
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.QrAndGeoUtils
import java.util.Locale

@Composable
fun statusColors(status: AttendanceStatus): Pair<Color, Color> {
    val cs = MaterialTheme.colorScheme
    return when (status) {
        AttendanceStatus.HADIR -> cs.tertiaryContainer to cs.onTertiaryContainer
        AttendanceStatus.TERLAMBAT -> cs.secondaryContainer to cs.onSecondaryContainer
        AttendanceStatus.IZIN -> cs.primaryContainer to cs.onPrimaryContainer
        AttendanceStatus.SAKIT -> cs.surfaceContainerHigh to cs.onSurface
        AttendanceStatus.ALPA -> cs.errorContainer to cs.onErrorContainer
    }
}

@Composable
fun StatusBadge(status: AttendanceStatus, modifier: Modifier = Modifier) {
    val (bg, fg) = statusColors(status)
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Text(
            text = status.label,
            color = fg,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun VerificationPill(
    label: String,
    icon: ImageVector,
    verified: Boolean,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val bg = if (verified) cs.tertiaryContainer else cs.surfaceContainer
    val fg = if (verified) cs.onTertiaryContainer else cs.onSurfaceVariant
    Surface(
        color = bg,
        shape = RoundedCornerShape(50),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = if (verified) Icons.Rounded.CheckCircle else icon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label,
                color = fg,
                style = MaterialTheme.typography.labelSmall,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(contentColor.copy(alpha = 0.14f))
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                color = contentColor,
                maxLines = 1
            )
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = contentColor.copy(alpha = 0.9f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = contentColor.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun AttendanceProgressRing(
    progress: Float,
    label: String,
    size: Dp = 84.dp,
    modifier: Modifier = Modifier
) {
    val animated by animateFloatAsState(
        targetValue = progress.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "ringProgress"
    )
    val trackColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
    val activeColor = MaterialTheme.colorScheme.secondaryContainer
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val strokeWidth = 8.dp.toPx()
            drawArc(
                color = trackColor,
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
            drawArc(
                color = activeColor,
                startAngle = -90f,
                sweepAngle = animated * 360f,
                useCenter = false,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = "${(animated * 100).toInt()}%",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
            )
        }
    }
}

@Composable
fun PercentBarCard(
    title: String,
    subtitle: String,
    percent: Float,
    accentColor: Color = MaterialTheme.colorScheme.tertiary,
    modifier: Modifier = Modifier
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.padding(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = String.format(Locale.US, "%.1f%%", percent),
                    fontFamily = JetBrainsMonoFontFamily,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            LinearProgressIndicator(
                progress = { (percent / 100f).coerceIn(0f, 1f) },
                color = accentColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50))
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun SchoolLogoView(
    logoDataUrl: String,
    schoolName: String,
    sizeDp: androidx.compose.ui.unit.Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val bmp = remember(logoDataUrl) { QrAndGeoUtils.decodeLogoBitmap(logoDataUrl) }
    val safeUrl = remember(logoDataUrl) { QrAndGeoUtils.safeLogoUrl(logoDataUrl) }
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (bmp != null || safeUrl.startsWith("https://")) Color.White else MaterialTheme.colorScheme.primaryContainer,
        modifier = modifier.size(sizeDp)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(3.dp)) {
            when {
                bmp != null -> Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Logo $schoolName",
                    modifier = Modifier.fillMaxSize()
                )
                safeUrl.startsWith("https://") -> coil.compose.AsyncImage(
                    model = safeUrl,
                    contentDescription = "Logo $schoolName",
                    modifier = Modifier.fillMaxSize()
                )
                else -> Text(
                    text = QrAndGeoUtils.initials(schoolName),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
        }
    }
}

@Composable
fun StudentAvatarView(
    photoUrl: String?,
    name: String,
    sizeDp: androidx.compose.ui.unit.Dp = 40.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    contentColor: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    borderColor: Color? = null,
    modifier: Modifier = Modifier
) {
    val cleanUrl = photoUrl.orEmpty()
    val bmp = remember(cleanUrl) { QrAndGeoUtils.decodeLogoBitmap(cleanUrl) }
    val safeUrl = remember(cleanUrl) { QrAndGeoUtils.safeLogoUrl(cleanUrl) }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(containerColor)
            .then(
                if (borderColor != null) Modifier.border(2.dp, borderColor, CircleShape)
                else Modifier
            )
    ) {
        when {
            bmp != null -> Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Foto profil $name",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            safeUrl.startsWith("https://") -> coil.compose.AsyncImage(
                model = safeUrl,
                contentDescription = "Foto profil $name",
                contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            else -> Text(
                text = QrAndGeoUtils.initials(name.ifBlank { "S" }),
                style = if (sizeDp >= 56.dp) MaterialTheme.typography.titleLarge else MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = contentColor
            )
        }
    }
}

@Composable
fun SchoolLetterheadCard(
    schoolName: String,
    logoDataUrl: String,
    letterheadHeader: String,
    letterheadAddress: String,
    letterheadContact: String,
    foundationLogoDataUrl: String = "",
    departments: String = "",
    modifier: Modifier = Modifier
) {
    val deptText = remember(departments) {
        departments.split(",", ";", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" • ")
    }
    val hasLeftLogo = logoDataUrl.isNotBlank() || foundationLogoDataUrl.isNotBlank()
    val hasRightLogo = logoDataUrl.isNotBlank() && foundationLogoDataUrl.isNotBlank()
    val leftLogoUrl = if (logoDataUrl.isNotBlank()) logoDataUrl else foundationLogoDataUrl
    val leftAlt = if (logoDataUrl.isNotBlank()) schoolName else "Yayasan"

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color.White,
        tonalElevation = 1.dp,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (hasLeftLogo) {
                    SchoolLogoView(
                        logoDataUrl = leftLogoUrl,
                        schoolName = leftAlt,
                        sizeDp = 50.dp
                    )
                }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.weight(1f)
                ) {
                    if (letterheadHeader.isNotBlank()) {
                        Text(
                            text = letterheadHeader.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = schoolName.ifBlank { "Nama Sekolah" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF102227),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (deptText.isNotEmpty()) {
                        Text(
                            text = deptText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = Color(0xFFB45309),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (letterheadAddress.isNotBlank()) {
                        Text(
                            text = letterheadAddress,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFF41585F),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (letterheadContact.isNotBlank()) {
                        Text(
                            text = letterheadContact,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF526A71),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                when {
                    hasRightLogo -> SchoolLogoView(
                        logoDataUrl = foundationLogoDataUrl,
                        schoolName = "Yayasan",
                        sizeDp = 50.dp
                    )
                    hasLeftLogo -> Spacer(Modifier.size(50.dp))
                }
            }
            Spacer(Modifier.height(10.dp))
            Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(Color(0xFF102227)))
            Spacer(Modifier.height(2.dp))
            Box(modifier = Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF102227)))
        }
    }
}

@Composable
fun QrCardDialog(
    student: Student,
    schoolName: String,
    settings: SchoolSettings? = null,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val effectiveSchoolName = settings?.schoolName ?: schoolName
    val logoDataUrl = settings?.logoDataUrl.orEmpty()
    val foundationLogoDataUrl = settings?.foundationLogoDataUrl.orEmpty()
    val departments = settings?.departments.orEmpty()
    val deptText = settings?.departmentList()?.joinToString(" • ").orEmpty()
    val letterheadHeader = settings?.letterheadHeader.orEmpty()
    val letterheadAddress = settings?.letterheadAddress.orEmpty()
    val qrValue = remember(student.qrCode, student.nis) {
        QrAndGeoUtils.effectiveQrCode(student.qrCode, student.nis)
    }
    val qrBitmap = remember(qrValue) {
        QrAndGeoUtils.generateQrBitmap(qrValue, 560)
    }
    val safeFileName = remember(student.nis) {
        "QR_${student.nis.replace(Regex("[^A-Za-z0-9_-]"), "_")}.png"
    }
    val downloadLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("image/png")
    ) { uri ->
        if (uri != null) {
            try {
                val printable = QrAndGeoUtils.generatePrintableQrCardBitmap(
                    studentName = student.name,
                    nipd = student.nis,
                    nisn = student.nisn,
                    className = student.className,
                    qrPayload = qrValue,
                    schoolName = effectiveSchoolName,
                    logoDataUrl = logoDataUrl,
                    letterheadHeader = letterheadHeader,
                    letterheadAddress = letterheadAddress,
                    foundationLogoDataUrl = foundationLogoDataUrl,
                    departments = departments
                )
                if (printable != null) {
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        printable.compress(Bitmap.CompressFormat.PNG, 100, out)
                    }
                    Toast.makeText(context, "Kartu QR disimpan ($safeFileName)", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Toast.makeText(context, "Gagal menyimpan QR: ${e.localizedMessage ?: "error"}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.padding(20.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Kartu QR Siswa",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (logoDataUrl.isNotBlank()) {
                        SchoolLogoView(logoDataUrl = logoDataUrl, schoolName = effectiveSchoolName, sizeDp = 32.dp)
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f, fill = false)) {
                        if (letterheadHeader.isNotBlank()) {
                            Text(
                                text = letterheadHeader,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = effectiveSchoolName,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (deptText.isNotEmpty()) {
                            Text(
                                text = deptText,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (foundationLogoDataUrl.isNotBlank()) {
                        SchoolLogoView(logoDataUrl = foundationLogoDataUrl, schoolName = "Yayasan", sizeDp = 32.dp)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(220.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color.White)
                        .border(
                            width = 2.dp,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(20.dp)
                        )
                        .padding(12.dp)
                ) {
                    if (qrBitmap != null) {
                        Image(
                            bitmap = qrBitmap.asImageBitmap(),
                            contentDescription = stringResource(R.string.cd_qr_code),
                            modifier = Modifier.size(196.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.QrCode2,
                            contentDescription = stringResource(R.string.cd_qr_code),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(120.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = student.name,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(student.className)
                        append(" • NIPD ${student.nis}")
                        if (!student.nisn.isNullOrBlank()) append("\nNISN ${student.nisn}")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(8.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "NIPD / QR: $qrValue",
                        fontFamily = JetBrainsMonoFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { downloadLauncher.launch(safeFileName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("download_qr_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = stringResource(R.string.cd_download_qr),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Download Kartu QR (PNG)")
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        val shareText = "Kartu Absensi HadirKu\nNama: ${student.name}\nNIPD: ${student.nis}\nNISN: ${student.nisn.orEmpty()}\nKelas: ${student.className}\nKode QR (NIPD): $qrValue"
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Bagikan Kartu QR"))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_qr_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_qr),
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Bagikan Kode")
                }
            }
        }
    }
}

@Composable
fun StudentFormDialog(
    initialStudent: Student?,
    onDismiss: () -> Unit,
    onSave: (
        nis: String,
        nisn: String?,
        name: String,
        className: String,
        qrCode: String,
        examRoom: String?,
        examNumber: String?,
        linkedEmail: String?,
        photoUrl: String?
    ) -> Unit
) {
    val context = LocalContext.current
    var nis by remember(initialStudent) { mutableStateOf(initialStudent?.nis ?: "") }
    var nisn by remember(initialStudent) { mutableStateOf(initialStudent?.nisn ?: "") }
    var name by remember(initialStudent) { mutableStateOf(initialStudent?.name ?: "") }
    var className by remember(initialStudent) { mutableStateOf(initialStudent?.className ?: "") }
    var qrCode by remember(initialStudent) {
        mutableStateOf(
            initialStudent?.let { QrAndGeoUtils.effectiveQrCode(it.qrCode, it.nis) } ?: ""
        )
    }
    var examNumber by remember(initialStudent) { mutableStateOf(initialStudent?.examNumber ?: "") }
    var examRoom by remember(initialStudent) { mutableStateOf(initialStudent?.examRoom ?: "") }
    var linkedEmail by remember(initialStudent) { mutableStateOf(initialStudent?.linkedEmail ?: "") }
    var photoUrl by remember(initialStudent) { mutableStateOf(initialStudent?.photoUrl.orEmpty()) }
    val alreadyClaimed = !initialStudent?.linkedUid.isNullOrBlank()
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = QrAndGeoUtils.encodeLogoDataUrl(context, uri)
            if (encoded != null) {
                photoUrl = encoded
                errorMsg = null
            } else {
                errorMsg = "Foto terlalu besar atau tidak valid. Gunakan gambar JPG/PNG/WebP yang lebih kecil."
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialStudent == null) "Tambah Siswa Baru" else "Ubah Data Siswa",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        StudentAvatarView(
                            photoUrl = photoUrl,
                            name = name.ifBlank { initialStudent?.name ?: "S" },
                            sizeDp = 56.dp,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            borderColor = MaterialTheme.colorScheme.primaryContainer
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = "Foto Profil Siswa",
                                style = MaterialTheme.typography.labelLarge
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        photoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("admin_pick_student_photo_button")
                                ) {
                                    Text(if (photoUrl.isBlank()) "Pilih Foto" else "Ganti")
                                }
                                if (photoUrl.isNotBlank()) {
                                    TextButton(
                                        onClick = { photoUrl = ""; errorMsg = null },
                                        modifier = Modifier.testTag("admin_remove_student_photo_button")
                                    ) {
                                        Text("Hapus")
                                    }
                                }
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = if (photoUrl.startsWith("data:")) "" else photoUrl,
                    onValueChange = { photoUrl = it.trim().take(200); errorMsg = null },
                    label = { Text("URL Foto Profil (https://, opsional)") },
                    placeholder = {
                        Text(
                            if (photoUrl.startsWith("data:")) "Foto tersimpan dari galeri"
                            else "https://sekolah.sch.id/foto-siswa.jpg"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_photo_url_input")
                )
                OutlinedTextField(
                    value = nis,
                    onValueChange = { nis = it; errorMsg = null },
                    label = { Text("NIPD / NIS") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_nis_input")
                )
                OutlinedTextField(
                    value = nisn,
                    onValueChange = { nisn = it; errorMsg = null },
                    label = { Text("NISN (opsional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_nisn_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Nama Lengkap") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_name_input")
                )
                OutlinedTextField(
                    value = className,
                    onValueChange = { className = it; errorMsg = null },
                    label = { Text("Kelas (mis. XII Asisten Farmasi)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_class_input")
                )
                OutlinedTextField(
                    value = linkedEmail,
                    onValueChange = { if (!alreadyClaimed) { linkedEmail = it.take(100); errorMsg = null } },
                    enabled = !alreadyClaimed,
                    label = {
                        Text(
                            if (alreadyClaimed) "Email Google (Sudah Tertaut)"
                            else "Email Google Siswa (Auto-Login, opsional)"
                        )
                    },
                    placeholder = { Text("siswa@gmail.com") },
                    supportingText = {
                        Text(
                            if (alreadyClaimed) "Untuk mengganti email, gunakan tombol Reset Tautan."
                            else "Siswa langsung masuk ke Portal Siswa saat login dengan email ini."
                        )
                    },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_email_input")
                )
                OutlinedTextField(
                    value = qrCode,
                    onValueChange = { qrCode = it; errorMsg = null },
                    label = { Text("Kode QR (otomatis NIPD)") },
                    placeholder = { Text(if (nis.isNotBlank()) nis.trim() else "Otomatis dari NIPD") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_qr_input")
                )
                OutlinedTextField(
                    value = examNumber,
                    onValueChange = { examNumber = it.take(40); errorMsg = null },
                    label = { Text("No. Peserta Ujian (opsional)") },
                    placeholder = { Text(if (nis.isNotBlank()) "Mis. PES-${nis.trim()}" else "Mis. PES-2026-001") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_exam_number_input")
                )
                OutlinedTextField(
                    value = examRoom,
                    onValueChange = { examRoom = it.take(40); errorMsg = null },
                    label = { Text("Ruang Ujian (opsional)") },
                    placeholder = { Text("Mis. Ruang 01 / Lab Komputer") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_exam_room_input")
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanNis = nis.trim()
                    val cleanNisn = nisn.trim().ifBlank { null }
                    val cleanName = name.trim()
                    val cleanClass = className.trim()
                    val cleanQr = qrCode.trim().ifBlank { cleanNis }
                    val cleanExamRoom = examRoom.trim().ifBlank { null }
                    val cleanExamNumber = examNumber.trim().ifBlank { null }
                    val cleanEmailRaw = linkedEmail.trim().lowercase()
                    val cleanPhoto = photoUrl.trim()
                    when {
                        cleanNis.isEmpty() -> errorMsg = "NIPD / NIS wajib diisi."
                        cleanName.length < 2 -> errorMsg = "Nama siswa minimal 2 karakter."
                        cleanClass.isEmpty() -> errorMsg = "Kelas wajib diisi."
                        cleanQr.length < 3 -> errorMsg = "Kode QR minimal 3 karakter."
                        !alreadyClaimed && cleanEmailRaw.isNotEmpty() && !cleanEmailRaw.contains("@") ->
                            errorMsg = "Format email Google siswa tidak valid."
                        cleanPhoto.isNotEmpty() && !cleanPhoto.startsWith("data:") && !cleanPhoto.startsWith("https://") ->
                            errorMsg = "URL foto profil harus diawali https://"
                        else -> onSave(
                            cleanNis,
                            cleanNisn,
                            cleanName,
                            cleanClass,
                            cleanQr,
                            cleanExamRoom,
                            cleanExamNumber,
                            if (alreadyClaimed) null else cleanEmailRaw,
                            cleanPhoto
                        )
                    }
                },
                modifier = Modifier.testTag("save_student_button")
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel))
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TeacherFormDialog(
    initialTeacher: Teacher?,
    availableClasses: List<String>,
    onDismiss: () -> Unit,
    onSave: (
        nip: String,
        name: String,
        role: TeacherRole,
        homeroomClass: String?,
        email: String?,
        subject: String?,
        phone: String?
    ) -> Unit
) {
    var nip by remember(initialTeacher) { mutableStateOf(initialTeacher?.nip ?: "") }
    var name by remember(initialTeacher) { mutableStateOf(initialTeacher?.name ?: "") }
    var role by remember(initialTeacher) { mutableStateOf(initialTeacher?.parsedRole ?: TeacherRole.WALAS) }
    var selectedClasses by remember(initialTeacher) {
        mutableStateOf(
            QrAndGeoUtils.parseClassList(initialTeacher?.homeroomClass).ifEmpty {
                if (initialTeacher == null) availableClasses.firstOrNull()?.let { listOf(it) } ?: emptyList()
                else emptyList()
            }
        )
    }
    var customClassInput by remember { mutableStateOf("") }
    val allClassOptions = remember(availableClasses, selectedClasses) {
        (availableClasses + selectedClasses)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }
            .sorted()
    }
    var email by remember(initialTeacher) { mutableStateOf(initialTeacher?.email ?: "") }
    var subject by remember(initialTeacher) { mutableStateOf(initialTeacher?.subject ?: "") }
    var phone by remember(initialTeacher) { mutableStateOf(initialTeacher?.phone ?: "") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialTeacher == null) "Tambah Data Guru" else "Ubah Data Guru",
                style = MaterialTheme.typography.headlineSmall
            )
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                OutlinedTextField(
                    value = nip,
                    onValueChange = { nip = it; errorMsg = null },
                    label = { Text("NIP / NUPTK") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_nip_input")
                )
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it; errorMsg = null },
                    label = { Text("Nama Lengkap Guru") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_name_input")
                )
                Text(
                    text = "Peran",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TeacherRole.entries.forEach { r ->
                        FilterChip(
                            selected = role == r,
                            onClick = { role = r },
                            label = { Text(r.label, maxLines = 1, softWrap = false) }
                        )
                    }
                }
                if (role == TeacherRole.WALAS) {
                    Text(
                        text = "Kelas Binaan (bisa pilih lebih dari 1 kelas)",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (allClassOptions.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            allClassOptions.forEach { cls ->
                                val isSelected = selectedClasses.any { it.equals(cls, ignoreCase = true) }
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        selectedClasses = if (isSelected) {
                                            selectedClasses.filterNot { it.equals(cls, ignoreCase = true) }
                                        } else {
                                            selectedClasses + cls
                                        }
                                        errorMsg = null
                                    },
                                    label = { Text(cls, maxLines = 1, softWrap = false) }
                                )
                            }
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = customClassInput,
                            onValueChange = { customClassInput = it },
                            label = { Text("Tambah kelas lain (pisahkan koma)") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(
                            onClick = {
                                val extras = QrAndGeoUtils.parseClassList(customClassInput)
                                if (extras.isNotEmpty()) {
                                    selectedClasses = QrAndGeoUtils.parseClassList(
                                        (selectedClasses + extras).joinToString(",")
                                    )
                                    customClassInput = ""
                                    errorMsg = null
                                }
                            },
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text("Tambah")
                        }
                    }
                    Text(
                        text = if (selectedClasses.isNotEmpty()) {
                            "Terpilih (${selectedClasses.size}): ${selectedClasses.joinToString(", ")}"
                        } else {
                            "Belum ada kelas binaan dipilih."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selectedClasses.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it.take(80) },
                    label = { Text("Mata Pelajaran Diampu (opsional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_subject_input")
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it.take(30) },
                    label = { Text("No. HP / WhatsApp (opsional)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("teacher_phone_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email (opsional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (errorMsg != null) {
                    Text(
                        text = errorMsg!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanNip = nip.trim()
                    val cleanName = name.trim()
                    val mergedClasses = QrAndGeoUtils.normalizeClassList(
                        (selectedClasses + QrAndGeoUtils.parseClassList(customClassInput)).joinToString(",")
                    )
                    when {
                        cleanNip.isEmpty() -> errorMsg = "NIP / NUPTK wajib diisi."
                        cleanName.length < 2 -> errorMsg = "Nama guru minimal 2 karakter."
                        else -> onSave(
                            cleanNip,
                            cleanName,
                            role,
                            if (role == TeacherRole.WALAS) mergedClasses.ifBlank { null } else null,
                            email.trim().ifBlank { null },
                            subject.trim().ifBlank { null },
                            phone.trim().ifBlank { null }
                        )
                    }
                },
                modifier = Modifier.testTag("save_teacher_button")
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.btn_cancel))
            }
        }
    )
}

@Composable
fun VerificationSummaryRow(
    qrVerified: Boolean,
    locationVerified: Boolean,
    faceVerified: Boolean,
    modifier: Modifier = Modifier
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = modifier
    ) {
        VerificationPill(label = "QR", icon = Icons.Rounded.QrCode2, verified = qrVerified)
        VerificationPill(label = "GPS", icon = Icons.Rounded.LocationOn, verified = locationVerified)
        VerificationPill(label = "Wajah", icon = Icons.Rounded.Face, verified = faceVerified)
    }
}
