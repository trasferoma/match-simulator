package org.tasktelemetry.matchsimulator.narration.highlights;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.LiveMatch;
import org.tasktelemetry.matchsimulator.live.PreparedMatch;
import org.tasktelemetry.matchsimulator.narration.MatchSetups;
import org.tasktelemetry.matchsimulator.narration.NarratedEventFilter;
import org.tasktelemetry.matchsimulator.narration.TeamNames;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;
import org.tasktelemetry.matchsimulator.summary.MatchSummaryCalculator;

public final class LiveHighlightsMatch {

    private final LiveMatch liveMatch;
    private final HighlightsSelector selector;
    private final HighlightsNarrator narrator;
    private final MatchSummaryCalculator summaryCalculator;

    public LiveHighlightsMatch(LiveMatch liveMatch, HighlightsSelector selector, HighlightsNarrator narrator,
            MatchSummaryCalculator summaryCalculator) {
        this.liveMatch = Objects.requireNonNull(liveMatch, "live match must not be null");
        this.selector = Objects.requireNonNull(selector, "selector must not be null");
        this.narrator = Objects.requireNonNull(narrator, "narrator must not be null");
        this.summaryCalculator = Objects.requireNonNull(summaryCalculator, "summary calculator must not be null");
    }

    public static LiveHighlightsMatch standard(HighlightsConfig config) {
        MatchEngine engine = new MatchEngine(EngineConfig.defaults());
        LiveMatch liveMatch = new LiveMatch(engine);
        return standard(config, liveMatch);
    }

    public static LiveHighlightsMatch standard(HighlightsConfig config, LiveMatch liveMatch) {
        NarratedEventFilter eventFilter = new NarratedEventFilter();
        HighlightsSelector selector = new HighlightsSelector(config, eventFilter);
        HighlightsNarrator narrator = HighlightsNarrator.italian();
        MatchSummaryCalculator summaryCalculator = new MatchSummaryCalculator();
        return new LiveHighlightsMatch(liveMatch, selector, narrator, summaryCalculator);
    }

    public LiveHighlights createLiveHighlights(PreparedMatch match, HighlightsListener listener) {
        TeamNames teamNames = match.names();
        MatchSetups openingSetups = match.openingSetups();
        return new LiveHighlights(selector, narrator, teamNames, openingSetups, listener);
    }

    public MatchSummary play(PreparedMatch match, long seed, LiveHighlights liveHighlights) {
        List<MatchEvent> events = liveMatch.play(match, seed, liveHighlights);
        return summaryCalculator.summarize(events);
    }
}
