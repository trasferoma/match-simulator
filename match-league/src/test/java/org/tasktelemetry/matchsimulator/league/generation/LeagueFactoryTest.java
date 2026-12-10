package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalog;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalogReader;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;

class LeagueFactoryTest {

    private static final long SEED = 31L;
    private static final int TALENT_BONUS = 15;

    private final LeagueFactory factory = LeagueFactory.standard();

    @Test
    void everyGroupHasTheTeamsPerTierOfItsDivisionProfile() {
        LeagueProfile profile = LeagueProfile.defaults();

        League league = factory.create(profile, SEED);

        assertThat(league.groups()).hasSize(profile.divisions().size());
        for (int position = 0; position < profile.divisions().size(); position++) {
            DivisionProfile division = profile.divisions().get(position);
            LeagueGroup group = league.groups().get(position);
            assertThat(group.division()).isEqualTo(division.code());
            assertThat(group.teams()).hasSize(division.teamsPerGroup());
            assertThat(teamCountByTier(group)).isEqualTo(expectedCountByTier(division));
        }
    }

    @Test
    void teamNamesAreAllDifferentInTheWholeLeague() {
        League league = factory.generated(SEED);

        List<String> names = allTeams(league).stream()
                .map(LeagueTeam::name)
                .toList();

        assertThat(names).doesNotHaveDuplicates();
    }

    @Test
    void everyRosterHasTwentyOnePlayersWithDistinctNames() {
        League league = factory.generated(SEED);

        for (LeagueTeam team : allTeams(league)) {
            List<String> playerNames = team.squad().players().stream()
                    .map(Player::name)
                    .toList();
            assertThat(playerNames).hasSize(SquadGenerator.ROSTER_SIZE);
            assertThat(playerNames).doesNotHaveDuplicates();
        }
    }

    @Test
    void theLeagueHasNoUserTeam() {
        League league = factory.generated(SEED);

        assertThat(league.userTeam()).isEmpty();
        assertThat(league.seed()).isEqualTo(SEED);
    }

    @Test
    void theMeanStrengthRisesFromTheWeakToTheMediumToTheStrongTier() {
        League league = factory.generated(SEED);

        for (LeagueGroup group : league.groups()) {
            double weak = meanStrengthOfTier(group, TeamTier.WEAK);
            double medium = meanStrengthOfTier(group, TeamTier.MEDIUM);
            double strong = meanStrengthOfTier(group, TeamTier.STRONG);
            assertThat(weak).isLessThan(medium);
            assertThat(medium).isLessThan(strong);
        }
    }

    @Test
    void lowerDivisionsHaveTheStrengthsOfTheFirstShiftedByTheirLevelShift() {
        LeagueProfile profile = defaultsWithoutAgeEffect();
        League league = factory.create(profile, SEED);
        LeagueGroup first = league.groups().get(0);

        for (int position = 1; position < profile.divisions().size(); position++) {
            DivisionProfile division = profile.divisions().get(position);
            LeagueGroup lower = league.groups().get(position);
            for (int team = 0; team < first.teams().size(); team++) {
                int firstSum = staminaSum(first.teams().get(team).squad());
                int lowerSum = staminaSum(lower.teams().get(team).squad());
                assertThat(lowerSum - firstSum).isEqualTo(SquadGenerator.ROSTER_SIZE * division.levelShift());
                assertThat(lower.teams().get(team).tier()).isEqualTo(first.teams().get(team).tier());
            }
        }
    }

    @Test
    void talentsAppearOnlyInTheWeakTeamsAndTheMeanOfTheRosterDoesNotMove() {
        LeagueProfile withTalents = defaultsWithoutAgeEffect(TalentProfile.defaults());
        LeagueProfile withoutTalents = defaultsWithoutAgeEffect(TalentProfile.none());

        League talented = factory.create(withTalents, SEED);
        League plain = factory.create(withoutTalents, SEED);

        List<LeagueTeam> talentedTeams = allTeams(talented);
        List<LeagueTeam> plainTeams = allTeams(plain);
        for (int index = 0; index < talentedTeams.size(); index++) {
            LeagueTeam team = talentedTeams.get(index);
            List<Integer> deviations = staminaDeviations(team.squad(), plainTeams.get(index).squad());
            assertThat(deviations.stream().mapToInt(Integer::intValue).sum()).isZero();
            long talents = deviations.stream()
                    .filter(deviation -> deviation == TALENT_BONUS)
                    .count();
            boolean isWeak = team.tier() == TeamTier.WEAK;
            long minimumTalents = isWeak ? 1L : 0L;
            long maximumTalents = isWeak ? 2L : 0L;
            assertThat(talents).isBetween(minimumTalents, maximumTalents);
        }
    }

    @Test
    void sameProfileAndSeedGiveTheSameLeague() {
        LeagueProfile profile = LeagueProfile.defaults();

        League first = factory.create(profile, SEED);
        League second = LeagueFactory.standard().create(profile, SEED);

        assertThat(first).isEqualTo(second);
    }

    @Test
    void differentSeedsGiveDifferentLeagues() {
        League first = factory.generated(SEED);
        League second = factory.generated(SEED + 1);

        assertThat(first).isNotEqualTo(second);
    }

    @Test
    void generatedDependsOnlyOnTheSeedAndBundledIsAlwaysTheSameLeague() {
        assertThat(factory.generated(SEED)).isEqualTo(LeagueFactory.standard().generated(SEED));
        assertThat(factory.bundled()).isEqualTo(LeagueFactory.standard().bundled());
        assertThat(factory.bundled()).isEqualTo(factory.generated(LeagueFactory.BUNDLED_SEED));
    }

    @Test
    void theBundledLeagueHasFixedTeamNamesAndCalendar() {
        League league = factory.bundled();
        LeagueGroup first = league.groups().get(0);
        List<Fixture> firstRound = first.calendar().fixturesOf(1);

        assertThat(first.teamNames()).startsWith("Emminster Wasps", "Sariola Pumas", "Thrinacia Yachts");
        assertThat(first.teamNames()).endsWith("Mycenae Templars", "Antium Chiefs");
        assertThat(firstRound).startsWith(
                new Fixture("Caerleon Rebels", "Budmouth Pelicans"),
                new Fixture("Agincourt Legends", "Mycenae Templars"));
        assertThat(firstRound).endsWith(
                new Fixture("Lyrnessus Kestrels", "Sariola Pumas"),
                new Fixture("Emminster Wasps", "Antium Chiefs"));
    }

    @Test
    void twoLeaguesWithDifferentNameCatalogsAndTheSameSeedHaveTheSameStrengthsTeamByTeam() {
        NameCatalog standard = NameCatalogReader.standard().read();
        NameCatalog reversed = reversedCatalog(standard);
        LeagueFactory withReversedNames = new LeagueFactory(reversed, RoleProfiles.defaults(), new CalendarBuilder());
        LeagueProfile profile = LeagueProfile.defaults();

        List<LeagueTeam> standardTeams = allTeams(factory.create(profile, SEED));
        List<LeagueTeam> reversedTeams = allTeams(withReversedNames.create(profile, SEED));

        assertThat(reversedTeams).hasSameSizeAs(standardTeams);
        assertThat(namesOf(reversedTeams)).isNotEqualTo(namesOf(standardTeams));
        for (int index = 0; index < standardTeams.size(); index++) {
            assertThat(strengthsOf(reversedTeams.get(index))).isEqualTo(strengthsOf(standardTeams.get(index)));
        }
    }

    @Test
    void aProfileWithTwoGroupsAndAnotherTeamCountIsGeneratedAndScheduled() {
        TierBand strong = new TierBand(TeamTier.STRONG, 2, 70, 76);
        TierBand medium = new TierBand(TeamTier.MEDIUM, 3, 62, 68);
        TierBand weak = new TierBand(TeamTier.WEAK, 1, 55, 59);
        DivisionProfile division = new DivisionProfile("X", 2, List.of(strong, medium, weak), 0);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(division), 3, 40, 70, ageProfile);

        League league = factory.create(profile, SEED);

        assertThat(league.groups()).hasSize(2);
        assertThat(league.groups()).allMatch(group -> group.teams().size() == 6);
        assertThat(league.groups()).allMatch(group -> group.calendar().roundCount() == 10);
        assertThat(league.groups().get(1).groupId()).isEqualTo("X-2");
        assertThat(allTeams(league).stream().map(LeagueTeam::name)).doesNotHaveDuplicates();
    }

    @Test
    void aNullProfileIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> factory.create(null, SEED));
    }

    private LeagueProfile defaultsWithoutAgeEffect() {
        return defaultsWithoutAgeEffect(TalentProfile.none());
    }

    private LeagueProfile defaultsWithoutAgeEffect(TalentProfile talents) {
        LeagueProfile defaults = LeagueProfile.defaults();
        AgeProfile noAgeEffect = new AgeProfile(17, 36, 26, 31, 0, 0);
        return new LeagueProfile(defaults.divisions(), defaults.individualVariation(), defaults.minimumCoachReading(),
                defaults.maximumCoachReading(), noAgeEffect, talents);
    }

    private NameCatalog reversedCatalog(NameCatalog catalog) {
        return new NameCatalog(reversed(catalog.cities()), reversed(catalog.suffixes()), catalog.firstNames(),
                catalog.lastNames());
    }

    private List<String> namesOf(List<LeagueTeam> teams) {
        return teams.stream()
                .map(LeagueTeam::name)
                .toList();
    }

    private List<String> reversed(List<String> entries) {
        List<String> copy = new ArrayList<>(entries);
        Collections.reverse(copy);
        return copy;
    }

    private List<Object> strengthsOf(LeagueTeam team) {
        List<Object> strengths = new ArrayList<>();
        strengths.add(team.tier());
        strengths.add(team.squad().coach().attributes());
        for (Player player : team.squad().players()) {
            strengths.add(List.of(player.role(), player.age(), player.attributes()));
        }
        return strengths;
    }

    private List<Integer> staminaDeviations(Squad talented, Squad plain) {
        List<Integer> deviations = new ArrayList<>();
        for (int position = 0; position < talented.players().size(); position++) {
            int withTalents = talented.players().get(position).attributes().stamina();
            int withoutTalents = plain.players().get(position).attributes().stamina();
            deviations.add(withTalents - withoutTalents);
        }
        return deviations;
    }

    private Map<TeamTier, Integer> teamCountByTier(LeagueGroup group) {
        Map<TeamTier, Integer> counts = new LinkedHashMap<>();
        for (LeagueTeam team : group.teams()) {
            counts.merge(team.tier(), 1, Integer::sum);
        }
        return counts;
    }

    private Map<TeamTier, Integer> expectedCountByTier(DivisionProfile division) {
        Map<TeamTier, Integer> counts = new LinkedHashMap<>();
        for (TierBand band : division.bands()) {
            counts.merge(band.tier(), band.count(), Integer::sum);
        }
        return counts;
    }

    private List<LeagueTeam> allTeams(League league) {
        List<LeagueTeam> teams = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            teams.addAll(group.teams());
        }
        return teams;
    }

    private double meanStrengthOfTier(LeagueGroup group, TeamTier tier) {
        return group.teams().stream()
                .filter(team -> team.tier() == tier)
                .mapToInt(team -> staminaSum(team.squad()))
                .average()
                .orElseThrow();
    }

    private int staminaSum(Squad squad) {
        return squad.players().stream()
                .mapToInt(player -> player.attributes().stamina())
                .sum();
    }
}
