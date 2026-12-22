package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.management.morale.LeagueMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingChoice;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingProfile;
import org.tasktelemetry.matchsimulator.league.management.morale.TrainingStatus;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;

class FixtureSidesAssemblerTrainingTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int FIRST_ROUND = 1;
    private static final String USER_TEAM = "Rossi";

    private final FixtureSidesAssembler assembler = FixtureSidesAssembler.standard();
    private final MatchSeedDeriver seedDeriver = new MatchSeedDeriver();

    @Test
    void theFactorOfThePendingChoiceReachesTheSelectionOfTheUserOnly() {
        Season season = new Season(league());
        Fixture fixture = season.userFixtureOfNextRound().orElseThrow();
        String opponent = fixture.home().equals(USER_TEAM) ? fixture.away() : fixture.home();
        LeagueMorale morale = LeagueMorale.neutral()
                .with(USER_TEAM, new TeamMorale(1000, 0, 0))
                .with(opponent, new TeamMorale(0, 0, 0));
        season.recordMorale(morale);
        TrainingStatus pending = TrainingStatus.free().choosing(TrainingChoice.EXTRA_TRAINING,
                TrainingProfile.defaults());
        season.recordTraining(pending);
        long seed = seedDeriver.seedOf(LEAGUE_SEED, FIRST_ROUND, fixture);

        FixtureSides sides = assembler.assemble(season, FIRST_ROUND, seed, fixture);

        assertThat(strengthFactorOf(sides, USER_TEAM)).isCloseTo(1.0506, within(1e-9));
        assertThat(strengthFactorOf(sides, opponent)).isEqualTo(0.970);
    }

    private double strengthFactorOf(FixtureSides sides, String teamName) {
        FixtureSide home = sides.home();
        FixtureSide away = sides.away();
        FixtureSide side = home.squad().name().equals(teamName) ? home : away;
        return side.selection().strengthFactor();
    }

    private static League league() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, USER_TEAM, "Verdi", "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), USER_TEAM);
    }
}
