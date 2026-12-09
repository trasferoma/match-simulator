package org.tasktelemetry.matchsimulator.league.simulation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Arrays;
import java.util.List;
import java.util.function.UnaryOperator;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.seed.MatchSeedDeriver;
import org.tasktelemetry.matchsimulator.live.MatchPreparation;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;

class FixtureSidesAssemblerStyleTest {

    private static final long LEAGUE_SEED = 77L;
    private static final int FIRST_ROUND = 1;

    private final FixtureSidesAssembler assembler = FixtureSidesAssembler.standard();
    private final MatchSeedDeriver seedDeriver = new MatchSeedDeriver();
    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final League league = league();

    @ParameterizedTest
    @EnumSource(PlayStyle.class)
    void theRememberedStyleReachesTheSelectionOfTheUserSide(PlayStyle remembered) {
        Season season = seasonRemembering(draft -> draft.withStyle(remembered));

        FixtureSide userSide = userSideOf(season);

        LineupDraft lineup = userSide.selection().humanLineup().orElseThrow();
        assertThat(lineup.style()).contains(remembered);
    }

    @Test
    void aRememberedLineupWithoutStyleReachesTheSelectionOnAutomatic() {
        Season season = seasonRemembering(draft -> draft);

        FixtureSide userSide = userSideOf(season);

        LineupDraft lineup = userSide.selection().humanLineup().orElseThrow();
        assertThat(lineup.style()).isEmpty();
    }

    @ParameterizedTest
    @EnumSource(PlayStyle.class)
    void theUserTeamOfTheSimulatedMatchIsBornWithTheRememberedStyle(PlayStyle remembered) {
        Season season = seasonRemembering(draft -> draft.withStyle(remembered));

        PreparedMatch prepared = preparedMatchOf(season);

        assertThat(prepared.home().style()).isEqualTo(remembered);
    }

    @Test
    void withAutomaticTheSimulatedMatchIsTheSameAsWithTheStyleTheAutomaticChoiceTakes() {
        Season automatic = seasonRemembering(LineupDraft::withAutomaticStyle);
        PlayStyle takenByTheAutomaticChoice = preparedMatchOf(automatic).home().style();
        Season explicit = seasonRemembering(draft -> draft.withStyle(takenByTheAutomaticChoice));
        Fixture fixture = automatic.userFixtureOfNextRound().orElseThrow();

        SimulatedFixture automaticMatch = simulator.playFixture(automatic, FIRST_ROUND, fixture);
        SimulatedFixture explicitMatch = simulator.playFixture(explicit, FIRST_ROUND, fixture);

        assertThat(explicitMatch).isEqualTo(automaticMatch);
    }

    @Test
    void aRememberedStyleThatDiffersFromTheAutomaticChoiceChangesTheUserTeamOnly() {
        Season automatic = seasonRemembering(LineupDraft::withAutomaticStyle);
        PlayStyle takenByTheAutomaticChoice = preparedMatchOf(automatic).home().style();
        PlayStyle other = anyStyleOtherThan(takenByTheAutomaticChoice);
        Season styled = seasonRemembering(draft -> draft.withStyle(other));

        PreparedMatch withAutomatic = preparedMatchOf(automatic);
        PreparedMatch withStyle = preparedMatchOf(styled);

        assertThat(withStyle.home().style()).isEqualTo(other);
        assertThat(withStyle.away()).isEqualTo(withAutomatic.away());
    }

    private PlayStyle anyStyleOtherThan(PlayStyle excluded) {
        return Arrays.stream(PlayStyle.values())
                .filter(style -> style != excluded)
                .findFirst()
                .orElseThrow();
    }

    private PreparedMatch preparedMatchOf(Season season) {
        Fixture fixture = season.userFixtureOfNextRound().orElseThrow();
        FixtureSides sides = sidesOf(season, fixture);
        FixtureSide home = sides.home();
        FixtureSide away = sides.away();
        MatchPreparation preparation = MatchPreparation.standard();
        return preparation.prepare(home.squad(), away.squad(), home.selection(), away.selection());
    }

    private FixtureSide userSideOf(Season season) {
        Fixture fixture = season.userFixtureOfNextRound().orElseThrow();
        FixtureSides sides = sidesOf(season, fixture);
        return sides.home();
    }

    private FixtureSides sidesOf(Season season, Fixture fixture) {
        long seed = seedDeriver.seedOf(season.league().seed(), FIRST_ROUND, fixture);
        return assembler.assemble(season, FIRST_ROUND, seed, fixture);
    }

    private Season seasonRemembering(UnaryOperator<LineupDraft> shaping) {
        Season season = new Season(league);
        Fixture fixture = season.userFixtureOfNextRound().orElseThrow();
        FixtureSides sides = sidesOf(season, fixture);
        FixtureSide userSide = sides.home();
        List<Player> unavailable = userSide.matchSquad().unavailable();
        LineupDraft available = RememberedLineups.ofThePlayersAvailableIn(userSide.squad(), unavailable);
        LineupDraft shaped = shaping.apply(available);
        season.confirmUserLineup(shaped, userSide.youth());
        return season;
    }

    private static League league() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, "Rossi", "Verdi", "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), "Rossi");
    }
}
