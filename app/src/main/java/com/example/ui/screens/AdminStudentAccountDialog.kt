package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.ManageAccounts
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Student
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun StudentAccountDialog(
    student: Student,
    schoolName: String,
    schoolCode: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveEmail: (String) -> Unit,
    onResetLink: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var emailInput by remember(student.id, student.linkedEmail) {
        mutableStateOf(student.linkedEmail.orEmpty())
    }
    var localError by remember { mutableStateOf<String?>(null) }

    val isLinked = !student.linkedUid.isNullOrBlank()
    val hasPrelink = !student.linkedEmail.isNullOrBlank() && !isLinked
    val statusText = when {
        isLinked -> "Akun Google Tertaut"
        hasPrelink -> "Siap Auto-Login"
        else -> "Belum Diatur"
    }
    val statusContainer = when {
        isLinked -> MaterialTheme.colorScheme.tertiaryContainer
        hasPrelink -> MaterialTheme.colorScheme.secondaryContainer
        else -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val statusContent = when {
        isLinked -> MaterialTheme.colorScheme.onTertiaryContainer
        hasPrelink -> MaterialTheme.colorScheme.onSecondaryContainer
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    val loginShareText = remember(student, schoolName, schoolCode, emailInput) {
        buildString {
            appendLine("Info Login Portal Siswa - $schoolName (HadirKu)")
            appendLine("Nama: ${student.name} (${student.className})")
            appendLine("NIPD: ${student.nis}")
            if (!student.nisn.isNullOrBlank()) appendLine("NISN: ${student.nisn}")
            if (schoolCode.isNotBlank()) appendLine("Kode Sekolah: $schoolCode")
            val activeEmail = emailInput.trim().lowercase()
            if (activeEmail.contains("@")) {
                appendLine()
                appendLine("Cara Cepat (Auto-Login):")
                appendLine("Masuk dengan Google memakai email: $activeEmail")
            } else {
                appendLine()
                appendLine("Cara Masuk:")
                appendLine("Login Google -> Gabung Sekolah -> tab Siswa -> masukkan Kode Sekolah, NIPD, dan NISN.")
            }
        }.trim()
    }

    AlertDialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        icon = {
            Icon(
                imageVector = Icons.Rounded.ManageAccounts,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = { Text("Atur Akun Siswa") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(student.name, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${student.className} • NIPD ${student.nis}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(4.dp))
                    Surface(
                        color = statusContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusContent,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = emailInput,
                    onValueChange = {
                        emailInput = it
                        localError = null
                    },
                    label = { Text("Email Google Siswa (Auto-Login)") },
                    placeholder = { Text("siswa@gmail.com") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_account_email_input")
                )
                Text(
                    text = if (isLinked) {
                        "Jika email diganti dan disimpan, tautan akun Google lama akan otomatis diputuskan dan diganti ke email baru."
                    } else {
                        "Saat siswa login dengan Google memakai email ini, siswa langsung masuk ke Portal Siswa tanpa mengetik Kode Sekolah."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                localError?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }

                Card(
                    shape = RoundedCornerShape(12.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(10.dp)
                    ) {
                        Text(
                            "Info Login Alternatif",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Kode: ${schoolCode.ifBlank { "-" }}  •  NIPD: ${student.nis}" +
                                if (!student.nisn.isNullOrBlank()) "\nNISN: ${student.nisn}" else "",
                            fontFamily = JetBrainsMonoFontFamily,
                            style = MaterialTheme.typography.labelSmall
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(top = 6.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Info Login Siswa", loginShareText))
                                    onNotify("Info login ${student.name} disalin.")
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Salin", maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = {
                                    val intent = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_TEXT, loginShareText)
                                    }
                                    context.startActivity(Intent.createChooser(intent, "Bagikan Info Login Siswa"))
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Bagikan", maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }

                if (isLinked || !student.linkedEmail.isNullOrBlank()) {
                    OutlinedButton(
                        onClick = onResetLink,
                        enabled = !isBusy,
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("student_account_reset_button")
                    ) {
                        Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Putuskan / Reset Akun", maxLines = 1, softWrap = false)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val clean = emailInput.trim().lowercase()
                    if (clean.isNotBlank() && (!clean.contains("@") || clean.length < 5)) {
                        localError = "Format email Google belum valid."
                        return@Button
                    }
                    onSaveEmail(clean)
                },
                enabled = !isBusy,
                modifier = Modifier.testTag("student_account_save_button")
            ) {
                Text(if (isBusy) "Menyimpan..." else "Simpan Akun")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isBusy) {
                Text("Tutup")
            }
        }
    )
}
