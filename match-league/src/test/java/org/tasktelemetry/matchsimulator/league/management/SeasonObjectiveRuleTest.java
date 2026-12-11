package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class SeasonObjectiveRuleTest {

    private static final int DEFAULT_MARGIN = 2;

    private final StandingsImpactProfile defaultProfile = ManagementProfile.defaults().standingsImpact();
    private final SeasonObjectiveRule rule = SeasonObjectiveRule.standard();

    @Test
    void theStrongestTeamOfTheGroupExpectsTheFirstPositionAndTargetsTheMarginPlusOne() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        SeasonObjective objective = rule.objectiveOf(league, "A-1-70");

        assertThat(objective).isEqualTo(new SeasonObjective(1, 3, 4));
    }

    @Test
    void theTargetIsTheExpectedPositionPlusTheMargin() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));
        SeasonObjectiveRule oneMargin = ruleWithMargin(1);

        SeasonObjective objective = oneMargin.objectiveOf(league, "A-1-60");

        assertThat(objective).isEqualTo(new SeasonObjective(2, 3, 4));
    }

    @Test
    void aTargetBeyondTheGroupIsCutToTheGroupSize() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        SeasonObjective nearTheBottom = rule.objectiveOf(league, "A-1-50");
        SeasonObjective atTheBottom = rule.objectiveOf(league, "A-1-40");

        assertThat(nearTheBottom).isEqualTo(new SeasonObjective(3, 4, 4));
        assertThat(atTheBottom).isEqualTo(new SeasonObjective(4, 4, 4));
    }

    @Test
    void aMarginOfZeroMakesTheTargetTheExpectedPosition() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));
        SeasonObjectiveRule noMargin = ruleWithMargin(0);

        SeasonObjective objective = noMargin.objectiveOf(league, "A-1-60");

        assertThat(objective).isEqualTo(new SeasonObjective(2, 2, 4));
    }

    @Test
    void theMarginOfTheProfileDecidesTheTarget() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        int targetWithDefaultMargin = rule.objectiveOf(league, "A-1-70").targetPosition();
        int targetWithOneMargin = ruleWithMargin(1).objectiveOf(league, "A-1-70").targetPosition();

        assertThat(targetWithDefaultMargin).isEqualTo(1 + DEFAULT_MARGIN);
        assertThat(targetWithOneMargin).isEqualTo(2);
    }

    @Test
    void theSameLeagueGivesTheSameAnswerEveryTime() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        SeasonObjective first = rule.objectiveOf(league, "A-1-60");
        SeasonObjective second = rule.objectiveOf(league, "A-1-60");

        assertThat(second).isEqualTo(first);
    }

    @Test
    void inALeagueWithThreeSeriesTheObjectiveIsComputedInTheGroupOfTheTeam() {
        LeagueGroup top = groupOfRatings("A", 1, 90, 85, 80, 75);
        LeagueGroup middle = groupOfRatings("B", 1, 60, 55, 50, 45);
        LeagueGroup bottom = groupOfRatings("C", 1, 30, 25, 20, 15);
        League league = leagueOf(top, middle, bottom);

        SeasonObjective inTheMiddle = rule.objectiveOf(league, "B-1-55");
        SeasonObjective inTheBottom = rule.objectiveOf(league, "C-1-30");

        assertThat(inTheMiddle).isEqualTo(new SeasonObjective(2, 4, 4));
        assertThat(inTheBottom).isEqualTo(new SeasonObjective(1, 3, 4));
    }

    @Test
    void anUnknownTeamIsRejected() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        assertThatIllegalArgumentException()
                .isThrownBy(() -> rule.objectiveOf(league, "Nobody"))
                .withMessageContaining("Nobody");
    }

    @Test
    void missingArgumentsAreRejected() {
        League league = leagueOf(groupOfRatings("A", 1, 70, 60, 50, 40));

        assertThatNullPointerException().isThrownBy(() -> rule.objectiveOf(null, "A-1-70"));
        assertThatNullPointerException().isThrownBy(() -> rule.objectiveOf(league, null));
    }

    private SeasonObjectiveRule ruleWithMargin(int margin) {
        StandingsImpactProfile withMargin = new StandingsImpactProfile(defaultProfile.roundsBeforeJudging(),
                defaultProfile.roundsToFullInfluence(), margin, defaultProfile.missedPaceTenths(),
                defaultProfile.reachedPaceTenths());
        return new SeasonObjectiveRule(ExpectedPositionRanker.standard(), withMargin);
    }

    private League leagueOf(LeagueGroup... groups) {
        return new League(1L, List.of(groups), null);
    }

    private LeagueGroup groupOfRatings(String division, int index, int first, int second, int third, int fourth) {
        String prefix = division + "-" + index + "-";
        return groupOf(division, index, squadOfRating(prefix + first, first), squadOfRating(prefix + second, second),
                squadOfRating(prefix + third, third), squadOfRating(prefix + fourth, fourth));
    }

    private LeagueGroup groupOf(String division, int index, Squad a, Squad b, Squad c, Squad d) {
        List<LeagueTeam> teams = List.of(a, b, c, d).stream()
                .map(squad -> new LeagueTeam(squad, TeamTier.MEDIUM))
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(a.name(), b.name(), c.name(), d.name());
        return new LeagueGroup(division, index, teams, calendar);
    }

    private Squad squadOfRating(String name, int rating) {
        PlayerAttributes attributes = new PlayerAttributes(rating, rating, rating, rating, rating, rating, rating,
                rating, rating);
        Player goalkeeper = new Player(name + " goalkeeper", Role.GOALKEEPER, Player.DEFAULT_AGE, attributes);
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(50));
        return new Squad(name, coach, List.of(goalkeeper));
    }
}
