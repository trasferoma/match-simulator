package org.tasktelemetry.matchsimulator.league.economy;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;

final class SeasonScript {

    private static final int FIRST_SEASON = 1;

    private final League league;
    private final List<List<MatchResult>> rounds = new ArrayList<>();

    private SeasonScript(League league) {
        this.league = league;
    }

    static SeasonScript of(League league) {
        return new SeasonScript(league);
    }

    static List<MatchResult> resultsOfRound(League league, int round, Score... scored) {
        List<Fixture> fixtures = league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .toList();
        List<MatchResult> results = fixtures.stream()
                .map(fixture -> resultOf(round, fixture, scored))
                .toList();
        requireEveryScoreInTheRound(round, fixtures, scored);
        return results;
    }

    SeasonScript round(Score... scored) {
        int round = rounds.size() + 1;
        List<MatchResult> results = resultsOfRound(league, round, scored);
        rounds.add(results);
        return this;
    }

    Season build() {
        return new Season(league, rounds);
    }

    Season buildWithEconomy() {
        Season season = build();
        FirstSeasonEconomyBuilder builder = FirstSeasonEconomies.builder();
        LeagueEconomy economy = builder.build(league, league.seed(), FIRST_SEASON);
        season.recordEconomy(economy);
        return season;
    }

    private static MatchResult resultOf(int round, Fixture fixture, Score[] scored) {
        Optional<Score> score = List.of(scored).stream()
                .filter(candidate -> candidate.isOf(fixture.home(), fixture.away()))
                .findFirst();
        int homeGoals = score.map(Score::homeGoals).orElse(0);
        int awayGoals = score.map(Score::awayGoals).orElse(0);
        return new MatchResult(round, fixture.home(), fixture.away(), homeGoals, awayGoals);
    }

    private static void requireEveryScoreInTheRound(int round, List<Fixture> fixtures, Score[] scored) {
        for (Score score : scored) {
            boolean isScheduled = fixtures.stream()
                    .anyMatch(fixture -> score.isOf(fixture.home(), fixture.away()));
            if (!isScheduled) {
                throw new IllegalArgumentException("score " + score + " is not a fixture of round " + round);
            }
        }
    }
}
