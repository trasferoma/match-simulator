package org.tasktelemetry.matchsimulator.coach.human;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.ScenarioTeams;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class LineupDraftTest {

    private static final int REQUIRED_RESERVES = 4;

    private final Formation fourFourTwo = new Formation(4, 4, 2, 0);
    private final Formation threeFiveTwo = new Formation(3, 5, 2, 1);
    private final Team team = ScenarioTeams.fourFourTwo("Home", PlayStyle.BALANCED);

    private final Player goalkeeper = ScenarioTeams.starter(team, Role.GOALKEEPER, 1);
    private final Player defender1 = ScenarioTeams.starter(team, Role.DEFENDER, 1);
    private final Player defender2 = ScenarioTeams.starter(team, Role.DEFENDER, 2);
    private final Player defender3 = ScenarioTeams.starter(team, Role.DEFENDER, 3);
    private final Player defender4 = ScenarioTeams.starter(team, Role.DEFENDER, 4);
    private final Player midfielder1 = ScenarioTeams.starter(team, Role.MIDFIELDER, 1);
    private final Player forward1 = ScenarioTeams.starter(team, Role.FORWARD, 1);

    private LineupDraft emptyDraft() {
        return LineupDraft.empty(fourFourTwo, REQUIRED_RESERVES);
    }

    private LineupDraft draftWithFourDefenders() {
        return emptyDraft()
                .withLetter(defender1, LineupLetter.DEFENDER)
                .withLetter(defender2, LineupLetter.DEFENDER)
                .withLetter(defender3, LineupLetter.DEFENDER)
                .withLetter(defender4, LineupLetter.DEFENDER);
    }

    @Test
    void requiredCountsFollowTheFormationAndTheReserveLimit() {
        LineupDraft draft = emptyDraft();

        assertThat(draft.requiredOf(LineupLetter.GOALKEEPER)).isEqualTo(1);
        assertThat(draft.requiredOf(LineupLetter.DEFENDER)).isEqualTo(4);
        assertThat(draft.requiredOf(LineupLetter.MIDFIELDER)).isEqualTo(4);
        assertThat(draft.requiredOf(LineupLetter.FORWARD)).isEqualTo(2);
        assertThat(draft.requiredOf(LineupLetter.RESERVE)).isEqualTo(REQUIRED_RESERVES);
    }

    @Test
    void assigningCountsUntilTheRequiredNumberIsReachedThenRefuses() {
        LineupDraft draft = emptyDraft()
                .withLetter(forward1, LineupLetter.FORWARD);

        assertThat(draft.assignedOf(LineupLetter.FORWARD)).isEqualTo(1);
        assertThat(draft.canAssign(LineupLetter.FORWARD)).isTrue();

        Player forward2 = ScenarioTeams.starter(team, Role.FORWARD, 2);
        LineupDraft full = draft.withLetter(forward2, LineupLetter.FORWARD);

        assertThat(full.canAssign(LineupLetter.FORWARD)).isFalse();
        Player benchForward = ScenarioTeams.benchPlayer(team, Role.FORWARD, 1);
        assertThatThrownBy(() -> full.withLetter(benchForward, LineupLetter.FORWARD))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("FORWARD")
                .hasMessageContaining("2 of 2");
    }

    @Test
    void anotherLetterReplacesThePreviousOneOfThePlayer() {
        LineupDraft draft = emptyDraft()
                .withLetter(defender1, LineupLetter.DEFENDER)
                .withLetter(defender1, LineupLetter.RESERVE);

        assertThat(draft.letterOf(defender1)).contains(LineupLetter.RESERVE);
        assertThat(draft.assignedOf(LineupLetter.DEFENDER)).isZero();
        assertThat(draft.assignedOf(LineupLetter.RESERVE)).isEqualTo(1);
    }

    @Test
    void removingTheLetterFreesTheSlotAndIsHarmlessWithoutLetter() {
        LineupDraft draft = emptyDraft()
                .withLetter(defender1, LineupLetter.DEFENDER);

        LineupDraft removed = draft.withoutLetter(defender1);
        LineupDraft untouched = removed.withoutLetter(defender2);

        assertThat(removed.letterOf(defender1)).isEmpty();
        assertThat(removed.assignedOf(LineupLetter.DEFENDER)).isZero();
        assertThat(untouched).isEqualTo(removed);
    }

    @Test
    void changingFormationKeepsTheLettersAndCreatesSurplus() {
        LineupDraft draft = draftWithFourDefenders();

        LineupDraft changed = draft.withFormation(threeFiveTwo);

        assertThat(changed.assignedOf(LineupLetter.DEFENDER)).isEqualTo(4);
        assertThat(changed.requiredOf(LineupLetter.DEFENDER)).isEqualTo(3);
        assertThat(changed.surplusOf(LineupLetter.DEFENDER)).isEqualTo(1);
        assertThat(changed.canAssign(LineupLetter.DEFENDER)).isFalse();
        assertThat(changed.isComplete()).isFalse();
    }

    @Test
    void removingTheSurplusAndFillingTheNewSectorCompletesTheDraft() {
        LineupDraft changed = completeFourFourTwoDraft().withFormation(threeFiveTwo);
        Player midfielder5 = ScenarioTeams.benchPlayer(team, Role.MIDFIELDER, 2);

        LineupDraft fixed = changed
                .withoutLetter(defender4)
                .withLetter(midfielder5, LineupLetter.MIDFIELDER);

        assertThat(changed.isComplete()).isFalse();
        assertThat(fixed.surplusOf(LineupLetter.DEFENDER)).isZero();
        assertThat(fixed.isComplete()).isTrue();
    }

    @Test
    void aDraftIsCompleteOnlyWhenEveryStarterLetterIsAtItsExactNumber() {
        LineupDraft complete = completeFourFourTwoDraft();

        assertThat(emptyDraft().isComplete()).isFalse();
        assertThat(complete.isComplete()).isTrue();
        assertThat(complete.withoutLetter(goalkeeper).isComplete()).isFalse();
    }

    @Test
    void aDraftIsCompleteOnlyWithExactlyTheRequiredReserves() {
        LineupDraft complete = completeFourFourTwoDraft();
        Player oneReserve = reservePlayers().get(0);

        LineupDraft oneReserveShort = complete.withoutLetter(oneReserve);

        assertThat(complete.assignedOf(LineupLetter.RESERVE)).isEqualTo(REQUIRED_RESERVES);
        assertThat(complete.isComplete()).isTrue();
        assertThat(oneReserveShort.isComplete()).isFalse();
    }

    @Test
    void outOfPositionIsTrueWhenTheLetterRoleDiffersFromThePlayerRole() {
        LineupDraft draft = emptyDraft()
                .withLetter(midfielder1, LineupLetter.DEFENDER)
                .withLetter(forward1, LineupLetter.GOALKEEPER)
                .withLetter(goalkeeper, LineupLetter.MIDFIELDER)
                .withLetter(defender1, LineupLetter.DEFENDER);

        assertThat(draft.isOutOfPosition(midfielder1)).isTrue();
        assertThat(draft.isOutOfPosition(forward1)).isTrue();
        assertThat(draft.isOutOfPosition(goalkeeper)).isTrue();
        assertThat(draft.isOutOfPosition(defender1)).isFalse();
    }

    @Test
    void reserveAndPlayersWithoutLetterAreNeverOutOfPosition() {
        LineupDraft draft = emptyDraft()
                .withLetter(goalkeeper, LineupLetter.RESERVE)
                .withLetter(forward1, LineupLetter.RESERVE);

        assertThat(draft.isOutOfPosition(goalkeeper)).isFalse();
        assertThat(draft.isOutOfPosition(forward1)).isFalse();
        assertThat(draft.isOutOfPosition(defender1)).isFalse();
    }

    @Test
    void withoutRemovesTheLettersOfTheGivenPlayers() {
        LineupDraft draft = draftWithFourDefenders()
                .withLetter(goalkeeper, LineupLetter.GOALKEEPER);

        LineupDraft remaining = draft.without(List.of(defender1, defender3, midfielder1));

        assertThat(remaining.letters()).containsOnlyKeys(defender2, defender4, goalkeeper);
        assertThat(remaining.assignedOf(LineupLetter.DEFENDER)).isEqualTo(2);
    }

    @Test
    void insertionOrderIsPreserved() {
        LineupDraft draft = emptyDraft()
                .withLetter(forward1, LineupLetter.FORWARD)
                .withLetter(goalkeeper, LineupLetter.GOALKEEPER)
                .withLetter(defender2, LineupLetter.DEFENDER)
                .withLetter(defender1, LineupLetter.DEFENDER);

        assertThat(draft.letters().keySet()).containsExactly(forward1, goalkeeper, defender2, defender1);
        assertThat(draft.withFormation(threeFiveTwo).letters().keySet())
                .containsExactly(forward1, goalkeeper, defender2, defender1);
    }

    @Test
    void theLettersAreACopyAndCannotBeModified() {
        Map<Player, LineupLetter> source = new LinkedHashMap<>();
        source.put(defender1, LineupLetter.DEFENDER);
        LineupDraft draft = new LineupDraft(fourFourTwo, REQUIRED_RESERVES, source);

        source.put(defender2, LineupLetter.DEFENDER);

        assertThat(draft.letters()).containsOnlyKeys(defender1);
        assertThatThrownBy(() -> draft.letters().put(defender2, LineupLetter.DEFENDER))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void nullArgumentsAreRefused() {
        LineupDraft draft = emptyDraft();

        assertThatThrownBy(() -> LineupDraft.empty(null, REQUIRED_RESERVES))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> new LineupDraft(fourFourTwo, REQUIRED_RESERVES, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> draft.withLetter(null, LineupLetter.DEFENDER))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> draft.withLetter(defender1, null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> draft.withoutLetter(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> draft.withFormation(null))
                .isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> draft.without(null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    void aReserveLimitBelowOneIsRefused() {
        assertThatThrownBy(() -> LineupDraft.empty(fourFourTwo, 0))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("0");
    }

    private LineupDraft completeFourFourTwoDraft() {
        LineupDraft draft = draftWithFourDefenders().withLetter(goalkeeper, LineupLetter.GOALKEEPER);
        for (int number = 1; number <= 4; number++) {
            Player midfielder = ScenarioTeams.starter(team, Role.MIDFIELDER, number);
            draft = draft.withLetter(midfielder, LineupLetter.MIDFIELDER);
        }
        for (int number = 1; number <= 2; number++) {
            Player forward = ScenarioTeams.starter(team, Role.FORWARD, number);
            draft = draft.withLetter(forward, LineupLetter.FORWARD);
        }
        for (Player reserve : reservePlayers()) {
            draft = draft.withLetter(reserve, LineupLetter.RESERVE);
        }
        return draft;
    }

    private List<Player> reservePlayers() {
        return team.bench().stream()
                .limit(REQUIRED_RESERVES)
                .toList();
    }
}
