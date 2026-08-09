package com.sadaqayejariyah.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.sadaqayejariyah.app.data.sync.ConnectivityObserver
import com.sadaqayejariyah.app.data.sync.SyncScheduler
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class SadaqayeJariyahApp : Application(), Configuration.Provider {

    @Inject
    lateinit var hiltWorkerFactory: HiltWorkerFactory

    @Inject
    lateinit var connectivityObserver: ConnectivityObserver

    @Inject
    lateinit var syncScheduler: SyncScheduler

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(hiltWorkerFactory)
            .build()

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        super.onCreate()
        syncScheduler.schedulePeriodicSync()
        observeConnectivityForSync()
    }

    /** Kicks the offline-outbox sync worker every time connectivity transitions offline -> online. */
    private fun observeConnectivityForSync() {
        appScope.launch {
            connectivityObserver.isOnline
                .distinctUntilChanged()
                .drop(1) // don't fire on the initial "online" emission at app start — periodic/immediate sync already cover that
                .collect { online -> if (online) syncScheduler.requestSyncOnReconnect() }
        }
    }
}
