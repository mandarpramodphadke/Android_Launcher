package com.ailauncher.data.lab

import com.ailauncher.BuildConfig
import com.ailauncher.data.local.dao.AppLogDao
import com.ailauncher.data.local.entity.AppLogEntity
import com.ailauncher.di.ApplicationScope
import com.ailauncher.domain.lab.AppLog
import com.ailauncher.domain.lab.LogCategory
import com.ailauncher.domain.lab.LogEntry
import com.ailauncher.domain.lab.LogLevel
import com.ailauncher.domain.lab.LogRepository
import com.ailauncher.domain.lab.LogRules
import com.ailauncher.domain.lab.LogText
import com.ailauncher.domain.repository.SettingsRepository
import com.ailauncher.domain.util.bestEffort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeoutOrNull
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DEVELOPER_MODE: the Log Center's store. [log] only queues the entry; a writer stores batches on a
 * background thread, keeps the newest [LogRules.MAX_ROWS] and drops what is older than 14 days.
 * Every message goes through [LogText.safe] before it is stored. Nothing is recorded in the Play
 * version (the flag is off) or while the user has turned technical logs off.
 */
@Singleton
class LogRepositoryImpl @Inject constructor(
    private val dao: AppLogDao,
    private val settings: SettingsRepository,
    @ApplicationScope private val scope: CoroutineScope,
) : LogRepository, AppLog {

    /** Null until the setting is read, so nothing is written before the user's choice is known. */
    private val enabled = MutableStateFlow<Boolean?>(null)
    private val queue = Channel<AppLogEntity>(capacity = QUEUE, onBufferOverflow = BufferOverflow.DROP_OLDEST)

    override val entries: Flow<List<LogEntry>> = dao.observeNewest(LogRules.MAX_ROWS).map { rows -> rows.mapNotNull { it.toDomain() } }

    init {
        if (BuildConfig.DEVELOPER_MODE) {
            scope.launch { settings.launcherSettings.map { it.technicalLogs }.distinctUntilChanged().collect { enabled.value = it } }
            scope.launch(Dispatchers.IO) { write() }
        }
    }

    override fun log(level: LogLevel, category: LogCategory, message: String) {
        if (!BuildConfig.DEVELOPER_MODE || enabled.value == false) return
        queue.trySend(AppLogEntity(at = System.currentTimeMillis(), level = level.name, category = category.name, message = LogText.safe(message)))
    }

    override suspend fun clear() = dao.clear()

    private suspend fun write() {
        dao.purgeOlderThan(System.currentTimeMillis() - LogRules.MAX_AGE_MILLIS)
        var sinceTrim = 0
        for (first in queue) {
            val batch = mutableListOf(first)
            while (batch.size < BATCH) batch += queue.tryReceive().getOrNull() ?: break
            if (enabled.filterNotNull().first()) {
                bestEffort { dao.insertAll(batch) }
                sinceTrim += batch.size
                if (sinceTrim >= TRIM_EVERY) {
                    bestEffort { dao.keepNewest(LogRules.MAX_ROWS) }
                    sinceTrim = 0
                }
            }
        }
    }

    /**
     * Records an uncaught exception (type, cleaned message and where it happened in the app's
     * code) before Android ends the process, then lets the previous handler run as before.
     */
    fun installCrashHandler() {
        if (!BuildConfig.DEVELOPER_MODE) return
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            bestEffort {
                if (enabled.value == true) {
                    val where = error.stackTrace.take(3).joinToString(" < ") { "${it.className.substringAfterLast('.')}.${it.methodName}:${it.lineNumber}" }
                    val entry = AppLogEntity(
                        at = System.currentTimeMillis(),
                        level = LogLevel.ERROR.name,
                        category = LogCategory.ERROR.name,
                        message = LogText.safe("Crash on thread ${thread.name}: ${LogText.describe(error)} at $where"),
                    )
                    runBlocking(Dispatchers.IO) { withTimeoutOrNull(CRASH_WRITE_MILLIS) { dao.insertAll(listOf(entry)) } }
                }
            }
            previous?.uncaughtException(thread, error)
        }
    }

    private fun AppLogEntity.toDomain(): LogEntry? {
        val level = LogLevel.entries.firstOrNull { it.name == level } ?: return null
        val category = LogCategory.entries.firstOrNull { it.name == category } ?: return null
        return LogEntry(id, at, level, category, message)
    }

    private companion object {
        const val QUEUE = 512
        const val BATCH = 100
        const val TRIM_EVERY = 200
        const val CRASH_WRITE_MILLIS = 1_000L
    }
}
