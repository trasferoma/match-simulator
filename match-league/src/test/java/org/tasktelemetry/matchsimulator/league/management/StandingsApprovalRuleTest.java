package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.transition.MovementProfile;

class StandingsApprovalRuleTest {

    private static final String STRONGEST = "Alpha";
    private static final String SECOND = "Bravo";
    private static final String THIRD = "Charlie";
    private static final String WEAKEST = "Delta";
    private static final int ROUNDS_BEFORE_JUDGING = 2;
    private static final int ROUNDS_TO_FULL_INFLUENCE = 3;
    private static final int MARGIN = 1;

    private final StandingsImpactProfile profile = new StandingsImpactProfile(ROUNDS_BEFORE_JUDGING,
            ROUNDS_TO_FULL_INFLUENCE, MARGIN, -10, 3);
    private final StandingsApprovalRule rule = ruleWith(profile);

    @Test
    void nothingIsJudgedUntilTheLastRoundBeforeJudgingIsClosed() {
        List<String> tableBestFirst = List.of(SECOND, THIRD, WEAKEST, STRONGEST);
        Season none = seasonAfter(0, STRONGEST, tableBestFirst);
        Season two = seasonAfter(2, STRONGEST, tableBestFirst);

        assertThat(rule.ofStandings(none, STRONGEST)).isEmpty();
        assertThat(rule.ofStandings(two, STRONGEST)).isEmpty();
    }

    @Test
    void theFirstJudgedRoundCountsForOneStepOfTheRamp() {
        Season season = seasonAfter(3, STRONGEST, List.of(SECOND, THIRD, WEAKEST, STRONGEST));

        Optional<ApprovalChange> change = rule.ofStandings(season, STRONGEST);

        assertThat(deltaOf(change)).isEqualTo(-3);
    }

    @Test
    void theInfluenceGrowsWithTheRoundsOfTheRampAndThenStops() {
        List<String> tableBestFirst = List.of(SECOND, THIRD, WEAKEST, STRONGEST);

        Optional<ApprovalChange> afterThree = rule.ofStandings(seasonAfter(3, STRONGEST, tableBestFirst), STRONGEST);
        Optional<ApprovalChange> afterFour = rule.ofStandings(seasonAfter(4, STRONGEST, tableBestFirst), STRONGEST);
        Optional<ApprovalChange> afterFive = rule.ofStandings(seasonAfter(5, STRONGEST, tableBestFirst), STRONGEST);
        Optional<ApprovalChange> afterSix = rule.ofStandings(seasonAfter(6, STRONGEST, tableBestFirst), STRONGEST);

        assertThat(deltaOf(afterThree)).isEqualTo(-3);
        assertThat(deltaOf(afterFour)).isEqualTo(-7);
        assertThat(deltaOf(afterFive)).isEqualTo(-10);
        assertThat(deltaOf(afterSix)).isEqualTo(-10);
    }

    @Test
    void missingTheTargetIsNegativeWithTheCurrentPositionAndTheTarget() {
        Season season = seasonAfter(5, STRONGEST, List.of(SECOND, THIRD, WEAKEST, STRONGEST));

        Optional<ApprovalChange> change = rule.ofStandings(season, STRONGEST);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.STANDINGS_BELOW_TARGET, -10,
                List.of("4", "2")));
    }

    @Test
    void reachingTheTargetIsSmallAndPositive() {
        Season season = seasonAfter(5, STRONGEST, List.of(STRONGEST, SECOND, THIRD, WEAKEST));

        Optional<ApprovalChange> change = rule.ofStandings(season, STRONGEST);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.STANDINGS_ON_TARGET, 3, List.of("1", "2")));
    }

    @Test
    void thePositionExactlyOnTheTargetIsReached() {
        Season season = seasonAfter(5, STRONGEST, List.of(SECOND, STRONGEST, THIRD, WEAKEST));

        Optional<ApprovalChange> change = rule.ofStandings(season, STRONGEST);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.STANDINGS_ON_TARGET, 3, List.of("2", "2")));
    }

    @Test
    void theFirstPositionBeyondTheTargetIsMissed() {
        Season season = seasonAfter(5, STRONGEST, List.of(SECOND, THIRD, STRONGEST, WEAKEST));

        Optional<ApprovalChange> change = rule.ofStandings(season, STRONGEST);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.STANDINGS_BELOW_TARGET, -10,
                List.of("3", "2")));
    }

    @Test
    void aTeamAheadOfItsExpectationsIsJudgedLikeOneThatReachedTheTarget() {
        Season season = seasonAfter(5, WEAKEST, List.of(WEAKEST, STRONGEST, SECOND, THIRD));

        Optional<ApprovalChange> change = rule.ofStandings(season, WEAKEST);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.STANDINGS_ON_TARGET, 3, List.of("1", "4")));
    }

    @Test
    void aTargetAsWideAsTheGroupIsAlwaysReached() {
        Season season = seasonAfter(5, WEAKEST, List.of(SECOND, THIRD, STRONGEST, WEAKEST));

        Optional<ApprovalChange> change = rule.ofStandings(season, WEAKEST);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.STANDINGS_ON_TARGET, 3, List.of("4", "4")));
    }

    @Test
    void aWiderMarginMakesAMissedTargetReached() {
        StandingsImpactProfile wideMargin = new StandingsImpactProfile(ROUNDS_BEFORE_JUDGING,
                ROUNDS_TO_FULL_INFLUENCE, 3, -10, 3);
        StandingsApprovalRule wideRule = ruleWith(wideMargin);
        Season season = seasonAfter(5, STRONGEST, List.of(SECOND, THIRD, STRONGEST, WEAKEST));

        Optional<ApprovalChange> change = wideRule.ofStandings(season, STRONGEST);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.STANDINGS_ON_TARGET, 3, List.of("3", "4")));
    }

    @Test
    void aChangeRoundedToZeroIsNotRecorded() {
        StandingsImpactProfile tinyPace = new StandingsImpactProfile(ROUNDS_BEFORE_JUDGING,
                ROUNDS_TO_FULL_INFLUENCE, MARGIN, -10, 1);
        StandingsApprovalRule tinyRule = ruleWith(tinyPace);
        Season season = seasonAfter(3, STRONGEST, List.of(STRONGEST, SECOND, THIRD, WEAKEST));

        Optional<ApprovalChange> change = tinyRule.ofStandings(season, STRONGEST);

        assertThat(change).isEmpty();
    }

    @Test
    void aTeamOutsideTheLeagueIsRejected() {
        Season season = seasonAfter(5, STRONGEST, List.of(STRONGEST, SECOND, THIRD, WEAKEST));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> rule.ofStandings(season, "Nobody"))
                .withMessageContaining("Nobody");
    }

    private int deltaOf(Optional<ApprovalChange> change) {
        return change.orElseThrow().deltaTenths();
    }

    private StandingsApprovalRule ruleWith(StandingsImpactProfile standingsProfile) {
        SeasonObjectiveRule objectiveRule = new SeasonObjectiveRule(ExpectedPositionRanker.standard(),
                standingsProfile, MovementProfile.defaults());
        return new StandingsApprovalRule(objectiveRule, new StandingsCalculator(), standingsProfile);
    }

    private Season seasonAfter(int closedRounds, String userTeam, List<String> tableBestFirst) {
        League league = league(userTeam);
        SeasonCalendar calendar = league.groups().getFirst().calendar();
        List<List<MatchResult>> rounds = new ArrayList<>();
        for (int round = 1; round <= closedRounds; round++) {
            List<Fixture> fixtures = calendar.fixturesOf(round);
            rounds.add(resultsOf(round, fixtures, tableBestFirst));
        }
        return new Season(league, rounds);
    }

    private List<MatchResult> resultsOf(int round, List<Fixture> fixtures, List<String> tableBestFirst) {
        return fixtures.stream()
                .map(fixture -> resultOf(round, fixture, tableBestFirst))
                .toList();
    }

    private MatchResult resultOf(int round, Fixture fixture, List<String> tableBestFirst) {
        int homeRank = tableBestFirst.indexOf(fixture.home());
        int awayRank = tableBestFirst.indexOf(fixture.away());
        boolean homeIsBetter = homeRank < awayRank;
        int homeGoals = homeIsBetter ? 1 : 0;
        int awayGoals = homeIsBetter ? 0 : 1;
        return new MatchResult(round, fixture.home(), fixture.away(), homeGoals, awayGoals);
    }

    private League league(String userTeam) {
        List<Squad> squads = List.of(squadOfRating(STRONGEST, 70), squadOfRating(SECOND, 60),
                squadOfRating(THIRD, 50), squadOfRating(WEAKEST, 40));
        List<LeagueTeam> teams = squads.stream()
                .map(squad -> new LeagueTeam(squad, TeamTier.MEDIUM))
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(STRONGEST, SECOND, THIRD, WEAKEST);
        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        return new League(1L, List.of(group), userTeam);
    }

    private Squad squadOfRating(String name, int rating) {
        PlayerAttributes attributes = new PlayerAttributes(rating, rating, rating, rating, rating, rating, rating,
                rating, rating);
        Player goalkeeper = new Player(name + " goalkeeper", Role.GOALKEEPER, Player.DEFAULT_AGE, attributes);
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(50));
        return new Squad(name, coach, List.of(goalkeeper));
    }
}
