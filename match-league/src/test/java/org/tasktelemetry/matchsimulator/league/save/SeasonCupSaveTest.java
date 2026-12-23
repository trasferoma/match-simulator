package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.OptionalInt;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.Cup;
import org.tasktelemetry.matchsimulator.league.model.CupDecision;
import org.tasktelemetry.matchsimulator.league.model.CupSchedule;
import org.tasktelemetry.matchsimulator.league.model.CupTie;
import org.tasktelemetry.matchsimulator.league.model.CupTurnResult;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileWriter;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonCupSaveTest {

    private static final long LEAGUE_SEED = 7L;
    private static final long GENERATED_SEED = 31L;
    private static final int ROUND_COUNT = 6;
    private static final int ROUNDS_CLOSED = 3;
    private static final int ROUNDS_SIMULATED = 3;
    private static final int PREVIOUS_VERSION = 2;
    private static final int UNKNOWN_FUTURE_VERSION = SeasonDocument.FORMAT_VERSION + 1;

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();
    private final LeagueSimulator simulator = LeagueSimulator.standard();

    @Test
    void aCupInTheMiddleIsReadBackWithItsClosedTurnsAndTheTurnWaiting() {
        Season season = seasonWithTurnTwoWaiting();

        Season resumed = roundTrip(season);

        assertThat(resumed.cup()).isEqualTo(season.cup());
        assertThat(resumed.pendingCupTurn()).isEqualTo(OptionalInt.of(2));
        assertThat(resumed.cupSurvivors()).isEqualTo(season.cupSurvivors());
        assertThat(resumed.closedResults()).isEqualTo(season.closedResults());
    }

    @Test
    void theTiesDecidedInRegulationTimeExtraTimeAndPenaltiesKeepTheirDecisionAndTheShootoutGoals() {
        Season season = seasonWithTwoClosedTurns();

        Season resumed = roundTrip(season);

        List<CupTie> firstTurnTies = resumed.cup().closedTurns().get(0).ties();
        assertThat(firstTurnTies).extracting(CupTie::decision)
                .containsExactly(CupDecision.FULL_TIME, CupDecision.EXTRA_TIME, CupDecision.PENALTIES,
                        CupDecision.FULL_TIME);
        CupTie penaltyTie = firstTurnTies.get(2);
        assertThat(penaltyTie.homeShootoutGoals()).isEqualTo(4);
        assertThat(penaltyTie.awayShootoutGoals()).isEqualTo(5);
        assertThat(penaltyTie.winner()).isEqualTo("b2");
        assertThat(resumed.cup()).isEqualTo(season.cup());
    }

    @Test
    void aSeasonSimulatedUpToTheMiddleIsReadBackWithTheCupOfTheSimulation() {
        Season season = Season.started(smallGeneratedLeague());
        for (int round = 1; round <= ROUNDS_SIMULATED; round++) {
            simulator.simulateRound(season);
        }

        Season resumed = roundTrip(season);

        assertThat(resumed.cup()).isEqualTo(season.cup());
        assertThat(resumed.cup().closedTurns()).isNotEmpty();
        assertThat(resumed.pendingCupTurn()).isEqualTo(season.pendingCupTurn());
    }

    @Test
    void aFinishedSeasonIsReadBackWithTheWinnerOfTheCup() {
        Season season = Season.started(smallGeneratedLeague());
        simulator.simulateSeason(season);

        Season resumed = roundTrip(season);

        assertThat(resumed.isOver()).isTrue();
        assertThat(resumed.cup().winner()).isEqualTo(season.cup().winner());
        assertThat(resumed.cup()).isEqualTo(season.cup());
    }

    @Test
    void theSeasonBornFromTheSeasonPassageIsReadBackAndPlayedToTheEnd() {
        Season finished = Season.started(smallGeneratedLeague());
        simulator.simulateSeason(finished);
        Season next = NextSeasonStarter.standard().startNextSeason(finished);

        Season resumed = roundTrip(next);

        assertThat(resumed.league()).isEqualTo(next.league());
        assertThat(resumed.cup()).isEqualTo(next.cup());
        assertThat(resumed.cup().isScheduled()).isTrue();
        assertThat(resumed.cup().closedTurns()).isEmpty();
        simulator.simulateSeason(resumed);
        assertThat(resumed.isOver()).isTrue();
        assertThat(resumed.cup().isComplete()).isTrue();
    }

    @Test
    void theSavedFileIsTheCurrentVersionAndWritesTheCupCalendarAndTheClosedTurns() {
        Season season = seasonWithTurnTwoWaiting();

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        JsonNode cup = saved.get("cup");
        assertThat(cup.get("turnsAfterRound").size()).isEqualTo(3);
        assertThat(cup.get("closedTurns").size()).isEqualTo(1);
        JsonNode penaltyTie = cup.get("closedTurns").get(0).get("ties").get(2);
        assertThat(penaltyTie.get("decision").asString()).isEqualTo("PENALTIES");
        assertThat(penaltyTie.get("homeShootoutGoals").intValue()).isEqualTo(4);
        assertThat(penaltyTie.get("awayShootoutGoals").intValue()).isEqualTo(5);
        assertThat(penaltyTie.get("winner").asString()).isEqualTo("b2");
    }

    @Test
    void aSeasonWithoutCupIsWrittenWithAnEmptyCupAndReadBackWithoutOne() {
        Season season = new Season(league());

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        Season resumed = roundTrip(season);

        assertThat(saved.get("cup").get("turnsAfterRound").size()).isZero();
        assertThat(saved.get("cup").get("closedTurns").size()).isZero();
        assertThat(resumed.cup()).isEqualTo(Cup.none());
        assertThat(resumed.pendingCupTurn()).isEmpty();
    }

    @Test
    void aPreviousVersionFileIsOpenedWithoutCupAndPlayedToTheEndWithoutCup() {
        ObjectNode save = previousVersionSaveOf(new Season(smallGeneratedLeague()));

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.cup()).isEqualTo(Cup.none());
        assertThat(resumed.pendingCupTurn()).isEmpty();
        simulator.simulateSeason(resumed);
        assertThat(resumed.isOver()).isTrue();
        assertThat(resumed.cup().isScheduled()).isFalse();
        assertThat(resumed.cup().closedTurns()).isEmpty();
    }

    @Test
    void aPreviousVersionFileIgnoresACupFieldItCouldNotHaveWritten() {
        ObjectNode save = previousVersionSaveOf(seasonWithTwoClosedTurns());
        save.set("cup", json.readTree(SeasonSaveRoundTripTest.save(seasonWithTwoClosedTurns())).get("cup"));

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.cup()).isEqualTo(Cup.none());
    }

    @Test
    void aPreviousVersionFileIsRewrittenAsTheCurrentVersionWithAnEmptyCup() {
        ObjectNode save = previousVersionSaveOf(new Season(smallGeneratedLeague()));
        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        JsonNode rewritten = json.readTree(SeasonSaveRoundTripTest.save(resumed));

        assertThat(rewritten.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(rewritten.get("cup").get("turnsAfterRound").size()).isZero();
        assertThat(rewritten.get("cup").get("closedTurns").size()).isZero();
    }

    @Test
    void aVersionFourFileWithoutTheCupFieldIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove("cup"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("cup");
    }

    @Test
    void aVersionAfterTheCurrentOneIsRefused() {
        InvalidSaveFileException exception = refusedAfter(save -> save.put("formatVersion", UNKNOWN_FUTURE_VERSION));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.UNKNOWN_VERSION);
        assertThat(exception.getMessage()).contains("versione " + UNKNOWN_FUTURE_VERSION);
    }

    @Test
    void aTieOfATeamThatDoesNotExistIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tie(save, 0, 0).put("home", "zz"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("cup.closedTurns[0].ties[0].home").contains("zz");
    }

    @Test
    void aByeOfATeamThatDoesNotExistIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> turn(save, 0).putArray("byes").add("zz"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("cup.closedTurns[0].byes[0]").contains("zz");
    }

    @Test
    void aTurnThatDoesNotFollowThePreviousOneIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> turn(save, 1).put("turn", 3));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("cup.closedTurns[1].turn");
    }

    @Test
    void aWinnerOutsideTheTieIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tie(save, 1, 0).put("winner", "b3"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("cup.closedTurns[1].ties[0].winner").contains("b3");
    }

    @Test
    void anUnknownDecisionIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tie(save, 0, 2).put("decision", "GOLDEN_GOAL"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("cup.closedTurns[0].ties[2].decision");
    }

    @Test
    void aShootoutSeriesWithADecisionOtherThanPenaltiesIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tie(save, 0, 2).put("decision", "FULL_TIME"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("cup.closedTurns[0].ties[2]").contains("shootout");
    }

    @Test
    void aPenaltiesDecisionWithGoalsThatAreNotLevelIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> tie(save, 0, 0).put("decision", "PENALTIES"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("cup.closedTurns[0].ties[0]");
    }

    @Test
    void aCalendarThatDoesNotIncreaseIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ArrayNode rounds = cup(save).putArray("turnsAfterRound");
            rounds.add(3).add(3).add(5);
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("cup.turnsAfterRound");
    }

    @Test
    void aClosedTurnNotYetDueAfterTheClosedRoundsIsRefusedNamingTheCup() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ArrayNode rounds = cup(save).putArray("turnsAfterRound");
            rounds.add(2).add(4).add(5);
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("cup");
    }

    @Test
    void aTeamEliminatedInAnEarlierTurnThatPlaysAgainIsRefusedNamingTheCup() {
        InvalidSaveFileException exception = refusedAfter(save -> {
            ObjectNode replayed = tie(save, 1, 1);
            replayed.put("home", "a3");
            replayed.put("winner", "a3");
        });

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("cup").contains("eliminated").contains("a3");
    }

    @Test
    void aFailureWhilePreparingTheCupEmitsNoByteAtAll() {
        Season season = seasonWithTwoClosedTurns();
        SeasonDocumentMapper failing = new SeasonDocumentMapper(TeamFileWriter.italian(), TeamFileReader.italian(),
                SaveFileErrors.italian()) {
            @Override
            SeasonDocument.CupEntry toCupEntry(Cup ignored) {
                throw new IllegalStateException("cup serialization failure");
            }
        };
        RecordingOutput output = new RecordingOutput();

        assertThatThrownBy(() -> new SeasonWriter(failing).write(season, output))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("cup serialization failure");

        assertThat(output.writes).isZero();
    }

    private Season seasonWithTurnTwoWaiting() {
        Cup cup = Cup.scheduled(CupSchedule.spreadOver(8, ROUND_COUNT)).withClosedTurn(firstTurn());
        return new Season(league(), closedRounds(ROUNDS_CLOSED), Absences.none(), cup);
    }

    private Season seasonWithTwoClosedTurns() {
        Cup cup = Cup.scheduled(CupSchedule.spreadOver(8, ROUND_COUNT))
                .withClosedTurn(firstTurn())
                .withClosedTurn(secondTurn());
        return new Season(league(), closedRounds(ROUNDS_CLOSED), Absences.none(), cup);
    }

    private CupTurnResult firstTurn() {
        CupTie regulation = tie("a1", "a2", 2, 0, 0, 0, "a1", CupDecision.FULL_TIME);
        CupTie extraTime = tie("a3", "a4", 1, 2, 0, 0, "a4", CupDecision.EXTRA_TIME);
        CupTie penalties = tie("b1", "b2", 1, 1, 4, 5, "b2", CupDecision.PENALTIES);
        CupTie lateRegulation = tie("b3", "b4", 0, 1, 0, 0, "b4", CupDecision.FULL_TIME);
        List<CupTie> ties = List.of(regulation, extraTime, penalties, lateRegulation);
        List<String> noByes = List.of();
        return new CupTurnResult(1, ties, noByes);
    }

    private CupTurnResult secondTurn() {
        CupTie penalties = tie("a1", "a4", 0, 0, 3, 2, "a1", CupDecision.PENALTIES);
        CupTie extraTime = tie("b2", "b4", 2, 1, 0, 0, "b2", CupDecision.EXTRA_TIME);
        List<CupTie> ties = List.of(penalties, extraTime);
        List<String> noByes = List.of();
        return new CupTurnResult(2, ties, noByes);
    }

    private CupTie tie(String home, String away, int homeGoals, int awayGoals, int homeShootoutGoals,
            int awayShootoutGoals, String winner, CupDecision decision) {
        return new CupTie(home, away, homeGoals, awayGoals, homeShootoutGoals, awayShootoutGoals, winner, decision);
    }

    private League league() {
        LeagueGroup upper = RosterSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup lower = RosterSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(LEAGUE_SEED, List.of(upper, lower), "a1");
    }

    private League smallGeneratedLeague() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        List<TierBand> bands = List.of(medium, weak);
        DivisionProfile upper = new DivisionProfile("A", 1, bands, 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile profile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(profile, GENERATED_SEED);
    }

    private List<List<MatchResult>> closedRounds(int count) {
        League league = league();
        List<List<MatchResult>> rounds = new ArrayList<>();
        for (int round = 1; round <= count; round++) {
            rounds.add(resultsOfRound(league, round));
        }
        return rounds;
    }

    private List<MatchResult> resultsOfRound(League league, int round) {
        List<MatchResult> results = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (Fixture fixture : group.calendar().fixturesOf(round)) {
                results.add(new MatchResult(round, fixture.home(), fixture.away(), 1, 0));
            }
        }
        return results;
    }

    private Season roundTrip(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private ObjectNode previousVersionSaveOf(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        ObjectNode save = (ObjectNode) json.readTree(saved);
        save.put("formatVersion", PREVIOUS_VERSION);
        save.remove("cup");
        return save;
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        byte[] saved = SeasonSaveRoundTripTest.save(seasonWithTwoClosedTurns());
        ObjectNode save = (ObjectNode) json.readTree(saved);
        edit.accept(save);
        byte[] content = json.writeValueAsBytes(save);
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
    }

    private ObjectNode cup(ObjectNode save) {
        return (ObjectNode) save.get("cup");
    }

    private ObjectNode turn(ObjectNode save, int turnIndex) {
        return (ObjectNode) cup(save).get("closedTurns").get(turnIndex);
    }

    private ObjectNode tie(ObjectNode save, int turnIndex, int tieIndex) {
        return (ObjectNode) turn(save, turnIndex).get("ties").get(tieIndex);
    }

    private static final class RecordingOutput extends OutputStream {

        private int writes;

        @Override
        public void write(int value) {
            writes++;
        }

        @Override
        public void write(byte[] bytes, int offset, int length) {
            writes++;
        }
    }
}
