package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;

class SquadGeneratorAgeTest {

    private static final int VARIATION = 3;
    private static final int GOALKEEPING_INDEX = 7;
    private static final int ATTRIBUTES_PER_PLAYER = 9;
    private static final int WEAKEST_BENCH_STRENGTH = 55;
    private static final int STRONGEST_BENCH_STRENGTH = 80;
    private static final int MIDDLE_STRENGTH = 60;
    private static final int SEEDS = 40;
    private static final double MEAN_TOLERANCE = 0.5;
    private static final AgeProfile DEFAULT_AGE = AgeProfile.defaults();
    private static final AgeProfile NO_AGE_EFFECT = new AgeProfile(17, 36, 26, 31, 0, 0);

    private static final List<String> BUNDLED_FIRST_TEAM_NAMES = List.of(
            "Emminster Wasps", "Sariola Pumas", "Thrinacia Yachts");
    private static final List<String> BUNDLED_FIRST_COACH_NAMES = List.of(
            "Luciano Sbarbaro", "Gaetano Giovannini", "Yuri Barolizzi");
    private static final List<List<String>> BUNDLED_FIRST_PLAYER_NAMES = List.of(
            List.of("Flavio Grimaldesi", "Daniele Fiorsanti", "Raffaele Valentinelli",
                    "Cesare Cortesani", "Emanuele Spadolini", "Tommaso Lucarossi",
                    "Damiano Viscardesi", "Lorenzo Pellegrinesi", "Arturo Tamburini",
                    "Marco Valentinelli", "Oscar Tamburini", "Andrea Manfredoni",
                    "Giulio Fioravesi", "Renato Nespolini", "Luca Rossiglioni", "Renato Aldrovani",
                    "Oreste Salvetrini", "Filippo Montecorvi", "Daniele Viscardesi",
                    "Ugo Dellamora", "Lorenzo Dalmonte"),
            List.of("Cesare Mastrangeli", "Flavio Nardolini", "Marco Lazzarotti",
                    "Bruno Cavallesi", "Roberto Fioravesi", "Edoardo Cavallesi",
                    "Flavio Rossiglioni", "Michele Giovannini", "Vincenzo Novaresi", "Oscar Alberici",
                    "Livio Tamburini", "Michele Landriani", "Yuri Abbadessa",
                    "Valerio Bellandi", "Nicola Viscardesi", "Filippo Rinaldesi",
                    "Ettore Dalmonte", "Corrado Pallavicci", "Aldo Ercolasi",
                    "Ettore Cortesani", "Dario Spadolini"),
            List.of("Riccardo Calvarano", "Gabriele Bellandi", "Edoardo Landriani",
                    "Filippo Manfredoni", "Giulio Ricciardesi", "Oreste Grimaldesi",
                    "Sandro Landriani", "Franco Fornaroli", "Giulio Domenicali", "Leonardo Brandolini",
                    "Luciano Carraresi", "Leonardo Tamburini", "Massimo Abbadessa",
                    "Ugo Paolinesi", "Marco Sbarbaro", "Davide Garbinelli",
                    "Stefano Pellegrinesi", "Ivan Ercolasi", "Livio Fabrelli",
                    "Dario Fioravesi", "Ugo Quintavalle"));

    private final RoleProfiles profiles = RoleProfiles.defaults();
    private final SquadGenerator generator = new SquadGenerator(VARIATION, profiles, DEFAULT_AGE);
    private final SquadGenerator noAgeEffectGenerator = new SquadGenerator(VARIATION, profiles, NO_AGE_EFFECT);
    private final LeagueFactory factory = LeagueFactory.standard();

    @Test
    void theSameSeedGivesTheSameSquadWithAgesAndValuesAndAnotherSeedADifferentOne() {
        SquadSpecification specification = specification(MIDDLE_STRENGTH);

        Squad first = generator.generate(specification, new MatchRandom(7L));
        Squad again = generator.generate(specification, new MatchRandom(7L));
        Squad other = generator.generate(specification, new MatchRandom(8L));

        assertThat(again).isEqualTo(first);
        assertThat(other).isNotEqualTo(first);
        assertThat(agesOf(other)).isNotEqualTo(agesOf(first));
    }

    @Test
    void everyGeneratedAgeIsInTheRangeOfTheProfileAndTheAgesDiffer() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            Squad squad = generator.generate(specification(MIDDLE_STRENGTH), new MatchRandom(seed));

            List<Integer> ages = agesOf(squad);

            assertThat(ages).allMatch(age -> age >= DEFAULT_AGE.minimumAge() && age <= DEFAULT_AGE.maximumAge());
            assertThat(ages.stream().distinct().count()).isGreaterThan(1);
        }
    }

    @Test
    void theAgesDoNotDependOnThePenaltiesAndTheDrawsOfTheValuesAreTheSame() {
        SquadSpecification specification = specification(MIDDLE_STRENGTH);

        Squad aged = generator.generate(specification, new MatchRandom(7L));
        Squad flat = noAgeEffectGenerator.generate(specification, new MatchRandom(7L));

        assertThat(agesOf(aged)).isEqualTo(agesOf(flat));
    }

    @Test
    void everyValueIsTheValueWithoutPenaltiesMovedByTheShiftOfThePlayerAndCutToTheScale() {
        for (int strength : List.of(WEAKEST_BENCH_STRENGTH, MIDDLE_STRENGTH, STRONGEST_BENCH_STRENGTH)) {
            for (long seed = 1; seed <= SEEDS; seed++) {
                assertValuesAreShiftedAndCut(strength, seed);
            }
        }
    }

    @Test
    void inTheMiddleOfTheScaleTheDifferenceOfEveryValueIsExactlyTheShiftOfThePlayer() {
        SquadSpecification specification = specification(MIDDLE_STRENGTH);
        Squad aged = generator.generate(specification, new MatchRandom(7L));
        Squad flat = noAgeEffectGenerator.generate(specification, new MatchRandom(7L));
        List<Integer> shifts = DEFAULT_AGE.shiftsOf(agesOf(aged));

        for (int position = 0; position < aged.players().size(); position++) {
            List<Integer> agedValues = valuesOf(aged.players().get(position).attributes());
            List<Integer> flatValues = valuesOf(flat.players().get(position).attributes());
            for (int attribute = 0; attribute < ATTRIBUTES_PER_PLAYER; attribute++) {
                int difference = agedValues.get(attribute) - flatValues.get(attribute);
                assertThat(difference).isEqualTo(shifts.get(position));
            }
        }
    }

    @Test
    void theStaminaOfAPlayerMovesWithTheAgeLikeEveryOtherAttribute() {
        SquadSpecification specification = specification(MIDDLE_STRENGTH);
        Squad aged = generator.generate(specification, new MatchRandom(7L));
        List<Integer> shifts = DEFAULT_AGE.shiftsOf(agesOf(aged));

        for (int position = 0; position < aged.players().size(); position++) {
            Player player = aged.players().get(position);
            int stamina = MIDDLE_STRENGTH + profiles.staminaOffsetOf(player.role()) + shifts.get(position);
            assertThat(player.attributes().stamina()).isEqualTo(stamina);
        }
    }

    @Test
    void noValueIsCutBelowTheStrengthWhereTheLargestPossibleValueFitsTheScale() {
        int largestPossibleBonus = largestOffset() + VARIATION + DEFAULT_AGE.maximumShift();
        int lastSafeStrength = PlayerAttributes.MAX_VALUE - largestPossibleBonus;

        for (int strength = WEAKEST_BENCH_STRENGTH; strength <= lastSafeStrength; strength++) {
            for (long seed = 1; seed <= SEEDS; seed++) {
                assertThat(cutValuesAt(strength, seed)).as("strength %d seed %d", strength, seed).isEmpty();
            }
        }
    }

    @Test
    void atTheStrongestStrengthTheCutValuesAreAtTheTopAndMostlyTheGoalkeepingOfTheGoalkeepers() {
        List<CutValue> cuts = new ArrayList<>();
        for (long seed = 1; seed <= SEEDS; seed++) {
            cuts.addAll(cutValuesAt(STRONGEST_BENCH_STRENGTH, seed));
        }

        long goalkeepingOfGoalkeepers = cuts.stream()
                .filter(cut -> cut.role() == Role.GOALKEEPER && cut.attributeIndex() == GOALKEEPING_INDEX)
                .count();
        assertThat(cuts).isNotEmpty();
        assertThat(cuts).allMatch(cut -> cut.unclippedValue() > PlayerAttributes.MAX_VALUE);
        assertThat(goalkeepingOfGoalkeepers * 2).isGreaterThanOrEqualTo(cuts.size());
    }

    @Test
    void noValueIsCutBelowOneAtTheWeakestStrengthOfTheBench() {
        for (long seed = 1; seed <= SEEDS; seed++) {
            List<CutValue> cuts = cutValuesAt(WEAKEST_BENCH_STRENGTH, seed);

            assertThat(cuts).allMatch(cut -> cut.unclippedValue() > PlayerAttributes.MAX_VALUE);
        }
    }

    @Test
    void aValueThatTheShiftTakesBelowOneIsCutToOne() {
        Map<Role, AttributeOffsets> offsets = new EnumMap<>(profiles.offsetsByRole());
        offsets.put(Role.GOALKEEPER, new AttributeOffsets(-50, 4, 3, 4, 8, 4, 10, 17));
        RoleProfiles lowPassing = new RoleProfiles(offsets, profiles.staminaOffsetByRole());
        SquadGenerator aging = new SquadGenerator(VARIATION, lowPassing, DEFAULT_AGE);
        SquadGenerator flatGenerator = new SquadGenerator(VARIATION, lowPassing, NO_AGE_EFFECT);
        SquadSpecification specification = specification(WEAKEST_BENCH_STRENGTH);
        int passingIndex = 0;
        int cutToOne = 0;

        for (long seed = 1; seed <= SEEDS; seed++) {
            Squad aged = aging.generate(specification, new MatchRandom(seed));
            Squad flat = flatGenerator.generate(specification, new MatchRandom(seed));
            List<Integer> shifts = DEFAULT_AGE.shiftsOf(agesOf(aged));
            Player goalkeeper = aged.players().get(0);
            int flatPassing = valuesOf(flat.players().get(0).attributes()).get(passingIndex);
            int agedPassing = valuesOf(goalkeeper.attributes()).get(passingIndex);
            assertThat(agedPassing).isEqualTo(clipped(flatPassing + shifts.get(0)));
            if (flatPassing + shifts.get(0) < PlayerAttributes.MIN_VALUE) {
                cutToOne++;
                assertThat(agedPassing).isEqualTo(PlayerAttributes.MIN_VALUE);
            }
        }

        assertThat(cutToOne).isPositive();
    }

    @Test
    void everyGeneratedValueIsInTheScaleInTheBundledAndInOtherLeagues() {
        List<League> leagues = new ArrayList<>();
        leagues.add(factory.bundled());
        for (long seed = 1; seed <= 3; seed++) {
            leagues.add(factory.generated(seed));
        }

        for (League league : leagues) {
            for (Squad squad : squadsOf(league)) {
                assertThat(valuesOf(squad)).allMatch(this::isInScale);
            }
        }
    }

    @Test
    void theMeanOfEveryRosterStaysWithinHalfAPointOfTheSameRosterWithoutPenalties() {
        List<Long> seeds = List.of(LeagueFactory.BUNDLED_SEED, 1L, 2L, 3L);
        for (long seed : seeds) {
            List<Squad> aged = squadsOf(factory.generated(seed));
            List<Squad> flat = squadsOf(factory.create(profileWith(NO_AGE_EFFECT), seed));

            assertThat(aged).hasSameSizeAs(flat);
            for (int index = 0; index < aged.size(); index++) {
                int valueCount = SquadGenerator.ROSTER_SIZE * ATTRIBUTES_PER_PLAYER;
                int sumDifference = sumOf(aged.get(index)) - sumOf(flat.get(index));
                double meanDifference = (double) sumDifference / valueCount;
                assertThat(Math.abs(meanDifference)).as("seed %d roster %d", seed, index)
                        .isLessThanOrEqualTo(MEAN_TOLERANCE);
            }
        }
    }

    @Test
    void theDefaultProfilesAreBuiltAndTheBenchStrengthsAreAcceptedWithoutCountingTheAge() {
        LeagueProfile profile = LeagueProfile.defaults();

        generator.requireStrengthInScale(WEAKEST_BENCH_STRENGTH);
        generator.requireStrengthInScale(STRONGEST_BENCH_STRENGTH);

        assertThat(profile.ageProfile()).isEqualTo(DEFAULT_AGE);
    }

    @Test
    void twoLeaguesThatDifferOnlyByTheAgeProfileHaveTheSameNamesAndCalendars() {
        long seed = 31L;
        League aged = factory.create(profileWith(DEFAULT_AGE), seed);
        League flat = factory.create(profileWith(NO_AGE_EFFECT), seed);

        assertThat(aged.groups()).hasSameSizeAs(flat.groups());
        for (int index = 0; index < aged.groups().size(); index++) {
            LeagueGroup agedGroup = aged.groups().get(index);
            LeagueGroup flatGroup = flat.groups().get(index);
            assertThat(agedGroup.calendar()).isEqualTo(flatGroup.calendar());
            assertThat(teamNamesOf(agedGroup)).isEqualTo(teamNamesOf(flatGroup));
            assertThat(coachNamesOf(agedGroup)).isEqualTo(coachNamesOf(flatGroup));
            assertThat(playerNamesOf(agedGroup)).isEqualTo(playerNamesOf(flatGroup));
        }
    }

    @Test
    void theBundledLeagueKeepsTheNamesOfTeamsCoachesAndPlayersCapturedBeforeTheAge() {
        LeagueGroup first = factory.bundled().groups().get(0);
        List<LeagueTeam> firstTeams = first.teams().subList(0, BUNDLED_FIRST_TEAM_NAMES.size());

        assertThat(teamNamesOf(firstTeams)).isEqualTo(BUNDLED_FIRST_TEAM_NAMES);
        assertThat(coachNamesOf(firstTeams)).isEqualTo(BUNDLED_FIRST_COACH_NAMES);
        assertThat(playerNamesOf(firstTeams)).isEqualTo(BUNDLED_FIRST_PLAYER_NAMES);
    }

    private void assertValuesAreShiftedAndCut(int strength, long seed) {
        SquadSpecification specification = specification(strength);
        Squad aged = generator.generate(specification, new MatchRandom(seed));
        Squad flat = noAgeEffectGenerator.generate(specification, new MatchRandom(seed));
        List<Integer> shifts = DEFAULT_AGE.shiftsOf(agesOf(aged));

        for (int position = 0; position < aged.players().size(); position++) {
            List<Integer> agedValues = valuesOf(aged.players().get(position).attributes());
            List<Integer> flatValues = valuesOf(flat.players().get(position).attributes());
            for (int attribute = 0; attribute < ATTRIBUTES_PER_PLAYER; attribute++) {
                int unclipped = flatValues.get(attribute) + shifts.get(position);
                assertThat(agedValues.get(attribute)).isEqualTo(clipped(unclipped));
            }
        }
    }

    private List<CutValue> cutValuesAt(int strength, long seed) {
        SquadSpecification specification = specification(strength);
        Squad aged = generator.generate(specification, new MatchRandom(seed));
        Squad flat = noAgeEffectGenerator.generate(specification, new MatchRandom(seed));
        List<Integer> shifts = DEFAULT_AGE.shiftsOf(agesOf(aged));
        List<CutValue> cuts = new ArrayList<>();
        for (int position = 0; position < aged.players().size(); position++) {
            Player player = flat.players().get(position);
            List<Integer> flatValues = valuesOf(player.attributes());
            for (int attribute = 0; attribute < ATTRIBUTES_PER_PLAYER; attribute++) {
                int unclipped = flatValues.get(attribute) + shifts.get(position);
                if (!isInScale(unclipped)) {
                    cuts.add(new CutValue(player.role(), attribute, unclipped));
                }
            }
        }
        return cuts;
    }

    private int largestOffset() {
        int largestAttributeOffset = Arrays.stream(Role.values())
                .map(profiles::offsetsOf)
                .mapToInt(this::largestOf)
                .max()
                .orElseThrow();
        int largestStaminaOffset = Arrays.stream(Role.values())
                .mapToInt(profiles::staminaOffsetOf)
                .max()
                .orElseThrow();
        return Math.max(largestAttributeOffset, largestStaminaOffset);
    }

    private int largestOf(AttributeOffsets offsets) {
        return IntStream.of(offsets.passing(), offsets.dribbling(), offsets.shooting(), offsets.tackling(),
                offsets.positioning(), offsets.pace(), offsets.aerial(), offsets.goalkeeping()).max().orElseThrow();
    }

    private int clipped(int value) {
        int atLeastMinimum = Math.max(value, PlayerAttributes.MIN_VALUE);
        return Math.min(atLeastMinimum, PlayerAttributes.MAX_VALUE);
    }

    private boolean isInScale(int value) {
        return value >= PlayerAttributes.MIN_VALUE && value <= PlayerAttributes.MAX_VALUE;
    }

    private LeagueProfile profileWith(AgeProfile ageProfile) {
        LeagueProfile defaults = LeagueProfile.defaults();
        return new LeagueProfile(defaults.divisions(), defaults.individualVariation(), defaults.minimumCoachReading(),
                defaults.maximumCoachReading(), ageProfile, defaults.talents());
    }

    private List<Squad> squadsOf(League league) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .map(LeagueTeam::squad)
                .toList();
    }

    private List<Integer> agesOf(Squad squad) {
        return squad.players().stream()
                .map(Player::age)
                .toList();
    }

    private List<Integer> valuesOf(PlayerAttributes attributes) {
        return List.of(attributes.passing(), attributes.dribbling(), attributes.shooting(), attributes.tackling(),
                attributes.positioning(), attributes.pace(), attributes.aerial(), attributes.goalkeeping(),
                attributes.stamina());
    }

    private List<Integer> valuesOf(Squad squad) {
        return squad.players().stream()
                .flatMap(player -> valuesOf(player.attributes()).stream())
                .toList();
    }

    private int sumOf(Squad squad) {
        return valuesOf(squad).stream()
                .mapToInt(Integer::intValue)
                .sum();
    }

    private List<String> teamNamesOf(LeagueGroup group) {
        return teamNamesOf(group.teams());
    }

    private List<String> teamNamesOf(List<LeagueTeam> teams) {
        return teams.stream()
                .map(LeagueTeam::name)
                .toList();
    }

    private List<String> coachNamesOf(LeagueGroup group) {
        return coachNamesOf(group.teams());
    }

    private List<String> coachNamesOf(List<LeagueTeam> teams) {
        return teams.stream()
                .map(team -> team.squad().coach().name())
                .toList();
    }

    private List<List<String>> playerNamesOf(LeagueGroup group) {
        return playerNamesOf(group.teams());
    }

    private List<List<String>> playerNamesOf(List<LeagueTeam> teams) {
        return teams.stream()
                .map(team -> team.squad().players().stream().map(Player::name).toList())
                .toList();
    }

    private SquadSpecification specification(int strength) {
        List<String> playerNames = IntStream.rangeClosed(1, SquadGenerator.ROSTER_SIZE)
                .mapToObj(position -> "Rovers P" + position)
                .toList();
        return new SquadSpecification("Rovers", "Mister", 65, playerNames, strength);
    }

    private record CutValue(Role role, int attributeIndex, int unclippedValue) {
    }
}
