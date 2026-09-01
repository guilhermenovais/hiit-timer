package com.hiittimer.app.data.prefs

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import com.hiittimer.app.domain.model.WorkoutConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

interface LastUsedConfigStore {
    val config: Flow<WorkoutConfig?>

    suspend fun save(config: WorkoutConfig)
}

class DataStoreLastUsedConfigStore(
    private val dataStore: DataStore<Preferences>,
) : LastUsedConfigStore {
    private object Keys {
        val SETS = intPreferencesKey("last_used_sets")
        val PREP_SECONDS = intPreferencesKey("last_used_prep_seconds")
        val WORK_SECONDS = intPreferencesKey("last_used_work_seconds")
        val REST_SECONDS = intPreferencesKey("last_used_rest_seconds")
    }

    override val config: Flow<WorkoutConfig?> =
        dataStore.data.map { prefs ->
            val sets = prefs[Keys.SETS]
            val work = prefs[Keys.WORK_SECONDS]
            if (sets == null || work == null) {
                null
            } else {
                WorkoutConfig(
                    sets = sets,
                    prepSeconds = prefs[Keys.PREP_SECONDS] ?: 0,
                    workSeconds = work,
                    restSeconds = prefs[Keys.REST_SECONDS] ?: 0,
                )
            }
        }

    override suspend fun save(config: WorkoutConfig) {
        dataStore.edit { prefs ->
            prefs[Keys.SETS] = config.sets
            prefs[Keys.PREP_SECONDS] = config.prepSeconds
            prefs[Keys.WORK_SECONDS] = config.workSeconds
            prefs[Keys.REST_SECONDS] = config.restSeconds
        }
    }
}
