package org.tasktelemetry.matchsimulator.narration.quick;

import java.util.List;
import java.util.Objects;
import java.util.function.BooleanSupplier;

import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.SimulationEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.narration.MatchSetups;
import org.tasktelemetry.matchsimulator.narration.NarratedEventFilter;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.TeamNames;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

public final class LiveQuickMatch {

    private final LiveMatch liveMatch;
    private final QuickMatchView.Wording wording;
    private final QuickStopConfig config;
    private final MatchSummaryCalculator summaryCalculator;

    public LiveQuickMatch(LiveMatch liveMatch, QuickMatchView.Wording wording, QuickStopConfig config,
            MatchSummaryCalculator summaryCalculator) {
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.wording = Objects.requireNonNull(wording, "wording must not be null");
        this.config = Objects.requireNonNull(config, "config must not be null");
        this.summaryCalculator = Objects.requireNonNull(summaryCalculator, "summary calculator must not be null");
    }

    public static LiveQuickMatch standard() {
        EngineConfig engineConfig = EngineConfig.defaults();
        MatchEngine engine = new MatchEngine(engineConfig);
        return standard(engine);
    }

    public static LiveQuickMatch standard(SimulationEngine engine) {
        LiveMatch liveMatch = new LiveMatch(engine);
        Narrator narrator = Narrator.italian();
        UserMessages messages = UserMessages.italian();
        PitchDrawing pitchDrawing = new PitchDrawing(messages);
        NarratedEventFilter eventFilter = new NarratedEventFilter();
        QuickMatchView.Wording wording = new QuickMatchView.Wording(narrator, pitchDrawing, eventFilter, messages);
        QuickStopConfig config = QuickStopConfig.defaults();
        MatchSummaryCalculator summaryCalculator = MatchSummaryCalculator.withAnalysis();
        return new LiveQuickMatch(liveMatch, wording, config, summaryCalculator);
    }

    public QuickMatchView createView(PreparedMatch match, MatchSide userSide, BooleanSupplier dugoutPending,
            QuickStopListener listener) {
        return createView(match, userSide, dugoutPending, false, listener);
    }

    public QuickMatchView createView(PreparedMatch match, MatchSide userSide, BooleanSupplier dugoutPending,
            boolean dugoutOpensAtHalfTime, QuickStopListener listener) {
        TeamNames teamNames = match.names();
        MatchSetups openingSetups = match.openingSetups();
        QuickMatchView.Opening opening = new QuickMatchView.Opening(teamNames, openingSetups);
        QuickStopDetector detector = new QuickStopDetector(config, userSide);
        return new QuickMatchView(wording, opening, detector, dugoutPending, dugoutOpensAtHalfTime, listener);
    }

    public MatchSummary play(PreparedMatch match, long seed, QuickMatchView view) {
        List<MatchEvent> events = liveMatch.play(match, seed, view);
        Team home = match.home();
        Team away = match.away();
        return summaryCalculator.summarize(events, home, away);
    }

    public MatchSummary playKnockout(PreparedMatch match, long seed, QuickMatchView view) {
        List<MatchEvent> events = liveMatch.playKnockout(match, seed, view);
        Team home = match.home();
        Team away = match.away();
        return summaryCalculator.summarizeKnockout(events, home, away);
    }
}
