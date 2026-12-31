package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.Attachment;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationPhase;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationProfile;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalPrices;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalTalks;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TermPrice;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileWriter;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

class SeasonNegotiationSaveTest {

    private static final long GENERATED_SEED = 31L;
    private static final int ROUNDS_CLOSED = 2;
    private static final int FORMER_VERSION = 8;
    private static final String NEGOTIATION_FIELD = "negotiation";
    private static final String NOT_IN_THE_ROSTER = "Nessuno Qui";
    private static final String OPEN = NegotiationPhase.OPEN.name();
    private static final String BROKEN = NegotiationPhase.BROKEN.name();
    private static final String CLOSED = NegotiationPhase.CLOSED.name();
    private static final int PLAYERS_WITH_ATTACHMENT = 4;
    private static final int LAST_TALKS_PLAYER = 2;
    private static final int SHARE_LIMIT_DENOMINATOR = 10;
    private static final int FIRST_YEARS = 1;
    private static final int PREFERRED_YEARS = 2;
    private static final int LAST_YEARS = 3;
    private static final int SALARY_THOUSANDS = 500;
    private static final int OPEN_GAP_PERMILLE = 650;
    private static final int BROKEN_GAP_PERMILLE = 400;
    private static final int PATIENCE = 3;
    private static final int OPEN_PATIENCE = 2;
    private static final int REOPEN_ROUND = 7;
    private static final int CLOSING_BREAKS = 3;

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();
    private final LeagueSimulator simulator = LeagueSimulator.standard();

    @Test
    void openBrokenAndClosedTalksWithAttachmentsAndMissedRoundsAreReadBackEqual() {
        Season season = seasonWithNegotiations();

        Season resumed = roundTrip(season);

        assertThat(resumed.negotiations()).isEqualTo(season.negotiations());
        assertThat(resumed.negotiations().talks().entries()).hasSize(3);
        assertThat(resumed.negotiations().attachments().entries()).hasSize(PLAYERS_WITH_ATTACHMENT);
        assertThat(resumed.missedRounds()).isEqualTo(season.missedRounds());
        assertThat(resumed.missedRounds().entries()).hasSize(2);
        assertThat(resumed.economy()).isEqualTo(season.economy());
    }

    @Test
    void aSeasonResumedInTheMiddleOfTheTalksIsPlayedToTheEnd() {
        Season season = seasonWithNegotiations();

        Season resumed = roundTrip(season);
        simulator.simulateSeason(resumed);

        assertThat(resumed.isOver()).isTrue();
        assertThat(resumed.negotiations()).isEqualTo(season.negotiations());
    }

    @Test
    void aFinishedSeasonWithTalksStillRecordedIsReadBackEqual() {
        Season season = seasonWithNegotiations();
        simulator.simulateSeason(season);

        Season resumed = roundTrip(season);

        assertThat(season.negotiations().talks().entries()).isNotEmpty();
        assertThat(resumed.isOver()).isTrue();
        assertThat(resumed.negotiations()).isEqualTo(season.negotiations());
        assertThat(resumed.economy()).isEqualTo(season.economy());
    }

    @Test
    void theAttachmentsOfASeasonPassedToTheNextOneAreReadBackEqual() {
        Season finished = economySeason();
        signContractsOfTheUser(finished, PREFERRED_YEARS);
        simulator.simulateSeason(finished);
        Season next = NextSeasonStarter.standard().startNextSeason(finished);

        Season resumed = roundTrip(next);

        assertThat(next.negotiations().attachments().entries()).isNotEmpty();
        assertThat(next.negotiations().talks().entries()).isEmpty();
        assertThat(resumed.negotiations()).isEqualTo(next.negotiations());
        assertThat(resumed.missedRounds()).isEqualTo(next.missedRounds());
        simulator.simulateSeason(resumed);
        assertThat(resumed.isOver()).isTrue();
    }

    @Test
    void theSavedFileCarriesTheTalksTheAttachmentsAndTheMissedRoundsInTheAgreedShape() {
        Season season = seasonWithNegotiations();

        ObjectNode saved = saveOf(season);

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        ObjectNode negotiation = negotiation(saved);
        assertThat(negotiation.get("talks")).hasSize(3);
        assertThat(negotiation.get("attachments")).hasSize(PLAYERS_WITH_ATTACHMENT);
        assertThat(negotiation.get("missedRounds")).hasSize(2);
        ObjectNode open = talksOfPhase(saved, OPEN);
        assertThat(open.propertyNames()).containsExactly("team", "player", "phase", "preferredYears", "motives",
                "terms", "remainingGapPermille", "patience", "startPatience", "breaks", "reopenAfterRounds",
                "lastYears");
        assertThat(open.get("motives").get(0).propertyNames()).containsExactly("reason", "percent");
        assertThat(open.get("terms").get(0).propertyNames()).containsExactly("years", "minimumThousands",
                "openingRequestThousands");
        assertThat(negotiation.get("attachments").get(0).propertyNames()).containsExactly("team", "player",
                "playedPercent", "levelGapPercent");
        assertThat(negotiation.get("missedRounds").get(0).propertyNames()).containsExactly("team", "player",
                "rounds");
    }

    @Test
    void aSeasonWithTheEconomyButWithoutNegotiationsWritesTheEmptyLists() {
        Season season = economySeason();

        ObjectNode saved = saveOf(season);
        Season resumed = roundTrip(season);

        assertThat(negotiation(saved).get("talks")).isEmpty();
        assertThat(negotiation(saved).get("attachments")).isEmpty();
        assertThat(negotiation(saved).get("missedRounds")).isEmpty();
        assertThat(resumed.negotiations().isEmpty()).isTrue();
        assertThat(resumed.missedRounds()).isEqualTo(MissedRoundsLedger.EMPTY);
    }

    @Test
    void aSeasonWithoutTheEconomyWritesNoNegotiationFieldAndIsReadBackWithoutNegotiations() {
        Season season = new Season(smallGeneratedLeagueWithUserTeam());

        ObjectNode saved = saveOf(season);
        Season resumed = roundTrip(season);

        assertThat(saved.has(NEGOTIATION_FIELD)).isFalse();
        assertThat(resumed.negotiations().isEmpty()).isTrue();
        assertThat(resumed.missedRounds()).isEqualTo(MissedRoundsLedger.EMPTY);
    }

    @Test
    void aFileOfTheFormerFormatIsOpenedWithEmptyNegotiationsAndRewrittenInTheCurrentFormat() {
        Season season = seasonWithNegotiations();
        ObjectNode save = saveOf(season);
        save.put("formatVersion", FORMER_VERSION);
        save.remove(NEGOTIATION_FIELD);

        Season resumed = read(save);
        ObjectNode rewritten = saveOf(resumed);

        assertThat(resumed.economy()).isEqualTo(season.economy());
        assertThat(resumed.negotiations().isEmpty()).isTrue();
        assertThat(resumed.negotiations().attachments()).isEqualTo(AttachmentBook.EMPTY);
        assertThat(resumed.missedRounds()).isEqualTo(MissedRoundsLedger.EMPTY);
        assertThat(rewritten.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(negotiation(rewritten).get("talks")).isEmpty();
        simulator.simulateSeason(resumed);
        assertThat(resumed.isOver()).isTrue();
    }

    @Test
    void aFileOfTheCurrentFormatWithTheEconomyButWithoutTheNegotiationFieldIsOpenedWithEmptyNegotiations() {
        ObjectNode save = saveOf(seasonWithNegotiations());
        save.remove(NEGOTIATION_FIELD);

        Season resumed = read(save);

        assertThat(resumed.economy().isOpen()).isTrue();
        assertThat(resumed.negotiations().isEmpty()).isTrue();
    }

    @Test
    void anUnknownFieldInsideTheNegotiationIsIgnored() {
        ObjectNode save = saveOf(seasonWithNegotiations());
        negotiation(save).put("garbage", 1);
        talksOfPhase(save, OPEN).put("garbage", 1);
        ((ObjectNode) negotiation(save).get("attachments").get(0)).put("garbage", 1);

        Season resumed = read(save);

        assertThat(resumed.negotiations().talks().entries()).hasSize(3);
    }

    @Test
    void aNegotiationFieldInAFileOfTheFormerFormatIsRefusedNamingTheField() {
        ObjectNode save = saveOf(seasonWithNegotiations());
        save.put("formatVersion", FORMER_VERSION);

        InvalidSaveFileException exception = refusedContent(save);

        assertInconsistentAt(exception, NEGOTIATION_FIELD);
        assertThat(exception.getMessage()).contains("format " + FORMER_VERSION);
    }

    @Test
    void talksOfAPlayerOutsideTheRosterAreRefusedNamingThePlayer() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN)
                .put("player", NOT_IN_THE_ROSTER));

        assertInconsistentAt(exception, NEGOTIATION_FIELD);
        assertThat(exception.getMessage()).contains(NOT_IN_THE_ROSTER);
    }

    @Test
    void talksOfAPlayerOfAnotherTeamAreRefusedNamingThePlayer() {
        InvalidSaveFileException exception = refusedAfter(save -> moveTheTalksToAPlayerOfAnotherTeam(save));

        assertInconsistentAt(exception, NEGOTIATION_FIELD);
        assertThat(exception.getMessage()).contains("user team");
    }

    @Test
    void talksOfAPlayerWithoutAnExpiringContractAreRefusedNamingThePlayer() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN)
                .put("player", playerWithoutTalks(save)));

        assertInconsistentAt(exception, NEGOTIATION_FIELD);
        assertThat(exception.getMessage()).contains("expiring contract");
    }

    @Test
    void talksInAFileWithoutTheEconomyAreRefusedNamingTheOpenEconomy() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove("economy"));

        assertInconsistentAt(exception, NEGOTIATION_FIELD);
        assertThat(exception.getMessage()).contains("open economy");
    }

    @Test
    void anUnknownPhaseIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN).put("phase", "PAUSED"));

        assertInconsistentAt(exception, "negotiation.talks[", "].phase");
    }

    @Test
    void anUnknownMotiveReasonIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> motive(talksOfPhase(save, OPEN), 0)
                .put("reason", "NOT_A_REASON"));

        assertInconsistentAt(exception, "negotiation.talks[", "].motives[0].reason");
    }

    @Test
    void aMotiveOfZeroPercentIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> motive(talksOfPhase(save, OPEN), 0)
                .put("percent", 0));

        assertInconsistentAt(exception, "negotiation.talks[", "].motives[0]");
    }

    @Test
    void aTermOfZeroYearsIsRefusedNamingTheTerm() {
        InvalidSaveFileException exception = refusedAfter(save -> term(talksOfPhase(save, OPEN), 0).put("years", 0));

        assertInconsistentAt(exception, "negotiation.talks[", "].terms[0]");
    }

    @Test
    void aTermOfFourYearsIsRefusedNamingTheTerm() {
        InvalidSaveFileException exception = refusedAfter(save -> term(talksOfPhase(save, OPEN), 2).put("years", 4));

        assertInconsistentAt(exception, "negotiation.talks[", "].terms[2]");
    }

    @Test
    void thePreferredYearsOutOfRangeAreRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN)
                .put("preferredYears", 4));

        assertInconsistentAt(exception, "negotiation.talks[");
    }

    @Test
    void theLastYearsOutOfRangeAreRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN).put("lastYears", 0));

        assertInconsistentAt(exception, "negotiation.talks[");
    }

    @Test
    void aPriceListWithFewerThanThreeTermsIsRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(save -> terms(talksOfPhase(save, OPEN)).remove(2));

        assertInconsistentAt(exception, "negotiation.talks[");
        assertThat(exception.getMessage()).contains("3 terms");
    }

    @Test
    void aPriceListWithTermsOutOfOrderIsRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(this::swapTheYearsOfTheFirstTwoTerms);

        assertInconsistentAt(exception, "negotiation.talks[");
        assertThat(exception.getMessage()).contains("in order");
    }

    @Test
    void aMinimumThatIsNotPositiveIsRefusedNamingTheTerm() {
        InvalidSaveFileException exception = refusedAfter(save -> term(talksOfPhase(save, OPEN), 1)
                .put("minimumThousands", 0));

        assertInconsistentAt(exception, "negotiation.talks[", "].terms[1]");
    }

    @Test
    void anOpeningRequestBelowTheMinimumIsRefusedNamingTheTerm() {
        InvalidSaveFileException exception = refusedAfter(this::lowerTheOpeningOfTheSecondTermBelowItsMinimum);

        assertInconsistentAt(exception, "negotiation.talks[", "].terms[1]");
    }

    @Test
    void aGapAbove1000IsRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN)
                .put("remainingGapPermille", 1001));

        assertInconsistentAt(exception, "negotiation.talks[");
    }

    @Test
    void aNegativeGapIsRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN)
                .put("remainingGapPermille", -1));

        assertInconsistentAt(exception, "negotiation.talks[");
    }

    @Test
    void aPatienceAboveTheInitialOneIsRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN)
                .put("patience", PATIENCE + 1));

        assertInconsistentAt(exception, "negotiation.talks[");
    }

    @Test
    void anInitialPatienceThatIsNotPositiveIsRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN)
                .put("startPatience", 0));

        assertInconsistentAt(exception, "negotiation.talks[");
    }

    @Test
    void aPatienceThatIsNotPositiveInOpenTalksIsRefusedNamingThePatience() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN).put("patience", 0));

        assertInconsistentAt(exception, "negotiation.talks[", "].patience");
    }

    @Test
    void breaksBeyondTheMostOfTheProfilePlusOneAreRefusedNamingTheBreaks() {
        int tooMany = NegotiationProfile.defaults().reopening().maxBreaks() + 2;
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, BROKEN)
                .put("breaks", tooMany));

        assertInconsistentAt(exception, "negotiation.talks[", "].breaks");
    }

    @Test
    void theMostBreaksOfTheProfilePlusOneAreAccepted() {
        int mostBreaks = NegotiationProfile.defaults().reopening().maxBreaks() + 1;
        ObjectNode save = saveOf(seasonWithNegotiations());
        talksOfPhase(save, BROKEN).put("breaks", mostBreaks);

        Season resumed = read(save);

        assertThat(resumed.negotiations().talks().entries()).hasSize(3);
    }

    @Test
    void brokenTalksWithoutARoundToReopenAreRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, BROKEN)
                .put("reopenAfterRounds", 0));

        assertInconsistentAt(exception, "negotiation.talks[");
        assertThat(exception.getMessage()).contains("reopen round");
    }

    @Test
    void brokenTalksWithoutBreaksAreRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, BROKEN).put("breaks", 0));

        assertInconsistentAt(exception, "negotiation.talks[");
        assertThat(exception.getMessage()).contains("at least one break");
    }

    @Test
    void closedTalksWithoutBreaksAreRefusedNamingTheTalks() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, CLOSED).put("breaks", 0));

        assertInconsistentAt(exception, "negotiation.talks[");
        assertThat(exception.getMessage()).contains("at least one break");
    }

    @Test
    void twoTalksOfTheSamePlayerAreRefusedNamingTheList() {
        InvalidSaveFileException exception = refusedAfter(this::giveTheClosedTalksThePlayerOfTheOpenOnes);

        assertInconsistentAt(exception, "negotiation.talks");
        assertThat(exception.getMessage()).contains("more than one talks");
    }

    @Test
    void anAttachmentWithAPlayedPercentAbove100IsRefusedNamingTheAttachment() {
        InvalidSaveFileException exception = refusedAfter(save -> attachment(save, 0).put("playedPercent", 101));

        assertInconsistentAt(exception, "negotiation.attachments[0]");
    }

    @Test
    void anAttachmentWithANegativePlayedPercentIsRefusedNamingTheAttachment() {
        InvalidSaveFileException exception = refusedAfter(save -> attachment(save, 1).put("playedPercent", -1));

        assertInconsistentAt(exception, "negotiation.attachments[1]");
    }

    @Test
    void anAttachmentOfAPlayerOutsideTheRosterIsRefusedNamingThePlayer() {
        InvalidSaveFileException exception = refusedAfter(save -> attachment(save, 0)
                .put("player", NOT_IN_THE_ROSTER));

        assertInconsistentAt(exception, NEGOTIATION_FIELD);
        assertThat(exception.getMessage()).contains(NOT_IN_THE_ROSTER);
    }

    @Test
    void twoAttachmentsOfTheSamePlayerAreRefusedNamingTheList() {
        InvalidSaveFileException exception = refusedAfter(save -> attachments(save)
                .add(attachment(save, 0).deepCopy()));

        assertInconsistentAt(exception, "negotiation.attachments");
        assertThat(exception.getMessage()).contains("more than one attachment");
    }

    @Test
    void missedRoundsAboveTheClosedRoundsAreRefusedNamingTheList() {
        InvalidSaveFileException exception = refusedAfter(save -> missedRound(save, 0)
                .put("rounds", ROUNDS_CLOSED + 1));

        assertInconsistentAt(exception, "negotiation.missedRounds");
        assertThat(exception.getMessage()).contains("closed rounds");
    }

    @Test
    void missedRoundsThatAreNotPositiveAreRefusedNamingTheList() {
        InvalidSaveFileException exception = refusedAfter(save -> missedRound(save, 0).put("rounds", 0));

        assertInconsistentAt(exception, "negotiation.missedRounds");
    }

    @Test
    void missedRoundsOfAPlayerOutsideTheRosterAreRefusedNamingThePlayer() {
        InvalidSaveFileException exception = refusedAfter(save -> missedRound(save, 0)
                .put("player", NOT_IN_THE_ROSTER));

        assertInconsistentAt(exception, "negotiation.missedRounds");
        assertThat(exception.getMessage()).contains(NOT_IN_THE_ROSTER);
    }

    @Test
    void twoMissedRoundsEntriesOfTheSamePlayerAreRefusedNamingTheList() {
        InvalidSaveFileException exception = refusedAfter(save -> missedRounds(save)
                .add(missedRound(save, 0).deepCopy()));

        assertInconsistentAt(exception, "negotiation.missedRounds");
        assertThat(exception.getMessage()).contains("more than one missed rounds");
    }

    @Test
    void aNegotiationWithoutTheTalksListIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> negotiation(save).remove("talks"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("negotiation.talks");
    }

    @Test
    void aNegotiationWithoutTheMissedRoundsListIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> negotiation(save).remove("missedRounds"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("negotiation.missedRounds");
    }

    @Test
    void talksWithoutTheirPhaseAreRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN).remove("phase"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("negotiation.talks[").contains("].phase");
    }

    @Test
    void talksWithoutTheirPatienceAreRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN).remove("patience"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("negotiation.talks[").contains("].patience");
    }

    @Test
    void talksWithoutTheirTermsAreRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN).remove("terms"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("negotiation.talks[").contains("].terms");
    }

    @Test
    void aTermWithoutItsMinimumIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> term(talksOfPhase(save, OPEN), 0)
                .remove("minimumThousands"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("].terms[0]").contains("minimumThousands");
    }

    @Test
    void anAttachmentWithoutItsPlayedPercentIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> attachment(save, 0).remove("playedPercent"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("negotiation.attachments[0]").contains("playedPercent");
    }

    @Test
    void aNegotiationWithoutTheAttachmentsListIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> negotiation(save).remove("attachments"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("negotiation.attachments");
    }

    @Test
    void aNumberBeyondTheIntegerRangeIsRefusedWithoutAnUncheckedFailure() {
        InvalidSaveFileException exception = refusedAfter(save -> talksOfPhase(save, OPEN)
                .put("patience", 3_000_000_000L));

        assertThat(exception.getMessage()).contains("patience");
    }

    @Test
    void theFileWrittenAgainAfterBeingReadIsIdenticalByteForByte() {
        byte[] first = SeasonSaveRoundTripTest.save(seasonWithNegotiations());

        byte[] second = SeasonSaveRoundTripTest.save(reader.read(new ByteArrayInputStream(first)));

        assertThat(second).isEqualTo(first);
    }

    @Test
    void theWholeFileWithTheNegotiationIsHandedToTheStreamInASingleWrite() {
        Season season = seasonWithNegotiations();
        RecordingOutput output = new RecordingOutput();

        new SeasonWriter().write(season, output);

        assertThat(output.writes).isEqualTo(1);
    }

    @Test
    void aFailureWhilePreparingTheDocumentWithTheNegotiationEmitsNoByteAtAll() {
        Season season = seasonWithNegotiations();
        SeasonDocumentMapper failing = new SeasonDocumentMapper(TeamFileWriter.italian(), TeamFileReader.italian(),
                SaveFileErrors.italian()) {
            @Override
            SeasonDocument toDocument(Season ignored) {
                throw new IllegalStateException("negotiation serialization failure");
            }
        };
        RecordingOutput output = new RecordingOutput();

        assertThatThrownBy(() -> new SeasonWriter(failing).write(season, output))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("negotiation serialization failure");

        assertThat(output.writes).isZero();
    }

    @Test
    void theNegotiationIsASmallShareOfTheFileOfAWholeLeagueSeason() {
        Season season = FirstSeasonStarter.standardWithoutMarket().start(SeasonSaveRoundTripTest.generatedLeagueWithUserTeam());
        signContractsOfTheUser(season, FIRST_YEARS);
        season.recordNegotiations(negotiationsOfTheWholeRoster(season));

        byte[] current = SeasonSaveRoundTripTest.save(season);
        ObjectNode asFormerFormat = (ObjectNode) json.readTree(current);
        asFormerFormat.remove(NEGOTIATION_FIELD);
        byte[] former = json.writeValueAsBytes(asFormerFormat);

        int added = current.length - former.length;
        assertThat(added).isPositive();
        assertThat(added * SHARE_LIMIT_DENOMINATOR).isLessThan(former.length);
    }

    private SeasonNegotiations negotiationsOfTheWholeRoster(Season season) {
        Map<PlayerId, RenewalTalks> talks = new LinkedHashMap<>();
        Map<PlayerId, Attachment> attachments = new LinkedHashMap<>();
        for (PlayerId key : idsOfTheUser(season)) {
            talks.put(key, openTalks());
            attachments.put(key, new Attachment(80, 12));
        }
        TalksBook talksBook = TalksBook.of(talks);
        AttachmentBook attachmentBook = AttachmentBook.of(attachments);
        return new SeasonNegotiations(talksBook, attachmentBook);
    }

    private Season seasonWithNegotiations() {
        Season season = economySeason();
        simulator.simulateRound(season);
        simulator.simulateRound(season);
        List<PlayerId> keys = idsOfTheUser(season);
        signContracts(season, keys, FIRST_YEARS);
        signContracts(season, keys.subList(LAST_TALKS_PLAYER + 1, LAST_TALKS_PLAYER + 2), PREFERRED_YEARS);
        season.recordNegotiations(negotiationsOf(keys));
        season.recordMissedRounds(missedRoundsOf(keys));
        return season;
    }

    private SeasonNegotiations negotiationsOf(List<PlayerId> keys) {
        Map<PlayerId, RenewalTalks> talks = new LinkedHashMap<>();
        talks.put(keys.get(0), openTalks());
        talks.put(keys.get(1), brokenTalks());
        talks.put(keys.get(2), closedTalks());
        Map<PlayerId, Attachment> attachments = new LinkedHashMap<>();
        attachments.put(keys.get(0), new Attachment(85, 12));
        attachments.put(keys.get(1), new Attachment(10, -20));
        attachments.put(keys.get(2), new Attachment(0, 0));
        attachments.put(keys.get(3), new Attachment(100, 30));
        TalksBook talksBook = TalksBook.of(talks);
        AttachmentBook attachmentBook = AttachmentBook.of(attachments);
        return new SeasonNegotiations(talksBook, attachmentBook);
    }

    private MissedRoundsLedger missedRoundsOf(List<PlayerId> keys) {
        Map<PlayerId, Integer> missed = new LinkedHashMap<>();
        missed.put(keys.get(0), 1);
        missed.put(keys.get(3), ROUNDS_CLOSED);
        return MissedRoundsLedger.of(missed);
    }

    private RenewalPrices prices() {
        DemandMotive starter = new DemandMotive(DemandReason.REGULAR_STARTER, -5);
        DemandMotive outgrown = new DemandMotive(DemandReason.OUTGROWN_TEAM, 8);
        TermPrice oneYear = new TermPrice(1, 1020, 1104);
        TermPrice twoYears = new TermPrice(2, 940, 1008);
        TermPrice threeYears = new TermPrice(3, 1020, 1104);
        return new RenewalPrices(PREFERRED_YEARS, List.of(starter, outgrown), List.of(oneYear, twoYears, threeYears));
    }

    private RenewalTalks openTalks() {
        return new RenewalTalks(NegotiationPhase.OPEN, prices(), OPEN_GAP_PERMILLE, OPEN_PATIENCE, PATIENCE, 0, 0,
                PREFERRED_YEARS);
    }

    private RenewalTalks brokenTalks() {
        return new RenewalTalks(NegotiationPhase.BROKEN, prices(), BROKEN_GAP_PERMILLE, 0, PATIENCE, 1,
                REOPEN_ROUND, LAST_YEARS);
    }

    private RenewalTalks closedTalks() {
        return new RenewalTalks(NegotiationPhase.CLOSED, prices(), BROKEN_GAP_PERMILLE, 0, PATIENCE, CLOSING_BREAKS,
                0, FIRST_YEARS);
    }

    private void signContractsOfTheUser(Season season, int yearsLeft) {
        signContracts(season, idsOfTheUser(season), yearsLeft);
    }

    private void signContracts(Season season, List<PlayerId> keys, int yearsLeft) {
        LeagueEconomy economy = season.economy();
        ContractBook contracts = economy.contracts();
        for (PlayerId key : keys) {
            PlayerContract contract = new PlayerContract(SALARY_THOUSANDS, yearsLeft);
            contracts = contracts.with(key, contract);
        }
        season.recordEconomy(economy.withContracts(contracts));
    }

    private List<PlayerId> idsOfTheUser(Season season) {
        String userTeam = season.league().userTeamName();
        List<Player> roster = season.league().teamNamed(userTeam).squad().players();
        return roster.stream()
                .map(player -> season.league().idOf(userTeam, player.name()))
                .toList();
    }

    private void swapTheYearsOfTheFirstTwoTerms(ObjectNode save) {
        ObjectNode talks = talksOfPhase(save, OPEN);
        term(talks, 0).put("years", 2);
        term(talks, 1).put("years", 1);
    }

    private void lowerTheOpeningOfTheSecondTermBelowItsMinimum(ObjectNode save) {
        ObjectNode secondTerm = term(talksOfPhase(save, OPEN), 1);
        int minimum = secondTerm.get("minimumThousands").intValue();
        secondTerm.put("openingRequestThousands", minimum - 1);
    }

    private void giveTheClosedTalksThePlayerOfTheOpenOnes(ObjectNode save) {
        ObjectNode open = talksOfPhase(save, OPEN);
        ObjectNode closed = talksOfPhase(save, CLOSED);
        closed.put("team", open.get("team").asString());
        closed.put("player", open.get("player").asString());
    }

    private void moveTheTalksToAPlayerOfAnotherTeam(ObjectNode save) {
        String userTeam = save.get("userTeam").asString();
        for (JsonNode group : save.get("groups")) {
            for (JsonNode team : group.get("teams")) {
                JsonNode squad = team.get("squad");
                String name = squad.get("name").asString();
                if (!name.equals(userTeam)) {
                    String firstPlayer = squad.get("players").get(0).get("name").asString();
                    talksOfPhase(save, OPEN).put("team", name).put("player", firstPlayer);
                    return;
                }
            }
        }
        throw new AssertionError("the league has no other team");
    }

    private String playerWithoutTalks(ObjectNode save) {
        String taken = talksOfPhase(save, OPEN).get("player").asString();
        for (JsonNode attachment : negotiation(save).get("attachments")) {
            String player = attachment.get("player").asString();
            boolean withTalks = hasTalksOfPlayer(save, player);
            if (!withTalks && !player.equals(taken)) {
                return player;
            }
        }
        throw new AssertionError("every player of the attachments has talks");
    }

    private boolean hasTalksOfPlayer(ObjectNode save, String player) {
        for (JsonNode talks : negotiation(save).get("talks")) {
            if (talks.get("player").asString().equals(player)) {
                return true;
            }
        }
        return false;
    }

    private ObjectNode negotiation(ObjectNode save) {
        return (ObjectNode) save.get(NEGOTIATION_FIELD);
    }

    private ObjectNode talksOfPhase(ObjectNode save, String phase) {
        for (JsonNode talks : negotiation(save).get("talks")) {
            if (talks.get("phase").asString().equals(phase)) {
                return (ObjectNode) talks;
            }
        }
        throw new AssertionError("no talks in phase " + phase);
    }

    private ArrayNode terms(ObjectNode talks) {
        return (ArrayNode) talks.get("terms");
    }

    private ObjectNode term(ObjectNode talks, int index) {
        return (ObjectNode) terms(talks).get(index);
    }

    private ObjectNode motive(ObjectNode talks, int index) {
        return (ObjectNode) talks.get("motives").get(index);
    }

    private ArrayNode attachments(ObjectNode save) {
        return (ArrayNode) negotiation(save).get("attachments");
    }

    private ObjectNode attachment(ObjectNode save, int index) {
        return (ObjectNode) attachments(save).get(index);
    }

    private ArrayNode missedRounds(ObjectNode save) {
        return (ArrayNode) negotiation(save).get("missedRounds");
    }

    private ObjectNode missedRound(ObjectNode save, int index) {
        return (ObjectNode) missedRounds(save).get(index);
    }

    private void assertInconsistentAt(InvalidSaveFileException exception, String... fragments) {
        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        for (String fragment : fragments) {
            assertThat(exception.getMessage()).contains(fragment);
        }
    }

    private Season economySeason() {
        League league = smallGeneratedLeagueWithUserTeam();
        return FirstSeasonStarter.standardWithoutMarket().start(league);
    }

    private League smallGeneratedLeagueWithUserTeam() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 2, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 2, 55, 61);
        List<TierBand> bands = List.of(medium, weak);
        DivisionProfile upper = new DivisionProfile("A", 1, bands, 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        AgeProfile ageProfile = AgeProfile.defaults();
        LeagueProfile leagueProfile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, ageProfile);
        League league = LeagueFactory.standard().create(leagueProfile, GENERATED_SEED);
        String userTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(userTeam);
    }

    private Season roundTrip(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private Season read(ObjectNode save) {
        byte[] content = json.writeValueAsBytes(save);
        return reader.read(new ByteArrayInputStream(content));
    }

    private ObjectNode saveOf(Season season) {
        return (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(season));
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        ObjectNode save = saveOf(seasonWithNegotiations());
        edit.accept(save);
        return refusedContent(save);
    }

    private InvalidSaveFileException refusedContent(ObjectNode save) {
        byte[] content = json.writeValueAsBytes(save);
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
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
