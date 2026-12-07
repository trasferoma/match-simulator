package org.tasktelemetry.matchsimulator.league.calendar;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;

public final class CalendarBuilder {

    private static final int MINIMUM_TEAMS = 2;

    public SeasonCalendar build(List<String> teamNames, long seed) {
        requireValidTeamNames(teamNames);
        List<String> shuffledTeams = shuffle(teamNames, seed);
        List<List<Fixture>> firstLeg = buildFirstLeg(shuffledTeams);
        List<List<Fixture>> secondLeg = mirror(firstLeg);
        List<List<Fixture>> rounds = concatenate(firstLeg, secondLeg);
        return new SeasonCalendar(rounds);
    }

    private void requireValidTeamNames(List<String> teamNames) {
        Objects.requireNonNull(teamNames, "teamNames must not be null");
        requireNoNullOrBlankNames(teamNames);
        requireEvenCountOfAtLeastTwo(teamNames);
        requireNoDuplicates(teamNames);
    }

    private void requireNoNullOrBlankNames(List<String> teamNames) {
        for (String name : teamNames) {
            Objects.requireNonNull(name, "team name must not be null");
            if (name.isBlank()) {
                throw new IllegalArgumentException("team name must not be blank");
            }
        }
    }

    private void requireEvenCountOfAtLeastTwo(List<String> teamNames) {
        int count = teamNames.size();
        if (count < MINIMUM_TEAMS || count % 2 != 0) {
            throw new IllegalArgumentException(
                    "the number of teams must be even and at least " + MINIMUM_TEAMS + ", was " + count);
        }
    }

    private void requireNoDuplicates(List<String> teamNames) {
        List<String> seen = new ArrayList<>();
        for (String name : teamNames) {
            if (seen.contains(name)) {
                throw new IllegalArgumentException("duplicate team name: " + name);
            }
            seen.add(name);
        }
    }

    private List<String> shuffle(List<String> teamNames, long seed) {
        MatchRandom random = new MatchRandom(seed);
        List<String> shuffled = new ArrayList<>(teamNames);
        for (int last = shuffled.size() - 1; last >= 1; last--) {
            int chosen = random.nextIntInclusive(0, last);
            String swapped = shuffled.get(chosen);
            shuffled.set(chosen, shuffled.get(last));
            shuffled.set(last, swapped);
        }
        return shuffled;
    }

    private List<List<Fixture>> buildFirstLeg(List<String> teams) {
        int rotatingCount = teams.size() - 1;
        return IntStream.range(0, rotatingCount)
                .mapToObj(round -> buildRound(teams, round))
                .toList();
    }

    private List<Fixture> buildRound(List<String> teams, int round) {
        int rotatingCount = teams.size() - 1;
        String fixedTeam = teams.get(rotatingCount);
        String rotatingOpponent = teams.get(round);
        boolean rotatingPlaysHome = round % 2 == 0;
        Fixture fixedTeamFixture = rotatingPlaysHome
                ? new Fixture(rotatingOpponent, fixedTeam)
                : new Fixture(fixedTeam, rotatingOpponent);
        List<Fixture> fixtures = new ArrayList<>();
        fixtures.add(fixedTeamFixture);
        for (int offset = 1; offset <= rotatingCount / 2; offset++) {
            Fixture rotatingFixture = buildRotatingFixture(teams, round, offset);
            fixtures.add(rotatingFixture);
        }
        return fixtures;
    }

    private Fixture buildRotatingFixture(List<String> teams, int round, int offset) {
        int rotatingCount = teams.size() - 1;
        String ahead = teams.get((round + offset) % rotatingCount);
        int behindIndex = Math.floorMod(round - offset, rotatingCount);
        String behind = teams.get(behindIndex);
        boolean aheadPlaysHome = offset % 2 == 1;
        return aheadPlaysHome ? new Fixture(ahead, behind) : new Fixture(behind, ahead);
    }

    private List<List<Fixture>> mirror(List<List<Fixture>> firstLeg) {
        return firstLeg.stream()
                .map(this::reverseVenues)
                .toList();
    }

    private List<Fixture> reverseVenues(List<Fixture> round) {
        return round.stream()
                .map(fixture -> new Fixture(fixture.away(), fixture.home()))
                .toList();
    }

    private List<List<Fixture>> concatenate(List<List<Fixture>> firstLeg, List<List<Fixture>> secondLeg) {
        List<List<Fixture>> rounds = new ArrayList<>(firstLeg);
        rounds.addAll(secondLeg);
        return rounds;
    }
}
