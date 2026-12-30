package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.RectF
import android.net.Uri
import android.util.Base64
import com.example.data.AttendanceStatus
import com.example.data.CheckInMethod
import com.example.data.SchoolSettings
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object QrAndGeoUtils {

    fun effectiveQrCode(qrCode: String, nipd: String): String {
        val clean = qrCode.trim()
        return if (clean.isBlank() || clean.startsWith("HKR:", ignoreCase = true)) {
            nipd.trim()
        } else {
            clean
        }
    }

    fun normalizeScannedQr(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("HKR:", ignoreCase = true)) {
            trimmed.substring(4).trim()
        } else {
            trimmed
        }
    }

    data class ParsedCheckInQr(
        val ownerId: String,
        val sessionId: String,
        val token: String
    )

    fun parseCheckInQrPayload(raw: String?): ParsedCheckInQr? {
        val clean = raw?.trim().orEmpty()
        if (!clean.startsWith("HADIRKU_CHECKIN:")) return null
        val parts = clean.split(":")
        if (parts.size != 4) return null
        val ownerId = parts[1].trim()
        val sessionId = parts[2].trim()
        val token = parts[3].trim()
        val idRegex = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
        val tokenRegex = Regex("^[a-zA-Z0-9]{8,64}$")
        if (!ownerId.matches(idRegex) || !sessionId.matches(idRegex) || !token.matches(tokenRegex)) {
            return null
        }
        return ParsedCheckInQr(ownerId, sessionId, token)
    }

    fun generateQrSessionToken(length: Int = 16): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghjkmnpqrstuvwxyz23456789"
        val rnd = java.security.SecureRandom()
        return buildString(length) {
            repeat(length) {
                append(alphabet[rnd.nextInt(alphabet.length)])
            }
        }
    }

    fun parseClassList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        val seen = LinkedHashSet<String>()
        raw.split(Regex("[,;|\\n]")).forEach { part ->
            val clean = part.trim()
            if (clean.isNotEmpty()) {
                val key = clean.lowercase(Locale.ROOT)
                if (seen.none { it.lowercase(Locale.ROOT) == key }) {
                    seen.add(clean)
                }
            }
        }
        return seen.toList()
    }

    fun normalizeClassList(raw: String?, maxLen: Int = 240): String {
        val parts = parseClassList(raw)
        if (parts.isEmpty()) return ""
        val joined = StringBuilder()
        for (p in parts) {
            val candidate = if (joined.isEmpty()) p else "$joined,$p"
            if (candidate.length <= maxLen) {
                if (joined.isNotEmpty()) joined.append(',')
                joined.append(p)
            } else {
                break
            }
        }
        return joined.toString()
    }

    fun formatClassList(raw: String?): String = parseClassList(raw).joinToString(", ")

    fun matchesAssignedClass(assignedRaw: String?, className: String?): Boolean {
        val target = className?.trim().orEmpty()
        if (target.isEmpty()) return false
        val targetLower = target.lowercase(Locale.ROOT)
        return parseClassList(assignedRaw).any { it.lowercase(Locale.ROOT) == targetLower }
    }

    fun timeGreetingId(hourOfDay: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String = when (hourOfDay) {
        in 4..10 -> "Selamat pagi"
        in 11..14 -> "Selamat siang"
        in 15..17 -> "Selamat sore"
        else -> "Selamat malam"
    }

    fun buildLoginGreeting(
        name: String,
        roleLabel: String,
        schoolName: String,
        assignedClass: String? = null,
        email: String? = null,
        holidayGreeting: HolidayGreeting? = null
    ): String {
        val greeting = timeGreetingId()
        val fullName = name.trim().ifBlank { "Pengguna" }
        val cleanEmail = email?.trim().orEmpty()
        val identity = if (cleanEmail.isNotBlank()) "$fullName ($cleanEmail)" else fullName
        val cleanClass = formatClassList(assignedClass)
        val rolePart = if (cleanClass.isNotBlank()) "$roleLabel ($cleanClass)" else roleLabel
        val schoolPart = schoolName.trim().ifBlank { "HadirKu" }
        val base = "$greeting! Login sebagai: $identity • $rolePart di $schoolPart."
        return if (holidayGreeting != null) {
            "$base ${holidayGreeting.headline}"
        } else {
            base
        }
    }

    fun isPresenceOnline(online: Boolean, lastSeenMillis: Long, nowMillis: Long = System.currentTimeMillis()): Boolean {
        if (!online) return false
        if (lastSeenMillis <= 0L) return false
        return (nowMillis - lastSeenMillis) <= 5L * 60L * 1000L
    }

    fun formatRelativeTimeId(timeMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        if (timeMillis <= 0L) return "-"
        val diffSec = ((nowMillis - timeMillis) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "Baru saja"
            diffSec < 3600L -> "${diffSec / 60L} mnt lalu"
            diffSec < 86400L -> "${diffSec / 3600L} jam lalu"
            diffSec < 172800L -> "Kemarin"
            else -> SimpleDateFormat("dd MMM HH:mm", Locale.forLanguageTag("id-ID")).format(Date(timeMillis))
        }
    }

    fun generateQrBitmap(content: String, sizePx: Int = 512): Bitmap? {
        if (content.isBlank()) return null
        return try {
            val hints = mapOf(
                EncodeHintType.MARGIN to 1,
                EncodeHintType.CHARACTER_SET to "UTF-8"
            )
            val matrix = QRCodeWriter().encode(
                content,
                BarcodeFormat.QR_CODE,
                sizePx,
                sizePx,
                hints
            )
            val pixels = IntArray(sizePx * sizePx)
            val darkColor = Color.rgb(15, 92, 110) // Deep teal brand QR
            for (y in 0 until sizePx) {
                val rowOffset = y * sizePx
                for (x in 0 until sizePx) {
                    pixels[rowOffset + x] = if (matrix[x, y]) darkColor else Color.WHITE
                }
            }
            Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888).apply {
                setPixels(pixels, 0, sizePx, 0, 0, sizePx, sizePx)
            }
        } catch (_: Exception) {
            null
        }
    }

    fun safeLogoUrl(raw: String?): String {
        val clean = raw?.trim().orEmpty()
        if (clean.isEmpty() || clean.length > 150000) return ""
        val isDataUrl = clean.startsWith("data:image/png;base64,") ||
            clean.startsWith("data:image/jpeg;base64,") ||
            clean.startsWith("data:image/webp;base64,")
        return if (isDataUrl || clean.startsWith("https://")) clean else ""
    }

    fun decodeLogoBitmap(raw: String?): Bitmap? {
        val safe = safeLogoUrl(raw)
        if (!safe.startsWith("data:image/")) return null
        val commaIdx = safe.indexOf(',')
        if (commaIdx <= 0 || commaIdx >= safe.lastIndex) return null
        return try {
            val bytes = Base64.decode(safe.substring(commaIdx + 1), Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    fun encodeLogoDataUrl(context: Context, uri: Uri): String? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val sides = listOf(192, 160, 128, 96)
            for (maxSide in sides) {
                val scale = (maxSide.toFloat() / maxOf(original.width, original.height).coerceAtLeast(1)).coerceAtMost(1f)
                val w = (original.width * scale).roundToInt().coerceAtLeast(1)
                val h = (original.height * scale).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(original, w, h, true)

                val pngOut = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.PNG, 100, pngOut)
                val pngUrl = "data:image/png;base64," + Base64.encodeToString(pngOut.toByteArray(), Base64.NO_WRAP)
                if (pngUrl.length <= 145000) return pngUrl

                val jpgOut = ByteArrayOutputStream()
                scaled.compress(Bitmap.CompressFormat.JPEG, 82, jpgOut)
                val jpgUrl = "data:image/jpeg;base64," + Base64.encodeToString(jpgOut.toByteArray(), Base64.NO_WRAP)
                if (jpgUrl.length <= 145000) return jpgUrl
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    fun encodeBannerDataUrl(context: Context, uri: Uri): String? {
        return try {
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: return null
            val original = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
            val widths = listOf(760, 640, 540, 440)
            val qualities = listOf(78, 66, 54)
            for (maxSide in widths) {
                val scale = (maxSide.toFloat() / maxOf(original.width, original.height).coerceAtLeast(1)).coerceAtMost(1f)
                val w = (original.width * scale).roundToInt().coerceAtLeast(1)
                val h = (original.height * scale).roundToInt().coerceAtLeast(1)
                val scaled = Bitmap.createScaledBitmap(original, w, h, true)
                for (q in qualities) {
                    val jpgOut = ByteArrayOutputStream()
                    scaled.compress(Bitmap.CompressFormat.JPEG, q, jpgOut)
                    val jpgUrl = "data:image/jpeg;base64," + Base64.encodeToString(jpgOut.toByteArray(), Base64.NO_WRAP)
                    if (jpgUrl.length <= 145000) return jpgUrl
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private const val PREFS_BRANDING = "hadirku_login_branding"
    private const val KEY_LOGIN_BANNER = "login_banner_url"
    private const val KEY_LOGIN_SCHOOL = "login_school_name"

    fun saveLoginBrandingCache(context: Context, loginBannerUrl: String, schoolName: String) {
        try {
            val safeUrl = safeLogoUrl(loginBannerUrl)
            context.getSharedPreferences(PREFS_BRANDING, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_LOGIN_BANNER, safeUrl)
                .putString(KEY_LOGIN_SCHOOL, schoolName.trim().take(100))
                .apply()
        } catch (_: Exception) {
        }
    }

    fun loadLoginBannerCache(context: Context): String {
        return try {
            val raw = context.getSharedPreferences(PREFS_BRANDING, Context.MODE_PRIVATE)
                .getString(KEY_LOGIN_BANNER, "")
            safeLogoUrl(raw)
        } catch (_: Exception) {
            ""
        }
    }

    fun loadLoginSchoolNameCache(context: Context): String {
        return try {
            context.getSharedPreferences(PREFS_BRANDING, Context.MODE_PRIVATE)
                .getString(KEY_LOGIN_SCHOOL, "").orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    private const val PREFS_AUTOJOIN = "hadirku_autojoin"

    fun emailInviteId(rawEmail: String): String {
        val clean = rawEmail.trim().lowercase(Locale.US)
        val digest = java.security.MessageDigest.getInstance("SHA-256")
            .digest(clean.toByteArray(Charsets.UTF_8))
        val hex = buildString(digest.size * 2) {
            for (b in digest) {
                val v = b.toInt() and 0xFF
                append("0123456789abcdef"[v ushr 4])
                append("0123456789abcdef"[v and 0x0F])
            }
        }
        return "em_${hex.take(40)}"
    }

    fun saveAutoJoinDismissed(context: Context, uid: String, dismissed: Boolean) {
        if (uid.isBlank()) return
        try {
            context.getSharedPreferences(PREFS_AUTOJOIN, Context.MODE_PRIVATE)
                .edit()
                .putBoolean("dismissed_$uid", dismissed)
                .apply()
        } catch (_: Exception) {
        }
    }

    fun isAutoJoinDismissed(context: Context, uid: String): Boolean {
        if (uid.isBlank()) return false
        return try {
            context.getSharedPreferences(PREFS_AUTOJOIN, Context.MODE_PRIVATE)
                .getBoolean("dismissed_$uid", false)
        } catch (_: Exception) {
            false
        }
    }

    fun generatePrintableQrCardBitmap(
        studentName: String,
        nipd: String,
        nisn: String?,
        className: String,
        qrPayload: String,
        schoolName: String,
        logoDataUrl: String = "",
        letterheadHeader: String = "",
        letterheadAddress: String = "",
        foundationLogoDataUrl: String = "",
        departments: String = ""
    ): Bitmap? {
        val qrValue = effectiveQrCode(qrPayload, nipd)
        val qrBmp = generateQrBitmap(qrValue, 520) ?: return null
        val logoBmp = decodeLogoBitmap(logoDataUrl)
        val foundationBmp = decodeLogoBitmap(foundationLogoDataUrl)
        val cleanHeader = letterheadHeader.trim()
        val cleanAddress = letterheadAddress.trim()
        val deptText = departments.split(",", ";", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .joinToString(" • ")
        return try {
            val width = 900
            val height = 1220
            val card = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(card)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

            fun drawLogoBox(bmp: Bitmap, x: Float, y: Float, boxSize: Float) {
                paint.color = Color.WHITE
                canvas.drawRoundRect(x, y, x + boxSize, y + boxSize, 22f, 22f, paint)
                val inner = boxSize - 12f
                val scale = minOf(inner / bmp.width.coerceAtLeast(1), inner / bmp.height.coerceAtLeast(1))
                val dw = bmp.width * scale
                val dh = bmp.height * scale
                val left = x + 6f + (inner - dw) / 2f
                val top = y + 6f + (inner - dh) / 2f
                canvas.drawBitmap(bmp, null, RectF(left, top, left + dw, top + dh), paint)
            }

            // Background
            canvas.drawColor(Color.parseColor("#F5F9FA"))

            // Outer white card
            paint.color = Color.WHITE
            canvas.drawRoundRect(36f, 36f, (width - 36).toFloat(), (height - 36).toFloat(), 48f, 48f, paint)

            // Top teal header band
            paint.color = Color.rgb(15, 92, 110)
            canvas.drawRoundRect(36f, 36f, (width - 36).toFloat(), 264f, 48f, 48f, paint)
            canvas.drawRect(36f, 180f, (width - 36).toFloat(), 264f, paint)

            if (foundationBmp != null && logoBmp != null) {
                drawLogoBox(logoBmp, 64f, 86f, 114f)
                drawLogoBox(foundationBmp, 722f, 86f, 114f)

                paint.textAlign = android.graphics.Paint.Align.CENTER
                if (cleanHeader.isNotEmpty()) {
                    paint.color = Color.parseColor("#D9F1F6")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 20f
                    canvas.drawText(cleanHeader.take(38), width / 2f, 96f, paint)
                }
                paint.color = Color.WHITE
                paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                paint.textSize = 32f
                canvas.drawText(schoolName.take(26), width / 2f, if (cleanHeader.isNotEmpty()) 138f else 122f, paint)
                if (deptText.isNotEmpty()) {
                    paint.color = Color.parseColor("#FEF3C7")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 18f
                    canvas.drawText(deptText.take(44), width / 2f, if (cleanHeader.isNotEmpty()) 172f else 160f, paint)
                }
                paint.typeface = android.graphics.Typeface.DEFAULT
                paint.textSize = 18f
                paint.color = Color.parseColor("#D9F1F6")
                canvas.drawText(
                    if (cleanAddress.isNotEmpty()) cleanAddress.take(46) else "KARTU ABSENSI SISWA • HADIRKU",
                    width / 2f,
                    if (deptText.isNotEmpty()) 204f else 186f,
                    paint
                )
                if (cleanAddress.isNotEmpty()) {
                    paint.color = Color.parseColor("#FEF3C7")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 18f
                    canvas.drawText("KARTU ABSENSI SISWA • HADIRKU", width / 2f, 234f, paint)
                }
            } else if (logoBmp != null || foundationBmp != null) {
                val soloBmp = logoBmp ?: foundationBmp!!
                drawLogoBox(soloBmp, 68f, 82f, 128f)

                paint.textAlign = android.graphics.Paint.Align.LEFT
                val tx = 220f
                if (cleanHeader.isNotEmpty()) {
                    paint.color = Color.parseColor("#D9F1F6")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 21f
                    canvas.drawText(cleanHeader.take(40), tx, 102f, paint)
                }
                paint.color = Color.WHITE
                paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                paint.textSize = 33f
                canvas.drawText(schoolName.take(29), tx, if (cleanHeader.isNotEmpty()) 142f else 124f, paint)
                if (deptText.isNotEmpty()) {
                    paint.color = Color.parseColor("#FEF3C7")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 19f
                    canvas.drawText(deptText.take(48), tx, if (cleanHeader.isNotEmpty()) 174f else 160f, paint)
                }
                paint.typeface = android.graphics.Typeface.DEFAULT
                paint.textSize = 20f
                paint.color = Color.parseColor("#D9F1F6")
                canvas.drawText(
                    if (cleanAddress.isNotEmpty()) cleanAddress.take(48) else "KARTU ABSENSI SISWA • HADIRKU",
                    tx,
                    if (deptText.isNotEmpty()) 204f else 186f,
                    paint
                )
                if (cleanAddress.isNotEmpty()) {
                    paint.color = Color.parseColor("#FEF3C7")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 19f
                    canvas.drawText("KARTU ABSENSI SISWA • HADIRKU", tx, 234f, paint)
                }
            } else {
                paint.textAlign = android.graphics.Paint.Align.CENTER
                if (cleanHeader.isNotEmpty()) {
                    paint.color = Color.parseColor("#D9F1F6")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 22f
                    canvas.drawText(cleanHeader.take(46), width / 2f, 94f, paint)
                }
                paint.color = Color.WHITE
                paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                paint.textSize = 38f
                canvas.drawText(schoolName.take(32), width / 2f, if (cleanHeader.isNotEmpty()) 138f else 120f, paint)
                if (deptText.isNotEmpty()) {
                    paint.color = Color.parseColor("#FEF3C7")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 20f
                    canvas.drawText(deptText.take(54), width / 2f, if (cleanHeader.isNotEmpty()) 172f else 158f, paint)
                }
                paint.typeface = android.graphics.Typeface.DEFAULT
                paint.textSize = 21f
                paint.color = Color.parseColor("#D9F1F6")
                canvas.drawText(
                    if (cleanAddress.isNotEmpty()) cleanAddress.take(60) else "KARTU ABSENSI SISWA • HADIRKU",
                    width / 2f,
                    if (deptText.isNotEmpty()) 204f else 184f,
                    paint
                )
                if (cleanAddress.isNotEmpty()) {
                    paint.color = Color.parseColor("#FEF3C7")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 20f
                    canvas.drawText("KARTU ABSENSI SISWA • HADIRKU", width / 2f, 236f, paint)
                }
            }

            paint.textAlign = android.graphics.Paint.Align.CENTER
            // QR box border
            paint.color = Color.parseColor("#D7ECEF")
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeWidth = 6f
            canvas.drawRoundRect(160f, 300f, 740f, 880f, 36f, 36f, paint)
            paint.style = android.graphics.Paint.Style.FILL

            // Draw QR bitmap
            canvas.drawBitmap(qrBmp, 190f, 330f, null)

            // Student details
            paint.color = Color.rgb(15, 39, 46)
            paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            paint.textSize = 44f
            canvas.drawText(studentName.take(28), width / 2f, 955f, paint)

            paint.color = Color.rgb(15, 92, 110)
            paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
            paint.textSize = 32f
            canvas.drawText(className.take(34), width / 2f, 1008f, paint)

            paint.color = Color.rgb(74, 98, 104)
            paint.typeface = android.graphics.Typeface.MONOSPACE
            paint.textSize = 29f
            canvas.drawText("NIPD: $nipd", width / 2f, 1068f, paint)
            if (!nisn.isNullOrBlank()) {
                canvas.drawText("NISN: $nisn", width / 2f, 1110f, paint)
            }

            paint.color = Color.rgb(130, 150, 155)
            paint.typeface = android.graphics.Typeface.DEFAULT
            paint.textSize = 22f
            canvas.drawText("Tunjukkan kode QR ini saat presensi di sekolah", width / 2f, 1158f, paint)

            card
        } catch (_: Exception) {
            qrBmp
        }
    }

    fun calculateDistanceMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Int {
        val earthRadius = 6371000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return (earthRadius * c).roundToInt()
    }

    fun formatDistance(meters: Int?): String {
        if (meters == null) return "-"
        return if (meters >= 1000) {
            String.format(Locale.US, "%.2f km", meters / 1000.0)
        } else {
            "$meters m"
        }
    }

    fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    fun yesterdayDateKey(): String {
        val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
        return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
    }

    fun currentTimeText(): String =
        SimpleDateFormat("HH:mm", Locale.US).format(Date())

    fun formatGreetingDate(): String =
        SimpleDateFormat("EEEE, d MMMM yyyy", Locale.forLanguageTag("id-ID")).format(Date())

    fun computeAttendanceStatus(settings: SchoolSettings): AttendanceStatus {
        val cal = Calendar.getInstance()
        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val cutoffMinutes = settings.lateHourInt() * 60 + settings.lateMinuteInt()
        return if (nowMinutes > cutoffMinutes) {
            AttendanceStatus.TERLAMBAT
        } else {
            AttendanceStatus.HADIR
        }
    }

    fun computeMethod(qr: Boolean, location: Boolean, face: Boolean): CheckInMethod {
        return when {
            qr && location && face -> CheckInMethod.QR_MAP_FACE
            qr && !location && !face -> CheckInMethod.QR
            face && !qr && !location -> CheckInMethod.FACE
            location && !qr && !face -> CheckInMethod.MAP
            qr || location || face -> CheckInMethod.QR_MAP_FACE
            else -> CheckInMethod.MANUAL
        }
    }

    fun initials(name: String): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "S"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "${parts[0].first()}${parts[1].first()}".uppercase()
        }
    }
}
