package org.tasktelemetry.matchsimulator.league.seed;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class SeedMixerTest {

    @Test
    void mixMatchesTheSplitMix64Algorithm() {
        assertThat(SeedMixer.mix(0L, 0L)).isEqualTo(0L);
        assertThat(SeedMixer.mix(0L, 1L)).isEqualTo(-2152535657050944081L);
        assertThat(SeedMixer.mix(1L, 0L)).isEqualTo(6238072747940578789L);
        assertThat(SeedMixer.mix(42L, 7L)).isEqualTo(4028864712777624925L);
        assertThat(SeedMixer.mix(-1L, 0L)).isEqualTo(-5417735806833148549L);
        assertThat(SeedMixer.mix(123456789L, 987654321L)).isEqualTo(-8673238509397816524L);
    }

    @Test
    void mixGivesTheSameResultForTheSameInputs() {
        assertThat(SeedMixer.mix(42L, 7L)).isEqualTo(SeedMixer.mix(42L, 7L));
    }

    @Test
    void changingTheSeedChangesTheResult() {
        assertThat(SeedMixer.mix(42L, 7L)).isNotEqualTo(SeedMixer.mix(43L, 7L));
    }

    @Test
    void changingTheValueChangesTheResult() {
        assertThat(SeedMixer.mix(42L, 7L)).isNotEqualTo(SeedMixer.mix(42L, 8L));
    }

    @Test
    void theOrderOfTheArgumentsMatters() {
        assertThat(SeedMixer.mix(42L, 7L)).isNotEqualTo(SeedMixer.mix(7L, 42L));
    }

    @Test
    void ofTextMixesTheHashCodeOfTheTextWithZero() {
        assertThat(SeedMixer.ofText("abc")).isEqualTo(SeedMixer.mix(0L, "abc".hashCode()));
    }

    @Test
    void ofTextMatchesFixedValues() {
        assertThat(SeedMixer.ofText("")).isEqualTo(0L);
        assertThat(SeedMixer.ofText("a")).isEqualTo(7247738914666652423L);
        assertThat(SeedMixer.ofText("abc")).isEqualTo(-1564525666538351558L);
        assertThat(SeedMixer.ofText("Team 01")).isEqualTo(-5235100122745986824L);
    }

    @Test
    void ofTextDistinguishesDifferentTexts() {
        assertThat(SeedMixer.ofText("Team 01")).isNotEqualTo(SeedMixer.ofText("Team 02"));
    }

    @Test
    void ofTextRejectsNull() {
        assertThatNullPointerException().isThrownBy(() -> SeedMixer.ofText(null))
                .withMessage("text must not be null");
    }
}
