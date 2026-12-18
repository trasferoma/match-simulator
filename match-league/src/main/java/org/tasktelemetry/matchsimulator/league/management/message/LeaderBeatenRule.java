package org.tasktelemetry.matchsimulator.league.management.message;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.Standings;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.standings.StandingsRow;

public final class LeaderBeatenRule {

    private static final int LEADER_POSITION = 1;

    private final StandingsCalculator standingsCalculator;
    private final ManagementMessageProfile messageProfile;

    public LeaderBeatenRule(StandingsCalculator standingsCalculator, ManagementMessageProfile messageProfile) {
        this.standingsCalculator = Objects.requireNonNull(standingsCalculator,
                "standings calculator must not be null");
        this.messageProfile = Objects.requireNonNull(messageProfile, "management message profile must not be null");
    }

    Optional<ManagementMessage> ofLastClosedRound(Season season, String userTeam) {
        int roundsBeforeTheMatch = season.closedRoundCount() - 1;
        if (roundsBeforeTheMatch < messageProfile.leaderMinRounds()) {
            return Optional.empty();
        }
        Optional<MatchResult> userResult = userResultOfLastRound(season, userTeam);
        return userResult
                .filter(result -> isWonBy(result, userTeam))
                .filter(result -> wasFarBelowTheLeaderBeaten(season, result, userTeam, roundsBeforeTheMatch))
                .map(result -> leaderBeatenMessage(result, userTeam));
    }

    private boolean wasFarBelowTheLeaderBeaten(Season season, MatchResult result, String userTeam,
            int roundsBeforeTheMatch) {
        League league = season.league();
        LeagueGroup group = groupOf(league, userTeam);
        Standings standingsBeforeTheMatch = standingsCalculator.calculateThroughRound(season, group,
                roundsBeforeTheMatch);
        String opponent = opponentOf(result, userTeam);
        int opponentPosition = positionOf(standingsBeforeTheMatch, opponent);
        int userPosition = positionOf(standingsBeforeTheMatch, userTeam);
        boolean opponentWasLeader = opponentPosition == LEADER_POSITION;
        boolean userWasFarBelow = userPosition - opponentPosition >= messageProfile.leaderMinGap();
        return opponentWasLeader && userWasFarBelow;
    }

    private ManagementMessage leaderBeatenMessage(MatchResult result, String userTeam) {
        String opponent = opponentOf(result, userTeam);
        int userGoals = userGoalsOf(result, userTeam);
        int opponentGoals = opponentGoalsOf(result, userTeam);
        String userGoalsText = String.valueOf(userGoals);
        String opponentGoalsText = String.valueOf(opponentGoals);
        List<String> arguments = List.of(opponent, userGoalsText, opponentGoalsText);
        return new ManagementMessage(ManagementMessageReason.LEADER_BEATEN, arguments);
    }

    private Optional<MatchResult> userResultOfLastRound(Season season, String userTeam) {
        List<List<MatchResult>> closedRounds = season.closedResults();
        List<MatchResult> lastRound = closedRounds.getLast();
        return lastRound.stream()
                .filter(result -> isPlayedBy(result, userTeam))
                .findFirst();
    }

    private boolean isWonBy(MatchResult result, String userTeam) {
        return userGoalsOf(result, userTeam) > opponentGoalsOf(result, userTeam);
    }

    private boolean isPlayedBy(MatchResult result, String team) {
        return result.home().equals(team) || result.away().equals(team);
    }

    private int userGoalsOf(MatchResult result, String userTeam) {
        return result.home().equals(userTeam) ? result.homeGoals() : result.awayGoals();
    }

    private int opponentGoalsOf(MatchResult result, String userTeam) {
        return result.home().equals(userTeam) ? result.awayGoals() : result.homeGoals();
    }

    private String opponentOf(MatchResult result, String userTeam) {
        return result.home().equals(userTeam) ? result.away() : result.home();
    }

    private LeagueGroup groupOf(League league, String team) {
        return league.groups().stream()
                .filter(group -> group.teamNames().contains(team))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + team));
    }

    private int positionOf(Standings standings, String team) {
        return standings.rows().stream()
                .filter(row -> row.teamName().equals(team))
                .mapToInt(StandingsRow::position)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + team));
    }
}
