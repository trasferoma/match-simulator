package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessage;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageReason;

class ManagementMessagePresenterTest {

    private static final List<String> ARGUMENTS = List.of("Parma", "1", "0");
    private static final List<String> PROMOTION_ARGUMENTS = List.of("Serie B");

    private final ManagementMessagePresenter presenter = ManagementMessagePresenter
            .standard(LeaguePresenter.italianMessages());

    @ParameterizedTest
    @EnumSource(ManagementMessageReason.class)
    void everyReasonGivesTheTitleOfItsMoodAndABodyFilledWithItsArguments(ManagementMessageReason reason) {
        List<String> arguments = ARGUMENTS.subList(0, reason.argumentCount());
        ManagementMessage message = new ManagementMessage(reason, arguments);

        ManagementMessageView view = presenter.viewOf(message);

        assertThat(view.mood()).isEqualTo(reason.mood());
        assertThat(view.title()).isEqualTo(titleOf(reason.mood()));
        assertThat(arguments).allSatisfy(argument -> assertThat(view.body()).contains(argument));
        assertThat(view.body()).doesNotContain("{");
    }

    @ParameterizedTest
    @CsvSource({
        "LEAGUE_WON, 'Abbiamo vinto il campionato, champagne per i campioni.'",
        "CUP_WON, 'Abbiamo vinto la coppa, champagne per i campioni.'"
    })
    void aWonTitleIsToldWithTheWordsOfTheManagement(ManagementMessageReason reason, String expected) {
        ManagementMessage message = new ManagementMessage(reason, List.of());

        ManagementMessageView view = presenter.viewOf(message);

        assertThat(view.body()).isEqualTo(expected);
    }

    @Test
    void theBodyKeepsTheApostropheAroundTheArguments() {
        ManagementMessage message = new ManagementMessage(ManagementMessageReason.PROMOTION, PROMOTION_ARGUMENTS);

        ManagementMessageView view = presenter.viewOf(message);

        assertThat(view.body()).isEqualTo(
                "Promozione in Serie B! Non ce l'aspettavamo: la dirigenza è al settimo cielo e vi ringrazia.");
    }

    @Test
    void aMissingMessageIsRefused() {
        assertThatNullPointerException().isThrownBy(() -> presenter.viewOf(null))
                .withMessageContaining("management message");
    }

    private String titleOf(ManagementMessageMood mood) {
        return mood == ManagementMessageMood.JOY ? "La dirigenza si congratula" : "La dirigenza è delusa";
    }
}
