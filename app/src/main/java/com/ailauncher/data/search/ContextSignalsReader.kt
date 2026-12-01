package com.ailauncher.data.search

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import com.ailauncher.data.automation.RoutineSuggestions
import com.ailauncher.data.reminders.CalendarDataSource
import com.ailauncher.data.usage.AudioRouteDetector
import com.ailauncher.domain.search.SuggestionSignals
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.ZonedDateTime
import javax.inject.Inject
import javax.inject.Singleton

/**
 * UNIVERSAL_SEARCH: what the phone is doing now, read once when suggestions are shown (never
 * polled): connected audio, the battery (Android's last battery broadcast, no permission), the
 * next calendar event within the hour (with calendar access) and a Smart Routine's suggestion.
 */
@Singleton
class ContextSignalsReader @Inject constructor(
    @ApplicationContext private val context: Context,
    private val audio: AudioRouteDetector,
    private val calendar: CalendarDataSource,
    private val routineSuggestions: RoutineSuggestions,
) {
    suspend fun read(now: ZonedDateTime = ZonedDateTime.now()): SuggestionSignals = withContext(Dispatchers.IO) {
        val battery = runCatching { context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }.getOrNull()
        val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = battery?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val nowMillis = now.toInstant().toEpochMilli()
        val nextEvent = if (calendar.canRead()) {
            runCatching { calendar.eventsBetween(nowMillis, nowMillis + 3_600_000L) }.getOrDefault(emptyList())
                .filter { !it.allDay && it.startMillis >= nowMillis }
                .minOfOrNull { it.startMillis }
        } else {
            null
        }
        val routine = routineSuggestions.current.value?.takeIf { it.untilMillis > nowMillis }
        SuggestionSignals(
            now = now,
            audioRoute = audio.current(),
            batteryPercent = if (level >= 0 && scale > 0) level * 100 / scale else null,
            charging = (battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0,
            minutesToNextEvent = nextEvent?.let { (it - nowMillis) / 60_000 },
            routineCategory = routine?.category,
        )
    }
}
