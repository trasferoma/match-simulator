package org.tasktelemetry.matchsimulator.league.save;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.ByteArrayInputStream;
import java.io.OutputStream;
import java.util.List;
import java.util.function.Consumer;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;
import org.tasktelemetry.matchsimulator.league.transition.NextSeasonStarter;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileReader;
import org.tasktelemetry.matchsimulator.teamfile.TeamFileWriter;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

class SeasonManagementSaveTest {

    private static final long LEAGUE_SEED = 7L;
    private static final long GENERATED_SEED = 31L;
    private static final int ROUNDS_CLOSED = 3;
    private static final int VERSION_WITHOUT_MANAGEMENT = 4;
    private static final String MANAGEMENT_FIELD = "managementApproval";

    private final JsonMapper json = JsonMapper.builder().build();
    private final SeasonReader reader = new SeasonReader();
    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final ManagementProfile profile = ManagementProfile.defaults();

    @Test
    void aSeasonInTheMiddleIsReadBackWithTheRunningStreakTheLastClosingAndThePreviousChanges() {
        Season season = seasonInTheMiddle();

        Season resumed = roundTrip(season);

        ManagementApproval approval = season.managementApproval();
        assertThat(approval.winningStreak()).isEqualTo(3);
        assertThat(approval.lastClosingAppliedTenths()).isNotZero();
        assertThat(approval.lastClosingChanges()).hasSize(1);
        assertThat(approval.recentChanges()).hasSize(3);
        assertThat(resumed.managementApproval()).isEqualTo(approval);
    }

    @Test
    void theCupObjectiveReasonsAreWrittenByNameAndReadBackWithTheirArguments() {
        Season season = seasonInTheMiddle();
        ApprovalChange above = new ApprovalChange(ApprovalReason.CUP_TARGET_ABOVE, 30, List.of("1", "4"));
        ApprovalChange inLine = new ApprovalChange(ApprovalReason.CUP_TARGET_ON, 2, List.of("8", "8"));
        ApprovalChange below = new ApprovalChange(ApprovalReason.CUP_TARGET_BELOW, -30, List.of("16", "1"));
        ManagementApproval afterFirst = ManagementApproval.opening().applying(List.of(above, inLine), profile);
        ManagementApproval afterSecond = afterFirst.applying(List.of(below), profile);
        season.recordManagementApproval(afterSecond);

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        Season resumed = roundTrip(season);

        JsonNode lastClosing = saved.get(MANAGEMENT_FIELD).get("lastClosingChanges");
        assertThat(lastClosing.get(0).get("reason").asString()).isEqualTo("CUP_TARGET_BELOW");
        assertThat(resumed.managementApproval()).isEqualTo(afterSecond);
        assertThat(resumed.managementApproval().recentChanges()).containsExactly(above, inLine);
        assertThat(resumed.managementApproval().lastClosingChanges()).containsExactly(below);
    }

    @Test
    void aRunningLosingStreakIsReadBackAsTheLosingStreak() {
        Season season = seasonInTheMiddle();
        ManagementApproval losing = season.managementApproval().withStreaks(0, 2);
        season.recordManagementApproval(losing);

        Season resumed = roundTrip(season);

        assertThat(resumed.managementApproval().winningStreak()).isZero();
        assertThat(resumed.managementApproval().losingStreak()).isEqualTo(2);
    }

    @Test
    void aSeasonWithTheOpeningApprovalIsReadBackWithTheOpeningApproval() {
        Season season = new Season(leagueWithUserTeam());

        Season resumed = roundTrip(season);

        assertThat(resumed.managementApproval()).isEqualTo(ManagementApproval.opening());
    }

    @Test
    void theSeasonBornFromTheSeasonPassageIsReadBackWithItsApprovalAndPlayedToTheEnd() {
        Season finished = Season.started(smallGeneratedLeagueWithUserTeam());
        simulator.simulateSeason(finished);
        ManagementApproval carried = seasonInTheMiddle().managementApproval().carriedToNextSeason(profile);
        Season next = NextSeasonStarter.standard().startNextSeason(finished);
        next.recordManagementApproval(carried);

        Season resumed = roundTrip(next);

        assertThat(resumed.seasonNumber()).isEqualTo(next.seasonNumber());
        assertThat(resumed.managementApproval()).isEqualTo(carried);
        assertThat(resumed.managementApproval().winningStreak()).isZero();
        simulator.simulateSeason(resumed);
        assertThat(resumed.isOver()).isTrue();
    }

    @Test
    void theSeasonBornFromThePassageWithTheConfirmationIsReadBackEqual() {
        Season finished = Season.started(smallGeneratedLeagueWithUserTeam());
        simulator.simulateSeason(finished);
        List<ApprovalChange> relegation = List.of(relegationChange());
        ManagementApproval afterFirst = ManagementApproval.opening().applying(relegation, profile);
        ManagementApproval belowTheFloor = afterFirst.applying(relegation, profile);
        finished.recordManagementApproval(belowTheFloor);
        Season next = NextSeasonStarter.standard().startNextSeason(finished);

        Season resumed = roundTrip(next);

        List<ApprovalChange> confirmed = resumed.managementApproval().lastClosingChanges();
        assertThat(confirmed).extracting(ApprovalChange::reason).containsExactly(ApprovalReason.SEASON_CONFIRMATION);
        assertThat(resumed.managementApproval()).isEqualTo(next.managementApproval());
    }

    @Test
    void theSavedFileIsTheCurrentVersionAndWritesTheApprovalWithItsChangesAndTheirReasons() {
        Season season = seasonInTheMiddle();

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));

        assertThat(saved.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        JsonNode approval = saved.get(MANAGEMENT_FIELD);
        assertThat(approval.get("valueTenths").intValue()).isEqualTo(season.managementApproval().valueTenths());
        assertThat(approval.get("winningStreak").intValue()).isEqualTo(3);
        assertThat(approval.get("losingStreak").intValue()).isZero();
        assertThat(approval.get("lastClosingAppliedTenths").intValue()).isEqualTo(25);
        JsonNode lastClosing = approval.get("lastClosingChanges");
        assertThat(lastClosing.size()).isEqualTo(1);
        assertThat(lastClosing.get(0).get("reason").asString()).isEqualTo("MATCH_WON");
        assertThat(lastClosing.get(0).get("deltaTenths").intValue()).isEqualTo(25);
        assertThat(lastClosing.get(0).get("arguments").size()).isEqualTo(3);
        assertThat(approval.get("recentChanges").size()).isEqualTo(3);
        assertThat(approval.get("recentChanges").get(1).get("reason").asString()).isEqualTo("MATCH_LOST");
    }

    @Test
    void aVersionFourFileIsOpenedWithTheOpeningApprovalAndPlayedToTheEnd() {
        Season season = new Season(smallGeneratedLeagueWithUserTeam());
        ObjectNode save = versionFourSaveOf(season);

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.managementApproval()).isEqualTo(ManagementApproval.opening());
        simulator.simulateSeason(resumed);
        assertThat(resumed.isOver()).isTrue();
    }

    @Test
    void aVersionFourFileIgnoresAnApprovalFieldItCouldNotHaveWritten() {
        ObjectNode save = versionFourSaveOf(seasonInTheMiddle());
        save.set(MANAGEMENT_FIELD, approvalNodeOf(seasonInTheMiddle()));

        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        assertThat(resumed.managementApproval()).isEqualTo(ManagementApproval.opening());
    }

    @Test
    void aVersionFourFileIsRewrittenAsTheCurrentVersionWithTheOpeningApproval() {
        ObjectNode save = versionFourSaveOf(new Season(leagueWithUserTeam()));
        Season resumed = reader.read(new ByteArrayInputStream(json.writeValueAsBytes(save)));

        JsonNode rewritten = json.readTree(SeasonSaveRoundTripTest.save(resumed));

        assertThat(rewritten.get("formatVersion").intValue()).isEqualTo(SeasonDocument.FORMAT_VERSION);
        assertThat(rewritten.get(MANAGEMENT_FIELD).get("valueTenths").intValue())
                .isEqualTo(ManagementApproval.opening().valueTenths());
    }

    @Test
    void aSeasonWithoutAUserTeamWritesNoApprovalAndIsReadBackWithTheOpeningOne() {
        Season season = new Season(smallGeneratedLeague());

        JsonNode saved = json.readTree(SeasonSaveRoundTripTest.save(season));
        Season resumed = roundTrip(season);

        assertThat(saved.has(MANAGEMENT_FIELD)).isFalse();
        assertThat(resumed.league().userTeam()).isEmpty();
        assertThat(resumed.managementApproval()).isEqualTo(ManagementApproval.opening());
    }

    @Test
    void anApprovalInAFileWithoutAUserTeamIsRefusedNamingTheField() {
        Season withoutUser = new Season(smallGeneratedLeague());
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(withoutUser));
        save.set(MANAGEMENT_FIELD, approvalNodeOf(seasonInTheMiddle()));

        InvalidSaveFileException exception = refused(save);

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(MANAGEMENT_FIELD);
    }

    @Test
    void aVersionFiveFileWithAUserTeamAndWithoutTheApprovalIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> save.remove(MANAGEMENT_FIELD));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains(MANAGEMENT_FIELD);
    }

    @Test
    void anApprovalWithoutTheListOfPreviousChangesIsRefusedNamingTheField() {
        InvalidSaveFileException exception = refusedAfter(save -> approval(save).remove("recentChanges"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.MISSING_FIELD);
        assertThat(exception.getMessage()).contains("managementApproval.recentChanges");
    }

    @Test
    void aNegativeValueIsRefusedNamingTheApproval() {
        InvalidSaveFileException exception = refusedAfter(save -> approval(save).put("valueTenths", -10));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(MANAGEMENT_FIELD);
    }

    @Test
    void aNegativeStreakIsRefusedNamingTheApproval() {
        InvalidSaveFileException exception = refusedAfter(save -> approval(save).put("winningStreak", -1));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(MANAGEMENT_FIELD);
    }

    @Test
    void aWinningAndALosingStreakTogetherAreRefusedNamingTheApproval() {
        InvalidSaveFileException exception = refusedAfter(save -> approval(save).put("losingStreak", 2));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(MANAGEMENT_FIELD);
    }

    @Test
    void anUnknownReasonAmongThePreviousChangesIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(
                save -> recentChange(save, 1).put("reason", "NOT_A_REASON"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("managementApproval.recentChanges[1].reason");
    }

    @Test
    void anUnknownReasonInTheLastClosingIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(
                save -> lastClosingChange(save, 0).put("reason", "NOT_A_REASON"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("managementApproval.lastClosingChanges[0].reason");
    }

    @Test
    void theRetiredReasonAboveTheTargetIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(
                save -> recentChange(save, 1).put("reason", "STANDINGS_ABOVE_TARGET"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("managementApproval.recentChanges[1].reason");
    }

    @Test
    void theTwoStandingsReasonsThatRemainAreReadBack() {
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(seasonInTheMiddle()));
        recentChange(save, 1).put("reason", "STANDINGS_ON_TARGET");
        lastClosingChange(save, 0).put("reason", "STANDINGS_BELOW_TARGET");
        byte[] content = json.writeValueAsBytes(save);

        Season read = reader.read(new ByteArrayInputStream(content));

        ManagementApproval approval = read.managementApproval();
        assertThat(approval.recentChanges().get(1).reason()).isEqualTo(ApprovalReason.STANDINGS_ON_TARGET);
        assertThat(approval.lastClosingChanges().get(0).reason()).isEqualTo(ApprovalReason.STANDINGS_BELOW_TARGET);
    }

    @Test
    void aChangeOfZeroTenthsIsRefusedNamingThePoint() {
        InvalidSaveFileException exception = refusedAfter(save -> recentChange(save, 1).put("deltaTenths", 0));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains("managementApproval.recentChanges[1]");
    }

    @Test
    void anAppliedTotalWithoutChangesInTheLastClosingIsRefusedNamingTheApproval() {
        InvalidSaveFileException exception = refusedAfter(save -> approval(save).putArray("lastClosingChanges"));

        assertThat(exception.problem()).isEqualTo(SaveFileProblem.INCONSISTENT_CONTENT);
        assertThat(exception.getMessage()).contains(MANAGEMENT_FIELD);
    }

    @Test
    void aFailureWhilePreparingTheApprovalEmitsNoByteAtAll() {
        Season season = seasonInTheMiddle();
        SeasonDocumentMapper failing = new SeasonDocumentMapper(TeamFileWriter.italian(), TeamFileReader.italian(),
                SaveFileErrors.italian()) {
            @Override
            SeasonDocument.ManagementApprovalEntry toManagementApprovalEntry(ManagementApproval ignored) {
                throw new IllegalStateException("approval serialization failure");
            }
        };
        RecordingOutput output = new RecordingOutput();

        assertThatThrownBy(() -> new SeasonWriter(failing).write(season, output))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("approval serialization failure");

        assertThat(output.writes).isZero();
    }

    private ApprovalChange relegationChange() {
        return new ApprovalChange(ApprovalReason.RELEGATION, -100, List.of("B"));
    }

    private Season seasonInTheMiddle() {
        League league = leagueWithUserTeam();
        Season season = SeasonSaveRoundTripTest.seasonWithClosedRounds(league, ROUNDS_CLOSED);
        season.recordManagementApproval(approvalAfterThreeClosings());
        return season;
    }

    private ManagementApproval approvalAfterThreeClosings() {
        ApprovalChange won = new ApprovalChange(ApprovalReason.MATCH_WON, 25, List.of("b2", "2", "0"));
        ApprovalChange lost = new ApprovalChange(ApprovalReason.MATCH_LOST, -20, List.of("a3", "0", "1"));
        ApprovalChange belowTarget = new ApprovalChange(ApprovalReason.STANDINGS_BELOW_TARGET, -10,
                List.of("3", "2"));
        ManagementApproval afterFirst = ManagementApproval.opening().applying(List.of(won), profile);
        ManagementApproval afterSecond = afterFirst.applying(List.of(lost, belowTarget), profile);
        ManagementApproval afterThird = afterSecond.applying(List.of(won), profile);
        return afterThird.withStreaks(3, 0);
    }

    private League leagueWithUserTeam() {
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
        LeagueProfile leagueProfile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, ageProfile);
        return LeagueFactory.standard().create(leagueProfile, GENERATED_SEED);
    }

    private League smallGeneratedLeagueWithUserTeam() {
        League league = smallGeneratedLeague();
        String userTeam = league.groups().get(0).teams().get(0).name();
        return league.withUserTeam(userTeam);
    }

    private Season roundTrip(Season season) {
        byte[] saved = SeasonSaveRoundTripTest.save(season);
        return reader.read(new ByteArrayInputStream(saved));
    }

    private ObjectNode versionFourSaveOf(Season season) {
        ObjectNode save = (ObjectNode) json.readTree(SeasonSaveRoundTripTest.save(season));
        save.put("formatVersion", VERSION_WITHOUT_MANAGEMENT);
        save.remove(MANAGEMENT_FIELD);
        return save;
    }

    private JsonNode approvalNodeOf(Season season) {
        return json.readTree(SeasonSaveRoundTripTest.save(season)).get(MANAGEMENT_FIELD);
    }

    private InvalidSaveFileException refusedAfter(Consumer<ObjectNode> edit) {
        byte[] saved = SeasonSaveRoundTripTest.save(seasonInTheMiddle());
        ObjectNode save = (ObjectNode) json.readTree(saved);
        edit.accept(save);
        return refused(save);
    }

    private InvalidSaveFileException refused(ObjectNode save) {
        byte[] content = json.writeValueAsBytes(save);
        return (InvalidSaveFileException) assertThatThrownBy(() -> reader.read(new ByteArrayInputStream(content)))
                .isInstanceOf(InvalidSaveFileException.class)
                .actual();
    }

    private ObjectNode approval(ObjectNode save) {
        return (ObjectNode) save.get(MANAGEMENT_FIELD);
    }

    private ObjectNode recentChange(ObjectNode save, int index) {
        return (ObjectNode) approval(save).get("recentChanges").get(index);
    }

    private ObjectNode lastClosingChange(ObjectNode save, int index) {
        return (ObjectNode) approval(save).get("lastClosingChanges").get(index);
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
