package org.tasktelemetry.matchsimulator.summary.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.analysis.BaseFigures;
import org.tasktelemetry.matchsimulator.summary.analysis.CauseKind;
import org.tasktelemetry.matchsimulator.summary.analysis.CauseSeverity;
import org.tasktelemetry.matchsimulator.summary.analysis.CoachAdvice;
import org.tasktelemetry.matchsimulator.summary.analysis.FieldSetup;
import org.tasktelemetry.matchsimulator.summary.analysis.Figure;
import org.tasktelemetry.matchsimulator.summary.analysis.FigureName;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchAnalysis;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchCause;
import org.tasktelemetry.matchsimulator.summary.analysis.MatchVerdict;
import org.tasktelemetry.matchsimulator.summary.analysis.SideAnalysis;
import org.tasktelemetry.matchsimulator.summary.analysis.SideLineup;

class MatchAnalysisPresenterTest {

    private static final String HOME = "Casa FC";
    private static final String AWAY = "Ospite United";
    private static final BaseFigures BASE_FIGURES = new BaseFigures(12, 7, 1.35, 0.80, 0.55);

    private static final Deployment FOUR_FOUR_TWO = new Deployment(4, 4, 2);
    private static final SideLineup UNCHANGED_HOME_LINEUP = new SideLineup(
            new FieldSetup(FOUR_FOUR_TWO, PlayStyle.BALANCED), new FieldSetup(FOUR_FOUR_TWO, PlayStyle.BALANCED));
    private static final SideLineup UNCHANGED_AWAY_LINEUP = UNCHANGED_HOME_LINEUP;

    private final MatchAnalysisPresenter presenter = MatchAnalysisPresenter.italian();

    @Test
    void theLineupLinesTellTheStartingSetupAndTheEndingOneOnlyWhenItChanged() {
        SideLineup unchanged = lineup(new Deployment(4, 3, 3), PlayStyle.POSSESSION, new Deployment(4, 3, 3),
                PlayStyle.POSSESSION);
        SideLineup changed = lineup(new Deployment(5, 3, 2), PlayStyle.BALANCED, new Deployment(4, 3, 2),
                PlayStyle.DEFENSIVE);
        MatchAnalysis analysis = analysisWithLineups(unchanged, changed);

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        assertThat(view.lineupLines()).containsExactly(
                "Casa FC: 4-3-3, gioco di possesso",
                "Ospite United: 5-3-2, gioco equilibrato; a fine partita 4-3-2, gioco difensivo");
    }

    @Test
    void aLostMatchIsToldCauseByCauseWithItsNumbersAndAdvice() {
        MatchCause counterAttacks = counterAttacksOfTheOpponent(Optional.of(CoachAdvice.COVER_AGAINST_COUNTER_ATTACKS));
        MatchCause midfield = midfieldNumbersOfTheOpponent();
        MatchAnalysis analysis = analysis(new Score(0, 2), false, MatchVerdict.LOSS,
                List.of(counterAttacks, midfield));

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        assertThat(view.title()).isEqualTo("Analisi della partita");
        assertThat(view.resultLine()).isEqualTo("Casa FC 0-2 Ospite United");
        assertThat(view.verdictLine()).isEqualTo("Hai perso.");
        assertThat(view.shootoutNote()).isEmpty();
        assertThat(view.emptyText()).isEmpty();
        assertThat(view.baseLines()).isEmpty();
        assertThat(view.causes()).hasSize(2);
        MatchAnalysisView.Cause first = view.causes().get(0);
        assertThat(first.title()).isEqualTo("Contropiede devastante dell'avversario");
        assertThat(first.figureLines()).containsExactly(
                "In contropiede l'avversario ha creato 1,20 xG contro 0,10 e ha segnato 2 gol contro 0."
                        + " Una minaccia letale.");
        assertThat(first.adviceText()).isEqualTo("Consiglio: gioca più coperto.");
        MatchAnalysisView.Cause second = view.causes().get(1);
        assertThat(second.title()).isEqualTo("Netta inferiorità numerica a centrocampo");
        assertThat(second.figureLines()).containsExactly(
                "L'avversario aveva in media 4,0 centrocampisti contro 3,0 tuoi centrocampisti, vinceva il 59% dei"
                        + " duelli a centrocampo contro il 41% e teneva il 56% del possesso contro il 44%."
                        + " Uno svantaggio netto.");
        assertThat(second.adviceText())
                .isEqualTo("Consiglio: rinforza il reparto con un uomo in più a centrocampo.");
    }

    @Test
    void aSectorCauseSaysWhichSectorFacesWhichAndAdvisesReinforcingTheSectorOfTheViewpoint() {
        MatchCause ownDefence = defenceOrAttackNumbers(MatchSide.HOME, Role.DEFENDER, 5.0, 2.0, Optional.empty());
        MatchCause opponentAttack = defenceOrAttackNumbers(MatchSide.AWAY, Role.FORWARD, 3.0, 4.0,
                Optional.of(CoachAdvice.REINFORCE_SECTOR_NUMBERS));
        MatchAnalysis analysis = analysis(new Score(1, 1), false, MatchVerdict.DRAW,
                List.of(ownDefence, opponentAttack));

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        MatchAnalysisView.Cause own = view.causes().get(0);
        assertThat(own.title()).isEqualTo("Difesa molto più coperta del solito");
        assertThat(own.figureLines()).containsExactly(
                "Avevi in media 5,0 difensori contro 2,0 attaccanti avversari. Di solito la difesa ha due uomini in"
                        + " più dei loro attaccanti, qui ben tre in più. Vincevi il 59% dei duelli in difesa"
                        + " contro il 41% e tenevi il 56% del possesso contro il 44%. Un vantaggio netto.");
        MatchAnalysisView.Cause opponent = view.causes().get(1);
        assertThat(opponent.title()).isEqualTo("Difesa molto meno coperta del solito");
        assertThat(opponent.figureLines()).containsExactly(
                "Avevi in media 4,0 difensori contro 3,0 attaccanti avversari. Di solito la difesa ha due uomini in"
                        + " più dei loro attaccanti, qui uno in più. L'avversario vinceva il 59% dei duelli in"
                        + " attacco contro il 41% e teneva il 56% del possesso contro il 44%. Uno svantaggio netto.");
        assertThat(opponent.adviceText())
                .isEqualTo("Consiglio: rinforza il reparto con un uomo in più in difesa.");
    }

    @ParameterizedTest(name = "{0}")
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "your 4-4-2 against a 4-3-3: the defence is less covered|AWAY|FORWARD|3.0|4.0|Difesa molto meno coperta"
                    + " del solito|Avevi in media 4,0 difensori contro 3,0 attaccanti avversari. Di solito la difesa"
                    + " ha due uomini in più dei loro attaccanti, qui uno in più. L'avversario vinceva il 59% dei"
                    + " duelli in attacco contro il 41% e teneva il 56% del possesso contro il 44%."
                    + " Uno svantaggio netto.",
            "your 4-3-3 against a 4-4-2: the attack is stronger|HOME|FORWARD|3.0|4.0|Attacco molto più forte del"
                    + " solito|Avevi in media 3,0 attaccanti contro 4,0 difensori avversari. Di solito i difensori"
                    + " avversari sono due uomini in più dei tuoi attaccanti, qui uno in più. Vincevi il 59% dei"
                    + " duelli in attacco contro il 41% e tenevi il 56% del possesso contro il 44%."
                    + " Un vantaggio netto.",
            "your 3-5-2 against a 5-3-2: the defence is less covered|AWAY|FORWARD|2.0|3.0|Difesa molto meno coperta"
                    + " del solito|Avevi in media 3,0 difensori contro 2,0 attaccanti avversari. Di solito la difesa"
                    + " ha due uomini in più dei loro attaccanti, qui uno in più. L'avversario vinceva il 59% dei"
                    + " duelli in attacco contro il 41% e teneva il 56% del possesso contro il 44%."
                    + " Uno svantaggio netto.",
            "your 5-3-2 against a 3-5-2: the attack is stronger|HOME|FORWARD|2.0|3.0|Attacco molto più forte del"
                    + " solito|Avevi in media 2,0 attaccanti contro 3,0 difensori avversari. Di solito i difensori"
                    + " avversari sono due uomini in più dei tuoi attaccanti, qui uno in più. Vincevi il 59% dei"
                    + " duelli in attacco contro il 41% e tenevi il 56% del possesso contro il 44%."
                    + " Un vantaggio netto.",
            "your 5-3-2 against a 3-5-2: the defence is more covered|HOME|DEFENDER|5.0|2.0|Difesa molto più coperta"
                    + " del solito|Avevi in media 5,0 difensori contro 2,0 attaccanti avversari. Di solito la difesa"
                    + " ha due uomini in più dei loro attaccanti, qui ben tre in più. Vincevi il 59% dei duelli in"
                    + " difesa contro il 41% e tenevi il 56% del possesso contro il 44%. Un vantaggio netto.",
            "their 5-3-2 against your 3-5-2: the attack is more contrasted|AWAY|DEFENDER|5.0|2.0|Attacco molto più"
                    + " contrastato del solito|Avevi in media 2,0 attaccanti contro 5,0 difensori avversari. Di"
                    + " solito i difensori avversari sono due uomini in più dei tuoi attaccanti, qui ben tre in più."
                    + " L'avversario vinceva il 59% dei duelli in difesa contro il 41% e teneva il 56% del possesso"
                    + " contro il 44%. Uno svantaggio netto.",
            "a margin that is not a whole number is told in numbers|AWAY|FORWARD|2.6|4.0|Difesa molto meno coperta"
                    + " del solito|Avevi in media 4,0 difensori contro 2,6 attaccanti avversari. Di solito la difesa"
                    + " ha 2 uomini in più dei loro attaccanti, qui 1,4 in più. L'avversario vinceva il 59% dei"
                    + " duelli in attacco contro il 41% e teneva il 56% del possesso contro il 44%."
                    + " Uno svantaggio netto.",
            "your 4-4-2 against a 4-4-2 with the same men: the defence has no extra man|AWAY|FORWARD|4.0|4.0|Difesa molto meno coperta del solito|Avevi in media 4,0 difensori contro 4,0 attaccanti avversari. Di solito la difesa ha due uomini in più dei loro attaccanti, qui nessuno in più. L'avversario vinceva il 59% dei duelli in attacco contro il 41% e teneva il 56% del possesso contro il 44%. Uno svantaggio netto.",
            "a defence with one man less than their attackers|AWAY|FORWARD|5.0|4.0|Difesa molto meno coperta del solito|Avevi in media 4,0 difensori contro 5,0 attaccanti avversari. Di solito la difesa ha due uomini in più dei loro attaccanti, qui uno in meno. L'avversario vinceva il 59% dei duelli in attacco contro il 41% e teneva il 56% del possesso contro il 44%. Uno svantaggio netto.",
            "a defence with a decimal number of men less than their attackers|AWAY|FORWARD|6.4|4.0|Difesa molto meno coperta del solito|Avevi in media 4,0 difensori contro 6,4 attaccanti avversari. Di solito la difesa ha 2 uomini in più dei loro attaccanti, qui 2,4 in meno. L'avversario vinceva il 59% dei duelli in attacco contro il 41% e teneva il 56% del possesso contro il 44%. Uno svantaggio netto.",
            "an attack with one attacker more than the defenders|HOME|FORWARD|5.0|4.0|Attacco molto più forte del solito|Avevi in media 5,0 attaccanti contro 4,0 difensori avversari. Di solito i difensori avversari sono due uomini in più dei tuoi attaccanti, qui uno in meno. Vincevi il 59% dei duelli in attacco contro il 41% e tenevi il 56% del possesso contro il 44%. Un vantaggio netto." })
    void defenceAndAttackNumbersAreToldAsAMarginOfDefendersOverAttackersNeverAsNumericalSuperiority(
            String scenario, MatchSide beneficiary, Role sector, double beneficiaryMen, double otherMen,
            String expectedTitle, String expectedFigureLine) {
        MatchCause cause = defenceOrAttackNumbers(beneficiary, sector, beneficiaryMen, otherMen, Optional.empty());
        MatchAnalysis analysis = analysis(new Score(1, 1), false, MatchVerdict.DRAW, List.of(cause));

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        MatchAnalysisView.Cause told = view.causes().get(0);
        assertThat(told.title()).isEqualTo(expectedTitle);
        assertThat(told.figureLines()).containsExactly(expectedFigureLine);
    }

    @Test
    void theSameCauseIsToldFromTheViewpointOfTheSideThatBenefits() {
        MatchCause counterAttacks = counterAttacksOfTheOpponent(Optional.empty());
        MatchAnalysis analysis = analysis(new Score(0, 2), false, MatchVerdict.LOSS, List.of(counterAttacks));

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.AWAY, HOME, AWAY);

        assertThat(view.verdictLine()).isEqualTo("Hai vinto.");
        MatchAnalysisView.Cause cause = view.causes().get(0);
        assertThat(cause.title()).isEqualTo("Contropiede devastante");
        assertThat(cause.figureLines()).containsExactly(
                "In contropiede hai creato 1,20 xG contro 0,10 e hai segnato 2 gol contro 0. Un'arma letale.");
        assertThat(cause.adviceText()).isEmpty();
    }

    @Test
    void aMatchWithoutCausesSaysSoAndShowsTheBaseNumbers() {
        MatchAnalysis analysis = analysis(new Score(1, 1), false, MatchVerdict.DRAW, List.of());

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        assertThat(view.causes()).isEmpty();
        assertThat(view.emptyText()).isEqualTo("Partita equilibrata o decisa da episodi: nessuna causa spicca.");
        assertThat(view.baseLines()).containsExactly("Tiri: Casa FC 12, Ospite United 7",
                "xG: Casa FC 1,35, Ospite United 0,80", "Possesso: Casa FC 55%, Ospite United 45%");
    }

    @Test
    void theShootoutNoteIsThereOnlyForAMatchDecidedByShootout() {
        MatchAnalysis decidedByShootout = analysis(new Score(1, 1), true, MatchVerdict.DRAW, List.of());
        MatchAnalysis decidedOnTheField = analysis(new Score(1, 1), false, MatchVerdict.DRAW, List.of());

        MatchAnalysisView withShootout = presenter.analysisOf(decidedByShootout, MatchSide.HOME, HOME, AWAY);
        MatchAnalysisView withoutShootout = presenter.analysisOf(decidedOnTheField, MatchSide.HOME, HOME, AWAY);

        assertThat(withShootout.shootoutNote()).isEqualTo(
                "L'analisi riguarda il gioco fino ai supplementari: la serie dei rigori non è spiegata.");
        assertThat(withoutShootout.shootoutNote()).isEmpty();
    }

    @Test
    void aDismissalSaysWhoWasSentOffAndWhen() {
        MatchCause ownDismissal = effectOf(CauseKind.DISMISSAL, MatchSide.AWAY, Optional.of(MatchSide.HOME));
        MatchCause opponentDismissal = effectOf(CauseKind.DISMISSAL, MatchSide.HOME, Optional.of(MatchSide.AWAY));
        MatchAnalysis analysis = analysis(new Score(0, 1), false, MatchVerdict.LOSS,
                List.of(ownDismissal, opponentDismissal));

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        MatchAnalysisView.Cause own = view.causes().get(0);
        assertThat(own.title()).isEqualTo("La tua espulsione al 63' ti è costata un po'");
        assertThat(own.figureLines()).containsExactly("Dopo l'espulsione al 63' il tuo divario di xG ogni 10 minuti"
                + " è passato da 0,10 a -0,35. Effetto contenuto a favore dell'avversario.");
        assertThat(own.adviceText()).isEmpty();
        MatchAnalysisView.Cause opponent = view.causes().get(1);
        assertThat(opponent.title()).isEqualTo("L'espulsione avversaria al 63' ti ha aiutato un po'");
    }

    @ParameterizedTest(name = "minute {0} is told {1}")
    @CsvSource({"1,all'1'", "2,al 2'", "8,all'8'", "10,al 10'", "11,all'11'", "12,al 12'", "18,al 18'",
            "79,al 79'", "80,all'80'", "86,all'86'", "89,all'89'", "90,al 90'", "108,al 108'"})
    void theMinuteTakesAllWhenItIsReadWithAVowelAndAlOtherwise(int minute, String expectedMinute) {
        MatchCause dismissal = effectAt(minute);
        MatchAnalysis analysis = analysis(new Score(0, 1), false, MatchVerdict.LOSS, List.of(dismissal));

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        MatchAnalysisView.Cause cause = view.causes().get(0);
        assertThat(cause.title()).isEqualTo("La tua espulsione " + expectedMinute + " ti è costata un po'");
        assertThat(cause.figureLines().get(0)).startsWith("Dopo l'espulsione " + expectedMinute + " il tuo");
    }

    @Test
    void anOwnStyleChangeNamesTheNewStyleAndTheMinute() {
        MatchCause styleChange = new MatchCause(CauseKind.STYLE_CHANGE, MatchSide.HOME, CauseSeverity.MODERATE,
                Optional.empty(), Optional.of(PlayStyle.ATTACKING), Optional.empty(),
                List.of(figure(FigureName.MINUTE, 60), figure(FigureName.GAP_PER_10_BEFORE, -0.2),
                        figure(FigureName.GAP_PER_10_AFTER, 0.3)),
                Optional.of(CoachAdvice.REPEAT_STYLE_CHANGE), Optional.empty(), Optional.empty());
        MatchAnalysis analysis = analysis(new Score(2, 1), false, MatchVerdict.WIN, List.of(styleChange));

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        MatchAnalysisView.Cause cause = view.causes().get(0);
        assertThat(cause.title()).isEqualTo("Il passaggio al gioco offensivo al 60' ha pagato un po'");
        assertThat(cause.adviceText()).isEqualTo("Consiglio: ripeti il cambio di stile in situazioni simili.");
    }

    @Test
    void anOpponentStyleCauseNamesBothStylesAndTheAdvisedOne() {
        MatchCause opponentStyle = new MatchCause(CauseKind.OPPONENT_STYLE, MatchSide.AWAY, CauseSeverity.MODERATE,
                Optional.empty(), Optional.of(PlayStyle.ATTACKING), Optional.of(PlayStyle.BALANCED),
                List.of(figure(FigureName.STYLE_ADVANTAGE, 0.31), figure(FigureName.XG_BENEFICIARY, 1.9),
                        figure(FigureName.XG_OTHER, 0.8), figure(FigureName.POSSESSION_BENEFICIARY, 0.52)),
                Optional.of(CoachAdvice.CHANGE_STYLE), Optional.of(PlayStyle.POSSESSION), Optional.empty());
        MatchAnalysis analysis = analysis(new Score(0, 1), false, MatchVerdict.LOSS, List.of(opponentStyle));

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        MatchAnalysisView.Cause cause = view.causes().get(0);
        assertThat(cause.title())
                .isEqualTo("Il gioco offensivo dell'avversario ha avuto un po' la meglio sul tuo gioco equilibrato");
        assertThat(cause.figureLines()).containsExactly(
                "Questo stile ha un vantaggio medio di 0,31 gol a partita sul tuo: l'avversario ha creato 1,90 xG"
                        + " contro 0,80 e ha tenuto il 52% del possesso. Uno svantaggio leggero.");
        assertThat(cause.adviceText()).isEqualTo("Consiglio: prova il gioco di possesso.");
    }

    @ParameterizedTest
    @EnumSource(CauseKind.class)
    void everyKindOfCauseIsToldWithoutLeftoverPlaceholders(CauseKind kind) {
        List<MatchCause> causes = new ArrayList<>();
        for (MatchSide beneficiary : MatchSide.values()) {
            for (CauseSeverity severity : CauseSeverity.values()) {
                causes.add(causeWithEveryFigure(kind, beneficiary, severity));
            }
        }
        MatchAnalysis analysis = analysis(new Score(1, 0), false, MatchVerdict.WIN, causes);

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        for (MatchAnalysisView.Cause cause : view.causes()) {
            assertThat(cause.title()).doesNotContain("{", "}");
            assertThat(cause.figureLines()).allSatisfy(line -> assertThat(line).doesNotContain("{", "}"));
        }
    }

    @Test
    void aGapRoundedToZeroIsNeverToldAsNegative() {
        MatchCause cause = new MatchCause(CauseKind.INJURY, MatchSide.AWAY, CauseSeverity.MODERATE, Optional.empty(),
                Optional.empty(), Optional.empty(),
                List.of(figure(FigureName.MINUTE, 63), figure(FigureName.GAP_PER_10_BEFORE, -0.001),
                        figure(FigureName.GAP_PER_10_AFTER, 0.30)),
                Optional.empty(), Optional.empty(), Optional.of(MatchSide.HOME));
        MatchAnalysis analysis = analysis(new Score(0, 1), false, MatchVerdict.LOSS, List.of(cause));

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        assertThat(view.causes().get(0).figureLines().get(0)).contains("da 0,00 a 0,30");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', quoteCharacter = '"', value = {
            "HOME|Hai strappato un pareggio creando 0,52 xG contro 3,45. Il risultato ha premiato un po' più del gioco.",
            "AWAY|Hai creato 3,45 xG contro 0,52 ma non sei andato oltre il pareggio."
                    + " Il risultato ti ha punito un po' più del gioco." })
    void luckInADrawIsToldWithTheExpectedGoalsAndTheDraw(MatchSide beneficiary, String expectedFigureLine) {
        MatchCause luck = new MatchCause(CauseKind.LUCK, beneficiary, CauseSeverity.MODERATE, Optional.empty(),
                Optional.empty(), Optional.empty(),
                List.of(figure(FigureName.GOALS_BENEFICIARY, 3), figure(FigureName.GOALS_OTHER, 3),
                        figure(FigureName.XG_BENEFICIARY, 0.52), figure(FigureName.XG_OTHER, 3.45)),
                Optional.empty(), Optional.empty(), Optional.empty());
        MatchAnalysis analysis = analysis(new Score(3, 3), false, MatchVerdict.DRAW, List.of(luck));

        MatchAnalysisView view = presenter.analysisOf(analysis, MatchSide.HOME, HOME, AWAY);

        assertThat(view.causes().get(0).figureLines()).containsExactly(expectedFigureLine);
    }

    @Test
    void aMissingArgumentIsRejected() {
        MatchAnalysis analysis = analysis(new Score(1, 1), false, MatchVerdict.DRAW, List.of());

        assertThatNullPointerException().isThrownBy(() -> presenter.analysisOf(null, MatchSide.HOME, HOME, AWAY));
        assertThatNullPointerException().isThrownBy(() -> presenter.analysisOf(analysis, null, HOME, AWAY));
        assertThatNullPointerException()
                .isThrownBy(() -> presenter.analysisOf(analysis, MatchSide.HOME, null, AWAY));
        assertThatNullPointerException()
                .isThrownBy(() -> presenter.analysisOf(analysis, MatchSide.HOME, HOME, null));
    }

    private MatchCause causeWithEveryFigure(CauseKind kind, MatchSide beneficiary, CauseSeverity severity) {
        List<Figure> figures = Stream.of(FigureName.values())
                .map(name -> figure(name, 0.5))
                .toList();
        boolean hasAffectedSide = kind == CauseKind.DISMISSAL || kind == CauseKind.INJURY;
        Optional<MatchSide> affectedSide = hasAffectedSide ? Optional.of(MatchSide.HOME) : Optional.empty();
        return new MatchCause(kind, beneficiary, severity, Optional.of(Role.MIDFIELDER),
                Optional.of(PlayStyle.ATTACKING), Optional.of(PlayStyle.BALANCED), figures, Optional.empty(),
                Optional.empty(), affectedSide);
    }

    private MatchCause counterAttacksOfTheOpponent(Optional<CoachAdvice> advice) {
        return new MatchCause(CauseKind.COUNTER_ATTACKS, MatchSide.AWAY, CauseSeverity.EXTREME, Optional.empty(),
                Optional.empty(), Optional.empty(),
                List.of(figure(FigureName.XG_BENEFICIARY, 1.20), figure(FigureName.XG_OTHER, 0.10),
                        figure(FigureName.GOALS_BENEFICIARY, 2), figure(FigureName.GOALS_OTHER, 0)),
                advice, Optional.empty(), Optional.empty());
    }

    private MatchCause midfieldNumbersOfTheOpponent() {
        return new MatchCause(CauseKind.SECTOR_NUMBERS, MatchSide.AWAY, CauseSeverity.STRONG,
                Optional.of(Role.MIDFIELDER), Optional.empty(), Optional.empty(),
                List.of(figure(FigureName.MEN_BENEFICIARY, 4.0), figure(FigureName.MEN_OTHER, 3.0),
                        figure(FigureName.DUELS_WON_BENEFICIARY, 0.59), figure(FigureName.DUELS_WON_OTHER, 0.41),
                        figure(FigureName.POSSESSION_BENEFICIARY, 0.56),
                        figure(FigureName.POSSESSION_OTHER, 0.44)),
                Optional.of(CoachAdvice.REINFORCE_SECTOR_NUMBERS), Optional.empty(), Optional.empty());
    }

    private MatchCause defenceOrAttackNumbers(MatchSide beneficiary, Role sector, double beneficiaryMen,
            double otherMen, Optional<CoachAdvice> advice) {
        boolean isBeneficiaryTheDefence = sector == Role.DEFENDER;
        double realMargin = isBeneficiaryTheDefence ? beneficiaryMen - otherMen : otherMen - beneficiaryMen;
        return new MatchCause(CauseKind.SECTOR_NUMBERS, beneficiary, CauseSeverity.STRONG, Optional.of(sector),
                Optional.empty(), Optional.empty(),
                List.of(figure(FigureName.MEN_BENEFICIARY, beneficiaryMen), figure(FigureName.MEN_OTHER, otherMen),
                        figure(FigureName.DUELS_WON_BENEFICIARY, 0.59), figure(FigureName.DUELS_WON_OTHER, 0.41),
                        figure(FigureName.POSSESSION_BENEFICIARY, 0.56),
                        figure(FigureName.POSSESSION_OTHER, 0.44), figure(FigureName.MARGIN_NORMAL, 2.0),
                        figure(FigureName.MARGIN_REAL, realMargin)),
                advice, Optional.empty(), Optional.empty());
    }

    private MatchCause effectOf(CauseKind kind, MatchSide beneficiary, Optional<MatchSide> affectedSide) {
        return new MatchCause(kind, beneficiary, CauseSeverity.MODERATE, Optional.empty(), Optional.empty(),
                Optional.empty(),
                List.of(figure(FigureName.MINUTE, 63), figure(FigureName.GAP_PER_10_BEFORE, 0.10),
                        figure(FigureName.GAP_PER_10_AFTER, -0.35)),
                Optional.empty(), Optional.empty(), affectedSide);
    }

    private MatchCause effectAt(int minute) {
        return new MatchCause(CauseKind.DISMISSAL, MatchSide.AWAY, CauseSeverity.MODERATE, Optional.empty(),
                Optional.empty(), Optional.empty(),
                List.of(figure(FigureName.MINUTE, minute), figure(FigureName.GAP_PER_10_BEFORE, 0.10),
                        figure(FigureName.GAP_PER_10_AFTER, -0.35)),
                Optional.empty(), Optional.empty(), Optional.of(MatchSide.HOME));
    }

    private MatchAnalysis analysis(Score score, boolean decidedByShootout, MatchVerdict homeVerdict,
            List<MatchCause> homeCauses) {
        SideAnalysis home = new SideAnalysis(homeVerdict, homeCauses);
        SideAnalysis away = new SideAnalysis(MatchVerdict.WIN, homeCauses);
        return new MatchAnalysis(score, decidedByShootout, home, away, BASE_FIGURES, UNCHANGED_HOME_LINEUP,
                UNCHANGED_AWAY_LINEUP);
    }

    private MatchAnalysis analysisWithLineups(SideLineup homeLineup, SideLineup awayLineup) {
        SideAnalysis home = new SideAnalysis(MatchVerdict.DRAW, List.of());
        SideAnalysis away = new SideAnalysis(MatchVerdict.DRAW, List.of());
        return new MatchAnalysis(new Score(1, 1), false, home, away, BASE_FIGURES, homeLineup, awayLineup);
    }

    private SideLineup lineup(Deployment startFormation, PlayStyle startStyle, Deployment endFormation,
            PlayStyle endStyle) {
        return new SideLineup(new FieldSetup(startFormation, startStyle), new FieldSetup(endFormation, endStyle));
    }

    private Figure figure(FigureName name, double value) {
        return new Figure(name, value);
    }
}
