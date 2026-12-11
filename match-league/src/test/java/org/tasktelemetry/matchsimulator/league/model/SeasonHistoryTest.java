package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;

class SeasonHistoryTest {

    @Test
    void everyExistingConstructorAndStartedStartWithAnEmptyHistory() {
        League league = league();
        ManagementApproval opening = ManagementApproval.opening();

        assertThat(new Season(league).history()).isEqualTo(SeasonHistory.empty());
        assertThat(new Season(league, List.of()).history()).isEqualTo(SeasonHistory.empty());
        assertThat(new Season(league, List.of(), Absences.none()).history()).isEqualTo(SeasonHistory.empty());
        assertThat(new Season(league, List.of(), Absences.none(), Cup.none()).history())
                .isEqualTo(SeasonHistory.empty());
        assertThat(new Season(league, List.of(), Absences.none(), Cup.none(), 2, RatingLedger.EMPTY).history())
                .isEqualTo(SeasonHistory.empty());
        assertThat(Season.started(league).history()).isEqualTo(SeasonHistory.empty());
        assertThat(Season.started(league, 3).history()).isEqualTo(SeasonHistory.empty());
        assertThat(Season.started(league, 3, opening).history()).isEqualTo(SeasonHistory.empty());
    }

    @Test
    void startedWithAHistoryCarriesItAndTheRestIsAsInTheOtherStarted() {
        League league = league().withUserTeam("a1");
        ManagementApproval approval = ManagementApproval.opening().withStreaks(0, 3);
        SeasonHistory history = SeasonHistory.of(List.of(record(1, "a1"), record(2, "a2")));

        Season given = Season.started(league, 3, approval, history);
        Season plain = Season.started(league, 3, approval);

        assertThat(given.history()).isEqualTo(history);
        assertThat(given.seasonNumber()).isEqualTo(plain.seasonNumber());
        assertThat(given.managementApproval()).isEqualTo(plain.managementApproval());
        assertThat(given.cup()).isEqualTo(plain.cup());
        assertThat(given.absences()).isEqualTo(plain.absences());
        assertThat(given.ratings()).isEqualTo(plain.ratings());
        assertThat(given.closedRoundCount()).isZero();
    }

    @Test
    void startedWithAHistoryRefusesARecordFromTheSameOrALaterSeason() {
        League league = league();
        ManagementApproval approval = ManagementApproval.opening();
        SeasonHistory sameSeason = SeasonHistory.of(List.of(record(3, "a1")));

        assertThatThrownBy(() -> Season.started(league, 3, approval, sameSeason))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("history record of season 3 must come before the season that carries it (3)");
    }

    @Test
    void recordingAHistoryReplacesTheCurrentOne() {
        Season season = Season.started(league(), 4);
        season.recordHistory(SeasonHistory.of(List.of(record(1, "a1"))));
        SeasonHistory replacement = SeasonHistory.of(List.of(record(2, "a2"), record(3, "a3")));

        season.recordHistory(replacement);

        assertThat(season.history()).isEqualTo(replacement);
    }

    @Test
    void recordHistoryRefusesARecordFromTheSameOrALaterSeasonAndKeepsTheCurrentHistory() {
        Season season = Season.started(league(), 3);
        SeasonHistory current = SeasonHistory.of(List.of(record(1, "a1")));
        season.recordHistory(current);
        SeasonHistory later = SeasonHistory.of(List.of(record(2, "a1"), record(4, "a1")));

        assertThatThrownBy(() -> season.recordHistory(later))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("history record of season 4 must come before the season that carries it (3)");

        assertThat(season.history()).isEqualTo(current);
    }

    @Test
    void recordHistoryRefusesRatingsOfAnUnknownTeamNamingTeamAndRecord() {
        Season season = Season.started(league(), 3);
        SeasonHistory unknownTeam = SeasonHistory.of(List.of(record(1, "ghost")));

        assertThatThrownBy(() -> season.recordHistory(unknownTeam))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("history record of season 1 has ratings of an unknown team: ghost");

        assertThat(season.history().isEmpty()).isTrue();
    }

    @Test
    void recordHistoryRefusesAnOutcomeWhenTheLeagueHasNoUserTeam() {
        Season withoutUserTeam = Season.started(league(), 3);
        Season withUserTeam = Season.started(league().withUserTeam("a1"), 3);
        SeasonHistory withOutcome = SeasonHistory.of(List.of(recordWithOutcome(1)));

        assertThatThrownBy(() -> withoutUserTeam.recordHistory(withOutcome))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("history record of season 1 has an outcome of the user team but the season league"
                        + " has no user team");

        withUserTeam.recordHistory(withOutcome);
        assertThat(withUserTeam.history()).isEqualTo(withOutcome);
    }

    @Test
    void recordHistoryAcceptsARatedPlayerWhoIsNoLongerInTheRoster() {
        Season season = Season.started(league(), 3);
        SeasonHistory retiredPlayer = SeasonHistory.of(List.of(record(1, "a1")));

        season.recordHistory(retiredPlayer);

        assertThat(season.history()).isEqualTo(retiredPlayer);
    }

    @Test
    void recordHistoryRefusesAScorerPodiumOfAnUnknownTeam() {
        Season season = Season.started(league(), 3);
        ScorerRow ghostScorer = new ScorerRow(1, new PlayerKey("ghost", "striker"), 5, 900, 10);
        SeasonHistory unknownTeam = SeasonHistory.of(List.of(recordWithPodium(1, scorersPodium(ghostScorer))));

        assertThatThrownBy(() -> season.recordHistory(unknownTeam))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("history record of season 1 has a podium of an unknown team: ghost");

        assertThat(season.history().isEmpty()).isTrue();
    }

    @Test
    void recordHistoryRefusesAGoalkeeperPodiumOfAnUnknownTeam() {
        Season season = Season.started(league(), 3);
        GoalkeeperRow ghostKeeper = new GoalkeeperRow(1, new PlayerKey("ghost", "keeper"), 4, 900, 40, 10);
        GroupPodium groupPodium = new GroupPodium("A", 1, List.of(), List.of(ghostKeeper));
        SeasonRecord record = recordWithPodium(1, new SeasonPodiums(List.of(groupPodium)));

        assertThatThrownBy(() -> season.recordHistory(SeasonHistory.of(List.of(record))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("history record of season 1 has a podium of an unknown team: ghost");
    }

    @Test
    void recordHistoryAcceptsAPodiumOfKnownTeamsWithoutCheckingTheirGroupAgainstTheCurrentLeague() {
        Season season = Season.started(league(), 3);
        ScorerRow scorer = new ScorerRow(1, new PlayerKey("b2", "retired player"), 5, 900, 10);
        GroupPodium otherGroup = new GroupPodium("Z", 9, List.of(scorer), List.of());
        SeasonHistory history = SeasonHistory.of(
                List.of(recordWithPodium(1, new SeasonPodiums(List.of(otherGroup)))));

        season.recordHistory(history);

        assertThat(season.history()).isEqualTo(history);
    }

    @Test
    void aMissingHistoryIsRejected() {
        Season season = Season.started(league(), 3);
        ManagementApproval approval = ManagementApproval.opening();
        League league = league();

        assertThatNullPointerException()
                .isThrownBy(() -> season.recordHistory(null))
                .withMessage("season history must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> Season.started(league, 3, approval, null))
                .withMessage("season history must not be null");
    }

    @Test
    void closingARoundChangesNothingInTheHistory() {
        Season season = Season.started(league(), 3);
        SeasonHistory history = SeasonHistory.of(List.of(record(1, "a1")));
        season.recordHistory(history);

        season.closeRound(resultsOfRound(1));

        assertThat(season.history()).isEqualTo(history);
    }

    private static SeasonRecord record(int seasonNumber, String teamName) {
        Map<PlayerKey, SeasonPerformance> entries = new LinkedHashMap<>();
        entries.put(new PlayerKey(teamName, "retired player"), new SeasonPerformance(1, 90, 90 * 60));
        RatingLedger ratings = RatingLedger.of(entries);
        return new SeasonRecord(seasonNumber, ratings, Optional.empty());
    }

    private static SeasonPodiums scorersPodium(ScorerRow scorer) {
        GroupPodium groupPodium = new GroupPodium("A", 1, List.of(scorer), List.of());
        return new SeasonPodiums(List.of(groupPodium));
    }

    private static SeasonRecord recordWithPodium(int seasonNumber, SeasonPodiums podiums) {
        return new SeasonRecord(seasonNumber, RatingLedger.EMPTY, Optional.empty(), podiums);
    }

    private static SeasonRecord recordWithOutcome(int seasonNumber) {
        CupSummary noCup = new CupSummary(CupResultKind.NOT_IN_CUP, 0, 0);
        UserSeasonOutcome outcome = new UserSeasonOutcome("B", 4, noCup);
        return new SeasonRecord(seasonNumber, RatingLedger.EMPTY, Optional.of(outcome));
    }

    private League league() {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), null);
    }

    private List<MatchResult> resultsOfRound(int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league().groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }
}
