package com.barra.app.logging

import com.barra.core.model.DiagnosticLogger
import timber.log.Timber

class TimberDiagnosticLogger : DiagnosticLogger {
    override fun d(tag: String, message: String) {
        Timber.tag(tag).d(message)
    }
}

