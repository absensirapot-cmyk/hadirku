package com.example.util

import com.example.data.ReportRange
import com.example.data.SchoolSettings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.UUID

enum class CalendarDayCategory(
    val label: String,
    val shortLabel: String,
    val isHoliday: Boolean
) {
    LIBUR_SEMESTER("Libur Semester", "Semester", true),
    LIBUR_BESAR("Hari Besar / Nasional", "Hari Besar", true),
    LIBUR_KHUSUS("Libur Khusus Sekolah", "Khusus", true),
    HARI_EFEKTIF("Hari Efektif (Override)", "Efektif", false);

    companion object {
        fun fromRaw(raw: String?): CalendarDayCategory =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) }
                ?: LIBUR_KHUSUS
    }
}

data class SchoolCalendarEntry(
    val id: String = UUID.randomUUID().toString(),
    val startDate: String,
    val endDate: String,
    val category: CalendarDayCategory,
    val label: String
) {
    val isRange: Boolean get() = endDate > startDate
}

data class DayScheduleStatus(
    val dateKey: String,
    val isHoliday: Boolean,
    val isWeekendDefault: Boolean,
    val isEffectiveOverride: Boolean,
    val title: String,
    val subtitle: String,
    val category: CalendarDayCategory? = null
)

object SchoolCalendarUtils {

    val DEFAULT_WEEKEND_DAYS = setOf(6, 7) // 6 = Sabtu, 7 = Minggu

    val WEEKDAY_ITEMS = listOf(
        1 to "Sen",
        2 to "Sel",
        3 to "Rab",
        4 to "Kam",
        5 to "Jum",
        6 to "Sab",
        7 to "Min"
    )

    private val WEEKDAY_FULL_NAMES = mapOf(
        1 to "Senin",
        2 to "Selasa",
        3 to "Rabu",
        4 to "Kamis",
        5 to "Jumat",
        6 to "Sabtu",
        7 to "Minggu"
    )

    fun parseWeekendDaysOff(raw: String?): Set<Int> {
        if (raw == null) return DEFAULT_WEEKEND_DAYS
        val clean = raw.trim()
        if (clean.isEmpty()) return DEFAULT_WEEKEND_DAYS
        if (clean.equals("NONE", ignoreCase = true)) return emptySet()
        val parsed = clean.split(",", ";", " ")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 1..7 }
            .toSet()
        return parsed
    }

    fun serializeWeekendDaysOff(days: Set<Int>): String {
        val clean = days.filter { it in 1..7 }.sorted()
        return if (clean.isEmpty()) "NONE" else clean.joinToString(",")
    }

    fun formatWeekendSummary(raw: String?): String {
        val days = parseWeekendDaysOff(raw).sorted()
        if (days.isEmpty()) return "Tidak ada libur rutin (semua hari aktif)"
        return days.joinToString(" & ") { WEEKDAY_FULL_NAMES[it] ?: it.toString() }
    }

    fun isValidDateKey(raw: String): Boolean {
        if (!Regex("^\\d{4}-\\d{2}-\\d{2}$").matches(raw.trim())) return false
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
            fmt.parse(raw.trim()) != null
        } catch (_: Exception) {
            false
        }
    }

    fun parseCalendarEntries(raw: String?): List<SchoolCalendarEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return raw.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .mapIndexedNotNull { idx, line ->
                val parts = line.split("|")
                if (parts.size < 4) return@mapIndexedNotNull null
                val start = parts[0].trim()
                val rawEnd = parts[1].trim().ifBlank { start }
                if (!isValidDateKey(start)) return@mapIndexedNotNull null
                val end = if (isValidDateKey(rawEnd) && rawEnd >= start) rawEnd else start
                val category = CalendarDayCategory.fromRaw(parts[2])
                val label = parts.drop(3).joinToString(" ").trim().take(80)
                    .ifBlank { category.label }
                SchoolCalendarEntry(
                    id = "${idx}_${start}_${category.name}_${label.hashCode()}",
                    startDate = start,
                    endDate = end,
                    category = category,
                    label = label
                )
            }
            .sortedWith(compareBy({ it.startDate }, { it.endDate }, { it.label.lowercase() }))
    }

    fun serializeCalendarEntries(entries: List<SchoolCalendarEntry>, maxLen: Int = 4000): String {
        val normalized = entries
            .filter { isValidDateKey(it.startDate) }
            .map { e ->
                val end = if (isValidDateKey(e.endDate) && e.endDate >= e.startDate) e.endDate else e.startDate
                val safeLabel = e.label.replace("|", " ").replace("\n", " ").replace("\r", " ").trim().take(80)
                    .ifBlank { e.category.label }
                "${e.startDate}|$end|${e.category.name}|$safeLabel"
            }
            .sorted()
        val sb = StringBuilder()
        for (line in normalized) {
            val candidateLen = if (sb.isEmpty()) line.length else sb.length + 1 + line.length
            if (candidateLen > maxLen) break
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(line)
        }
        return sb.toString()
    }

    fun isoDayOfWeek(dateKey: String): Int {
        return try {
            val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val date = fmt.parse(dateKey) ?: return 1
            val cal = Calendar.getInstance().apply { time = date }
            when (cal.get(Calendar.DAY_OF_WEEK)) {
                Calendar.MONDAY -> 1
                Calendar.TUESDAY -> 2
                Calendar.WEDNESDAY -> 3
                Calendar.THURSDAY -> 4
                Calendar.FRIDAY -> 5
                Calendar.SATURDAY -> 6
                Calendar.SUNDAY -> 7
                else -> 1
            }
        } catch (_: Exception) {
            1
        }
    }

    fun weekdayName(dateKey: String): String =
        WEEKDAY_FULL_NAMES[isoDayOfWeek(dateKey)] ?: ""

    fun evaluateDayStatus(dateKey: String, settings: SchoolSettings): DayScheduleStatus {
        val entries = parseCalendarEntries(settings.holidaysText)
        val effectiveOverride = entries.firstOrNull {
            !it.category.isHoliday && dateKey >= it.startDate && dateKey <= it.endDate
        }
        if (effectiveOverride != null) {
            return DayScheduleStatus(
                dateKey = dateKey,
                isHoliday = false,
                isWeekendDefault = false,
                isEffectiveOverride = true,
                title = "Hari Efektif Khusus",
                subtitle = effectiveOverride.label,
                category = CalendarDayCategory.HARI_EFEKTIF
            )
        }

        val holidayMatch = entries.firstOrNull {
            it.category.isHoliday && dateKey >= it.startDate && dateKey <= it.endDate
        }
        if (holidayMatch != null) {
            return DayScheduleStatus(
                dateKey = dateKey,
                isHoliday = true,
                isWeekendDefault = false,
                isEffectiveOverride = false,
                title = "Hari Libur • ${holidayMatch.category.shortLabel}",
                subtitle = holidayMatch.label,
                category = holidayMatch.category
            )
        }

        val weekendSet = parseWeekendDaysOff(settings.weekendDaysOff)
        val dow = isoDayOfWeek(dateKey)
        if (weekendSet.contains(dow)) {
            val dayName = WEEKDAY_FULL_NAMES[dow] ?: "Akhir Pekan"
            return DayScheduleStatus(
                dateKey = dateKey,
                isHoliday = true,
                isWeekendDefault = true,
                isEffectiveOverride = false,
                title = "Hari Libur • $dayName",
                subtitle = "Libur rutin mingguan ($dayName)",
                category = null
            )
        }

        return DayScheduleStatus(
            dateKey = dateKey,
            isHoliday = false,
            isWeekendDefault = false,
            isEffectiveOverride = false,
            title = "Hari Efektif",
            subtitle = "Kegiatan belajar mengajar normal",
            category = null
        )
    }

    fun countEffectiveAndHolidayDays(
        startDateKey: String,
        endDateKey: String,
        settings: SchoolSettings
    ): Pair<Int, Int> {
        if (!isValidDateKey(startDateKey) || !isValidDateKey(endDateKey) || endDateKey < startDateKey) {
            return 0 to 0
        }
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val startCal = Calendar.getInstance().apply { time = fmt.parse(startDateKey) ?: return 0 to 0 }
        val endCal = Calendar.getInstance().apply { time = fmt.parse(endDateKey) ?: return 0 to 0 }
        var effective = 0
        var holidays = 0
        var safety = 0
        while (!startCal.after(endCal) && safety < 400) {
            val key = fmt.format(startCal.time)
            if (evaluateDayStatus(key, settings).isHoliday) holidays++ else effective++
            startCal.add(Calendar.DAY_OF_YEAR, 1)
            safety++
        }
        return effective to holidays
    }

    fun countForReportRange(
        range: ReportRange,
        customStart: String,
        customEnd: String,
        settings: SchoolSettings
    ): Pair<Int, Int>? {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val today = QrAndGeoUtils.todayDateKey()
        return when (range) {
            ReportRange.TODAY -> countEffectiveAndHolidayDays(today, today, settings)
            ReportRange.WEEK -> {
                val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -6) }
                countEffectiveAndHolidayDays(fmt.format(cal.time), today, settings)
            }
            ReportRange.MONTH -> {
                val cal = Calendar.getInstance().apply { set(Calendar.DAY_OF_MONTH, 1) }
                countEffectiveAndHolidayDays(fmt.format(cal.time), today, settings)
            }
            ReportRange.CUSTOM -> countEffectiveAndHolidayDays(customStart, customEnd, settings)
            ReportRange.ALL -> null
        }
    }

    fun formatEntryDateRange(entry: SchoolCalendarEntry): String {
        val start = CsvAndReportUtils.formatShortDateId(entry.startDate)
        return if (entry.isRange) {
            "$start – ${CsvAndReportUtils.formatShortDateId(entry.endDate)}"
        } else {
            start
        }
    }
}
