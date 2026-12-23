package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.coach.config.CoachConfig;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.lineup.LineupDesk;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.availability.MatchSquad;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;
import org.tasktelemetry.matchsimulator.league.simulation.FixtureSide;
import org.tasktelemetry.matchsimulator.league.simulation.FixtureSides;
import org.tasktelemetry.matchsimulator.league.simulation.FixtureSidesAssembler;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.simulation.SimulatedFixture;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;

class StyleSurvivesSaveAndSimulationTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int FIRST_ROUND = 1;
    private static final int AUTOMATIC_INDEX = 0;
    private static final String USER_TEAM = "Rossi";

    private final CoachConfig config = CoachConfig.defaults();
    private final SeasonReader reader = new SeasonReader();
    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final FixtureSidesAssembler assembler = FixtureSidesAssembler.standard();
    private final MatchSeedDeriver seedDeriver = new MatchSeedDeriver();

    @ParameterizedTest
    @EnumSource(value = PlayStyle.class, names = "PRECAUTION", mode = EnumSource.Mode.EXCLUDE)
    void theStyleChosenOnTheDeskPlaysTheSimulatedMatchOfTheUserTeamAfterSavingAndLoading(PlayStyle chosen) {
        int chosenIndex = styleIndexOf(chosen);
        Season confirmed = seasonConfirmedWith(chosenIndex);
        Season loaded = saveAndLoad(confirmed);
        Fixture fixture = loaded.userFixtureOfNextRound().orElseThrow();

        Team userTeam = userTeamOfThePreparedMatch(loaded, fixture);
        SimulatedFixture playedAfterLoading = simulator.playFixture(loaded, FIRST_ROUND, fixture);
        SimulatedFixture playedBeforeSaving = simulator.playFixture(confirmed, FIRST_ROUND, fixture);

        LineupDraft loadedLineup = loaded.userLineup().orElseThrow();
        Optional<PlayStyle> loadedStyle = loadedLineup.style();
        PlayStyle preparedStyle = userTeam.style();
        assertThat(loadedStyle).contains(chosen);
        assertThat(preparedStyle).isEqualTo(chosen);
        assertThat(playedAfterLoading).isEqualTo(playedBeforeSaving);
    }

    @Test
    void anAutomaticStyleChosenOnTheDeskIsStillAutomaticAfterSavingAndLoading() {
        Season confirmed = seasonConfirmedWith(AUTOMATIC_INDEX);

        Season loaded = saveAndLoad(confirmed);

        LineupDraft loadedLineup = loaded.userLineup().orElseThrow();
        Optional<LineupDraft> confirmedLineup = confirmed.userLineup();
        assertThat(loadedLineup.style()).isEmpty();
        assertThat(loaded.userLineup()).isEqualTo(confirmedLineup);
    }

    private int styleIndexOf(PlayStyle style) {
        FixtureSide userSide = userSideOfTheFirstRound();
        MatchSquad matchSquad = userSide.matchSquad();
        LineupDesk desk = LineupDesk.openEmpty(matchSquad, config);
        Optional<PlayStyle> wanted = Optional.of(style);
        return desk.styleOptions().indexOf(wanted);
    }

    private Season seasonConfirmedWith(int styleIndex) {
        League league = league();
        Season season = new Season(league);
        FixtureSide userSide = userSideOfTheFirstRound();
        MatchSquad matchSquad = userSide.matchSquad();
        LineupDesk emptyDesk = LineupDesk.openEmpty(matchSquad, config);
        Squad squad = userSide.squad();
        LineupDesk completeDesk = withCompleteLetters(emptyDesk, squad);
        LineupDesk styledDesk = completeDesk.chooseStyle(styleIndex);
        LineupDraft draft = styledDesk.completeDraft().orElseThrow();
        List<Player> youth = styledDesk.matchSquad().youth();
        season.confirmUserLineup(draft, youth);
        return season;
    }

    private Season saveAndLoad(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        ByteArrayInputStream savedStream = new ByteArrayInputStream(saved);
        return reader.read(savedStream);
    }

    private Team userTeamOfThePreparedMatch(Season season, Fixture fixture) {
        FixtureSides sides = sidesOf(season, fixture);
        FixtureSide home = sides.home();
        FixtureSide away = sides.away();
        MatchPreparation preparation = MatchPreparation.standard();
        Squad homeSquad = home.squad();
        Squad awaySquad = away.squad();
        PreparedMatch prepared = preparation.prepare(homeSquad, awaySquad, home.selection(), away.selection());
        boolean userPlaysAtHome = fixture.home().equals(USER_TEAM);
        return userPlaysAtHome ? prepared.home() : prepared.away();
    }

    private FixtureSide userSideOfTheFirstRound() {
        League league = league();
        Season season = new Season(league);
        Fixture fixture = season.userFixtureOfNextRound().orElseThrow();
        FixtureSides sides = sidesOf(season, fixture);
        boolean userPlaysAtHome = fixture.home().equals(USER_TEAM);
        return userPlaysAtHome ? sides.home() : sides.away();
    }

    private FixtureSides sidesOf(Season season, Fixture fixture) {
        long leagueSeed = season.league().seed();
        long seed = seedDeriver.seedOf(leagueSeed, FIRST_ROUND, fixture);
        return assembler.assemble(season, FIRST_ROUND, seed, fixture);
    }

    private LineupDesk withCompleteLetters(LineupDesk desk, Squad squad) {
        LineupDesk updated = assignLetters(desk, squad, Role.GOALKEEPER, 1, LineupLetter.GOALKEEPER);
        updated = assignLetters(updated, squad, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        updated = assignLetters(updated, squad, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        updated = assignLetters(updated, squad, Role.FORWARD, 2, LineupLetter.FORWARD);
        int benchSize = config.maximumBenchSize();
        return assignReserves(updated, squad, benchSize);
    }

    private LineupDesk assignLetters(LineupDesk desk, Squad squad, Role role, int count, LineupLetter letter) {
        LineupDesk updated = desk;
        for (int number = 1; number <= count; number++) {
            Player player = RosterSquads.player(squad, role, number);
            int index = squad.players().indexOf(player);
            updated = updated.selectLetter(letter).tapPlayer(index);
        }
        return updated;
    }

    private LineupDesk assignReserves(LineupDesk desk, Squad squad, int count) {
        LineupDesk updated = desk;
        int assigned = 0;
        for (int index = 0; index < squad.players().size() && assigned < count; index++) {
            Player player = updated.playerAt(index);
            if (updated.draft().letterOf(player).isEmpty()) {
                updated = updated.selectLetter(LineupLetter.RESERVE).tapPlayer(index);
                assigned++;
            }
        }
        return updated;
    }

    private static League league() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, USER_TEAM, "Verdi", "Blu", "Gialli");
        List<LeagueGroup> groups = List.of(group);
        return new League(LEAGUE_SEED, groups, USER_TEAM);
    }
}
