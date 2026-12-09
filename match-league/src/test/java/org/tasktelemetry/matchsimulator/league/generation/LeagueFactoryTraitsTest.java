package org.tasktelemetry.matchsimulator.league.generation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.league.calendar.CalendarBuilder;
import org.tasktelemetry.matchsimulator.league.generation.names.NameCatalogReader;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;

class LeagueFactoryTraitsTest {

    private static final long SEED = 31L;

    private final LeagueFactory factory = LeagueFactory.standard();
    private final DevelopmentTraitsGenerator traitsGenerator = DevelopmentTraitsGenerator.standard();

    @Test
    void everyGeneratedPlayerHasTheTraitsOfTheGeneratorForTheLeagueSeedTeamAndName() {
        League league = factory.generated(SEED);

        for (LeagueTeam team : allTeams(league)) {
            for (Player player : team.squad().players()) {
                DevelopmentTraits expected = traitsGenerator.traitsFor(SEED, team.name(), player.name());
                assertThat(player.traits()).isEqualTo(expected);
            }
        }
    }

    @Test
    void theGeneratedPlayersAreNotAllNeutral() {
        League league = factory.generated(SEED);

        long notNeutral = allPlayers(league).stream()
                .filter(player -> !player.traits().equals(DevelopmentTraits.NEUTRAL))
                .count();

        assertThat(notNeutral).isGreaterThan(allPlayers(league).size() / 2);
    }

    @Test
    void theSameSeedGivesTheSameTraits() {
        List<DevelopmentTraits> first = traitsOf(factory.generated(SEED));
        List<DevelopmentTraits> second = traitsOf(factory.generated(SEED));

        assertThat(second).isEqualTo(first);
    }

    @Test
    void differentSeedsGiveDifferentTraits() {
        List<DevelopmentTraits> first = traitsOf(factory.generated(SEED));
        List<DevelopmentTraits> second = traitsOf(factory.generated(SEED + 1));

        assertThat(second).isNotEqualTo(first);
    }

    @Test
    void theTraitsStayInsideTheProfileRange() {
        DevelopmentTraitsProfile profile = DevelopmentTraitsProfile.defaults();

        for (DevelopmentTraits traits : traitsOf(factory.generated(SEED))) {
            assertThat(traits.growth()).isBetween(profile.minimumTrait(), profile.maximumTrait());
            assertThat(traits.resilience()).isBetween(profile.minimumTrait(), profile.maximumTrait());
        }
    }

    @Test
    void theTraitsAreIndependentFromTheLevelOfThePlayers() {
        List<Player> players = allPlayers(factory.generated(SEED));
        double[] level = players.stream().mapToDouble(this::levelOf).toArray();
        double[] growth = players.stream().mapToDouble(player -> player.traits().growth()).toArray();
        double[] resilience = players.stream().mapToDouble(player -> player.traits().resilience()).toArray();

        double growthCorrelation = CorrelationOf.pearson(level, growth);
        double resilienceCorrelation = CorrelationOf.pearson(level, resilience);

        assertThat(Math.abs(growthCorrelation)).isLessThan(0.15);
        assertThat(Math.abs(resilienceCorrelation)).isLessThan(0.15);
    }

    @Test
    void theTraitsAreIndependentFromTheAge() {
        List<Player> players = allPlayers(factory.generated(SEED));
        double[] age = players.stream().mapToDouble(Player::age).toArray();
        double[] growth = players.stream().mapToDouble(player -> player.traits().growth()).toArray();

        double correlation = CorrelationOf.pearson(age, growth);

        assertThat(Math.abs(correlation)).isLessThan(0.15);
    }

    @Test
    void generatingTheTraitsDoesNotChangeNamesAgesAndValues() {
        LeagueFactory neutralTraits = new LeagueFactory(
                NameCatalogReader.standard().read(),
                RoleProfiles.defaults(),
                new CalendarBuilder(),
                new DevelopmentTraitsGenerator(new DevelopmentTraitsProfile(50, 50)));

        List<String> withTraits = LeagueFingerprint.linesOf(factory.generated(SEED));
        List<String> withNeutralTraits = LeagueFingerprint.linesOf(neutralTraits.generated(SEED));

        assertThat(withNeutralTraits).isEqualTo(withTraits);
    }

    private double levelOf(Player player) {
        PlayerAttributes values = player.attributes();
        int sum = values.passing() + values.dribbling() + values.shooting() + values.tackling()
                + values.positioning() + values.pace() + values.aerial() + values.stamina();
        return sum / 8.0;
    }

    private List<DevelopmentTraits> traitsOf(League league) {
        return allPlayers(league).stream()
                .map(Player::traits)
                .toList();
    }

    private List<Player> allPlayers(League league) {
        List<Player> players = new ArrayList<>();
        for (LeagueTeam team : allTeams(league)) {
            players.addAll(team.squad().players());
        }
        return players;
    }

    private List<LeagueTeam> allTeams(League league) {
        List<LeagueTeam> teams = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            teams.addAll(group.teams());
        }
        return teams;
    }
}
