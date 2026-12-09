package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

import org.tasktelemetry.matchsimulator.coach.lineup.SideSelection;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.cup.CupDraw;
import org.tasktelemetry.matchsimulator.league.cup.CupDrawer;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

public final class UserMatchPlanner {

    private final MatchSeedDeriver seedDeriver;
    private final FixtureSidesAssembler sidesAssembler;
    private final CupDrawer cupDrawer;

    public UserMatchPlanner(MatchSeedDeriver seedDeriver, FixtureSidesAssembler sidesAssembler) {
        this.seedDeriver = Objects.requireNonNull(seedDeriver, "seed deriver must not be null");
        this.sidesAssembler = Objects.requireNonNull(sidesAssembler, "fixture sides assembler must not be null");
        this.cupDrawer = new CupDrawer(seedDeriver);
    }

    public static UserMatchPlanner standard() {
        MatchSeedDeriver seedDeriver = new MatchSeedDeriver();
        FixtureSidesAssembler sidesAssembler = FixtureSidesAssembler.standard();
        return new UserMatchPlanner(seedDeriver, sidesAssembler);
    }

    public Optional<UserMatch> nextUserMatch(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        return cupMatchOfTheUser(season)
                .or(() -> leagueMatchOfTheUser(season))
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

    private Optional<UserMatch> leagueMatchOfTheUser(Season season) {
        return season.userFixtureOfNextRound()
                .map(fixture -> prepareLeagueMatch(season, fixture));
    }

    private Optional<UserMatch> cupMatchOfTheUser(Season season) {
        OptionalInt waitingTurn = season.pendingCupTurn();
        Optional<String> userTeam = season.league().userTeam();
        if (waitingTurn.isEmpty() || userTeam.isEmpty()) {
            return Optional.empty();
        }
        League league = season.league();
        List<String> survivors = season.cupSurvivors();
        CupDraw draw = cupDrawer.draw(league.seed(), waitingTurn.getAsInt(), survivors);
        OptionalInt drawnTie = draw.tieIndexOf(userTeam.get());
        if (drawnTie.isEmpty()) {
            return Optional.empty();
        }
        int tieIndex = drawnTie.getAsInt();
        Fixture tie = draw.ties().get(tieIndex);
        UserMatch cupMatch = prepareCupMatch(season, draw.turn(), tieIndex, tie);
        return Optional.of(cupMatch);
    }

    private UserMatch prepareLeagueMatch(Season season, Fixture fixture) {
        int round = season.nextRound();
        long seed = seedDeriver.seedOf(season.league().seed(), round, fixture);
        return prepareMatch(season, fixture, round, seed, MatchCompetition.LEAGUE);
    }

    private UserMatch prepareCupMatch(Season season, int turn, int tieIndex, Fixture tie) {
        long seed = seedDeriver.cupSeedOf(season.league().seed(), turn, tieIndex);
        return prepareMatch(season, tie, turn, seed, MatchCompetition.CUP);
    }

    private UserMatch prepareMatch(Season season, Fixture fixture, int number, long seed,
            MatchCompetition competition) {
        League league = season.league();
        int round = season.nextRound();
        FixtureSides sides = sidesAssembler.assemble(season, round, seed, fixture);
        Squad home = sides.home().squad();
        Squad away = sides.away().squad();
        SideSelection homeSelection = sides.home().selection();
        SideSelection awaySelection = sides.away().selection();
        List<Player> youth = sides.youth();
        MatchSide userSide = sideOfUser(league, fixture);
        return new UserMatch(number, home, away, seed, userSide, homeSelection, awaySelection, youth, competition);
    }

    private MatchSide sideOfUser(League league, Fixture fixture) {
        boolean userPlaysAtHome = fixture.home().equals(league.userTeamName());
        if (userPlaysAtHome) {
            return MatchSide.HOME;
        }
        return MatchSide.AWAY;
    }
}
