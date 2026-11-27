package org.tasktelemetry.matchsimulator.android.selection

import kotlin.random.Random

class SeedInput(private val generateSeed: () -> Long = Random.Default::nextLong) {

    fun read(text: String): SeedChoice {
        val typed = text.trim()
        if (typed.isEmpty()) {
            return acceptGeneratedSeed()
        }
        val seed = typed.toLongOrNull() ?: return SeedChoice.Rejected
        return SeedChoice.Accepted(seed)
    }

    private fun acceptGeneratedSeed(): SeedChoice {
        val generated = generateSeed()
        return SeedChoice.Accepted(generated)
    }
}
