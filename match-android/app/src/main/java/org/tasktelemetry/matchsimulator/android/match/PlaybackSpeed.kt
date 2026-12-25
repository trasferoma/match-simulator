package org.tasktelemetry.matchsimulator.android.match

enum class PlaybackSpeed(val factor: Int) {
    X4(4),
    X8(8),
    X16(16),
    ;

    companion object {

        val DEFAULT = X8
    }
}
