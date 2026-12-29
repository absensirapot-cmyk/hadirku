import React, { useMemo, useState } from "https://esm.sh/react@18.3.1";
import { TITLE_LABELS } from "./firebase-service.js";
import { NavIcon, html } from "./components.js";
import { formatClassList, formatRelativeTimeId, isPresenceOnline, toMillisSafe } from "./qr-csv.js";

function isMessageReadBy(msg, uid) {
  return Array.isArray(msg?.readByUids) && Boolean(uid) && msg.readByUids.includes(uid);
}

function isInboxItemForUser(msg, uid) {
  return Boolean(msg) && (msg.recipientUid === "ALL" || (uid && msg.recipientUid === uid));
}

export function InboxSummaryCard({ messages = [], currentUid = "", onOpen }) {
  const inboxItems = useMemo(
    () => messages.filter((m) => isInboxItemForUser(m, currentUid)),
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
  const latest = inboxItems[0] || null;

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
        <span>${latest ? `${latest.title} • ${latest.senderName || "Admin"}` : "Belum ada pesan masuk dari Admin"}</span>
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
  onClose
}) {
  const [filter, setFilter] = useState("ALL");
  const [expandedId, setExpandedId] = useState(null);
  const nowMs = Date.now();

  const inboxItems = useMemo(
    () => messages.filter((m) => isInboxItemForUser(m, currentUid)),
    [messages, currentUid]
  );
  const unreadCount = useMemo(
    () => inboxItems.filter((m) => !isMessageReadBy(m, currentUid)).length,
    [inboxItems, currentUid]
  );
  const importantCount = useMemo(
    () => inboxItems.filter((m) => m.priority === "PENTING").length,
    [inboxItems]
  );
  const filtered = useMemo(() => {
    if (filter === "UNREAD") return inboxItems.filter((m) => !isMessageReadBy(m, currentUid));
    if (filter === "IMPORTANT") return inboxItems.filter((m) => m.priority === "PENTING");
    return inboxItems;
  }, [inboxItems, filter, currentUid]);

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" style=${{ maxWidth: 640 }} onClick=${(e) => e.stopPropagation()}>
        <div className="sheet-handle"></div>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: 10, marginBottom: 10 }}>
          <div>
            <h3 style=${{ marginBottom: 2 }}>Kotak Pesan</h3>
            <p className="muted" style=${{ fontSize: 13 }}>
              ${unreadCount > 0 ? `${unreadCount} belum dibaca • ${inboxItems.length} total pesan` : `${inboxItems.length} total pesan • Semua terbaca`}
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
              ["ALL", `Semua (${inboxItems.length})`],
              ["UNREAD", `Belum Dibaca (${unreadCount})`],
              ["IMPORTANT", `Penting (${importantCount})`]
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
              <p className="muted" style=${{ fontSize: 13 }}>Pesan dari Admin sekolah akan tampil di sini secara real-time.</p>
            </div>
          `}
          ${filtered.map((m) => {
            const read = isMessageReadBy(m, currentUid);
            const important = m.priority === "PENTING";
            const expanded = expandedId === m.id;
            const timeMs = toMillisSafe(m.createdAt || m.updatedAt);
            const isBroadcast = m.recipientUid === "ALL";
            return html`
              <div
                key=${m.id}
                className=${`msg-item ${!read ? "unread" : ""} ${important ? "important" : ""}`}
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
                  ${important && html`<span className="msg-priority-chip">PENTING</span>`}
                </div>
                <div className="msg-meta">
                  Dari ${m.senderName || "Admin"} (${m.senderRole || "Admin"}) • ${isBroadcast ? "Siaran Semua" : "Pribadi"}${timeMs ? ` • ${formatRelativeTimeId(timeMs, nowMs)}` : ""}
                </div>
                <div className=${`msg-body ${expanded ? "expanded" : ""}`}>${m.body}</div>
                ${expanded && !read && html`
                  <div style=${{ textAlign: "right", marginTop: 6 }}>
                    <button
                      type="button"
                      className="btn outline sm"
                      onClick=${(e) => { e.stopPropagation(); onMarkRead?.(m); }}
                    >Tandai Dibaca</button>
                  </div>
                `}
              </div>
            `;
          })}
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
      priority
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
  onDeleteMessage,
  onNotify
}) {
  const [recipientFilter, setRecipientFilter] = useState("ALL");
  const [selectedUid, setSelectedUid] = useState("ALL");
  const [priority, setPriority] = useState("NORMAL");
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
      priority
    }, () => {
      setTitle("");
      setBody("");
      setPriority("NORMAL");
    });
  };

  return html`
    <div>
      <div className="card">
        <h3>Kirim Pesan ke Pengguna Aktif</h3>
        <p className="muted" style=${{ fontSize: 13, marginTop: 0 }}>
          ${onlineCount} sedang online • ${otherUsers.length} akun aktif tercatat di sekolah ini. Pesan akan masuk langsung ke Kotak Pesan penerima di Android & Web.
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
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "center", marginBottom: 10 }}>
          <h3 style=${{ margin: 0 }}>Riwayat Pesan Terkirim</h3>
          <span className="muted" style=${{ fontSize: 13 }}>${messages.length} pesan</span>
        </div>
        ${!messages.length && html`<p className="muted">Belum ada pesan terkirim. Pesan yang dikirim akan tampil di Kotak Pesan penerima secara real-time.</p>`}
        <div style=${{ display: "flex", flexDirection: "column", gap: 10 }}>
          ${messages.map((m) => {
            const readCount = Array.isArray(m.readByUids) ? m.readByUids.length : 0;
            const timeMs = toMillisSafe(m.createdAt || m.updatedAt);
            const isBroadcast = m.recipientUid === "ALL";
            return html`
              <div key=${m.id} className=${`msg-item ${m.priority === "PENTING" ? "important" : ""}`}>
                <div className="msg-head">
                  <strong className="msg-title">${m.title}</strong>
                  <div style=${{ display: "flex", alignItems: "center", gap: 6 }}>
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
                <div className="msg-meta">
                  Untuk: ${isBroadcast ? "Semua Pengguna" : `${m.recipientName}${m.recipientClass ? ` (${formatClassList(m.recipientClass)})` : ""}`}${timeMs ? ` • ${formatRelativeTimeId(timeMs, nowMs)}` : ""}
                </div>
                <div className="msg-body expanded">${m.body}</div>
                <div className=${`msg-read-status ${readCount > 0 ? "read" : ""}`}>
                  ${readCount === 0 ? "Belum dibaca" : isBroadcast ? `✓✓ Dibaca oleh ${readCount} pengguna` : "✓✓ Sudah dibaca"}
                </div>
              </div>
            `;
          })}
        </div>
      </div>
    </div>
  `;
}
