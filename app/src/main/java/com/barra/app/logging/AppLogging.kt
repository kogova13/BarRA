package com.barra.app.logging

import com.barra.core.model.DiagnosticLogEntry
import timber.log.Timber
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference

private class DatabaseLoggingTree : Timber.Tree() {
    private val sinkRef = AtomicReference<(DiagnosticLogEntry) -> Unit>()
    private val backlog = ArrayDeque<DiagnosticLogEntry>()
    private val lock = Any()

    fun setSink(sink: (DiagnosticLogEntry) -> Unit) {
        sinkRef.set(sink)
        val pending = mutableListOf<DiagnosticLogEntry>()
        synchronized(lock) {
            while (backlog.isNotEmpty()) pending += backlog.removeFirst()
        }
        pending.forEach(sink)
    }

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        val entry = DiagnosticLogEntry(
            timestampMillis = System.currentTimeMillis(),
            priority = priority,
            tag = tag,
            message = message,
            throwable = t?.stackTraceToString(),
        )
        val sink = sinkRef.get()
        if (sink != null) {
            sink(entry)
            return
        }
        synchronized(lock) {
            if (backlog.size >= 500) backlog.removeFirst()
            backlog.addLast(entry)
        }
    }
}

object AppLogging {
    private val installed = AtomicBoolean(false)
    private val dbTree = DatabaseLoggingTree()

    fun install() {
        if (installed.compareAndSet(false, true)) {
            Timber.plant(dbTree)
        }
    }

    fun setSink(sink: (DiagnosticLogEntry) -> Unit) {
        dbTree.setSink(sink)
    }
}

