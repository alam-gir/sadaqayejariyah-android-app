package com.sadaqayejariyah.app.notification

import com.sadaqayejariyah.app.data.local.dao.BlogDao
import com.sadaqayejariyah.app.data.local.dao.CompetitionDao
import com.sadaqayejariyah.app.data.repository.BlogRepository
import com.sadaqayejariyah.app.data.repository.CompetitionRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Resolves a server push/notification-row `(type, entityId)` pair into a literal Android
 * navigation route string, per BACKEND_API_SPEC.md's "Notification triggers & deep-link
 * contract": `entityId` is a bare server UUID (competition or blog post id) that means nothing
 * to Android's nav graph on its own — the client looks up the local cached row by its `serverId`
 * (see [CompetitionDao.getByServerId]/[BlogDao.getByServerId]) and returns that local Long id's
 * detail route.
 *
 * Route strings here are literals mirroring `Navigation.kt`'s private `Routes` object
 * (`competition_detail/{id}`, `blog_detail/{id}`, `competition_list`, `blog_list`) — Routes is
 * file-private there, so this file must be kept in sync by hand if those patterns ever change.
 *
 * Used by BOTH the FCM service (to populate [com.sadaqayejariyah.app.data.local.entity.NotificationEntity.deepLink]
 * and to decide what a tap's `PendingIntent` should resolve to) and `MainActivity`'s cold/warm
 * start intent handling (resolving a tapped system notification's extras into an actual
 * `navController.navigate(...)` call) — one resolver, not duplicated logic.
 */
@Singleton
class NotificationDeepLinks @Inject constructor(
    private val competitionDao: CompetitionDao,
    private val blogDao: BlogDao,
    private val competitionRepository: CompetitionRepository,
    private val blogRepository: BlogRepository,
) {
    // App-scoped, fire-and-forget background refreshes only (never awaited by callers of
    // resolve()) — mirrors AlertRepository's in-memory, unbounded-lifetime singleton state.
    private val backgroundScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    /**
     * Returns a route string for `competition`/`blog`/`correction`/`adjustment`/`announcement`
     * (the latter three all carry a competition id as their `entityId`, per the spec's trigger
     * table), or null for `alert`/`general` — those have no detail screen; the caller should
     * just land on Home.
     *
     * If nothing is cached yet for [entityId] (realistic on a cold start from a killed-app
     * notification tap, before any sync has run), falls back to the relevant list screen and
     * kicks off a best-effort background refresh so the content is there once the list syncs
     * normally — never blocks on network.
     */
    suspend fun resolve(type: String, entityId: String?): String? = when (type) {
        "competition", "correction", "adjustment", "announcement" -> {
            val localId = entityId?.let { competitionDao.getByServerId(it)?.id }
            if (localId != null) {
                "competition_detail/$localId"
            } else {
                if (entityId != null) backgroundScope.launch { competitionRepository.refreshCompetitions() }
                "competition_list"
            }
        }
        "blog" -> {
            val localId = entityId?.let { blogDao.getByServerId(it)?.id }
            if (localId != null) {
                "blog_detail/$localId"
            } else {
                if (entityId != null) backgroundScope.launch { blogRepository.refresh() }
                "blog_list"
            }
        }
        else -> null // alert, general — tapping just opens the app (Home)
    }
}
