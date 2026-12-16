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
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.CupObjectiveRule;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositionRanker;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.management.SeasonObjectiveRule;
import org.tasktelemetry.matchsimulator.league.management.StandingsImpactProfile;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;
import org.tasktelemetry.matchsimulator.league.transition.MovementProfile;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class ManagementPresenterTest {

    private static final long LEAGUE_SEED = 2026L;
    private static final String USER = "Rossi";
    private static final int ROUNDS_OF_A_GROUP_OF_FOUR = 6;
    private static final String CUP_USER = "a2";
    private static final int JUDGING_AFTER_FIVE_ROUNDS = 5;
    private static final int NO_MARGIN = 0;
    private static final int DEFAULT_MARGIN = ManagementProfile.defaults().standingsImpact().targetMarginPositions();
    private static final String STILL_WAITING = "La dirigenza giudica la classifica dalla 6ª giornata";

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
    void theObjectiveLineSaysTheTargetPositionOfTheSeasonFromTheFirstRound() {
        ManagementView view = presenter.viewOf(seasonWithClosedRounds(0));

        assertThat(view.objectiveLine()).isEqualTo("Obiettivo della stagione: arrivare entro il 4° posto");
    }

    @Test
    void theObjectiveLineTakesTheTargetFromTheMarginOfTheProfile() {
        ManagementPresenter withoutMargin = presenterWith(JUDGING_AFTER_FIVE_ROUNDS, NO_MARGIN);

        ManagementView view = withoutMargin.viewOf(seasonWithClosedRounds(0));

        assertThat(view.objectiveLine()).isEqualTo("Obiettivo della stagione: arrivare entro il 3° posto");
    }

    @Test
    void theDirectionWaitsUntilTheRoundsBeforeJudgingAreClosed() {
        ManagementView atTheStart = presenter.viewOf(seasonWithClosedRounds(0));
        ManagementView onTheLastRoundBeforeJudging = presenter.viewOf(seasonWithClosedRounds(5));

        assertThat(atTheStart.objectiveStatusLine()).isEqualTo(STILL_WAITING);
        assertThat(onTheLastRoundBeforeJudging.objectiveStatusLine()).isEqualTo(STILL_WAITING);
    }

    @Test
    void afterTheRoundsBeforeJudgingTheStatusSaysTheCurrentPositionAndThatTheTargetIsReached() {
        ManagementPresenter judgingAfterTwoRounds = presenterWith(2, DEFAULT_MARGIN);
        Season season = seasonWithClosedRounds(3);

        ManagementView view = judgingAfterTwoRounds.viewOf(season);

        assertThat(view.objectiveStatusLine()).isEqualTo("Ora sei 4°: obiettivo raggiunto");
    }

    @Test
    void afterTheRoundsBeforeJudgingTheStatusSaysTheCurrentPositionAndThatTheTargetIsMissed() {
        ManagementPresenter judgingAfterTwoRounds = presenterWith(2, NO_MARGIN);
        Season season = seasonWithClosedRounds(3);

        ManagementView view = judgingAfterTwoRounds.viewOf(season);

        assertThat(view.objectiveStatusLine()).isEqualTo("Ora sei 4°: obiettivo mancato");
    }

    @Test
    void whenTheSeasonIsOverTheStatusIsTheFinalVerdictOnTheFinalPosition() {
        Season season = seasonWithClosedRounds(ROUNDS_OF_A_GROUP_OF_FOUR);
        ManagementPresenter withoutMargin = presenterWith(JUDGING_AFTER_FIVE_ROUNDS, NO_MARGIN);

        ManagementView reached = presenter.viewOf(season);
        ManagementView missed = withoutMargin.viewOf(season);

        assertThat(season.isOver()).isTrue();
        assertThat(reached.objectiveStatusLine()).isEqualTo("Stagione chiusa al 4°: obiettivo raggiunto");
        assertThat(missed.objectiveStatusLine()).isEqualTo("Stagione chiusa al 4°: obiettivo mancato");
    }

    @Test
    void aSeasonWithoutCupHasEmptyCupLines() {
        ManagementView view = presenter.viewOf(seasonWithClosedRounds(0));

        assertThat(view.cupObjectiveLine()).isEmpty();
        assertThat(view.cupStatusLine()).isEmpty();
    }

    @Test
    void theCupObjectiveLineNamesTheRoundTheUserShouldReach() {
        Season season = CupSeasons.firstTurnWaitingInTwoSeries(CupSeasons.twoSeriesLeague(CUP_USER));

        ManagementView view = presenter.viewOf(season);

        assertThat(view.cupObjectiveLine()).isEqualTo("Obiettivo in coppa: Semifinali");
    }

    @Test
    void whileTheUserIsStillInTheCupTheStatusSaysTheCupIsRunning() {
        Season season = CupSeasons.firstTurnWaitingInTwoSeries(CupSeasons.twoSeriesLeague(CUP_USER));

        ManagementView view = presenter.viewOf(season);

        assertThat(view.cupStatusLine()).isEqualTo("Coppa in corso");
    }

    @Test
    void aCupEndedBeforeTheTargetRoundIsBelowTheObjective() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague(CUP_USER), CUP_USER, 1);

        ManagementView view = presenter.viewOf(season);

        assertThat(view.cupStatusLine()).isEqualTo("Coppa finita: Quarti di finale, obiettivo mancato");
    }

    @Test
    void aCupEndedInTheTargetRoundIsOnTheObjective() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague(CUP_USER), CUP_USER, 2);

        ManagementView view = presenter.viewOf(season);

        assertThat(view.cupStatusLine()).isEqualTo("Coppa finita: Semifinali, obiettivo raggiunto");
    }

    @Test
    void aCupEndedAfterTheTargetRoundIsAboveTheObjective() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague(CUP_USER), CUP_USER, 3);

        ManagementView view = presenter.viewOf(season);

        assertThat(view.cupStatusLine()).isEqualTo("Coppa finita: Finale, obiettivo superato");
    }

    @Test
    void aWonCupIsReportedAsVictoryAboveTheObjective() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague(CUP_USER), CUP_USER,
                CupSeasons.NEVER);

        ManagementView view = presenter.viewOf(season);

        assertThat(view.cupStatusLine()).isEqualTo("Coppa finita: vittoria, obiettivo superato");
    }

    @Test
    void theHomeObjectiveLineHasOnlyThePositionWhenThereIsNoCup() {
        String line = presenter.objectiveLineOf(seasonWithClosedRounds(0));

        assertThat(line).isEqualTo("Obiettivo: entro il 4° posto");
    }

    @Test
    void theHomeObjectiveLineContinuesWithTheCupTargetWhenTheCupIsScheduled() {
        Season season = CupSeasons.firstTurnWaitingInTwoSeries(CupSeasons.twoSeriesLeague(CUP_USER));

        String line = presenter.objectiveLineOf(season);

        assertThat(line).isEqualTo("Obiettivo: entro il 2° posto · Coppa: Semifinali");
    }

    @Test
    void theHomeObjectiveLineIsAvailableOnAFinishedSeason() {
        Season season = CupSeasons.finishedWithCup(CupSeasons.twoSeriesLeague(CUP_USER), CUP_USER, 1);

        String line = presenter.objectiveLineOf(season);

        assertThat(season.isOver()).isTrue();
        assertThat(line).isEqualTo("Obiettivo: entro il 2° posto · Coppa: Semifinali");
    }

    @Test
    void theLastClosingTitleHasTheAppliedTotalWithSignAndCommaAndOneLinePerChange() {
        ApprovalChange won = change(ApprovalReason.MATCH_WON, 27, "Parma", "2", "1");
        ApprovalChange streak = change(ApprovalReason.WIN_STREAK, 30, "4");
        ApprovalChange standing = change(ApprovalReason.STANDINGS_BELOW_TARGET, -10, "4", "3");
        ManagementApproval approval = new ManagementApproval(560, 4, 0, 47, List.of(won, streak, standing),
                List.of());

        ManagementView view = presenter.viewOf(seasonWith(approval));

        assertThat(view.lastClosingTitle()).isEqualTo("Ultime variazioni: +4,7 in totale");
        assertThat(view.lastClosingLines()).containsExactly(
                "Vittoria contro Parma (2-1): +2,7",
                "Serie di 4 vittorie: +3,0",
                "Obiettivo mancato: 4° posto, traguardo entro il 3°: -1,0");
    }

    @Test
    void aNegativeAppliedTotalIsWrittenWithTheMinusSignAndTheComma() {
        ApprovalChange lost = change(ApprovalReason.MATCH_LOST, -4, "Parma", "0", "1");
        ManagementApproval approval = new ManagementApproval(496, 0, 1, -4, List.of(lost), List.of());

        ManagementView view = presenter.viewOf(seasonWith(approval));

        assertThat(view.lastClosingTitle()).isEqualTo("Ultime variazioni: -0,4 in totale");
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
                change(ApprovalReason.WIN_STREAK, 10, "4"),
                change(ApprovalReason.LOSS_STREAK, 10, "5"),
                change(ApprovalReason.CUP_FINAL_REACHED, 10),
                change(ApprovalReason.CUP_WON, 10),
                change(ApprovalReason.CUP_TARGET_ABOVE, 10, "2", "8"),
                change(ApprovalReason.CUP_TARGET_ON, 10, "4", "4"),
                change(ApprovalReason.CUP_TARGET_BELOW, 10, "16", "1"),
                change(ApprovalReason.PROMOTION, 10, "Serie A"),
                change(ApprovalReason.RELEGATION, 10, "Serie B"),
                change(ApprovalReason.SEASON_CONFIRMATION, 10, "35"),
                change(ApprovalReason.SCORERS_WINNER, 10, "Rossi", "1", "18"),
                change(ApprovalReason.SCORERS_PODIUM, 10, "Bianchi", "3", "12"),
                change(ApprovalReason.GOALKEEPERS_WINNER, 10, "Verdi", "1", "72"),
                change(ApprovalReason.GOALKEEPERS_PODIUM, 10, "Neri", "2", "105"),
                change(ApprovalReason.WIDE_WIN, 20, "3"),
                change(ApprovalReason.HEAVY_LOSS, -20, "4"),
                change(ApprovalReason.WIN_AGAINST_HIGHER_RANKED_OPPONENT, 20, "Parma", "5"),
                change(ApprovalReason.LOSS_AGAINST_LOWER_RANKED_OPPONENT, -20, "Sassuolo", "6"),
                change(ApprovalReason.SEASON_OBJECTIVES_FLOOR, 30),
                change(ApprovalReason.FINANCES_LOW, -30, "150", "400"),
                change(ApprovalReason.FINANCES_NEGATIVE, -80, "-120"));
        ManagementApproval approval = new ManagementApproval(640, 0, 0, 240, changes, List.of());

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
                "Obiettivo mancato: 5° posto, traguardo entro il 2°: +1,0",
                "Obiettivo raggiunto: 2° posto, traguardo entro il 2°: +1,0",
                "Serie di 4 vittorie: +1,0",
                "Serie di 5 sconfitte: +1,0",
                "Finale di coppa raggiunta: +1,0",
                "Coppa vinta: +1,0",
                "Coppa sopra le attese: Finale, traguardo Quarti di finale: +1,0",
                "Coppa in linea con le attese: Semifinali, traguardo Semifinali: +1,0",
                "Coppa sotto le attese: Ottavi di finale, traguardo vittoria: +1,0",
                "Promozione in Serie A: +1,0",
                "Retrocessione in Serie B: +1,0",
                "Confermata dalla dirigenza: gradimento di partenza almeno 35: +1,0",
                "Capocannoniere: Rossi (18 gol): +1,0",
                "Podio dei cannonieri: Bianchi, 3° posto (12 gol): +1,0",
                "Miglior portiere: Verdi (0,72 gol subiti ogni 90 minuti): +1,0",
                "Podio dei portieri: Neri, 2° posto (1,05 gol subiti ogni 90 minuti): +1,0",
                "Vittoria con 3 gol di scarto: +2,0",
                "Sconfitta con 4 gol di scarto: -2,0",
                "Vittoria contro Parma, 5 posizioni più in alto prima della partita: +2,0",
                "Sconfitta contro Sassuolo, 6 posizioni più in basso prima della partita: -2,0",
                "Obiettivi stagionali: gradimento finale rialzato: +3,0",
                "Conti bassi: saldo di 150 mila, soglia di 400 mila: -3,0",
                "Conti in rosso: saldo di -120 mila: -8,0");
        assertThat(view.lastClosingTitle()).isEqualTo("Ultime variazioni: +24,0 in totale");
    }

    @Test
    void theGoalkeeperValueKeepsTheLeadingZerosOfTheHundredthsAndTheScorersValueIsLeftAsIs() {
        ApprovalChange tiny = change(ApprovalReason.GOALKEEPERS_WINNER, 20, "Verdi", "1", "5");
        ApprovalChange perfect = change(ApprovalReason.GOALKEEPERS_PODIUM, 10, "Neri", "2", "0");
        ApprovalChange scorer = change(ApprovalReason.SCORERS_PODIUM, 5, "Rossi", "3", "7");
        ManagementApproval approval = new ManagementApproval(640, 0, 0, 35, List.of(tiny, perfect, scorer),
                List.of());

        ManagementView view = presenter.viewOf(seasonWith(approval));

        assertThat(view.lastClosingLines()).containsExactly(
                "Miglior portiere: Verdi (0,05 gol subiti ogni 90 minuti): +2,0",
                "Podio dei portieri: Neri, 2° posto (0,00 gol subiti ogni 90 minuti): +1,0",
                "Podio dei cannonieri: Rossi, 3° posto (7 gol): +0,5");
    }

    @Test
    void theCupTargetReasonsNameTheRoundsAndSayVictoryForASingleSurvivor() {
        ApprovalChange wonTheCup = change(ApprovalReason.CUP_TARGET_ABOVE, 30, "1", "2");
        ApprovalChange preliminary = change(ApprovalReason.CUP_TARGET_BELOW, -30, "60", "8");
        ApprovalChange numbered = change(ApprovalReason.CUP_TARGET_ON, 2, "64", "64");
        ManagementApproval approval = new ManagementApproval(640, 0, 0, 2, List.of(wonTheCup, preliminary, numbered),
                List.of());

        ManagementView view = presenter.viewOf(seasonWith(approval));

        assertThat(view.lastClosingLines()).containsExactly(
                "Coppa sopra le attese: vittoria, traguardo Finale: +3,0",
                "Coppa sotto le attese: Turno preliminare, traguardo Quarti di finale: -3,0",
                "Coppa in linea con le attese: Turno 64, traguardo Turno 64: +0,2");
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
    void theHomeObjectiveLineOfALeagueWithoutTheUserTeamIsRejected() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, USER, "Verdi", "Blu", "Gialli");
        Season withoutUser = new Season(new League(LEAGUE_SEED, List.of(group), null));

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.objectiveLineOf(withoutUser))
                .withMessageContaining("no user team");
    }

    @Test
    void aNullSeasonIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> presenter.viewOf(null));
        assertThatNullPointerException().isThrownBy(() -> presenter.objectiveLineOf(null));
    }

    private static ApprovalChange change(ApprovalReason reason, int deltaTenths, String... arguments) {
        return new ApprovalChange(reason, deltaTenths, Arrays.asList(arguments));
    }

    private static ManagementApproval approvalOf(int valueTenths) {
        List<ApprovalChange> noChanges = List.of();
        return new ManagementApproval(valueTenths, 0, 0, 0, noChanges, noChanges);
    }

    private ManagementPresenter presenterWith(int roundsBeforeJudging, int targetMarginPositions) {
        ManagementProfile defaults = ManagementProfile.defaults();
        StandingsImpactProfile standings = defaults.standingsImpact();
        StandingsImpactProfile customStandings = new StandingsImpactProfile(roundsBeforeJudging,
                standings.roundsToFullInfluence(), targetMarginPositions, standings.missedPaceTenths(),
                standings.reachedPaceTenths());
        ManagementProfile profile = new ManagementProfile(defaults.scale(), defaults.matchImpact(), customStandings,
                defaults.streak(), defaults.milestones());
        ExpectedPositionRanker ranker = ExpectedPositionRanker.standard();
        SeasonObjectiveRule seasonObjectiveRule = new SeasonObjectiveRule(ranker, customStandings, MovementProfile.defaults());
        CupObjectiveRule cupObjectiveRule = CupObjectiveRule.standard();
        StandingsCalculator calculator = new StandingsCalculator();
        return new ManagementPresenter(messages, profile, seasonObjectiveRule, cupObjectiveRule, calculator);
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
