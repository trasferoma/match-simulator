package org.tasktelemetry.matchsimulator.narration.topview;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.AgentMatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.agents.AgentEngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Team;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.narration.MatchSetups;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.TeamNames;
import org.tasktelemetry.matchsimulator.narration.UserInjuryMarker;
import org.tasktelemetry.matchsimulator.narration.field.FullMatchView;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

public final class LiveTopViewMatch {

    private final AgentMatchEngine engine;
    private final TopViewNarrator.Wording wording;
    private final TopViewNarrator.Pauses pauses;
    private final MatchSummaryCalculator summaryCalculator;

    public LiveTopViewMatch(AgentMatchEngine engine, TopViewNarrator.Wording wording,
            TopViewNarrator.Pauses pauses, MatchSummaryCalculator summaryCalculator) {
        this.engine = Objects.requireNonNull(engine, "engine must not be null");
        this.wording = Objects.requireNonNull(wording, "wording must not be null");
        this.pauses = Objects.requireNonNull(pauses, "pauses must not be null");
        this.summaryCalculator = Objects.requireNonNull(summaryCalculator, "summary calculator must not be null");
    }

    public static LiveTopViewMatch standard(HighlightsConfig config) {
        EngineConfig engineConfig = EngineConfig.defaults();
        AgentEngineConfig agentConfig = AgentEngineConfig.defaults();
        AgentMatchEngine engine = new AgentMatchEngine(engineConfig, agentConfig);
        Narrator narrator = Narrator.italian();
        UserMessages messages = UserMessages.italian();
        PitchDrawing pitchDrawing = new PitchDrawing(messages);
        TopViewNarrator.Wording wording = new TopViewNarrator.Wording(narrator, pitchDrawing);
        Duration afterGoalPause = config.topViewAfterGoalPause();
        Duration userInjuryPause = config.userInjuryPause();
        Duration shootoutStepPause = config.eventLinePause();
        TopViewNarrator.Pauses pauses = new TopViewNarrator.Pauses(afterGoalPause, userInjuryPause, shootoutStepPause);
        MatchSummaryCalculator summaryCalculator = MatchSummaryCalculator.withAnalysis();
        return new LiveTopViewMatch(engine, wording, pauses, summaryCalculator);
    }

    public TopViewNarrator createView(PreparedMatch match, TopViewListener listener) {
        Optional<MatchSide> noUserSide = Optional.empty();
        return createView(match, listener, noUserSide);
    }

    public TopViewNarrator createView(PreparedMatch match, TopViewListener listener, Optional<MatchSide> userSide) {
        UserMessages messages = UserMessages.italian();
        UserInjuryMarker injuryMarker = new UserInjuryMarker(userSide, messages);
        TeamNames teamNames = match.names();
        MatchSetups openingSetups = match.openingSetups();
        FullMatchView.Opening opening = new FullMatchView.Opening(teamNames, openingSetups);
        return new TopViewNarrator(wording, opening, pauses, listener, injuryMarker);
    }

    public MatchSummary play(PreparedMatch match, long seed, TopViewListener listener,
            Optional<MatchSide> userSide) {
        TopViewNarrator view = createView(match, listener, userSide);
        return play(match, seed, view);
    }

    public MatchSummary play(PreparedMatch match, long seed, TopViewNarrator view) {
        LiveMatch liveMatch = watchedLiveMatch(view);
        List<MatchEvent> events = liveMatch.play(match, seed, view);
        Team home = match.home();
        Team away = match.away();
        return summaryCalculator.summarize(events, home, away);
    }

    public MatchSummary playKnockout(PreparedMatch match, long seed, TopViewNarrator view) {
        LiveMatch liveMatch = watchedLiveMatch(view);
        List<MatchEvent> events = liveMatch.playKnockout(match, seed, view);
        Team home = match.home();
        Team away = match.away();
        return summaryCalculator.summarizeKnockout(events, home, away);
    }

    private LiveMatch watchedLiveMatch(TopViewNarrator view) {
        AgentMatchEngine watchedEngine = engine.watchedBy(view);
        return new LiveMatch(watchedEngine);
    }
}
