package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

public final class UserMatchPlanner {

    private final MatchSeedDeriver seedDeriver;

    public UserMatchPlanner(MatchSeedDeriver seedDeriver) {
        this.seedDeriver = Objects.requireNonNull(seedDeriver, "seed deriver must not be null");
    }

    public static UserMatchPlanner standard() {
        MatchSeedDeriver seedDeriver = new MatchSeedDeriver();
        return new UserMatchPlanner(seedDeriver);
    }

    public Optional<UserMatch> nextUserMatch(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        return season.userFixtureOfNextRound()
                .map(fixture -> prepareMatch(season, fixture));
    }

    private UserMatch prepareMatch(Season season, Fixture fixture) {
        League league = season.league();
        int round = season.nextRound();
        Squad home = squadNamed(league, fixture.home());
        Squad away = squadNamed(league, fixture.away());
        long seed = seedDeriver.seedOf(league.seed(), round, fixture);
        MatchSide userSide = sideOfUser(league, fixture);
        return new UserMatch(round, home, away, seed, userSide);
    }

    private Squad squadNamed(League league, String teamName) {
        LeagueTeam team = league.teamNamed(teamName);
        return team.squad();
    }

    private MatchSide sideOfUser(League league, Fixture fixture) {
        boolean userPlaysAtHome = fixture.home().equals(league.userTeamName());
        if (userPlaysAtHome) {
            return MatchSide.HOME;
        }
        return MatchSide.AWAY;
    }
}
