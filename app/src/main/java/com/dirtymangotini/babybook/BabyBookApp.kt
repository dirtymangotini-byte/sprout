package com.dirtymangotini.babybook

import android.app.Application
import android.content.Context
import com.dirtymangotini.babybook.core.data.AppDatabase
import com.dirtymangotini.babybook.core.data.BabyRepository
import com.dirtymangotini.babybook.core.data.DatabaseKeyProvider
import com.dirtymangotini.babybook.core.data.SettingsStore
import com.dirtymangotini.babybook.core.data.UpdateChecker
import com.dirtymangotini.babybook.core.data.UpdateDownloader

class AppContainer(context: Context) {
    private val appContext = context.applicationContext
    private val databaseKey = DatabaseKeyProvider(appContext)
    val settings = SettingsStore(appContext)
    val database: AppDatabase by lazy {
        AppDatabase.open(appContext, databaseKey.getOrCreateKey())
    }
    val repository: BabyRepository by lazy {
        BabyRepository(appContext, database, settings)
    }
    val updateChecker = UpdateChecker()
    val updateDownloader = UpdateDownloader()
}

class BabyBookApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
