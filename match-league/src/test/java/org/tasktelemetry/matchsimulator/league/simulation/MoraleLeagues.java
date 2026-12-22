package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;

import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

final class MoraleLeagues {

    private static final long LEAGUE_SEED = 77L;

    private MoraleLeagues() {
    }

    static League eightTeamsWithoutUser() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        DivisionProfile division = new DivisionProfile("A", 2, List.of(medium, weak), 0);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(division), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, LEAGUE_SEED);
    }

    static League eightTeamsWithUser() {
        League league = eightTeamsWithoutUser();
        String firstTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(firstTeam);
    }

    static List<String> namesOfTheTeams(League league) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .map(LeagueTeam::name)
                .toList();
    }
}
