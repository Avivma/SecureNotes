package com.example.securenotes.features.reminder.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.CalendarContract
import android.provider.Settings
import android.text.format.DateFormat
import com.example.securenotes.shared.ui.messagehandler.ToastHandler
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import java.util.concurrent.TimeUnit

/** For example "Thu, 26 Nov 2026, 14:30". */
fun Long.asReminderText(): String =
    REMINDER_FORMAT.format(Instant.ofEpochMilli(this).atZone(ZoneId.systemDefault()))

fun Long.isPassed(): Boolean = this <= System.currentTimeMillis()

private val REMINDER_FORMAT = DateTimeFormatter.ofPattern("EEE, d MMM yyyy, HH:mm", Locale.ENGLISH)

/** The phone's own date picker, then its time picker. Starts at [startAt] if it is in the future, else an hour from now. */
fun pickDateAndTime(context: Context, startAt: Long?, onPicked: (Long) -> Unit) {
    val zone = ZoneId.systemDefault()
    val now = ZonedDateTime.now(zone)
    val start = startAt?.takeIf { it > now.toInstant().toEpochMilli() }
        ?.let { Instant.ofEpochMilli(it).atZone(zone) }
        ?: now.plusHours(1).truncatedTo(ChronoUnit.HOURS)

    val datePicker = DatePickerDialog(
        context,
        { _, year, month, day ->
            TimePickerDialog(
                context,
                { _, hour, minute ->
                    val picked = ZonedDateTime.of(year, month + 1, day, hour, minute, 0, 0, zone)
                    if (picked.isAfter(ZonedDateTime.now(zone))) {
                        onPicked(picked.toInstant().toEpochMilli())
                    } else {
                        ToastHandler.toast(context, "Pick a time in the future")
                    }
                },
                start.hour,
                start.minute,
                DateFormat.is24HourFormat(context),
            ).show()
        },
        start.year,
        start.monthValue - 1,
        start.dayOfMonth,
    )
    datePicker.datePicker.minDate = now.truncatedTo(ChronoUnit.DAYS).toInstant().toEpochMilli()
    datePicker.show()
}

/**
 * Opens the calendar app on a new event with the reminder's text and time. The
 * user saves it there, so the app needs no calendar permission.
 */
fun addToCalendar(context: Context, text: String, at: Long) {
    val intent = Intent(Intent.ACTION_INSERT)
        .setData(CalendarContract.Events.CONTENT_URI)
        .putExtra(CalendarContract.Events.TITLE, text.ifBlank { "Reminder" })
        .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, at)
        .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, at + TimeUnit.MINUTES.toMillis(EVENT_MINUTES))
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        ToastHandler.toast(context, "No calendar app found")
    }
}

/** The phone's setting that lets the app's reminders come at their exact time. */
fun openExactTimeSettings(context: Context) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return
    val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
        .setData(Uri.parse("package:" + context.packageName))
    try {
        context.startActivity(intent)
    } catch (e: ActivityNotFoundException) {
        ToastHandler.toast(context, "Could not open the phone's settings")
    }
}

private const val EVENT_MINUTES = 30L
