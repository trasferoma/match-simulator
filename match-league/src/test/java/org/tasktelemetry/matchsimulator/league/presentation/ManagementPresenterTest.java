package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositionRanker;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.StandingsImpactProfile;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class ManagementPresenterTest {

    private static final long LEAGUE_SEED = 2026L;
    private static final String USER = "Rossi";
    private static final int ROUNDS_OF_A_GROUP_OF_FOUR = 6;
    private static final String EXPECTED_AND_CURRENT = "Posizione attesa 3, attuale 4";
    private static final String STILL_WAITING = "La dirigenza aspetta ancora di giudicare la classifica";

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final ManagementPresenter presenter = ManagementPresenter.standard(messages);

    @Test
    void theValueIsRoundedToTheWholePointWithHalfAPointGoingUp() {
        ManagementView below = presenter.viewOf(seasonWith(approvalOf(624)));
        ManagementView half = presenter.viewOf(seasonWith(approvalOf(625)));

        assertThat(below.valuePoints()).isEqualTo(62);
        assertThat(below.valueLine()).isEqualTo("Gradimento: 62 su 100");
        assertThat(half.valuePoints()).isEqualTo(63);
        assertThat(half.valueLine()).isEqualTo("Gradimento: 63 su 100");
        assertThat(half.maxPoints()).isEqualTo(100);
    }

    @Test
    void theValueAtTheEndsOfTheScaleIsZeroAndTheMaximum() {
        ManagementView lowest = presenter.viewOf(seasonWith(approvalOf(0)));
        ManagementView highest = presenter.viewOf(seasonWith(approvalOf(1000)));

        assertThat(lowest.valuePoints()).isZero();
        assertThat(lowest.valueLine()).isEqualTo("Gradimento: 0 su 100");
        assertThat(highest.valuePoints()).isEqualTo(100);
        assertThat(highest.valueLine()).isEqualTo("Gradimento: 100 su 100");
    }

    @Test
    void theBandChangesExactlyAtTheLowerBoundsOfTheProfile() {
        Map<Integer, String> bandByValueTenths = new LinkedHashMap<>();
        bandByValueTenths.put(0, "Ostile");
        bandByValueTenths.put(199, "Ostile");
        bandByValueTenths.put(200, "Scontenta");
        bandByValueTenths.put(399, "Scontenta");
        bandByValueTenths.put(400, "Tiepida");
        bandByValueTenths.put(599, "Tiepida");
        bandByValueTenths.put(600, "Soddisfatta");
        bandByValueTenths.put(799, "Soddisfatta");
        bandByValueTenths.put(800, "Entusiasta");
        bandByValueTenths.put(1000, "Entusiasta");

        for (Map.Entry<Integer, String> entry : bandByValueTenths.entrySet()) {
            ManagementView view = presenter.viewOf(seasonWith(approvalOf(entry.getKey())));
            assertThat(view.bandLine()).as("value " + entry.getKey()).isEqualTo(entry.getValue());
        }
    }

    @Test
    void theDirectionWaitsUntilTheRoundsBeforeJudgingAreClosed() {
        ManagementView atTheStart = presenter.viewOf(seasonWithClosedRounds(0));
        ManagementView onTheLastRoundBeforeJudging = presenter.viewOf(seasonWithClosedRounds(5));

        assertThat(atTheStart.expectationLine()).isEqualTo(STILL_WAITING);
        assertThat(onTheLastRoundBeforeJudging.expectationLine()).isEqualTo(STILL_WAITING);
    }

    @Test
    void afterTheRoundsBeforeJudgingTheLineSaysTheExpectedAndTheCurrentPosition() {
        ManagementPresenter judgingAfterTwoRounds = presenterJudgingAfter(2);
        Season season = seasonWithClosedRounds(3);

        ManagementView view = judgingAfterTwoRounds.viewOf(season);

        assertThat(view.expectationLine()).isEqualTo(EXPECTED_AND_CURRENT);
    }

    @Test
    void whenTheSeasonIsOverTheLineSaysTheExpectedAndTheFinalPosition() {
        Season season = seasonWithClosedRounds(ROUNDS_OF_A_GROUP_OF_FOUR);

        ManagementView view = presenter.viewOf(season);

        assertThat(season.isOver()).isTrue();
        assertThat(view.expectationLine()).isEqualTo(EXPECTED_AND_CURRENT);
    }

    @Test
    void theLastClosingTitleHasTheAppliedTotalWithSignAndCommaAndOneLinePerChange() {
        ApprovalChange won = change(ApprovalReason.MATCH_WON, 27, "Parma", "2", "1");
        ApprovalChange streak = change(ApprovalReason.WIN_STREAK, 30, "4");
        ApprovalChange standing = change(ApprovalReason.STANDINGS_BELOW_TARGET, -10, "4", "3");
        ManagementApproval approval = new ManagementApproval(560, 4, 0, 47, List.of(won, streak, standing),
                List.of());

        ManagementView view = presenter.viewOf(seasonWith(approval));

        assertThat(view.lastClosingTitle()).isEqualTo("Ultima giornata: +4,7 in totale");
        assertThat(view.lastClosingLines()).containsExactly(
                "Vittoria contro Parma (2-1): +2,7",
                "Serie di 4 vittorie: +3,0",
                "Classifica sotto le attese: 4° posto, attesa 3°: -1,0");
    }

    @Test
    void aNegativeAppliedTotalIsWrittenWithTheMinusSignAndTheComma() {
        ApprovalChange lost = change(ApprovalReason.MATCH_LOST, -4, "Parma", "0", "1");
        ManagementApproval approval = new ManagementApproval(496, 0, 1, -4, List.of(lost), List.of());

        ManagementView view = presenter.viewOf(seasonWith(approval));

        assertThat(view.lastClosingTitle()).isEqualTo("Ultima giornata: -0,4 in totale");
        assertThat(view.lastClosingLines()).containsExactly("Sconfitta contro Parma (0-1): -0,4");
    }

    @Test
    void aSeasonJustStartedHasNoReasonYetAndNoLines() {
        ManagementView view = presenter.viewOf(seasonWith(ManagementApproval.opening()));

        assertThat(view.lastClosingTitle()).isEqualTo("Nessun motivo ancora");
        assertThat(view.lastClosingLines()).isEmpty();
        assertThat(view.recentLines()).isEmpty();
    }

    @Test
    void anEmptyLastClosingWithPreviousChangesSaysThereWasNoChangeInTheLastClosing() {
        ApprovalChange earlier = change(ApprovalReason.MATCH_DRAWN, 5, "Parma", "1", "1");
        ManagementApproval approval = new ManagementApproval(505, 0, 0, 0, List.of(), List.of(earlier));

        ManagementView view = presenter.viewOf(seasonWith(approval));

        assertThat(view.lastClosingTitle()).isEqualTo("Nessuna variazione nell'ultima chiusura");
        assertThat(view.lastClosingLines()).isEmpty();
        assertThat(view.recentLines()).containsExactly("Pareggio con Parma (1-1): +0,5");
    }

    @Test
    void thePreviousClosingsComeFromTheMostRecentAndDoNotRepeatTheLastOne() {
        ApprovalChange oldest = change(ApprovalReason.MATCH_WON, 10, "Uno", "1", "0");
        ApprovalChange middle = change(ApprovalReason.MATCH_WON, 20, "Due", "2", "0");
        ApprovalChange newest = change(ApprovalReason.MATCH_LOST, -30, "Tre", "0", "3");
        ApprovalChange last = change(ApprovalReason.MATCH_DRAWN, 5, "Quattro", "0", "0");
        ManagementApproval approval = new ManagementApproval(505, 0, 0, 5, List.of(last),
                List.of(oldest, middle, newest));

        ManagementView view = presenter.viewOf(seasonWith(approval));

        assertThat(view.recentTitle()).isEqualTo("Variazioni precedenti");
        assertThat(view.recentLines()).containsExactly(
                "Sconfitta contro Tre (0-3): -3,0",
                "Vittoria contro Due (2-0): +2,0",
                "Vittoria contro Uno (1-0): +1,0");
        assertThat(view.lastClosingLines()).containsExactly("Pareggio con Quattro (0-0): +0,5");
    }

    @Test
    void thePreviousClosingsAreAtMostTheNumberKeptByTheProfile() {
        List<ApprovalChange> eight = IntStream.rangeClosed(1, 8)
                .mapToObj(number -> change(ApprovalReason.MATCH_WON, 10, "Sq" + number, "1", "0"))
                .toList();
        ManagementApproval approval = new ManagementApproval(500, 0, 0, 0, List.of(), eight);

        ManagementView view = presenter.viewOf(seasonWith(approval));

        assertThat(view.recentLines()).hasSize(6);
        assertThat(view.recentLines().getFirst()).isEqualTo("Vittoria contro Sq8 (1-0): +1,0");
        assertThat(view.recentLines().getLast()).isEqualTo("Vittoria contro Sq3 (1-0): +1,0");
    }

    @Test
    void everyReasonIsComposedWithItsArguments() {
        List<ApprovalChange> changes = List.of(
                change(ApprovalReason.MATCH_WON, 10, "Parma", "2", "1"),
                change(ApprovalReason.MATCH_DRAWN, 10, "Parma", "1", "1"),
                change(ApprovalReason.MATCH_LOST, 10, "Parma", "0", "1"),
                change(ApprovalReason.CUP_TIE_WON, 10, "Parma"),
                change(ApprovalReason.CUP_TIE_LOST, 10, "Parma"),
                change(ApprovalReason.STANDINGS_BELOW_TARGET, 10, "5", "2"),
                change(ApprovalReason.STANDINGS_ON_TARGET, 10, "2", "2"),
                change(ApprovalReason.STANDINGS_ABOVE_TARGET, 10, "1", "3"),
                change(ApprovalReason.WIN_STREAK, 10, "4"),
                change(ApprovalReason.LOSS_STREAK, 10, "5"),
                change(ApprovalReason.CUP_FINAL_REACHED, 10),
                change(ApprovalReason.CUP_WON, 10),
                change(ApprovalReason.PROMOTION, 10, "Serie A"),
                change(ApprovalReason.RELEGATION, 10, "Serie B"));
        ManagementApproval approval = new ManagementApproval(640, 0, 0, 140, changes, List.of());

        ManagementView view = presenter.viewOf(seasonWith(approval));

        List<ApprovalReason> reasons = changes.stream()
                .map(ApprovalChange::reason)
                .toList();
        assertThat(reasons).containsExactlyInAnyOrder(ApprovalReason.values());
        assertThat(view.lastClosingLines()).containsExactly(
                "Vittoria contro Parma (2-1): +1,0",
                "Pareggio con Parma (1-1): +1,0",
                "Sconfitta contro Parma (0-1): +1,0",
                "Coppa: turno superato contro Parma: +1,0",
                "Coppa: eliminazione contro Parma: +1,0",
                "Classifica sotto le attese: 5° posto, attesa 2°: +1,0",
                "Classifica in linea con le attese: 2° posto, attesa 2°: +1,0",
                "Classifica sopra le attese: 1° posto, attesa 3°: +1,0",
                "Serie di 4 vittorie: +1,0",
                "Serie di 5 sconfitte: +1,0",
                "Finale di coppa raggiunta: +1,0",
                "Coppa vinta: +1,0",
                "Promozione in Serie A: +1,0",
                "Retrocessione in Serie B: +1,0");
        assertThat(view.lastClosingTitle()).isEqualTo("Ultima giornata: +14,0 in totale");
    }

    @Test
    void theViewDoesNotChangeTheApprovalOfTheSeason() {
        ManagementApproval approval = approvalOf(640);
        Season season = seasonWith(approval);

        presenter.viewOf(season);

        assertThat(season.managementApproval()).isSameAs(approval);
    }

    @Test
    void aLeagueWithoutTheUserTeamIsRejected() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, USER, "Verdi", "Blu", "Gialli");
        Season withoutUser = new Season(new League(LEAGUE_SEED, List.of(group), null));

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.viewOf(withoutUser))
                .withMessageContaining("no user team");
    }

    @Test
    void aNullSeasonIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> presenter.viewOf(null));
    }

    private static ApprovalChange change(ApprovalReason reason, int deltaTenths, String... arguments) {
        return new ApprovalChange(reason, deltaTenths, Arrays.asList(arguments));
    }

    private static ManagementApproval approvalOf(int valueTenths) {
        List<ApprovalChange> noChanges = List.of();
        return new ManagementApproval(valueTenths, 0, 0, 0, noChanges, noChanges);
    }

    private ManagementPresenter presenterJudgingAfter(int roundsBeforeJudging) {
        ManagementProfile defaults = ManagementProfile.defaults();
        StandingsImpactProfile standings = defaults.standingsImpact();
        StandingsImpactProfile judgingEarlier = new StandingsImpactProfile(roundsBeforeJudging,
                standings.roundsToFullInfluence(), standings.neutralBandPositions(), standings.belowPaceTenths(),
                standings.onTargetPaceTenths(), standings.abovePaceTenths());
        ManagementProfile profile = new ManagementProfile(defaults.scale(), defaults.matchImpact(), judgingEarlier,
                defaults.streak(), defaults.milestones());
        ExpectedPositionRanker ranker = ExpectedPositionRanker.standard();
        StandingsCalculator calculator = new StandingsCalculator();
        return new ManagementPresenter(messages, profile, ranker, calculator);
    }

    private static League leagueWithTheUserTeam() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, USER, "Verdi", "Blu", "Gialli");
        return new League(LEAGUE_SEED, List.of(group), USER);
    }

    private static Season seasonWith(ManagementApproval approval) {
        Season season = new Season(leagueWithTheUserTeam());
        season.recordManagementApproval(approval);
        return season;
    }

    private static Season seasonWithClosedRounds(int roundCount) {
        Season season = new Season(leagueWithTheUserTeam());
        IntStream.range(0, roundCount)
                .forEach(round -> closeNextRoundWhereTheUserLoses(season));
        return season;
    }

    private static void closeNextRoundWhereTheUserLoses(Season season) {
        int round = season.nextRound();
        List<MatchResult> results = season.league().groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> resultWhereTheUserLoses(round, fixture))
                .toList();
        season.closeRound(results);
    }

    private static MatchResult resultWhereTheUserLoses(int round, Fixture fixture) {
        if (fixture.home().equals(USER)) {
            return new MatchResult(round, fixture.home(), fixture.away(), 0, 1);
        }
        if (fixture.away().equals(USER)) {
            return new MatchResult(round, fixture.home(), fixture.away(), 1, 0);
        }
        return new MatchResult(round, fixture.home(), fixture.away(), 0, 0);
    }
}
