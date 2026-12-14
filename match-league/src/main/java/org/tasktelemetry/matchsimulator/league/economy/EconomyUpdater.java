package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;

public final class EconomyUpdater {

    private static final double HUNDREDTHS_PER_UNIT = 100.0;

    private final MatchRevenueRule revenueRule;
    private final int keptMovements;

    private EconomyUpdater(MatchRevenueRule revenueRule, int keptMovements) {
        this.revenueRule = revenueRule;
        this.keptMovements = keptMovements;
    }

    public static EconomyUpdater of(EconomyProfile profile, int promotedPerBoundary) {
        Objects.requireNonNull(profile, "economy profile must not be null");
        RevenueProfile revenue = profile.revenue();
        ClubFinanceProfile clubs = profile.clubs();
        RivalryRule rivalryRule = RivalryRule.of(revenue, promotedPerBoundary);
        MatchRevenueRule revenueRule = MatchRevenueRule.of(clubs, revenue, rivalryRule);
        return new EconomyUpdater(revenueRule, clubs.keptMovements());
    }

    public LeagueEconomy afterRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        LeagueEconomy economy = season.economy();
        if (!economy.isOpen()) {
            return LeagueEconomy.none();
        }
        requireClosedRound(season);
        int round = season.closedRoundCount();
        List<Fixture> fixtures = fixturesOfRound(season, round);
        LeagueEconomy updated = economy;
        for (Fixture fixture : fixtures) {
            updated = withRevenueOf(updated, season, fixture, round);
        }
        return updated;
    }

    private LeagueEconomy withRevenueOf(LeagueEconomy economy, Season season, Fixture fixture, int round) {
        String homeTeam = fixture.home();
        int amount = revenueRule.revenueOf(season, fixture, round);
        ClubAccount account = economy.account(homeTeam);
        int balanceAfter = account.balanceThousands() + amount;
        String userTeam = season.league().userTeamName();
        boolean isUserTeam = homeTeam.equals(userTeam);
        List<String> arguments = isUserTeam ? userArgumentsOf(season, fixture, round) : List.of();
        FinancialMovement movement = new FinancialMovement(MovementCause.MATCH_REVENUE, amount, balanceAfter, round,
                arguments);
        ClubAccount credited = account.withMovement(movement, keptMovements);
        ClubAccount updatedAccount = isUserTeam ? credited : credited.withoutLog();
        return economy.withAccount(homeTeam, updatedAccount);
    }

    private List<String> userArgumentsOf(Season season, Fixture fixture, int round) {
        double multiplier = revenueRule.totalMultiplierOf(season, fixture, round);
        long multiplierHundredths = Math.round(multiplier * HUNDREDTHS_PER_UNIT);
        String multiplierText = String.valueOf(multiplierHundredths);
        return List.of(fixture.away(), multiplierText);
    }

    private List<Fixture> fixturesOfRound(Season season, int round) {
        return season.league().groups().stream()
                .map(LeagueGroup::calendar)
                .flatMap(calendar -> calendar.fixturesOf(round).stream())
                .toList();
    }

    private void requireClosedRound(Season season) {
        if (season.closedRoundCount() == 0) {
            throw new IllegalStateException("the economy is updated after a closed round, but none is closed");
        }
    }
}
