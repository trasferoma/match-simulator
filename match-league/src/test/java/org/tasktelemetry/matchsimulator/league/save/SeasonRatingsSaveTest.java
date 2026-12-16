package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.coach.config.Formation;
import org.tasktelemetry.matchsimulator.coach.human.LineupDraft;
import org.tasktelemetry.matchsimulator.coach.human.LineupLetter;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.TestLedgers;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.generation.DevelopmentTraitsGenerator;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.RatingLedger;
import org.tasktelemetry.matchsimulator.summary.MatchRatings;
import org.tasktelemetry.matchsimulator.summary.PlayerRating;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonRatingsSaveTest {

    private static final long LEAGUE_SEED = 7L;
    private static final String USER_TEAM = "a1";
    private static final String OPPONENT_TEAM = "a2";
    private static final int SEASON_NUMBER = 3;
    private static final int REQUIRED_RESERVES = 4;
    private static final int VERY_OLD_AGE = 44;
    private static final Formation FOUR_FOUR_TWO = new Formation(4, 4, 2, 0);

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();
    private final DevelopmentTraitsGenerator traitsGenerator = DevelopmentTraitsGenerator.standard();

    @Test
    void theSeasonNumberAndTheRatingsAreReadBack() {
        Season season = seasonWithRatings();

        Season resumed = roundTrip(season);

        assertThat(resumed.seasonNumber()).isEqualTo(SEASON_NUMBER);
        assertThat(resumed.ratings()).isEqualTo(season.ratings());
        assertThat(resumed.ratings().entries()).hasSize(3);
    }

    @Test
    void theSavedFileIsTheCurrentVersionAndWritesTheRatingsInTheOrderOfTheLedger() {
        Season season = seasonWithRatings();

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(saved.get("seasonNumber").intValue()).isEqualTo(SEASON_NUMBER);
        JsonNode ratings = saved.get("ratings");
        assertThat(ratings.size()).isEqualTo(3);
        assertThat(ratings.get(0).get("team").asString()).isEqualTo(USER_TEAM);
        assertThat(ratings.get(1).get("team").asString()).isEqualTo(USER_TEAM);
        assertThat(ratings.get(2).get("team").asString()).isEqualTo(OPPONENT_TEAM);
        JsonNode firstRating = ratings.get(0);
        assertThat(firstRating.has("player") && firstRating.has("matches") && firstRating.has("minutes")).isTrue();
        assertThat(firstRating.has("ratingMinutesSum")).isTrue();
    }

    @Test
    void aSeasonWithoutRatingsIsWrittenWithAnEmptyListAndTheFirstSeasonNumber() {
        Season season = new Season(league());

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        Season resumed = roundTrip(season);

        assertThat(saved.get("ratings").size()).isZero();
        assertThat(saved.get("seasonNumber").intValue()).isEqualTo(1);
        assertThat(resumed.seasonNumber()).isEqualTo(1);
        assertThat(resumed.ratings()).isEqualTo(RatingLedger.EMPTY);
    }

    @Test
    void theTraitsOfThePlayersAreWrittenAndReadBackAsTheyAre() {
        League league = SeasonSaveRoundTripTest.generatedLeagueWithUserTeam();

        Season resumed = roundTrip(new Season(league));

        assertThat(resumed.league()).isEqualTo(league);
        assertThat(playersOf(resumed.league())).anyMatch(player -> !player.traits().equals(DevelopmentTraits.NEUTRAL));
    }

    @Test
    void theSeasonNumberAndTheRatingsOfTheNewSeasonArePreservedWithTheRememberedLineup() {
        Season season = seasonWithRatings();
        season.confirmUserLineup(completeDraftOf(userSquad()), List.of());

        Season resumed = roundTrip(season);

        assertThat(resumed.userLineup()).isEqualTo(season.userLineup());
        assertThat(resumed.seasonNumber()).isEqualTo(SEASON_NUMBER);
        assertThat(resumed.ratings()).isEqualTo(season.ratings());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3})
    void anOlderFileIsOpenedWithTheFirstSeasonAnEmptyLedgerAndTraitsGeneratedFromTheSeedOfTheFile(int version) {
        ObjectNode save = olderVersionSave(version);

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.seasonNumber()).isEqualTo(1);
        assertThat(resumed.ratings()).isEqualTo(RatingLedger.EMPTY);
        assertTraitsGeneratedFromTheSeed(resumed.league());
        assertThat(playersOf(resumed.league())).anyMatch(player -> !player.traits().equals(DevelopmentTraits.NEUTRAL));
    }

    @Test
    void aVersionThreeFileWithCupAndLineupIsReadBackWithTheCupTheLineupAndGeneratedTraits() {
        Season season = seasonWithCupAndLineup();
        ObjectNode save = olderVersionSaveOf(season, 3);

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.cup()).isEqualTo(season.cup());
        assertThat(resumed.cup().isScheduled()).isTrue();
        LineupDraft expectedLineup = season.userLineup().orElseThrow();
        LineupDraft readLineup = resumed.userLineup().orElseThrow();
        assertThat(readLineup.formation()).isEqualTo(expectedLineup.formation());
        assertThat(lettersByPlayerName(readLineup)).isEqualTo(lettersByPlayerName(expectedLineup));
        assertThat(resumed.seasonNumber()).isEqualTo(1);
        assertTraitsGeneratedFromTheSeed(resumed.league());
    }

    private Map<String, LineupLetter> lettersByPlayerName(LineupDraft draft) {
        Map<String, LineupLetter> letters = new LinkedHashMap<>();
        draft.letters().forEach((player, letter) -> letters.put(player.name(), letter));
        return letters;
    }

    @Test
    void anOlderFileRewrittenCarriesTheTraitsItWasGiven() {
        ObjectNode save = olderVersionSave(3);
        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        Season reread = roundTrip(resumed);

        assertThat(reread.league()).isEqualTo(resumed.league());
        assertThat(reread.seasonNumber()).isEqualTo(1);
    }

    @Test
    void aSaveWithAPlayerOfFortyFourYearsIsOpened() {
        ObjectNode save = validSave();
        ObjectNode firstPlayer = (ObjectNode) save.get("groups").get(0).get("teams").get(0).get("squad").get("players")
                .get(0);
        firstPlayer.put("age", VERY_OLD_AGE);

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        List<Player> players = playersOf(resumed.league());
        assertThat(players).anyMatch(player -> player.age() == VERY_OLD_AGE);
    }

    @Test
    void aVersionFourFileWithoutTheRatingsIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove("ratings"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("ratings");
    }

    @Test
    void aVersionFourFileWithoutTheSeasonNumberIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove("seasonNumber"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("seasonNumber");
    }

    @Test
    void aSeasonNumberBelowOneIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> save.put("seasonNumber", 0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("seasonNumber");
    }

    @Test
    void aRatingOfATeamThatDoesNotExistIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> rating(save, 0).put("team", "zz"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("ratings[0].team").contains("zz");
    }

    @Test
    void aRatingOfAPlayerNotInTheRosterIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> rating(save, 0).put("player", "Primavera 3.1"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("ratings[0].player").contains("Primavera 3.1");
    }

    @Test
    void aRatingWithMinutesThatAreNotPositiveIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> rating(save, 1).put("minutes", 0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("ratings[1]");
    }

    @Test
    void aRatingWithoutMatchesIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> rating(save, 1).put("matches", 0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("ratings[1]");
    }

    @Test
    void aRatingSumOutsideTheScaleIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> rating(save, 2).put("ratingMinutesSum", 1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("ratings[2]");
    }

    @Test
    void twoRatingsOfTheSamePlayerAreRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ArrayNode ratings = (ArrayNode) save.get("ratings");
            ratings.add(rating(save, 0).deepCopy());
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("ratings");
    }

    private Season seasonWithRatings() {
        League league = league();
        Squad home = league.teamNamed(USER_TEAM).squad();
        Squad away = league.teamNamed(OPPONENT_TEAM).squad();
        Player striker = RosterSquads.player(home, Role.FORWARD, 1);
        Player goalkeeper = RosterSquads.player(home, Role.GOALKEEPER, 1);
        Player defender = RosterSquads.player(away, Role.DEFENDER, 1);
        PlayerRating strikerFirst = new PlayerRating(USER_TEAM, striker.name(), Role.FORWARD, 90, 85);
        PlayerRating goalkeeperFirst = new PlayerRating(USER_TEAM, goalkeeper.name(), Role.GOALKEEPER, 90, 70);
        PlayerRating defenderFirst = new PlayerRating(OPPONENT_TEAM, defender.name(), Role.DEFENDER, 75, 55);
        PlayerRating strikerSecond = new PlayerRating(USER_TEAM, striker.name(), Role.FORWARD, 45, 62);
        MatchRatings first = new MatchRatings(List.of(strikerFirst, goalkeeperFirst), List.of(defenderFirst));
        MatchRatings second = new MatchRatings(List.of(strikerSecond), List.of());
        RatingLedger afterFirst = TestLedgers.ratingsOfMatch(league, first);
        RatingLedger ledger = TestLedgers.withMatch(league, afterFirst, second);
        return new Season(league, List.of(), Absences.none(), Cup.none(), SEASON_NUMBER, ledger);
    }

    private Season seasonWithCupAndLineup() {
        Season season = Season.started(league());
        season.confirmUserLineup(completeDraftOf(userSquad()), List.of());
        return season;
    }

    private League league() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, USER_TEAM, OPPONENT_TEAM, "a3", "a4");
        return new League(LEAGUE_SEED, List.of(group), USER_TEAM);
    }

    private Squad userSquad() {
        return league().teamNamed(USER_TEAM).squad();
    }

    private LineupDraft completeDraftOf(Squad squad) {
        Player goalkeeper = RosterSquads.player(squad, Role.GOALKEEPER, 1);
        LineupDraft draft = LineupDraft.empty(FOUR_FOUR_TWO, REQUIRED_RESERVES)
                .withLetter(goalkeeper, LineupLetter.GOALKEEPER);
        draft = withLetters(draft, squad, Role.DEFENDER, 4, LineupLetter.DEFENDER);
        draft = withLetters(draft, squad, Role.MIDFIELDER, 4, LineupLetter.MIDFIELDER);
        draft = withLetters(draft, squad, Role.FORWARD, 2, LineupLetter.FORWARD);
        return RosterSquads.withReserves(draft, squad, REQUIRED_RESERVES);
    }

    private LineupDraft withLetters(LineupDraft draft, Squad squad, Role role, int count, LineupLetter letter) {
        LineupDraft updated = draft;
        for (int number = 1; number <= count; number++) {
            Player player = RosterSquads.player(squad, role, number);
            updated = updated.withLetter(player, letter);
        }
        return updated;
    }

    private ObjectNode olderVersionSave(int version) {
        return olderVersionSaveOf(seasonWithCupAndLineup(), version);
    }

    private ObjectNode olderVersionSaveOf(Season season, int version) {
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(season));
        save.put("formatVersion", version);
        save.remove("seasonNumber");
        save.remove("ratings");
        removeTraits(save);
        return save;
    }

    private void removeTraits(ObjectNode save) {
        for (JsonNode group : save.get("groups")) {
            for (JsonNode team : group.get("teams")) {
                for (JsonNode player : team.get("squad").get("players")) {
                    ObjectNode writtenPlayer = (ObjectNode) player;
                    writtenPlayer.remove("growth");
                    writtenPlayer.remove("resilience");
                }
            }
        }
    }

    private void assertTraitsGeneratedFromTheSeed(League league) {
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                for (Player player : team.squad().players()) {
                    DevelopmentTraits expected = traitsGenerator.traitsFor(league.seed(), team.name(), player.name());
                    assertThat(player.traits()).isEqualTo(expected);
                }
            }
        }
    }

    private List<Player> playersOf(League league) {
        List<Player> players = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                players.addAll(team.squad().players());
            }
        }
        return players;
    }

    private Season roundTrip(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private ObjectNode validSave() {
        byte[] saved = SeasonSaveRoundTripTest.save(seasonWithRatings());
        return (ObjectNode) json.readTree(saved);
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        ObjectNode save = validSave();
        edit.accept(save);
        byte[] content = json.writeValueAsBytes(save);
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
    }

    private ObjectNode rating(ObjectNode save, int index) {
        return (ObjectNode) save.get("ratings").get(index);
    }
}
