package org.tasktelemetry.matchsimulator.league.model;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.engine.team.Player;

public record League(long seed, List<LeagueGroup> groups, String userTeamName, int nextPlayerId) {

    private static final int NO_COUNTER = 0;

    public League {
        Objects.requireNonNull(groups, "league groups must not be null");
        groups = List.copyOf(groups);
        requireAtLeastOneGroup(groups);
        requireUniqueTeamNames(groups);
        requireSameTeamCount(groups);
        requireSameRoundCount(groups);
        requireCalendarsNamingOwnTeams(groups);
        requireUserTeamAmongTeams(groups, userTeamName);
        if (noTeamHasIds(groups)) {
            requireNoCounter(nextPlayerId);
            groups = withNumberedPlayers(groups);
            List<LeagueTeam> numberedTeams = allTeams(groups);
            int numberedPlayers = playerCount(numberedTeams);
            nextPlayerId = numberedPlayers + 1;
        } else {
            requireEveryTeamWithIds(groups);
            requireUniqueIds(groups);
            requireCounterBeyondTheMaximumId(groups, nextPlayerId);
        }
    }

    public League(long seed, List<LeagueGroup> groups, String userTeamName) {
        this(seed, groups, userTeamName, counterBeyondTheIdsOf(groups));
    }

    public Optional<String> userTeam() {
        return Optional.ofNullable(userTeamName);
    }

    public League withUserTeam(String name) {
        Objects.requireNonNull(name, "user team name must not be null");
        return new League(seed, groups, name, nextPlayerId);
    }

    public League withSeed(long newSeed) {
        return new League(newSeed, groups, userTeamName, nextPlayerId);
    }

    public League withNextPlayerId(int counter) {
        return new League(seed, groups, userTeamName, counter);
    }

    public League withTeam(LeagueTeam replacement) {
        Objects.requireNonNull(replacement, "replacement team must not be null");
        teamNamed(replacement.name());
        List<LeagueGroup> replaced = groups.stream()
                .map(group -> groupWith(group, replacement))
                .toList();
        return new League(seed, replaced, userTeamName, nextPlayerId);
    }

    public PlayerId idOf(String teamName, String playerName) {
        LeagueTeam team = teamNamed(teamName);
        return team.idOf(playerName);
    }

    public Optional<PlayerId> findIdOf(String teamName, String playerName) {
        LeagueTeam team = teamNamed(teamName);
        return team.findIdOf(playerName);
    }

    public Optional<String> teamNameOf(PlayerId id) {
        return teamHolding(id)
                .map(LeagueTeam::name);
    }

    public Optional<Player> playerOf(PlayerId id) {
        return teamHolding(id)
                .flatMap(team -> team.playerOf(id));
    }

    public LeagueTeam teamNamed(String name) {
        return allTeams(groups).stream()
                .filter(team -> team.name().equals(name))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + name));
    }

    private Optional<LeagueTeam> teamHolding(PlayerId id) {
        return allTeams(groups).stream()
                .filter(team -> team.playerIds().contains(id))
                .findFirst();
    }

    private static LeagueGroup groupWith(LeagueGroup group, LeagueTeam replacement) {
        List<LeagueTeam> teams = group.teams().stream()
                .map(team -> team.name().equals(replacement.name()) ? replacement : team)
                .toList();
        return new LeagueGroup(group.division(), group.index(), teams, group.calendar());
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

    private static int counterBeyondTheIdsOf(List<LeagueGroup> groups) {
        Objects.requireNonNull(groups, "league groups must not be null");
        if (noTeamHasIds(groups)) {
            return NO_COUNTER;
        }
        return highestId(groups) + 1;
    }

    private static boolean noTeamHasIds(List<LeagueGroup> groups) {
        return allTeams(groups).stream()
                .noneMatch(LeagueTeam::hasIds);
    }

    private static void requireNoCounter(int nextPlayerId) {
        if (nextPlayerId != NO_COUNTER) {
            throw new IllegalArgumentException(
                    "the player id counter is assigned with the ids, but no team has ids and the counter is "
                            + nextPlayerId);
        }
    }

    private static List<LeagueGroup> withNumberedPlayers(List<LeagueGroup> groups) {
        List<LeagueGroup> numbered = new ArrayList<>();
        int firstId = 1;
        for (LeagueGroup group : groups) {
            LeagueGroup numberedGroup = numberedGroup(group, firstId);
            numbered.add(numberedGroup);
            firstId += playerCount(group.teams());
        }
        return numbered;
    }

    private static LeagueGroup numberedGroup(LeagueGroup group, int firstId) {
        List<LeagueTeam> teams = new ArrayList<>();
        int nextId = firstId;
        for (LeagueTeam team : group.teams()) {
            LeagueTeam numberedTeam = numberedTeam(team, nextId);
            teams.add(numberedTeam);
            nextId += team.squad().players().size();
        }
        return new LeagueGroup(group.division(), group.index(), teams, group.calendar());
    }

    private static LeagueTeam numberedTeam(LeagueTeam team, int firstId) {
        int playerCount = team.squad().players().size();
        List<PlayerId> ids = IntStream.range(firstId, firstId + playerCount)
                .mapToObj(PlayerId::of)
                .toList();
        return new LeagueTeam(team.squad(), team.tier(), ids);
    }

    private static int playerCount(List<LeagueTeam> teams) {
        return teams.stream()
                .mapToInt(team -> team.squad().players().size())
                .sum();
    }

    private static void requireEveryTeamWithIds(List<LeagueGroup> groups) {
        for (LeagueTeam team : allTeams(groups)) {
            if (!team.hasIds()) {
                throw new IllegalArgumentException(
                        "player ids must be on every team or on none, missing on " + team.name());
            }
        }
    }

    private static void requireUniqueIds(List<LeagueGroup> groups) {
        Set<PlayerId> seen = new LinkedHashSet<>();
        for (LeagueTeam team : allTeams(groups)) {
            for (PlayerId id : team.playerIds()) {
                if (!seen.add(id)) {
                    throw new IllegalArgumentException("player ids must be unique in the league, repeated: "
                            + id.value() + " in " + team.name());
                }
            }
        }
    }

    private static int highestId(List<LeagueGroup> groups) {
        return allTeams(groups).stream()
                .flatMap(team -> team.playerIds().stream())
                .mapToInt(PlayerId::value)
                .max()
                .orElse(0);
    }

    private static void requireCounterBeyondTheMaximumId(List<LeagueGroup> groups, int nextPlayerId) {
        int maximum = highestId(groups);
        if (nextPlayerId <= maximum) {
            throw new IllegalArgumentException("the player id counter must be beyond the highest id " + maximum
                    + ", was " + nextPlayerId);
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
