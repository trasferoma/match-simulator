package org.tasktelemetry.matchsimulator.coach.lineup;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.coach.config.AssessmentBand;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.coach.squad.SquadRule;
import org.tasktelemetry.matchsimulator.coach.squad.SquadRuleViolation;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class LineupChoiceUnavailableTest {

    private final LineupChoice choice = new LineupChoice(CoachConfig.defaults());

    private List<Player> playersNamed(Squad squad, String... names) {
        List<String> wanted = List.of(names);
        return squad.players().stream()
                .filter(player -> wanted.contains(player.name()))
                .toList();
    }

    private List<Player> fielded(PreMatchDecision decision) {
        List<Player> fielded = new ArrayList<>(decision.team().starters());
        fielded.addAll(decision.team().bench());
        return fielded;
    }

    @Test
    void noUnavailablePlayerIsEverFieldedAsStarterOrReserve() {
        Squad own = TestSquads.fullSquad("A", 60);
        Squad opponent = TestSquads.fullSquad("B", 55);

        for (Player absent : own.players()) {
            SideSelection selection = SideSelection.of(List.of(absent));

            PreMatchDecision decision = choice.decide(own, opponent, MatchSide.HOME, selection);

            assertThat(fielded(decision)).doesNotContain(absent);
        }
    }

    @Test
    void severalUnavailablePlayersLeaveTheTeamAndTheBenchBuiltOnTheOthers() {
        Squad own = TestSquads.fullSquad("A", 60);
        Squad opponent = TestSquads.fullSquad("B", 55);
        List<Player> absent = playersNamed(own, "A-gk1", "A-d1", "A-m1");

        PreMatchDecision decision = choice.decide(own, opponent, MatchSide.HOME, SideSelection.of(absent));

        assertThat(fielded(decision)).doesNotContainAnyElementsOf(absent);
        assertThat(decision.team().starters()).hasSize(Team.STARTERS_COUNT);
        assertThat(decision.team().bench()).hasSize(CoachConfig.defaults().maximumBenchSize());
        assertThat(decision.team().startingSectors()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"HOME, 50, 60", "AWAY, 50, 60", "HOME, 60, 50", "AWAY, 60, 50", "HOME, 55, 55", "AWAY, 40, 70"})
    void withEveryoneAvailableTheChoiceIsTheOneWithoutASelection(MatchSide side, int ownRating,
            int opponentRating) {
        Squad own = TestSquads.fullSquad("A", ownRating);
        Squad opponent = TestSquads.fullSquad("B", opponentRating);

        PreMatchDecision today = choice.decide(own, opponent, side);
        PreMatchDecision free = choice.decide(own, opponent, side, SideSelection.free());
        PreMatchDecision noAbsentees = choice.decide(own, opponent, side, SideSelection.of(List.of()));

        assertThat(free).isEqualTo(today);
        assertThat(noAbsentees).isEqualTo(today);
    }

    @Test
    void theEvaluationLooksOnlyAtTheAvailablePlayersOfTheOwnSquad() {
        List<Player> players = new ArrayList<>(TestSquads.uniformPlayers("A", 2, 6, 6, 4, 50));
        players.set(2, TestSquads.uniform("A-d1", Role.DEFENDER, 90));
        Squad own = TestSquads.squad("A", players);
        Squad opponent = TestSquads.fullSquad("B", 50);
        List<Player> star = playersNamed(own, "A-d1");

        PreMatchDecision withStar = choice.decide(own, opponent, MatchSide.HOME);
        PreMatchDecision withoutStar = choice.decide(own, opponent, MatchSide.HOME, SideSelection.of(star));

        assertThat(withoutStar.evaluation()).isLessThan(withStar.evaluation());
    }

    @Test
    void withoutGoalkeepersAndWithElevenOrMoreAvailableAnOutfieldPlayerGoesInGoalOutOfPosition() {
        Squad own = TestSquads.fullSquad("A", 60);
        Squad opponent = TestSquads.fullSquad("B", 55);
        List<Player> goalkeepers = playersNamed(own, "A-gk1", "A-gk2");

        PreMatchDecision decision = choice.decide(own, opponent, MatchSide.HOME, SideSelection.of(goalkeepers));

        Team team = decision.team();
        List<Player> inGoal = team.starters().stream()
                .filter(starter -> team.sectorOfStarter(starter) == Role.GOALKEEPER)
                .toList();
        assertThat(inGoal).hasSize(1);
        assertThat(inGoal.getFirst().role()).isNotEqualTo(Role.GOALKEEPER);
        assertThat(team.startingSectors()).containsEntry(inGoal.getFirst(), Role.GOALKEEPER);
        assertThat(fielded(decision)).doesNotContainAnyElementsOf(goalkeepers);
    }

    @Test
    void elevenAvailablePlayersWithoutAFeasibleFormationAreFieldedOutOfPosition() {
        Squad own = TestSquads.uniformSquad("A", 1, 2, 7, 1, 50);
        Squad opponent = TestSquads.fullSquad("B", 50);

        PreMatchDecision decision = choice.decide(own, opponent, MatchSide.HOME, SideSelection.free());

        assertThat(decision.team().starters()).containsExactlyInAnyOrderElementsOf(own.players());
        assertThat(decision.team().startingSectors()).isNotEmpty();
        assertThat(decision.team().bench()).isEmpty();
    }

    @Test
    void elevenAvailablePlayersWithTwoGoalkeepersAreFieldedWithAGoalkeeperOutfieldWithoutFailing() {
        Squad own = TestSquads.uniformSquad("A", 2, 4, 3, 2, 50);
        Squad opponent = TestSquads.fullSquad("B", 50);

        PreMatchDecision decision = choice.decide(own, opponent, MatchSide.HOME);

        Team team = decision.team();
        List<Player> goalkeepersOutfield = team.starters().stream()
                .filter(starter -> starter.role() == Role.GOALKEEPER)
                .filter(starter -> team.sectorOfStarter(starter) != Role.GOALKEEPER)
                .toList();
        assertThat(team.starters()).containsExactlyInAnyOrderElementsOf(own.players());
        assertThat(goalkeepersOutfield).hasSize(1);
    }

    @Test
    void tenAvailablePlayersAreRejectedWithTheExistingRule() {
        Squad own = TestSquads.fullSquad("A", 60);
        Squad opponent = TestSquads.fullSquad("B", 55);
        List<Player> absent = playersNamed(own, "A-gk2", "A-d1", "A-d2", "A-d3", "A-d4", "A-m1", "A-m2", "A-m3");

        assertThatThrownBy(() -> choice.decide(own, opponent, MatchSide.HOME, SideSelection.of(absent)))
                .isInstanceOfSatisfying(SquadRuleViolation.class,
                        violation -> assertThat(violation.rule()).isEqualTo(SquadRule.NO_FEASIBLE_FORMATION));
    }

    @Test
    void aDraftBuildsTheTeamOfTheDraftWithTheEvaluationAndBandOfTheAutomaticChoice() {
        Squad own = TestSquads.fullSquad("A", 50);
        Squad opponent = TestSquads.fullSquad("B", 53);
        Formation fourFourTwo = new Formation(4, 4, 2, 0);
        LineupDraft draft = TestDrafts.naturalDraft(own.players(), fourFourTwo);

        PreMatchDecision automatic = choice.decide(own, opponent, MatchSide.HOME);
        PreMatchDecision fromDraft = choice.decide(own, opponent, MatchSide.HOME, SideSelection.chosen(List.of(), draft));

        assertThat(fromDraft.formation()).isEqualTo(fourFourTwo);
        assertThat(fromDraft.evaluation()).isEqualTo(automatic.evaluation());
        assertThat(fromDraft.band()).isEqualTo(automatic.band());
        assertThat(fromDraft.team().starters()).hasSize(Team.STARTERS_COUNT);
        assertThat(fromDraft.team().bench()).hasSize(TestDrafts.RESERVES);
        assertThat(fromDraft.rosterOrder()).isEqualTo(own.players());
    }

    @ParameterizedTest
    @CsvSource({"5, 3, 2, BALANCED", "4, 4, 2, BALANCED", "4, 5, 1, BALANCED", "3, 5, 2, DEFENSIVE",
            "4, 3, 3, DEFENSIVE"})
    void theStyleOfADraftIsTheOneOfTheBandUnlessTheFormationIsMoreOffensiveThanTheBand(int defenders,
            int midfielders, int forwards, PlayStyle expectedStyle) {
        Squad own = TestSquads.fullSquad("A", 50);
        Squad opponent = TestSquads.fullSquad("B", 53);
        Formation formation = formationOf(defenders, midfielders, forwards);
        LineupDraft draft = TestDrafts.naturalDraft(own.players(), formation);

        PreMatchDecision decision = choice.decide(own, opponent, MatchSide.HOME, SideSelection.chosen(List.of(), draft));

        assertThat(decision.band()).isEqualTo(AssessmentBand.EVEN);
        assertThat(decision.team().style()).isEqualTo(expectedStyle);
    }

    private Formation formationOf(int defenders, int midfielders, int forwards) {
        return CoachConfig.defaults().formations().formations().stream()
                .filter(formation -> formation.defenders() == defenders)
                .filter(formation -> formation.midfielders() == midfielders)
                .filter(formation -> formation.forwards() == forwards)
                .findFirst()
                .orElseThrow();
    }

    @Test
    void anIncompleteDraftIsRejected() {
        Squad own = TestSquads.fullSquad("A", 50);
        Squad opponent = TestSquads.fullSquad("B", 53);
        LineupDraft empty = LineupDraft.empty(new Formation(4, 4, 2, 0), TestDrafts.RESERVES);

        assertThatThrownBy(() -> choice.decide(own, opponent, MatchSide.HOME, SideSelection.chosen(List.of(), empty)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not complete");
    }

    @Test
    void aDraftWithLettersOnUnavailablePlayersIsRejected() {
        Squad own = TestSquads.fullSquad("A", 50);
        Squad opponent = TestSquads.fullSquad("B", 53);
        LineupDraft draft = TestDrafts.naturalDraft(own.players(), new Formation(4, 4, 2, 0));
        List<Player> absent = playersNamed(own, "A-d1");

        assertThatThrownBy(() -> choice.decide(own, opponent, MatchSide.HOME, SideSelection.chosen(absent, draft)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("A-d1");
    }

    @Test
    void theSelectionCopiesTheUnavailablePlayersAndTellsWhetherThereIsADraft() {
        Squad own = TestSquads.fullSquad("A", 50);
        List<Player> absent = new ArrayList<>(playersNamed(own, "A-d1"));
        LineupDraft draft = TestDrafts.naturalDraft(own.players(), new Formation(4, 4, 2, 0));

        SideSelection of = SideSelection.of(absent);
        SideSelection chosen = SideSelection.chosen(absent, draft);
        absent.clear();

        assertThat(of.unavailable()).hasSize(1);
        assertThat(of.humanLineup()).isEmpty();
        assertThat(chosen.humanLineup()).contains(draft);
        assertThat(SideSelection.free().unavailable()).isEmpty();
        assertThat(SideSelection.free().humanLineup()).isEmpty();
    }

    @Test
    void nullArgumentsAreRejected() {
        Squad own = TestSquads.fullSquad("A", 50);

        assertThatThrownBy(() -> SideSelection.of(null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> SideSelection.chosen(List.of(), null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> choice.decide(own, own, MatchSide.HOME, null))
                .isInstanceOf(NullPointerException.class);
    }
}
