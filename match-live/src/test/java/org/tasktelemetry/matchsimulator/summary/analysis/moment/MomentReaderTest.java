package org.tasktelemetry.matchsimulator.summary.analysis.moment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisConfig;
import org.tasktelemetry.matchsimulator.summary.analysis.AnalysisTestEvents;

class MomentReaderTest {

    private static final double TOLERANCE = 1e-9;
    private static final int DUEL_SECONDS = 10;
    private static final int FIFTEEN_MINUTES_SECONDS = 900;

    private final Team home = AnalysisTestEvents.team("H", PlayStyle.BALANCED);
    private final Team away = AnalysisTestEvents.team("A", PlayStyle.BALANCED);
    private final MomentReadingConfig config = testConfig();
    private final MomentReader reader = new MomentReader(home, away, AnalysisConfig.defaults(), config);

    @Test
    void theFirstHalfReadingStopsAtTheFirstWhistleAndIgnoresWhatHappensAfterIt() {
        AnalysisTestEvents firstHalf = new AnalysisTestEvents();
        midfieldDuels(firstHalf, 40, 0);
        AnalysisTestEvents secondHalf = new AnalysisTestEvents().during(MatchPeriod.SECOND_HALF);
        midfieldDuels(secondHalf, 0, 40);
        List<MatchEvent> events = firstHalfWhistleAndThen(firstHalf.list(), secondHalf.list());

        MomentReading reading = reader.read(events, MatchSide.HOME, ReadingScope.FIRST_HALF);

        assertThat(reading.allFindings()).singleElement().satisfies(finding -> {
            assertThat(finding.kind()).isEqualTo(MomentKind.MIDFIELD);
            assertThat(finding.beneficiary()).isEqualTo(MatchSide.AWAY);
        });
        assertThat(reading.coveredMinutes()).isEqualTo(6);
        assertThat(reading.playedMinutes()).isEqualTo(13);
        assertThat(reading.tooEarly()).isFalse();
    }

    @ParameterizedTest(name = "{0} reading of a 0.45 midfield dominance is {1}")
    @CsvSource({"FIRST_HALF,CRITICAL", "RECENT,NOTICE"})
    void eachScopeJudgesTheSameFiguresWithItsOwnThresholds(ReadingScope scope, MomentLevel expectedLevel) {
        AnalysisTestEvents played = new AnalysisTestEvents().elapse(FIFTEEN_MINUTES_SECONDS);
        midfieldDuels(played, 29, 11);
        List<MatchEvent> events = firstHalfWhistleAndThen(played.list(), List.of());

        MomentReading reading = reader.read(events, MatchSide.HOME, scope);

        assertThat(reading.allFindings()).singleElement().satisfies(finding -> {
            assertThat(finding.kind()).isEqualTo(MomentKind.MIDFIELD);
            assertThat(finding.level()).isEqualTo(expectedLevel);
            assertThat(finding.value()).isCloseTo(0.45, within(TOLERANCE));
        });
    }

    @ParameterizedTest(name = "{0} seconds before the dominance: too early {1}")
    @CsvSource({"440,true", "500,false"})
    void theRecentReadingNeedsTheMinimumPlayedMinutes(int secondsBeforeTheDominance, boolean isTooEarly) {
        AnalysisTestEvents played = new AnalysisTestEvents().elapse(secondsBeforeTheDominance);
        midfieldDuels(played, 40, 0);

        MomentReading reading = reader.read(played.list(), MatchSide.HOME, ReadingScope.RECENT);

        assertThat(reading.tooEarly()).isEqualTo(isTooEarly);
        assertThat(reading.allFindings().isEmpty()).isEqualTo(isTooEarly);
    }

    @ParameterizedTest(name = "{0} reading of a match without events: too early {1}")
    @CsvSource({"FIRST_HALF,false", "RECENT,true"})
    void aMatchWithoutEventsGivesANeutralReading(ReadingScope scope, boolean isTooEarly) {
        MomentReading reading = reader.read(List.of(), MatchSide.HOME, scope);

        assertThat(reading.findings()).isEmpty();
        assertThat(reading.allFindings()).isEmpty();
        assertThat(reading.tooEarly()).isEqualTo(isTooEarly);
    }

    @Test
    void onlyTheShownFindingsAreTruncatedAndAllFindingsKeepsEverythingInTheSameOrder() {
        List<MatchEvent> events = awayDominatesEverywhereAfterFifteenMinutes();

        MomentReading reading = reader.read(events, MatchSide.HOME, ReadingScope.RECENT);

        assertThat(reading.allFindings()).hasSize(MomentKind.values().length);
        assertThat(reading.findings()).hasSize(config.maxFindings());
        assertThat(reading.findings()).isEqualTo(reading.allFindings().subList(0, config.maxFindings()));
    }

    @Test
    void theSameEventsGiveTheSameReading() {
        List<MatchEvent> events = awayDominatesEverywhereAfterFifteenMinutes();

        MomentReading first = reader.read(events, MatchSide.HOME, ReadingScope.RECENT);
        MomentReading second = reader.read(events, MatchSide.HOME, ReadingScope.RECENT);

        assertThat(second).isEqualTo(first);
    }

    @ParameterizedTest(name = "viewpoint {0}: possession {1}, own xG {2}, opponent xG {3}")
    @CsvSource({"HOME,0.0,0.0,1.5", "AWAY,1.0,1.5,0.0"})
    void baseFiguresAreSeenFromTheViewpoint(MatchSide viewpoint, double possession, double ownExpectedGoals,
            double opponentExpectedGoals) {
        List<MatchEvent> events = awayDominatesEverywhereAfterFifteenMinutes();

        MomentBaseFigures figures = reader.read(events, viewpoint, ReadingScope.RECENT).baseFigures();

        assertThat(figures.possessionShare()).isCloseTo(possession, within(TOLERANCE));
        assertThat(figures.expectedGoals()).isCloseTo(ownExpectedGoals, within(TOLERANCE));
        assertThat(figures.opponentExpectedGoals()).isCloseTo(opponentExpectedGoals, within(TOLERANCE));
    }

    static MomentReadingConfig testConfig() {
        MomentThresholds firstHalf = new MomentThresholds(0.2, 0.4);
        MomentThresholds recent = new MomentThresholds(0.3, 0.5);
        KindThresholds kindThresholds = new KindThresholds(firstHalf, recent);
        Map<MomentKind, KindThresholds> thresholds = new EnumMap<>(MomentKind.class);
        Map<MomentKind, Integer> quietMinutes = new EnumMap<>(MomentKind.class);
        for (MomentKind kind : MomentKind.values()) {
            thresholds.put(kind, kindThresholds);
            quietMinutes.put(kind, 15);
        }
        List<MomentKind> priority = List.of(MomentKind.MIDFIELD, MomentKind.ATTACK, MomentKind.DEFENCE,
                MomentKind.CHANCES);
        Map<MomentKind, MomentLever> noLevers = Map.of();
        return new MomentReadingConfig(15, 15, 5, 3, thresholds, quietMinutes, noLevers, priority);
    }

    static MatchEvent marker(EventType type, MatchPeriod period) {
        MatchTime time = new MatchTime(period, 0);
        BallPosition ball = new BallPosition(MatchSide.HOME, ZoneRole.MIDFIELD);
        Participants nobody = Participants.nobody();
        EventDetail none = EventDetail.none();
        return new MatchEvent(1, time, type, MatchSide.HOME, ZoneRole.MIDFIELD, ball, PlayPhase.BUILD_UP, nobody,
                0, none);
    }

    private static AnalysisTestEvents midfieldDuels(AnalysisTestEvents events, int awayWins, int homeWins) {
        for (int won = 0; won < awayWins; won++) {
            events.duel(EventType.PASS_COMPLETED, MatchSide.AWAY, ZoneRole.MIDFIELD, DUEL_SECONDS);
        }
        for (int won = 0; won < homeWins; won++) {
            events.duel(EventType.PASS_COMPLETED, MatchSide.HOME, ZoneRole.MIDFIELD, DUEL_SECONDS);
        }
        return events;
    }

    private static List<MatchEvent> awayDominatesEverywhereAfterFifteenMinutes() {
        AnalysisTestEvents played = new AnalysisTestEvents().elapse(FIFTEEN_MINUTES_SECONDS);
        played.duel(EventType.PASS_COMPLETED, MatchSide.AWAY, ZoneRole.MIDFIELD, DUEL_SECONDS);
        played.duel(EventType.PASS_COMPLETED, MatchSide.AWAY, ZoneRole.DEFENCE, DUEL_SECONDS);
        played.duel(EventType.PASS_COMPLETED, MatchSide.AWAY, ZoneRole.ATTACKING_THIRD, DUEL_SECONDS);
        for (int shot = 0; shot < 3; shot++) {
            played.shot(MatchSide.AWAY, 0.5);
        }
        return played.list();
    }

    private static List<MatchEvent> firstHalfWhistleAndThen(List<MatchEvent> firstHalf,
            List<MatchEvent> afterTheWhistle) {
        List<MatchEvent> events = new ArrayList<>(firstHalf);
        MatchEvent whistle = marker(EventType.FIRST_HALF_END, MatchPeriod.FIRST_HALF);
        events.add(whistle);
        events.addAll(afterTheWhistle);
        return events;
    }
}
