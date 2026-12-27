package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.FirstSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.records.CareerProgress;

public final class CareerStarter {

    private final FirstSeasonEconomyBuilder economyBuilder;

    public CareerStarter(FirstSeasonEconomyBuilder economyBuilder) {
        this.economyBuilder = Objects.requireNonNull(economyBuilder, "economy builder must not be null");
    }

    public static CareerStarter standard() {
        FirstSeasonEconomyBuilder economyBuilder = FirstSeasonStarter.standardEconomyBuilder();
        return new CareerStarter(economyBuilder);
    }

    public void start(Season season, String teamName) {
        Objects.requireNonNull(season, "season must not be null");
        season.handOverTo(teamName);
        ClubAccount account = reopenAccount(season, teamName);
        CareerProgress career = CareerProgress.takenOver(account.balanceThousands(), account.movements());
        season.recordCareerProgress(career);
    }

    private ClubAccount reopenAccount(Season season, String teamName) {
        LeagueEconomy economy = season.economy();
        LeagueTeam team = season.league().teamNamed(teamName);
        int payroll = economy.contracts().payrollOf(team.playerIds());
        ClubAccount accumulated = economy.account(teamName);
        ClubAccount reopened = economyBuilder.reopenedAccount(accumulated, payroll);
        LeagueEconomy updated = economy.withAccount(teamName, reopened);
        season.recordEconomy(updated);
        return reopened;
    }
}
