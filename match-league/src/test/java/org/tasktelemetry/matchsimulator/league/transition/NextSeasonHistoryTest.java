package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.history.SeasonHistory;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

class NextSeasonHistoryTest {

    private static final int SEASONS = 3;

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final NextSeasonStarter starter = NextSeasonStarter.standard();
    private final SeasonArchiver archiver = SeasonArchiver.standard();

    @Test
    void theNextSeasonCarriesTheFinishedOneInItsHistoryAndTheFinishedSeasonDoesNotChange() {
        Season finished = simulatedSeasonWithTheUser();
        SeasonRecord expected = archiver.archive(finished);
        RatingLedger ratingsBefore = finished.ratings();

        Season next = starter.startNextSeason(finished);

        assertThat(next.history().records()).containsExactly(expected);
        assertThat(next.ratings().entries()).isEmpty();
        assertThat(finished.history()).isEqualTo(SeasonHistory.empty());
        assertThat(finished.ratings()).isEqualTo(ratingsBefore);
    }

    @Test
    void afterThePassageTheHistoryHasThePodiumsOfTheFinishedSeasonAndTheNewRegistryIsEmpty() {
        Season finished = simulatedSeasonWithTheUser();
        SeasonPodiums expected = PodiumSelector.standard()
                .select(finished.league(), finished.tallies(), finished.closedRoundCount());

        Season next = starter.startNextSeason(finished);

        SeasonRecord record = next.history().records().getFirst();
        assertThat(record.podiums()).isEqualTo(expected);
        assertThat(record.podiums().groups()).isNotEmpty();
        assertThat(next.tallies().entries()).isEmpty();
    }

    @Test
    void twoPassagesInARowGiveTwoRecordsInOrder() {
        Season first = simulatedSeasonWithTheUser();
        Season second = starter.startNextSeason(first);
        simulator.simulateSeason(second);
        SeasonRecord recordOfTheFirst = archiver.archive(first);
        SeasonRecord recordOfTheSecond = archiver.archive(second);

        Season third = starter.startNextSeason(second);

        assertThat(third.history().records()).containsExactly(recordOfTheFirst, recordOfTheSecond);
        assertThat(third.history().records()).extracting(SeasonRecord::seasonNumber).containsExactly(1, 2);
        assertThat(second.history().records()).containsExactly(recordOfTheFirst);
    }

    @Test
    void aLeagueWithoutTheUserTeamCarriesRecordsWithoutOutcome() {
        League league = FinishedSeasons.generatedTwoSeriesLeague();
        Season finished = Season.started(league);
        simulator.simulateSeason(finished);

        Season next = starter.startNextSeason(finished);

        SeasonRecord record = next.history().records().get(0);
        assertThat(next.history().records()).hasSize(1);
        assertThat(record.seasonNumber()).isEqualTo(finished.seasonNumber());
        assertThat(record.ratings()).isEqualTo(finished.ratings());
        assertThat(record.userOutcome()).isEmpty();
    }

    @Test
    void theChainOfSeasonsIsTheSameWithAndWithoutTheHistory() {
        List<SeasonSnapshot> withTheHistory = playChain(false);
        List<SeasonSnapshot> withoutTheHistory = playChain(true);

        assertThat(withTheHistory).hasSize(SEASONS);
        assertThat(withoutTheHistory).isEqualTo(withTheHistory);
    }

    private Season simulatedSeasonWithTheUser() {
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        Season season = Season.started(league);
        simulator.simulateSeason(season);
        return season;
    }

    private List<SeasonSnapshot> playChain(boolean resetTheHistoryAtEveryPassage) {
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        Season season = Season.started(league);
        List<SeasonSnapshot> snapshots = new ArrayList<>();
        for (int played = 1; played <= SEASONS; played++) {
            simulator.simulateSeason(season);
            SeasonSnapshot snapshot = snapshotOf(season);
            snapshots.add(snapshot);
            Season next = starter.startNextSeason(season);
            if (resetTheHistoryAtEveryPassage) {
                next.recordHistory(SeasonHistory.empty());
            }
            season = next;
        }
        return snapshots;
    }

    private SeasonSnapshot snapshotOf(Season season) {
        return new SeasonSnapshot(season.seasonNumber(), season.league(), season.closedResults(),
                season.ratings(), season.absences(), season.managementApproval());
    }

    private record SeasonSnapshot(int seasonNumber, League league, List<List<MatchResult>> results,
            RatingLedger ratings, Absences absences, ManagementApproval approval) {
    }
}
