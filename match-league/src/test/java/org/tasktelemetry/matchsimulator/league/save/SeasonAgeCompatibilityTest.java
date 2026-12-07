package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class SeasonAgeCompatibilityTest {

    private static final int AGE_SPAN = Player.MAX_AGE - Player.MIN_AGE + 1;

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonWriter writer = new SeasonWriter();
    private final SeasonReader reader = new SeasonReader();

    @Test
    void aLeagueWithDifferentAgesIsSavedAndReadBackEqualWithTheSameAges() {
        League league = leagueWithDifferentAges();
        Season season = new Season(league);

        Season resumed = reader.read(new ByteArrayInputStream(SeasonSaveRoundTripTest.save(season)));

        assertThat(resumed.league()).isEqualTo(league);
        assertThat(agesOf(resumed.league())).isEqualTo(agesOf(league));
        assertThat(agesOf(league).stream().distinct().count()).isGreaterThan(1);
    }

    @Test
    void aSaveWithoutAgesIsReadGivingEveryPlayerTheDefaultAge() {
        byte[] oldSave = saveWithoutAges(new Season(leagueWithDifferentAges()));

        Season resumed = reader.read(new ByteArrayInputStream(oldSave));

        assertThat(agesOf(resumed.league())).isNotEmpty().allMatch(age -> age == Player.DEFAULT_AGE);
    }

    @Test
    void aSaveWithoutAgesWrittenAgainContainsTheAgeOfEveryPlayer() {
        byte[] oldSave = saveWithoutAges(new Season(leagueWithDifferentAges()));
        Season resumed = reader.read(new ByteArrayInputStream(oldSave));

        byte[] rewritten = SeasonSaveRoundTripTest.save(resumed);

        JsonNode root = json.readTree(rewritten);
        List<JsonNode> players = playersOf(root);
        assertThat(players).isNotEmpty().allMatch(player -> player.has("age"));
        assertThat(players).allMatch(player -> player.get("age").intValue() == Player.DEFAULT_AGE);
    }

    @Test
    void theFormatVersionOfTheSaveStaysTheSame() {
        Season season = new Season(leagueWithDifferentAges());

        JsonNode root = json.readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(root.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
    }

    private byte[] saveWithoutAges(Season season) {
        JsonNode root = json.readTree(SeasonSaveRoundTripTest.save(season));
        for (JsonNode player : playersOf(root)) {
            ((ObjectNode) player).remove("age");
        }
        return json.writeValueAsBytes(root);
    }

    private List<JsonNode> playersOf(JsonNode root) {
        List<JsonNode> players = new ArrayList<>();
        JsonNode groups = root.get("groups");
        for (int groupIndex = 0; groupIndex < groups.size(); groupIndex++) {
            JsonNode teams = groups.get(groupIndex).get("teams");
            for (int teamIndex = 0; teamIndex < teams.size(); teamIndex++) {
                JsonNode squadPlayers = teams.get(teamIndex).get("squad").get("players");
                for (int playerIndex = 0; playerIndex < squadPlayers.size(); playerIndex++) {
                    players.add(squadPlayers.get(playerIndex));
                }
            }
        }
        return players;
    }

    private League leagueWithDifferentAges() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        List<LeagueGroup> groups = league.groups().stream()
                .map(this::groupWithDifferentAges)
                .toList();
        return new League(league.seed(), groups, league.userTeamName());
    }

    private LeagueGroup groupWithDifferentAges(LeagueGroup group) {
        List<LeagueTeam> teams = group.teams().stream()
                .map(this::teamWithDifferentAges)
                .toList();
        return new LeagueGroup(group.division(), group.index(), teams, group.calendar());
    }

    private LeagueTeam teamWithDifferentAges(LeagueTeam team) {
        Squad squad = team.squad();
        List<Player> players = new ArrayList<>();
        for (int index = 0; index < squad.players().size(); index++) {
            Player player = squad.players().get(index);
            int age = Player.MIN_AGE + index % AGE_SPAN;
            players.add(new Player(player.name(), player.role(), age, player.attributes()));
        }
        Squad aged = new Squad(squad.name(), squad.coach(), players);
        return new LeagueTeam(aged, team.tier());
    }

    private List<Integer> agesOf(League league) {
        List<Integer> ages = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                for (Player player : team.squad().players()) {
                    ages.add(player.age());
                }
            }
        }
        return ages;
    }
}
