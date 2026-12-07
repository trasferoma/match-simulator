package org.tasktelemetry.matchsimulator.league.model;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

public record League(long seed, List<LeagueGroup> groups, String userTeamName) {

    public League {
        Objects.requireNonNull(groups, "league groups must not be null");
        groups = List.copyOf(groups);
        requireAtLeastOneGroup(groups);
        requireUniqueTeamNames(groups);
        requireSameTeamCount(groups);
        requireSameRoundCount(groups);
        requireCalendarsNamingOwnTeams(groups);
        requireUserTeamAmongTeams(groups, userTeamName);
    }

    public Optional<String> userTeam() {
        return Optional.ofNullable(userTeamName);
    }

    public League withUserTeam(String name) {
        Objects.requireNonNull(name, "user team name must not be null");
        return new League(seed, groups, name);
    }

    public LeagueTeam teamNamed(String name) {
        return allTeams(groups).stream()
                .filter(team -> team.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + name));
    }

    int roundCount() {
        return groups.get(0).calendar().roundCount();
    }

    private static void requireAtLeastOneGroup(List<LeagueGroup> groups) {
        if (groups.isEmpty()) {
            throw new IllegalArgumentException("a league needs at least one group");
        }
    }

    private static void requireUniqueTeamNames(List<LeagueGroup> groups) {
        Set<String> seenNames = new LinkedHashSet<>();
        for (LeagueTeam team : allTeams(groups)) {
            if (!seenNames.add(team.name())) {
                throw new IllegalArgumentException("team names must be unique in the league, repeated: " + team.name());
            }
        }
    }

    private static void requireSameTeamCount(List<LeagueGroup> groups) {
        int expected = groups.get(0).teams().size();
        for (LeagueGroup group : groups) {
            int actual = group.teams().size();
            if (actual != expected) {
                throw new IllegalArgumentException("all groups must have the same number of teams: group "
                        + group.groupId() + " has " + actual + ", expected " + expected);
            }
        }
    }

    private static void requireSameRoundCount(List<LeagueGroup> groups) {
        int expected = groups.get(0).calendar().roundCount();
        for (LeagueGroup group : groups) {
            int actual = group.calendar().roundCount();
            if (actual != expected) {
                throw new IllegalArgumentException("all groups must have the same number of rounds: group "
                        + group.groupId() + " has " + actual + ", expected " + expected);
            }
        }
    }

    private static void requireCalendarsNamingOwnTeams(List<LeagueGroup> groups) {
        for (LeagueGroup group : groups) {
            Set<String> named = teamNamesIn(group.calendar());
            List<String> ownNames = group.teamNames();
            Set<String> own = new LinkedHashSet<>(ownNames);
            if (!named.equals(own)) {
                throw new IllegalArgumentException("calendar of group " + group.groupId()
                        + " must name exactly its teams " + own + ", but names " + named);
            }
        }
    }

    private static void requireUserTeamAmongTeams(List<LeagueGroup> groups, String userTeamName) {
        if (userTeamName == null) {
            return;
        }
        boolean isInTheLeague = allTeams(groups).stream()
                .anyMatch(team -> team.name().equals(userTeamName));
        if (!isInTheLeague) {
            throw new IllegalArgumentException("user team is not in the league: " + userTeamName);
        }
    }

    private static List<LeagueTeam> allTeams(List<LeagueGroup> groups) {
        return groups.stream()
                .flatMap(group -> group.teams().stream())
                .toList();
    }

    private static Set<String> teamNamesIn(SeasonCalendar calendar) {
        Set<String> names = new LinkedHashSet<>();
        for (List<Fixture> round : calendar.rounds()) {
            for (Fixture fixture : round) {
                names.add(fixture.home());
                names.add(fixture.away());
            }
        }
        return names;
    }
}
