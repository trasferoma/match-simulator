package org.tasktelemetry.matchsimulator.android.match

import org.tasktelemetry.matchsimulator.narration.field.PitchScene

data class FieldFrame(val scene: PitchScene, val moveMillis: Long) {

    init {
        require(moveMillis >= 0) { "field move must not be negative, was $moveMillis ms" }
    }
}
