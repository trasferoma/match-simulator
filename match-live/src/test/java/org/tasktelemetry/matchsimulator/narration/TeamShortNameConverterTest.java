package org.tasktelemetry.matchsimulator.narration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class TeamShortNameConverterTest {

    private final TeamShortNameConverter converter = new TeamShortNameConverter();

    @Test
    void twoWordsGiveTheTwoInitials() {
        assertThat(converter.shortNameOf("Lilliput Dragons")).isEqualTo("LD");
        assertThat(converter.shortNameOf("Utopia Titans")).isEqualTo("UT");
    }

    @Test
    void threeWordsGiveTheThreeInitials() {
        assertThat(converter.shortNameOf("Monte Cassino Titans")).isEqualTo("MCT");
    }

    @Test
    void anOldFormatNameGivesItsInitials() {
        assertThat(converter.shortNameOf("Real Valdoria")).isEqualTo("RV");
    }

    @Test
    void aTeamFileNameGivesItsInitials() {
        assertThat(converter.shortNameOf("Real Rivoli")).isEqualTo("RR");
    }

    @Test
    void aSingleWordIsReturnedUnchanged() {
        assertThat(converter.shortNameOf("Juventus")).isEqualTo("Juventus");
    }

    @Test
    void aSingleWordLosesTheSurroundingSpaces() {
        assertThat(converter.shortNameOf("  Juventus  ")).isEqualTo("Juventus");
    }

    @Test
    void multipleAndSurroundingSpacesAreIgnored() {
        assertThat(converter.shortNameOf("  Monte   Cassino    Titans  ")).isEqualTo("MCT");
    }

    @Test
    void initialsAreUpperCased() {
        assertThat(converter.shortNameOf("lilliput dragons")).isEqualTo("LD");
    }

    @Test
    void aWordStartingWithADigitGivesTheDigit() {
        assertThat(converter.shortNameOf("Valdoria 1920")).isEqualTo("V1");
    }

    @Test
    void aNullNameIsRejected() {
        assertThatThrownBy(() -> converter.shortNameOf(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void anEmptyNameIsRejected() {
        assertThatThrownBy(() -> converter.shortNameOf(""))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void aNameOfOnlySpacesIsRejected() {
        assertThatThrownBy(() -> converter.shortNameOf("   "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
