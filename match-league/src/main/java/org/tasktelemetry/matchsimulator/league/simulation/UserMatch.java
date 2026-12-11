package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchFormat;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.league.model.ExternalMatchResult;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchTallies;

public record UserMatch(int round, Squad home, Squad away, long seed, MatchSide userSide,
        SideSelection homeSelection, SideSelection awaySelection, List<Player> youth,
        MatchCompetition competition) {

    private static final SideSelection FREE_SELECTION = SideSelection.free();
    private static final List<Player> NO_YOUTH = List.of();
    private static final IncidentAttributor INCIDENT_ATTRIBUTOR = new IncidentAttributor();

    public UserMatch {
        Objects.requireNonNull(home, "user match home must not be null");
        Objects.requireNonNull(away, "user match away must not be null");
        Objects.requireNonNull(userSide, "user match user side must not be null");
        Objects.requireNonNull(homeSelection, "user match home selection must not be null");
        Objects.requireNonNull(awaySelection, "user match away selection must not be null");
        Objects.requireNonNull(youth, "user match youth must not be null");
        Objects.requireNonNull(competition, "user match competition must not be null");
        requireRoundFromOne(round);
        youth = List.copyOf(youth);
    }

    public UserMatch(int round, Squad home, Squad away, long seed, MatchSide userSide) {
        this(round, home, away, seed, userSide, FREE_SELECTION, FREE_SELECTION, NO_YOUTH);
    }

    public UserMatch(int round, Squad home, Squad away, long seed, MatchSide userSide,
            SideSelection homeSelection, SideSelection awaySelection, List<Player> youth) {
        this(round, home, away, seed, userSide, homeSelection, awaySelection, youth, MatchCompetition.LEAGUE);
    }

    public MatchFormat format() {
        return competition.format();
    }

    public SideSelection userSelection() {
        return switch (userSide) {
            case HOME -> homeSelection;
            case AWAY -> awaySelection;
        };
    }

    public ExternalMatchResult resultWith(Score officialScore) {
        Objects.requireNonNull(officialScore, "official score must not be null");
        return new ExternalMatchResult(home.name(), away.name(), officialScore.home(), officialScore.away());
    }

    public ExternalMatchResult resultWith(MatchSummary summary) {
        Objects.requireNonNull(summary, "match summary must not be null");
        Score officialScore = summary.officialScore();
        List<TeamIncident> incidents = INCIDENT_ATTRIBUTOR.attribute(summary, home.name(), away.name(), youth);
        MatchRatings ratings = summary.ratings();
        MatchTallies tallies = summary.tallies();
        return new ExternalMatchResult(home.name(), away.name(), officialScore.home(), officialScore.away(),
                incidents, ratings, tallies);
    }

    private static void requireRoundFromOne(int round) {
        if (round < 1) {
            throw new IllegalArgumentException("round must be at least 1, was " + round);
        }
    }
}
