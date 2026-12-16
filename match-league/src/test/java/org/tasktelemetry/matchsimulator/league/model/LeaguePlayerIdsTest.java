package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.CoachAttributes;
import org.tasktelemetry.matchsimulator.coach.squad.CoachProfile;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;

class LeaguePlayerIdsTest {

    private static final long SEED = 5L;
    private static final int PLAYERS_PER_TEAM = 4;
    private static final PlayerAttributes ATTRIBUTES = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);

    @Test
    void aLeagueWithoutIdsIsNumberedFromOneInTheOrderOfTheLeague() {
        League league = new League(SEED, List.of(plainGroup("A", "a1", "a2", "a3", "a4"),
                plainGroup("B", "b1", "b2", "b3", "b4")), null);

        assertThat(league.idOf("a1", "a1 goalkeeper")).isEqualTo(PlayerId.of(1));
        assertThat(league.idOf("a1", "a1 forward")).isEqualTo(PlayerId.of(4));
        assertThat(league.idOf("a2", "a2 goalkeeper")).isEqualTo(PlayerId.of(5));
        assertThat(league.idOf("b1", "b1 goalkeeper")).isEqualTo(PlayerId.of(17));
        assertThat(league.idOf("b4", "b4 forward")).isEqualTo(PlayerId.of(32));
        assertThat(league.nextPlayerId()).isEqualTo(33);
    }

    @Test
    void theSameLeagueBuiltTwiceHasTheSameIds() {
        League first = new League(SEED, List.of(plainGroup("A", "a1", "a2", "a3", "a4")), null);
        League second = new League(SEED, List.of(plainGroup("A", "a1", "a2", "a3", "a4")), null);

        assertThat(second).isEqualTo(first);
        assertThat(second.teamNamed("a3").playerIds()).isEqualTo(first.teamNamed("a3").playerIds());
    }

    @Test
    void aLeagueWithChosenIdsKeepsThemAndTheCounter() {
        League league = new League(SEED, List.of(groupWithIds("A", 100, "a1", "a2", "a3", "a4")), null, 200);

        assertThat(league.idOf("a1", "a1 goalkeeper")).isEqualTo(PlayerId.of(100));
        assertThat(league.idOf("a4", "a4 forward")).isEqualTo(PlayerId.of(115));
        assertThat(league.nextPlayerId()).isEqualTo(200);
    }

    @Test
    void rebuildingALeagueFromItsGroupsWithoutACounterTakesTheOneBeyondTheHighestId() {
        League league = new League(SEED, List.of(groupWithIds("A", 100, "a1", "a2", "a3", "a4")), null, 200);

        League rebuilt = new League(SEED, league.groups(), null);

        assertThat(rebuilt.nextPlayerId()).isEqualTo(116);
        assertThat(rebuilt.groups()).isEqualTo(league.groups());
    }

    @Test
    void homonymousPlayersInDifferentTeamsHaveDifferentIds() {
        League league = new League(SEED, List.of(homonymousGroup()), null);

        PlayerId first = league.idOf("a1", "Rossi");
        PlayerId second = league.idOf("a2", "Rossi");

        assertThat(first).isNotEqualTo(second);
        assertThat(league.teamNameOf(first)).contains("a1");
        assertThat(league.teamNameOf(second)).contains("a2");
    }

    @Test
    void repeatedIdsInTheLeagueAreRefusedNamingTheRule() {
        LeagueGroup group = groupWithIds("A", 1, "a1", "a2", "a3", "a4");
        LeagueTeam first = group.teams().get(0);
        LeagueTeam second = group.teams().get(1);
        LeagueTeam clash = new LeagueTeam(second.squad(), second.tier(), first.playerIds());
        LeagueGroup clashing = new LeagueGroup("A", 1, List.of(first, clash, group.teams().get(2),
                group.teams().get(3)), group.calendar());

        assertThatThrownBy(() -> new League(SEED, List.of(clashing), null, 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("player ids must be unique in the league");
    }

    @Test
    void teamsWithAndWithoutIdsTogetherAreRefusedNamingTheRule() {
        LeagueGroup group = groupWithIds("A", 1, "a1", "a2", "a3", "a4");
        LeagueTeam second = group.teams().get(1);
        LeagueTeam withoutIds = new LeagueTeam(second.squad(), second.tier());
        LeagueGroup mixed = new LeagueGroup("A", 1, List.of(group.teams().get(0), withoutIds,
                group.teams().get(2), group.teams().get(3)), group.calendar());

        assertThatThrownBy(() -> new League(SEED, List.of(mixed), null, 100))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("on every team or on none");
    }

    @Test
    void aCounterNotBeyondTheHighestIdIsRefusedNamingTheRule() {
        LeagueGroup group = groupWithIds("A", 1, "a1", "a2", "a3", "a4");

        assertThatThrownBy(() -> new League(SEED, List.of(group), null, 16))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("counter must be beyond the highest id 16");
        assertThat(new League(SEED, List.of(group), null, 17).nextPlayerId()).isEqualTo(17);
    }

    @Test
    void aTeamWithAWrongNumberOfIdsOrRepeatedIdsIsRefused() {
        Squad squad = TestSquads.squad("a1");

        assertThatThrownBy(() -> new LeagueTeam(squad, TeamTier.MEDIUM, List.of(PlayerId.of(1), PlayerId.of(2))))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("one player id per player");
        List<PlayerId> repeated = List.of(PlayerId.of(1), PlayerId.of(2), PlayerId.of(2), PlayerId.of(3));
        assertThatThrownBy(() -> new LeagueTeam(squad, TeamTier.MEDIUM, repeated))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unique in team a1");
    }

    @Test
    void aTeamWithoutIdsHasNoneAndRefusesToAnswerForAName() {
        LeagueTeam team = TestSquads.team("a1", TeamTier.MEDIUM);

        assertThat(team.hasIds()).isFalse();
        assertThatThrownBy(() -> team.idOf("a1 goalkeeper")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void aTeamAnswersForAnUnknownNameWithAnIllegalArgument() {
        League league = new League(SEED, List.of(plainGroup("A", "a1", "a2", "a3", "a4")), null);

        assertThatThrownBy(() -> league.idOf("a1", "nobody"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("nobody");
        assertThatThrownBy(() -> league.idOf("zz", "a1 goalkeeper"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void lookupsByIdFindTheTeamAndThePlayerAndAnswerEmptyForAnIdNotInARoster() {
        League league = new League(SEED, List.of(plainGroup("A", "a1", "a2", "a3", "a4")), null);
        PlayerId id = league.idOf("a2", "a2 defender");

        assertThat(league.teamNameOf(id)).contains("a2");
        assertThat(league.playerOf(id)).map(Player::name).contains("a2 defender");
        assertThat(league.teamNamed("a2").playerOf(id)).map(Player::role).contains(Role.DEFENDER);
        assertThat(league.teamNameOf(PlayerId.of(999))).isEmpty();
        assertThat(league.playerOf(PlayerId.of(999))).isEmpty();
        assertThat(league.teamNamed("a1").playerOf(id)).isEmpty();
    }

    @Test
    void withTeamKeepsTheCalendarsTheCounterAndTheOtherTeams() {
        League league = new League(SEED, List.of(plainGroup("A", "a1", "a2", "a3", "a4")), null);
        LeagueTeam original = league.teamNamed("a2");
        LeagueTeam changed = new LeagueTeam(original.squad(), TeamTier.STRONG, original.playerIds());

        League replaced = league.withTeam(changed);

        assertThat(replaced.teamNamed("a2").tier()).isEqualTo(TeamTier.STRONG);
        assertThat(replaced.teamNamed("a1")).isEqualTo(league.teamNamed("a1"));
        assertThat(replaced.groups().get(0).calendar()).isEqualTo(league.groups().get(0).calendar());
        assertThat(replaced.nextPlayerId()).isEqualTo(league.nextPlayerId());
        assertThat(replaced.seed()).isEqualTo(league.seed());
    }

    @Test
    void withTeamRefusesAnUnknownNameAndIdsOfOtherTeams() {
        League league = new League(SEED, List.of(plainGroup("A", "a1", "a2", "a3", "a4")), null);
        LeagueTeam other = league.teamNamed("a1");
        LeagueTeam unknown = new LeagueTeam(TestSquads.squad("zz"), TeamTier.WEAK, other.playerIds());
        LeagueTeam clash = new LeagueTeam(league.teamNamed("a2").squad(), TeamTier.WEAK, other.playerIds());

        assertThatThrownBy(() -> league.withTeam(unknown))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unknown team: zz");
        assertThatThrownBy(() -> league.withTeam(clash))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("unique in the league");
    }

    @Test
    void withNextPlayerIdChangesOnlyTheCounterAndRefusesOneNotBeyondTheMaximum() {
        League league = new League(SEED, List.of(plainGroup("A", "a1", "a2", "a3", "a4")), null);

        League advanced = league.withNextPlayerId(40);

        assertThat(advanced.nextPlayerId()).isEqualTo(40);
        assertThat(advanced.groups()).isEqualTo(league.groups());
        assertThatThrownBy(() -> league.withNextPlayerId(16)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void withUserTeamKeepsTheIdsAndTheCounter() {
        League league = new League(SEED, List.of(plainGroup("A", "a1", "a2", "a3", "a4")), null);

        League withUser = league.withUserTeam("a3");

        assertThat(withUser.nextPlayerId()).isEqualTo(league.nextPlayerId());
        assertThat(withUser.idOf("a3", "a3 forward")).isEqualTo(league.idOf("a3", "a3 forward"));
    }

    private static LeagueGroup plainGroup(String division, String a, String b, String c, String d) {
        return TestSquads.groupOfFour(division, 1, a, b, c, d);
    }

    private static LeagueGroup groupWithIds(String division, int firstId, String a, String b, String c, String d) {
        List<String> names = List.of(a, b, c, d);
        List<LeagueTeam> teams = IntStream.range(0, names.size())
                .mapToObj(position -> teamWithIds(names.get(position), firstId + position * PLAYERS_PER_TEAM))
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour(a, b, c, d);
        return new LeagueGroup(division, 1, teams, calendar);
    }

    private static LeagueTeam teamWithIds(String name, int firstId) {
        List<PlayerId> ids = IntStream.range(firstId, firstId + PLAYERS_PER_TEAM)
                .mapToObj(PlayerId::of)
                .toList();
        return new LeagueTeam(TestSquads.squad(name), TeamTier.MEDIUM, ids);
    }

    private static LeagueGroup homonymousGroup() {
        List<String> names = List.of("a1", "a2", "a3", "a4");
        List<LeagueTeam> teams = names.stream()
                .map(LeaguePlayerIdsTest::homonymousTeam)
                .toList();
        SeasonCalendar calendar = TestSquads.doubleRoundRobinOfFour("a1", "a2", "a3", "a4");
        return new LeagueGroup("A", 1, teams, calendar);
    }

    private static LeagueTeam homonymousTeam(String name) {
        CoachProfile coach = new CoachProfile(name + " coach", new CoachAttributes(50));
        List<Player> players = List.of(
                new Player(name + " goalkeeper", Role.GOALKEEPER, Player.DEFAULT_AGE, ATTRIBUTES),
                new Player("Rossi", Role.DEFENDER, Player.DEFAULT_AGE, ATTRIBUTES),
                new Player(name + " midfielder", Role.MIDFIELDER, Player.DEFAULT_AGE, ATTRIBUTES),
                new Player(name + " forward", Role.FORWARD, Player.DEFAULT_AGE, ATTRIBUTES));
        Squad squad = new Squad(name, coach, players);
        return new LeagueTeam(squad, TeamTier.MEDIUM);
    }
}
