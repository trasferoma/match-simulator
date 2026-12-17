package org.tasktelemetry.matchsimulator.summary.analysis;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.BallPosition;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.event.Participants;
import org.tasktelemetry.matchsimulator.engine.pitch.ZoneRole;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.state.PlayPhase;
import org.tasktelemetry.matchsimulator.engine.state.Score;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.live.SilentObserver;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

class MatchAnalysisCalculatorTest {

    private final LiveMatch liveMatch = new LiveMatch(new MatchEngine(EngineConfig.defaults()));
    private final Team home = AnalysisTestEvents.team("H", PlayStyle.BALANCED);
    private final Team away = AnalysisTestEvents.team("A", PlayStyle.BALANCED);

    @ParameterizedTest
    @ValueSource(longs = {42, 7, 99})
    void aPlayedMatchHasTheAnalysisConsistentWithItsScore(long seed) {
        PreparedMatch match = freshMatch();
        List<MatchEvent> events = liveMatch.play(match, seed, new SilentObserver());

        MatchSummary summary = MatchSummaryCalculator.withAnalysis().summarize(events, match.home(), match.away());

        MatchAnalysis analysis = summary.analysis().orElseThrow();
        Score score = summary.fieldScore();
        assertThat(analysis.fieldScore()).isEqualTo(score);
        assertThat(analysis.home().verdict()).isEqualTo(expectedVerdict(score.home(), score.away()));
        assertThat(analysis.away().verdict()).isEqualTo(expectedVerdict(score.away(), score.home()));
        assertThat(analysis.decidedByShootout()).isFalse();
        assertThat(analysis.baseFigures().homeShots()).isEqualTo(summary.home().shots());
    }

    @Test
    void aSummaryWithoutAnalysisIsTheSameAsOneWithAnalysisExceptForTheAnalysis() {
        PreparedMatch match = freshMatch();
        List<MatchEvent> events = liveMatch.play(match, ReferenceChronicle.SEED, new SilentObserver());

        MatchSummary plain = new MatchSummaryCalculator().summarize(events, match.home(), match.away());
        MatchSummary analysed = MatchSummaryCalculator.withAnalysis().summarize(events, match.home(), match.away());

        assertThat(plain.analysis()).isEmpty();
        assertThat(analysed.analysis()).isPresent();
        MatchAnalysis analysis = analysed.analysis().orElseThrow();
        assertThat(analysed).isEqualTo(plain.withAnalysis(analysis));
    }

    @Test
    void analysingTheSameMatchTwiceGivesTheSameAnalysis() {
        PreparedMatch match = freshMatch();
        List<MatchEvent> events = liveMatch.play(match, ReferenceChronicle.SEED, new SilentObserver());
        MatchSummaryCalculator calculator = MatchSummaryCalculator.withAnalysis();

        MatchAnalysis first = calculator.summarize(events, match.home(), match.away()).analysis().orElseThrow();
        MatchAnalysis second = calculator.summarize(events, match.home(), match.away()).analysis().orElseThrow();

        assertThat(second).isEqualTo(first);
    }

    @Test
    void aKnockoutMatchDecidedByAShootoutIsMarkedAndKeepsTheFieldScore() {
        long seed = findSeedOfAKnockoutDecidedByAShootout();
        PreparedMatch match = freshMatch();
        List<MatchEvent> events = liveMatch.playKnockout(match, seed, new SilentObserver());

        MatchSummary summary = MatchSummaryCalculator.withAnalysis()
                .summarizeKnockout(events, match.home(), match.away());

        MatchAnalysis analysis = summary.analysis().orElseThrow();
        assertThat(analysis.decidedByShootout()).isTrue();
        assertThat(analysis.home().verdict()).isEqualTo(MatchVerdict.DRAW);
        assertThat(analysis.away().verdict()).isEqualTo(MatchVerdict.DRAW);
    }

    @Test
    void aMatchWithVeryFewEventsHasNeutralAnalysisWithoutCauses() {
        List<MatchEvent> events = new AnalysisTestEvents().possession(MatchSide.HOME, ZoneRole.MIDFIELD, 30).list();

        MatchAnalysis analysis = analysisOf(events);

        assertThat(analysis.fieldScore()).isEqualTo(Score.goalless());
        assertThat(analysis.home()).isEqualTo(new SideAnalysis(MatchVerdict.DRAW, List.of()));
        assertThat(analysis.away()).isEqualTo(new SideAnalysis(MatchVerdict.DRAW, List.of()));
    }

    @Test
    void aSuspendedMatchIsAnalysedAndTheShootoutFlagIsOff() {
        List<MatchEvent> events = new ArrayList<>(
                new AnalysisTestEvents().possession(MatchSide.HOME, ZoneRole.MIDFIELD, 30).list());
        events.add(suspensionEvent(events.size() + 1));

        MatchAnalysis analysis = analysisOf(events);

        assertThat(analysis.decidedByShootout()).isFalse();
        assertThat(analysis.home().causes()).isEmpty();
        assertThat(analysis.away().causes()).isEmpty();
    }

    private MatchAnalysis analysisOf(List<MatchEvent> events) {
        return MatchSummaryCalculator.withAnalysis().summarize(events, home, away).analysis().orElseThrow();
    }

    private MatchEvent suspensionEvent(int order) {
        MatchTime time = new MatchTime(MatchPeriod.FIRST_HALF, 100);
        BallPosition ball = new BallPosition(MatchSide.AWAY, ZoneRole.MIDFIELD);
        EventDetail detail = EventDetail.suspension(MatchSide.AWAY, Score.goalless(), new Score(0, 3));
        return new MatchEvent(order, time, EventType.MATCH_SUSPENDED, MatchSide.AWAY, ZoneRole.MIDFIELD, ball,
                PlayPhase.BUILD_UP, Participants.nobody(), 0, detail);
    }

    private MatchVerdict expectedVerdict(int goalsFor, int goalsAgainst) {
        if (goalsFor > goalsAgainst) {
            return MatchVerdict.WIN;
        }
        if (goalsFor < goalsAgainst) {
            return MatchVerdict.LOSS;
        }
        return MatchVerdict.DRAW;
    }

    private PreparedMatch freshMatch() {
        return ReferenceChronicle.prepare(ReferenceChronicle.homeTeamFile(), ReferenceChronicle.awayTeamFile());
    }

    private long findSeedOfAKnockoutDecidedByAShootout() {
        for (long seed = 1; seed < 601; seed++) {
            List<MatchEvent> events = liveMatch.playKnockout(freshMatch(), seed, new SilentObserver());
            boolean hasShootout = events.stream().anyMatch(event -> event.type().isShootout());
            if (hasShootout) {
                return seed;
            }
        }
        throw new AssertionError("no knockout match decided by a shootout in 600 seeds");
    }
}
