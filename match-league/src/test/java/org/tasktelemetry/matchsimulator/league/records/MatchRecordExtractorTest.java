package org.tasktelemetry.matchsimulator.league.records;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.league.simulation.MatchCompetition;
import org.tasktelemetry.matchsimulator.summary.ContourCounters;
import org.tasktelemetry.matchsimulator.summary.TeamStatistics;

class MatchRecordExtractorTest {

    private static final int SEASON_NUMBER = 2;

    private final MatchRecordExtractor extractor =
            new MatchRecordExtractor(RecordProfile.defaults(), new ComebackCalculator());

    @ParameterizedTest
    @CsvSource({
            "true, LEAGUE, FF, 2, 0, WIN_MARGIN, HOME_WIN_MARGIN, 2",
            "false, LEAGUE, AAA, 0, 3, DEFEAT_MARGIN, AWAY_DEFEAT_MARGIN, 3",
            "true, CUP, F, 1, 0, WIN_MARGIN, CUP_WIN_MARGIN, 1",
            "false, CUP, AA, 0, 2, DEFEAT_MARGIN, CUP_DEFEAT_MARGIN, 2"
    })
    void aMarginCountsOverallAndForItsVenueOrTheCup(boolean atHome, MatchCompetition competition, String goals,
            int goalsFor, int goalsAgainst, RecordKind overall, RecordKind venue, int margin) {
        RecordMatches match = atHome ? RecordMatches.userAtHome() : RecordMatches.userAway();
        if (competition == MatchCompetition.CUP) {
            match.inCup();
        }
        match.goals(goals);

        List<RecordCandidate> candidates = candidatesOf(match);

        Map<RecordKind, Integer> margins = valuesOf(candidates);
        margins.keySet().removeIf(kind -> !kind.name().endsWith("_MARGIN"));
        assertThat(margins).containsOnly(entry(overall, margin), entry(venue, margin));
        MatchReference reference = new MatchReference(RecordMatches.OPPONENT_TEAM, goalsFor, goalsAgainst,
                competition, atHome);
        RecordHolder holder = RecordHolder.ofMatch(RecordMatches.USER_TEAM, SEASON_NUMBER, reference);
        assertThat(candidates)
                .extracting(candidate -> candidate.mark().holder())
                .containsOnly(holder);
    }

    @Test
    void theFastestAndTheLatestGoalFollowTheOrderOfTheHalves() {
        RecordMatches match = RecordMatches.userAtHome()
                .inCup()
                .goalFor(MatchPeriod.SECOND_HALF, 100)
                .goalFor(MatchPeriod.FIRST_HALF, 2900)
                .goalFor(MatchPeriod.EXTRA_TIME_SECOND_HALF, 30)
                .goalAgainst(MatchPeriod.FIRST_HALF, 60)
                .goalAgainst(MatchPeriod.SECOND_HALF, 2800);

        Map<RecordKind, Integer> values = valuesOf(candidatesOf(match));

        assertThat(values).contains(
                entry(RecordKind.FASTEST_GOAL_SCORED, 1 * 10_000 + 2900),
                entry(RecordKind.LATEST_GOAL_SCORED, 4 * 10_000 + 30),
                entry(RecordKind.FASTEST_GOAL_CONCEDED, 1 * 10_000 + 60),
                entry(RecordKind.LATEST_GOAL_CONCEDED, 2 * 10_000 + 2800));
    }

    @Test
    void aMatchDecidedOnShootoutIsADraw() {
        RecordMatches match = RecordMatches.userAtHome()
                .inCup()
                .goals("AF")
                .lostOnShootout();

        Map<RecordKind, Integer> values = valuesOf(candidatesOf(match));

        assertThat(values)
                .contains(entry(RecordKind.HIGHEST_SCORING_DRAW, 2), entry(RecordKind.BIGGEST_COMEBACK, 1))
                .doesNotContainKeys(RecordKind.DEFEAT_MARGIN, RecordKind.CUP_DEFEAT_MARGIN);
    }

    @Test
    void aSuspendedMatchProposesNoRecord() {
        RecordMatches match = RecordMatches.userAtHome()
                .goals("F")
                .suspended(3, 0);

        List<RecordCandidate> candidates = candidatesOf(match);

        assertThat(candidates).isEmpty();
    }

    @Test
    void zeroIsIgnoredByTheMostRecordsAndProposedByTheFewest() {
        ContourCounters noCards = RecordMatches.contour(0, 0, 0);
        TeamStatistics noShots = new TeamStatistics(0, 0, 0.0, 3000, noCards);
        RecordMatches match = RecordMatches.userAway().userStatistics(noShots);

        Map<RecordKind, Integer> values = valuesOf(candidatesOf(match));

        assertThat(values)
                .contains(entry(RecordKind.FEWEST_SHOTS, 0), entry(RecordKind.FEWEST_SHOTS_ON_TARGET, 0))
                .doesNotContainKeys(RecordKind.MOST_SHOTS, RecordKind.MOST_YELLOW_CARDS,
                        RecordKind.MOST_GOALS_SCORED, RecordKind.HIGHEST_SCORING_DRAW);
    }

    private List<RecordCandidate> candidatesOf(RecordMatches match) {
        return extractor.candidatesOf(match.userMatch(), match.summary(), SEASON_NUMBER);
    }

    private Map<RecordKind, Integer> valuesOf(List<RecordCandidate> candidates) {
        Map<RecordKind, Integer> values = new EnumMap<>(RecordKind.class);
        candidates.forEach(candidate -> values.put(candidate.key().kind(), candidate.mark().value()));
        return values;
    }
}
