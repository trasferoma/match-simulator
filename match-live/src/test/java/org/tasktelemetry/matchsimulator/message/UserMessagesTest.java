package org.tasktelemetry.matchsimulator.message;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.StringReader;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.narration.IncidentLabel;
import org.tasktelemetry.matchsimulator.narration.StyleAbbreviation;
import org.tasktelemetry.matchsimulator.narration.quick.QuickStopReason;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.TeamRule;

class UserMessagesTest {

    private static final Object[] FOUR_ARGUMENTS = {"uno", "due", "tre", "quattro"};

    private final UserMessages italian = UserMessages.italian();

    @Test
    void everyEngineRuleHasItsItalianMessage() {
        for (TeamRule rule : TeamRule.values()) {
            assertThat(italian.has(rule)).as(rule.name()).isTrue();
        }
    }

    @Test
    void everyEngineRuleMessageIsFilledWithoutLeavingPlaceholders() {
        for (TeamRule rule : TeamRule.values()) {
            String text = italian.text(rule, FOUR_ARGUMENTS);

            assertThat(text).as(rule.name()).isNotBlank().doesNotContain("{");
        }
    }

    @Test
    void everySectorAndEveryPlayStyleHasItsItalianWord() {
        assertThat(Role.values()).allSatisfy(role -> assertThat(italian.text(role)).isNotBlank());
        assertThat(PlayStyle.values()).allSatisfy(style -> assertThat(italian.text(style)).isNotBlank());
    }

    @Test
    void everyLineupLetterHasItsItalianSymbol() {
        assertThat(LineupLetter.values()).allSatisfy(letter -> assertThat(italian.text(letter)).hasSize(1));
    }

    @Test
    void everyQuickStopReasonHasItsItalianTitle() {
        assertThat(QuickStopReason.values()).allSatisfy(reason -> assertThat(italian.text(reason)).isNotBlank());
    }

    @Test
    void everyIncidentLabelHasItsItalianText() {
        assertThat(IncidentLabel.values()).allSatisfy(label -> assertThat(italian.text(label)).isNotBlank());
    }

    @Test
    void everyPlayStyleHasItsAbbreviationForTheFieldLine() {
        assertThat(PlayStyle.values()).allSatisfy(style -> {
            String text = italian.text(StyleAbbreviation.of(style));

            assertThat(text).isNotBlank().endsWith(".");
        });
    }

    @Test
    void theMessageFileIsReadAsUtf8() {
        String text = italian.text(TeamRule.PLAYER_NAME_BLANK);

        assertThat(text).contains("può");
    }

    @Test
    void theAgeOutOfRangeMessageNamesTheBoundsAndTheValue() {
        String text = italian.text(TeamRule.PLAYER_AGE_OUT_OF_RANGE, Player.MIN_AGE, Player.MAX_AGE, 14);

        assertThat(text).isEqualTo("l'età di un giocatore deve essere compresa tra 15 e 45, ma vale 14");
    }

    @Test
    void theTraitOutOfScaleMessageNamesTheTraitTheBoundsAndTheValue() {
        String text = italian.text(TeamRule.TRAIT_OUT_OF_SCALE, "growth", DevelopmentTraits.MIN_VALUE,
                DevelopmentTraits.MAX_VALUE, 101);

        assertThat(text).isEqualTo("il tratto growth deve essere compreso tra 1 e 100, ma vale 101");
    }

    @Test
    void aMessageNeedingMoreArgumentsThanGivenIsRefused() {
        UserMessages messages = new UserMessages(Map.of("Sample.TWO", "{0} e {1}"));

        assertThatThrownBy(() -> messages.text(Sample.TWO, "uno")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void anArgumentThatLooksLikeAPlaceholderIsNotFilledAgain() throws IOException {
        UserMessages messages = UserMessages.read(new StringReader("Sample.TWO={0} e {1}"));

        assertThat(messages.text(Sample.TWO, "{1}", "due")).isEqualTo("{1} e due");
    }

    @Test
    void aMissingMessageIsReportedWithItsKey() {
        UserMessages empty = new UserMessages(Map.of());

        assertThatThrownBy(() -> empty.text(Sample.TWO))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("Sample.TWO");
    }

    private enum Sample {
        TWO
    }
}
