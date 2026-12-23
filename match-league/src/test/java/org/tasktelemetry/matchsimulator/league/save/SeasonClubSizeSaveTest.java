package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositions;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonClubSizeSaveTest {

    private static final int VERSION_WITHOUT_CLUB_SIZE_TRACK = 14;
    private static final String EXPECTED_POSITIONS_FIELD = "expectedPositions";
    private static final ClubSizeTrack FIRST_TRACK = new ClubSizeTrack(1, 0);
    private static final ClubSizeTrack SECOND_TRACK = new ClubSizeTrack(0, 2);

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();

    static Stream<Consumer<ArrayNode>> incoherentExpectedPositions() {
        Consumer<ArrayNode> missingATeam = listed -> listed.remove(0);
        Consumer<ArrayNode> strangerAdded = listed -> listed.addObject()
                .put("team", "Nessuna Squadra")
                .put("position", 1);
        Consumer<ArrayNode> teamListedTwice = listed -> listed.add(listed.get(0));
        return Stream.of(missingATeam, strangerAdded, teamListedTwice);
    }

    @Test
    void theExpectedPositionsAndTheCountersOfEveryAccountAreReadBackIdentical() {
        Season season = startedSeasonWithChangedAccounts();

        Season resumed = read(savedDocumentOf(season));

        assertThat(resumed.expectedPositions().isEmpty()).isFalse();
        assertThat(resumed.expectedPositions()).isEqualTo(season.expectedPositions());
        assertThat(resumed.economy()).isEqualTo(season.economy());
    }

    @Test
    void anEmptyExpectedPositionsListIsNotWrittenAndIsReadBackEmpty() {
        Season season = new Season(SeasonSaveRoundTripTest.generatedLeagueWithUserTeam());
        ObjectNode save = savedDocumentOf(season);

        Season resumed = read(save);

        assertThat(save.has(EXPECTED_POSITIONS_FIELD)).isFalse();
        assertThat(resumed.expectedPositions()).isEqualTo(ExpectedPositions.none());
    }

    @Test
    void aFileOfTheVersionBeforeTheClubSizeTrackIsOpenedWithoutExpectedPositionsAndWithZeroCounters() {
        Season season = startedSeasonWithChangedAccounts();
        ObjectNode former = savedDocumentOf(season);
        former.put("formatVersion", VERSION_WITHOUT_CLUB_SIZE_TRACK);

        Season opened = read(former);

        assertThat(opened.expectedPositions()).isEqualTo(ExpectedPositions.none());
        for (Map.Entry<String, ClubAccount> held : season.economy().accounts().entrySet()) {
            ClubAccount openedAccount = opened.economy().account(held.getKey());
            assertThat(openedAccount.size()).isEqualTo(held.getValue().size());
            assertThat(openedAccount.sizeTrack()).isEqualTo(ClubSizeTrack.none());
        }
    }

    @Test
    void anAccountWithoutTheCountersIsOpenedWithZeroCounters() {
        Season season = startedSeasonWithChangedAccounts();
        String changedTeam = teamWithTrack(season, FIRST_TRACK);
        ObjectNode save = savedDocumentOf(season);
        ObjectNode account = accountOf(save, changedTeam);
        account.remove("seasonsFarBelowExpectations");
        account.remove("seasonsLargeInLowestSeries");

        Season opened = read(save);

        assertThat(opened.economy().account(changedTeam).sizeTrack()).isEqualTo(ClubSizeTrack.none());
    }

    @ParameterizedTest
    @ValueSource(strings = {"seasonsFarBelowExpectations", "seasonsLargeInLowestSeries"})
    void aNegativeCounterIsRefusedNamingTheAccount(String counter) {
        Season season = startedSeasonWithChangedAccounts();
        String changedTeam = teamWithTrack(season, FIRST_TRACK);
        ObjectNode save = savedDocumentOf(season);
        accountOf(save, changedTeam).put(counter, -1);

        assertThatThrownBy(() -> read(save))
                .isInstanceOfSatisfying(InvalidSaveFileException.class, exception -> {
                    assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
                    assertThat(exception.getMessage()).contains("economy.accounts[");
                });
    }

    @ParameterizedTest
    @MethodSource("incoherentExpectedPositions")
    void incoherentExpectedPositionsAreRefusedNamingTheField(Consumer<ArrayNode> edit) {
        ObjectNode save = savedDocumentOf(startedSeasonWithChangedAccounts());
        edit.accept((ArrayNode) save.get(EXPECTED_POSITIONS_FIELD));

        assertThatThrownBy(() -> read(save))
                .isInstanceOfSatisfying(InvalidSaveFileException.class, exception -> {
                    assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
                    assertThat(exception.getMessage()).contains(EXPECTED_POSITIONS_FIELD);
                });
    }

    private Season startedSeasonWithChangedAccounts() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();
        Season season = FirstSeasonStarter.standardWithoutMarket().start(league);
        LeagueEconomy economy = season.economy();
        List<String> teams = economy.accounts().keySet().stream().toList();
        String firstTeam = teams.get(0);
        String secondTeam = teams.get(1);
        ClubAccount first = economy.account(firstTeam).withSize(ClubSize.LARGE, FIRST_TRACK);
        ClubAccount second = economy.account(secondTeam).withSize(ClubSize.SMALL, SECOND_TRACK);
        LeagueEconomy withFirst = economy.withAccount(firstTeam, first);
        LeagueEconomy withBoth = withFirst.withAccount(secondTeam, second);
        season.recordEconomy(withBoth);
        return season;
    }

    private String teamWithTrack(Season season, ClubSizeTrack track) {
        return season.economy().accounts().entrySet().stream()
                .filter(held -> held.getValue().sizeTrack().equals(track))
                .map(Map.Entry::getKey)
                .findFirst()
                .orElseThrow();
    }

    private ObjectNode accountOf(ObjectNode save, String team) {
        JsonNode accounts = save.get("economy").get("accounts");
        for (JsonNode account : accounts) {
            if (account.get("team").asString().equals(team)) {
                return (ObjectNode) account;
            }
        }
        throw new AssertionError("the account of " + team + " is not in the file");
    }

    private Season read(ObjectNode save) {
        byte[] content = json.writeValueAsBytes(save);
        return reader.read(new ByteArrayInputStream(content));
    }

    private ObjectNode savedDocumentOf(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return (ObjectNode) json.readTree(saved);
    }
}
