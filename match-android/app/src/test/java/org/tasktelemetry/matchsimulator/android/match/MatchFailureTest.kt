package org.tasktelemetry.matchsimulator.android.match

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class MatchFailureTest {

    @Test
    fun aFailureWithoutACauseHasNoRootCause() {
        val failure = MatchFailure.of(IllegalStateException("broken"))

        assertThat(failure.error).isEqualTo(ErrorSummary(IllegalStateException::class.java.name, "broken"))
        assertThat(failure.rootCause).isNull()
    }

    @Test
    fun theRootCauseIsTheDeepestOneOfTheChain() {
        val deepest = IllegalArgumentException("deepest")
        val middle = RuntimeException("middle", deepest)
        val failure = MatchFailure.of(IllegalStateException("outer", middle))

        assertThat(failure.error.message).isEqualTo("outer")
        assertThat(failure.rootCause).isEqualTo(ErrorSummary(IllegalArgumentException::class.java.name, "deepest"))
    }

    @Test
    fun aMissingMessageShowsOnlyTheType() {
        val failure = MatchFailure.of(IllegalStateException())

        assertThat(failure.error.text()).isEqualTo(IllegalStateException::class.java.name)
    }
}
