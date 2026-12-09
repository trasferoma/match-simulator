package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class CupRoundNameTest {

    private final UserMessages italian = LeaguePresenter.italianMessages();

    @ParameterizedTest
    @CsvSource({
        "60,PRELIMINARY_ROUND",
        "32,ROUND_OF_32",
        "16,ROUND_OF_16",
        "8,QUARTERFINALS",
        "4,SEMIFINALS",
        "2,FINAL",
        "3,PRELIMINARY_ROUND",
        "100,PRELIMINARY_ROUND",
        "64,NUMBERED_ROUND"})
    void theNameFollowsTheSurvivorsAtTheStartOfTheTurn(int survivors, CupRoundName expected) {
        assertThat(CupRoundName.forSurvivors(survivors)).isEqualTo(expected);
    }

    @Test
    void theRoundTextsAreTheItalianNamesOfTheTurns() {
        assertThat(italian.text(CupRoundName.PRELIMINARY_ROUND)).isEqualTo("Turno preliminare");
        assertThat(italian.text(CupRoundName.ROUND_OF_32)).isEqualTo("Sedicesimi di finale");
        assertThat(italian.text(CupRoundName.ROUND_OF_16)).isEqualTo("Ottavi di finale");
        assertThat(italian.text(CupRoundName.QUARTERFINALS)).isEqualTo("Quarti di finale");
        assertThat(italian.text(CupRoundName.SEMIFINALS)).isEqualTo("Semifinali");
        assertThat(italian.text(CupRoundName.FINAL)).isEqualTo("Finale");
        assertThat(italian.text(CupRoundName.NUMBERED_ROUND, 64)).isEqualTo("Turno 64");
    }

    @Test
    void everyRoundHasItsOwnEliminationPlaceAndEveryPlaceBelongsToOneRound() {
        CupEliminationPlace[] places = CupEliminationPlace.values();

        assertThat(CupRoundName.values()).extracting(CupRoundName::eliminationPlace)
                .containsExactlyInAnyOrder(places);
    }

    @Test
    void theEliminationPlacesAreTheItalianPhrasesThatFollowEliminata() {
        assertThat(italian.text(CupEliminationPlace.AT_PRELIMINARY_ROUND)).isEqualTo("al turno preliminare");
        assertThat(italian.text(CupEliminationPlace.AT_ROUND_OF_32)).isEqualTo("ai sedicesimi di finale");
        assertThat(italian.text(CupEliminationPlace.AT_ROUND_OF_16)).isEqualTo("agli ottavi di finale");
        assertThat(italian.text(CupEliminationPlace.AT_QUARTERFINALS)).isEqualTo("ai quarti di finale");
        assertThat(italian.text(CupEliminationPlace.IN_SEMIFINALS)).isEqualTo("in semifinale");
        assertThat(italian.text(CupEliminationPlace.IN_FINAL)).isEqualTo("in finale");
        assertThat(italian.text(CupEliminationPlace.AT_NUMBERED_ROUND, 64)).isEqualTo("al turno 64");
    }
}
