package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.EventAvailable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SchoolSettings
import com.example.util.QrAndGeoUtils
import com.example.util.SchoolCalendarUtils

@Composable
fun TodayScheduleBanner(
    settings: SchoolSettings,
    modifier: Modifier = Modifier,
    showOnNormalEffectiveDay: Boolean = false,
    noteSuffix: String? = null
) {
    val todayKey = remember(settings.weekendDaysOff, settings.holidaysText) {
        QrAndGeoUtils.todayDateKey()
    }
    val status = remember(todayKey, settings.weekendDaysOff, settings.holidaysText) {
        SchoolCalendarUtils.evaluateDayStatus(todayKey, settings)
    }
    val holidayGreeting = remember(todayKey, settings.weekendDaysOff, settings.holidaysText) {
        SchoolCalendarUtils.getHolidayGreeting(todayKey, settings)
    }

    if (holidayGreeting == null && !status.isHoliday && !status.isEffectiveOverride && !showOnNormalEffectiveDay) {
        return
    }

    val cs = MaterialTheme.colorScheme
    val isHolidayState = holidayGreeting != null || status.isHoliday
    val containerColor = when {
        isHolidayState -> cs.secondaryContainer
        status.isEffectiveOverride -> cs.tertiaryContainer
        else -> cs.surfaceContainerLow
    }
    val contentColor = when {
        isHolidayState -> cs.onSecondaryContainer
        status.isEffectiveOverride -> cs.onTertiaryContainer
        else -> cs.onSurface
    }
    val icon = when {
        holidayGreeting?.isMajorHoliday == true -> Icons.Rounded.Celebration
        isHolidayState -> Icons.Rounded.BeachAccess
        else -> Icons.Rounded.EventAvailable
    }

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (isHolidayState) "today_holiday_banner" else "today_effective_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Surface(
                color = contentColor.copy(alpha = 0.12f),
                shape = CircleShape,
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = contentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.weight(1f)
            ) {
                if (holidayGreeting != null) {
                    Surface(
                        color = contentColor.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = holidayGreeting.badge,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = contentColor,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Text(
                        text = holidayGreeting.headline,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                    Text(
                        text = buildString {
                            append(holidayGreeting.message)
                            if (!noteSuffix.isNullOrBlank()) {
                                append(" • ")
                                append(noteSuffix)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.9f)
                    )
                    if (holidayGreeting.items.size > 1) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp)
                        ) {
                            holidayGreeting.items.forEach { item ->
                                Surface(
                                    color = cs.surface.copy(alpha = 0.65f),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                    ) {
                                        Text(
                                            text = "${item.badge} • ${item.dateRange}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = contentColor
                                        )
                                        Text(
                                            text = item.label,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = contentColor.copy(alpha = 0.92f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                } else {
                    Text(
                        text = status.title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = contentColor
                    )
                    Text(
                        text = buildString {
                            append(status.subtitle)
                            if (!noteSuffix.isNullOrBlank()) {
                                append(" • ")
                                append(noteSuffix)
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = contentColor.copy(alpha = 0.88f)
                    )
                }
            }
        }
    }
}
