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

    fun generatePrintableQrCardBitmap(
        studentName: String,
        nipd: String,
        nisn: String?,
        className: String,
        qrPayload: String,
        schoolName: String,
        logoDataUrl: String = "",
        letterheadHeader: String = "",
        letterheadAddress: String = ""
    ): Bitmap? {
        val qrValue = effectiveQrCode(qrPayload, nipd)
        val qrBmp = generateQrBitmap(qrValue, 520) ?: return null
        val logoBmp = decodeLogoBitmap(logoDataUrl)
        val cleanHeader = letterheadHeader.trim()
        val cleanAddress = letterheadAddress.trim()
        return try {
            val width = 900
            val height = 1220
            val card = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = android.graphics.Canvas(card)
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

            // Background
            canvas.drawColor(Color.parseColor("#F5F9FA"))

            // Outer white card
            paint.color = Color.WHITE
            canvas.drawRoundRect(36f, 36f, (width - 36).toFloat(), (height - 36).toFloat(), 48f, 48f, paint)

            // Top teal header band
            paint.color = Color.rgb(15, 92, 110)
            canvas.drawRoundRect(36f, 36f, (width - 36).toFloat(), 260f, 48f, 48f, paint)
            canvas.drawRect(36f, 180f, (width - 36).toFloat(), 260f, paint)

            if (logoBmp != null) {
                paint.color = Color.WHITE
                canvas.drawRoundRect(68f, 78f, 200f, 210f, 24f, 24f, paint)
                val scale = minOf(116f / logoBmp.width.coerceAtLeast(1), 116f / logoBmp.height.coerceAtLeast(1))
                val dw = logoBmp.width * scale
                val dh = logoBmp.height * scale
                val left = 76f + (116f - dw) / 2f
                val top = 86f + (116f - dh) / 2f
                canvas.drawBitmap(logoBmp, null, RectF(left, top, left + dw, top + dh), paint)

                paint.textAlign = android.graphics.Paint.Align.LEFT
                val tx = 224f
                if (cleanHeader.isNotEmpty()) {
                    paint.color = Color.parseColor("#D9F1F6")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 22f
                    canvas.drawText(cleanHeader.take(40), tx, 108f, paint)
                }
                paint.color = Color.WHITE
                paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                paint.textSize = 34f
                canvas.drawText(schoolName.take(30), tx, if (cleanHeader.isNotEmpty()) 150f else 132f, paint)
                paint.typeface = android.graphics.Typeface.DEFAULT
                paint.textSize = 21f
                paint.color = Color.parseColor("#D9F1F6")
                canvas.drawText(
                    if (cleanAddress.isNotEmpty()) cleanAddress.take(48) else "KARTU ABSENSI SISWA • HADIRKU",
                    tx,
                    if (cleanHeader.isNotEmpty()) 186f else 174f,
                    paint
                )
                if (cleanAddress.isNotEmpty()) {
                    paint.color = Color.parseColor("#FEF3C7")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 20f
                    canvas.drawText("KARTU ABSENSI SISWA • HADIRKU", tx, 218f, paint)
                }
            } else {
                paint.textAlign = android.graphics.Paint.Align.CENTER
                if (cleanHeader.isNotEmpty()) {
                    paint.color = Color.parseColor("#D9F1F6")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 23f
                    canvas.drawText(cleanHeader.take(46), width / 2f, 96f, paint)
                }
                paint.color = Color.WHITE
                paint.typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                paint.textSize = 40f
                canvas.drawText(schoolName.take(32), width / 2f, if (cleanHeader.isNotEmpty()) 146f else 128f, paint)
                paint.typeface = android.graphics.Typeface.DEFAULT
                paint.textSize = 23f
                paint.color = Color.parseColor("#D9F1F6")
                canvas.drawText(
                    if (cleanAddress.isNotEmpty()) cleanAddress.take(60) else "KARTU ABSENSI SISWA • HADIRKU",
                    width / 2f,
                    if (cleanHeader.isNotEmpty()) 184f else 176f,
                    paint
                )
                if (cleanAddress.isNotEmpty()) {
                    paint.color = Color.parseColor("#FEF3C7")
                    paint.typeface = android.graphics.Typeface.DEFAULT_BOLD
                    paint.textSize = 22f
                    canvas.drawText("KARTU ABSENSI SISWA • HADIRKU", width / 2f, 222f, paint)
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
