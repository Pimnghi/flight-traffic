package com.flight.traffic.feature.home

import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/** Compose disposal and Activity destruction may arrive in either order. */
internal class MapSession(
    private val resume: () -> Unit,
    private val pause: () -> Unit,
    private val destroy: () -> Unit,
) : DefaultLifecycleObserver {
    private var resumed = false
    var closed = false
        private set

    override fun onResume(owner: LifecycleOwner) {
        if (closed || resumed) return
        resume()
        resumed = true
    }

    override fun onPause(owner: LifecycleOwner) = pauseIfNeeded()

    override fun onDestroy(owner: LifecycleOwner) = close()

    private fun pauseIfNeeded() {
        if (!resumed) return
        resumed = false
        pause()
    }

    fun close() {
        if (closed) return
        closed = true
        try {
            pauseIfNeeded()
        } finally {
            destroy()
        }
    }
}
