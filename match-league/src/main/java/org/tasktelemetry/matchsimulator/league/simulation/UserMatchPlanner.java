package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

public final class UserMatchPlanner {

    private final MatchSeedDeriver seedDeriver;
    private final FixtureSidesAssembler sidesAssembler;

    public UserMatchPlanner(MatchSeedDeriver seedDeriver, FixtureSidesAssembler sidesAssembler) {
        this.seedDeriver = Objects.requireNonNull(seedDeriver, "seed deriver must not be null");
        this.sidesAssembler = Objects.requireNonNull(sidesAssembler, "fixture sides assembler must not be null");
    }

    public static UserMatchPlanner standard() {
        MatchSeedDeriver seedDeriver = new MatchSeedDeriver();
        FixtureSidesAssembler sidesAssembler = FixtureSidesAssembler.standard();
        return new UserMatchPlanner(seedDeriver, sidesAssembler);
    }

    public Optional<UserMatch> nextUserMatch(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        return season.userFixtureOfNextRound()
                .map(fixture -> prepareMatch(season, fixture))
                .filter(this::playsTheRememberedLineup);
    }

    public boolean userLineupReady(Season season) {
        Optional<UserMatch> match = nextUserMatch(season);
        return match.isPresent();
    }

    private boolean playsTheRememberedLineup(UserMatch match) {
        SideSelection userSelection = match.userSelection();
        return userSelection.humanLineup().isPresent();
    }

    private UserMatch prepareMatch(Season season, Fixture fixture) {
        League league = season.league();
        int round = season.nextRound();
        long seed = seedDeriver.seedOf(league.seed(), round, fixture);
        FixtureSides sides = sidesAssembler.assemble(season, round, seed, fixture);
        Squad home = sides.home().squad();
        Squad away = sides.away().squad();
        SideSelection homeSelection = sides.home().selection();
        SideSelection awaySelection = sides.away().selection();
        List<Player> youth = sides.youth();
        MatchSide userSide = sideOfUser(league, fixture);
        return new UserMatch(round, home, away, seed, userSide, homeSelection, awaySelection, youth);
    }

    private MatchSide sideOfUser(League league, Fixture fixture) {
        boolean userPlaysAtHome = fixture.home().equals(league.userTeamName());
        if (userPlaysAtHome) {
            return MatchSide.HOME;
        }
        return MatchSide.AWAY;
    }
}
