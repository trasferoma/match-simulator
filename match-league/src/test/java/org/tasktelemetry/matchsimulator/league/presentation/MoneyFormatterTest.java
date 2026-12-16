package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import org.junit.jupiter.api.Test;

class MoneyFormatterTest {

    private final MoneyFormatter formatter = new MoneyFormatter(LeaguePresenter.italianMessages());

    @Test
    void anAmountBelowAMillionIsWrittenInThousands() {
        assertThat(formatter.format(850)).isEqualTo("850 mila");
        assertThat(formatter.format(0)).isEqualTo("0 mila");
        assertThat(formatter.format(999)).isEqualTo("999 mila");
    }

    @Test
    void anAmountFromAMillionIsWrittenInMillionsWithOneDecimalAndACommaSeparator() {
        assertThat(formatter.format(1_000)).isEqualTo("1,0 mln");
        assertThat(formatter.format(12_400)).isEqualTo("12,4 mln");
        assertThat(formatter.format(30_000)).isEqualTo("30,0 mln");
    }

    @Test
    void theDecimalOfTheMillionsIsRoundedToTheNearestTenth() {
        assertThat(formatter.format(12_449)).isEqualTo("12,4 mln");
        assertThat(formatter.format(12_450)).isEqualTo("12,5 mln");
        assertThat(formatter.format(1_049)).isEqualTo("1,0 mln");
    }

    @Test
    void aNegativeAmountKeepsItsUnitAndGetsTheMinusInFront() {
        assertThat(formatter.format(-850)).isEqualTo("-850 mila");
        assertThat(formatter.format(-1_200)).isEqualTo("-1,2 mln");
    }

    @Test
    void aPlayerAmountIsWrittenInThousandsWithTheItalianGroupingSeparator() {
        assertThat(formatter.formatPlayerAmount(150)).isEqualTo("150K");
        assertThat(formatter.formatPlayerAmount(0)).isEqualTo("0K");
        assertThat(formatter.formatPlayerAmount(2_500)).isEqualTo("2.500K");
        assertThat(formatter.formatPlayerAmount(12_400)).isEqualTo("12.400K");
    }

    @Test
    void aNegativePlayerAmountGetsTheMinusInFront() {
        assertThat(formatter.formatPlayerAmount(-2_500)).isEqualTo("-2.500K");
    }

    @Test
    void missingMessagesAreRefused() {
        assertThatNullPointerException()
                .isThrownBy(() -> new MoneyFormatter(null))
                .withMessageContaining("league messages must not be null");
    }
}
