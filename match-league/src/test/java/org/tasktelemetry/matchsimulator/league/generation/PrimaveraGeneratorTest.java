package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class PrimaveraGeneratorTest {

    private static final StarScale LEAGUE_SCALE = new StarScale(35, 60);
    private static final StarScale HIGHER_SCALE = new StarScale(62, 88);
    private static final List<Role> ALL_ROLES = List.of(
            Role.GOALKEEPER, Role.DEFENDER, Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD);

    private final PrimaveraGenerator generator = new PrimaveraGenerator(PrimaveraProfile.defaults(), LEAGUE_SCALE);

    @Test
    void everyPlayerHasOneStarOnTheScaleOfTheLeague() {
        StarRater rater = new StarRater(LEAGUE_SCALE);

        for (Player player : manyPlayers(generator)) {
            assertThat(rater.starsOf(player)).isEqualTo(1);
        }
    }

    @Test
    void everyPlayerHasOneStarAlsoOnADifferentScale() {
        PrimaveraGenerator onHigherScale = new PrimaveraGenerator(PrimaveraProfile.defaults(), HIGHER_SCALE);
        StarRater rater = new StarRater(HIGHER_SCALE);

        for (Player player : manyPlayers(onHigherScale)) {
            assertThat(rater.starsOf(player)).isEqualTo(1);
        }
    }

    @Test
    void agesStayBetweenFifteenAndSeventeen() {
        assertThat(manyPlayers(generator)).allSatisfy(player ->
                assertThat(player.age()).isBetween(15, 17));
    }

    @Test
    void everyAttributeIsBetweenTheFloorMinusTheSpreadAndTheFloor() {
        assertThat(manyPlayers(generator)).allSatisfy(player ->
                assertThat(attributesOf(player)).allSatisfy(value -> assertThat(value).isBetween(32, 35)));
    }

    @Test
    void attributesNeverGoBelowTheMinimumOfTheScale() {
        StarScale lowScale = new StarScale(PlayerAttributes.MIN_VALUE + 1, 20);
        PrimaveraGenerator onLowScale = new PrimaveraGenerator(PrimaveraProfile.defaults(), lowScale);

        assertThat(manyPlayers(onLowScale)).allSatisfy(player ->
                assertThat(attributesOf(player)).allSatisfy(value ->
                        assertThat(value).isBetween(PlayerAttributes.MIN_VALUE, PlayerAttributes.MIN_VALUE + 1)));
    }

    @Test
    void withoutSpreadEveryAttributeIsTheFloor() {
        PrimaveraProfile noSpread = new PrimaveraProfile(15, 17, 0, "Primavera %d.%d");
        PrimaveraGenerator flat = new PrimaveraGenerator(noSpread, LEAGUE_SCALE);

        assertThat(manyPlayers(flat)).allSatisfy(player ->
                assertThat(attributesOf(player)).containsOnly(35));
    }

    @Test
    void theSameInputGivesTheSamePlayers() {
        List<Player> first = generator.generate(ALL_ROLES, 9, List.of(), 123L);
        List<Player> second = new PrimaveraGenerator(PrimaveraProfile.defaults(), LEAGUE_SCALE)
                .generate(ALL_ROLES, 9, List.of(), 123L);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void aDifferentSeedGivesDifferentPlayers() {
        List<Player> first = generator.generate(ALL_ROLES, 9, List.of(), 123L);
        List<Player> second = generator.generate(ALL_ROLES, 9, List.of(), 124L);

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void playersTakeTheRolesGivenInTheSameOrder() {
        List<Player> youth = generator.generate(ALL_ROLES, 9, List.of(), 5L);

        assertThat(youth).extracting(Player::role).containsExactlyElementsOf(ALL_ROLES);
    }

    @Test
    void namesCarryTheRoundAndAProgressiveNumber() {
        List<Player> youth = generator.generate(ALL_ROLES, 9, List.of(), 5L);

        assertThat(youth).extracting(Player::name)
                .containsExactly("Primavera 9.1", "Primavera 9.2", "Primavera 9.3", "Primavera 9.4",
                        "Primavera 9.5");
    }

    @Test
    void namesAlreadyTakenAreSkipped() {
        List<String> taken = List.of("Primavera 9.1", "Primavera 9.3", "Rossi");

        List<Player> youth = generator.generate(List.of(Role.DEFENDER, Role.FORWARD, Role.FORWARD), 9, taken, 5L);

        assertThat(youth).extracting(Player::name)
                .containsExactly("Primavera 9.2", "Primavera 9.4", "Primavera 9.5");
    }

    @Test
    void noRolesGiveNoPlayers() {
        assertThat(generator.generate(List.of(), 9, List.of(), 5L)).isEmpty();
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> new PrimaveraGenerator(null, LEAGUE_SCALE))
                .withMessageContaining("profile");
        assertThatNullPointerException().isThrownBy(() -> new PrimaveraGenerator(PrimaveraProfile.defaults(), null))
                .withMessageContaining("scale");
        assertThatNullPointerException().isThrownBy(() -> generator.generate(null, 1, List.of(), 1L))
                .withMessageContaining("roles");
        assertThatNullPointerException().isThrownBy(() -> generator.generate(ALL_ROLES, 1, null, 1L))
                .withMessageContaining("taken names");
    }

    private List<Player> manyPlayers(PrimaveraGenerator source) {
        List<Player> players = new ArrayList<>();
        for (long seed = 1; seed <= 60; seed++) {
            players.addAll(source.generate(ALL_ROLES, 3, List.of(), seed));
        }
        return players;
    }

    private List<Integer> attributesOf(Player player) {
        PlayerAttributes attributes = player.attributes();
        return List.of(attributes.passing(), attributes.dribbling(), attributes.shooting(), attributes.tackling(),
                attributes.positioning(), attributes.pace(), attributes.aerial(), attributes.goalkeeping(),
                attributes.stamina());
    }
}
