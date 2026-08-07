package com.example.sadaqayejariyah.data.repository

import com.example.sadaqayejariyah.core.util.todayEpochDay
import com.example.sadaqayejariyah.data.local.dao.StreakDao
import com.example.sadaqayejariyah.data.local.dao.ZikrDao
import com.example.sadaqayejariyah.data.local.dao.ZikrSessionDao
import com.example.sadaqayejariyah.data.local.entity.StreakStateEntity
import com.example.sadaqayejariyah.data.local.entity.ZikrItem
import com.example.sadaqayejariyah.data.local.entity.ZikrSession
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

const val STREAK_RECOVERY_WINDOW_DAYS = 3
const val STREAK_RECOVERY_TARGET = 100

sealed class StreakEvent {
    object None : StreakEvent()
    object Continued : StreakEvent()
    object RecoveryStarted : StreakEvent()
    object Recovered : StreakEvent()
    object Reset : StreakEvent()
}

@Singleton
class ZikrRepository @Inject constructor(
    private val zikrDao: ZikrDao,
    private val sessionDao: ZikrSessionDao,
    private val streakDao: StreakDao,
) {
    fun observeAll(): Flow<List<ZikrItem>> = zikrDao.observeAll()
    fun observeById(id: Long): Flow<ZikrItem?> = zikrDao.observeById(id)
    suspend fun getById(id: Long) = zikrDao.getById(id)

    suspend fun createCustom(item: ZikrItem): Long = zikrDao.insert(item.copy(isCustom = true))
    suspend fun update(item: ZikrItem) = zikrDao.update(item)
    suspend fun delete(item: ZikrItem) = zikrDao.delete(item)

    fun observeTotalForZikr(zikrId: Long): Flow<Int> = sessionDao.getTotalCountForZikr(zikrId)
    fun observeTodayForZikr(zikrId: Long): Flow<Int> = sessionDao.getCountForZikrOnDay(zikrId, todayEpochDay())
    fun observeTodayTotal(): Flow<Int> = sessionDao.getTotalCountOnDay(todayEpochDay())
    fun observeAllTimeTotal(): Flow<Int> = sessionDao.getTotalCountAllTime()
    fun observeSessions(zikrId: Long): Flow<List<ZikrSession>> = sessionDao.getSessionsForZikr(zikrId)
    fun observeStreak(): Flow<StreakStateEntity?> = streakDao.observe()

    /** Records `delta` counts for a zikr "now" and updates the global streak/recovery state. */
    suspend fun addCount(zikrId: Long, delta: Int): StreakEvent {
        if (delta == 0) return StreakEvent.None
        val today = todayEpochDay()
        sessionDao.insertSession(ZikrSession(zikrItemId = zikrId, count = delta, epochDay = today))
        return updateStreakOnActivity(today, delta)
    }

    suspend fun resetToday(zikrId: Long) {
        sessionDao.clearDay(zikrId, todayEpochDay())
    }

    suspend fun manualSetToday(zikrId: Long, newTotal: Int) {
        val today = todayEpochDay()
        val current = sessionDao.getCountForZikrOnDaySync(zikrId, today)
        val delta = newTotal - current
        if (delta == 0) return
        sessionDao.insertSession(ZikrSession(zikrItemId = zikrId, count = delta, epochDay = today))
        if (delta > 0) updateStreakOnActivity(today, delta)
    }

    private suspend fun updateStreakOnActivity(today: Long, delta: Int): StreakEvent {
        val state = streakDao.get() ?: StreakStateEntity()
        return when {
            state.lastActiveEpochDay == today -> {
                // Already active today; if a recovery was in progress, keep counting progress just in case.
                if (state.recoveryDeadlineEpochDay != null) {
                    streakDao.upsert(state.copy(recoveryProgressCount = state.recoveryProgressCount + delta))
                }
                StreakEvent.None
            }
            state.lastActiveEpochDay == today - 1 -> {
                val newStreak = state.currentStreak + 1
                streakDao.upsert(
                    state.copy(
                        currentStreak = newStreak,
                        longestStreak = maxOf(state.longestStreak, newStreak),
                        lastActiveEpochDay = today,
                        recoveryDeadlineEpochDay = null,
                        recoveryProgressCount = 0,
                    )
                )
                StreakEvent.Continued
            }
            state.recoveryDeadlineEpochDay != null && today <= state.recoveryDeadlineEpochDay -> {
                val progress = state.recoveryProgressCount + delta
                if (progress >= state.recoveryTargetCount) {
                    val newStreak = state.currentStreak + 1
                    streakDao.upsert(
                        state.copy(
                            currentStreak = newStreak,
                            longestStreak = maxOf(state.longestStreak, newStreak),
                            lastActiveEpochDay = today,
                            recoveryDeadlineEpochDay = null,
                            recoveryProgressCount = 0,
                        )
                    )
                    StreakEvent.Recovered
                } else {
                    streakDao.upsert(state.copy(recoveryProgressCount = progress))
                    StreakEvent.None
                }
            }
            state.currentStreak > 0 && state.lastActiveEpochDay < today - 1 && today <= state.lastActiveEpochDay + STREAK_RECOVERY_WINDOW_DAYS -> {
                // Missed at least one day, but still inside the recovery window: don't reset yet.
                streakDao.upsert(
                    state.copy(
                        recoveryDeadlineEpochDay = state.lastActiveEpochDay + STREAK_RECOVERY_WINDOW_DAYS,
                        recoveryTargetCount = STREAK_RECOVERY_TARGET,
                        recoveryProgressCount = delta,
                    )
                )
                StreakEvent.RecoveryStarted
            }
            else -> {
                streakDao.upsert(
                    StreakStateEntity(
                        currentStreak = 1,
                        longestStreak = maxOf(state.longestStreak, 1),
                        lastActiveEpochDay = today,
                        recoveryDeadlineEpochDay = null,
                        recoveryProgressCount = 0,
                    )
                )
                StreakEvent.Reset
            }
        }
    }

    suspend fun dailyTotalsForZikr(zikrId: Long, days: Int): List<com.example.sadaqayejariyah.data.local.dao.DayCount> {
        val today = todayEpochDay()
        return sessionDao.getDailyTotalsForZikr(zikrId, today - days + 1, today)
    }

    suspend fun dailyTotalsAll(days: Int): List<com.example.sadaqayejariyah.data.local.dao.DayCount> {
        val today = todayEpochDay()
        return sessionDao.getDailyTotalsAll(today - days + 1, today)
    }
}
