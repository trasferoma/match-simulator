package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;

class PrimaveraProfileTest {

    @Test
    void theDefaultsAreAgesFifteenToSeventeenSpreadThreeAndThePrimaveraName() {
        PrimaveraProfile defaults = PrimaveraProfile.defaults();

        assertThat(defaults.minimumAge()).isEqualTo(15);
        assertThat(defaults.maximumAge()).isEqualTo(17);
        assertThat(defaults.attributeSpread()).isEqualTo(3);
        assertThat(defaults.nameOf(9, 1)).isEqualTo("Primavera 9.1");
        assertThat(defaults.nameOf(12, 3)).isEqualTo("Primavera 12.3");
    }

    @Test
    void agesOutsideThePlayerRangeAreRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PrimaveraProfile(Player.MIN_AGE - 1, 17, 3, "P %d.%d"))
                .withMessageContaining("minimum age");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PrimaveraProfile(15, Player.MAX_AGE + 1, 3, "P %d.%d"))
                .withMessageContaining("maximum age");
    }

    @Test
    void aMinimumAgeAboveTheMaximumIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PrimaveraProfile(18, 17, 3, "P %d.%d"))
                .withMessageContaining("18")
                .withMessageContaining("17");
    }

    @Test
    void aNegativeSpreadIsRefusedAndZeroIsAccepted() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PrimaveraProfile(15, 17, -1, "P %d.%d"))
                .withMessageContaining("attribute spread");
        assertThat(new PrimaveraProfile(15, 17, 0, "P %d.%d").attributeSpread()).isZero();
    }

    @Test
    void aNamePatternThatCannotFormatARoundAndANumberIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PrimaveraProfile(15, 17, 3, "Primavera %s %s %s"))
                .withMessageContaining("name pattern");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PrimaveraProfile(15, 17, 3, "Primavera %q"))
                .withMessageContaining("name pattern");
    }

    @Test
    void aNamePatternThatDoesNotUseTheProgressiveNumberIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PrimaveraProfile(15, 17, 3, "Primavera %d"))
                .withMessageContaining("progressive number");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PrimaveraProfile(15, 17, 3, "Primavera"))
                .withMessageContaining("progressive number");
    }

    @Test
    void aNamePatternThatGivesABlankNameIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new PrimaveraProfile(15, 17, 3, "  "))
                .withMessageContaining("non blank");
    }

    @Test
    void aNullNamePatternIsRejected() {
        assertThatNullPointerException()
                .isThrownBy(() -> new PrimaveraProfile(15, 17, 3, null))
                .withMessageContaining("name pattern");
    }
}
