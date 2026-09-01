package com.hiittimer.app.ui.session

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hiittimer.app.domain.model.SessionStatus
import com.hiittimer.app.domain.model.WorkoutConfig
import com.hiittimer.app.domain.model.WorkoutSessionState
import com.hiittimer.app.service.WorkoutTimerService
import com.hiittimer.app.service.WorkoutTimerServiceApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class SessionViewModel(
    private val appContext: Context,
) : ViewModel() {
    private val _sessionState = MutableStateFlow(WorkoutSessionState())
    val sessionState: StateFlow<WorkoutSessionState> = _sessionState.asStateFlow()

    private var api: WorkoutTimerServiceApi? = null
    private var bound = false

    private val connection =
        object : ServiceConnection {
            override fun onServiceConnected(
                name: ComponentName?,
                binder: IBinder?,
            ) {
                val serviceApi = binder as? WorkoutTimerServiceApi ?: return
                api = serviceApi
                viewModelScope.launch {
                    serviceApi.sessionState.collect { _sessionState.value = it }
                }
            }

            override fun onServiceDisconnected(name: ComponentName?) {
                api = null
            }
        }

    fun startWorkout(config: WorkoutConfig) {
        appContext.startForegroundService(WorkoutTimerService.startIntent(appContext, config))
        bindIfNeeded()
    }

    fun bindIfNeeded() {
        if (bound) return
        bound =
            appContext.bindService(
                Intent(appContext, WorkoutTimerService::class.java),
                connection,
                Context.BIND_AUTO_CREATE,
            )
    }

    fun pause() = api?.pause()

    fun resume() = api?.resume()

    fun stop() = api?.stop()

    val isComplete: Boolean get() = sessionState.value.status == SessionStatus.COMPLETE

    override fun onCleared() {
        if (bound) {
            appContext.unbindService(connection)
            bound = false
        }
        super.onCleared()
    }
}
