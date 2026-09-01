package com.hiittimer.app

import android.app.Application
import androidx.datastore.preferences.preferencesDataStore
import androidx.room.Room
import com.hiittimer.app.data.db.AppDatabase
import com.hiittimer.app.data.db.PresetRepository
import com.hiittimer.app.data.prefs.DataStoreLastUsedConfigStore
import com.hiittimer.app.data.prefs.LastUsedConfigStore

private val Application.dataStore by preferencesDataStore(name = "last_used_config")

class HiitTimerApplication : Application() {
    val database: AppDatabase by lazy {
        Room.databaseBuilder(this, AppDatabase::class.java, "hiit-timer.db").build()
    }

    val presetRepository: PresetRepository by lazy {
        PresetRepository(database.presetDao())
    }

    val lastUsedConfigStore: LastUsedConfigStore by lazy {
        DataStoreLastUsedConfigStore(dataStore)
    }
}
