package org.tasktelemetry.matchsimulator.league.transition;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FirstSeasonEconomyBuilder;
import org.tasktelemetry.matchsimulator.league.economy.InitialContractGenerator;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;

public final class FirstSeasonStarter {

    private final FirstSeasonEconomyBuilder economyBuilder;

    public FirstSeasonStarter(FirstSeasonEconomyBuilder economyBuilder) {
        this.economyBuilder = Objects.requireNonNull(economyBuilder, "economy builder must not be null");
    }

    public static FirstSeasonStarter standard() {
        FirstSeasonEconomyBuilder economyBuilder = standardEconomyBuilder();
        return new FirstSeasonStarter(economyBuilder);
    }

    public static FirstSeasonEconomyBuilder standardEconomyBuilder() {
        EconomyProfile profile = EconomyProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(profile.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(profile.term(), valuer);
        InitialContractGenerator contractGenerator = InitialContractGenerator.of(profile, valuer, termRule);
        return FirstSeasonEconomyBuilder.of(profile, contractGenerator);
    }

    public Season start(League league) {
        Season season = Season.started(league);
        LeagueEconomy economy = economyBuilder.build(league, league.seed(), season.seasonNumber());
        season.recordEconomy(economy);
        return season;
    }
}
