import React, { useMemo, useState } from "https://esm.sh/react@18.3.1";
import { TITLE_LABELS } from "./firebase-service.js";
import { NavIcon, html } from "./components.js";
import { formatClassList, formatRelativeTimeId, isPresenceOnline, toMillisSafe } from "./qr-csv.js";

function isMessageReadBy(msg, uid) {
  return Array.isArray(msg?.readByUids) && Boolean(uid) && msg.readByUids.includes(uid);
}

function isIncomingItemForUser(msg, uid) {
  return Boolean(msg) && msg.senderUid !== uid && (msg.recipientUid === "ALL" || (uid && msg.recipientUid === uid));
}

function isVisibleItemForUser(msg, uid) {
  return Boolean(msg) && (msg.recipientUid === "ALL" || (uid && (msg.recipientUid === uid || msg.senderUid === uid)));
}

export function InboxSummaryCard({ messages = [], currentUid = "", onOpen }) {
  const inboxItems = useMemo(
    () => messages.filter((m) => isIncomingItemForUser(m, currentUid)),
    [messages, currentUid]
  );
  const unreadCount = useMemo(
    () => inboxItems.filter((m) => !isMessageReadBy(m, currentUid)).length,
    [inboxItems, currentUid]
  );
  const hasImportantUnread = useMemo(
    () => inboxItems.some((m) => !isMessageReadBy(m, currentUid) && m.priority === "PENTING"),
    [inboxItems, currentUid]
  );
  const latest = inboxItems[0] || messages.find((m) => m?.senderUid === currentUid) || null;

  return html`
    <button
      type="button"
      className=${`inbox-card no-print ${unreadCount > 0 ? "has-unread" : ""} ${hasImportantUnread ? "has-important" : ""}`}
      onClick=${onOpen}
    >
      <span className=${`inbox-icon-wrap ${hasImportantUnread ? "important" : unreadCount > 0 ? "unread" : ""}`}>
        <${NavIcon} name="mail" size=${20} />
      </span>
      <div className="presence-card-body">
        <div style=${{ display: "flex", alignItems: "center", gap: 6 }}>
          <strong>${unreadCount > 0 ? `Kotak Pesan (${unreadCount} baru)` : "Kotak Pesan"}</strong>
          ${unreadCount > 0 && html`
            <span className=${`msg-badge ${hasImportantUnread ? "important" : ""}`}>${unreadCount > 99 ? "99+" : unreadCount}</span>
          `}
        </div>
        <span>${latest ? `${latest.title} • ${latest.senderUid === currentUid ? "Terkirim oleh Anda" : (latest.senderName || "Admin")}` : "Belum ada pesan masuk"}</span>
      </div>
      <span className="presence-arrow" aria-hidden="true">›</span>
    </button>
  `;
}

export function InboxModal({
  messages = [],
  currentUid = "",
  canCompose = false,
  onMarkRead,
  onMarkAllRead,
  onOpenCompose,
  onReplyMessage,
  onClose
}) {
  const [filter, setFilter] = useState("ALL");
  const [expandedId, setExpandedId] = useState(null);
  const nowMs = Date.now();

  const visibleItems = useMemo(
    () => messages.filter((m) => isVisibleItemForUser(m, currentUid)),
    [messages, currentUid]
  );
  const inboxItems = useMemo(
    () => visibleItems.filter((m) => isIncomingItemForUser(m, currentUid)),
    [visibleItems, currentUid]
  );
  const sentItems = useMemo(
    () => visibleItems.filter((m) => m.senderUid === currentUid),
    [visibleItems, currentUid]
  );
  const unreadCount = useMemo(
    () => inboxItems.filter((m) => !isMessageReadBy(m, currentUid)).length,
    [inboxItems, currentUid]
  );
  const importantCount = useMemo(
    () => inboxItems.filter((m) => m.priority === "PENTING").length,
    [inboxItems]
  );
  const repliesByParent = useMemo(() => {
    const map = new Map();
    visibleItems.forEach((m) => {
      if (!m?.replyToMessageId) return;
      const arr = map.get(m.replyToMessageId) || [];
      arr.push(m);
      map.set(m.replyToMessageId, arr);
    });
    map.forEach((arr, key) => {
      arr.sort((a, b) => toMillisSafe(a.createdAt || a.updatedAt) - toMillisSafe(b.createdAt || b.updatedAt));
      map.set(key, arr);
    });
    return map;
  }, [visibleItems]);

  const filtered = useMemo(() => {
    if (filter === "UNREAD") return inboxItems.filter((m) => !isMessageReadBy(m, currentUid));
    if (filter === "IMPORTANT") return inboxItems.filter((m) => m.priority === "PENTING");
    if (filter === "SENT") return sentItems;
    return visibleItems;
  }, [visibleItems, inboxItems, sentItems, filter, currentUid]);

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" style=${{ maxWidth: 660 }} onClick=${(e) => e.stopPropagation()}>
        <div className="sheet-handle"></div>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: 10, marginBottom: 10 }}>
          <div>
            <h3 style=${{ marginBottom: 2 }}>Kotak Pesan</h3>
            <p className="muted" style=${{ fontSize: 13 }}>
              ${unreadCount > 0 ? `${unreadCount} belum dibaca • ${inboxItems.length} pesan masuk` : `${visibleItems.length} total pesan • Semua terbaca`}
            </p>
          </div>
          <div className="btn-row">
            ${canCompose && html`
              <button type="button" className="btn sm" onClick=${onOpenCompose}>Kirim Pesan</button>
            `}
            <button type="button" className="btn outline sm" onClick=${onClose}>Tutup</button>
          </div>
        </div>

        <div className="chip-row" style=${{ marginBottom: 10, justifyContent: "space-between" }}>
          <div className="chip-row" style=${{ margin: 0 }}>
            ${[
              ["ALL", `Semua (${visibleItems.length})`],
              ["UNREAD", `Belum Dibaca (${unreadCount})`],
              ["IMPORTANT", `Penting (${importantCount})`],
              ["SENT", `Terkirim (${sentItems.length})`]
            ].map(([id, label]) => html`
              <button key=${id} type="button" className=${`chip ${filter === id ? "active" : ""}`} onClick=${() => setFilter(id)}>${label}</button>
            `)}
          </div>
          ${unreadCount > 0 && html`
            <button type="button" className="btn outline sm" onClick=${() => onMarkAllRead?.(inboxItems)}>Tandai Semua Dibaca</button>
          `}
        </div>

        <div className="presence-list">
          ${!filtered.length && html`
            <div style=${{ textAlign: "center", padding: "28px 12px" }}>
              <strong style=${{ display: "block", marginBottom: 4 }}>Belum ada pesan di filter ini</strong>
              <p className="muted" style=${{ fontSize: 13 }}>Pesan masuk dan balasan Anda akan tampil di sini secara real-time.</p>
            </div>
          `}
          ${filtered.map((m) => {
            const isSentByMe = m.senderUid === currentUid;
            const read = isSentByMe || isMessageReadBy(m, currentUid);
            const important = m.priority === "PENTING";
            const expanded = expandedId === m.id;
            const timeMs = toMillisSafe(m.createdAt || m.updatedAt);
            const isBroadcast = m.recipientUid === "ALL";
            const allowReply = m.allowReply !== false;
            const sCls = formatClassList(m.senderClass);
            const threadReplies = repliesByParent.get(m.id) || [];
            return html`
              <div
                key=${m.id}
                className=${`msg-item ${!read ? "unread" : ""} ${important ? "important" : ""} ${isSentByMe ? "sent" : ""}`}
                role="button"
                tabIndex=${0}
                onClick=${() => {
                  setExpandedId(expanded ? null : m.id);
                  if (!read) onMarkRead?.(m);
                }}
              >
                <div className="msg-head">
                  <div style=${{ display: "flex", alignItems: "center", gap: 6, minWidth: 0, flex: 1 }}>
                    ${!read && html`<span className=${`msg-dot ${important ? "important" : ""}`}></span>`}
                    <strong className="msg-title">${m.title}</strong>
                  </div>
                  <div style=${{ display: "flex", alignItems: "center", gap: 5, flexShrink: 0 }}>
                    ${isSentByMe && html`<span className="msg-sent-chip">Terkirim</span>`}
                    ${!allowReply && html`<span className="msg-sent-chip" style=${{ background: "#fef3c7", color: "#92400e" }}>Pemberitahuan</span>`}
                    ${important && html`<span className="msg-priority-chip">PENTING</span>`}
                  </div>
                </div>
                ${m.replyToMessageId && m.replyToTitle && html`
                  <div className="msg-reply-tag">
                    <${NavIcon} name="reply" size=${12} />
                    <span>Membalas: ${m.replyToTitle}</span>
                  </div>
                `}
                <div className="msg-meta">
                  ${isSentByMe
                    ? `Kepada ${isBroadcast ? "Semua Pengguna" : (m.recipientName || "Pengguna")}`
                    : `Dari ${m.senderName || "Admin"} (${m.senderRole || "Admin"})${sCls ? ` • ${sCls}` : ""} • ${isBroadcast ? "Siaran Semua" : "Pribadi"}`}${timeMs ? ` • ${formatRelativeTimeId(timeMs, nowMs)}` : ""}
                </div>
                <div className=${`msg-body ${expanded ? "expanded" : ""}`}>${m.body}</div>
                ${!expanded && threadReplies.length > 0 && html`
                  <div className="msg-thread-hint">${threadReplies.length} balasan • Ketuk untuk melihat</div>
                `}
                ${expanded && threadReplies.length > 0 && html`
                  <div className="msg-thread" onClick=${(e) => e.stopPropagation()}>
                    <div className="msg-thread-title">Balasan (${threadReplies.length})</div>
                    ${threadReplies.map((r) => {
                      const rMine = r.senderUid === currentUid;
                      const rTime = toMillisSafe(r.createdAt || r.updatedAt);
                      return html`
                        <div key=${r.id} className=${`msg-thread-item ${rMine ? "mine" : ""}`}>
                          <div className="msg-thread-meta">
                            ${rMine ? "Anda" : `${r.senderName || "Pengguna"} (${r.senderRole || "Pengguna"})`}${rTime ? ` • ${formatRelativeTimeId(rTime, nowMs)}` : ""}
                          </div>
                          <div className="msg-thread-body">${r.body}</div>
                        </div>
                      `;
                    })}
                  </div>
                `}
                <div className="msg-actions" style=${!isSentByMe && !allowReply ? { justifyContent: "space-between", alignItems: "center" } : undefined}>
                  ${!isSentByMe && !allowReply && html`
                    <span className="muted" style=${{ fontSize: 12 }}>Pemberitahuan • Tidak dapat dibalas</span>
                  `}
                  <div style=${{ display: "flex", alignItems: "center", gap: 8 }}>
                    ${expanded && !read && html`
                      <button
                        type="button"
                        className="btn outline sm"
                        onClick=${(e) => { e.stopPropagation(); onMarkRead?.(m); }}
                      >Tandai Dibaca</button>
                    `}
                    ${!isSentByMe && m.senderUid && allowReply && html`
                      <button
                        type="button"
                        className="btn soft sm"
                        onClick=${(e) => {
                          e.stopPropagation();
                          if (!read) onMarkRead?.(m);
                          onReplyMessage?.(m);
                        }}
                      >
                        <${NavIcon} name="reply" size=${14} />
                        <span>Balas</span>
                      </button>
                    `}
                  </div>
                </div>
              </div>
            `;
          })}
        </div>
      </div>
    </div>
  `;
}

export function ReplyMessageModal({
  parent,
  busy = false,
  onSend,
  onClose
}) {
  const [body, setBody] = useState("");
  const [priority, setPriority] = useState("NORMAL");
  const [err, setErr] = useState("");
  const senderCls = formatClassList(parent?.senderClass);

  const submit = () => {
    if (!body.trim()) return setErr("Isi balasan tidak boleh kosong.");
    setErr("");
    onSend?.({ body: body.trim(), priority }, onClose);
  };

  return html`
    <div className="modal-backdrop" onClick=${() => !busy && onClose?.()}>
      <div className="modal" style=${{ maxWidth: 560 }} onClick=${(e) => e.stopPropagation()}>
        <div className="sheet-handle"></div>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 10 }}>
          <h3 style=${{ margin: 0, display: "flex", alignItems: "center", gap: 6 }}>
            <${NavIcon} name="reply" size=${18} />
            <span>Balas Pesan</span>
          </h3>
          <button type="button" className="btn outline sm" disabled=${busy} onClick=${onClose}>Tutup</button>
        </div>

        <div className="card soft-primary" style=${{ padding: "10px 12px", marginBottom: 10 }}>
          <div style=${{ fontSize: 12, fontWeight: 700, color: "var(--primary-dark)", marginBottom: 3 }}>
            Balas kepada: ${parent?.senderName || "Pengguna"} (${parent?.senderRole || "Pengguna"})${senderCls ? ` • ${senderCls}` : ""}
          </div>
          <strong style=${{ display: "block", fontSize: 13.5, marginBottom: 3 }}>${parent?.title || "Pesan"}</strong>
          <div className="muted" style=${{ fontSize: 12.5, whiteSpace: "pre-wrap" }}>${parent?.body || ""}</div>
        </div>

        <div className="chip-row" style=${{ marginBottom: 10 }}>
          <button type="button" className=${`chip ${priority === "NORMAL" ? "active" : ""}`} onClick=${() => setPriority("NORMAL")}>Normal</button>
          <button type="button" className=${`chip ${priority === "PENTING" ? "active" : ""}`} onClick=${() => setPriority("PENTING")}>Penting</button>
        </div>

        <div className="field">
          <label>Isi Balasan</label>
          <textarea
            rows=${4}
            maxLength=${1500}
            value=${body}
            onInput=${(e) => { setBody(e.target.value); setErr(""); }}
            placeholder="Tulis balasan Anda di sini..."
          ></textarea>
        </div>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13, margin: "0 0 10px" }}>${err}</p>`}

        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button type="button" className="btn outline sm" disabled=${busy} onClick=${onClose}>Batal</button>
          <button type="button" className="btn sm" disabled=${busy} onClick=${submit}>${busy ? "Mengirim..." : "Kirim Balasan"}</button>
        </div>
      </div>
    </div>
  `;
}

export function ComposeMessageModal({
  presences = [],
  currentUid = "",
  initialRecipient = null,
  busy = false,
  onSend,
  onClose
}) {
  const recipients = useMemo(
    () => presences.filter((p) => p.uid !== currentUid),
    [presences, currentUid]
  );
  const [selectedUid, setSelectedUid] = useState(initialRecipient?.uid || "ALL");
  const [priority, setPriority] = useState("NORMAL");
  const [allowReply, setAllowReply] = useState(true);
  const [title, setTitle] = useState("");
  const [body, setBody] = useState("");
  const [err, setErr] = useState("");
  const nowMs = Date.now();

  const selected = recipients.find((p) => p.uid === selectedUid) || null;

  const submit = () => {
    if (!title.trim()) return setErr("Judul pesan wajib diisi.");
    if (!body.trim()) return setErr("Isi pesan tidak boleh kosong.");
    setErr("");
    onSend?.({
      recipientUid: selected ? selected.uid : "ALL",
      recipientName: selected ? selected.displayName : "Semua Pengguna",
      recipientTitle: selected ? (TITLE_LABELS[selected.title] || selected.title || "") : "ALL",
      recipientClass: selected ? (selected.assignedClass || "") : "",
      title: title.trim(),
      body: body.trim(),
      priority,
      allowReply
    }, onClose);
  };

  return html`
    <div className="modal-backdrop" onClick=${() => !busy && onClose?.()}>
      <div className="modal" style=${{ maxWidth: 560 }} onClick=${(e) => e.stopPropagation()}>
        <div className="sheet-handle"></div>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 10 }}>
          <h3 style=${{ margin: 0 }}>Kirim Pesan</h3>
          <button type="button" className="btn outline sm" disabled=${busy} onClick=${onClose}>Tutup</button>
        </div>

        <div className="field">
          <label>Tujuan Penerima</label>
          <select value=${selectedUid} onChange=${(e) => setSelectedUid(e.target.value)}>
            <option value="ALL">📢 Semua Pengguna Aktif (Siaran)</option>
            ${recipients.map((p) => {
              const online = isPresenceOnline(p, nowMs);
              const role = TITLE_LABELS[p.title] || p.title || "Pengguna";
              const cls = formatClassList(p.assignedClass);
              return html`
                <option key=${p.uid} value=${p.uid}>
                  ${online ? "🟢" : "⚪"} ${p.displayName || "Pengguna"} — ${role}${cls ? ` (${cls})` : ""}
                </option>
              `;
            })}
          </select>
        </div>

        <div className="chip-row" style=${{ marginBottom: 10 }}>
          <button type="button" className=${`chip ${priority === "NORMAL" ? "active" : ""}`} onClick=${() => setPriority("NORMAL")}>Normal</button>
          <button type="button" className=${`chip ${priority === "PENTING" ? "active" : ""}`} onClick=${() => setPriority("PENTING")}>Penting</button>
        </div>

        <div className="field" style=${{ marginBottom: 10 }}>
          <label>Jenis Pesan</label>
          <div className="chip-row">
            <button type="button" className=${`chip ${allowReply ? "active" : ""}`} onClick=${() => setAllowReply(true)}>Bisa Dibalas</button>
            <button type="button" className=${`chip ${!allowReply ? "active" : ""}`} onClick=${() => setAllowReply(false)}>Pemberitahuan Saja</button>
          </div>
          <span className="muted" style=${{ fontSize: 12 }}>
            ${allowReply ? "Penerima dapat membalas pesan ini." : "Hanya informasi satu arah. Tombol Balas disembunyikan dari penerima."}
          </span>
        </div>

        <div className="field">
          <label>Judul Pesan</label>
          <input value=${title} maxLength=${100} onInput=${(e) => { setTitle(e.target.value); setErr(""); }} placeholder="Mis. Pengingat Absensi / Info Rapat" />
        </div>
        <div className="field">
          <label>Isi Pesan</label>
          <textarea rows=${4} maxLength=${1500} value=${body} onInput=${(e) => { setBody(e.target.value); setErr(""); }} placeholder="Tulis pesan untuk penerima..."></textarea>
        </div>
        ${err && html`<p style=${{ color: "var(--danger)", fontSize: 13, margin: "0 0 10px" }}>${err}</p>`}

        <div className="btn-row" style=${{ justifyContent: "flex-end" }}>
          <button type="button" className="btn outline sm" disabled=${busy} onClick=${onClose}>Batal</button>
          <button type="button" className="btn sm" disabled=${busy} onClick=${submit}>${busy ? "Mengirim..." : "Kirim Pesan"}</button>
        </div>
      </div>
    </div>
  `;
}

export function MessagesManager({
  presences = [],
  messages = [],
  currentUid = "",
  busy = false,
  onSendMessage,
  onReplyMessage,
  onMarkRead,
  onDeleteMessage,
  onNotify
}) {
  const [recipientFilter, setRecipientFilter] = useState("ALL");
  const [historyFilter, setHistoryFilter] = useState("ALL");
  const [selectedUid, setSelectedUid] = useState("ALL");
  const [priority, setPriority] = useState("NORMAL");
  const [allowReply, setAllowReply] = useState(true);
  const [title, setTitle] = useState("");
  const [body, setBody] = useState("");
  const nowMs = Date.now();

  const otherUsers = useMemo(
    () => presences.filter((p) => p.uid !== currentUid),
    [presences, currentUid]
  );
  const enrichedUsers = useMemo(
    () =>
      otherUsers
        .map((p) => ({ ...p, isOnline: isPresenceOnline(p, nowMs) }))
        .sort((a, b) => Number(b.isOnline) - Number(a.isOnline) || (a.displayName || "").localeCompare(b.displayName || "")),
    [otherUsers, Math.floor(nowMs / 30000)]
  );
  const filteredUsers = useMemo(() => {
    if (recipientFilter === "ONLINE") return enrichedUsers.filter((p) => p.isOnline);
    if (recipientFilter === "STAFF") return enrichedUsers.filter((p) => p.title !== "SISWA");
    if (recipientFilter === "STUDENT") return enrichedUsers.filter((p) => p.title === "SISWA");
    return enrichedUsers;
  }, [enrichedUsers, recipientFilter]);

  const incomingMessages = useMemo(
    () => messages.filter((m) => m.senderUid !== currentUid),
    [messages, currentUid]
  );
  const sentMessages = useMemo(
    () => messages.filter((m) => m.senderUid === currentUid),
    [messages, currentUid]
  );
  const unreadIncomingCount = useMemo(
    () => incomingMessages.filter((m) => !isMessageReadBy(m, currentUid)).length,
    [incomingMessages, currentUid]
  );
  const displayedMessages = useMemo(() => {
    if (historyFilter === "INCOMING") return incomingMessages;
    if (historyFilter === "SENT") return sentMessages;
    return messages;
  }, [messages, incomingMessages, sentMessages, historyFilter]);

  const onlineCount = enrichedUsers.filter((p) => p.isOnline).length;
  const selected = otherUsers.find((p) => p.uid === selectedUid) || null;

  const handleSend = () => {
    if (!title.trim()) return onNotify?.("Judul pesan wajib diisi.");
    if (!body.trim()) return onNotify?.("Isi pesan tidak boleh kosong.");
    onSendMessage?.({
      recipientUid: selected ? selected.uid : "ALL",
      recipientName: selected ? selected.displayName : "Semua Pengguna",
      recipientTitle: selected ? (TITLE_LABELS[selected.title] || selected.title || "") : "ALL",
      recipientClass: selected ? (selected.assignedClass || "") : "",
      title: title.trim(),
      body: body.trim(),
      priority,
      allowReply
    }, () => {
      setTitle("");
      setBody("");
      setPriority("NORMAL");
      setAllowReply(true);
    });
  };

  return html`
    <div>
      <div className="card">
        <h3>Kirim Pesan ke Pengguna Aktif</h3>
        <p className="muted" style=${{ fontSize: 13, marginTop: 0 }}>
          ${onlineCount} sedang online • ${otherUsers.length} akun aktif tercatat di sekolah ini. Anda dapat memilih pesan yang bisa dibalas atau hanya pemberitahuan satu arah.
        </p>

        <div className="chip-row" style=${{ marginBottom: 10 }}>
          ${[
            ["ALL", `Semua Akun (${enrichedUsers.length})`],
            ["ONLINE", `Online (${onlineCount})`],
            ["STAFF", "Guru/Petugas"],
            ["STUDENT", "Siswa"]
          ].map(([id, label]) => html`
            <button key=${id} type="button" className=${`chip ${recipientFilter === id ? "active" : ""}`} onClick=${() => setRecipientFilter(id)}>${label}</button>
          `)}
        </div>

        <div
          className=${`msg-target-broadcast ${selectedUid === "ALL" ? "active" : ""}`}
          role="button"
          tabIndex=${0}
          onClick=${() => setSelectedUid("ALL")}
        >
          <div>
            <strong>📢 Semua Pengguna Aktif (Siaran)</strong>
            <span>Kirim ke Kotak Pesan semua guru, petugas kelas, dan siswa</span>
          </div>
          ${selectedUid === "ALL" && html`<span className="badge HADIR">Dipilih</span>`}
        </div>

        ${filteredUsers.length > 0 ? html`
          <div className="chip-row" style=${{ marginTop: 8, marginBottom: 10 }}>
            ${filteredUsers.map((p) => {
              const role = TITLE_LABELS[p.title] || p.title || "Pengguna";
              return html`
                <button
                  key=${p.uid}
                  type="button"
                  className=${`chip ${selectedUid === p.uid ? "active" : ""}`}
                  onClick=${() => setSelectedUid(p.uid)}
                >
                  <span className=${`inline-dot ${p.isOnline ? "online" : ""}`}></span>
                  ${p.displayName} • ${role}
                </button>
              `;
            })}
          </div>
        ` : recipientFilter === "ONLINE" && html`
          <p className="muted" style=${{ fontSize: 12.5, margin: "8px 0 10px" }}>
            Saat ini belum ada pengguna lain yang online. Anda tetap bisa memilih <strong>Semua Akun</strong> atau mengirim siaran.
          </p>
        `}

        <div className="card soft-primary" style=${{ padding: "9px 12px", marginBottom: 10 }}>
          <strong style=${{ fontSize: 13, color: "var(--primary-dark)" }}>
            ${selected
              ? `Tujuan: ${selected.displayName} • ${TITLE_LABELS[selected.title] || selected.title}${selected.assignedClass ? ` (${formatClassList(selected.assignedClass)})` : ""}`
              : "Tujuan: Semua Pengguna Aktif (Siaran)"}
          </strong>
        </div>

        <div className="chip-row" style=${{ marginBottom: 10 }}>
          <button type="button" className=${`chip ${priority === "NORMAL" ? "active" : ""}`} onClick=${() => setPriority("NORMAL")}>Normal</button>
          <button type="button" className=${`chip ${priority === "PENTING" ? "active" : ""}`} onClick=${() => setPriority("PENTING")}>Penting</button>
        </div>

        <div className="field" style=${{ marginBottom: 10 }}>
          <label>Jenis Pesan</label>
          <div className="chip-row">
            <button type="button" className=${`chip ${allowReply ? "active" : ""}`} onClick=${() => setAllowReply(true)}>Bisa Dibalas</button>
            <button type="button" className=${`chip ${!allowReply ? "active" : ""}`} onClick=${() => setAllowReply(false)}>Pemberitahuan Saja</button>
          </div>
          <span className="muted" style=${{ fontSize: 12 }}>
            ${allowReply ? "Penerima dapat membalas pesan ini." : "Hanya informasi satu arah. Tombol Balas disembunyikan dari penerima."}
          </span>
        </div>

        <div className="field">
          <label>Judul Pesan</label>
          <input value=${title} maxLength=${100} onInput=${(e) => setTitle(e.target.value)} placeholder="Mis. Pengumuman Ujian / Info Kehadiran" />
        </div>
        <div className="field">
          <label>Isi Pesan</label>
          <textarea rows=${4} maxLength=${1500} value=${body} onInput=${(e) => setBody(e.target.value)} placeholder="Tulis isi pesan untuk penerima..."></textarea>
        </div>
        <button type="button" className="btn full" disabled=${busy} onClick=${handleSend}>
          <${NavIcon} name="send" size=${16} />
          <span>${busy ? "Mengirim..." : "Kirim Pesan Sekarang"}</span>
        </button>
      </div>

      <div className="card">
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", gap: 8, marginBottom: 10 }}>
          <h3 style=${{ margin: 0 }}>Riwayat & Balasan Pesan</h3>
          <span className="muted" style=${{ fontSize: 13, fontWeight: unreadIncomingCount > 0 ? 700 : 400, color: unreadIncomingCount > 0 ? "var(--primary)" : undefined }}>
            ${unreadIncomingCount > 0 ? `${unreadIncomingCount} balasan baru` : `${displayedMessages.length} pesan`}
          </span>
        </div>

        <div className="chip-row" style=${{ marginBottom: 12 }}>
          ${[
            ["ALL", `Semua (${messages.length})`],
            ["INCOMING", unreadIncomingCount > 0 ? `Masuk (Balasan) (${incomingMessages.length} • ${unreadIncomingCount} baru)` : `Masuk (Balasan) (${incomingMessages.length})`],
            ["SENT", `Terkirim (${sentMessages.length})`]
          ].map(([id, label]) => html`
            <button key=${id} type="button" className=${`chip ${historyFilter === id ? "active" : ""}`} onClick=${() => setHistoryFilter(id)}>${label}</button>
          `)}
        </div>

        ${!displayedMessages.length && html`
          <p className="muted">
            ${historyFilter === "INCOMING"
              ? "Belum ada balasan masuk dari guru, petugas kelas, atau siswa."
              : "Belum ada pesan. Pesan yang Anda kirim dan balasan pengguna akan tampil di sini secara real-time."}
          </p>
        `}
        <div style=${{ display: "flex", flexDirection: "column", gap: 10 }}>
          ${displayedMessages.map((m) => {
            const isIncoming = m.senderUid !== currentUid;
            const isUnreadIncoming = isIncoming && !isMessageReadBy(m, currentUid);
            const readCount = Array.isArray(m.readByUids) ? m.readByUids.length : 0;
            const timeMs = toMillisSafe(m.createdAt || m.updatedAt);
            const isBroadcast = m.recipientUid === "ALL";
            const allowReply = m.allowReply !== false;
            const sCls = formatClassList(m.senderClass);
            return html`
              <div key=${m.id} className=${`msg-item ${isUnreadIncoming ? "unread incoming-unread" : ""} ${m.priority === "PENTING" ? "important" : ""}`}>
                <div className="msg-head">
                  <div style=${{ display: "flex", alignItems: "center", gap: 6, minWidth: 0, flex: 1 }}>
                    ${isUnreadIncoming && html`<span className=${`msg-dot ${m.priority === "PENTING" ? "important" : ""}`}></span>`}
                    <strong className="msg-title">${m.title}</strong>
                  </div>
                  <div style=${{ display: "flex", alignItems: "center", gap: 6, flexShrink: 0 }}>
                    ${isIncoming && html`<span className="msg-sent-chip">${isUnreadIncoming ? "Masuk Baru" : "Balasan"}</span>`}
                    ${!isIncoming && !allowReply && html`<span className="msg-sent-chip" style=${{ background: "#fef3c7", color: "#92400e" }}>Pemberitahuan</span>`}
                    ${m.priority === "PENTING" && html`<span className="msg-priority-chip">PENTING</span>`}
                    <button
                      type="button"
                      className="btn danger sm"
                      onClick=${() => {
                        if (confirm(`Hapus pesan "${m.title}"?`)) onDeleteMessage?.(m);
                      }}
                    >Hapus</button>
                  </div>
                </div>
                ${m.replyToMessageId && m.replyToTitle && html`
                  <div className="msg-reply-tag">
                    <${NavIcon} name="reply" size=${12} />
                    <span>Membalas: ${m.replyToTitle}</span>
                  </div>
                `}
                <div className="msg-meta">
                  ${isIncoming
                    ? `Dari: ${m.senderName || "Pengguna"} (${m.senderRole || "Pengguna"})${sCls ? ` • ${sCls}` : ""}`
                    : `Untuk: ${isBroadcast ? "Semua Pengguna" : `${m.recipientName}${m.recipientClass ? ` (${formatClassList(m.recipientClass)})` : ""}`}`}${timeMs ? ` • ${formatRelativeTimeId(timeMs, nowMs)}` : ""}
                </div>
                <div className="msg-body expanded">${m.body}</div>
                <div className="msg-actions-bar">
                  ${!isIncoming ? html`
                    <div className=${`msg-read-status ${readCount > 0 ? "read" : ""}`} style=${{ marginTop: 0 }}>
                      ${readCount === 0 ? "Belum dibaca" : isBroadcast ? `✓✓ Dibaca oleh ${readCount} pengguna` : "✓✓ Sudah dibaca"}${!allowReply ? " • Tidak dapat dibalas" : ""}
                    </div>
                  ` : html`
                    <div className="btn-row">
                      ${isUnreadIncoming && html`
                        <button type="button" className="btn outline sm" onClick=${() => onMarkRead?.(m)}>Tandai Dibaca</button>
                      `}
                      <button
                        type="button"
                        className="btn soft sm"
                        onClick=${() => {
                          if (isUnreadIncoming) onMarkRead?.(m);
                          onReplyMessage?.(m);
                        }}
                      >
                        <${NavIcon} name="reply" size=${14} />
                        <span>Balas</span>
                      </button>
                    </div>
                  `}
                </div>
              </div>
            `;
          })}
        </div>
      </div>
    </div>
  `;
}
