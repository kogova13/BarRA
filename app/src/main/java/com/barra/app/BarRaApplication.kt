package com.barra.app

import android.app.Application
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BarRaApplication : Application() {

    lateinit var graphHolder: AppGraphHolder
        private set

    private val _foregroundRecording = MutableStateFlow(false)
    val foregroundRecording: StateFlow<Boolean> = _foregroundRecording.asStateFlow()

    internal fun setForegroundRecordingActive(active: Boolean) {
        _foregroundRecording.value = active
    }

    override fun onCreate() {
        super.onCreate()
        graphHolder = AppGraphHolder(this)
    }
}
