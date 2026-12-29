package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.WavingHand
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.UserPresence
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.util.HolidayGreeting
import com.example.util.QrAndGeoUtils

private enum class PresenceFilter(val label: String) {
    ALL("Semua"),
    ONLINE("Online"),
    STAFF("Guru/Petugas"),
    STUDENT("Siswa")
}

@Composable
fun LoginGreetingBanner(
    visible: Boolean,
    greetingTitle: String,
    greetingSubtitle: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    holidayGreeting: HolidayGreeting? = null
) {
    val cs = MaterialTheme.colorScheme
    val isHoliday = holidayGreeting != null
    val icon = when {
        holidayGreeting?.isMajorHoliday == true -> Icons.Rounded.Celebration
        isHoliday -> Icons.Rounded.BeachAccess
        else -> Icons.Rounded.WavingHand
    }
    val textColor = if (isHoliday) cs.onSecondaryContainer else cs.onPrimaryContainer

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + expandVertically(),
        exit = fadeOut() + shrinkVertically(),
        modifier = modifier
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = cs.secondaryContainer,
            tonalElevation = 2.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("login_greeting_banner")
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .background(
                        Brush.horizontalGradient(
                            if (isHoliday) {
                                listOf(
                                    cs.secondaryContainer,
                                    cs.tertiaryContainer.copy(alpha = 0.72f)
                                )
                            } else {
                                listOf(
                                    cs.primaryContainer.copy(alpha = 0.85f),
                                    cs.secondaryContainer.copy(alpha = 0.72f)
                                )
                            }
                        )
                    )
                    .padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp)
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            if (isHoliday) cs.onSecondaryContainer.copy(alpha = 0.12f)
                            else cs.primary.copy(alpha = 0.14f)
                        )
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isHoliday) cs.onSecondaryContainer else cs.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = greetingTitle,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = textColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = greetingSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = textColor.copy(alpha = 0.86f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (holidayGreeting != null) {
                        Spacer(Modifier.height(4.dp))
                        Surface(
                            color = cs.surface.copy(alpha = 0.65f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(1.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = holidayGreeting.headline,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = cs.onSecondaryContainer
                                )
                                Text(
                                    text = holidayGreeting.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = cs.onSecondaryContainer.copy(alpha = 0.9f)
                                )
                                if (holidayGreeting.items.size > 1) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.padding(top = 4.dp)
                                    ) {
                                        holidayGreeting.items.forEach { item ->
                                            Surface(
                                                color = cs.surface.copy(alpha = 0.72f),
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(1.dp),
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                                                ) {
                                                    Text(
                                                        text = "${item.badge} • ${item.dateRange}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.Bold,
                                                        color = cs.onSecondaryContainer
                                                    )
                                                    Text(
                                                        text = item.label,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = cs.onSecondaryContainer.copy(alpha = 0.92f)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("dismiss_greeting_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Tutup sapaan",
                        tint = textColor
                    )
                }
            }
        }
    }
}

@Composable
fun OnlinePresenceSummaryCard(
    presences: List<UserPresence>,
    currentUid: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val nowMs = System.currentTimeMillis()
    val onlineUsers = remember(presences, nowMs / 30000L) {
        presences.filter { p ->
            QrAndGeoUtils.isPresenceOnline(
                online = p.online,
                lastSeenMillis = (p.lastSeenAt ?: p.updatedAt ?: p.lastLoginAt)?.toDate()?.time ?: 0L,
                nowMillis = nowMs
            )
        }
    }
    val previewUsers = remember(onlineUsers, presences) {
        (onlineUsers.ifEmpty { presences }).take(4)
    }
    val onlineCount = onlineUsers.size
    val totalCount = presences.size
    val subtitleText = when {
        onlineCount > 0 -> onlineUsers.take(2).joinToString(", ") {
            if (it.uid == currentUid) "Anda" else it.displayName.substringBefore(" ")
        } + if (onlineCount > 2) " +${onlineCount - 2} lainnya" else ""
        totalCount > 0 -> "$totalCount akun pernah login di sekolah ini"
        else -> "Belum ada aktivitas login tercatat"
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("online_presence_card")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(
                        if (onlineCount > 0) Color(0xFFDCFCE7)
                        else MaterialTheme.colorScheme.surfaceContainerHigh
                    )
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(
                            if (onlineCount > 0) Color(0xFF16A34A)
                            else MaterialTheme.colorScheme.outline
                        )
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (onlineCount > 0) "$onlineCount Pengguna Sedang Login" else "Aktivitas Login ($totalCount)",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (previewUsers.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy((-8).dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    previewUsers.forEach { p ->
                        val isOn = onlineUsers.any { it.uid == p.uid }
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isOn) MaterialTheme.colorScheme.primaryContainer
                                    else MaterialTheme.colorScheme.surfaceContainerHighest
                                )
                                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
                        ) {
                            Text(
                                text = QrAndGeoUtils.initials(p.displayName).take(2),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (isOn) MaterialTheme.colorScheme.onPrimaryContainer
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Spacer(Modifier.width(4.dp))
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Lihat daftar pengguna login",
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun OnlinePresenceDialog(
    presences: List<UserPresence>,
    currentUid: String,
    canSeeEmail: Boolean,
    canSendMessage: Boolean = false,
    onSendMessageTo: ((UserPresence) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf(PresenceFilter.ALL) }
    val nowMs = System.currentTimeMillis()

    val enriched = remember(presences, nowMs / 15000L) {
        presences.map { p ->
            val seenMs = (p.lastSeenAt ?: p.updatedAt ?: p.lastLoginAt)?.toDate()?.time ?: 0L
            val loginMs = (p.lastLoginAt ?: p.updatedAt)?.toDate()?.time ?: seenMs
            Triple(p, QrAndGeoUtils.isPresenceOnline(p.online, seenMs, nowMs), seenMs to loginMs)
        }.sortedWith(
            compareByDescending<Triple<UserPresence, Boolean, Pair<Long, Long>>> { it.second }
                .thenByDescending { it.third.first }
        )
    }

    val onlineCount = remember(enriched) { enriched.count { it.second } }
    val staffCount = remember(enriched) { enriched.count { !it.first.parsedTitle.isStudent } }
    val studentCount = remember(enriched) { enriched.count { it.first.parsedTitle.isStudent } }

    val filtered = remember(enriched, filter) {
        when (filter) {
            PresenceFilter.ALL -> enriched
            PresenceFilter.ONLINE -> enriched.filter { it.second }
            PresenceFilter.STAFF -> enriched.filter { !it.first.parsedTitle.isStudent }
            PresenceFilter.STUDENT -> enriched.filter { it.first.parsedTitle.isStudent }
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
                .fillMaxHeight(0.84f)
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Devices,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pengguna Sedang Login",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$onlineCount aktif sekarang • ${presences.size} total akun tercatat",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup daftar login")
                    }
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PresenceFilter.entries) { f ->
                        val count = when (f) {
                            PresenceFilter.ALL -> enriched.size
                            PresenceFilter.ONLINE -> onlineCount
                            PresenceFilter.STAFF -> staffCount
                            PresenceFilter.STUDENT -> studentCount
                        }
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text("${f.label} ($count)", maxLines = 1, softWrap = false) }
                        )
                    }
                }

                if (filtered.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Text(
                            text = "Belum ada pengguna pada filter ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(filtered, key = { it.first.uid }) { (item, isOnline, times) ->
                            val isSelf = item.uid == currentUid
                            val (seenMs, loginMs) = times
                            val classText = QrAndGeoUtils.formatClassList(item.assignedClass)
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (isOnline) MaterialTheme.colorScheme.surfaceContainerLow
                                else MaterialTheme.colorScheme.surfaceContainerLowest,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Box(modifier = Modifier.size(42.dp)) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier
                                                .size(42.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (isOnline) MaterialTheme.colorScheme.primaryContainer
                                                    else MaterialTheme.colorScheme.surfaceContainerHigh
                                                )
                                        ) {
                                            Text(
                                                text = QrAndGeoUtils.initials(item.displayName),
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (isOnline) MaterialTheme.colorScheme.onPrimaryContainer
                                                else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomEnd)
                                                .size(12.dp)
                                                .clip(CircleShape)
                                                .background(if (isOnline) Color(0xFF16A34A) else MaterialTheme.colorScheme.outlineVariant)
                                                .border(2.dp, MaterialTheme.colorScheme.surface, CircleShape)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Text(
                                                text = item.displayName + if (isSelf) " (Anda)" else "",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.weight(1f, fill = false)
                                            )
                                        }
                                        Text(
                                            text = buildString {
                                                append(item.parsedTitle.label)
                                                if (classText.isNotBlank()) append(" • $classText")
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (canSeeEmail && item.email.isNotBlank()) {
                                            Text(
                                                text = item.email,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (item.platform == "WEB") Icons.Rounded.Language else Icons.Rounded.PhoneAndroid,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = buildString {
                                                    append(if (item.platform == "WEB") "Web" else "Android")
                                                    append(" • ")
                                                    append(if (isOnline) "Online" else "Terakhir ${QrAndGeoUtils.formatRelativeTimeId(seenMs, nowMs)}")
                                                    if (loginMs > 0L) append(" • Login ${QrAndGeoUtils.formatRelativeTimeId(loginMs, nowMs)}")
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isOnline) Color(0xFF15803D) else MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (canSendMessage && onSendMessageTo != null && !isSelf) {
                                        IconButton(
                                            onClick = { onSendMessageTo(item) },
                                            modifier = Modifier.testTag("presence_send_msg_${item.uid}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                                contentDescription = "Kirim pesan ke ${item.displayName}",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
