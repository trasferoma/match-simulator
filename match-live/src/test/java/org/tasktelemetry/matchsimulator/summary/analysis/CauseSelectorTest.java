package org.tasktelemetry.matchsimulator.summary.analysis;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;

class CauseSelectorTest {

    private static final MatchSide VIEWPOINT = MatchSide.HOME;
    private static final MatchSide OPPONENT = MatchSide.AWAY;
    private static final double NOISE_MARGIN = 0.05;
    private static final int MINUTE = 30;
    private static final int MEASURED_MINUTES = 15;
    private static final Optional<PlayStyle> NO_STYLE = Optional.empty();
    private static final List<CauseKind> PRIORITY = List.of(CauseKind.COUNTER_ATTACKS, CauseKind.SET_PIECES,
            CauseKind.HEADERS_FROM_PLAY, CauseKind.SECTOR_NUMBERS, CauseKind.SECTOR_QUALITY,
            CauseKind.OPPONENT_STYLE, CauseKind.DISMISSAL, CauseKind.INJURY, CauseKind.STYLE_CHANGE,
            CauseKind.LUCK);

    private final CauseSelector selector = new CauseSelector(config(NOISE_MARGIN));

    @ParameterizedTest(name = "set piece xG gap {0} gives {1}")
    @CsvSource({"0.9,NONE", "1.0,MODERATE", "1.9,MODERATE", "2.0,STRONG", "2.9,STRONG", "3.0,EXTREME",
            "5.0,EXTREME"})
    void severityIsTheHighestThresholdReached(double gap, String expected) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .originExpectedGoals(ChanceOrigin.SET_PIECE, gap, 0.0)
                .originGoals(ChanceOrigin.SET_PIECE, 1, 0);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        assertEquals(expected, severityOf(CauseKind.SET_PIECES, causes));
    }

    @ParameterizedTest(name = "men {0}-{1}, duels {2}-{3}, possession {4}-{5} gives a sector cause: {6}")
    @CsvSource({
            "5.0,4.0,0.5,0.5,0.5,0.5,false",
            "5.0,4.0,0.75,0.5,0.5,0.5,true",
            "5.0,4.0,0.5,0.5,0.75,0.5,true",
            "5.0,4.0,0.55,0.5,0.55,0.5,false",
            "5.0,4.0,0.5,0.75,0.5,0.75,false",
            "4.5,4.0,0.75,0.5,0.75,0.5,false"})
    void sectorCauseNeedsAdvantageOnPaperAndObservedDominance(double menViewpoint, double menOpponent,
            double duelsViewpoint, double duelsOpponent, double possessionViewpoint, double possessionOpponent,
            boolean expected) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .men(Role.MIDFIELDER, menViewpoint, menOpponent)
                .duelsWon(Role.MIDFIELDER, duelsViewpoint, duelsOpponent)
                .possession(Role.MIDFIELDER, possessionViewpoint, possessionOpponent);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        assertEquals(expected, kindsOf(causes).contains(CauseKind.SECTOR_NUMBERS));
    }

    @ParameterizedTest(name = "confirmation level {0}, duels {1}-0.5 gives a sector cause: {2}")
    @CsvSource({"MODERATE,0.65,true", "STRONG,0.65,false", "STRONG,0.75,true"})
    void sectorCauseNeedsObservedDominanceAtTheConfiguredLevel(CauseSeverity level, double duelsViewpoint,
            boolean expected) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .men(Role.MIDFIELDER, 5.0, 4.0)
                .duelsWon(Role.MIDFIELDER, duelsViewpoint, 0.5);
        CauseSelector selectorWithLevel = new CauseSelector(config(NOISE_MARGIN, level));

        List<MatchCause> causes = selectorWithLevel.select(scenario.gaps(), scenario.indicators(),
                MatchVerdict.DRAW);

        assertEquals(expected, kindsOf(causes).contains(CauseKind.SECTOR_NUMBERS));
    }

    @ParameterizedTest(name = "style advantage {0}, noise margin {1}, xG {2}-{3} gives a style cause: {4}")
    @CsvSource({
            "0.25,0.05,2.0,0.5,true",
            "0.09,0.05,2.0,0.5,false",
            "0.25,0.05,1.2,0.5,false",
            "0.25,0.05,0.5,2.0,false",
            "0.12,0.15,2.0,0.5,false",
            "0.2,0.15,2.0,0.5,true"})
    void styleCauseNeedsAdvantageBeyondNoiseAndVisibleEffect(double advantage, double noiseMargin,
            double expectedGoalsViewpoint, double expectedGoalsOpponent, boolean expected) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .styles(PlayStyle.ATTACKING, PlayStyle.DEFENSIVE)
                .styleAdvantage(advantage)
                .expectedGoals(expectedGoalsViewpoint, expectedGoalsOpponent);
        CauseSelector selectorWithMargin = new CauseSelector(config(noiseMargin));

        List<MatchCause> causes = selectorWithMargin.select(scenario.gaps(), scenario.indicators(),
                MatchVerdict.DRAW);

        assertEquals(expected, kindsOf(causes).contains(CauseKind.OPPONENT_STYLE));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("verdictCases")
    void keepsOnlyCausesThatAgreeWithTheVerdict(MatchVerdict verdict, List<String> expected) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .originExpectedGoals(ChanceOrigin.SET_PIECE, 1.5, 0.0)
                .originGoals(ChanceOrigin.SET_PIECE, 1, 0)
                .originExpectedGoals(ChanceOrigin.HEADER_FROM_PLAY, 0.0, 1.5)
                .originGoals(ChanceOrigin.HEADER_FROM_PLAY, 0, 1);

        List<MatchCause> causes = select(scenario, verdict);

        assertEquals(expected, describe(causes));
    }

    static Stream<Arguments> verdictCases() {
        return Stream.of(
                Arguments.of(MatchVerdict.WIN, List.of("SET_PIECES:HOME")),
                Arguments.of(MatchVerdict.LOSS, List.of("HEADERS_FROM_PLAY:AWAY")),
                Arguments.of(MatchVerdict.DRAW, List.of("SET_PIECES:HOME", "HEADERS_FROM_PLAY:AWAY")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("strongLuckCases")
    void strongLuckLeadsWithoutAdviceAndDropsCausesAgainstTheVerdict(MatchVerdict verdict, int goalsViewpoint,
            int goalsOpponent, double setPieceViewpoint, double setPieceOpponent, double headerViewpoint,
            double headerOpponent, List<String> expected) {
        double viewpointExpectedGoals = verdict == MatchVerdict.WIN ? 0.4 : 0.6;
        double opponentExpectedGoals = 1.0 - viewpointExpectedGoals;
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .expectedGoals(viewpointExpectedGoals, opponentExpectedGoals)
                .goals(goalsViewpoint, goalsOpponent)
                .originExpectedGoals(ChanceOrigin.SET_PIECE, setPieceViewpoint, setPieceOpponent)
                .originGoals(ChanceOrigin.SET_PIECE, 1, 1)
                .originExpectedGoals(ChanceOrigin.HEADER_FROM_PLAY, headerViewpoint, headerOpponent)
                .originGoals(ChanceOrigin.HEADER_FROM_PLAY, 1, 1);

        List<MatchCause> causes = select(scenario, verdict);

        assertEquals(expected, describe(causes));
        assertEquals(Optional.empty(), causes.get(0).advice());
    }

    static Stream<Arguments> strongLuckCases() {
        return Stream.of(
                Arguments.of(MatchVerdict.WIN, 2, 0, 3.5, 0.0, 0.0, 1.5,
                        List.of("LUCK:HOME", "SET_PIECES:HOME")),
                Arguments.of(MatchVerdict.LOSS, 0, 2, 0.0, 3.5, 1.5, 0.0,
                        List.of("LUCK:AWAY", "SET_PIECES:AWAY")));
    }

    @Test
    void aDrawKeepsStrongLuckAndTheTacticalCauseAgainstTheViewpoint() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .expectedGoals(0.3, 2.5)
                .goals(1, 1)
                .men(Role.MIDFIELDER, 4.0, 5.0)
                .duelsWon(Role.MIDFIELDER, 0.5, 0.75);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        assertEquals(List.of("LUCK:HOME", "SECTOR_NUMBERS:AWAY"), describe(causes));
    }

    @ParameterizedTest(name = "{0} {1}-{2} with xG {3}-{4} gives luck: {5}")
    @CsvSource({
            "WIN,7,0,2.9,0.3,false",
            "WIN,2,0,1.0,1.0,false",
            "WIN,2,0,0.4,0.6,true",
            "LOSS,0,2,0.3,2.9,false",
            "LOSS,0,2,0.6,0.4,true",
            "DRAW,1,1,1.0,1.0,false",
            "DRAW,1,1,0.3,2.5,true"})
    void luckNeedsTheVerdictToGoAgainstTheExpectedGoalsBalance(MatchVerdict verdict, int goalsViewpoint,
            int goalsOpponent, double expectedGoalsViewpoint, double expectedGoalsOpponent, boolean expected) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .goals(goalsViewpoint, goalsOpponent)
                .expectedGoals(expectedGoalsViewpoint, expectedGoalsOpponent);

        List<MatchCause> causes = select(scenario, verdict);

        assertEquals(expected, kindsOf(causes).contains(CauseKind.LUCK));
    }

    @ParameterizedTest(name = "{0}: {2} goals with a minimum of {3} gives the cause: {4}")
    @CsvSource({
            "COUNTER_ATTACK,COUNTER_ATTACKS,0,1,false",
            "COUNTER_ATTACK,COUNTER_ATTACKS,1,1,true",
            "SET_PIECE,SET_PIECES,0,1,false",
            "SET_PIECE,SET_PIECES,1,1,true",
            "HEADER_FROM_PLAY,HEADERS_FROM_PLAY,0,1,false",
            "HEADER_FROM_PLAY,HEADERS_FROM_PLAY,1,1,true",
            "SET_PIECE,SET_PIECES,1,2,false",
            "SET_PIECE,SET_PIECES,2,2,true"})
    void actionCauseNeedsTheBeneficiaryToHaveScoredFromThatActionAtLeastTheMinimum(ChanceOrigin origin,
            CauseKind kind, int goalsFromOrigin, int minimumGoals, boolean expected) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .originExpectedGoals(origin, 1.5, 0.0)
                .originGoals(origin, goalsFromOrigin, 0);
        CauseSelector selectorWithMinimum = new CauseSelector(
                config(NOISE_MARGIN, CauseSeverity.MODERATE, minimumGoals));

        List<MatchCause> causes = selectorWithMinimum.select(scenario.gaps(), scenario.indicators(),
                MatchVerdict.DRAW);

        assertEquals(expected, kindsOf(causes).contains(kind));
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(MatchVerdict.class)
    void noIndicatorAboveItsThresholdGivesNoCause(MatchVerdict verdict) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT);

        List<MatchCause> causes = select(scenario, verdict);

        assertTrue(causes.isEmpty());
    }

    @ParameterizedTest(name = "{0}: viewpoint style {1}, sector cause {2} gives a style cause: {3}")
    @MethodSource("styleDuplicateCases")
    void opponentStyleDoesNotRepeatWhatAnotherCauseAlreadySays(String description, PlayStyle viewpointStyle,
            boolean withSectorCause, boolean expected) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .styles(viewpointStyle, PlayStyle.DEFENSIVE)
                .styleAdvantage(0.25)
                .expectedGoals(2.0, 0.5);
        if (withSectorCause) {
            scenario.men(Role.MIDFIELDER, 5.0, 4.0).duelsWon(Role.MIDFIELDER, 0.75, 0.5);
        }

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        assertEquals(expected, kindsOf(causes).contains(CauseKind.OPPONENT_STYLE));
    }

    static Stream<Arguments> styleDuplicateCases() {
        return Stream.of(
                Arguments.of("other style, no sector cause", PlayStyle.ATTACKING, false, true),
                Arguments.of("counter-attack style", PlayStyle.COUNTER_ATTACK, false, false),
                Arguments.of("other style with a sector cause", PlayStyle.ATTACKING, true, false));
    }

    @Test
    void opponentStyleIsKeptWhenTheSectorCauseFavoursTheOtherSide() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .styles(PlayStyle.ATTACKING, PlayStyle.DEFENSIVE)
                .styleAdvantage(0.25)
                .expectedGoals(2.0, 0.5)
                .men(Role.MIDFIELDER, 4.0, 5.0)
                .duelsWon(Role.MIDFIELDER, 0.5, 0.75);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        assertTrue(kindsOf(causes).contains(CauseKind.SECTOR_NUMBERS));
        assertTrue(kindsOf(causes).contains(CauseKind.OPPONENT_STYLE));
    }

    @Test
    void counterAttackCauseSurvivesWhenTheStyleCauseIsDropped() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .styles(PlayStyle.COUNTER_ATTACK, PlayStyle.DEFENSIVE)
                .styleAdvantage(0.25)
                .expectedGoals(2.0, 0.5)
                .originExpectedGoals(ChanceOrigin.COUNTER_ATTACK, 1.5, 0.0)
                .originGoals(ChanceOrigin.COUNTER_ATTACK, 1, 0);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        assertTrue(kindsOf(causes).contains(CauseKind.COUNTER_ATTACKS));
        assertFalse(kindsOf(causes).contains(CauseKind.OPPONENT_STYLE));
    }

    @ParameterizedTest(name = "{0} on {1}, effect {2} to {3} benefits {4}")
    @MethodSource("eventCases")
    void dismissalAndInjuryNameTheAffectedSideAndWhoBenefits(CauseKind kind, MatchSide affected, double before,
            double after, MatchSide expectedBeneficiary) {
        EventEffect effect = new EventEffect(kind, affected, MINUTE, before, after, MEASURED_MINUTES,
                MEASURED_MINUTES, NO_STYLE, NO_STYLE);
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT).effect(effect);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        MatchCause cause = causeOf(kind, causes);
        assertEquals(expectedBeneficiary, cause.beneficiary());
        assertEquals(Optional.of(affected), cause.affectedSide());
    }

    static Stream<Arguments> eventCases() {
        return Stream.of(
                Arguments.of(CauseKind.DISMISSAL, OPPONENT, 1.0, 0.0, VIEWPOINT),
                Arguments.of(CauseKind.DISMISSAL, VIEWPOINT, 0.0, 1.0, VIEWPOINT),
                Arguments.of(CauseKind.DISMISSAL, VIEWPOINT, 1.0, 0.0, OPPONENT),
                Arguments.of(CauseKind.INJURY, OPPONENT, 1.0, 0.0, VIEWPOINT),
                Arguments.of(CauseKind.INJURY, VIEWPOINT, 0.0, 1.0, VIEWPOINT),
                Arguments.of(CauseKind.INJURY, VIEWPOINT, 1.0, 0.0, OPPONENT));
    }

    @Test
    void causesWithoutAnEventHaveNoAffectedSide() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .originExpectedGoals(ChanceOrigin.SET_PIECE, 1.5, 0.0)
                .originGoals(ChanceOrigin.SET_PIECE, 1, 0);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        assertEquals(Optional.empty(), causeOf(CauseKind.SET_PIECES, causes).affectedSide());
    }

    @Test
    void eventCauseCarriesMinuteAndGapsOfTheAffectedSide() {
        EventEffect effect = new EventEffect(CauseKind.DISMISSAL, OPPONENT, MINUTE, 1.0, 0.0, MEASURED_MINUTES,
                MEASURED_MINUTES, NO_STYLE, NO_STYLE);
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT).effect(effect);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        MatchCause cause = causeOf(CauseKind.DISMISSAL, causes);
        assertEquals(List.of(FigureName.MINUTE, FigureName.GAP_PER_10_BEFORE, FigureName.GAP_PER_10_AFTER),
                figureNamesOf(cause));
        assertArrayEquals(new double[] {MINUTE, 1.0, 0.0}, figureValuesOf(cause), 1e-9);
    }

    @Test
    void styleChangeCauseNamesTheNewStyleEvenWhenTheDominantStyleIsAnother() {
        EventEffect effect = new EventEffect(CauseKind.STYLE_CHANGE, VIEWPOINT, MINUTE, 0.0, 2.0,
                MEASURED_MINUTES, MEASURED_MINUTES, Optional.of(PlayStyle.BALANCED),
                Optional.of(PlayStyle.ATTACKING));
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .styles(PlayStyle.DEFENSIVE, PlayStyle.BALANCED)
                .effect(effect);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        assertEquals(Optional.of(PlayStyle.ATTACKING), causeOf(CauseKind.STYLE_CHANGE, causes).style());
    }

    @Test
    void styleChangeOfTheOpponentIsIgnored() {
        EventEffect effect = new EventEffect(CauseKind.STYLE_CHANGE, OPPONENT, MINUTE, 0.0, 2.0,
                MEASURED_MINUTES, MEASURED_MINUTES, Optional.of(PlayStyle.BALANCED),
                Optional.of(PlayStyle.ATTACKING));
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT).effect(effect);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        assertFalse(kindsOf(causes).contains(CauseKind.STYLE_CHANGE));
    }

    @Test
    void ordersBySeverityThenRatioThenPriorityAndKeepsAtMostFour() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .originExpectedGoals(ChanceOrigin.COUNTER_ATTACK, 3.0, 0.0)
                .originGoals(ChanceOrigin.COUNTER_ATTACK, 1, 0)
                .originExpectedGoals(ChanceOrigin.HEADER_FROM_PLAY, 2.5, 0.0)
                .originGoals(ChanceOrigin.HEADER_FROM_PLAY, 1, 0)
                .originExpectedGoals(ChanceOrigin.SET_PIECE, 2.0, 0.0)
                .originGoals(ChanceOrigin.SET_PIECE, 1, 0)
                .men(Role.MIDFIELDER, 6.0, 4.0)
                .quality(Role.MIDFIELDER, 61.0, 60.0)
                .duelsWon(Role.MIDFIELDER, 0.75, 0.5);

        List<MatchCause> causes = select(scenario, MatchVerdict.WIN);

        assertEquals(List.of("COUNTER_ATTACKS:HOME", "HEADERS_FROM_PLAY:HOME", "SET_PIECES:HOME",
                "SECTOR_NUMBERS:HOME"), describe(causes));
    }

    @Test
    void sectorCauseShowsValuesPerSideNotDifferences() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .men(Role.MIDFIELDER, 3.0, 4.0)
                .duelsWon(Role.MIDFIELDER, 0.5, 0.75);

        List<MatchCause> causes = select(scenario, MatchVerdict.LOSS);

        MatchCause cause = causeOf(CauseKind.SECTOR_NUMBERS, causes);
        assertEquals(MatchSide.AWAY, cause.beneficiary());
        assertEquals(Optional.of(Role.MIDFIELDER), cause.sector());
        assertEquals(List.of(FigureName.MEN_BENEFICIARY, FigureName.MEN_OTHER, FigureName.DUELS_WON_BENEFICIARY,
                FigureName.DUELS_WON_OTHER, FigureName.POSSESSION_BENEFICIARY, FigureName.POSSESSION_OTHER),
                figureNamesOf(cause));
        assertArrayEquals(new double[] {4.0, 3.0, 0.75, 0.5, 0.5, 0.5}, figureValuesOf(cause), 1e-9);
    }

    @Test
    void qualityCauseShowsQualityOfBothSidesNotMen() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .quality(Role.MIDFIELDER, 63.0, 60.0)
                .duelsWon(Role.MIDFIELDER, 0.75, 0.5);

        List<MatchCause> causes = select(scenario, MatchVerdict.WIN);

        MatchCause cause = causeOf(CauseKind.SECTOR_QUALITY, causes);
        assertEquals(List.of(FigureName.QUALITY_BENEFICIARY, FigureName.QUALITY_OTHER,
                FigureName.DUELS_WON_BENEFICIARY, FigureName.DUELS_WON_OTHER, FigureName.POSSESSION_BENEFICIARY,
                FigureName.POSSESSION_OTHER), figureNamesOf(cause));
        assertArrayEquals(new double[] {63.0, 60.0, 0.75, 0.5, 0.5, 0.5}, figureValuesOf(cause), 1e-9);
    }

    @Test
    void sectorCauseOfTheDefenceShowsTheOtherSideAttackBecauseItIsTheSectorFacingIt() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .men(Role.DEFENDER, 5.0, 4.0)
                .men(Role.FORWARD, 4.0, 2.0)
                .duelsWon(Role.DEFENDER, 0.75, 0.5)
                .duelsWon(Role.FORWARD, 0.5, 0.25);

        List<MatchCause> causes = select(scenario, MatchVerdict.WIN);

        MatchCause cause = causeOf(CauseKind.SECTOR_NUMBERS, causes);
        assertEquals(VIEWPOINT, cause.beneficiary());
        assertEquals(Optional.of(Role.DEFENDER), cause.sector());
        assertArrayEquals(new double[] {5.0, 2.0, 0.75, 0.25, 0.5, 0.5, 2.0, 3.0}, figureValuesOf(cause), 1e-9);
    }

    @Test
    void sectorCauseOfTheAttackShowsTheMarginOfTheOpposingDefenceOverIt() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .men(Role.FORWARD, 3.0, 2.0)
                .duelsWon(Role.FORWARD, 0.75, 0.5)
                .duelsWon(Role.DEFENDER, 0.5, 0.25);

        List<MatchCause> causes = select(scenario, MatchVerdict.WIN);

        MatchCause cause = causeOf(CauseKind.SECTOR_NUMBERS, causes);
        assertEquals(Optional.of(Role.FORWARD), cause.sector());
        assertEquals(List.of(FigureName.MEN_BENEFICIARY, FigureName.MEN_OTHER, FigureName.DUELS_WON_BENEFICIARY,
                FigureName.DUELS_WON_OTHER, FigureName.POSSESSION_BENEFICIARY, FigureName.POSSESSION_OTHER,
                FigureName.MARGIN_NORMAL, FigureName.MARGIN_REAL), figureNamesOf(cause));
        assertArrayEquals(new double[] {3.0, 4.0, 0.75, 0.25, 0.5, 0.5, 2.0, 1.0}, figureValuesOf(cause), 1e-9);
    }

    @Test
    void sectorCauseFavouringTheOtherSideNamesItsOwnSectorNotTheOneOfTheViewpoint() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .quality(Role.DEFENDER, 60.0, 60.0)
                .quality(Role.FORWARD, 60.0, 63.0)
                .duelsWon(Role.DEFENDER, 0.5, 0.5)
                .duelsWon(Role.FORWARD, 0.25, 0.75);

        List<MatchCause> causes = select(scenario, MatchVerdict.LOSS);

        MatchCause cause = causeOf(CauseKind.SECTOR_QUALITY, causes);
        assertEquals(OPPONENT, cause.beneficiary());
        assertEquals(Optional.of(Role.FORWARD), cause.sector());
        assertArrayEquals(new double[] {63.0, 60.0, 0.75, 0.5, 0.5, 0.5}, figureValuesOf(cause), 1e-9);
    }

    @Test
    void luckCauseShowsGoalsAndExpectedGoalsOfTheMatch() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .goals(2, 0)
                .expectedGoals(0.4, 0.6);

        List<MatchCause> causes = select(scenario, MatchVerdict.WIN);

        MatchCause cause = causeOf(CauseKind.LUCK, causes);
        assertEquals(List.of(FigureName.GOALS_BENEFICIARY, FigureName.GOALS_OTHER, FigureName.XG_BENEFICIARY,
                FigureName.XG_OTHER), figureNamesOf(cause));
        assertArrayEquals(new double[] {2.0, 0.0, 0.4, 0.6}, figureValuesOf(cause), 1e-9);
    }

    @Test
    void originCauseShowsExpectedGoalsAndGoalsOfThatOriginOnly() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .originExpectedGoals(ChanceOrigin.COUNTER_ATTACK, 1.20, 0.10)
                .originGoals(ChanceOrigin.COUNTER_ATTACK, 1, 0);

        List<MatchCause> causes = select(scenario, MatchVerdict.WIN);

        MatchCause cause = causeOf(CauseKind.COUNTER_ATTACKS, causes);
        assertEquals(List.of(FigureName.XG_BENEFICIARY, FigureName.XG_OTHER, FigureName.GOALS_BENEFICIARY,
                FigureName.GOALS_OTHER), figureNamesOf(cause));
        assertArrayEquals(new double[] {1.20, 0.10, 1.0, 0.0}, figureValuesOf(cause), 1e-9);
    }

    @Test
    void styleCauseShowsTheStylesAndTheValuesOfTheBeneficiary() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .styles(PlayStyle.ATTACKING, PlayStyle.DEFENSIVE)
                .styleAdvantage(0.25)
                .expectedGoals(2.0, 0.5)
                .overallPossession(0.75, 0.5);

        List<MatchCause> causes = select(scenario, MatchVerdict.WIN);

        MatchCause cause = causeOf(CauseKind.OPPONENT_STYLE, causes);
        assertEquals(Optional.of(PlayStyle.ATTACKING), cause.style());
        assertEquals(Optional.of(PlayStyle.DEFENSIVE), cause.otherStyle());
        assertEquals(List.of(FigureName.STYLE_ADVANTAGE, FigureName.XG_BENEFICIARY, FigureName.XG_OTHER,
                FigureName.POSSESSION_BENEFICIARY), figureNamesOf(cause));
        assertArrayEquals(new double[] {0.25, 2.0, 0.5, 0.75}, figureValuesOf(cause), 1e-9);
    }

    @Test
    void styleCauseOfTheOpponentShowsItsAdvantageAsPositive() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .styles(PlayStyle.DEFENSIVE, PlayStyle.ATTACKING)
                .styleAdvantage(-0.25)
                .expectedGoals(0.5, 2.0)
                .overallPossession(0.5, 0.75);

        List<MatchCause> causes = select(scenario, MatchVerdict.LOSS);

        MatchCause cause = causeOf(CauseKind.OPPONENT_STYLE, causes);
        assertEquals(MatchSide.AWAY, cause.beneficiary());
        assertEquals(Optional.of(PlayStyle.ATTACKING), cause.style());
        assertEquals(Optional.of(PlayStyle.DEFENSIVE), cause.otherStyle());
        assertArrayEquals(new double[] {0.25, 2.0, 0.5, 0.75}, figureValuesOf(cause), 1e-9);
    }

    @Test
    void favourableOwnStyleChangeToPrecautionKeepsTheCauseWithoutAdvice() {
        EventEffect toPrecaution = new EventEffect(CauseKind.STYLE_CHANGE, VIEWPOINT, MINUTE, 0.0, 1.0,
                MEASURED_MINUTES, MEASURED_MINUTES, Optional.of(PlayStyle.BALANCED),
                Optional.of(PlayStyle.PRECAUTION));
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT).effect(toPrecaution);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        MatchCause cause = causeOf(CauseKind.STYLE_CHANGE, causes);
        assertEquals(Optional.empty(), cause.advice());
    }

    @Test
    void styleCauseOfAnOpponentInPrecautionIsKeptAndAdvisesAnOrdinaryStyle() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .styles(PlayStyle.DEFENSIVE, PlayStyle.PRECAUTION)
                .styleAdvantage(-0.25)
                .expectedGoals(0.5, 2.0);

        List<MatchCause> causes = select(scenario, MatchVerdict.LOSS);

        MatchCause cause = causeOf(CauseKind.OPPONENT_STYLE, causes);
        assertEquals(Optional.of(PlayStyle.PRECAUTION), cause.style());
        assertEquals(Optional.of(PlayStyle.DEFENSIVE), cause.advisedStyle());
    }

    @ParameterizedTest(name = "{0}, favours viewpoint: {1}")
    @MethodSource("adviceCases")
    void adviceFollowsTheCauseAndTheSideItFavours(CauseKind kind, boolean favoursViewpoint,
            Optional<CoachAdvice> expectedAdvice, Optional<PlayStyle> expectedAdvisedStyle) {
        AnalysisTestGaps scenario = firing(kind, favoursViewpoint);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        MatchCause cause = causeOf(kind, causes);
        assertEquals(expectedAdvice, cause.advice());
        assertEquals(expectedAdvisedStyle, cause.advisedStyle());
    }

    static Stream<Arguments> adviceCases() {
        Optional<CoachAdvice> none = Optional.empty();
        Optional<PlayStyle> noStyle = Optional.empty();
        return Stream.of(
                adviceCase(CauseKind.LUCK, true, none, noStyle),
                adviceCase(CauseKind.LUCK, false, none, noStyle),
                adviceCase(CauseKind.DISMISSAL, true, none, noStyle),
                adviceCase(CauseKind.DISMISSAL, false, none, noStyle),
                adviceCase(CauseKind.INJURY, true, none, noStyle),
                adviceCase(CauseKind.INJURY, false, none, noStyle),
                adviceCase(CauseKind.STYLE_CHANGE, true, Optional.of(CoachAdvice.REPEAT_STYLE_CHANGE), noStyle),
                adviceCase(CauseKind.STYLE_CHANGE, false, Optional.of(CoachAdvice.AVOID_STYLE_CHANGE), noStyle),
                adviceCase(CauseKind.SECTOR_NUMBERS, true, Optional.of(CoachAdvice.KEEP_WHAT_WORKS), noStyle),
                adviceCase(CauseKind.SECTOR_NUMBERS, false, Optional.of(CoachAdvice.REINFORCE_SECTOR_NUMBERS),
                        noStyle),
                adviceCase(CauseKind.SECTOR_QUALITY, true, Optional.of(CoachAdvice.KEEP_WHAT_WORKS), noStyle),
                adviceCase(CauseKind.SECTOR_QUALITY, false, Optional.of(CoachAdvice.REINFORCE_SECTOR_QUALITY),
                        noStyle),
                adviceCase(CauseKind.OPPONENT_STYLE, true, Optional.of(CoachAdvice.KEEP_WHAT_WORKS), noStyle),
                adviceCase(CauseKind.OPPONENT_STYLE, false, Optional.of(CoachAdvice.CHANGE_STYLE),
                        Optional.of(PlayStyle.COUNTER_ATTACK)),
                adviceCase(CauseKind.COUNTER_ATTACKS, true, Optional.of(CoachAdvice.KEEP_WHAT_WORKS), noStyle),
                adviceCase(CauseKind.COUNTER_ATTACKS, false,
                        Optional.of(CoachAdvice.COVER_AGAINST_COUNTER_ATTACKS), noStyle),
                adviceCase(CauseKind.SET_PIECES, true, Optional.of(CoachAdvice.KEEP_WHAT_WORKS), noStyle),
                adviceCase(CauseKind.SET_PIECES, false, none, noStyle),
                adviceCase(CauseKind.HEADERS_FROM_PLAY, true, Optional.of(CoachAdvice.KEEP_WHAT_WORKS), noStyle),
                adviceCase(CauseKind.HEADERS_FROM_PLAY, false, none, noStyle));
    }

    @Test
    void keepWhatWorksIsOnlyOnTheFirstTacticalCauseInFavour() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .originExpectedGoals(ChanceOrigin.COUNTER_ATTACK, 0.0, 3.0)
                .originGoals(ChanceOrigin.COUNTER_ATTACK, 0, 1)
                .originExpectedGoals(ChanceOrigin.SET_PIECE, 2.0, 0.0)
                .originGoals(ChanceOrigin.SET_PIECE, 1, 0)
                .originExpectedGoals(ChanceOrigin.HEADER_FROM_PLAY, 1.0, 0.0)
                .originGoals(ChanceOrigin.HEADER_FROM_PLAY, 1, 0);

        List<MatchCause> causes = select(scenario, MatchVerdict.DRAW);

        assertEquals(List.of("COUNTER_ATTACKS:AWAY", "SET_PIECES:HOME", "HEADERS_FROM_PLAY:HOME"), describe(causes));
        assertEquals(Optional.of(CoachAdvice.COVER_AGAINST_COUNTER_ATTACKS), causes.get(0).advice());
        assertEquals(Optional.of(CoachAdvice.KEEP_WHAT_WORKS), causes.get(1).advice());
        assertEquals(Optional.empty(), causes.get(2).advice());
    }

    private static Arguments adviceCase(CauseKind kind, boolean favoursViewpoint, Optional<CoachAdvice> advice,
            Optional<PlayStyle> advisedStyle) {
        return Arguments.of(kind, favoursViewpoint, advice, advisedStyle);
    }

    private static AnalysisTestGaps firing(CauseKind kind, boolean favoursViewpoint) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT);
        return switch (kind) {
            case SECTOR_NUMBERS -> scenario
                    .men(Role.MIDFIELDER, forViewpoint(favoursViewpoint, 5.0, 4.0),
                            forOpponent(favoursViewpoint, 5.0, 4.0))
                    .duelsWon(Role.MIDFIELDER, forViewpoint(favoursViewpoint, 0.75, 0.5),
                            forOpponent(favoursViewpoint, 0.75, 0.5));
            case SECTOR_QUALITY -> scenario
                    .quality(Role.MIDFIELDER, forViewpoint(favoursViewpoint, 70.0, 69.0),
                            forOpponent(favoursViewpoint, 70.0, 69.0))
                    .duelsWon(Role.MIDFIELDER, forViewpoint(favoursViewpoint, 0.75, 0.5),
                            forOpponent(favoursViewpoint, 0.75, 0.5));
            case OPPONENT_STYLE -> opponentStyleScenario(scenario, favoursViewpoint);
            case COUNTER_ATTACKS -> originScenario(scenario, ChanceOrigin.COUNTER_ATTACK, favoursViewpoint);
            case SET_PIECES -> originScenario(scenario, ChanceOrigin.SET_PIECE, favoursViewpoint);
            case HEADERS_FROM_PLAY -> originScenario(scenario, ChanceOrigin.HEADER_FROM_PLAY, favoursViewpoint);
            case LUCK -> scenario
                    .goals(favoursViewpoint ? 2 : 0, favoursViewpoint ? 0 : 2)
                    .expectedGoals(forViewpoint(favoursViewpoint, 0.4, 0.6),
                            forOpponent(favoursViewpoint, 0.4, 0.6));
            case DISMISSAL, INJURY, STYLE_CHANGE -> scenario.effect(effectOnViewpoint(kind, favoursViewpoint));
        };
    }

    private static AnalysisTestGaps opponentStyleScenario(AnalysisTestGaps scenario, boolean favoursViewpoint) {
        PlayStyle favouredStyle = PlayStyle.ATTACKING;
        PlayStyle otherStyle = PlayStyle.DEFENSIVE;
        PlayStyle viewpointStyle = favoursViewpoint ? favouredStyle : otherStyle;
        PlayStyle opponentStyle = favoursViewpoint ? otherStyle : favouredStyle;
        return scenario
                .styles(viewpointStyle, opponentStyle)
                .styleAdvantage(favoursViewpoint ? 0.25 : -0.25)
                .expectedGoals(forViewpoint(favoursViewpoint, 2.0, 0.5), forOpponent(favoursViewpoint, 2.0, 0.5));
    }

    private static AnalysisTestGaps originScenario(AnalysisTestGaps scenario, ChanceOrigin origin,
            boolean favoursViewpoint) {
        return scenario
                .originExpectedGoals(origin, forViewpoint(favoursViewpoint, 1.5, 0.0),
                        forOpponent(favoursViewpoint, 1.5, 0.0))
                .originGoals(origin, favoursViewpoint ? 1 : 0, favoursViewpoint ? 0 : 1);
    }

    private static EventEffect effectOnViewpoint(CauseKind kind, boolean favoursViewpoint) {
        double after = favoursViewpoint ? 1.0 : -1.0;
        boolean isStyleChange = kind == CauseKind.STYLE_CHANGE;
        Optional<PlayStyle> previousStyle = isStyleChange ? Optional.of(PlayStyle.BALANCED) : NO_STYLE;
        Optional<PlayStyle> newStyle = isStyleChange ? Optional.of(PlayStyle.ATTACKING) : NO_STYLE;
        return new EventEffect(kind, VIEWPOINT, MINUTE, 0.0, after, MEASURED_MINUTES, MEASURED_MINUTES,
                previousStyle, newStyle);
    }

    private static double forViewpoint(boolean favoursViewpoint, double high, double low) {
        return favoursViewpoint ? high : low;
    }

    private static double forOpponent(boolean favoursViewpoint, double high, double low) {
        return favoursViewpoint ? low : high;
    }

    private List<MatchCause> select(AnalysisTestGaps scenario, MatchVerdict verdict) {
        IndicatorGaps gaps = scenario.gaps();
        MatchIndicators indicators = scenario.indicators();
        return selector.select(gaps, indicators, verdict);
    }

    private static List<String> describe(List<MatchCause> causes) {
        return causes.stream()
                .map(cause -> cause.kind() + ":" + cause.beneficiary())
                .toList();
    }

    private static List<CauseKind> kindsOf(List<MatchCause> causes) {
        return causes.stream()
                .map(MatchCause::kind)
                .toList();
    }

    private static String severityOf(CauseKind kind, List<MatchCause> causes) {
        return causes.stream()
                .filter(cause -> cause.kind() == kind)
                .map(cause -> cause.severity().name())
                .findFirst()
                .orElse("NONE");
    }

    private static MatchCause causeOf(CauseKind kind, List<MatchCause> causes) {
        return causes.stream()
                .filter(cause -> cause.kind() == kind)
                .findFirst()
                .orElseThrow(() -> new AssertionError("no cause of kind " + kind + " in " + describe(causes)));
    }

    private static List<FigureName> figureNamesOf(MatchCause cause) {
        return cause.figures().stream()
                .map(Figure::name)
                .toList();
    }

    private static double[] figureValuesOf(MatchCause cause) {
        return cause.figures().stream()
                .mapToDouble(Figure::value)
                .toArray();
    }

    private static AnalysisConfig config(double noiseMargin) {
        return config(noiseMargin, CauseSeverity.MODERATE);
    }

    private static AnalysisConfig config(double noiseMargin, CauseSeverity confirmationLevel) {
        return config(noiseMargin, confirmationLevel, 1);
    }

    private static AnalysisConfig config(double noiseMargin, CauseSeverity confirmationLevel,
            int minimumGoalsForActionCause) {
        SeverityThresholds wide = new SeverityThresholds(1.0, 2.0, 3.0);
        SeverityThresholds share = new SeverityThresholds(0.1, 0.2, 0.3);
        Map<IndicatorGap, SeverityThresholds> thresholds = new EnumMap<>(IndicatorGap.class);
        for (IndicatorGap gap : IndicatorGap.values()) {
            thresholds.put(gap, wide);
        }
        List<IndicatorGap> shares = List.of(IndicatorGap.DUELS_DEFENCE, IndicatorGap.DUELS_MIDFIELD,
                IndicatorGap.DUELS_ATTACK, IndicatorGap.POSSESSION_DEFENCE, IndicatorGap.POSSESSION_MIDFIELD,
                IndicatorGap.POSSESSION_ATTACK, IndicatorGap.STYLE_ADVANTAGE);
        for (IndicatorGap gap : shares) {
            thresholds.put(gap, share);
        }
        StyleAdvantages styleAdvantages = styleAdvantages();
        Map<Role, Integer> referenceMen = AnalysisConfig.defaults().referenceMen();
        return new AnalysisConfig(thresholds, styleAdvantages, referenceMen, noiseMargin, confirmationLevel, 15,
                5, 4, minimumGoalsForActionCause, PRIORITY);
    }

    private static StyleAdvantages styleAdvantages() {
        Map<PlayStyle, Map<PlayStyle, Double>> table = new EnumMap<>(PlayStyle.class);
        for (PlayStyle first : PlayStyle.values()) {
            Map<PlayStyle, Double> row = new EnumMap<>(PlayStyle.class);
            for (PlayStyle against : PlayStyle.values()) {
                row.put(against, 0.0);
            }
            table.put(first, row);
        }
        table.get(PlayStyle.ATTACKING).put(PlayStyle.DEFENSIVE, 0.2);
        table.get(PlayStyle.DEFENSIVE).put(PlayStyle.ATTACKING, -0.2);
        table.get(PlayStyle.COUNTER_ATTACK).put(PlayStyle.ATTACKING, 0.3);
        table.get(PlayStyle.ATTACKING).put(PlayStyle.COUNTER_ATTACK, -0.3);
        table.get(PlayStyle.PRECAUTION).put(PlayStyle.ATTACKING, 0.5);
        table.get(PlayStyle.ATTACKING).put(PlayStyle.PRECAUTION, -0.5);
        table.get(PlayStyle.DEFENSIVE).put(PlayStyle.PRECAUTION, 0.1);
        table.get(PlayStyle.PRECAUTION).put(PlayStyle.DEFENSIVE, -0.1);
        return new StyleAdvantages(table);
    }
}
