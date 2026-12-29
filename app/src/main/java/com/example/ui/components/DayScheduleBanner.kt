package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BeachAccess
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
    if (!status.isHoliday && !status.isEffectiveOverride && !showOnNormalEffectiveDay) {
        return
    }

    val cs = MaterialTheme.colorScheme
    val containerColor = when {
        status.isHoliday -> cs.secondaryContainer
        status.isEffectiveOverride -> cs.tertiaryContainer
        else -> cs.surfaceContainerLow
    }
    val contentColor = when {
        status.isHoliday -> cs.onSecondaryContainer
        status.isEffectiveOverride -> cs.onTertiaryContainer
        else -> cs.onSurface
    }
    val icon = if (status.isHoliday) Icons.Rounded.BeachAccess else Icons.Rounded.EventAvailable

    Surface(
        color = containerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag(if (status.isHoliday) "today_holiday_banner" else "today_effective_banner")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(24.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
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
