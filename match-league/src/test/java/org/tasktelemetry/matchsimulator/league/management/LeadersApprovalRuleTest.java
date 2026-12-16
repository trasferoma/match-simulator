package org.tasktelemetry.matchsimulator.league.management;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.management.ManagementSeasons.ECHO;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class LeadersApprovalRuleTest {

    private static final String DIVISION = "A";

    private final LeadersApprovalRule rule = new LeadersApprovalRule(ManagementProfile.defaults().leadersImpact());
    private final League league = ManagementSeasons.singleSeriesLeague(ALPHA);
    private final League leagueOfAllTheTeams = ManagementSeasons.oneSeriesOfTwoGroupsLeague(ALPHA);

    @Test
    void theWinnerGetsTwentyTheSecondTenAndTheThirdFiveTenths() {
        GroupPodium podium = podiumWith(
                List.of(scorer(1, ALPHA, "Rossi", 18), scorer(2, ALPHA, "Bianchi", 12),
                        scorer(3, ALPHA, "Verdi", 9)),
                List.of());

        List<ApprovalChange> changes = rule.ofSeasonEnd(podiumsOf(podium), league, ALPHA);

        assertThat(changes).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.SCORERS_WINNER, ApprovalReason.SCORERS_PODIUM,
                        ApprovalReason.SCORERS_PODIUM);
        assertThat(changes).extracting(ApprovalChange::deltaTenths).containsExactly(20, 10, 5);
    }

    @Test
    void theGoalkeepersGetTheSameBonusesWithTheirOwnReasons() {
        GroupPodium podium = podiumWith(
                List.of(),
                List.of(goalkeeper(1, ALPHA, "Neri", 72), goalkeeper(2, ALPHA, "Gialli", 105),
                        goalkeeper(3, ALPHA, "Blu", 130)));

        List<ApprovalChange> changes = rule.ofSeasonEnd(podiumsOf(podium), league, ALPHA);

        assertThat(changes).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.GOALKEEPERS_WINNER, ApprovalReason.GOALKEEPERS_PODIUM,
                        ApprovalReason.GOALKEEPERS_PODIUM);
        assertThat(changes).extracting(ApprovalChange::deltaTenths).containsExactly(20, 10, 5);
    }

    @Test
    void onlyThePlayersOfTheUserTeamGetABonus() {
        GroupPodium podium = podiumWith(
                List.of(scorer(1, BRAVO, "Rossi", 18), scorer(2, ALPHA, "Bianchi", 12),
                        scorer(3, BRAVO, "Verdi", 9)),
                List.of(goalkeeper(1, BRAVO, "Neri", 72)));

        List<ApprovalChange> changes = rule.ofSeasonEnd(podiumsOf(podium), league, ALPHA);

        assertThat(changes).containsExactly(
                new ApprovalChange(ApprovalReason.SCORERS_PODIUM, 10, List.of("Bianchi", "2", "12")));
    }

    @Test
    void severalPlayersOfTheUserTeamOnTheSamePodiumEachGetTheirBonus() {
        GroupPodium podium = podiumWith(
                List.of(scorer(1, ALPHA, "Rossi", 18), scorer(2, BRAVO, "Bianchi", 12),
                        scorer(3, ALPHA, "Verdi", 9)),
                List.of());

        List<ApprovalChange> changes = rule.ofSeasonEnd(podiumsOf(podium), league, ALPHA);

        assertThat(changes).extracting(ApprovalChange::deltaTenths).containsExactly(20, 5);
        assertThat(changes).extracting(change -> change.arguments().get(0)).containsExactly("Rossi", "Verdi");
    }

    @Test
    void theScorersComeBeforeTheGoalkeepersEachByPosition() {
        GroupPodium podium = podiumWith(
                List.of(scorer(1, ALPHA, "Rossi", 18), scorer(2, ALPHA, "Bianchi", 12)),
                List.of(goalkeeper(1, ALPHA, "Neri", 72), goalkeeper(2, ALPHA, "Gialli", 105)));

        List<ApprovalChange> changes = rule.ofSeasonEnd(podiumsOf(podium), league, ALPHA);

        assertThat(changes).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.SCORERS_WINNER, ApprovalReason.SCORERS_PODIUM,
                        ApprovalReason.GOALKEEPERS_WINNER, ApprovalReason.GOALKEEPERS_PODIUM);
    }

    @Test
    void theArgumentsAreTheNameThePositionAndTheValueOfTheRanking() {
        GroupPodium podium = podiumWith(
                List.of(scorer(1, ALPHA, "Rossi", 18)),
                List.of(goalkeeper(1, BRAVO, "Gialli", 72), goalkeeper(2, ALPHA, "Neri", 105)));

        List<ApprovalChange> changes = rule.ofSeasonEnd(podiumsOf(podium), league, ALPHA);

        assertThat(changes.get(0).arguments()).containsExactly("Rossi", "1", "18");
        assertThat(changes.get(1).arguments()).containsExactly("Neri", "2", "105");
    }

    @Test
    void aPodiumWithoutPlayersOfTheUserTeamGivesNothing() {
        GroupPodium podium = podiumWith(
                List.of(scorer(1, BRAVO, "Rossi", 18)),
                List.of(goalkeeper(1, BRAVO, "Neri", 72)));

        assertThat(rule.ofSeasonEnd(podiumsOf(podium), league, ALPHA)).isEmpty();
    }

    @Test
    void anEmptyPodiumAndNoPodiumAtAllGiveNothing() {
        GroupPodium empty = podiumWith(List.of(), List.of());

        assertThat(rule.ofSeasonEnd(podiumsOf(empty), league, ALPHA)).isEmpty();
        assertThat(rule.ofSeasonEnd(SeasonPodiums.none(), league, ALPHA)).isEmpty();
    }

    @Test
    void onlyThePodiumOfTheGroupOfTheUserTeamCounts() {
        League twoGroups = ManagementSeasons.oneSeriesOfTwoGroupsLeague(ALPHA);
        GroupPodium ofTheUserGroup = podiumWith(List.of(scorer(1, ALPHA, "Rossi", 18)), List.of());
        GroupPodium ofTheOtherGroup = new GroupPodium(DIVISION, 2,
                List.of(scorer(1, ECHO, "Bianchi", 20)), List.of(goalkeeper(1, ECHO, "Neri", 50)));
        SeasonPodiums podiums = new SeasonPodiums(List.of(ofTheUserGroup, ofTheOtherGroup));

        List<ApprovalChange> changes = rule.ofSeasonEnd(podiums, twoGroups, ALPHA);

        assertThat(changes).extracting(change -> change.arguments().get(0)).containsExactly("Rossi");
    }

    @Test
    void aPositionBeyondTheBonusesOfTheProfileGetsNothing() {
        LeadersImpactProfile shortProfile = new LeadersImpactProfile(List.of(30), List.of(40));
        LeadersApprovalRule shortRule = new LeadersApprovalRule(shortProfile);
        GroupPodium podium = podiumWith(
                List.of(scorer(1, ALPHA, "Rossi", 18), scorer(2, ALPHA, "Bianchi", 12)),
                List.of(goalkeeper(1, ALPHA, "Neri", 72), goalkeeper(2, ALPHA, "Gialli", 105)));

        List<ApprovalChange> changes = shortRule.ofSeasonEnd(podiumsOf(podium), league, ALPHA);

        assertThat(changes).extracting(ApprovalChange::reason)
                .containsExactly(ApprovalReason.SCORERS_WINNER, ApprovalReason.GOALKEEPERS_WINNER);
        assertThat(changes).extracting(ApprovalChange::deltaTenths).containsExactly(30, 40);
    }

    @Test
    void anUnknownUserTeamIsRejected() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> rule.ofSeasonEnd(SeasonPodiums.none(), league, "Nowhere"))
                .withMessageContaining("Nowhere");
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> rule.ofSeasonEnd(null, league, ALPHA));
        assertThatNullPointerException().isThrownBy(() -> rule.ofSeasonEnd(SeasonPodiums.none(), null, ALPHA));
        assertThatNullPointerException().isThrownBy(() -> rule.ofSeasonEnd(SeasonPodiums.none(), league, null));
        assertThatNullPointerException().isThrownBy(() -> new LeadersApprovalRule(null));
    }

    private static SeasonPodiums podiumsOf(GroupPodium podium) {
        return new SeasonPodiums(List.of(podium));
    }

    private static GroupPodium podiumWith(List<ScorerRow> scorers, List<GoalkeeperRow> goalkeepers) {
        return new GroupPodium(DIVISION, 1, scorers, goalkeepers);
    }

    private ScorerRow scorer(int position, String team, String player, int goals) {
        PlayerId id = rosterPlayerOf(team);
        return new ScorerRow(position, id, new PlayerKey(team, player), goals, 540, 6);
    }

    private GoalkeeperRow goalkeeper(int position, String team, String player, int concededPer90) {
        PlayerId id = rosterPlayerOf(team);
        return new GoalkeeperRow(position, id, new PlayerKey(team, player), 5, 540, concededPer90, 6);
    }

    private PlayerId rosterPlayerOf(String team) {
        List<PlayerId> ids = leagueOfAllTheTeams.teamNamed(team).playerIds();
        return ids.getFirst();
    }
}
