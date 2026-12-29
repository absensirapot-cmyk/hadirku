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
    val category: CalendarDayCategory? = null,
    val matchingHolidays: List<SchoolCalendarEntry> = emptyList()
)

data class HolidayGreetingItem(
    val badge: String,
    val dateRange: String,
    val label: String
)

data class HolidayGreeting(
    val headline: String,
    val message: String,
    val badge: String,
    val isMajorHoliday: Boolean = false,
    val items: List<HolidayGreetingItem> = emptyList()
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

    private val FIXED_NATIONAL_HOLIDAYS = mapOf(
        "01-01" to "Tahun Baru Masehi",
        "05-01" to "Hari Buruh Internasional",
        "06-01" to "Hari Lahir Pancasila",
        "08-17" to "Hari Kemerdekaan Republik Indonesia",
        "12-25" to "Hari Raya Natal"
    )

    fun getHolidayGreeting(dateKey: String, settings: SchoolSettings): HolidayGreeting? {
        val status = evaluateDayStatus(dateKey, settings)
        // Admin override "Hari Efektif Khusus" always cancels holiday greeting.
        if (status.isEffectiveOverride) return null

        val monthDay = if (dateKey.length >= 10) dateKey.substring(5, 10) else ""
        val nationalName = FIXED_NATIONAL_HOLIDAYS[monthDay]
        val adminHolidays = status.matchingHolidays

        // 1. One or more Admin-configured holidays (optionally alongside a national holiday)
        if (adminHolidays.isNotEmpty()) {
            val greetingItems = buildList {
                if (nationalName != null) {
                    add(
                        HolidayGreetingItem(
                            badge = "Hari Besar Nasional",
                            dateRange = CsvAndReportUtils.formatShortDateId(dateKey),
                            label = "Memperingati $nationalName"
                        )
                    )
                }
                adminHolidays.forEach { entry ->
                    add(
                        HolidayGreetingItem(
                            badge = entry.category.label,
                            dateRange = formatEntryDateRange(entry),
                            label = entry.label
                        )
                    )
                }
            }

            if (greetingItems.size == 1) {
                val entry = adminHolidays.first()
                val label = entry.label.trim().ifBlank { entry.category.label }
                return when (entry.category) {
                    CalendarDayCategory.LIBUR_BESAR -> {
                        val lower = label.lowercase(Locale.ROOT)
                        val headline = when {
                            label.length > 60 -> "Selamat Hari Besar & Berlibur!"
                            lower.startsWith("selamat ") -> if (label.endsWith("!")) label else "$label!"
                            lower.startsWith("libur ") -> "Selamat $label!"
                            else -> "Selamat Memperingati $label!"
                        }
                        HolidayGreeting(
                            headline = headline,
                            message = "Selamat berlibur! $label",
                            badge = "Hari Besar",
                            isMajorHoliday = true,
                            items = greetingItems
                        )
                    }
                    CalendarDayCategory.LIBUR_SEMESTER -> HolidayGreeting(
                        headline = "Selamat Berlibur Semester!",
                        message = "Selamat menikmati $label. Gunakan waktu liburan untuk beristirahat dan kembali dengan semangat baru.",
                        badge = "Libur Semester",
                        isMajorHoliday = true,
                        items = greetingItems
                    )
                    else -> HolidayGreeting(
                        headline = "Selamat Berlibur!",
                        message = "Hari ini adalah $label yang diatur oleh Admin sekolah. Selamat beristirahat dan menikmati waktu luang.",
                        badge = "Libur Sekolah",
                        isMajorHoliday = false,
                        items = greetingItems
                    )
                }
            }

            val allSemester = adminHolidays.all { it.category == CalendarDayCategory.LIBUR_SEMESTER } && nationalName == null
            val hasMajor = nationalName != null || adminHolidays.any {
                it.category == CalendarDayCategory.LIBUR_BESAR || it.category == CalendarDayCategory.LIBUR_SEMESTER
            }
            val headline = when {
                nationalName != null -> "Selamat $nationalName & Berlibur!"
                allSemester -> "Selamat Berlibur Semester!"
                else -> "Selamat Berlibur!"
            }
            return HolidayGreeting(
                headline = headline,
                message = "Terdapat ${greetingItems.size} pengumuman libur yang berlaku hari ini:",
                badge = "${greetingItems.size} Pengumuman Libur",
                isMajorHoliday = hasMajor,
                items = greetingItems
            )
        }

        // 2. Fixed-date Indonesian national holiday (even if Admin hasn't added it manually)
        if (nationalName != null) {
            return HolidayGreeting(
                headline = "Selamat $nationalName!",
                message = "Selamat berlibur memperingati $nationalName. Semoga hari istimewa ini penuh kebahagiaan untuk Anda dan keluarga.",
                badge = "Hari Besar Nasional",
                isMajorHoliday = true
            )
        }

        // 3. Routine weekend day off (default Sabtu & Minggu or configured days)
        if (status.isHoliday && status.isWeekendDefault) {
            val dayName = weekdayName(dateKey).ifBlank { "Akhir Pekan" }
            return HolidayGreeting(
                headline = "Selamat Berakhir Pekan & Berlibur!",
                message = "Hari ini adalah hari libur rutin ($dayName). Selamat beristirahat dan menikmati waktu bersama keluarga.",
                badge = "Libur $dayName",
                isMajorHoliday = false
            )
        }

        return null
    }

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
                val label = parts.drop(3).joinToString(" ").trim().take(500)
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

    fun serializeCalendarEntries(entries: List<SchoolCalendarEntry>, maxLen: Int = 16000): String {
        val normalized = entries
            .filter { isValidDateKey(it.startDate) }
            .map { e ->
                val end = if (isValidDateKey(e.endDate) && e.endDate >= e.startDate) e.endDate else e.startDate
                val safeLabel = e.label.replace("|", " ").replace("\n", " ").replace("\r", " ").trim().take(500)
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

        val holidayMatches = entries.filter {
            it.category.isHoliday && dateKey >= it.startDate && dateKey <= it.endDate
        }
        if (holidayMatches.isNotEmpty()) {
            val first = holidayMatches.first()
            return DayScheduleStatus(
                dateKey = dateKey,
                isHoliday = true,
                isWeekendDefault = false,
                isEffectiveOverride = false,
                title = if (holidayMatches.size > 1) {
                    "Hari Libur (${holidayMatches.size} pengumuman)"
                } else {
                    "Hari Libur • ${first.category.shortLabel}"
                },
                subtitle = holidayMatches.joinToString(" • ") { it.label },
                category = first.category,
                matchingHolidays = holidayMatches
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
