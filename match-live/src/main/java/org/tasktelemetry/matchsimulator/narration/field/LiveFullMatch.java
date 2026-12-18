package org.tasktelemetry.matchsimulator.narration.field;

import java.time.Duration;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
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
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

public final class LiveFullMatch {

    private final LiveMatch liveMatch;
    private final FullMatchView.Wording wording;
    private final FieldChoreographer choreographer;
    private final FullMatchView.Pace pace;
    private final MatchSummaryCalculator summaryCalculator;

    public LiveFullMatch(LiveMatch liveMatch, FullMatchView.Wording wording, FieldChoreographer choreographer,
            FullMatchView.Pace pace, MatchSummaryCalculator summaryCalculator) {
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.wording = Objects.requireNonNull(wording, "wording must not be null");
        this.choreographer = Objects.requireNonNull(choreographer, "choreographer must not be null");
        this.pace = Objects.requireNonNull(pace, "pace must not be null");
        this.summaryCalculator = Objects.requireNonNull(summaryCalculator, "summary calculator must not be null");
    }

    public static LiveFullMatch standard(HighlightsConfig config) {
        EngineConfig engineConfig = EngineConfig.defaults();
        MatchEngine engine = new MatchEngine(engineConfig);
        LiveMatch liveMatch = new LiveMatch(engine);
        Narrator narrator = Narrator.italian();
        UserMessages messages = UserMessages.italian();
        PitchDrawing pitchDrawing = new PitchDrawing(messages);
        PossessionWording possessionWording = PossessionWording.italian();
        FullMatchView.Wording wording = new FullMatchView.Wording(narrator, pitchDrawing, possessionWording);
        ChoreographyConfig choreographyConfig = ChoreographyConfig.defaults();
        FieldChoreographer choreographer = new FieldChoreographer(choreographyConfig);
        FieldPace fieldPace = FieldPace.defaults();
        Duration afterGoalPause = config.afterGoalPause();
        Duration userInjuryPause = config.userInjuryPause();
        Duration setPiecePause = config.setPiecePause();
        Duration shootoutStepPause = config.eventLinePause();
        FullMatchView.Pace pace = new FullMatchView.Pace(fieldPace, afterGoalPause, userInjuryPause, setPiecePause,
                shootoutStepPause);
        MatchSummaryCalculator summaryCalculator = MatchSummaryCalculator.withAnalysis();
        return new LiveFullMatch(liveMatch, wording, choreographer, pace, summaryCalculator);
    }

    public FullMatchView createView(PreparedMatch match, FullMatchListener listener) {
        Optional<MatchSide> noUserSide = Optional.empty();
        return createView(match, listener, noUserSide);
    }

    public FullMatchView createView(PreparedMatch match, FullMatchListener listener, Optional<MatchSide> userSide) {
        UserMessages messages = UserMessages.italian();
        UserInjuryMarker injuryMarker = new UserInjuryMarker(userSide, messages);
        TeamNames teamNames = match.names();
        MatchSetups openingSetups = match.openingSetups();
        FullMatchView.Opening opening = new FullMatchView.Opening(teamNames, openingSetups);
        Function<List<MatchEvent>, List<PitchScene>> scenesOf = events -> findScenesOf(match, events);
        SetPiecePreparer preparer = (events, scenes) -> findPreparationsOf(match, events, scenes);
        return new FullMatchView(wording, opening, scenesOf, pace, listener, injuryMarker, preparer);
    }

    public MatchSummary play(PreparedMatch match, long seed, FullMatchView view) {
        List<MatchEvent> events = liveMatch.play(match, seed, view);
        return summaryCalculator.summarize(events, match.home(), match.away());
    }

    public MatchSummary playKnockout(PreparedMatch match, long seed, FullMatchView view) {
        List<MatchEvent> events = liveMatch.playKnockout(match, seed, view);
        return summaryCalculator.summarizeKnockout(events, match.home(), match.away());
    }

    private List<PitchScene> findScenesOf(PreparedMatch match, List<MatchEvent> events) {
        Team home = match.home();
        Team away = match.away();
        return choreographer.scenesOf(home, away, events);
    }

    private SetPiecePreparations findPreparationsOf(PreparedMatch match, List<MatchEvent> events,
            List<PitchScene> scenes) {
        Team home = match.home();
        Team away = match.away();
        return choreographer.preparationsOf(home, away, events, scenes);
    }
}
