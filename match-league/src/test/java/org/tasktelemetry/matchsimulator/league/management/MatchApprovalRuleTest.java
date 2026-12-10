package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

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
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class MatchApprovalRuleTest {

    private static final String USER = "Alpha";
    private static final String WEAKER = "Bravo";
    private static final String STRONGER = "Charlie";
    private static final String EQUAL = "Delta";

    private final ManagementProfile defaults = ManagementProfile.defaults();
    private final MatchApprovalRule rule = ruleWith(defaults.matchImpact());
    private final League league = league();

    @Test
    void aHomeWinAgainstAWeakerTeamIsWorthTwentySevenTenths() {
        MatchResult result = new MatchResult(1, USER, WEAKER, 1, 0);

        Optional<ApprovalChange> change = rule.ofLeagueMatch(league, result, USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.MATCH_WON, 27, List.of(WEAKER, "1", "0")));
    }

    @Test
    void anAwayWinAgainstAWeakerTeamIsWorthThirtySevenTenths() {
        MatchResult result = new MatchResult(1, WEAKER, USER, 0, 2);

        Optional<ApprovalChange> change = rule.ofLeagueMatch(league, result, USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.MATCH_WON, 37, List.of(WEAKER, "2", "0")));
    }

    @Test
    void aHomeDefeatAgainstAWeakerTeamCostsFiftyThreeTenths() {
        MatchResult result = new MatchResult(1, USER, WEAKER, 0, 1);

        Optional<ApprovalChange> change = rule.ofLeagueMatch(league, result, USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.MATCH_LOST, -53, List.of(WEAKER, "0", "1")));
    }

    @Test
    void anAwayDefeatAgainstAWeakerTeamCostsFortyThreeTenths() {
        MatchResult result = new MatchResult(1, WEAKER, USER, 3, 1);

        Optional<ApprovalChange> change = rule.ofLeagueMatch(league, result, USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.MATCH_LOST, -43, List.of(WEAKER, "1", "3")));
    }

    @Test
    void aHomeDrawCostsThirteenTenthsAndAnAwayDrawThree() {
        MatchResult homeDraw = new MatchResult(1, USER, WEAKER, 1, 1);
        MatchResult awayDraw = new MatchResult(1, WEAKER, USER, 0, 0);

        Optional<ApprovalChange> atHome = rule.ofLeagueMatch(league, homeDraw, USER);
        Optional<ApprovalChange> away = rule.ofLeagueMatch(league, awayDraw, USER);

        assertThat(atHome).contains(new ApprovalChange(ApprovalReason.MATCH_DRAWN, -13, List.of(WEAKER, "1", "1")));
        assertThat(away).contains(new ApprovalChange(ApprovalReason.MATCH_DRAWN, -3, List.of(WEAKER, "0", "0")));
    }

    @Test
    void aSurprisingWinIsWorthMoreThanAnExpectedOne() {
        MatchResult expectedWin = new MatchResult(1, USER, WEAKER, 1, 0);
        MatchResult surprisingWin = new MatchResult(1, USER, STRONGER, 1, 0);

        int expected = deltaOf(rule.ofLeagueMatch(league, expectedWin, USER));
        int surprising = deltaOf(rule.ofLeagueMatch(league, surprisingWin, USER));

        assertThat(surprising).isGreaterThan(expected);
    }

    @Test
    void anExpectedDefeatCostsLessThanASurprisingOne() {
        MatchResult expectedDefeat = new MatchResult(1, USER, STRONGER, 0, 1);
        MatchResult surprisingDefeat = new MatchResult(1, USER, WEAKER, 0, 1);

        int expected = deltaOf(rule.ofLeagueMatch(league, expectedDefeat, USER));
        int surprising = deltaOf(rule.ofLeagueMatch(league, surprisingDefeat, USER));

        assertThat(expected).isNegative();
        assertThat(Math.abs(expected)).isLessThan(Math.abs(surprising));
    }

    @Test
    void aChangeRoundedToZeroIsNotRecorded() {
        MatchImpactProfile tinyWeight = new MatchImpactProfile(1, 1, 4.0, 1.3);
        MatchApprovalRule tinyRule = ruleWith(tinyWeight);
        MatchResult result = new MatchResult(1, USER, WEAKER, 1, 0);

        Optional<ApprovalChange> change = tinyRule.ofLeagueMatch(league, result, USER);

        assertThat(change).isEmpty();
    }

    @Test
    void aMatchTheUserTeamDoesNotPlayIsRejected() {
        MatchResult result = new MatchResult(1, STRONGER, EQUAL, 1, 0);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> rule.ofLeagueMatch(league, result, USER))
                .withMessageContaining(USER);
    }

    @Test
    void aCupTieWonAtHomeUsesTheCupWeight() {
        CupTie tie = new CupTie(USER, WEAKER, 1, 0, 0, 0, USER, CupDecision.FULL_TIME);

        Optional<ApprovalChange> change = rule.ofCupTie(league, tie, USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.CUP_TIE_WON, 34, List.of(WEAKER)));
    }

    @Test
    void aCupTieLostAtHomeUsesTheCupWeight() {
        CupTie tie = new CupTie(USER, WEAKER, 0, 1, 0, 0, WEAKER, CupDecision.FULL_TIME);

        Optional<ApprovalChange> change = rule.ofCupTie(league, tie, USER);

        assertThat(change).contains(new ApprovalChange(ApprovalReason.CUP_TIE_LOST, -66, List.of(WEAKER)));
    }

    @Test
    void aCupTieWonAwayIsWorthMoreThanAtHome() {
        CupTie atHome = new CupTie(USER, WEAKER, 1, 0, 0, 0, USER, CupDecision.FULL_TIME);
        CupTie away = new CupTie(WEAKER, USER, 0, 1, 0, 0, USER, CupDecision.FULL_TIME);

        int homeDelta = deltaOf(rule.ofCupTie(league, atHome, USER));
        int awayDelta = deltaOf(rule.ofCupTie(league, away, USER));

        assertThat(awayDelta).isGreaterThan(homeDelta);
    }

    @Test
    void aCupWinAgainstAHigherSeriesTeamIsWorthMoreThanAgainstAnEqualOne() {
        CupTie againstStronger = new CupTie(USER, STRONGER, 1, 0, 0, 0, USER, CupDecision.FULL_TIME);
        CupTie againstEqual = new CupTie(USER, EQUAL, 1, 0, 0, 0, USER, CupDecision.FULL_TIME);

        int stronger = deltaOf(rule.ofCupTie(league, againstStronger, USER));
        int equal = deltaOf(rule.ofCupTie(league, againstEqual, USER));

        assertThat(stronger).isGreaterThan(equal);
    }

    @Test
    void aCupDefeatAgainstAHigherSeriesTeamCostsLessThanAgainstAnEqualOne() {
        CupTie againstStronger = new CupTie(USER, STRONGER, 0, 1, 0, 0, STRONGER, CupDecision.FULL_TIME);
        CupTie againstEqual = new CupTie(USER, EQUAL, 0, 1, 0, 0, EQUAL, CupDecision.FULL_TIME);

        int stronger = deltaOf(rule.ofCupTie(league, againstStronger, USER));
        int equal = deltaOf(rule.ofCupTie(league, againstEqual, USER));

        assertThat(Math.abs(stronger)).isLessThan(Math.abs(equal));
    }

    @Test
    void aCupChangeRoundedToZeroIsNotRecorded() {
        MatchImpactProfile tinyWeight = new MatchImpactProfile(80, 1, 4.0, 1.3);
        MatchApprovalRule tinyRule = ruleWith(tinyWeight);
        CupTie tie = new CupTie(USER, WEAKER, 1, 0, 0, 0, USER, CupDecision.FULL_TIME);

        Optional<ApprovalChange> change = tinyRule.ofCupTie(league, tie, USER);

        assertThat(change).isEmpty();
    }

    @Test
    void aCupTieTheUserTeamDoesNotPlayIsRejected() {
        CupTie tie = new CupTie(STRONGER, EQUAL, 1, 0, 0, 0, STRONGER, CupDecision.FULL_TIME);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> rule.ofCupTie(league, tie, USER))
                .withMessageContaining(USER);
    }

    @Test
    void theOutcomeOfALeagueMatchIsReadFromTheSideOfTheUserTeam() {
        MatchResult homeWin = new MatchResult(1, USER, WEAKER, 2, 1);
        MatchResult awayWin = new MatchResult(1, WEAKER, USER, 1, 2);
        MatchResult homeDefeat = new MatchResult(1, USER, WEAKER, 0, 1);
        MatchResult awayDefeat = new MatchResult(1, WEAKER, USER, 1, 0);
        MatchResult draw = new MatchResult(1, USER, WEAKER, 1, 1);

        assertThat(rule.outcomeOf(homeWin, USER)).isEqualTo(MatchOutcome.WON);
        assertThat(rule.outcomeOf(awayWin, USER)).isEqualTo(MatchOutcome.WON);
        assertThat(rule.outcomeOf(homeDefeat, USER)).isEqualTo(MatchOutcome.LOST);
        assertThat(rule.outcomeOf(awayDefeat, USER)).isEqualTo(MatchOutcome.LOST);
        assertThat(rule.outcomeOf(draw, USER)).isEqualTo(MatchOutcome.DRAWN);
    }

    @Test
    void theOutcomeOfACupTieFollowsTheWinnerAlsoOnPenalties() {
        CupTie wonOnPenalties = new CupTie(USER, WEAKER, 1, 1, 4, 3, USER, CupDecision.PENALTIES);
        CupTie lostOnPenalties = new CupTie(WEAKER, USER, 0, 0, 5, 4, WEAKER, CupDecision.PENALTIES);
        CupTie wonInPlay = new CupTie(WEAKER, USER, 0, 2, 0, 0, USER, CupDecision.FULL_TIME);
        CupTie lostInExtraTime = new CupTie(USER, WEAKER, 0, 1, 0, 0, WEAKER, CupDecision.EXTRA_TIME);

        assertThat(rule.outcomeOf(wonOnPenalties, USER)).isEqualTo(MatchOutcome.WON);
        assertThat(rule.outcomeOf(lostOnPenalties, USER)).isEqualTo(MatchOutcome.LOST);
        assertThat(rule.outcomeOf(wonInPlay, USER)).isEqualTo(MatchOutcome.WON);
        assertThat(rule.outcomeOf(lostInExtraTime, USER)).isEqualTo(MatchOutcome.LOST);
    }

    @Test
    void aCupTieWonOnPenaltiesCountsAsAWin() {
        CupTie tie = new CupTie(USER, WEAKER, 1, 1, 4, 3, USER, CupDecision.PENALTIES);

        Optional<ApprovalChange> change = rule.ofCupTie(league, tie, USER);

        ApprovalReason reason = change.orElseThrow().reason();
        assertThat(reason).isEqualTo(ApprovalReason.CUP_TIE_WON);
    }

    private int deltaOf(Optional<ApprovalChange> change) {
        return change.orElseThrow().deltaTenths();
    }

    private MatchApprovalRule ruleWith(MatchImpactProfile profile) {
        ExpectedResultModel model = new ExpectedResultModel(profile);
        return new MatchApprovalRule(new SquadStrengthMeter(), model, profile);
    }

    private League league() {
        Squad user = squadOfRating(USER, 64);
        Squad weaker = squadOfRating(WEAKER, 58);
        Squad stronger = squadOfRating(STRONGER, 80);
        Squad equal = squadOfRating(EQUAL, 64);
        List<LeagueTeam> teams = List.of(user, weaker, stronger, equal).stream()
                .map(squad -> new LeagueTeam(squad, TeamTier.MEDIUM))
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(USER, WEAKER, STRONGER, EQUAL);
        LeagueGroup group = new LeagueGroup("A", 1, teams, calendar);
        return new League(1L, List.of(group), USER);
    }

    private Squad squadOfRating(String name, int rating) {
        PlayerAttributes attributes = new PlayerAttributes(rating, rating, rating, rating, rating, rating, rating,
                rating, rating);
        Player goalkeeper = new Player(name + " goalkeeper", Role.GOALKEEPER, Player.DEFAULT_AGE, attributes);
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(50));
        return new Squad(name, coach, List.of(goalkeeper));
    }
}
