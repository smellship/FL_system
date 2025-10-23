package com.example.fl_system.util

import android.app.AlarmManager
import android.app.NotificationManager
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.room.TypeConverter
import com.example.fl_system.MainActivity
import com.example.fl_system.R
import com.example.fl_system.data.AppDatabase
import com.example.fl_system.data.DayEntry
import com.example.fl_system.data.PeriodUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Locale

class DateConverter {
    @TypeConverter fun fromTimestamp(value: Long?): LocalDate? = value?.let { LocalDate.ofEpochDay(it) }
    @TypeConverter fun dateToTimestamp(date: LocalDate?): Long? = date?.toEpochDay()
}

class NotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.d("NotificationReceiver", "Alarm received! Title: ${intent.getStringExtra("NOTIFICATION_TITLE")}")
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = intent.getIntExtra("NOTIFICATION_ID", 0)
        val title = intent.getStringExtra("NOTIFICATION_TITLE") ?: "应用提醒"
        val text = intent.getStringExtra("NOTIFICATION_TEXT") ?: "您有一个新的提醒"
        val notification = NotificationCompat.Builder(context, "memo_channel")
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        notificationManager.notify(notificationId, notification)
    }
}

object ReminderManager {
    fun setMemoReminder(context: Context, memoId: Long, timeInMillis: Long, text: String) { setReminder(context, memoId.toInt(), timeInMillis, "备忘录提醒", text) }
    fun setAnniversaryReminder(context: Context, anniversaryId: Long, date: LocalDate, title: String) {
        val reminderTime = date.minusDays(1).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        setReminder(context, -anniversaryId.toInt(), reminderTime, "纪念日提醒", "明天是 '$title' 纪念日！")
    }
    fun setPeriodReminder(context: Context, predictedDate: LocalDate) {
        val reminderTime = predictedDate.minusDays(1).atTime(9, 0).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
        setReminder(context, "predicted_period".hashCode(), reminderTime, "经期预测", "根据您的记录，明天可能是经期开始日哦。")
    }
    fun cancelReminder(context: Context, id: Int) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, NotificationReceiver::class.java)
        val pendingIntent = createPendingIntent(context, id, intent)
        alarmManager.cancel(pendingIntent)
    }
    private fun setReminder(context: Context, id: Int, timeInMillis: Long, title: String, text: String) {
        if (timeInMillis < System.currentTimeMillis()) return
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val canScheduleExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarmManager.canScheduleExactAlarms()
        } else {
            true
        }
        val intent = Intent(context, NotificationReceiver::class.java).apply {
            putExtra("NOTIFICATION_ID", id)
            putExtra("NOTIFICATION_TITLE", title)
            putExtra("NOTIFICATION_TEXT", text)
        }
        val pendingIntent = createPendingIntent(context, id, intent)

        if (canScheduleExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
        } else {
            alarmManager.set(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (alarmManager.canScheduleExactAlarms()) {
                alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
            }
        } else {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timeInMillis, pendingIntent)
        }
    }
    private fun createPendingIntent(context: Context, id: Int, intent: Intent): PendingIntent {
        return PendingIntent.getBroadcast(context, id, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }
}



private const val ACTION_PREVIOUS_MONTH = "com.example.fl_system.ACTION_PREVIOUS_MONTH"
private const val ACTION_NEXT_MONTH = "com.example.fl_system.ACTION_NEXT_MONTH"
private const val PREFS_NAME = "com.example.fl_system.WidgetPrefs"
private const val PREF_PREFIX_KEY = "widget_month_"

private fun saveMonthForWidget(context: Context, appWidgetId: Int, month: YearMonth) {
    val prefs = context.getSharedPreferences(PREFS_NAME, 0).edit()
    prefs.putString(PREF_PREFIX_KEY + appWidgetId, month.toString())
    prefs.apply()
}

private fun loadMonthForWidget(context: Context, appWidgetId: Int): YearMonth {
    val prefs = context.getSharedPreferences(PREFS_NAME, 0)
    val monthString = prefs.getString(PREF_PREFIX_KEY + appWidgetId, null)
    return monthString?.let { YearMonth.parse(it) } ?: YearMonth.now()
}

class CalendarWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateAppWidget(context, appWidgetManager, appWidgetId, loadMonthForWidget(context, appWidgetId))
        }
    }
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val appWidgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) return

        val currentMonth = loadMonthForWidget(context, appWidgetId)
        val newMonth = when (intent.action) {
            ACTION_PREVIOUS_MONTH -> currentMonth.minusMonths(1)
            ACTION_NEXT_MONTH -> currentMonth.plusMonths(1)
            else -> null
        }
        if (newMonth != null) {
            saveMonthForWidget(context, appWidgetId, newMonth)
            val appWidgetManager = AppWidgetManager.getInstance(context)
            updateAppWidget(context, appWidgetManager, appWidgetId, newMonth)
        }
    }
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        val prefs = context.getSharedPreferences(PREFS_NAME, 0).edit()
        for (appWidgetId in appWidgetIds) {
            prefs.remove(PREF_PREFIX_KEY + appWidgetId)
        }
        prefs.apply()
    }
}

fun updateAppWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, monthToDisplay: YearMonth) {
    val views = RemoteViews(context.packageName, R.layout.calendar_widget_layout)
    views.setTextViewText(R.id.widget_month_title, "${monthToDisplay.year}年 ${monthToDisplay.month.getDisplayName(TextStyle.FULL, Locale.CHINA)}")

    val prevIntent = Intent(context, CalendarWidgetProvider::class.java).apply {
        action = ACTION_PREVIOUS_MONTH
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }
    val prevPendingIntent = PendingIntent.getBroadcast(context, appWidgetId * 10 + 1, prevIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    views.setOnClickPendingIntent(R.id.widget_prev_month, prevPendingIntent)
    val nextIntent = Intent(context, CalendarWidgetProvider::class.java).apply {
        action = ACTION_NEXT_MONTH
        putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
    }
    val nextPendingIntent = PendingIntent.getBroadcast(context, appWidgetId * 10 + 2, nextIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    views.setOnClickPendingIntent(R.id.widget_next_month, nextPendingIntent)

    CoroutineScope(Dispatchers.IO).launch {
        val db = AppDatabase.getDatabase(context.applicationContext)
        val startDate = monthToDisplay.atDay(1)
        val endDate = monthToDisplay.atEndOfMonth()
        val dayEntries = db.dayEntryDao().getEntriesInRange(startDate, endDate).first()
        val memos = db.memoDao().getMemosInRange(startDate, endDate).first()
        val allAnniversaries = db.anniversaryDao().getAllAnniversaries().first()
        val allMenstruationEntries = db.dayEntryDao().getAllMenstruationEntries().first()
        val predictedDate = calculateNextPeriodDateForWidget(allMenstruationEntries)

        val firstDayOfWeek = startDate.dayOfWeek.value - 1
        val daysInMonth = monthToDisplay.lengthOfMonth()

        for (i in 0 until 42) {
            val dayViewId = context.resources.getIdentifier("day_${i + 1}", "id", context.packageName)
            if (dayViewId == 0) continue

            if (i < firstDayOfWeek || i >= firstDayOfWeek + daysInMonth) {
                views.setTextViewText(dayViewId, "")
                views.setInt(dayViewId, "setBackgroundResource", android.R.color.transparent)
            } else {
                val dayOfMonth = i - firstDayOfWeek + 1
                val date = monthToDisplay.atDay(dayOfMonth)
                views.setTextViewText(dayViewId, dayOfMonth.toString())

                val isMenstruation = dayEntries.any { it.date == date && it.isMenstruation }
                val hasMemos = memos.any { it.date == date }
                val anniversary = allAnniversaries.find { ann ->
                    var nextDate = ann.startDate
                    while (nextDate.isBefore(date) || nextDate.isEqual(date)) {
                        if (nextDate.isEqual(date)) return@find true
                        if (ann.periodValue <= 0) break
                        nextDate = when (ann.periodUnit) {
                            PeriodUnit.WEEK -> nextDate.plusWeeks(ann.periodValue.toLong())
                            PeriodUnit.MONTH -> nextDate.plusMonths(ann.periodValue.toLong())
                            PeriodUnit.YEAR -> nextDate.plusYears(ann.periodValue.toLong())
                        }
                    }
                    false
                }
                val isPredicted = predictedDate != null && date.isEqual(predictedDate)
                val backgroundResId = when {
                    isMenstruation -> R.drawable.widget_day_period
                    anniversary != null -> R.drawable.widget_day_anniversary
                    isPredicted -> R.drawable.widget_day_predicted
                    hasMemos -> R.drawable.widget_day_memo
                    date.isEqual(LocalDate.now()) -> R.drawable.widget_day_today
                    else -> android.R.color.transparent
                }
                views.setInt(dayViewId, "setBackgroundResource", backgroundResId)
            }
        }

        val openAppIntent = Intent(context, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(context, appWidgetId, openAppIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        views.setOnClickPendingIntent(R.id.widget_container, pendingIntent)

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }
}

private fun calculateNextPeriodDateForWidget(menstruationDays: List<DayEntry>): LocalDate? {
    if (menstruationDays.isEmpty()) return null
    val cycleStartDates = mutableListOf<LocalDate>()
    var lastDate: LocalDate? = null
    for (entry in menstruationDays) {
        if (lastDate == null || ChronoUnit.DAYS.between(lastDate, entry.date) > 1) {
            cycleStartDates.add(entry.date)
        }
        lastDate = entry.date
    }
    if (cycleStartDates.isEmpty()) return null
    val lastCycleStartDate = cycleStartDates.last()
    if (cycleStartDates.size > 1) {
        var totalCycleDays = 0L
        for (i in 0 until cycleStartDates.size - 1) {
            totalCycleDays += ChronoUnit.DAYS.between(cycleStartDates[i], cycleStartDates[i + 1])
        }
        val divisor = cycleStartDates.size - 1
        if (divisor > 0) {
            return lastCycleStartDate.plusDays(totalCycleDays / divisor)
        }
    }
    return lastCycleStartDate.plusDays(28)
}