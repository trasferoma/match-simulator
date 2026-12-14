package org.tasktelemetry.matchsimulator.league.save;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.FirstSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;

final class OldSaveEconomyOpener {

    private final FirstSeasonEconomyBuilder economyBuilder;

    OldSaveEconomyOpener(FirstSeasonEconomyBuilder economyBuilder) {
        this.economyBuilder = Objects.requireNonNull(economyBuilder, "economy builder must not be null");
    }

    static OldSaveEconomyOpener standard() {
        FirstSeasonEconomyBuilder economyBuilder = FirstSeasonStarter.standardEconomyBuilder();
        return new OldSaveEconomyOpener(economyBuilder);
    }

    LeagueEconomy open(Season season) {
        League league = season.league();
        LeagueEconomy generated = economyBuilder.build(league, league.seed(), season.seasonNumber());
        String userTeam = league.userTeamName();
        ClubAccount generatedAccount = generated.account(userTeam);
        ClubAccount openedAccount = withOpeningAdjustment(generatedAccount, season.closedRoundCount());
        return generated.withAccount(userTeam, openedAccount);
    }

    private ClubAccount withOpeningAdjustment(ClubAccount generated, int closedRounds) {
        int balance = generated.balanceThousands();
        List<String> noArguments = List.of();
        FinancialMovement adjustment = new FinancialMovement(MovementCause.OPENING_ADJUSTMENT, balance, balance,
                closedRounds, noArguments);
        List<FinancialMovement> onlyTheAdjustment = List.of(adjustment);
        return new ClubAccount(generated.size(), balance, onlyTheAdjustment);
    }
}
