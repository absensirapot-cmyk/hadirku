package com.example.util

import android.app.DatePickerDialog
import android.content.Context
import java.util.Calendar
import java.util.Locale

fun showDateKeyPicker(
    context: Context,
    initialDateKey: String,
    onPicked: (String) -> Unit
) {
    val cal = Calendar.getInstance()
    val parts = initialDateKey.trim().split("-")
    if (parts.size == 3) {
        val y = parts[0].toIntOrNull()
        val m = parts[1].toIntOrNull()
        val d = parts[2].toIntOrNull()
        if (y != null && m != null && d != null && m in 1..12 && d in 1..31) {
            cal.set(y, m - 1, d)
        }
    }
    DatePickerDialog(
        context,
        { _, year, month, dayOfMonth ->
            val key = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, dayOfMonth)
            onPicked(key)
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

fun firstDayOfMonthKey(): String {
    val cal = Calendar.getInstance()
    return String.format(Locale.US, "%04d-%02d-01", cal.get(Calendar.YEAR), cal.get(Calendar.MONTH) + 1)
}
