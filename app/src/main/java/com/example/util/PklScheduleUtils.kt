package com.example.util

import com.example.data.AttendanceStatus
import com.example.data.PklShift
import com.example.data.SchoolSettings
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.Locale

object PklScheduleUtils {
    private val TIME_REGEX = Regex("^([01]\\d|2[0-3]):[0-5]\\d$")
    private val DATE_REGEX = Regex("^\\d{4}-\\d{2}-\\d{2}$")

    private val DAY_LABELS = mapOf(
        1 to "Sen",
        2 to "Sel",
        3 to "Rab",
        4 to "Kam",
        5 to "Jum",
        6 to "Sab",
        7 to "Min"
    )

    val allDayEntries: List<Pair<Int, String>> = listOf(
        1 to "Sen",
        2 to "Sel",
        3 to "Rab",
        4 to "Kam",
        5 to "Jum",
        6 to "Sab",
        7 to "Min"
    )

    fun defaultPresets(): List<PklShift> = listOf(
        PklShift(
            id = "pagi",
            name = "Shift Pagi",
            startTime = "07:00",
            lateAfterTime = "07:15",
            endTime = "15:00",
            activeDays = "1,2,3,4,5,6",
            classes = "",
            enabled = true
        ),
        PklShift(
            id = "siang",
            name = "Shift Siang",
            startTime = "14:00",
            lateAfterTime = "14:15",
            endTime = "21:00",
            activeDays = "1,2,3,4,5,6",
            classes = "",
            enabled = true
        ),
        PklShift(
            id = "malam",
            name = "Shift Malam",
            startTime = "21:00",
            lateAfterTime = "21:15",
            endTime = "05:00",
            activeDays = "1,2,3,4,5,6,7",
            classes = "",
            enabled = true
        )
    )

    fun isValidTime(raw: String): Boolean = TIME_REGEX.matches(raw.trim())

    fun isValidDateOrEmpty(raw: String): Boolean {
        val clean = raw.trim()
        return clean.isEmpty() || DATE_REGEX.matches(clean)
    }

    fun sanitizeShiftId(raw: String): String {
        val cleaned = raw.trim().lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .take(40)
        return cleaned.ifBlank { "shift_${System.currentTimeMillis().toString(36)}" }
    }

    fun timeToMinutes(hhmm: String, fallback: Int = 7 * 60): Int {
        val parts = hhmm.trim().split(":")
        if (parts.size != 2) return fallback
        val h = parts[0].toIntOrNull() ?: return fallback
        val m = parts[1].toIntOrNull() ?: return fallback
        return (h.coerceIn(0, 23) * 60) + m.coerceIn(0, 59)
    }

    fun parseActiveDays(raw: String): Set<Int> {
        val out = linkedSetOf<Int>()
        raw.split(",", ";", " ").forEach { tok ->
            val n = tok.trim().toIntOrNull()
            if (n != null && n in 1..7) out.add(n)
        }
        return if (out.isEmpty()) setOf(1, 2, 3, 4, 5, 6) else out
    }

    fun serializeActiveDays(days: Set<Int>): String =
        days.filter { it in 1..7 }.sorted().joinToString(",")

    fun formatShiftDays(activeDays: String): String {
        val sorted = parseActiveDays(activeDays).sorted()
        return when {
            sorted.size == 7 -> "Setiap hari"
            sorted == listOf(1, 2, 3, 4, 5) -> "Sen–Jum"
            sorted == listOf(1, 2, 3, 4, 5, 6) -> "Sen–Sab"
            else -> sorted.mapNotNull { DAY_LABELS[it] }.joinToString(", ")
        }
    }

    fun parsePklShifts(rawJson: String?): List<PklShift> {
        val text = rawJson?.trim().orEmpty()
        if (text.isEmpty()) return emptyList()
        return try {
            val arr = JSONArray(text)
            val result = mutableListOf<PklShift>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val name = o.optString("name", "").trim().take(60)
                if (name.isEmpty()) continue
                val id = sanitizeShiftId(o.optString("id", name))
                val startTime = o.optString("startTime", "07:00").trim().let { if (isValidTime(it)) it else "07:00" }
                val lateAfter = o.optString("lateAfterTime", "07:15").trim().let { if (isValidTime(it)) it else startTime }
                val endTime = o.optString("endTime", "15:00").trim().let { if (isValidTime(it)) it else "15:00" }
                val activeDays = serializeActiveDays(parseActiveDays(o.optString("activeDays", "1,2,3,4,5,6")))
                val classes = QrAndGeoUtils.normalizeClassList(o.optString("classes", ""))
                val enabled = o.optBoolean("enabled", true)
                result.add(
                    PklShift(
                        id = id,
                        name = name,
                        startTime = startTime,
                        lateAfterTime = lateAfter,
                        endTime = endTime,
                        activeDays = activeDays,
                        classes = classes,
                        enabled = enabled
                    )
                )
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun serializePklShifts(shifts: List<PklShift>): String {
        val arr = JSONArray()
        shifts.forEach { s ->
            val name = s.name.trim().take(60)
            if (name.isEmpty()) return@forEach
            val o = JSONObject()
                .put("id", sanitizeShiftId(s.id.ifBlank { name }))
                .put("name", name)
                .put("startTime", if (isValidTime(s.startTime)) s.startTime.trim() else "07:00")
                .put("lateAfterTime", if (isValidTime(s.lateAfterTime)) s.lateAfterTime.trim() else "07:15")
                .put("endTime", if (isValidTime(s.endTime)) s.endTime.trim() else "15:00")
                .put("activeDays", serializeActiveDays(parseActiveDays(s.activeDays)))
                .put("classes", QrAndGeoUtils.normalizeClassList(s.classes))
                .put("enabled", s.enabled)
            arr.put(o)
        }
        return if (arr.length() == 0) "" else arr.toString().take(16000)
    }

    /** Returns ISO weekday 1 (Monday) .. 7 (Sunday) for a YYYY-MM-DD key. */
    fun isoWeekdayForDateKey(dateKey: String): Int {
        val parts = dateKey.trim().split("-")
        if (parts.size != 3) return Calendar.MONDAY
        val y = parts[0].toIntOrNull() ?: return 1
        val m = parts[1].toIntOrNull() ?: return 1
        val d = parts[2].toIntOrNull() ?: return 1
        val cal = Calendar.getInstance()
        cal.set(y, (m - 1).coerceIn(0, 11), d.coerceIn(1, 31))
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> 1
        }
    }

    fun isDateInPklRange(settings: SchoolSettings, dateKey: String): Boolean {
        val start = settings.pklStartDate.trim()
        val end = settings.pklEndDate.trim()
        if (start.isNotEmpty() && DATE_REGEX.matches(start) && dateKey < start) return false
        if (end.isNotEmpty() && DATE_REGEX.matches(end) && dateKey > end) return false
        return true
    }

    fun isClassTargetedForPkl(settings: SchoolSettings, className: String?): Boolean {
        val raw = settings.pklTargetClasses.trim()
        if (raw.isEmpty() || raw.equals("ALL", ignoreCase = true)) return true
        return QrAndGeoUtils.matchesAssignedClass(raw, className)
    }

    fun isPklActiveForClass(
        settings: SchoolSettings,
        className: String?,
        dateKey: String = QrAndGeoUtils.todayDateKey()
    ): Boolean {
        if (!settings.pklEnabled) return false
        if (!isDateInPklRange(settings, dateKey)) return false
        return isClassTargetedForPkl(settings, className)
    }

    fun getAvailableShiftsForClass(
        settings: SchoolSettings,
        className: String?,
        dateKey: String = QrAndGeoUtils.todayDateKey()
    ): List<PklShift> {
        if (!isPklActiveForClass(settings, className, dateKey)) return emptyList()
        val weekday = isoWeekdayForDateKey(dateKey)
        return parsePklShifts(settings.pklShiftsJson).filter { shift ->
            if (!shift.enabled) return@filter false
            if (weekday !in parseActiveDays(shift.activeDays)) return@filter false
            val cls = shift.classes.trim()
            if (cls.isNotEmpty() && !cls.equals("ALL", ignoreCase = true)) {
                QrAndGeoUtils.matchesAssignedClass(cls, className)
            } else {
                true
            }
        }
    }

    /** Computes HADIR or TERLAMBAT for a PKL shift, safely handling overnight shifts (e.g. 21:00–05:00). */
    fun computePklStatus(
        shift: PklShift,
        nowHour: Int? = null,
        nowMinute: Int? = null
    ): AttendanceStatus {
        val cal = Calendar.getInstance()
        val h = nowHour ?: cal.get(Calendar.HOUR_OF_DAY)
        val m = nowMinute ?: cal.get(Calendar.MINUTE)
        val nowMin = (h * 60) + m
        val startMin = timeToMinutes(shift.startTime, 7 * 60)
        val lateMin = timeToMinutes(shift.lateAfterTime, startMin + 15)
        val endMin = timeToMinutes(shift.endTime, 15 * 60)
        val isOvernight = endMin <= startMin

        if (!isOvernight) {
            return if (nowMin > lateMin) AttendanceStatus.TERLAMBAT else AttendanceStatus.HADIR
        }
        // Overnight shift: e.g. start 21:00 (1260), late 21:15 (1275), end 05:00 (300)
        val lateWrapsPastMidnight = lateMin < startMin
        return if (!lateWrapsPastMidnight) {
            if (nowMin in (lateMin + 1)..1439 || nowMin <= endMin) AttendanceStatus.TERLAMBAT
            else AttendanceStatus.HADIR
        } else {
            if (nowMin in (lateMin + 1)..endMin) AttendanceStatus.TERLAMBAT
            else AttendanceStatus.HADIR
        }
    }

    fun getShiftStatusLabel(shift: PklShift): String {
        val cal = Calendar.getInstance()
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val startMin = timeToMinutes(shift.startTime, 7 * 60)
        val endMin = timeToMinutes(shift.endTime, 15 * 60)
        val isOvernight = endMin <= startMin
        val inProgress = if (!isOvernight) nowMin in startMin..endMin else (nowMin >= startMin || nowMin <= endMin)
        return when {
            inProgress -> "Sedang berlangsung"
            !isOvernight && nowMin < startMin -> "Belum mulai"
            !isOvernight && nowMin > endMin -> "Sudah selesai"
            else -> "Shift malam"
        }
    }
}
