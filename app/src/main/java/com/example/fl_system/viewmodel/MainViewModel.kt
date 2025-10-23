package com.example.fl_system.viewmodel

import android.app.Application
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.fl_system.data.*
import com.example.fl_system.util.CalendarWidgetProvider
import com.example.fl_system.util.ReminderManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

class MainViewModel(
    application: Application,
    private val dayEntryDao: DayEntryDao,
    private val memoDao: MemoDao,
    private val anniversaryDao: AnniversaryDao
) : AndroidViewModel(application) {

    private fun triggerWidgetUpdate() {
        val context = getApplication<Application>().applicationContext
        val intent = Intent(context, CalendarWidgetProvider::class.java).apply {
            action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
            val ids = AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, CalendarWidgetProvider::class.java))
            putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        context.sendBroadcast(intent)
    }

    val predictedPeriodDate: StateFlow<LocalDate?> = dayEntryDao.getAllMenstruationEntries()
        .map { entries ->
            try { calculateNextPeriodDate(entries) }
            catch (e: Exception) {
                Log.e("MainViewModel", "Error calculating period date", e)
                null
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        predictedPeriodDate.onEach { predictedDate ->
            val context = getApplication<Application>().applicationContext
            val reminderId = "predicted_period".hashCode()
            ReminderManager.cancelReminder(context, reminderId)
            predictedDate?.let { date -> ReminderManager.setPeriodReminder(context, date) }
        }.launchIn(viewModelScope)
    }

    fun getEntryForDate(date: LocalDate): StateFlow<DayEntry?> = dayEntryDao.getEntryByDate(date)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun getEntriesForMonth(yearMonth: YearMonth): StateFlow<List<DayEntry>> {
        val startDate = yearMonth.atDay(1)
        val endDate = yearMonth.atEndOfMonth()
        return dayEntryDao.getEntriesInRange(startDate, endDate).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }

    private fun calculateNextPeriodDate(menstruationDays: List<DayEntry>): LocalDate? {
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

    fun saveDayEntry(date: LocalDate, content: String, isMenstruation: Boolean) {
        viewModelScope.launch {
            val existingEntry = dayEntryDao.getEntryByDate(date).firstOrNull()
            val newEntry = existingEntry?.copy(content = content, isMenstruation = isMenstruation)
                ?: DayEntry(date = date, content = content, isMenstruation = isMenstruation)
            dayEntryDao.upsertEntry(newEntry)
            triggerWidgetUpdate()
        }
    }
    fun getMemosForDate(date: LocalDate): Flow<List<Memo>> = memoDao.getMemosForDate(date)

    fun getMemosForMonth(yearMonth: YearMonth): Flow<List<Memo>> {
        val start = yearMonth.atDay(1)
        val end = yearMonth.atEndOfMonth()
        return memoDao.getMemosInRange(start, end)
    }

    fun addMemo(memo: Memo) = viewModelScope.launch {
        val newId = memoDao.insert(memo)
        ReminderManager.setMemoReminder(getApplication(), newId, memo.reminderTime, memo.text)
        triggerWidgetUpdate()
    }
    fun deleteMemo(memo: Memo) = viewModelScope.launch {
        memoDao.delete(memo)
        ReminderManager.cancelReminder(getApplication(), memo.id.toInt())
        triggerWidgetUpdate()
    }
    val allAnniversaries: StateFlow<List<Anniversary>> = anniversaryDao.getAllAnniversaries()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun addAnniversary(anniversary: Anniversary) = viewModelScope.launch {
        val newId = anniversaryDao.insert(anniversary)
        ReminderManager.setAnniversaryReminder(getApplication(), newId, anniversary.startDate, anniversary.title)
        triggerWidgetUpdate()
    }

    fun deleteAnniversary(anniversary: Anniversary) = viewModelScope.launch {
        anniversaryDao.delete(anniversary)
        ReminderManager.cancelReminder(getApplication(), -anniversary.id.toInt())
        triggerWidgetUpdate()
    }

    fun getAnniversaryOccurrences(anniversary: Anniversary, rangeStartDate: LocalDate, rangeEndDate: LocalDate): List<LocalDate> {
        val occurrences = mutableListOf<LocalDate>()
        var nextDate = anniversary.startDate
        while (nextDate.isBefore(rangeEndDate) || nextDate.isEqual(rangeEndDate)) {
            if (!nextDate.isBefore(rangeStartDate)) { occurrences.add(nextDate) }
            if (anniversary.periodValue <= 0) break
            nextDate = when (anniversary.periodUnit) {
                PeriodUnit.WEEK -> nextDate.plusWeeks(anniversary.periodValue.toLong())
                PeriodUnit.MONTH -> nextDate.plusMonths(anniversary.periodValue.toLong())
                PeriodUnit.YEAR -> nextDate.plusYears(anniversary.periodValue.toLong())
            }
        }
        return occurrences
    }
}