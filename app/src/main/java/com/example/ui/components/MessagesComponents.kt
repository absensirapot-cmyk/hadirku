package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.PriorityHigh
import androidx.compose.material3.Button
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.MessagePriority
import com.example.data.SchoolMessage
import com.example.data.UserPresence
import com.example.util.QrAndGeoUtils

private enum class InboxFilter(val label: String) {
    ALL("Semua"),
    UNREAD("Belum Dibaca"),
    IMPORTANT("Penting"),
    SENT("Terkirim")
}

@Composable
fun InboxSummaryCard(
    messages: List<SchoolMessage>,
    currentUid: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val inboxItems = remember(messages, currentUid) {
        messages.filter {
            (it.isBroadcast || it.recipientUid == currentUid) && it.senderUid != currentUid
        }
    }
    val unreadCount = remember(inboxItems, currentUid) {
        inboxItems.count { !it.isReadBy(currentUid) }
    }
    val latest = inboxItems.firstOrNull() ?: messages.firstOrNull { it.senderUid == currentUid }
    val hasImportantUnread = remember(inboxItems, currentUid) {
        inboxItems.any { !it.isReadBy(currentUid) && it.parsedPriority == MessagePriority.PENTING }
    }

    val cs = MaterialTheme.colorScheme
    val iconBg = when {
        hasImportantUnread -> cs.errorContainer
        unreadCount > 0 -> cs.primaryContainer
        else -> cs.surfaceContainerHigh
    }
    val iconTint = when {
        hasImportantUnread -> cs.error
        unreadCount > 0 -> cs.primary
        else -> cs.onSurfaceVariant
    }

    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(
            containerColor = if (unreadCount > 0) cs.primaryContainer.copy(alpha = 0.32f) else cs.surfaceContainerLow
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick)
            .testTag("inbox_summary_card")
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
                    .background(iconBg)
            ) {
                Icon(
                    imageVector = if (unreadCount > 0) Icons.Rounded.MarkEmailUnread else Icons.Rounded.Mail,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = if (unreadCount > 0) "Kotak Pesan ($unreadCount baru)" else "Kotak Pesan",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = cs.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (unreadCount > 0) {
                        Surface(
                            color = if (hasImportantUnread) cs.error else cs.primary,
                            shape = RoundedCornerShape(50)
                        ) {
                            Text(
                                text = if (unreadCount > 99) "99+" else unreadCount.toString(),
                                color = if (hasImportantUnread) cs.onError else cs.onPrimary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                            )
                        }
                    }
                }
                Text(
                    text = when {
                        latest != null -> "${latest.title} • ${latest.senderName}"
                        else -> "Belum ada pesan masuk dari Admin"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = cs.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = "Buka kotak pesan",
                tint = cs.onSurfaceVariant
            )
        }
    }
}

@Composable
fun InboxDialog(
    messages: List<SchoolMessage>,
    currentUid: String,
    canCompose: Boolean,
    onMarkRead: (SchoolMessage) -> Unit,
    onMarkAllRead: (List<SchoolMessage>) -> Unit,
    onOpenCompose: () -> Unit,
    onReplyMessage: (SchoolMessage) -> Unit = {},
    onDismiss: () -> Unit
) {
    var filter by remember { mutableStateOf(InboxFilter.ALL) }
    var expandedId by remember { mutableStateOf<String?>(null) }
    val nowMs = System.currentTimeMillis()
    val cs = MaterialTheme.colorScheme

    val visibleItems = remember(messages, currentUid) {
        messages.filter { it.isBroadcast || it.recipientUid == currentUid || it.senderUid == currentUid }
    }
    val inboxItems = remember(visibleItems, currentUid) {
        visibleItems.filter { (it.isBroadcast || it.recipientUid == currentUid) && it.senderUid != currentUid }
    }
    val sentItems = remember(visibleItems, currentUid) {
        visibleItems.filter { it.senderUid == currentUid }
    }
    val unreadCount = remember(inboxItems, currentUid) {
        inboxItems.count { !it.isReadBy(currentUid) }
    }
    val importantCount = remember(inboxItems) {
        inboxItems.count { it.parsedPriority == MessagePriority.PENTING }
    }
    val repliesByParent = remember(visibleItems) {
        visibleItems
            .filter { !it.replyToMessageId.isNullOrBlank() }
            .groupBy { it.replyToMessageId.orEmpty() }
            .mapValues { (_, list) ->
                list.sortedBy { (it.createdAt ?: it.updatedAt)?.toDate()?.time ?: 0L }
            }
    }
    val filtered = remember(visibleItems, inboxItems, sentItems, filter, currentUid) {
        when (filter) {
            InboxFilter.ALL -> visibleItems
            InboxFilter.UNREAD -> inboxItems.filter { !it.isReadBy(currentUid) }
            InboxFilter.IMPORTANT -> inboxItems.filter { it.parsedPriority == MessagePriority.PENTING }
            InboxFilter.SENT -> sentItems
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = cs.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.86f)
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
                        imageVector = Icons.Rounded.Inbox,
                        contentDescription = null,
                        tint = cs.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Kotak Pesan",
                            style = MaterialTheme.typography.titleLarge,
                            color = cs.onSurface
                        )
                        Text(
                            text = if (unreadCount > 0) "$unreadCount belum dibaca • ${inboxItems.size} total pesan"
                            else "${inboxItems.size} total pesan • Semua terbaca",
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant
                        )
                    }
                    if (canCompose) {
                        IconButton(
                            onClick = onOpenCompose,
                            modifier = Modifier.testTag("inbox_compose_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Kirim pesan baru",
                                tint = cs.primary
                            )
                        }
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup kotak pesan")
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        items(InboxFilter.entries) { f ->
                            val count = when (f) {
                                InboxFilter.ALL -> visibleItems.size
                                InboxFilter.UNREAD -> unreadCount
                                InboxFilter.IMPORTANT -> importantCount
                                InboxFilter.SENT -> sentItems.size
                            }
                            FilterChip(
                                selected = filter == f,
                                onClick = { filter = f },
                                label = { Text("${f.label} ($count)", maxLines = 1, softWrap = false) }
                            )
                        }
                    }
                }

                if (unreadCount > 0) {
                    Row(
                        horizontalArrangement = Arrangement.End,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        TextButton(
                            onClick = { onMarkAllRead(inboxItems) },
                            modifier = Modifier.testTag("inbox_mark_all_read_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Tandai Semua Dibaca")
                        }
                    }
                }

                if (filtered.isEmpty()) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mail,
                                contentDescription = null,
                                tint = cs.outline,
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "Belum ada pesan di filter ini",
                                style = MaterialTheme.typography.titleSmall,
                                color = cs.onSurface
                            )
                            Text(
                                text = "Pesan dari Admin sekolah akan langsung tampil di sini secara real-time.",
                                style = MaterialTheme.typography.bodySmall,
                                color = cs.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        items(filtered, key = { it.id }) { msg ->
                            val isSentByMe = msg.senderUid == currentUid
                            val isRead = isSentByMe || msg.isReadBy(currentUid)
                            val isImportant = msg.parsedPriority == MessagePriority.PENTING
                            val isExpanded = expandedId == msg.id
                            val timeMs = (msg.createdAt ?: msg.updatedAt)?.toDate()?.time ?: 0L
                            val threadReplies = repliesByParent[msg.id].orEmpty()

                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = when {
                                    !isRead && isImportant -> cs.errorContainer.copy(alpha = 0.28f)
                                    !isRead -> cs.primaryContainer.copy(alpha = 0.28f)
                                    isSentByMe -> cs.secondaryContainer.copy(alpha = 0.25f)
                                    else -> cs.surfaceContainerLow
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .border(
                                        width = if (!isRead) 1.dp else 0.dp,
                                        color = if (!isRead) {
                                            if (isImportant) cs.error.copy(alpha = 0.55f)
                                            else cs.primary.copy(alpha = 0.45f)
                                        } else Color.Transparent,
                                        shape = MaterialTheme.shapes.medium
                                    )
                                    .clickable {
                                        expandedId = if (isExpanded) null else msg.id
                                        if (!isRead) onMarkRead(msg)
                                    }
                                    .testTag("inbox_message_item_${msg.id}")
                            ) {
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(12.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (!isRead) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(if (isImportant) cs.error else cs.primary)
                                            )
                                        }
                                        Text(
                                            text = msg.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = if (!isRead) FontWeight.Bold else FontWeight.SemiBold,
                                            color = cs.onSurface,
                                            maxLines = if (isExpanded) 3 else 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (isSentByMe) {
                                            Surface(
                                                color = cs.secondaryContainer,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = "Terkirim",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = cs.onSecondaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        if (!msg.allowReply) {
                                            Surface(
                                                color = cs.tertiaryContainer,
                                                shape = RoundedCornerShape(50)
                                            ) {
                                                Text(
                                                    text = "Pemberitahuan",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = cs.onTertiaryContainer,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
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
                                    }

                                    if (msg.isReply && !msg.replyToTitle.isNullOrBlank()) {
                                        Surface(
                                            color = cs.surfaceContainerHigh,
                                            shape = RoundedCornerShape(8.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                                                    contentDescription = null,
                                                    tint = cs.primary,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "Membalas: ${msg.replyToTitle}",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = cs.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = when {
                                                isSentByMe -> Icons.AutoMirrored.Rounded.Send
                                                msg.isBroadcast -> Icons.Rounded.Campaign
                                                else -> Icons.Rounded.MarkEmailRead
                                            },
                                            contentDescription = null,
                                            tint = cs.primary,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = buildString {
                                                if (isSentByMe) {
                                                    append("Kepada ${if (msg.isBroadcast) "Semua Pengguna" else msg.recipientName}")
                                                } else {
                                                    append("Dari ${msg.senderName} (${msg.senderRole})")
                                                    val sCls = QrAndGeoUtils.formatClassList(msg.senderClass)
                                                    if (sCls.isNotBlank()) append(" • $sCls")
                                                    append(if (msg.isBroadcast) " • Semua" else " • Pribadi")
                                                }
                                                if (timeMs > 0L) append(" • ${QrAndGeoUtils.formatRelativeTimeId(timeMs, nowMs)}")
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = cs.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Text(
                                        text = msg.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = cs.onSurface,
                                        maxLines = if (isExpanded) Int.MAX_VALUE else 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!isExpanded && threadReplies.isNotEmpty()) {
                                        Text(
                                            text = "${threadReplies.size} balasan • Ketuk untuk melihat",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = cs.primary
                                        )
                                    }

                                    AnimatedVisibility(visible = isExpanded && threadReplies.isNotEmpty()) {
                                        Column(
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 8.dp, top = 4.dp)
                                                .border(
                                                    width = 1.dp,
                                                    color = cs.outlineVariant,
                                                    shape = RoundedCornerShape(10.dp)
                                                )
                                                .background(cs.surface, RoundedCornerShape(10.dp))
                                                .padding(10.dp)
                                        ) {
                                            Text(
                                                text = "Balasan (${threadReplies.size})",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = cs.primary
                                            )
                                            threadReplies.forEach { reply ->
                                                val rMine = reply.senderUid == currentUid
                                                val rTime = (reply.createdAt ?: reply.updatedAt)?.toDate()?.time ?: 0L
                                                Column(
                                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .background(
                                                            if (rMine) cs.secondaryContainer.copy(alpha = 0.35f)
                                                            else cs.surfaceContainerLow,
                                                            RoundedCornerShape(8.dp)
                                                        )
                                                        .padding(8.dp)
                                                ) {
                                                    Text(
                                                        text = buildString {
                                                            append(if (rMine) "Anda" else "${reply.senderName} (${reply.senderRole})")
                                                            if (rTime > 0L) append(" • ${QrAndGeoUtils.formatRelativeTimeId(rTime, nowMs)}")
                                                        },
                                                        style = MaterialTheme.typography.labelSmall,
                                                        fontWeight = FontWeight.SemiBold,
                                                        color = cs.onSurfaceVariant
                                                    )
                                                    Text(
                                                        text = reply.body,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = cs.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = if (!isSentByMe && !msg.allowReply) Arrangement.SpaceBetween else Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        if (!isSentByMe && !msg.allowReply) {
                                            Text(
                                                text = "Pemberitahuan • Tidak dapat dibalas",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = cs.onSurfaceVariant,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        if (isExpanded && !isRead) {
                                            TextButton(
                                                onClick = { onMarkRead(msg) },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text("Tandai Dibaca")
                                            }
                                        }
                                        if (!isSentByMe && msg.senderUid.isNotBlank() && msg.allowReply) {
                                            TextButton(
                                                onClick = {
                                                    if (!isRead) onMarkRead(msg)
                                                    onReplyMessage(msg)
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("inbox_reply_button_${msg.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Rounded.Reply,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(Modifier.width(6.dp))
                                                Text("Balas")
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
}

@Composable
fun ComposeMessageDialog(
    presences: List<UserPresence>,
    currentUid: String,
    initialRecipient: UserPresence? = null,
    isBusy: Boolean,
    onSend: (
        recipientUid: String,
        recipientName: String,
        recipientTitle: String?,
        recipientClass: String?,
        title: String,
        body: String,
        priority: MessagePriority,
        allowReply: Boolean,
        onDone: () -> Unit
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    val recipients = remember(presences, currentUid) {
        presences.filter { it.uid != currentUid }
    }
    var selectedUid by remember(initialRecipient?.uid) {
        mutableStateOf(initialRecipient?.uid ?: SchoolMessage.BROADCAST_UID)
    }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    var priority by remember { mutableStateOf(MessagePriority.NORMAL) }
    var allowReply by remember { mutableStateOf(true) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val selectedPresence = remember(selectedUid, recipients) {
        recipients.firstOrNull { it.uid == selectedUid }
    }
    val nowMs = System.currentTimeMillis()

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = cs.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        tint = cs.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Kirim Pesan",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { if (!isBusy) onDismiss() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup form kirim pesan")
                    }
                }

                Text(
                    text = "Tujuan Penerima",
                    style = MaterialTheme.typography.labelLarge,
                    color = cs.onSurfaceVariant
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        FilterChip(
                            selected = selectedUid == SchoolMessage.BROADCAST_UID,
                            onClick = { selectedUid = SchoolMessage.BROADCAST_UID },
                            leadingIcon = {
                                Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                            },
                            label = { Text("Semua Pengguna", maxLines = 1, softWrap = false) }
                        )
                    }
                    items(recipients, key = { it.uid }) { p ->
                        val isOnline = QrAndGeoUtils.isPresenceOnline(
                            online = p.online,
                            lastSeenMillis = (p.lastSeenAt ?: p.updatedAt ?: p.lastLoginAt)?.toDate()?.time ?: 0L,
                            nowMillis = nowMs
                        )
                        FilterChip(
                            selected = selectedUid == p.uid,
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
                                    text = "${p.displayName.substringBefore(" ")} (${p.parsedTitle.label})",
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }

                Surface(
                    color = cs.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (selectedPresence == null) {
                            "Dikirim ke: Semua akun aktif di sekolah ini"
                        } else {
                            val cls = QrAndGeoUtils.formatClassList(selectedPresence.assignedClass)
                            "Dikirim ke: ${selectedPresence.displayName} • ${selectedPresence.parsedTitle.label}${if (cls.isNotBlank()) " ($cls)" else ""}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.primary,
                        fontWeight = FontWeight.Medium,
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

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Jenis Pesan",
                        style = MaterialTheme.typography.labelLarge,
                        color = cs.onSurfaceVariant
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = allowReply,
                            onClick = { allowReply = true },
                            label = { Text("Bisa Dibalas", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("compose_allow_reply_true")
                        )
                        FilterChip(
                            selected = !allowReply,
                            onClick = { allowReply = false },
                            label = { Text("Pemberitahuan Saja", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("compose_allow_reply_false")
                        )
                    }
                    Text(
                        text = if (allowReply) "Penerima dapat membalas pesan ini." else "Hanya informasi satu arah. Tombol Balas disembunyikan dari penerima.",
                        style = MaterialTheme.typography.labelSmall,
                        color = cs.onSurfaceVariant
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(100); errorMsg = null },
                    label = { Text("Judul Pesan") },
                    placeholder = { Text("Mis. Pengingat Absensi / Info Rapat") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compose_message_title_input")
                )

                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(1500); errorMsg = null },
                    label = { Text("Isi Pesan") },
                    placeholder = { Text("Tulis pesan untuk pengguna...") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("compose_message_body_input")
                )

                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.error
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            if (title.trim().isEmpty()) {
                                errorMsg = "Judul pesan wajib diisi."
                                return@Button
                            }
                            if (body.trim().isEmpty()) {
                                errorMsg = "Isi pesan tidak boleh kosong."
                                return@Button
                            }
                            onSend(
                                selectedPresence?.uid ?: SchoolMessage.BROADCAST_UID,
                                selectedPresence?.displayName ?: "Semua Pengguna",
                                selectedPresence?.parsedTitle?.label ?: "ALL",
                                selectedPresence?.assignedClass,
                                title.trim(),
                                body.trim(),
                                priority,
                                allowReply,
                                onDismiss
                            )
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("compose_message_send_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = cs.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kirim")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ReplyMessageDialog(
    parent: SchoolMessage,
    isBusy: Boolean,
    onSendReply: (body: String, priority: MessagePriority, onDone: () -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    val cs = MaterialTheme.colorScheme
    var body by remember(parent.id) { mutableStateOf("") }
    var priority by remember(parent.id) { mutableStateOf(MessagePriority.NORMAL) }
    var errorMsg by remember(parent.id) { mutableStateOf<String?>(null) }
    val senderCls = remember(parent.senderClass) { QrAndGeoUtils.formatClassList(parent.senderClass) }

    Dialog(
        onDismissRequest = { if (!isBusy) onDismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = cs.surface,
            tonalElevation = 6.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp)
        ) {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Reply,
                        contentDescription = null,
                        tint = cs.primary
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Balas Pesan",
                        style = MaterialTheme.typography.titleLarge,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { if (!isBusy) onDismiss() }) {
                        Icon(Icons.Rounded.Close, contentDescription = "Tutup form balasan")
                    }
                }

                Surface(
                    color = cs.surfaceContainerLow,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = buildString {
                                append("Balas kepada: ${parent.senderName} (${parent.senderRole})")
                                if (senderCls.isNotBlank()) append(" • $senderCls")
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = cs.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = parent.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = parent.body,
                            style = MaterialTheme.typography.bodySmall,
                            color = cs.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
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
                    value = body,
                    onValueChange = { body = it.take(1500); errorMsg = null },
                    label = { Text("Isi Balasan") },
                    placeholder = { Text("Tulis balasan Anda di sini...") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reply_message_body_input")
                )

                if (!errorMsg.isNullOrBlank()) {
                    Text(
                        text = errorMsg.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = cs.error
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Batal")
                    }
                    Button(
                        onClick = {
                            if (body.trim().isEmpty()) {
                                errorMsg = "Isi balasan tidak boleh kosong."
                                return@Button
                            }
                            onSendReply(body.trim(), priority, onDismiss)
                        },
                        enabled = !isBusy,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reply_message_send_button")
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = cs.onPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                        } else {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Kirim Balasan")
                        }
                    }
                }
            }
        }
    }
}

