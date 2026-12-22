package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamStrengthFactorRule;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

class MoraleMatchEffectTest {

    private static final int TEAM_COUNT = 8;
    private static final int ROUND_COUNT = 6;
    private static final int NEUTRAL_BAND_TOP_TENTHS = 533;

    private final MatchSeedDeriver seedDeriver = new MatchSeedDeriver();

    @Test
    void withEveryTeamAtTheNeutralTheRoundIsTheSameWithAndWithoutTheMorale() {
        League league = MoraleLeagues.eightTeamsWithoutUser();
        Season withMorale = Season.started(league);
        Season withoutMorale = Season.started(league);
        LeagueSimulator standard = LeagueSimulator.standard();
        LeagueSimulator neutral = LeagueSimulator.standard(TeamStrengthFactorRule.withoutMorale());

        standard.simulateRound(withMorale);
        neutral.simulateRound(withoutMorale);

        assertThat(withMorale.closedResults()).isEqualTo(withoutMorale.closedResults());
    }

    @Test
    void aMatchAssembledAfterTheWaitingCupTurnIsSettledCarriesTheMoraleItGave() {
        League league = MoraleLeagues.eightTeamsWithoutUser();
        Season season = seasonWaitingForTheFirstCupTurn(league);
        TeamStrengthFactorRule rule = TeamStrengthFactorRule.standard();
        LeagueSimulator simulator = LeagueSimulator.standard();

        simulator.simulateWaitingCupTurnWithoutTheUser(season);

        CupTie firstTie = season.cup().closedTurns().getFirst().ties().getFirst();
        String winner = firstTie.winner();
        String loser = firstTie.loser();
        Fixture fixture = new Fixture(loser, winner);
        FixtureSides sides = assembleNextRound(season, fixture);
        assertThat(rule.factorOf(season, winner)).isGreaterThan(1.0);
        assertThat(sides.away().selection().strengthFactor()).isEqualTo(rule.factorOf(season, winner));
    }

    @Test
    void aMatchAssembledBeforeTheWaitingCupTurnIsSettledStillHasTheOldMorale() {
        League league = MoraleLeagues.eightTeamsWithoutUser();
        Season season = seasonWaitingForTheFirstCupTurn(league);
        Fixture fixture = firstCupFixtureOf(season);

        FixtureSides sides = assembleNextRound(season, fixture);

        assertThat(sides.home().selection().strengthFactor()).isEqualTo(1.0);
        assertThat(sides.away().selection().strengthFactor()).isEqualTo(1.0);
    }

    private FixtureSides assembleNextRound(Season season, Fixture fixture) {
        FixtureSidesAssembler assembler = FixtureSidesAssembler.standard();
        int round = season.nextRound();
        long seed = seedDeriver.seedOf(season.league().seed(), round, fixture);
        return assembler.assemble(season, round, seed, fixture);
    }

    private Season seasonWaitingForTheFirstCupTurn(League league) {
        List<MatchResult> firstRound = drawsOfRound(league, 1);
        List<List<MatchResult>> rounds = List.of(firstRound);
        CupSchedule schedule = CupSchedule.spreadOver(TEAM_COUNT, ROUND_COUNT);
        Cup cup = Cup.scheduled(schedule);
        Season season = new Season(league, rounds, Absences.none(), cup);
        season.recordMorale(everyTeamAtTheTopOfTheNeutralBand(league));
        return season;
    }

    private LeagueMorale everyTeamAtTheTopOfTheNeutralBand(League league) {
        LeagueMorale morale = LeagueMorale.neutral();
        for (String teamName : MoraleLeagues.namesOfTheTeams(league)) {
            morale = morale.with(teamName, new TeamMorale(NEUTRAL_BAND_TOP_TENTHS, 0, 0));
        }
        return morale;
    }

    private Fixture firstCupFixtureOf(Season season) {
        List<String> survivors = new ArrayList<>(season.cupSurvivors());
        return new Fixture(survivors.get(0), survivors.get(1));
    }

    private List<MatchResult> drawsOfRound(League league, int round) {
        return league.groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
    }
}
