package org.tasktelemetry.matchsimulator.league.evolution;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.NumberedTeams;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.league.rating.SeasonPerformance;

class RosterEvolverTest {

    private static final String TEAM = "Reds";
    private static final int STABLE_AGE = 27;
    private static final int CERTAIN_RETIREMENT_AGE = 36;
    private static final int ROSTER_SIZE = 18;
    private static final int SEEDS = 100;
    private static final long SEASON_SEED = 4242L;
    private static final PlayerAttributes BALANCED = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);
    private static final List<Role> OUTFIELD_ROLES = List.of(Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD);

    private final EvolutionProfile profile = EvolutionProfile.defaults();
    private final RosterEvolver evolver = new RosterEvolver(
            new PlayerEvolver(profile),
            new RetirementRule(profile),
            ReplacementPlayerGenerator.standard(),
            profile);

    @Test
    void aRosterWithoutRetirementsKeepsNamesRolesAndOrderAndEveryoneGrowsOlderByOneYear() {
        Squad squad = squadOfAges(ROSTER_SIZE, STABLE_AGE);

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED);

        assertThat(evolution.retired()).isEmpty();
        assertThat(evolution.arrived()).isEmpty();
        assertThat(evolution.evolved()).hasSize(ROSTER_SIZE);
        assertThat(namesOf(evolution.squad().players())).isEqualTo(namesOf(squad.players()));
        assertThat(rolesOf(evolution.squad().players())).isEqualTo(rolesOf(squad.players()));
        assertThat(evolution.squad().players())
                .allSatisfy(player -> assertThat(player.age()).isEqualTo(STABLE_AGE + 1));
    }

    @Test
    void theNewSquadKeepsTheNameAndTheCoach() {
        Squad squad = squadOfAges(ROSTER_SIZE, STABLE_AGE);

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED);

        assertThat(evolution.teamName()).isEqualTo(TEAM);
        assertThat(evolution.squad().name()).isEqualTo(TEAM);
        CoachProfile coach = squad.coach();
        assertThat(evolution.squad().coach()).isEqualTo(coach);
    }

    @Test
    void aPlayerOfCertainAgeIsReplacedInTheSamePositionByAYoungPlayerOfTheSameRole() {
        int retiringPosition = 7;
        Squad squad = squadWithOneVeteranAt(retiringPosition);

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED);

        Player veteran = squad.players().get(retiringPosition);
        Player newcomer = evolution.squad().players().get(retiringPosition);
        assertThat(evolution.retired()).containsExactly(veteran);
        assertThat(evolution.arrived()).containsExactly(newcomer);
        assertThat(newcomer.role()).isEqualTo(veteran.role());
        assertThat(newcomer.age()).isBetween(16, 19);
        assertThat(newcomer.name()).isNotEqualTo(veteran.name());
        assertThat(evolution.evolved()).hasSize(ROSTER_SIZE - 1);
    }

    @Test
    void theSurvivorsKeepTheirPositionsAroundTheNewcomer() {
        int retiringPosition = 3;
        Squad squad = squadWithOneVeteranAt(retiringPosition);

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED);

        List<Player> before = squad.players();
        List<Player> after = evolution.squad().players();
        for (int position = 0; position < ROSTER_SIZE; position++) {
            if (position != retiringPosition) {
                assertThat(after.get(position).name()).isEqualTo(before.get(position).name());
            }
        }
    }

    @Test
    void aRosterWhereEveryoneRetiresIsRebuiltWithSameSizeRolesAndDistinctNamesOnManySeeds() {
        Squad squad = squadOfAges(ROSTER_SIZE, CERTAIN_RETIREMENT_AGE);

        for (long seed = 0; seed < SEEDS; seed++) {
            RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, seed);

            List<Player> players = evolution.squad().players();
            assertThat(players).hasSize(ROSTER_SIZE);
            assertThat(rolesOf(players)).isEqualTo(rolesOf(squad.players()));
            assertThat(namesOf(players)).doesNotHaveDuplicates();
            assertThat(evolution.retired()).hasSize(ROSTER_SIZE);
            assertThat(evolution.arrived()).isEqualTo(players);
            assertThat(evolution.evolved()).isEmpty();
        }
    }

    @Test
    void aRosterWithManyRetiredNeverRepeatsANameAmongSurvivorsAndNewcomers() {
        List<Integer> ages = IntStream.range(0, ROSTER_SIZE)
                .mapToObj(position -> position % 2 == 0 ? CERTAIN_RETIREMENT_AGE : STABLE_AGE)
                .toList();
        Squad squad = squadOfAges(ages);

        for (long seed = 0; seed < SEEDS; seed++) {
            RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, seed);

            assertThat(namesOf(evolution.squad().players())).doesNotHaveDuplicates();
            assertThat(evolution.arrived()).hasSize(ROSTER_SIZE / 2);
        }
    }

    @Test
    void theSameInputsGiveTheSameEvolution() {
        Squad squad = squadWithOneVeteranAt(5);

        RosterEvolution first = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED);
        RosterEvolution second = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void aDifferentSeasonSeedGivesADifferentEvolution() {
        Squad squad = squadWithOneVeteranAt(5);

        RosterEvolution first = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, 1L);
        RosterEvolution second = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, 2L);

        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void theSquadGivenIsNotModified() {
        Squad squad = squadWithOneVeteranAt(5);
        List<Player> playersBefore = squad.players();

        evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED);

        assertThat(squad.players()).isEqualTo(playersBefore);
    }

    @Test
    void aPlayerAboveTheTeamAverageGainsAndOneBelowLoses() {
        Squad squad = squadOfAges(4, STABLE_AGE);
        RatingLedger ledger = ledgerWithRatings(squad, 80, 50);

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), ledger, SEASON_SEED);

        PlayerEvolution high = evolution.evolved().get(0);
        PlayerEvolution low = evolution.evolved().get(1);
        assertThat(high.resultsStep()).isEqualTo(2);
        assertThat(low.resultsStep()).isEqualTo(-2);
        assertThat(high.after().attributes().passing()).isEqualTo(52);
        assertThat(low.after().attributes().passing()).isEqualTo(48);
    }

    @Test
    void aPlayerWithoutVotesGetsNoResultsStep() {
        Squad squad = squadOfAges(4, STABLE_AGE);

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED);

        assertThat(evolution.evolved()).allSatisfy(player -> assertThat(player.resultsStep()).isZero());
    }

    @Test
    void aPlayerBelowTheMinimumMinutesGetsNoResultsStepEvenWithAnExtremeAverage() {
        Squad squad = squadOfAges(4, STABLE_AGE);
        int minutesBelowTheMinimum = profile.results().minimumSeasonMinutes() - 1;
        Map<PlayerId, SeasonPerformance> entries = new LinkedHashMap<>();
        entries.put(PlayerId.of(1), performanceOf(1000, 90));
        entries.put(PlayerId.of(2), performanceOf(minutesBelowTheMinimum, 100));
        RatingLedger ledger = RatingLedger.of(entries);

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), ledger, SEASON_SEED);

        assertThat(evolution.evolved().get(1).resultsStep()).isZero();
    }

    @Test
    void aNullSquadOrLedgerIsRejected() {
        Squad squad = squadOfAges(4, STABLE_AGE);

        assertThatNullPointerException().isThrownBy(() -> evolver.evolve(null, RatingLedger.EMPTY, 1L))
                .withMessageContaining("team");
        assertThatNullPointerException().isThrownBy(() -> evolver.evolve(NumberedTeams.numbered(squad), null, 1L))
                .withMessageContaining("ledger");
    }

    @Test
    void theRetirementsDecidedApartAreTheOnesOfTheEvolutionOnManySeeds() {
        List<Integer> ages = IntStream.range(0, ROSTER_SIZE)
                .mapToObj(position -> position % 3 == 0 ? CERTAIN_RETIREMENT_AGE : STABLE_AGE)
                .toList();
        Squad squad = squadOfAges(ages);

        for (long seed = 0; seed < SEEDS; seed++) {
            Set<String> decided = evolver.retirementsOf(squad, RatingLedger.EMPTY, seed);
            RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, seed);

            assertThat(decided).containsExactlyElementsOf(namesOf(evolution.retired()));
        }
    }

    @Test
    void theRetirementsDecidedApartFollowTheRosterOrder() {
        Squad squad = squadOfAges(ROSTER_SIZE, CERTAIN_RETIREMENT_AGE);

        Set<String> decided = evolver.retirementsOf(squad, RatingLedger.EMPTY, SEASON_SEED);

        assertThat(decided).containsExactlyElementsOf(namesOf(squad.players()));
    }

    @Test
    void aSquadWithoutVeteransHasNoRetirementsDecidedApart() {
        Squad squad = squadOfAges(ROSTER_SIZE, STABLE_AGE);

        assertThat(evolver.retirementsOf(squad, RatingLedger.EMPTY, SEASON_SEED)).isEmpty();
    }

    @Test
    void releasedPlayersAreReplacedInTheSamePositionAndRoleAndDoNotEvolve() {
        Squad squad = squadOfAges(ROSTER_SIZE, STABLE_AGE);
        Set<String> released = namesInOrder("P9", "P3");

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED, released);

        List<Player> before = squad.players();
        List<Player> after = evolution.squad().players();
        assertThat(evolution.retired()).isEmpty();
        assertThat(evolution.released()).containsExactly(before.get(3), before.get(9));
        assertThat(evolution.arrived()).containsExactly(after.get(3), after.get(9));
        assertThat(after.get(3).role()).isEqualTo(before.get(3).role());
        assertThat(after.get(9).role()).isEqualTo(before.get(9).role());
        assertThat(evolution.evolved()).hasSize(ROSTER_SIZE - 2);
        assertThat(namesOf(after)).doesNotHaveDuplicates();
        assertThat(namesOf(evolution.evolved().stream().map(PlayerEvolution::before).toList()))
                .doesNotContain("P3", "P9");
    }

    @Test
    void theSurvivorsOfAReleaseKeepTheirPositions() {
        Squad squad = squadOfAges(ROSTER_SIZE, STABLE_AGE);
        Set<String> released = namesInOrder("P5");

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED, released);

        for (int position = 0; position < ROSTER_SIZE; position++) {
            if (position != 5) {
                String before = squad.players().get(position).name();
                assertThat(evolution.squad().players().get(position).name()).isEqualTo(before);
            }
        }
    }

    @Test
    void aNameBothRetiredAndReleasedStaysRetiredOnly() {
        Squad squad = squadWithOneVeteranAt(5);
        Set<String> released = namesInOrder("P5", "P2");

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED, released);

        assertThat(namesOf(evolution.retired())).containsExactly("P5");
        assertThat(namesOf(evolution.released())).containsExactly("P2");
        assertThat(evolution.arrived()).hasSize(2);
        assertThat(evolution.evolved()).hasSize(ROSTER_SIZE - 2);
    }

    @Test
    void anUnknownReleasedNameIsRejected() {
        Squad squad = squadOfAges(ROSTER_SIZE, STABLE_AGE);
        Set<String> released = namesInOrder("Nobody");

        assertThatThrownBy(() -> evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED, released))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("released")
                .hasMessageContaining("Nobody");
    }

    @Test
    void anUnknownRetiredNameIsRejected() {
        Squad squad = squadOfAges(ROSTER_SIZE, STABLE_AGE);
        Set<String> retired = namesInOrder("Nobody");
        Set<String> released = namesInOrder();

        assertThatThrownBy(() -> evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED, retired, released))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("retired")
                .hasMessageContaining("Nobody");
    }

    @Test
    void retirementsAlreadyDecidedAreUsedAsGivenAndNotDecidedAgain() {
        Squad squad = squadWithOneVeteranAt(5);
        Set<String> retired = namesInOrder("P2");
        Set<String> released = namesInOrder();

        RosterEvolution evolution = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED, retired, released);

        assertThat(namesOf(evolution.retired())).containsExactly("P2");
        assertThat(namesOf(evolution.evolved().stream().map(PlayerEvolution::before).toList())).contains("P5");
        assertThat(evolution.arrived()).hasSize(1);
    }

    @Test
    void withoutReleasesTheEvolutionIsTheSameWhicheverOverloadIsUsed() {
        Squad squad = squadWithOneVeteranAt(5);
        Set<String> noNames = namesInOrder();
        Set<String> decided = evolver.retirementsOf(squad, RatingLedger.EMPTY, SEASON_SEED);

        RosterEvolution plain = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED);
        RosterEvolution withNoReleases = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED, noNames);
        RosterEvolution withDecided = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED, decided, noNames);

        assertThat(plain.released()).isEmpty();
        assertThat(withNoReleases).isEqualTo(plain);
        assertThat(withDecided).isEqualTo(plain);
    }

    @Test
    void theNullNamesOfTheLongerOverloadsAreRejected() {
        Squad squad = squadOfAges(4, STABLE_AGE);
        Set<String> noNames = namesInOrder();

        assertThatNullPointerException()
                .isThrownBy(() -> evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, 1L, null, noNames))
                .withMessageContaining("retired");
        assertThatNullPointerException()
                .isThrownBy(() -> evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, 1L, noNames, null))
                .withMessageContaining("released");
        assertThatNullPointerException().isThrownBy(() -> evolver.retirementsOf(null, RatingLedger.EMPTY, 1L))
                .withMessageContaining("squad");
    }

    @Test
    void withoutReplacementTheReleasedAndRetiredPlayersLeaveAndNobodyTakesTheirPlace() {
        Squad squad = squadWithOneVeteranAt(5);
        Set<String> retired = namesInOrder("P5");
        Set<String> released = namesInOrder("P9", "P3");

        RosterEvolution evolution = evolver.evolveWithoutReplacement(NumberedTeams.numbered(squad),
                RatingLedger.EMPTY, SEASON_SEED, retired, released);

        assertThat(namesOf(evolution.retired())).containsExactly("P5");
        assertThat(namesOf(evolution.released())).containsExactly("P3", "P9");
        assertThat(evolution.arrived()).isEmpty();
        assertThat(evolution.squad().players()).hasSize(ROSTER_SIZE - 3);
        assertThat(namesOf(evolution.squad().players())).doesNotContain("P3", "P5", "P9");
        assertThat(evolution.evolved()).hasSize(ROSTER_SIZE - 3);
    }

    @Test
    void withoutReplacementTheSurvivorsKeepTheirOrderAndEvolveAsWithTheReplacement() {
        Squad squad = squadOfAges(ROSTER_SIZE, STABLE_AGE);
        Set<String> noNames = namesInOrder();
        Set<String> released = namesInOrder("P4");

        RosterEvolution without = evolver.evolveWithoutReplacement(NumberedTeams.numbered(squad),
                RatingLedger.EMPTY, SEASON_SEED, noNames, released);
        RosterEvolution with = evolver.evolve(NumberedTeams.numbered(squad), RatingLedger.EMPTY, SEASON_SEED,
                noNames, released);

        assertThat(without.evolved()).isEqualTo(with.evolved());
        List<String> expectedOrder = namesOf(squad.players()).stream()
                .filter(name -> !name.equals("P4"))
                .toList();
        assertThat(namesOf(without.squad().players())).isEqualTo(expectedOrder);
    }

    @Test
    void withoutReplacementTheOnlyGoalkeeperWhoLeavesIsReplacedInTheSamePosition() {
        Squad squad = squadOfAges(ROSTER_SIZE, STABLE_AGE);
        Set<String> noNames = namesInOrder();
        Set<String> released = namesInOrder("P0", "P1");

        RosterEvolution evolution = evolver.evolveWithoutReplacement(NumberedTeams.numbered(squad),
                RatingLedger.EMPTY, SEASON_SEED, noNames, released);

        assertThat(namesOf(evolution.released())).containsExactly("P0", "P1");
        assertThat(evolution.arrived()).hasSize(1);
        Player keeper = evolution.arrived().getFirst();
        assertThat(keeper.role()).isEqualTo(Role.GOALKEEPER);
        assertThat(evolution.squad().players()).hasSize(ROSTER_SIZE - 1);
        assertThat(evolution.squad().players().getFirst()).isEqualTo(keeper);
    }

    @Test
    void withoutReplacementAnUnknownNameIsRejectedAndNullsAreRefused() {
        Squad squad = squadOfAges(ROSTER_SIZE, STABLE_AGE);
        Set<String> noNames = namesInOrder();
        Set<String> unknown = namesInOrder("Nobody");

        assertThatThrownBy(() -> evolver.evolveWithoutReplacement(NumberedTeams.numbered(squad),
                RatingLedger.EMPTY, SEASON_SEED, noNames, unknown))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("released")
                .hasMessageContaining("Nobody");
        assertThatNullPointerException()
                .isThrownBy(() -> evolver.evolveWithoutReplacement(null, RatingLedger.EMPTY, 1L, noNames, noNames))
                .withMessageContaining("team");
        assertThatNullPointerException()
                .isThrownBy(() -> evolver.evolveWithoutReplacement(NumberedTeams.numbered(squad), RatingLedger.EMPTY,
                        1L, null, noNames))
                .withMessageContaining("retired");
    }

    private static Set<String> namesInOrder(String... names) {
        return new LinkedHashSet<>(List.of(names));
    }

    private RatingLedger ledgerWithRatings(Squad squad, int firstTenths, int secondTenths) {
        int fullSeasonMinutes = profile.results().minimumSeasonMinutes() + 100;
        LeagueTeam team = NumberedTeams.numbered(squad);
        Map<PlayerId, SeasonPerformance> entries = new LinkedHashMap<>();
        entries.put(team.idOf(squad.players().get(0).name()), performanceOf(fullSeasonMinutes, firstTenths));
        entries.put(team.idOf(squad.players().get(1).name()), performanceOf(fullSeasonMinutes, secondTenths));
        return RatingLedger.of(entries);
    }

    private static SeasonPerformance performanceOf(int minutes, int averageTenths) {
        long ratingMinutes = (long) minutes * averageTenths;
        return new SeasonPerformance(10, minutes, ratingMinutes);
    }

    private static Squad squadWithOneVeteranAt(int position) {
        List<Integer> ages = IntStream.range(0, ROSTER_SIZE)
                .mapToObj(index -> index == position ? CERTAIN_RETIREMENT_AGE : STABLE_AGE)
                .toList();
        return squadOfAges(ages);
    }

    private static Squad squadOfAges(int size, int age) {
        List<Integer> ages = IntStream.range(0, size)
                .mapToObj(index -> age)
                .toList();
        return squadOfAges(ages);
    }

    private static Squad squadOfAges(List<Integer> ages) {
        List<Player> players = IntStream.range(0, ages.size())
                .mapToObj(index -> playerAt(index, ages.get(index)))
                .toList();
        CoachProfile coach = TestSquads.squad(TEAM).coach();
        return new Squad(TEAM, coach, players);
    }

    private static Player playerAt(int index, int age) {
        Role role = index == 0 ? Role.GOALKEEPER : OUTFIELD_ROLES.get((index - 1) % OUTFIELD_ROLES.size());
        return new Player("P" + index, role, age, BALANCED, DevelopmentTraits.NEUTRAL);
    }

    private static List<String> namesOf(List<Player> players) {
        return players.stream()
                .map(Player::name)
                .toList();
    }

    private static List<Role> rolesOf(List<Player> players) {
        return players.stream()
                .map(Player::role)
                .toList();
    }
}
