package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.within;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.DELTA;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class CupObjectiveRuleTest {

    private static final String USER = "User";
    private static final int ROUNDS_OF_THE_SEASON = 10;
    private static final double THREE_DECIMALS = 0.001;

    private final CupObjectiveRule rule = CupObjectiveRule.standard();

    @Test
    void withEqualForcesTheSecondTurnIsTheTargetWithHalfTheProbabilityInACupOfSixty() {
        League league = leagueOfGroupsOfFour(50, repeated(50, 59));

        CupObjective objective = objectiveOf(league, cupOf(60));

        assertThat(objective.teamCount()).isEqualTo(60);
        assertThat(objective.turnCount()).isEqualTo(6);
        assertThat(objective.targetTurn()).isEqualTo(2);
        assertThat(objective.targetReachProbability()).isCloseTo(0.5, within(THREE_DECIMALS));
    }

    @Test
    void withEqualForcesTheSecondTurnIsTheTargetAlsoInACupOfThirtyTwo() {
        League league = leagueOfGroupsOfFour(50, repeated(50, 31));

        CupObjective objective = objectiveOf(league, cupOf(32));

        assertThat(objective.turnCount()).isEqualTo(5);
        assertThat(objective.targetTurn()).isEqualTo(2);
        assertThat(objective.targetReachProbability()).isCloseTo(0.5, within(THREE_DECIMALS));
    }

    @Test
    void aSlightlyStrongerTeamStillHasTheSecondTurnAsTargetBecauseTheThirdIsBelowHalf() {
        League league = leagueOfGroupsOfFour(60, repeated(50, 59));

        CupObjective objective = objectiveOf(league, cupOf(60));

        assertThat(objective.targetTurn()).isEqualTo(2);
        assertThat(objective.targetReachProbability()).isCloseTo(0.672, within(THREE_DECIMALS));
    }

    @Test
    void aMuchStrongerTeamInACupOfThirtyTwoHasTheSemifinalAsTarget() {
        League league = leagueOfGroupsOfFour(75, repeated(50, 31));

        CupObjective objective = objectiveOf(league, cupOf(32));

        assertThat(objective.targetTurn()).isEqualTo(4);
        assertThat(objective.targetReachProbability()).isCloseTo(0.576, within(THREE_DECIMALS));
        assertThat(objective.isWinTarget()).isFalse();
    }

    @Test
    void aDominantTeamHasWinningTheCupAsTarget() {
        League league = leagueOfGroupsOfFour(64, repeated(32, 59));

        CupObjective objective = objectiveOf(league, cupOf(60));

        assertThat(objective.targetTurn()).isEqualTo(7);
        assertThat(objective.targetReachProbability()).isCloseTo(0.688, within(THREE_DECIMALS));
        assertThat(objective.isWinTarget()).isTrue();
    }

    @Test
    void inACupOfTwoTeamsWithEqualForcesTheTargetIsWinningTheCup() {
        League league = leagueOfTwo(50, 50);

        CupObjective objective = objectiveOf(league, cupOf(2));

        assertThat(objective.teamCount()).isEqualTo(2);
        assertThat(objective.turnCount()).isEqualTo(1);
        assertThat(objective.targetTurn()).isEqualTo(2);
        assertThat(objective.targetReachProbability()).isCloseTo(0.5, within(THREE_DECIMALS));
    }

    @Test
    void aTeamWhoseTargetWouldBeJustTakingPartInTheFirstTurnHasNoObjective() {
        League league = leagueOfTwo(58, 64);

        Optional<CupObjective> objective = rule.objectiveOf(league, cupOf(2), USER);
        Optional<CupObjective> computed = rule.computedObjectiveOf(league, cupOf(2), USER);

        assertThat(objective).isEmpty();
        assertThat(computed.orElseThrow().targetTurn()).isEqualTo(1);
    }

    @Test
    void withFewerOpponentsThanTheSurvivorsOfATurnAllTheOpponentsAreUsed() {
        League league = leagueOfGroupsOfFour(70, List.of(60, 50, 40));

        CupObjective objective = objectiveOf(league, cupOf(4));

        assertThat(objective.targetTurn()).isEqualTo(3);
        assertThat(objective.targetReachProbability()).isCloseTo(0.570, within(THREE_DECIMALS));
    }

    @Test
    void aGroupOfStrongTeamsLowersTheTargetComparedToOpponentsOfTheSameAverageStrength() {
        List<Integer> strongGroupAndWeakOthers = new ArrayList<>(repeated(100, 7));
        strongGroupAndWeakOthers.addAll(repeated(40, 52));
        League withStrongGroup = leagueOfGroupsOfFour(70, strongGroupAndWeakOthers);
        League withUniformOpponents = leagueOfGroupsOfFour(70, repeated(47, 59));

        CupObjective againstTheStrongGroup = objectiveOf(withStrongGroup, cupOf(60));
        CupObjective againstUniformOpponents = objectiveOf(withUniformOpponents, cupOf(60));

        assertThat(againstUniformOpponents.targetTurn()).isEqualTo(4);
        assertThat(againstTheStrongGroup.targetTurn()).isEqualTo(3);
        assertThat(againstTheStrongGroup.targetReachProbability()).isCloseTo(0.618, within(2 * THREE_DECIMALS));
    }

    @Test
    void aHigherMinimumProbabilityLowersTheTargetAndALowerOneRaisesIt() {
        League league = leagueOfGroupsOfFour(50, repeated(50, 59));
        CupObjectiveRule demanding = ruleWithMinReachProbability(0.6);
        CupObjectiveRule easygoing = ruleWithMinReachProbability(0.2);

        Optional<CupObjective> withHighThreshold = demanding.objectiveOf(league, cupOf(60), USER);
        CupObjective withLowThreshold = easygoing.objectiveOf(league, cupOf(60), USER).orElseThrow();

        assertThat(withHighThreshold).isEmpty();
        assertThat(withLowThreshold.targetTurn()).isEqualTo(3);
    }

    @Test
    void theSameLeagueGivesTheSameObjectiveEveryTime() {
        League league = leagueOfGroupsOfFour(60, repeated(50, 59));
        Cup cup = cupOf(60);

        Optional<CupObjective> first = rule.objectiveOf(league, cup, USER);
        Optional<CupObjective> second = rule.objectiveOf(league, cup, USER);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theObjectiveDoesNotDependOnTheTurnsAlreadyClosed() {
        League singleSeries = ManagementSeasons.singleSeriesLeague(ALPHA);
        Cup noTurnClosed = Cup.scheduled(CupSchedule.spreadOver(4, ManagementSeasons.ROUNDS_OF_THE_SEASON));
        Cup oneTurnClosed = noTurnClosed.withClosedTurn(ManagementSeasons.semifinals(ALPHA, BRAVO));

        Optional<CupObjective> before = rule.objectiveOf(singleSeries, noTurnClosed, ALPHA);
        Optional<CupObjective> after = rule.objectiveOf(singleSeries, oneTurnClosed, ALPHA);

        assertThat(after).isEqualTo(before);
    }

    @Test
    void withoutAScheduledCupThereIsNoObjective() {
        League league = leagueOfGroupsOfFour(50, repeated(50, 59));

        Optional<CupObjective> objective = rule.objectiveOf(league, Cup.none(), USER);

        assertThat(objective).isEmpty();
    }

    @Test
    void anUnknownTeamIsRejected() {
        League league = leagueOfGroupsOfFour(50, repeated(50, 59));
        Cup cup = cupOf(60);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> rule.objectiveOf(league, cup, "Nobody"))
                .withMessageContaining("Nobody");
    }

    @Test
    void missingArgumentsAreRejected() {
        League league = leagueOfGroupsOfFour(50, repeated(50, 59));
        Cup cup = cupOf(60);

        assertThatNullPointerException().isThrownBy(() -> rule.objectiveOf(null, cup, USER));
        assertThatNullPointerException().isThrownBy(() -> rule.objectiveOf(league, null, USER));
        assertThatNullPointerException().isThrownBy(() -> rule.objectiveOf(league, cup, null));
        assertThatNullPointerException().isThrownBy(() -> rule.reachedTurnOf(null, USER));
        assertThatNullPointerException().isThrownBy(() -> rule.reachedTurnOf(cup, null));
    }

    @Test
    void theCollaboratorsAreRequired() {
        MilestoneProfile milestones = ManagementProfile.defaults().milestones();

        assertThatNullPointerException().isThrownBy(() -> new CupObjectiveRule(null,
                ExpectedResultModel.standard(), milestones));
        assertThatNullPointerException().isThrownBy(() -> new CupObjectiveRule(new SquadStrengthMeter(), null,
                milestones));
        assertThatNullPointerException().isThrownBy(() -> new CupObjectiveRule(new SquadStrengthMeter(),
                ExpectedResultModel.standard(), null));
    }

    @Test
    void whileTheTeamIsStillInTheCupNoTurnIsReached() {
        Cup running = twoTurnCup().withClosedTurn(ManagementSeasons.semifinals(ALPHA, BRAVO));

        OptionalInt reached = rule.reachedTurnOf(running, ALPHA);

        assertThat(reached).isEmpty();
    }

    @Test
    void aTeamEliminatedInATurnHasReachedThatTurn() {
        Cup eliminatedInTheFirstTurn = twoTurnCup().withClosedTurn(ManagementSeasons.semifinals(DELTA, BRAVO));
        Cup eliminatedInTheFinal = twoTurnCup()
                .withClosedTurn(ManagementSeasons.semifinals(ALPHA, BRAVO))
                .withClosedTurn(ManagementSeasons.cupFinal(ALPHA, BRAVO, BRAVO));

        assertThat(rule.reachedTurnOf(eliminatedInTheFirstTurn, ALPHA)).hasValue(1);
        assertThat(rule.reachedTurnOf(eliminatedInTheFinal, ALPHA)).hasValue(2);
    }

    @Test
    void theWinnerOfTheCupHasReachedTheTurnAfterTheFinal() {
        Cup won = twoTurnCup()
                .withClosedTurn(ManagementSeasons.semifinals(ALPHA, BRAVO))
                .withClosedTurn(ManagementSeasons.cupFinal(ALPHA, BRAVO, ALPHA));

        OptionalInt reached = rule.reachedTurnOf(won, ALPHA);

        assertThat(reached).hasValue(3);
    }

    @Test
    void withoutAScheduledCupNoTurnIsReached() {
        OptionalInt reached = rule.reachedTurnOf(Cup.none(), ALPHA);

        assertThat(reached).isEmpty();
    }

    private CupObjective objectiveOf(League league, Cup cup) {
        return rule.objectiveOf(league, cup, USER).orElseThrow();
    }

    private CupObjectiveRule ruleWithMinReachProbability(double minReachProbability) {
        MilestoneProfile defaults = ManagementProfile.defaults().milestones();
        MilestoneProfile withProbability = new MilestoneProfile(defaults.cupFinalReachedTenths(),
                defaults.cupWonTenths(), defaults.promotionTenths(), defaults.relegationTenths(),
                defaults.cupTargetAboveTenths(), defaults.cupTargetOnTenths(), defaults.cupTargetBelowTenths(),
                minReachProbability, defaults.surprise());
        SquadStrengthMeter strengthMeter = new SquadStrengthMeter();
        ExpectedResultModel expectedResultModel = ExpectedResultModel.standard();
        return new CupObjectiveRule(strengthMeter, expectedResultModel, withProbability);
    }

    private Cup twoTurnCup() {
        return Cup.scheduled(CupSchedule.spreadOver(4, ManagementSeasons.ROUNDS_OF_THE_SEASON));
    }

    private Cup cupOf(int teamCount) {
        CupSchedule schedule = CupSchedule.spreadOver(teamCount, ROUNDS_OF_THE_SEASON);
        return Cup.scheduled(schedule);
    }

    private List<Integer> repeated(int rating, int times) {
        return Collections.nCopies(times, rating);
    }

    private League leagueOfGroupsOfFour(int userRating, List<Integer> opponentRatings) {
        List<Squad> squads = new ArrayList<>();
        squads.add(squadOfRating(USER, userRating));
        IntStream.range(0, opponentRatings.size())
                .mapToObj(index -> squadOfRating(String.format("T%02d", index), opponentRatings.get(index)))
                .forEach(squads::add);
        List<LeagueGroup> groups = IntStream.range(0, squads.size() / 4)
                .mapToObj(group -> groupOfFour(group + 1, squads.subList(4 * group, 4 * group + 4)))
                .toList();
        return new League(1L, groups, USER);
    }

    private League leagueOfTwo(int userRating, int opponentRating) {
        Squad user = squadOfRating(USER, userRating);
        Squad opponent = squadOfRating("T00", opponentRating);
        List<LeagueTeam> teams = List.of(user, opponent).stream()
                .map(squad -> new LeagueTeam(squad, TeamTier.MEDIUM))
                .toList();
        List<Fixture> firstRound = List.of(new Fixture(USER, "T00"));
        List<Fixture> secondRound = List.of(new Fixture("T00", USER));
        SeasonCalendar calendar = new SeasonCalendar(List.of(firstRound, secondRound));
        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        return new League(1L, List.of(group), USER);
    }

    private LeagueGroup groupOfFour(int index, List<Squad> squads) {
        List<LeagueTeam> teams = squads.stream()
                .map(squad -> new LeagueTeam(squad, TeamTier.MEDIUM))
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(squads.get(0).name(), squads.get(1).name(),
                squads.get(2).name(), squads.get(3).name());
        return new LeagueGroup("A", index, teams, calendar);
    }

    private Squad squadOfRating(String name, int rating) {
        PlayerAttributes attributes = new PlayerAttributes(rating, rating, rating, rating, rating, rating, rating,
                rating, rating);
        Player goalkeeper = new Player(name + " goalkeeper", Role.GOALKEEPER, Player.DEFAULT_AGE, attributes);
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(50));
        return new Squad(name, coach, List.of(goalkeeper));
    }
}
