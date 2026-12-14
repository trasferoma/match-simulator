package org.tasktelemetry.matchsimulator.league.economy;

import java.util.List;

import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.SeasonCalendar;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

final class EconomySeasons {

    static final String ALPHA = "Alpha";
    static final String BRAVO = "Bravo";
    static final String CHARLIE = "Charlie";
    static final String DELTA = "Delta";
    static final String ECHO = "Echo";
    static final String FOXTROT = "Foxtrot";
    static final String GOLF = "Golf";
    static final String HOTEL = "Hotel";

    static final int PROMOTED_PER_BOUNDARY = 2;

    private static final long SEED = 21L;

    private EconomySeasons() {
    }

    static League twoSeries(String userTeam) {
        return twoSeries(userTeam, TeamTier.MEDIUM, TeamTier.MEDIUM);
    }

    static League twoSeries(String userTeam, TeamTier alphaTier, TeamTier bravoTier) {
        LeagueGroup upper = upperGroup(alphaTier, bravoTier);
        LeagueGroup lower = TestSquads.groupOfFour("B", 1, ECHO, FOXTROT, GOLF, HOTEL);
        return new League(SEED, List.of(upper, lower), userTeam);
    }

    static MatchRevenueRule revenueRuleWith(RevenueProfile revenue) {
        ClubFinanceProfile clubs = ClubProfiles.specification();
        RivalryRule rivalryRule = RivalryRule.of(revenue, PROMOTED_PER_BOUNDARY);
        return MatchRevenueRule.of(clubs, revenue, rivalryRule);
    }

    static MatchRevenueRule revenueRuleOf(EconomyProfile profile) {
        RevenueProfile revenue = profile.revenue();
        RivalryRule rivalryRule = RivalryRule.of(revenue, PROMOTED_PER_BOUNDARY);
        return MatchRevenueRule.of(profile.clubs(), revenue, rivalryRule);
    }

    private static LeagueGroup upperGroup(TeamTier alphaTier, TeamTier bravoTier) {
        List<LeagueTeam> teams = List.of(
                TestSquads.team(ALPHA, alphaTier),
                TestSquads.team(BRAVO, bravoTier),
                TestSquads.team(CHARLIE, TeamTier.MEDIUM),
                TestSquads.team(DELTA, TeamTier.MEDIUM));
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(ALPHA, BRAVO, CHARLIE, DELTA);
        return new LeagueGroup("A", 1, teams, calendar);
    }
}
