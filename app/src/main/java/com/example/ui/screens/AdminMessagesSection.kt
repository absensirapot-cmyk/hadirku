package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.MessagePriority
import com.example.data.SchoolMessage
import com.example.data.UserPresence
import com.example.util.QrAndGeoUtils

private enum class RecipientFilter(val label: String) {
    ALL("Semua Akun"),
    ONLINE("Online"),
    STAFF("Guru/Petugas"),
    STUDENT("Siswa")
}

@Composable
fun AdminMessagesSection(
    presences: List<UserPresence>,
    messages: List<SchoolMessage>,
    currentUid: String,
    isBusy: Boolean,
    onSendMessage: (
        recipientUid: String,
        recipientName: String,
        recipientTitle: String?,
        recipientClass: String?,
        title: String,
        body: String,
        priority: MessagePriority,
        onDone: () -> Unit
    ) -> Unit,
    onDeleteMessage: (SchoolMessage) -> Unit,
    onNotify: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val cs = MaterialTheme.colorScheme
    val nowMs = System.currentTimeMillis()
    var recipientFilter by remember { mutableStateOf(RecipientFilter.ALL) }
    var selectedUid by remember { mutableStateOf(SchoolMessage.BROADCAST_UID) }
    var priority by remember { mutableStateOf(MessagePriority.NORMAL) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<SchoolMessage?>(null) }

    val otherUsers = remember(presences, currentUid) {
        presences.filter { it.uid != currentUid }
    }
    val enrichedUsers = remember(otherUsers, nowMs / 30000L) {
        otherUsers.map { p ->
            val seenMs = (p.lastSeenAt ?: p.updatedAt ?: p.lastLoginAt)?.toDate()?.time ?: 0L
            p to QrAndGeoUtils.isPresenceOnline(p.online, seenMs, nowMs)
        }.sortedByDescending { it.second }
    }
    val filteredUsers = remember(enrichedUsers, recipientFilter) {
        when (recipientFilter) {
            RecipientFilter.ALL -> enrichedUsers
            RecipientFilter.ONLINE -> enrichedUsers.filter { it.second }
            RecipientFilter.STAFF -> enrichedUsers.filter { !it.first.parsedTitle.isStudent }
            RecipientFilter.STUDENT -> enrichedUsers.filter { it.first.parsedTitle.isStudent }
        }
    }
    val selectedPresence = remember(selectedUid, otherUsers) {
        otherUsers.firstOrNull { it.uid == selectedUid }
    }
    val onlineCount = remember(enrichedUsers) { enrichedUsers.count { it.second } }

    LazyColumn(
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = modifier.fillMaxSize()
    ) {
        // Compose Card
        item {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = null,
                            tint = cs.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Kirim Pesan ke Pengguna Aktif",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "$onlineCount sedang online • ${otherUsers.size} akun aktif tercatat",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(RecipientFilter.entries) { f ->
                            FilterChip(
                                selected = recipientFilter == f,
                                onClick = { recipientFilter = f },
                                label = { Text(f.label, maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    // Recipient selector
                    Surface(
                        color = if (selectedUid == SchoolMessage.BROADCAST_UID) cs.primaryContainer.copy(alpha = 0.55f) else cs.surface,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { selectedUid = SchoolMessage.BROADCAST_UID }
                            .testTag("admin_msg_target_all")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Campaign,
                                contentDescription = null,
                                tint = cs.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Semua Pengguna Aktif (Siaran)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Kirim ke kotak pesan semua guru, petugas, dan siswa",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cs.onSurfaceVariant
                                )
                            }
                            if (selectedUid == SchoolMessage.BROADCAST_UID) {
                                Text(
                                    text = "Dipilih",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.primary
                                )
                            }
                        }
                    }

                    if (filteredUsers.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(filteredUsers, key = { it.first.uid }) { (p, isOnline) ->
                                val isSelected = selectedUid == p.uid
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedUid = p.uid },
                                    leadingIcon = {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(if (isOnline) Color(0xFF16A34A) else cs.outline)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = "${p.displayName} • ${p.parsedTitle.label}",
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                )
                            }
                        }
                    } else if (recipientFilter == RecipientFilter.ONLINE) {
                        Text(
                            text = "Saat ini belum ada pengguna lain yang online. Anda tetap bisa mengirim ke Semua Akun atau memilih dari tab Semua Akun.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }

                    Surface(
                        color = cs.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (selectedPresence == null) {
                                "Tujuan: Semua Pengguna Aktif (Broadcast)"
                            } else {
                                val cls = QrAndGeoUtils.formatClassList(selectedPresence.assignedClass)
                                "Tujuan: ${selectedPresence.displayName} • ${selectedPresence.parsedTitle.label}${if (cls.isNotBlank()) " ($cls)" else ""}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        MessagePriority.entries.forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(if (p == MessagePriority.PENTING) "Penting" else "Normal", maxLines = 1, softWrap = false) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it.take(100) },
                        label = { Text("Judul Pesan") },
                        placeholder = { Text("Mis. Pengumuman Ujian / Info Kehadiran") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_msg_title_input")
                    )

                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it.take(1500) },
                        label = { Text("Isi Pesan") },
                        placeholder = { Text("Tulis isi pesan yang akan masuk ke Kotak Pesan penerima...") },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_msg_body_input")
                    )

                    Button(
                        onClick = {
                            if (title.trim().isEmpty()) {
                                onNotify("Judul pesan wajib diisi.")
                                return@Button
                            }
                            if (body.trim().isEmpty()) {
                                onNotify("Isi pesan tidak boleh kosong.")
                                return@Button
                            }
                            onSendMessage(
                                selectedPresence?.uid ?: SchoolMessage.BROADCAST_UID,
                                selectedPresence?.displayName ?: "Semua Pengguna",
                                selectedPresence?.parsedTitle?.label ?: "ALL",
                                selectedPresence?.assignedClass,
                                title.trim(),
                                body.trim(),
                                priority
                            ) {
                                title = ""
                                body = ""
                                priority = MessagePriority.NORMAL
                            }
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("admin_msg_send_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = cs.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Kirim Pesan Sekarang")
                        }
                    }
                }
            }
        }

        // Sent History Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Riwayat Pesan Terkirim",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${messages.size} pesan",
                    style = MaterialTheme.typography.labelMedium,
                    color = cs.onSurfaceVariant
                )
            }
        }

        if (messages.isEmpty()) {
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = cs.surfaceContainerLow),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Mail,
                            contentDescription = null,
                            tint = cs.outline,
                            modifier = Modifier.size(34.dp)
                        )
                        Text("Belum ada pesan terkirim", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = "Pesan yang Anda kirim akan langsung masuk ke Kotak Pesan penerima di Android & Web.",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(messages, key = { it.id }) { msg ->
                val isImportant = msg.parsedPriority == MessagePriority.PENTING
                val timeMs = (msg.createdAt ?: msg.updatedAt)?.toDate()?.time ?: 0L
                val readCount = msg.readByUids.size

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = cs.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = msg.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (isImportant) {
                                Surface(
                                    color = cs.errorContainer,
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.PriorityHigh,
                                            contentDescription = null,
                                            tint = cs.onErrorContainer,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = "Penting",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = cs.onErrorContainer
                                        )
                                    }
                                }
                            }
                            IconButton(
                                onClick = { deleteTarget = msg },
                                modifier = Modifier.testTag("admin_msg_delete_${msg.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Hapus pesan",
                                    tint = cs.error
                                )
                            }
                        }

                        Text(
                            text = buildString {
                                append("Untuk: ")
                                append(if (msg.isBroadcast) "Semua Pengguna" else msg.recipientName)
                                val cls = QrAndGeoUtils.formatClassList(msg.recipientClass)
                                if (!msg.isBroadcast && cls.isNotBlank()) append(" ($cls)")
                                if (timeMs > 0L) append(" • ${QrAndGeoUtils.formatRelativeTimeId(timeMs, nowMs)}")
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = cs.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = msg.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurface
                        )

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = null,
                                tint = if (readCount > 0) Color(0xFF15803D) else cs.outline,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = when {
                                    readCount == 0 -> "Belum dibaca"
                                    msg.isBroadcast -> "Dibaca oleh $readCount pengguna"
                                    else -> "Sudah dibaca"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (readCount > 0) Color(0xFF15803D) else cs.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    deleteTarget?.let { msg ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Hapus Pesan?") },
            text = { Text("Pesan \"${msg.title}\" akan dihapus dari kotak pesan penerima.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteMessage(msg)
                    deleteTarget = null
                }) {
                    Text("Hapus", color = cs.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) {
                    Text("Batal")
                }
            }
        )
    }
}
