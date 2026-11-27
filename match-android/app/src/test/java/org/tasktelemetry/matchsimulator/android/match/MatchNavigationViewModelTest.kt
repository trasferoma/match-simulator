package org.tasktelemetry.matchsimulator.android.match

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class MatchNavigationViewModelTest {

    private val navigation = MatchNavigationViewModel()

    @Test
    fun noMatchIsPlayingAtTheStart() {
        assertThat(navigation.match.value).isNull()
    }

    @Test
    fun startingAMatchKeepsItsSeed() {
        navigation.startMatch(42L)

        assertThat(navigation.match.value?.seed).isEqualTo(42L)
    }

    @Test
    fun goingBackToTheSelectionLeavesNoMatchPlaying() {
        navigation.startMatch(42L)

        navigation.backToSelection()

        assertThat(navigation.match.value).isNull()
    }

    @Test
    fun everyMatchStartedHasItsOwnKeyEvenWithTheSameSeed() {
        navigation.startMatch(42L)
        val first = navigation.match.value
        navigation.backToSelection()

        navigation.startMatch(42L)
        val second = navigation.match.value

        assertThat(second?.key).isNotEqualTo(first?.key)
    }
}
