package com.example.ui.screens

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DeviceLocationState
import com.example.data.SchoolSettings
import com.example.ui.components.CampusMapView
import com.example.ui.components.StudentAvatarView
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.LocationHelper
import com.example.util.QrAndGeoUtils

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    userEmail: String,
    settings: SchoolSettings,
    locationState: DeviceLocationState,
    isBusy: Boolean,
    onBack: () -> Unit,
    onSave: (
        schoolName: String,
        lat: Double,
        lon: Double,
        radiusMeters: Int,
        lateHour: Int,
        lateMinute: Int
    ) -> Unit,
    onSignOut: () -> Unit,
    canEditSchool: Boolean = true,
    userName: String = "",
    userRoleLabel: String = "",
    profilePhotoUrl: String = "",
    onSaveProfilePhoto: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var schoolName by remember(settings.schoolName) { mutableStateOf(settings.schoolName) }
    var lat by remember(settings.latitude) { mutableDoubleStateOf(settings.latitude) }
    var lon by remember(settings.longitude) { mutableDoubleStateOf(settings.longitude) }
    var radiusSlider by remember(settings.radiusMeters) { mutableFloatStateOf(settings.radiusInt().toFloat()) }
    var lateHour by remember(settings.lateAfterHour) { mutableIntStateOf(settings.lateHourInt()) }
    var lateMinute by remember(settings.lateAfterMinute) { mutableIntStateOf(settings.lateMinuteInt()) }
    var photoDraft by remember(profilePhotoUrl) { mutableStateOf(profilePhotoUrl) }
    var photoUrlInput by remember(profilePhotoUrl) {
        mutableStateOf(if (profilePhotoUrl.startsWith("https://")) profilePhotoUrl else "")
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val encoded = QrAndGeoUtils.encodeLogoDataUrl(context, uri)
            if (!encoded.isNullOrBlank()) {
                photoDraft = encoded
                photoUrlInput = ""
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { innerPadding ->
        Column(
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            // Staff profile photo card (available for Admin, Walas, and Petugas)
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Profil & Foto Petugas",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StudentAvatarView(
                            photoUrl = photoDraft,
                            name = userName.ifBlank { userEmail.ifBlank { "P" } },
                            sizeDp = 68.dp,
                            borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = userName.ifBlank { userEmail.substringBefore("@").ifBlank { "Pengguna" } },
                                style = MaterialTheme.typography.titleSmall
                            )
                            if (userRoleLabel.isNotBlank()) {
                                Text(
                                    text = userRoleLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            if (userEmail.isNotBlank()) {
                                Text(
                                    text = userEmail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_pick_avatar_button")
                        ) {
                            Icon(Icons.Rounded.PhotoCamera, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Pilih Foto")
                        }
                        OutlinedButton(
                            onClick = {
                                photoDraft = ""
                                photoUrlInput = ""
                            },
                            enabled = photoDraft.isNotBlank(),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("settings_clear_avatar_button")
                        ) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = "Hapus foto", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Hapus")
                        }
                    }
                    OutlinedTextField(
                        value = photoUrlInput,
                        onValueChange = { raw ->
                            photoUrlInput = raw
                            val safe = QrAndGeoUtils.safeLogoUrl(raw)
                            if (safe.startsWith("https://")) {
                                photoDraft = safe
                            }
                        },
                        label = { Text("Atau tempel URL foto (https://...)") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_avatar_url_input")
                    )
                    Button(
                        onClick = {
                            val finalUrl = if (photoUrlInput.isNotBlank()) {
                                QrAndGeoUtils.safeLogoUrl(photoUrlInput)
                            } else {
                                photoDraft
                            }
                            onSaveProfilePhoto(finalUrl)
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_save_avatar_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Simpan Foto Profil")
                    }
                }
            }

            OutlinedTextField(
                value = schoolName,
                onValueChange = { schoolName = it.take(100) },
                label = { Text("Nama Sekolah") },
                enabled = canEditSchool,
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_school_name_input")
            )

            // Map center picker
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Titik Lokasi Geofence Sekolah",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Ketuk pada peta untuk memindahkan pusat lokasi absensi.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                CampusMapView(
                    schoolLat = lat,
                    schoolLon = lon,
                    schoolName = schoolName.ifBlank { "Sekolah" },
                    radiusMeters = radiusSlider.toInt(),
                    userLat = locationState.latitude,
                    userLon = locationState.longitude,
                    allowTapToMoveSchool = canEditSchool,
                    onSchoolLocationPicked = { pickedLat, pickedLon ->
                        if (canEditSchool) {
                            lat = pickedLat
                            lon = pickedLon
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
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
                                    onResult = { newLat, newLon, _ ->
                                        lat = newLat
                                        lon = newLon
                                    },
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("use_my_location_button")
                    ) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Lokasi Saya")
                    }
                }
            }

            // Radius slider
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Radius Absensi",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = "${radiusSlider.toInt()} m",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Slider(
                        value = radiusSlider,
                        onValueChange = { radiusSlider = it },
                        enabled = canEditSchool,
                        valueRange = 20f..1000f,
                        steps = 19,
                        modifier = Modifier.testTag("radius_slider")
                    )
                }
            }

            // Late cutoff time stepper
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Batas Jam Tepat Waktu",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        StepperBox(
                            label = "Jam",
                            valueText = "%02d".format(lateHour),
                            onDecrement = { lateHour = (lateHour + 23) % 24 },
                            onIncrement = { lateHour = (lateHour + 1) % 24 }
                        )
                        Text(
                            text = ":",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                        StepperBox(
                            label = "Menit",
                            valueText = "%02d".format(lateMinute),
                            onDecrement = { lateMinute = (lateMinute + 55) % 60 },
                            onIncrement = { lateMinute = (lateMinute + 5) % 60 }
                        )
                    }
                }
            }

            if (canEditSchool) {
                Button(
                    onClick = {
                        onSave(
                            schoolName.trim().ifBlank { "HadirKu" },
                            lat,
                            lon,
                            radiusSlider.toInt(),
                            lateHour,
                            lateMinute
                        )
                    },
                    enabled = !isBusy,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_settings_button")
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
                        Text("Simpan Pengaturan")
                    }
                }
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Hanya Admin sekolah yang dapat mengubah titik lokasi, radius, dan batas jam.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            // Account & Sign Out
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(16.dp)
                ) {
                    Text(
                        text = "Akun Google",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = userEmail.ifBlank { "Akun terhubung" },
                        style = MaterialTheme.typography.bodyMedium,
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
                            .testTag("sign_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.sign_out))
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StepperBox(
    label: String,
    valueText: String,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onDecrement) {
                Icon(Icons.Rounded.Remove, contentDescription = "Kurangi $label")
            }
            Text(
                text = valueText,
                fontFamily = JetBrainsMonoFontFamily,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            IconButton(onClick = onIncrement) {
                Icon(Icons.Rounded.Add, contentDescription = "Tambah $label")
            }
        }
    }
}
