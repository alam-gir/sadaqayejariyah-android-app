package com.sadaqayejariyah.app.data.repository

import com.sadaqayejariyah.app.core.util.todayEpochDay
import com.sadaqayejariyah.app.data.local.dao.StreakDao
import com.sadaqayejariyah.app.data.local.dao.ZikrDao
import com.sadaqayejariyah.app.data.local.dao.ZikrSessionDao
import com.sadaqayejariyah.app.data.local.entity.StreakStateEntity
import com.sadaqayejariyah.app.data.local.entity.ZikrItem
import com.sadaqayejariyah.app.data.local.entity.ZikrSession
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

const val STREAK_RECOVERY_WINDOW_DAYS = 3
const val STREAK_RECOVERY_TARGET = 100

/** Reserved userId for zikr/streak activity recorded while signed out (guest use of the device). */
const val GUEST_USER_ID = 0L

sealed class StreakEvent {
    object None : StreakEvent()
    object Continued : StreakEvent()
    object RecoveryStarted : StreakEvent()
    object Recovered : StreakEvent()
    object Reset : StreakEvent()
}

/**
 * Zikr counters and streak state are scoped per [userId] (see ZikrSession/StreakStateEntity) so
 * that logging in as a different person on a shared device never shows the previous person's
 * tasbih counts or streak — this matches how competition data is already scoped per user.
 * Callers should pass the current local user id, or [GUEST_USER_ID] when signed out.
 */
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

    fun observeTotalForZikr(userId: Long, zikrId: Long): Flow<Int> = sessionDao.getTotalCountForZikr(userId, zikrId)
    fun observeTodayForZikr(userId: Long, zikrId: Long): Flow<Int> = sessionDao.getCountForZikrOnDay(userId, zikrId, todayEpochDay())
    fun observeTodayTotal(userId: Long): Flow<Int> = sessionDao.getTotalCountOnDay(userId, todayEpochDay())
    fun observeAllTimeTotal(userId: Long): Flow<Int> = sessionDao.getTotalCountAllTime(userId)

    /** Global aggregate across every user — for admin analytics only, never shown as "my" total. */
    fun observeAllTimeTotalAcrossAllUsers(): Flow<Int> = sessionDao.getTotalCountAllTimeAllUsers()

    fun observeSessions(userId: Long, zikrId: Long): Flow<List<ZikrSession>> = sessionDao.getSessionsForZikr(userId, zikrId)
    fun observeStreak(userId: Long): Flow<StreakStateEntity?> = streakDao.observe(userId)

    /** Records `delta` counts for a zikr "now" and updates [userId]'s streak/recovery state. */
    suspend fun addCount(userId: Long, zikrId: Long, delta: Int): StreakEvent {
        if (delta == 0) return StreakEvent.None
        val today = todayEpochDay()
        sessionDao.insertSession(ZikrSession(userId = userId, zikrItemId = zikrId, count = delta, epochDay = today))
        return updateStreakOnActivity(userId, today, delta)
    }

    suspend fun resetToday(userId: Long, zikrId: Long) {
        sessionDao.clearDay(userId, zikrId, todayEpochDay())
    }

    suspend fun manualSetToday(userId: Long, zikrId: Long, newTotal: Int) {
        val today = todayEpochDay()
        val current = sessionDao.getCountForZikrOnDaySync(userId, zikrId, today)
        val delta = newTotal - current
        if (delta == 0) return
        sessionDao.insertSession(ZikrSession(userId = userId, zikrItemId = zikrId, count = delta, epochDay = today))
        if (delta > 0) updateStreakOnActivity(userId, today, delta)
    }

    private suspend fun updateStreakOnActivity(userId: Long, today: Long, delta: Int): StreakEvent {
        val state = streakDao.get(userId) ?: StreakStateEntity(userId = userId)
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
                        userId = userId,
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

    suspend fun dailyTotalsForZikr(userId: Long, zikrId: Long, days: Int): List<com.sadaqayejariyah.app.data.local.dao.DayCount> {
        val today = todayEpochDay()
        return sessionDao.getDailyTotalsForZikr(userId, zikrId, today - days + 1, today)
    }

    suspend fun dailyTotalsAll(userId: Long, days: Int): List<com.sadaqayejariyah.app.data.local.dao.DayCount> {
        val today = todayEpochDay()
        return sessionDao.getDailyTotalsAll(userId, today - days + 1, today)
    }
}
