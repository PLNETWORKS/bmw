package com.example

import android.app.Application
import com.example.alarm.AlarmNotificationHelper
import com.example.alarm.AlarmScheduler
import com.example.data.firebase.FirestoreAccessRepository
import com.example.data.firebase.FirestoreCatalogAndAuditRepository
import com.example.data.local.AlertaCierresDatabase
import com.example.data.local.PreferencesRepository
import com.example.data.remote.NetworkConnectivityObserver
import com.example.data.repository.LotteryRepository

class AppContainer(application: Application) {
    private val database: AlertaCierresDatabase = AlertaCierresDatabase.getInstance(application)
    val lotteryRepository: LotteryRepository = LotteryRepository(database.lotteryDao())
    val preferencesRepository: PreferencesRepository = PreferencesRepository(application)
    val firestoreAccessRepository: FirestoreAccessRepository by lazy {
        FirestoreAccessRepository(application)
    }
    val firestoreCatalogAndAuditRepository: FirestoreCatalogAndAuditRepository by lazy {
        FirestoreCatalogAndAuditRepository(application)
    }
    val networkObserver: NetworkConnectivityObserver = NetworkConnectivityObserver(application)
    val alarmScheduler: AlarmScheduler = AlarmScheduler(
        context = application,
        repository = lotteryRepository,
        preferencesRepository = preferencesRepository
    )
}

class AlertaCierresApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        AlarmNotificationHelper.ensureChannels(this)
    }
}
