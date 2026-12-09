package org.tasktelemetry.matchsimulator.coach.human;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.ScenarioTeams;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class LineupDraftStyleTest {

    private static final int REQUIRED_RESERVES = 4;

    private final Formation fourFourTwo = new Formation(4, 4, 2, 0);
    private final Formation threeFiveTwo = new Formation(3, 5, 2, 1);
    private final Team team = ScenarioTeams.fourFourTwo("Home", PlayStyle.BALANCED);
    private final Player defender1 = ScenarioTeams.starter(team, Role.DEFENDER, 1);
    private final Player defender2 = ScenarioTeams.starter(team, Role.DEFENDER, 2);

    private LineupDraft draftWithAttackingStyle() {
        return LineupDraft.empty(fourFourTwo, REQUIRED_RESERVES)
                .withLetter(defender1, LineupLetter.DEFENDER)
                .withStyle(PlayStyle.ATTACKING);
    }

    @Test
    void aDraftBuiltWithoutAStyleHasTheAutomaticStyle() {
        LineupDraft empty = LineupDraft.empty(fourFourTwo, REQUIRED_RESERVES);
        LineupDraft threeArguments = new LineupDraft(fourFourTwo, REQUIRED_RESERVES, Map.of());

        assertThat(empty.style()).isEmpty();
        assertThat(threeArguments.style()).isEmpty();
    }

    @Test
    void withStyleSetsTheStyleAndKeepsTheRest() {
        LineupDraft base = LineupDraft.empty(fourFourTwo, REQUIRED_RESERVES)
                .withLetter(defender1, LineupLetter.DEFENDER);

        LineupDraft styled = base.withStyle(PlayStyle.POSSESSION);

        assertThat(styled.style()).contains(PlayStyle.POSSESSION);
        assertThat(styled.formation()).isEqualTo(base.formation());
        assertThat(styled.requiredReserves()).isEqualTo(base.requiredReserves());
        assertThat(styled.letters()).isEqualTo(base.letters());
    }

    @Test
    void withAutomaticStyleClearsTheStyle() {
        LineupDraft automatic = draftWithAttackingStyle().withAutomaticStyle();

        assertThat(automatic.style()).isEmpty();
        assertThat(automatic.letterOf(defender1)).contains(LineupLetter.DEFENDER);
    }

    @Test
    void everyCopyOfTheDraftKeepsTheStyle() {
        LineupDraft styled = draftWithAttackingStyle();

        LineupDraft withLetter = styled.withLetter(defender2, LineupLetter.DEFENDER);
        LineupDraft withoutLetter = styled.withoutLetter(defender1);
        LineupDraft withFormation = styled.withFormation(threeFiveTwo);
        LineupDraft without = styled.without(List.of(defender1));

        assertThat(withLetter.style()).contains(PlayStyle.ATTACKING);
        assertThat(withoutLetter.style()).contains(PlayStyle.ATTACKING);
        assertThat(withFormation.style()).contains(PlayStyle.ATTACKING);
        assertThat(without.style()).contains(PlayStyle.ATTACKING);
    }

    @Test
    void aNullStyleComponentIsRefusedWithAMessageNamingTheField() {
        Map<Player, LineupLetter> noLetters = Map.of();

        assertThatThrownBy(() -> new LineupDraft(fourFourTwo, REQUIRED_RESERVES, noLetters, null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("style must not be null");
    }

    @Test
    void aNullStyleIsRefusedByWithStyle() {
        LineupDraft empty = LineupDraft.empty(fourFourTwo, REQUIRED_RESERVES);

        assertThatThrownBy(() -> empty.withStyle(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessageContaining("style must not be null");
    }

    @Test
    void equalityTakesTheStyleIntoAccount() {
        LineupDraft attacking = draftWithAttackingStyle();
        LineupDraft sameAttacking = draftWithAttackingStyle();
        LineupDraft defensive = attacking.withStyle(PlayStyle.DEFENSIVE);
        LineupDraft automatic = attacking.withAutomaticStyle();

        assertThat(attacking).isEqualTo(sameAttacking).hasSameHashCodeAs(sameAttacking);
        assertThat(attacking).isNotEqualTo(defensive);
        assertThat(attacking).isNotEqualTo(automatic);
    }

    @Test
    void toStringShowsTheStyle() {
        LineupDraft attacking = draftWithAttackingStyle();

        assertThat(attacking.toString()).contains("style=" + Optional.of(PlayStyle.ATTACKING));
    }
}
