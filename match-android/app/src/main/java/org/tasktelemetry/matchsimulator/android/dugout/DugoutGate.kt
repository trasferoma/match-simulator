package org.tasktelemetry.matchsimulator.android.dugout

class DugoutGate {

    private var enabled = false
    private var requested = false
    @Volatile
    private var matchIsOver = false
    private var inDugout = false
    private var resumed = false

    fun enable() {
        enabled = true
    }

    fun currentRequest(): DugoutRequest = when {
        !enabled -> DugoutRequest.UNAVAILABLE
        matchIsOver -> DugoutRequest.MATCH_OVER
        requested -> DugoutRequest.REQUESTED
        else -> DugoutRequest.AVAILABLE
    }

    fun requestDugout(): Boolean {
        if (inDugout || currentRequest() != DugoutRequest.AVAILABLE) {
            return false
        }
        requested = true
        return true
    }

    fun matchOver() {
        matchIsOver = true
    }

    fun dugoutOpened() {
        requested = false
        inDugout = true
        resumed = false
    }

    fun dugoutClosed() {
        inDugout = false
    }

    fun acceptsCommands(): Boolean = inDugout && !resumed

    fun closeCommands() {
        resumed = true
    }
}
