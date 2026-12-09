package org.tasktelemetry.matchsimulator.league.model;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.Absences;

public final class Season {

    private static final List<List<MatchResult>> NO_CLOSED_ROUNDS = List.of();
    private static final Absences NO_ABSENCES = Absences.none();
    private static final List<Player> NO_YOUTH = List.of();

    private final League league;
    private final List<List<MatchResult>> closedRounds = new ArrayList<>();
    private Absences absences;
    private LineupDraft userLineup;

    public Season(League league) {
        this(league, NO_CLOSED_ROUNDS);
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults) {
        this(league, closedRoundResults, NO_ABSENCES);
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults, Absences absences) {
        this.league = Objects.requireNonNull(league, "season league must not be null");
        Objects.requireNonNull(closedRoundResults, "season closed rounds must not be null");
        Objects.requireNonNull(absences, "season absences must not be null");
        for (List<MatchResult> results : closedRoundResults) {
            appendRound(results);
        }
        requireAbsencesOfTheLeague(absences, closedRounds.size());
        this.absences = absences;
    }

    public Season(League league, List<List<MatchResult>> closedRoundResults, Absences absences,
            LineupDraft userLineup) {
        this(league, closedRoundResults, absences);
        Objects.requireNonNull(userLineup, "season user lineup must not be null");
        requireUserTeam();
        requireLineupOfTheUserRoster(userLineup, NO_YOUTH);
        this.userLineup = userLineup;
    }

    public League league() {
        return league;
    }

    public Absences absences() {
        return absences;
    }

    public Optional<LineupDraft> userLineup() {
        return Optional.ofNullable(userLineup);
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

    public void confirmUserLineup(LineupDraft draft, List<Player> youthOfNextMatch) {
        Objects.requireNonNull(draft, "lineup draft must not be null");
        Objects.requireNonNull(youthOfNextMatch, "youth of the next match must not be null");
        requireUserTeam();
        requireCompleteLineup(draft);
        requireLineupOfTheUserRoster(draft, youthOfNextMatch);
        this.userLineup = draft;
    }

    public void closeRound(List<MatchResult> results) {
        closeRound(results, NO_ABSENCES);
    }

    public void closeRound(List<MatchResult> results, Absences newAbsences) {
        Objects.requireNonNull(results, "round results must not be null");
        Objects.requireNonNull(newAbsences, "season absences must not be null");
        int round = nextRound();
        List<MatchResult> inCalendarOrder = arrangeInCalendarOrder(round, results);
        requireAbsencesOfTheLeague(newAbsences, round);
        closedRounds.add(inCalendarOrder);
        this.absences = newAbsences;
        forgetLettersOfPlayersOutsideTheRoster();
    }

    private void appendRound(List<MatchResult> results) {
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

    private void requireUserTeam() {
        if (league.userTeam().isEmpty()) {
            throw new IllegalArgumentException("the season league has no user team to remember a lineup for");
        }
    }

    private void requireCompleteLineup(LineupDraft draft) {
        if (!draft.isComplete()) {
            throw new IllegalArgumentException("the lineup to remember must be complete: every starter letter"
                    + " and exactly " + draft.requiredReserves() + " reserves must be assigned");
        }
    }

    private void requireLineupOfTheUserRoster(LineupDraft draft, List<Player> youth) {
        List<Player> roster = userRoster();
        for (Player player : draft.letters().keySet()) {
            if (!roster.contains(player) && !youth.contains(player)) {
                throw new IllegalArgumentException("the lineup names a player who is neither in the roster of the"
                        + " user team nor among the youth players: " + player.name());
            }
        }
    }

    private void forgetLettersOfPlayersOutsideTheRoster() {
        if (userLineup == null) {
            return;
        }
        List<Player> roster = userRoster();
        List<Player> outsideTheRoster = userLineup.letters().keySet().stream()
                .filter(player -> !roster.contains(player))
                .toList();
        this.userLineup = userLineup.without(outsideTheRoster);
    }

    private List<Player> userRoster() {
        Optional<String> userTeamName = league.userTeam();
        if (userTeamName.isEmpty()) {
            return List.of();
        }
        String teamName = userTeamName.get();
        LeagueTeam userTeam = league.teamNamed(teamName);
        return userTeam.squad().players();
    }

    private void requireAbsencesOfTheLeague(Absences toCheck, int closedRoundCount) {
        for (Absences.Entry entry : toCheck.entries()) {
            requireKnownPlayer(entry);
            requireReturnAfterClosedRounds(entry, closedRoundCount);
        }
    }

    private void requireKnownPlayer(Absences.Entry entry) {
        Optional<LeagueTeam> team = findTeam(entry.teamName());
        if (team.isEmpty()) {
            throw new IllegalArgumentException("absence names an unknown team: " + entry.teamName());
        }
        boolean isInTheRoster = team.get().squad().players().stream()
                .anyMatch(player -> player.name().equals(entry.playerName()));
        if (!isInTheRoster) {
            throw new IllegalArgumentException("absence names an unknown player of " + entry.teamName() + ": "
                    + entry.playerName());
        }
    }

    private void requireReturnAfterClosedRounds(Absences.Entry entry, int closedRoundCount) {
        int returnRound = entry.absence().returnRound();
        if (returnRound <= closedRoundCount) {
            throw new IllegalArgumentException("absence of " + entry.playerName() + " of " + entry.teamName()
                    + " must end after the closed rounds (" + closedRoundCount + "), but returns in round "
                    + returnRound);
        }
    }

    private Optional<LeagueTeam> findTeam(String teamName) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .filter(team -> team.name().equals(teamName))
                .findFirst();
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
