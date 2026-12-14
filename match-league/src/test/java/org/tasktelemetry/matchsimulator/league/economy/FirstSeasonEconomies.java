package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;

final class FirstSeasonEconomies {

    static final EconomyProfile PROFILE = EconomyProfile.defaults();

    private FirstSeasonEconomies() {
    }

    static PlayerValuer valuer() {
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        return PlayerValuer.of(PROFILE.value(), scale);
    }

    static InitialContractGenerator generator() {
        PlayerValuer valuer = valuer();
        PreferredTermRule termRule = PreferredTermRule.of(PROFILE.term(), valuer);
        return InitialContractGenerator.of(PROFILE, valuer, termRule);
    }

    static FirstSeasonEconomyBuilder builder() {
        InitialContractGenerator generator = generator();
        return FirstSeasonEconomyBuilder.of(PROFILE, generator);
    }

    static List<LeagueTeam> teamsOf(League league) {
        return league.groups().stream()
                .map(LeagueGroup::teams)
                .flatMap(List::stream)
                .toList();
    }
}
