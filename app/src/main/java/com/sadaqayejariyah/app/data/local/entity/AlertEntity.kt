package com.sadaqayejariyah.app.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Local cache of the admin's alert history (`GET /api/admin/alerts`) — same network-first-with-
 * cache pattern as [BlogPostEntity]. This table only ever holds what the admin sees in "Alert
 * Management"; the user-facing popup (`GET /api/alerts/active`) is deliberately NOT cached here
 * (see AlertRepository.fetchActiveAlerts — it's a plain network call with nothing meaningful to
 * show offline, since eligibility can only be judged server-side).
 */
@Entity(tableName = "alerts")
data class AlertEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    /** Backend `alerts` uuid. Null only for a not-yet-synced local row (e.g. a "use as template" draft that hasn't been saved yet). */
    val serverId: String? = null,
    val title: String = "",
    val message: String = "",
    val imageUrl: String? = null,
    val frequency: String = "once", // once | daily
    val startAtMillis: Long = System.currentTimeMillis(),
    val endAtMillis: Long? = null, // null = until manually deactivated
    val isActive: Boolean = true,
    /** Server-computed state (scheduled | active | expired | inactive); display-only, never sent back. */
    val state: String = "scheduled",
    val createdBy: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    /** When this row was last refreshed from the network; 0 = never synced (e.g. a fresh "use as template" draft). */
    val syncedAt: Long = 0,
)
