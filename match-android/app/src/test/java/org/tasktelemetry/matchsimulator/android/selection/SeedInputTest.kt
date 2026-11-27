package org.tasktelemetry.matchsimulator.android.selection

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.ValueSource

class SeedInputTest {

    private val generatedSeed = 987654321L
    private val seedInput = SeedInput { generatedSeed }

    @ParameterizedTest
    @ValueSource(strings = ["", "   "])
    fun anEmptyFieldGetsTheGeneratedSeed(text: String) {
        assertThat(seedInput.read(text)).isEqualTo(SeedChoice.Accepted(generatedSeed))
    }

    @Test
    fun aValidIntegerIsUsedAsItIs() {
        assertThat(seedInput.read("42")).isEqualTo(SeedChoice.Accepted(42L))
        assertThat(seedInput.read("-7")).isEqualTo(SeedChoice.Accepted(-7L))
        assertThat(seedInput.read(" 42 ")).isEqualTo(SeedChoice.Accepted(42L))
        assertThat(seedInput.read(Long.MAX_VALUE.toString())).isEqualTo(SeedChoice.Accepted(Long.MAX_VALUE))
        assertThat(seedInput.read(Long.MIN_VALUE.toString())).isEqualTo(SeedChoice.Accepted(Long.MIN_VALUE))
    }

    @ParameterizedTest
    @ValueSource(strings = ["abc", "4.2", "4 2", "9223372036854775808", "-9223372036854775809"])
    fun aTextThatIsNotALongStopsTheStart(text: String) {
        assertThat(seedInput.read(text)).isEqualTo(SeedChoice.Rejected)
    }

    @Test
    fun withoutAGeneratorTheDefaultOneAcceptsEmptyInput() {
        assertThat(SeedInput().read("")).isInstanceOf(SeedChoice.Accepted::class.java)
    }
}
