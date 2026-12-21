package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisTestGaps;
import org.tasktelemetry.matchsimulator.summary.analysis.CoachAdvice;
import org.tasktelemetry.matchsimulator.summary.analysis.Figure;
import org.tasktelemetry.matchsimulator.summary.analysis.FigureName;

class MomentFindingSelectorTest {

    private static final MatchSide VIEWPOINT = MatchSide.HOME;
    private static final MatchSide OPPONENT = MatchSide.AWAY;
    private static final String NONE = "NONE";

    private final MomentReadingConfig config = testConfig();
    private final MomentFindingSelector selector = new MomentFindingSelector(config);

    @ParameterizedTest(name = "{0}: midfield dominance {1} gives {2}")
    @CsvSource({
            "FIRST_HALF,0.125,NONE", "FIRST_HALF,0.25,NOTICE", "FIRST_HALF,0.375,NOTICE", "FIRST_HALF,0.5,CRITICAL",
            "FIRST_HALF,0.75,CRITICAL",
            "RECENT,0.25,NONE", "RECENT,0.375,NOTICE", "RECENT,0.5,NOTICE", "RECENT,0.625,NOTICE",
            "RECENT,0.75,CRITICAL"})
    void levelIsTheHighestThresholdReachedInTheScope(ReadingScope scope, double dominance, String expected) {
        AnalysisTestGaps scenario = scenario(dominance, 0.0, 0.0, 0.0);

        List<MomentFinding> findings = select(scenario, scope);

        assertEquals(expected, levelOf(MomentKind.MIDFIELD, findings));
    }

    @ParameterizedTest(name = "{0}: chances gap {1} gives {2}")
    @CsvSource({"FIRST_HALF,0.75,NONE", "FIRST_HALF,1.0,NOTICE", "FIRST_HALF,2.0,CRITICAL",
            "RECENT,0.25,NONE", "RECENT,0.5,NOTICE", "RECENT,1.0,CRITICAL"})
    void chancesUseTheExpectedGoalsGapAgainstTheThresholdsOfTheScope(ReadingScope scope, double gap,
            String expected) {
        AnalysisTestGaps scenario = scenario(0.0, 0.0, 0.0, gap);

        List<MomentFinding> findings = select(scenario, scope);

        assertEquals(expected, levelOf(MomentKind.CHANCES, findings));
    }

    @ParameterizedTest(name = "duels gap {0} and possession gap {1} give value {2}")
    @CsvSource({"0.5,0.75,0.5", "0.75,0.5,0.5", "-0.5,-0.75,0.5", "-0.75,-0.5,0.5", "0.5,-0.5,NONE",
            "-0.5,0.5,NONE", "0.5,0.0,NONE", "0.0,-0.5,NONE"})
    void zoneDominanceNeedsDuelsAndPossessionOnTheSameSide(double duelsGap, double possessionGap,
            String expectedValue) {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .duelsWon(Role.MIDFIELDER, positivePart(duelsGap), positivePart(-duelsGap))
                .possession(Role.MIDFIELDER, positivePart(possessionGap), positivePart(-possessionGap));

        List<MomentFinding> findings = select(scenario, ReadingScope.FIRST_HALF);

        assertEquals(expectedValue, valueOf(MomentKind.MIDFIELD, findings));
    }

    @Test
    void swappingTheSidesChangesOnlyTheBeneficiary() {
        AnalysisTestGaps dominating = AnalysisTestGaps.seenBy(VIEWPOINT)
                .duelsWon(Role.MIDFIELDER, 0.75, 0.25)
                .possession(Role.MIDFIELDER, 0.75, 0.25);
        AnalysisTestGaps dominated = AnalysisTestGaps.seenBy(VIEWPOINT)
                .duelsWon(Role.MIDFIELDER, 0.25, 0.75)
                .possession(Role.MIDFIELDER, 0.25, 0.75);

        MomentFinding inFavour = select(dominating, ReadingScope.FIRST_HALF).get(0);
        MomentFinding against = select(dominated, ReadingScope.FIRST_HALF).get(0);

        assertEquals(VIEWPOINT, inFavour.beneficiary());
        assertEquals(OPPONENT, against.beneficiary());
        assertEquals(inFavour.level(), against.level());
        assertEquals(inFavour.value(), against.value());
    }

    @Test
    void anAttackZoneWithoutEventsGivesNoAttackFinding() {
        AnalysisTestGaps midfieldOnly = AnalysisTestGaps.seenBy(VIEWPOINT)
                .duelsWon(Role.MIDFIELDER, 0.0, 0.75)
                .possession(Role.MIDFIELDER, 0.0, 0.75);

        List<MomentFinding> findings = select(midfieldOnly, ReadingScope.FIRST_HALF);

        assertEquals(List.of(MomentKind.MIDFIELD), kindsOf(findings));
    }

    @Test
    void findingsAgainstTheViewpointComeBeforeThoseInFavour() {
        AnalysisTestGaps scenario = scenario(0.75, -0.25, 0.0, 0.0);

        List<MomentFinding> findings = select(scenario, ReadingScope.FIRST_HALF);

        assertEquals(List.of(MomentKind.ATTACK, MomentKind.MIDFIELD), kindsOf(findings));
    }

    @Test
    void criticalFindingsComeBeforeNoticesInTheSameGroup() {
        AnalysisTestGaps scenario = scenario(-0.375, 0.0, -0.5, 0.0);

        List<MomentFinding> findings = select(scenario, ReadingScope.FIRST_HALF);

        assertEquals(List.of(MomentKind.DEFENCE, MomentKind.MIDFIELD), kindsOf(findings));
    }

    @Test
    void theLargerRatioToTheReachedThresholdComesFirst() {
        AnalysisTestGaps scenario = scenario(0.0, -0.5, -0.75, 0.0);

        List<MomentFinding> findings = select(scenario, ReadingScope.FIRST_HALF);

        assertEquals(List.of(MomentKind.DEFENCE, MomentKind.ATTACK), kindsOf(findings));
    }

    @Test
    void equalRatiosFollowTheFixedPriority() {
        AnalysisTestGaps scenario = scenario(-0.5, 0.0, -0.5, 0.0);

        List<MomentFinding> findings = select(scenario, ReadingScope.FIRST_HALF);

        assertEquals(List.of(MomentKind.MIDFIELD, MomentKind.DEFENCE), kindsOf(findings));
    }

    @Test
    void theSelectionIsNotTruncatedAndTheFindingsAgainstStayInTheFirstMaxFindings() {
        AnalysisTestGaps scenario = scenario(0.5, -0.5, 0.5, 2.0);
        int maxFindings = config.maxFindings();

        List<MomentFinding> findings = select(scenario, ReadingScope.FIRST_HALF);

        assertEquals(4, findings.size());
        assertEquals(MomentKind.ATTACK, findings.get(0).kind());
        assertTrue(kindsOf(findings.subList(0, maxFindings)).contains(MomentKind.ATTACK));
    }

    @Test
    void figuresOfASectorFindingInFavourAreTheViewpointAttackersAgainstTheOpponentDefenders() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .duelsWon(Role.FORWARD, 0.75, 0.5)
                .duelsWon(Role.DEFENDER, 0.5, 0.25)
                .possession(Role.FORWARD, 0.75, 0.5)
                .possession(Role.DEFENDER, 0.5, 0.25)
                .men(Role.FORWARD, 3.0, 2.0)
                .men(Role.DEFENDER, 4.0, 5.0);

        MomentFinding finding = findingOf(MomentKind.ATTACK, select(scenario, ReadingScope.FIRST_HALF));

        assertEquals(VIEWPOINT, finding.beneficiary());
        assertEquals(sectorFigures(0.75, 0.25, 0.75, 0.25, 3.0, 5.0), finding.figures());
    }

    @Test
    void figuresOfAnAttackFindingAgainstAreTheOpponentDefendersAgainstTheViewpointAttackers() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .duelsWon(Role.FORWARD, 0.25, 0.5)
                .duelsWon(Role.DEFENDER, 0.5, 0.75)
                .possession(Role.FORWARD, 0.25, 0.5)
                .possession(Role.DEFENDER, 0.5, 0.75)
                .men(Role.FORWARD, 3.0, 2.0)
                .men(Role.DEFENDER, 4.0, 5.0);

        MomentFinding finding = findingOf(MomentKind.ATTACK, select(scenario, ReadingScope.FIRST_HALF));

        assertEquals(OPPONENT, finding.beneficiary());
        assertEquals(sectorFigures(0.75, 0.25, 0.75, 0.25, 5.0, 3.0), finding.figures());
    }

    @Test
    void figuresOfADefenceFindingAgainstAreTheOpponentAttackersAgainstTheViewpointDefenders() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT)
                .duelsWon(Role.DEFENDER, 0.25, 0.5)
                .duelsWon(Role.FORWARD, 0.5, 0.75)
                .possession(Role.DEFENDER, 0.25, 0.5)
                .possession(Role.FORWARD, 0.5, 0.75)
                .men(Role.DEFENDER, 4.0, 5.0)
                .men(Role.FORWARD, 3.0, 2.0);

        MomentFinding finding = findingOf(MomentKind.DEFENCE, select(scenario, ReadingScope.FIRST_HALF));

        assertEquals(OPPONENT, finding.beneficiary());
        assertEquals(sectorFigures(0.75, 0.25, 0.75, 0.25, 2.0, 4.0), finding.figures());
    }

    @Test
    void figuresOfAChancesFindingAreTheExpectedGoalsOfEachSide() {
        AnalysisTestGaps scenario = AnalysisTestGaps.seenBy(VIEWPOINT).expectedGoals(0.5, 1.75);

        MomentFinding finding = findingOf(MomentKind.CHANCES, select(scenario, ReadingScope.FIRST_HALF));

        assertEquals(OPPONENT, finding.beneficiary());
        List<Figure> expected = List.of(new Figure(FigureName.XG_BENEFICIARY, 1.75),
                new Figure(FigureName.XG_OTHER, 0.5));
        assertEquals(expected, finding.figures());
    }

    @Test
    void theLeverComesFromTheConfigurationOnlyForFindingsAgainstTheViewpoint() {
        AnalysisTestGaps against = scenario(-0.5, 0.0, 0.0, 0.0);
        AnalysisTestGaps inFavour = scenario(0.5, 0.0, 0.0, 0.0);

        MomentFinding withLever = findingOf(MomentKind.MIDFIELD, select(against, ReadingScope.FIRST_HALF));
        MomentFinding withoutLever = findingOf(MomentKind.MIDFIELD, select(inFavour, ReadingScope.FIRST_HALF));

        assertEquals(Optional.of(CoachAdvice.REINFORCE_SECTOR_NUMBERS), withLever.advice());
        assertEquals(Optional.of(Role.MIDFIELDER), withLever.adviceSector());
        assertEquals(Optional.empty(), withLever.advisedStyle());
        assertFalse(withoutLever.advice().isPresent());
        assertFalse(withoutLever.adviceSector().isPresent());
        assertFalse(withoutLever.advisedStyle().isPresent());
    }

    @Test
    void aKindWithoutALeverInTheTableHasNoAdviceEvenAgainstTheViewpoint() {
        AnalysisTestGaps scenario = scenario(0.0, 0.0, -0.5, 0.0);

        MomentFinding finding = findingOf(MomentKind.DEFENCE, select(scenario, ReadingScope.FIRST_HALF));

        assertEquals(OPPONENT, finding.beneficiary());
        assertFalse(finding.advice().isPresent());
    }

    @Test
    void theStyleLeverCarriesTheAdvisedStyle() {
        AnalysisTestGaps scenario = scenario(0.0, -0.5, 0.0, 0.0);

        MomentFinding finding = findingOf(MomentKind.ATTACK, select(scenario, ReadingScope.FIRST_HALF));

        assertEquals(Optional.of(CoachAdvice.CHANGE_STYLE), finding.advice());
        assertEquals(Optional.of(PlayStyle.POSSESSION), finding.advisedStyle());
        assertFalse(finding.adviceSector().isPresent());
    }

    private List<MomentFinding> select(AnalysisTestGaps scenario, ReadingScope scope) {
        return selector.select(scenario.gaps(), scenario.indicators(), scope);
    }

    private static AnalysisTestGaps scenario(double midfield, double attack, double defence, double chances) {
        return AnalysisTestGaps.seenBy(VIEWPOINT)
                .duelsWon(Role.MIDFIELDER, positivePart(midfield), positivePart(-midfield))
                .possession(Role.MIDFIELDER, positivePart(midfield), positivePart(-midfield))
                .duelsWon(Role.FORWARD, positivePart(attack), positivePart(-defence))
                .possession(Role.FORWARD, positivePart(attack), positivePart(-defence))
                .duelsWon(Role.DEFENDER, positivePart(defence), positivePart(-attack))
                .possession(Role.DEFENDER, positivePart(defence), positivePart(-attack))
                .expectedGoals(positivePart(chances), positivePart(-chances));
    }

    private static double positivePart(double value) {
        return Math.max(value, 0.0);
    }

    private static List<Figure> sectorFigures(double beneficiaryDuels, double otherDuels,
            double beneficiaryPossession, double otherPossession, double beneficiaryMen, double otherMen) {
        return List.of(new Figure(FigureName.DUELS_WON_BENEFICIARY, beneficiaryDuels),
                new Figure(FigureName.DUELS_WON_OTHER, otherDuels),
                new Figure(FigureName.POSSESSION_BENEFICIARY, beneficiaryPossession),
                new Figure(FigureName.POSSESSION_OTHER, otherPossession),
                new Figure(FigureName.MEN_BENEFICIARY, beneficiaryMen),
                new Figure(FigureName.MEN_OTHER, otherMen));
    }

    private static List<MomentKind> kindsOf(List<MomentFinding> findings) {
        return findings.stream()
                .map(MomentFinding::kind)
                .toList();
    }

    private static MomentFinding findingOf(MomentKind kind, List<MomentFinding> findings) {
        return findings.stream()
                .filter(finding -> finding.kind() == kind)
                .findFirst()
                .orElseThrow();
    }

    private static String levelOf(MomentKind kind, List<MomentFinding> findings) {
        return findings.stream()
                .filter(finding -> finding.kind() == kind)
                .map(finding -> finding.level().name())
                .findFirst()
                .orElse(NONE);
    }

    private static String valueOf(MomentKind kind, List<MomentFinding> findings) {
        return findings.stream()
                .filter(finding -> finding.kind() == kind)
                .map(finding -> String.valueOf(finding.value()))
                .findFirst()
                .orElse(NONE);
    }

    private static MomentReadingConfig testConfig() {
        MomentThresholds sectorFirstHalf = new MomentThresholds(0.25, 0.5);
        MomentThresholds sectorRecent = new MomentThresholds(0.375, 0.75);
        KindThresholds sectorThresholds = new KindThresholds(sectorFirstHalf, sectorRecent);
        MomentThresholds chancesFirstHalf = new MomentThresholds(1.0, 2.0);
        MomentThresholds chancesRecent = new MomentThresholds(0.5, 1.0);
        KindThresholds chancesThresholds = new KindThresholds(chancesFirstHalf, chancesRecent);
        Map<MomentKind, KindThresholds> thresholds = new EnumMap<>(MomentKind.class);
        thresholds.put(MomentKind.MIDFIELD, sectorThresholds);
        thresholds.put(MomentKind.ATTACK, sectorThresholds);
        thresholds.put(MomentKind.DEFENCE, sectorThresholds);
        thresholds.put(MomentKind.CHANCES, chancesThresholds);
        Map<MomentKind, Integer> quietMinutes = new EnumMap<>(MomentKind.class);
        for (MomentKind kind : MomentKind.values()) {
            quietMinutes.put(kind, 15);
        }
        List<MomentKind> priority = List.of(MomentKind.MIDFIELD, MomentKind.ATTACK, MomentKind.DEFENCE,
                MomentKind.CHANCES);
        return new MomentReadingConfig(15, 15, 5, 3, thresholds, quietMinutes, testLevers(), priority);
    }

    private static Map<MomentKind, MomentLever> testLevers() {
        Optional<PlayStyle> noStyle = Optional.empty();
        Optional<Role> noSector = Optional.empty();
        Optional<Role> midfieldSector = Optional.of(Role.MIDFIELDER);
        Optional<PlayStyle> possessionStyle = Optional.of(PlayStyle.POSSESSION);
        Optional<PlayStyle> defensiveStyle = Optional.of(PlayStyle.DEFENSIVE);
        MomentLever midfieldLever = new MomentLever(CoachAdvice.REINFORCE_SECTOR_NUMBERS, midfieldSector, noStyle);
        MomentLever attackLever = new MomentLever(CoachAdvice.CHANGE_STYLE, noSector, possessionStyle);
        MomentLever chancesLever = new MomentLever(CoachAdvice.CHANGE_STYLE, noSector, defensiveStyle);
        Map<MomentKind, MomentLever> levers = new EnumMap<>(MomentKind.class);
        levers.put(MomentKind.MIDFIELD, midfieldLever);
        levers.put(MomentKind.ATTACK, attackLever);
        levers.put(MomentKind.CHANCES, chancesLever);
        return levers;
    }
}
