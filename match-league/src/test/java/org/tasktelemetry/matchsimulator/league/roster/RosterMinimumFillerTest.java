package org.tasktelemetry.matchsimulator.league.roster;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.generation.DevelopmentTraitsGenerator;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementProfile;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameSelector;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;

class RosterMinimumFillerTest {

    private static final String CLUB = "Valdoria Dragons";
    private static final long SEED = 42L;

    private final RosterLimitsProfile limits = MarketProfile.defaults().roster();
    private final RosterLimitRule rule = RosterLimitRule.of(limits);
    private final RosterMinimumFiller filler = RosterMinimumFiller.of(limits, ReplacementPlayerGenerator.standard());

    @Test
    void aRosterOfSixteenWithASingleGoalkeeperGetsTheGoalkeeperFirstAndThenTheTotal() {
        Squad squad = RosterSquads.squad(CLUB, 1, 6, 6, 3);

        List<Player> added = filler.fill(squad, List.of(), SEED);

        assertThat(added).extracting(Player::role).containsExactly(Role.GOALKEEPER, Role.DEFENDER);
        Squad completed = withPlayers(squad, added);
        assertThat(completed.players()).hasSize(limits.minimumPlayers());
        assertThat(rule.isBelowMinimum(completed)).isFalse();
    }

    @Test
    void aRosterWithinTheMinimumsIsLeftAlone() {
        Squad squad = RosterSquads.squad(CLUB, 2, 6, 6, 4);

        assertThat(filler.fill(squad, List.of(), SEED)).isEmpty();
    }

    @Test
    void theTotalIsRestoredInTheRoleFarthestFromItsTargetEachTime() {
        Squad squad = RosterSquads.squad(CLUB, 2, 5, 5, 3);

        List<Player> added = filler.fill(squad, List.of(), SEED);

        assertThat(added).extracting(Player::role)
                .containsExactly(Role.DEFENDER, Role.DEFENDER, Role.MIDFIELDER);
    }

    @Test
    void theYoungstersHaveFreeNamesAgainstTheSquadAndTheGivenNames() {
        NameCatalog small = new NameCatalog(
                List.of("Valdoria"), List.of("Dragons"), List.of("Marco"),
                List.of("Abbadessa", "Bellini", "Conti", "Dorigo"));
        NameSelector selector = new NameSelector(small, new MatchRandom(1L));
        ReplacementPlayerGenerator smallGenerator = new ReplacementPlayerGenerator(ReplacementProfile.defaults(),
                RoleProfiles.defaults(), DevelopmentTraitsGenerator.standard(), selector);
        RosterMinimumFiller smallFiller = RosterMinimumFiller.of(limits, smallGenerator);
        Squad squad = RosterSquads.squad(CLUB, 2, 6, 6, 2);
        List<String> takenNames = List.of("Marco Abbadessa", "Marco Bellini");

        List<Player> added = smallFiller.fill(squad, takenNames, SEED);

        assertThat(added).extracting(Player::name).containsExactlyInAnyOrder("Marco Conti", "Marco Dorigo");
    }

    @Test
    void theYoungstersNeverRepeatANameOfTheSquadOrOfTheirOwn() {
        Squad squad = RosterSquads.squad(CLUB, 1, 1, 1, 1);

        List<Player> added = filler.fill(squad, List.of("Taken Name"), SEED);

        List<String> addedNames = added.stream()
                .map(Player::name)
                .toList();
        List<String> squadNames = squad.players().stream()
                .map(Player::name)
                .toList();
        assertThat(addedNames).doesNotHaveDuplicates().doesNotContainAnyElementsOf(squadNames)
                .doesNotContain("Taken Name");
    }

    @Test
    void theSameSeedGivesTheSameYoungstersAndAnotherFillerAgrees() {
        Squad squad = RosterSquads.squad(CLUB, 1, 6, 6, 3);
        RosterMinimumFiller anotherFiller = RosterMinimumFiller.of(limits, ReplacementPlayerGenerator.standard());

        List<Player> first = filler.fill(squad, List.of(), SEED);
        List<Player> second = filler.fill(squad, List.of(), SEED);
        List<Player> fromAnother = anotherFiller.fill(squad, List.of(), SEED);

        assertThat(second).isEqualTo(first);
        assertThat(fromAnother).isEqualTo(first);
    }

    @Test
    void theReplacementsNeededAndTheRoleToRestoreAgreeWithTheFill() {
        List<Squad> squads = List.of(
                RosterSquads.squad(CLUB, 1, 6, 6, 3),
                RosterSquads.squad(CLUB, 2, 6, 6, 3),
                RosterSquads.squad(CLUB, 2, 5, 5, 3),
                RosterSquads.squad(CLUB, 1, 1, 1, 1),
                RosterSquads.squad(CLUB, 1, 6, 6, 5),
                RosterSquads.squad(CLUB, 2, 6, 6, 4),
                RosterSquads.squad(CLUB, 3, 8, 7, 4));

        for (Squad squad : squads) {
            List<Player> added = filler.fill(squad, List.of(), SEED);

            assertThat(rule.replacementsNeeded(squad)).isEqualTo(added.size());
            assertThat(rule.roleToRestore(squad)).isEqualTo(roleOfFirst(added));
        }
    }

    @Test
    void theFillerNeedsItsCollaboratorsAndItsArguments() {
        Squad squad = RosterSquads.fullRoster(CLUB);

        assertThatNullPointerException().isThrownBy(() -> RosterMinimumFiller.of(null,
                ReplacementPlayerGenerator.standard()));
        assertThatNullPointerException().isThrownBy(() -> RosterMinimumFiller.of(limits, null));
        assertThatNullPointerException().isThrownBy(() -> filler.fill(null, List.of(), SEED));
        assertThatNullPointerException().isThrownBy(() -> filler.fill(squad, null, SEED));
    }

    private static Optional<Role> roleOfFirst(List<Player> added) {
        return added.stream()
                .findFirst()
                .map(Player::role);
    }

    private static Squad withPlayers(Squad squad, List<Player> added) {
        List<Player> players = new ArrayList<>(squad.players());
        players.addAll(added);
        return new Squad(squad.name(), squad.coach(), players);
    }
}
