import React, { useMemo, useState } from "https://esm.sh/react@18.3.1";
import { TITLE_LABELS } from "./firebase-service.js";
import { html } from "./components.js";
import { formatClassList, formatRelativeTimeId, initials, isPresenceOnline, safeLogoSrc, toMillisSafe } from "./qr-csv.js";

export function LoginGreetingBanner({ title, subtitle, onDismiss, holidayGreeting = null }) {
  if (!title) return null;
  const isHoliday = Boolean(holidayGreeting);
  const icon = holidayGreeting?.isMajorHoliday ? "🎉" : isHoliday ? "🏖️" : "👋";
  return html`
    <div className=${`welcome-banner no-print ${isHoliday ? "holiday" : ""}`} role="status">
      <div className="welcome-icon" aria-hidden="true">${icon}</div>
      <div style=${{ flex: 1, minWidth: 0 }}>
        <strong>${title}</strong>
        <span>${subtitle}</span>
        ${holidayGreeting && html`
          <div className="welcome-holiday-box">
            <strong>${holidayGreeting.headline}</strong>
            <span>${holidayGreeting.message}</span>
            ${Array.isArray(holidayGreeting.items) && holidayGreeting.items.length > 1 && html`
              <div className="holiday-item-list">
                ${holidayGreeting.items.map((item, idx) => html`
                  <div key=${idx} className="holiday-item-card">
                    <strong>${item.badge} • ${item.dateRange}</strong>
                    <span>${item.label}</span>
                  </div>
                `)}
              </div>
            `}
          </div>
        `}
      </div>
      <button
        type="button"
        className="welcome-close"
        aria-label="Tutup sapaan"
        onClick=${onDismiss}
      >×</button>
    </div>
  `;
}

export function OnlinePresenceCard({ presences = [], currentUid = "", onOpen }) {
  const nowMs = Date.now();
  const onlineUsers = useMemo(
    () => presences.filter((p) => isPresenceOnline(p, nowMs)),
    [presences, Math.floor(nowMs / 30000)]
  );
  const preview = (onlineUsers.length ? onlineUsers : presences).slice(0, 4);
  const onlineCount = onlineUsers.length;
  const subText = onlineCount > 0
    ? onlineUsers.slice(0, 2).map((p) => (p.uid === currentUid ? "Anda" : String(p.displayName || "").split(/\s+/)[0])).join(", ") +
      (onlineCount > 2 ? ` +${onlineCount - 2} lainnya` : "")
    : presences.length > 0
    ? `${presences.length} akun pernah login di sekolah ini`
    : "Belum ada aktivitas login tercatat";

  return html`
    <button type="button" className="presence-card no-print" onClick=${onOpen}>
      <span className=${`presence-badge-dot ${onlineCount > 0 ? "online" : ""}`}></span>
      <div className="presence-card-body">
        <strong>${onlineCount > 0 ? `${onlineCount} Pengguna Sedang Login` : `Aktivitas Login (${presences.length})`}</strong>
        <span>${subText}</span>
      </div>
      ${preview.length > 0 && html`
        <div className="presence-avatars" aria-hidden="true">
          ${preview.map((p) => {
            const on = onlineUsers.some((x) => x.uid === p.uid);
            const src = safeLogoSrc(p.photoUrl);
            return src
              ? html`<img key=${p.uid} src=${src} alt=${p.displayName || ""} className=${`presence-mini-avatar ${on ? "online" : ""}`} style=${{ objectFit: "cover" }} />`
              : html`<span key=${p.uid} className=${`presence-mini-avatar ${on ? "online" : ""}`}>${initials(p.displayName || "?").slice(0, 2)}</span>`;
          })}
        </div>
      `}
      <span className="presence-arrow" aria-hidden="true">›</span>
    </button>
  `;
}

export function OnlinePresenceModal({ presences = [], currentUid = "", canSeeEmail = false, canSendMessage = false, onSendMessageTo = null, onClose }) {
  const [filter, setFilter] = useState("ALL");
  const nowMs = Date.now();

  const enriched = useMemo(() => {
    return presences
      .map((p) => ({
        ...p,
        isOnline: isPresenceOnline(p, nowMs),
        seenMs: toMillisSafe(p.lastSeenAt || p.updatedAt || p.lastLoginAt),
        loginMs: toMillisSafe(p.lastLoginAt || p.updatedAt)
      }))
      .sort((a, b) => Number(b.isOnline) - Number(a.isOnline) || b.seenMs - a.seenMs);
  }, [presences, Math.floor(nowMs / 15000)]);

  const counts = useMemo(() => ({
    ALL: enriched.length,
    ONLINE: enriched.filter((p) => p.isOnline).length,
    STAFF: enriched.filter((p) => p.title !== "SISWA").length,
    STUDENT: enriched.filter((p) => p.title === "SISWA").length
  }), [enriched]);

  const filtered = useMemo(() => {
    if (filter === "ONLINE") return enriched.filter((p) => p.isOnline);
    if (filter === "STAFF") return enriched.filter((p) => p.title !== "SISWA");
    if (filter === "STUDENT") return enriched.filter((p) => p.title === "SISWA");
    return enriched;
  }, [enriched, filter]);

  return html`
    <div className="modal-backdrop" onClick=${onClose}>
      <div className="modal" style=${{ maxWidth: 620 }} onClick=${(e) => e.stopPropagation()}>
        <div className="sheet-handle"></div>
        <div style=${{ display: "flex", justifyContent: "space-between", alignItems: "flex-start", gap: 10, marginBottom: 10 }}>
          <div>
            <h3 style=${{ marginBottom: 2 }}>Pengguna Sedang Login</h3>
            <p className="muted" style=${{ fontSize: 13 }}>
              ${counts.ONLINE} aktif sekarang • ${counts.ALL} total akun tercatat di sekolah ini
            </p>
          </div>
          <button className="btn outline sm" onClick=${onClose}>Tutup</button>
        </div>

        <div className="chip-row" style=${{ marginBottom: 12 }}>
          ${[
            ["ALL", `Semua (${counts.ALL})`],
            ["ONLINE", `Online (${counts.ONLINE})`],
            ["STAFF", `Guru/Petugas (${counts.STAFF})`],
            ["STUDENT", `Siswa (${counts.STUDENT})`]
          ].map(([id, label]) => html`
            <button key=${id} className=${`chip ${filter === id ? "active" : ""}`} onClick=${() => setFilter(id)}>${label}</button>
          `)}
        </div>

        <div className="presence-list">
          ${!filtered.length && html`<p className="muted" style=${{ textAlign: "center", padding: "24px 0" }}>Belum ada pengguna pada filter ini.</p>`}
          ${filtered.map((p) => {
            const isSelf = p.uid === currentUid;
            const cls = formatClassList(p.assignedClass);
            const roleLabel = TITLE_LABELS[p.title] || p.title || "Pengguna";
            return html`
              <div key=${p.uid} className=${`presence-row ${p.isOnline ? "online" : ""}`}>
                <div className="presence-row-avatar-wrap">
                  ${safeLogoSrc(p.photoUrl)
                    ? html`<img src=${safeLogoSrc(p.photoUrl)} alt=${p.displayName || ""} className=${`presence-row-avatar ${p.isOnline ? "online" : ""}`} style=${{ objectFit: "cover" }} />`
                    : html`<div className=${`presence-row-avatar ${p.isOnline ? "online" : ""}`}>${initials(p.displayName || "?")}</div>`}
                  <span className=${`presence-row-dot ${p.isOnline ? "online" : ""}`}></span>
                </div>
                <div className="presence-row-info">
                  <strong>${p.displayName || "Pengguna"}${isSelf ? " (Anda)" : ""}</strong>
                  <div className="presence-row-role">${roleLabel}${cls ? ` • ${cls}` : ""}</div>
                  ${canSeeEmail && p.email && html`<div className="mono muted" style=${{ fontSize: 11 }}>${p.email}</div>`}
                  <div className=${`presence-row-meta ${p.isOnline ? "online" : ""}`}>
                    ${p.platform === "WEB" ? "🌐 Web" : "📱 Android"} • ${p.isOnline ? "Online" : `Terakhir ${formatRelativeTimeId(p.seenMs, nowMs)}`}${p.loginMs ? ` • Login ${formatRelativeTimeId(p.loginMs, nowMs)}` : ""}
                  </div>
                </div>
                ${canSendMessage && onSendMessageTo && !isSelf && html`
                  <button
                    type="button"
                    className="btn sm soft"
                    onClick=${() => onSendMessageTo(p)}
                  >Kirim Pesan</button>
                `}
              </div>
            `;
          })}
        </div>
      </div>
    </div>
  `;
}
