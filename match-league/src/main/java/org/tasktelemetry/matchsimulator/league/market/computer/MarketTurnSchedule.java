package org.tasktelemetry.matchsimulator.league.market.computer;

import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;

public final class MarketTurnSchedule {

    private final int turnEveryRounds;

    private MarketTurnSchedule(int turnEveryRounds) {
        this.turnEveryRounds = turnEveryRounds;
    }

    public static MarketTurnSchedule of(ComputerMarketProfile profile) {
        Objects.requireNonNull(profile, "computer market profile must not be null");
        return new MarketTurnSchedule(profile.turnEveryRounds());
    }

    public List<String> computerClubsOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        return computerClubNames(season);
    }

    public List<String> movesAfter(Season season, int closedRound) {
        Objects.requireNonNull(season, "season must not be null");
        requireNotNegative(closedRound);
        List<String> clubs = computerClubNames(season);
        return IntStream.range(0, clubs.size())
                .filter(position -> hasTurn(position, closedRound))
                .mapToObj(clubs::get)
                .toList();
    }

    private List<String> computerClubNames(Season season) {
        String userTeam = season.league().userTeamName();
        return season.league().groups().stream()
                .flatMap(group -> group.teams().stream())
                .map(LeagueTeam::name)
                .filter(name -> !name.equals(userTeam))
                .sorted()
                .toList();
    }

    private boolean hasTurn(int position, int closedRound) {
        return closedRound % turnEveryRounds == position % turnEveryRounds;
    }

    private static void requireNotNegative(int closedRound) {
        if (closedRound < 0) {
            throw new IllegalArgumentException("closed round must not be negative, found " + closedRound);
        }
    }
}
