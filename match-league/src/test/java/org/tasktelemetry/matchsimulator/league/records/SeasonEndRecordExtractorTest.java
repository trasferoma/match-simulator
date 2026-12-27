package org.tasktelemetry.matchsimulator.league.records;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.transition.CupResultKind;
import org.tasktelemetry.matchsimulator.league.transition.CupSummary;
import org.tasktelemetry.matchsimulator.league.transition.MovementKind;

class SeasonEndRecordExtractorTest {

    private final SeasonEndRecordExtractor extractor = SeasonEndRecordExtractor.standard();
    private final ClubRecordExtractor clubExtractor = ClubRecordExtractor.standard();

    @ParameterizedTest
    @CsvSource({"a1, A, true", "b1, B, true", "a1, A, false"})
    void aFinishedSeasonProposesItsMinimaGoalDifferenceAndPositionByDivision(String userTeam, String division,
            boolean tracked) {
        Season season = finished(userTeam, CupSeasons.NEVER);
        season.recordCareerProgress(tracked ? CareerProgress.none() : CareerProgress.awaitingBackfill(false));

        Map<RecordKey, Integer> proposed = proposed(extractor.candidatesOf(season));

        assertThat(proposed)
                .containsEntry(new RecordKey(RecordKind.SEASON_FEWEST_POINTS, division), 18)
                .containsEntry(new RecordKey(RecordKind.SEASON_FEWEST_DEFEATS, division), 0)
                .containsEntry(new RecordKey(RecordKind.SEASON_BEST_GOAL_DIFFERENCE, division), 6)
                .containsEntry(new RecordKey(RecordKind.SEASON_WORST_GOAL_DIFFERENCE, division), 6)
                .containsEntry(new RecordKey(RecordKind.SEASON_BEST_POSITION, division), 1)
                .containsEntry(new RecordKey(RecordKind.SEASON_WORST_POSITION, division), 1);
        RecordKey fewestYellowCards = new RecordKey(RecordKind.SEASON_FEWEST_YELLOW_CARDS, division);
        assertThat(proposed.containsKey(fewestYellowCards)).isEqualTo(tracked);
    }

    @Test
    void anOngoingSeasonHasNoSeasonEndRecords() {
        Season season = new Season(CupSeasons.twoSeriesLeague("a1"));

        List<RecordCandidate> candidates = extractor.candidatesOf(season);

        assertThat(candidates).isEmpty();
    }

    @ParameterizedTest
    @MethodSource("closedSeasonsAndTheirTotals")
    void theTotalsOfAClosedSeasonFollowItsPositionCupAndMovement(String userTeam, int turnOfDefeat,
            String division, List<RecordKind> counted) {
        Season season = finished(userTeam, turnOfDefeat);
        CareerProgress start = CareerProgress.awaitingBackfill(false);

        CareerProgress progress = extractor.careerAfter(start, extractor.closedSeasonOf(season));

        Map<RecordKey, Integer> expected = counted.stream()
                .map(kind -> kind.separatedByDivision() ? new RecordKey(kind, division) : RecordKey.of(kind))
                .collect(Collectors.toMap(key -> key, key -> 1));
        assertThat(progress.totals().values()).containsExactlyInAnyOrderEntriesOf(expected);
    }

    @Test
    void aTurnOfRestCountsAsPassed() {
        CupSummary outAtTheSecondTurn = new CupSummary(CupResultKind.ELIMINATED, 2, 6);
        SeasonEndRecordExtractor.ClosedSeason closed = new SeasonEndRecordExtractor.ClosedSeason(1, "A", 2, 4,
                outAtTheSecondTurn, 3, MovementKind.STAYED);

        Map<RecordKey, Integer> proposed = proposed(
                clubExtractor.seasonEndCandidates(CareerProgress.none(), closed, "a1"));

        assertThat(proposed)
                .containsEntry(RecordKey.of(RecordKind.BEST_CUP_RUN), 1)
                .containsEntry(RecordKey.of(RecordKind.WORST_CUP_RUN), 1);
    }

    private static Stream<Arguments> closedSeasonsAndTheirTotals() {
        return Stream.of(
                Arguments.of("a1", CupSeasons.NEVER, "A", List.of(RecordKind.TOTAL_SEASONS_PLAYED,
                        RecordKind.TOTAL_SEASONS_PLAYED_IN_DIVISION, RecordKind.TOTAL_LEAGUE_TITLES,
                        RecordKind.TOTAL_LEAGUE_TITLES_IN_DIVISION, RecordKind.TOTAL_PODIUMS,
                        RecordKind.TOTAL_CUPS_WON, RecordKind.TOTAL_CUP_FINALS_PLAYED, RecordKind.TOTAL_DOUBLES)),
                Arguments.of("a4", 1, "A", List.of(RecordKind.TOTAL_SEASONS_PLAYED,
                        RecordKind.TOTAL_SEASONS_PLAYED_IN_DIVISION, RecordKind.TOTAL_LAST_PLACES,
                        RecordKind.TOTAL_CUP_FIRST_ROUND_EXITS, RecordKind.TOTAL_RELEGATIONS)),
                Arguments.of("a2", 3, "A", List.of(RecordKind.TOTAL_SEASONS_PLAYED,
                        RecordKind.TOTAL_SEASONS_PLAYED_IN_DIVISION, RecordKind.TOTAL_PODIUMS,
                        RecordKind.TOTAL_CUP_FINALS_PLAYED, RecordKind.TOTAL_CUP_FINALS_LOST)),
                Arguments.of("b1", 2, "B", List.of(RecordKind.TOTAL_SEASONS_PLAYED,
                        RecordKind.TOTAL_SEASONS_PLAYED_IN_DIVISION, RecordKind.TOTAL_LEAGUE_TITLES,
                        RecordKind.TOTAL_LEAGUE_TITLES_IN_DIVISION, RecordKind.TOTAL_PODIUMS,
                        RecordKind.TOTAL_PROMOTIONS)));
    }

    private Season finished(String userTeam, int turnOfDefeat) {
        return CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague(userTeam), userTeam, turnOfDefeat);
    }

    private Map<RecordKey, Integer> proposed(List<RecordCandidate> candidates) {
        return candidates.stream()
                .collect(Collectors.toMap(RecordCandidate::key, candidate -> candidate.mark().value()));
    }
}
