package org.tasktelemetry.matchsimulator.summary.report;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.analysis.CoachAdvice;
import org.tasktelemetry.matchsimulator.summary.analysis.Figure;
import org.tasktelemetry.matchsimulator.summary.analysis.FigureName;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.BenchSignal;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentBaseFigures;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentFinding;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentKind;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentLevel;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.MomentReading;
import org.tasktelemetry.matchsimulator.summary.analysis.moment.ReadingScope;

class MomentReadingPresenterTest {

    private static final MatchSide VIEWPOINT = MatchSide.HOME;
    private static final MomentBaseFigures BASE_FIGURES = new MomentBaseFigures(0.55, 0.80, 0.45);

    private final MomentReadingPresenter presenter = MomentReadingPresenter.italian();

    @Test
    void theFirstHalfIsToldFindingByFindingWithItsNumbersAndTheAdviceOnlyWhenTheFindingHasOne() {
        MomentFinding midfield = new MomentFinding(MomentKind.MIDFIELD, MatchSide.AWAY, MomentLevel.CRITICAL, 0.24,
                zoneFigures(0.63, 0.37, 0.61, 0.39), Optional.of(CoachAdvice.REINFORCE_SECTOR_NUMBERS),
                Optional.of(Role.MIDFIELDER), Optional.empty());
        MomentFinding chances = new MomentFinding(MomentKind.CHANCES, MatchSide.HOME, MomentLevel.NOTICE, 0.5,
                List.of(new Figure(FigureName.XG_BENEFICIARY, 0.9), new Figure(FigureName.XG_OTHER, 0.4)),
                Optional.empty(), Optional.empty(), Optional.empty());
        MomentReading reading = reading(ReadingScope.FIRST_HALF, 45, List.of(midfield, chances), false);

        MomentReadingView view = presenter.readingOf(reading);

        assertThat(view.title()).isEqualTo("Come sta andando: primo tempo");
        assertThat(view.emptyText()).isEmpty();
        assertThat(view.baseLine()).isEmpty();
        assertThat(view.lines()).containsExactly(
                new MomentReadingView.Line(
                        "L'avversario domina il centrocampo: vince il 63% dei duelli e ha il 61% del possesso in quella zona.",
                        "Consiglio: rinforza il reparto con un uomo in più a centrocampo.", true),
                new MomentReadingView.Line("Crei più occasioni dell'avversario: 0,90 xG contro 0,40.", "", false));
    }

    @ParameterizedTest
    @CsvSource({ "0.08,l'8%", "0.11,l'11%", "0.18,il 18%", "0.80,l'80%", "0.86,l'86%", "0.89,l'89%",
            "0.64,il 64%", "0.57,il 57%", "0.70,il 70%", "1.00,il 100%" })
    void theShareOfDuelsTakesTheElidedArticleOnlyWhenItIsReadWithAVowel(double share, String expectedShare) {
        MomentFinding midfield = new MomentFinding(MomentKind.MIDFIELD, MatchSide.HOME, MomentLevel.NOTICE, 0.1,
                zoneFigures(share, 1 - share, 0.5, 0.5), Optional.empty(), Optional.empty(), Optional.empty());
        MomentReading reading = reading(ReadingScope.RECENT, 15, List.of(midfield), false);

        MomentReadingView view = presenter.readingOf(reading);

        assertThat(view.lines().get(0).text()).contains("vinci " + expectedShare + " dei duelli");
    }

    @Test
    void theRecentWindowIsNamedByItsMinutesAndAStyleAdviceNamesTheStyle() {
        MomentFinding attack = new MomentFinding(MomentKind.ATTACK, MatchSide.AWAY, MomentLevel.NOTICE, 0.1,
                zoneFigures(0.58, 0.42, 0.55, 0.45), Optional.of(CoachAdvice.CHANGE_STYLE), Optional.empty(),
                Optional.of(PlayStyle.POSSESSION));
        MomentReading reading = reading(ReadingScope.RECENT, 15, List.of(attack), false);

        MomentReadingView view = presenter.readingOf(reading);

        assertThat(view.title()).isEqualTo("Come sta andando: ultimi 15 minuti");
        assertThat(view.lines()).hasSize(1);
        assertThat(view.lines().get(0).adviceText()).isEqualTo("Consiglio: prova il gioco di possesso.");
        assertThat(view.lines().get(0).critical()).isFalse();
    }

    @Test
    void withoutFindingsTheViewSaysNoSignalAndShowsPossessionAndExpectedGoals() {
        MomentReading reading = reading(ReadingScope.RECENT, 15, List.of(), false);

        MomentReadingView view = presenter.readingOf(reading);

        assertThat(view.lines()).isEmpty();
        assertThat(view.emptyText()).isEqualTo("Nessun segnale particolare.");
        assertThat(view.baseLine()).isEqualTo("Possesso: 55%; xG: 0,80 contro 0,45.");
    }

    @Test
    void whenItIsTooEarlyTheViewSaysSoWithoutABaseLine() {
        MomentReading reading = reading(ReadingScope.RECENT, 15, List.of(), true);

        MomentReadingView view = presenter.readingOf(reading);

        assertThat(view.emptyText()).isEqualTo("È presto per leggere la partita.");
        assertThat(view.baseLine()).isEmpty();
    }

    @ParameterizedTest
    @CsvSource({
            "MIDFIELD,Centrocampo",
            "ATTACK,Attacco isolato",
            "DEFENCE,Difesa sotto pressione",
            "CHANCES,Occasioni subite" })
    void theSignalLabelNamesWhatIsHappening(MomentKind kind, String label) {
        assertThat(presenter.labelOf(new BenchSignal(kind, 62))).isEqualTo(label);
    }

    @Test
    void nullArgumentsAreRejected() {
        assertThatNullPointerException().isThrownBy(() -> presenter.readingOf(null));
        assertThatNullPointerException().isThrownBy(() -> presenter.labelOf(null));
    }

    private static List<Figure> zoneFigures(double duelsBeneficiary, double duelsOther, double possessionBeneficiary,
            double possessionOther) {
        return List.of(
                new Figure(FigureName.DUELS_WON_BENEFICIARY, duelsBeneficiary),
                new Figure(FigureName.DUELS_WON_OTHER, duelsOther),
                new Figure(FigureName.POSSESSION_BENEFICIARY, possessionBeneficiary),
                new Figure(FigureName.POSSESSION_OTHER, possessionOther));
    }

    private static MomentReading reading(ReadingScope scope, int coveredMinutes, List<MomentFinding> findings,
            boolean tooEarly) {
        return new MomentReading(scope, VIEWPOINT, 60, coveredMinutes, findings, findings, BASE_FIGURES, tooEarly);
    }
}
