package org.tasktelemetry.matchsimulator.league.academy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.MatchRandom;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.generation.DevelopmentTraitsGenerator;
import org.tasktelemetry.matchsimulator.league.generation.PlayerStrengthMeter;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementPlayerGenerator;
import org.tasktelemetry.matchsimulator.league.generation.ReplacementProfile;
import org.tasktelemetry.matchsimulator.league.generation.RoleProfiles;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameSelector;
import org.tasktelemetry.matchsimulator.league.market.MarketProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitsProfile;

class AcademyIntakeSelectorTest {

    private static final long SEED = 21L;
    private static final int HIGH_SERIES_STRENGTH = 70;
    private static final int LOW_SERIES_STRENGTH = 40;
    private static final int LEVEL_GAP = 10;

    private final AcademyIntakeSelector selector = AcademyIntakeSelector.standard(AcademyLeagues.alwaysAdmitting());

    @Test
    void everyTeamWithPlacesReceivesUpToTwoPlayersAndAFullRosterNone() {
        League league = AcademyLeagues.leagueOf(groupWithDifferentRosterSizes());

        AcademyIntakes intakes = selector.intakesOf(league, Set.of(), SEED);

        assertThat(intakes.playersOf("Alpha")).hasSize(2);
        assertThat(intakes.playersOf("Beta")).hasSize(1);
        assertThat(intakes.playersOf("Gamma")).isEmpty();
        assertThat(intakes.playersOf("Delta")).hasSize(2);
        assertThat(intakes.playersByTeam()).doesNotContainKey("Gamma");
    }

    @Test
    void everySeriesIsMeasuredOnItsOwnLevel() {
        AcademyProfile exactlyAtTheLevelOfTheSeries = new AcademyProfile(5, 2, 16, 17, 2, LEVEL_GAP, 0, LEVEL_GAP, 0,
                0);
        AcademyIntakeSelector steadySelector = steadySelectorWith(exactlyAtTheLevelOfTheSeries);
        LeagueGroup highSeries = AcademyLeagues.groupOfEighteens("A", 1, HIGH_SERIES_STRENGTH);
        LeagueGroup lowSeries = AcademyLeagues.groupOfEighteens("B", 1, LOW_SERIES_STRENGTH);
        League league = AcademyLeagues.leagueOf(highSeries, lowSeries);
        PlayerStrengthMeter meter = PlayerStrengthMeter.standard();

        AcademyIntakes intakes = steadySelector.intakesOf(league, Set.of(), SEED);

        assertThat(intakes.playersOf("A1 Alpha")).isNotEmpty()
                .allSatisfy(player -> assertThat(meter.strengthOf(player)).isEqualTo(HIGH_SERIES_STRENGTH - LEVEL_GAP));
        assertThat(intakes.playersOf("B1 Alpha")).isNotEmpty()
                .allSatisfy(player -> assertThat(meter.strengthOf(player)).isEqualTo(LOW_SERIES_STRENGTH - LEVEL_GAP));
    }

    @Test
    void admittedNamesAreDistinctAcrossAllTheTeamsAndOutsideTheTakenOnes() {
        NameCatalog sevenNames = new NameCatalog(List.of("Alba"), List.of("Lions"), List.of("Aldo"),
                List.of("Rossi", "Bianchi", "Verdi", "Neri", "Gialli", "Blu", "Viola"));
        AcademyProfile oneOfThree = new AcademyProfile(3, 1, 16, 17, 2, 0, 6, 100, 0, 0);
        AcademyIntakeSelector tightSelector = selectorWithNames(oneOfThree, sevenNames);
        League league = AcademyLeagues.leagueOf(AcademyLeagues.groupOfEighteens("A", 1, HIGH_SERIES_STRENGTH));
        Set<String> takenNames = Set.of("Aldo Rossi");

        AcademyIntakes intakes = tightSelector.intakesOf(league, takenNames, SEED);

        List<String> admittedNames = intakes.playersByTeam().values().stream()
                .flatMap(List::stream)
                .map(Player::name)
                .toList();
        assertThat(admittedNames).hasSize(4).doesNotHaveDuplicates().doesNotContainAnyElementsOf(takenNames);
    }

    @Test
    void theSameLeagueSeedAndTakenNamesGiveTheSameIntakesAndAnotherSeedGivesOthers() {
        League league = AcademyLeagues.leagueOf(AcademyLeagues.groupOfEighteens("A", 1, HIGH_SERIES_STRENGTH));

        AcademyIntakes first = selector.intakesOf(league, Set.of(), SEED);
        AcademyIntakes again = selector.intakesOf(league, Set.of(), SEED);
        AcademyIntakes other = selector.intakesOf(league, Set.of(), SEED + 1);

        assertThat(again).isEqualTo(first);
        assertThat(other).isNotEqualTo(first);
    }

    @Test
    void theTakenNamesAreNotModified() {
        League league = AcademyLeagues.leagueOf(AcademyLeagues.groupOfEighteens("A", 1, HIGH_SERIES_STRENGTH));
        Set<String> takenNames = new HashSet<>(Set.of("Aldo Rossi"));

        selector.intakesOf(league, takenNames, SEED);

        assertThat(takenNames).containsExactly("Aldo Rossi");
    }

    @Test
    void aMissingLeagueOrMissingTakenNamesAreRejected() {
        League league = AcademyLeagues.leagueOf(AcademyLeagues.groupOfEighteens("A", 1, HIGH_SERIES_STRENGTH));

        assertThatNullPointerException().isThrownBy(() -> selector.intakesOf(null, Set.of(), SEED));
        assertThatNullPointerException().isThrownBy(() -> selector.intakesOf(league, null, SEED));
    }

    private static LeagueGroup groupWithDifferentRosterSizes() {
        Squad alpha = AcademyLeagues.squadOfStrength("Alpha", HIGH_SERIES_STRENGTH, 2, 6, 6, 4);
        Squad beta = AcademyLeagues.squadOfStrength("Beta", HIGH_SERIES_STRENGTH, 3, 7, 7, 7);
        Squad gamma = AcademyLeagues.squadOfStrength("Gamma", HIGH_SERIES_STRENGTH, 3, 8, 8, 6);
        Squad delta = AcademyLeagues.squadOfStrength("Delta", HIGH_SERIES_STRENGTH, 2, 6, 6, 4);
        return AcademyLeagues.groupOf("A", 1, alpha, beta, gamma, delta);
    }

    private static AcademyIntakeSelector steadySelectorWith(AcademyProfile profile) {
        RosterLimitsProfile rosterProfile = MarketProfile.defaults().roster();
        ReplacementPlayerGenerator youngsters = AcademyLeagues.youngstersWithoutVariation();
        return AcademyIntakeSelector.using(profile, rosterProfile, youngsters);
    }

    private static AcademyIntakeSelector selectorWithNames(AcademyProfile profile, NameCatalog catalog) {
        RosterLimitsProfile rosterProfile = MarketProfile.defaults().roster();
        NameSelector names = new NameSelector(catalog, new MatchRandom(0L));
        ReplacementPlayerGenerator youngsters = new ReplacementPlayerGenerator(ReplacementProfile.defaults(),
                RoleProfiles.defaults(), DevelopmentTraitsGenerator.standard(), names);
        return AcademyIntakeSelector.using(profile, rosterProfile, youngsters);
    }
}
