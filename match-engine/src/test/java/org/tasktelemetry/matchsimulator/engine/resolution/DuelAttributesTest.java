package org.tasktelemetry.matchsimulator.engine.resolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestConfigs;
import org.tasktelemetry.matchsimulator.engine.TestResolvers;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.pitch.PitchLayout;
import org.tasktelemetry.matchsimulator.engine.pitch.Zone;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.resolution.fatigue.FatiguePenalty;
import org.tasktelemetry.matchsimulator.engine.state.MatchState;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class DuelAttributesTest {

    private static final double EXACT = 1e-9;
    private static final double STRENGTH_FACTOR = 1.05;
    private static final PlayerAttributes ATTRIBUTES = TestTeams.withDuelAttributes(60, 55, 45, 40);

    private final EngineConfig config = EngineConfig.defaults();
    private final FatiguePenalty fatigue = TestResolvers.fatiguePenalty(config);

    @ParameterizedTest
    @CsvSource({
            "PASSING, 60, 40",
            "DRIBBLING, 55, 45",
            "CROSS, 60, 40",
            "AERIAL, 50, 50",
            "PACE, 50, 50"})
    void theStrengthFactorOfTheTeamMultipliesTheAttackAndTheDefenceOfItsPlayers(DuelAttributes duel,
            double attack, double defence) {
        TeamOnPitch stronger = teamWithStrengthFactor(STRENGTH_FACTOR);
        Player player = stronger.players().getFirst();

        double attackValue = duel.attackOf(stronger, player, fatigue);
        double defenceValue = duel.defenceOf(stronger, player, fatigue);

        assertThat(attackValue).isCloseTo(attack * STRENGTH_FACTOR, within(EXACT));
        assertThat(defenceValue).isCloseTo(defence * STRENGTH_FACTOR, within(EXACT));
    }

    @Test
    void theNeutralStrengthFactorLeavesTheAttributeUntouched() {
        TeamOnPitch neutral = teamWithStrengthFactor(Team.NEUTRAL_STRENGTH_FACTOR);
        Player player = neutral.players().getFirst();

        double attackValue = DuelAttributes.PASSING.attackOf(neutral, player, fatigue);

        assertThat(attackValue).isEqualTo(60.0);
    }

    @Test
    void theStrengthFactorDoesNotChangeTheShootingMultiplier() {
        Matchups matchups = TestResolvers.matchups(TestConfigs.withoutHomeAdvantage(config), PitchLayout.standard(),
                new MatchRandom(1L));
        MatchState state = openPlayInTheOpponentBox();
        TeamOnPitch neutral = teamWithStrengthFactor(Team.NEUTRAL_STRENGTH_FACTOR);
        TeamOnPitch stronger = teamWithStrengthFactor(STRENGTH_FACTOR);
        Player neutralShooter = neutral.playersIn(Role.FORWARD).getFirst();
        Player strongerShooter = stronger.playersIn(Role.FORWARD).getFirst();

        double neutralShooting = matchups.shootingMultiplier(state, neutral, neutralShooter);
        double strongerShooting = matchups.shootingMultiplier(state, stronger, strongerShooter);

        assertThat(strongerShooting).isEqualTo(neutralShooting);
    }

    private TeamOnPitch teamWithStrengthFactor(double factor) {
        List<Player> starters = TestTeams.squad("T", "S", ATTRIBUTES, 1, 4, 4, 2);
        Team team = new Team("T", PlayStyle.BALANCED, starters, List.of()).withStrengthFactor(factor);
        return TeamOnPitch.startingWith(team);
    }

    private MatchState openPlayInTheOpponentBox() {
        PitchLayout layout = PitchLayout.standard();
        Zone zone = layout.zones().stream()
                .filter(candidate -> layout.roleOf(candidate, MatchSide.AWAY) == ZoneRole.OPPONENT_BOX)
                .findFirst()
                .orElseThrow();
        return MatchState.openPlay(MatchSide.AWAY, zone);
    }
}
