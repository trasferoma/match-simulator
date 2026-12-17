package org.tasktelemetry.matchsimulator.narration.highlights;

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
import org.tasktelemetry.matchsimulator.narration.NarratedEventFilter;
import org.tasktelemetry.matchsimulator.narration.TeamNames;
import org.tasktelemetry.matchsimulator.narration.UserInjuryMarker;
import org.tasktelemetry.matchsimulator.narration.field.ChoreographyConfig;
import org.tasktelemetry.matchsimulator.narration.field.FieldChoreographer;
import org.tasktelemetry.matchsimulator.narration.field.PitchScene;
import org.tasktelemetry.matchsimulator.narration.field.SetPiecePreparations;
import org.tasktelemetry.matchsimulator.narration.field.SetPiecePreparer;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

public final class LiveHighlightsMatch {

    private final LiveMatch liveMatch;
    private final HighlightsSelector selector;
    private final HighlightsNarrator narrator;
    private final MatchSummaryCalculator summaryCalculator;
    private final FieldChoreographer choreographer;

    public LiveHighlightsMatch(LiveMatch liveMatch, HighlightsSelector selector, HighlightsNarrator narrator,
            MatchSummaryCalculator summaryCalculator, FieldChoreographer choreographer) {
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.selector = Objects.requireNonNull(selector, "selector must not be null");
        this.narrator = Objects.requireNonNull(narrator, "narrator must not be null");
        this.summaryCalculator = Objects.requireNonNull(summaryCalculator, "summary calculator must not be null");
        this.choreographer = Objects.requireNonNull(choreographer, "choreographer must not be null");
    }

    public static LiveHighlightsMatch standard(HighlightsConfig config) {
        LiveMatch liveMatch = newLiveMatch();
        return standard(config, liveMatch);
    }

    public static LiveHighlightsMatch standard(HighlightsConfig config, LiveMatch liveMatch) {
        NarratedEventFilter eventFilter = new NarratedEventFilter();
        HighlightsSelector selector = new HighlightsSelector(config, eventFilter);
        return assemble(liveMatch, selector);
    }

    public static LiveHighlightsMatch standardWithReplays(HighlightsConfig config) {
        LiveMatch liveMatch = newLiveMatch();
        return standardWithReplays(config, liveMatch);
    }

    public static LiveHighlightsMatch standardWithReplays(HighlightsConfig config, LiveMatch liveMatch) {
        NarratedEventFilter eventFilter = new NarratedEventFilter();
        HighlightsSelector selector = HighlightsSelector.withReplays(config, eventFilter);
        return assemble(liveMatch, selector);
    }

    private static LiveMatch newLiveMatch() {
        MatchEngine engine = new MatchEngine(EngineConfig.defaults());
        return new LiveMatch(engine);
    }

    private static LiveHighlightsMatch assemble(LiveMatch liveMatch, HighlightsSelector selector) {
        HighlightsNarrator narrator = HighlightsNarrator.italian();
        MatchSummaryCalculator summaryCalculator = MatchSummaryCalculator.withAnalysis();
        ChoreographyConfig choreographyConfig = ChoreographyConfig.defaults();
        FieldChoreographer choreographer = new FieldChoreographer(choreographyConfig);
        return new LiveHighlightsMatch(liveMatch, selector, narrator, summaryCalculator, choreographer);
    }

    public LiveHighlights createLiveHighlights(PreparedMatch match, HighlightsListener listener) {
        Optional<MatchSide> noUserSide = Optional.empty();
        return createLiveHighlights(match, listener, noUserSide);
    }

    public LiveHighlights createLiveHighlights(PreparedMatch match, HighlightsListener listener,
            Optional<MatchSide> userSide) {
        UserInjuryMarker injuryMarker = injuryMarkerFor(userSide);
        TeamNames teamNames = match.names();
        MatchSetups openingSetups = match.openingSetups();
        Function<List<MatchEvent>, List<PitchScene>> scenesOf = events -> findScenesOf(match, events);
        SetPiecePreparer preparer = (events, scenes) -> findPreparationsOf(match, events, scenes);
        return new LiveHighlights(selector, narrator, teamNames, openingSetups, listener, scenesOf, injuryMarker,
                preparer);
    }

    private UserInjuryMarker injuryMarkerFor(Optional<MatchSide> userSide) {
        Objects.requireNonNull(userSide, "user side must not be null");
        if (userSide.isEmpty()) {
            return HighlightsNarrator.NO_USER_INJURY;
        }
        UserMessages messages = UserMessages.italian();
        return new UserInjuryMarker(userSide, messages);
    }

    public MatchSummary play(PreparedMatch match, long seed, LiveHighlights liveHighlights) {
        List<MatchEvent> events = liveMatch.play(match, seed, liveHighlights);
        return summaryCalculator.summarize(events, match.home(), match.away());
    }

    public MatchSummary playKnockout(PreparedMatch match, long seed, LiveHighlights liveHighlights) {
        List<MatchEvent> events = liveMatch.playKnockout(match, seed, liveHighlights);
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
