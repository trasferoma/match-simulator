package org.tasktelemetry.matchsimulator.league.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

public final class Season {

    private static final List<List<MatchResult>> NO_CLOSED_ROUNDS = List.of();

    private final League league;
    private final List<List<MatchResult>> closedRounds = new ArrayList<>();

    public Season(League league) {
        this(league, NO_CLOSED_ROUNDS);
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults) {
        this.league = Objects.requireNonNull(league, "season league must not be null");
        Objects.requireNonNull(closedRoundResults, "season closed rounds must not be null");
        for (List<MatchResult> results : closedRoundResults) {
            closeRound(results);
        }
    }

    public League league() {
        return league;
    }

    public int closedRoundCount() {
        return closedRounds.size();
    }

    public boolean isOver() {
        return closedRounds.size() == league.roundCount();
    }

    public int nextRound() {
        requireNotOver();
        return closedRounds.size() + 1;
    }

    public Optional<Fixture> userFixtureOfNextRound() {
        if (isOver()) {
            return Optional.empty();
        }
        return league.userTeam()
                .flatMap(this::fixtureOfNextRoundInvolving);
    }

    public List<List<MatchResult>> closedResults() {
        return List.copyOf(closedRounds);
    }

    public List<MatchResult> resultsOf(LeagueGroup group) {
        Objects.requireNonNull(group, "group must not be null");
        requireGroupOfTheSeason(group);
        List<String> teamNames = group.teamNames();
        return closedRounds.stream()
                .flatMap(List::stream)
                .filter(result -> teamNames.contains(result.home()))
                .toList();
    }

    public void closeRound(List<MatchResult> results) {
        Objects.requireNonNull(results, "round results must not be null");
        int round = nextRound();
        List<MatchResult> inCalendarOrder = arrangeInCalendarOrder(round, results);
        closedRounds.add(inCalendarOrder);
    }

    private Optional<Fixture> fixtureOfNextRoundInvolving(String teamName) {
        int round = nextRound();
        return fixturesOfRound(round).stream()
                .filter(fixture -> fixture.home().equals(teamName) || fixture.away().equals(teamName))
                .findFirst();
    }

    private List<MatchResult> arrangeInCalendarOrder(int round, List<MatchResult> results) {
        Map<Fixture, MatchResult> resultByFixture = indexByFixture(round, results);
        List<Fixture> expected = fixturesOfRound(round);
        requireOnlyExpectedFixtures(round, resultByFixture, expected);
        return expected.stream()
                .map(fixture -> resultOf(round, fixture, resultByFixture))
                .toList();
    }

    private Map<Fixture, MatchResult> indexByFixture(int round, List<MatchResult> results) {
        Map<Fixture, MatchResult> resultByFixture = new LinkedHashMap<>();
        for (MatchResult result : results) {
            Objects.requireNonNull(result, "round results must not contain null");
            requireResultOfRound(round, result);
            Fixture fixture = new Fixture(result.home(), result.away());
            if (resultByFixture.put(fixture, result) != null) {
                throw new IllegalArgumentException("round " + round + " has more than one result for " + fixture);
            }
        }
        return resultByFixture;
    }

    private void requireOnlyExpectedFixtures(int round, Map<Fixture, MatchResult> resultByFixture,
            List<Fixture> expected) {
        for (Fixture fixture : resultByFixture.keySet()) {
            if (!expected.contains(fixture)) {
                throw new IllegalArgumentException("round " + round + " has no fixture " + fixture);
            }
        }
    }

    private MatchResult resultOf(int round, Fixture fixture, Map<Fixture, MatchResult> resultByFixture) {
        MatchResult result = resultByFixture.get(fixture);
        if (result == null) {
            throw new IllegalArgumentException("round " + round + " is missing the result of " + fixture);
        }
        return result;
    }

    private List<Fixture> fixturesOfRound(int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .toList();
    }

    private void requireResultOfRound(int round, MatchResult result) {
        if (result.round() != round) {
            throw new IllegalArgumentException("only results of round " + round + " can be closed, found round "
                    + result.round() + " for " + result.home() + " - " + result.away());
        }
    }

    private void requireGroupOfTheSeason(LeagueGroup group) {
        if (!league.groups().contains(group)) {
            throw new IllegalArgumentException("group is not part of the season league: " + group.groupId());
        }
    }

    private void requireNotOver() {
        if (isOver()) {
            throw new IllegalStateException("the season is over: all " + league.roundCount() + " rounds are closed");
        }
    }
}
