package org.tasktelemetry.matchsimulator.live;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.tasktelemetry.matchsimulator.coach.human.DugoutSession;
import org.tasktelemetry.matchsimulator.coach.human.PlannedMoves;
import org.tasktelemetry.matchsimulator.coach.human.PlayerStatus;
import org.tasktelemetry.matchsimulator.coach.human.SheetPlayer;
import org.tasktelemetry.matchsimulator.coach.human.TeamSheet;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.narration.ReferenceChronicle;
import org.tasktelemetry.matchsimulator.narration.field.FullMatchListener;
import org.tasktelemetry.matchsimulator.narration.field.LiveFullMatch;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfig;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsConfigReader;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsListener;
import org.tasktelemetry.matchsimulator.narration.highlights.HighlightsPace;
import org.tasktelemetry.matchsimulator.narration.highlights.LiveHighlightsMatch;
import org.tasktelemetry.matchsimulator.narration.highlights.NarratedSegment;

@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LiveMatchUserInjuryTest {

    private static final MatchSide USER_SIDE = MatchSide.HOME;
    private static final Optional<MatchSide> GUIDED_SIDE = Optional.of(USER_SIDE);
    private static final Optional<MatchSide> NO_GUIDED_SIDE = Optional.empty();
    private static final long LAST_SEED_TRIED = 300;
    private static final String LABEL = "INFORTUNIO. ";
    private static final String MARKED = "marked";
    private static final String LINE = "line";
    private static final String DEDICATED_WAIT = "dedicated wait";

    private final MatchPreparation preparation = MatchPreparation.standard();
    private final LiveMatch liveMatch = newLiveMatch();
    private final HighlightsConfig config = readConfig();
    private final LiveHighlightsMatch highlights = LiveHighlightsMatch.standard(config);
    private final LiveFullMatch fullMatch = LiveFullMatch.standard(config);
    private final Scenario scenario = findScenario();

    @Test
    void theHighlightsMarkTheInjuryAndItsForcedChangeAndWaitTheDedicatedPauseAfterThem() {
        Played played = playHighlights(GUIDED_SIDE);

        assertTheInjuryAndItsChangeAreMarkedAndFollowedByTheDedicatedPause(played);
    }

    @Test
    void theFullMatchMarksTheInjuryAndItsForcedChangeAndWaitsTheDedicatedPauseAfterThem() {
        Played played = playFullMatch(GUIDED_SIDE);

        assertTheInjuryAndItsChangeAreMarkedAndFollowedByTheDedicatedPause(played);
    }

    @Test
    void theDugoutOpenedRightAfterTheInjuryShowsTheInjuredUnavailableAndTheSubstituteOnThePitch() {
        Played played = playHighlights(GUIDED_SIDE);

        List<TeamSheet> sheets = played.session().sheetsSeen();
        assertThat(sheets).hasSize(1);
        TeamSheet sheet = sheets.get(0);
        UserInjury userInjury = scenario.injury();
        SheetPlayer injured = sheetPlayerOf(sheet, userInjury.injured());
        SheetPlayer substitute = sheetPlayerOf(sheet, userInjury.substitute());
        assertThat(injured.status()).isEqualTo(PlayerStatus.INJURED);
        assertThat(substitute.isOnPitch()).isTrue();
    }

    @Test
    void theNarrationNeverChangesTheMatchEventsWhetherOrNotASideIsGuided() {
        List<MatchEvent> baseline = playWithoutNarration(scenario.seed());
        Played guidedHighlights = playHighlights(GUIDED_SIDE);
        Played unguidedHighlights = playHighlights(NO_GUIDED_SIDE);
        Played guidedFullMatch = playFullMatch(GUIDED_SIDE);
        Played unguidedFullMatch = playFullMatch(NO_GUIDED_SIDE);

        assertThat(guidedHighlights.events()).isEqualTo(baseline);
        assertThat(unguidedHighlights.events()).isEqualTo(baseline);
        assertThat(guidedFullMatch.events()).isEqualTo(baseline);
        assertThat(unguidedFullMatch.events()).isEqualTo(baseline);
    }

    @Test
    void withoutAGuidedSideTheHighlightsTellTheInjuryWithoutMarkNorDedicatedPause() {
        Played played = playHighlights(NO_GUIDED_SIDE);

        assertTheInjuryIsToldWithoutMarkNorDedicatedPause(played);
    }

    @Test
    void withoutAGuidedSideTheFullMatchTellsTheInjuryWithoutMarkNorDedicatedPause() {
        Played played = playFullMatch(NO_GUIDED_SIDE);

        assertTheInjuryIsToldWithoutMarkNorDedicatedPause(played);
    }

    private void assertTheInjuryAndItsChangeAreMarkedAndFollowedByTheDedicatedPause(Played played) {
        List<HighlightBeat> beats = played.beats();
        List<String> outline = outlineOf(beats);
        List<String> markedTexts = markedTextsOf(beats);
        String injuredName = scenario.injury().injured().name();
        String substituteName = scenario.injury().substitute().name();

        assertThat(outline).containsSequence(MARKED, MARKED, DEDICATED_WAIT);
        assertThat(markedTexts).anyMatch(text -> text.contains(injuredName));
        assertThat(markedTexts).anyMatch(text -> text.contains(substituteName));
    }

    private void assertTheInjuryIsToldWithoutMarkNorDedicatedPause(Played played) {
        List<HighlightBeat> beats = played.beats();
        List<String> outline = outlineOf(beats);
        List<String> texts = shownTextsOf(beats);
        String injuredName = scenario.injury().injured().name();

        assertThat(texts).anyMatch(text -> text.contains(injuredName));
        assertThat(outline).doesNotContain(MARKED, DEDICATED_WAIT);
    }

    private Played playHighlights(Optional<MatchSide> guidedSide) {
        List<HighlightBeat> beats = new ArrayList<>();
        HighlightsPace pace = new HighlightsPace(config);
        HighlightsListener listener = new BeatsOfHighlights(pace, beats);
        BenchSession session = new BenchSession();
        PreparedMatch match = matchWithTheUserCoach(session);
        MatchObserver narration = highlights.createLiveHighlights(match, listener, guidedSide);
        return playNarrated(match, session, narration, beats);
    }

    private Played playFullMatch(Optional<MatchSide> guidedSide) {
        List<HighlightBeat> beats = new ArrayList<>();
        FullMatchListener listener = new BeatsOfFullMatch(beats);
        BenchSession session = new BenchSession();
        PreparedMatch match = matchWithTheUserCoach(session);
        MatchObserver narration = fullMatch.createView(match, listener, guidedSide);
        return playNarrated(match, session, narration, beats);
    }

    private Played playNarrated(PreparedMatch match, BenchSession session, MatchObserver narration,
            List<HighlightBeat> beats) {
        MatchObserver observer = new PausingOnTheUserInjury(narration, session);
        List<MatchEvent> events = liveMatch.play(match, scenario.seed(), observer);
        return new Played(events, beats, session);
    }

    private List<MatchEvent> playWithoutNarration(long seed) {
        BenchSession session = new BenchSession();
        PreparedMatch match = matchWithTheUserCoach(session);
        MatchObserver silent = new SilentObserver();
        return liveMatch.play(match, seed, silent);
    }

    private PreparedMatch matchWithTheUserCoach(DugoutSession session) {
        Path homeFile = ReferenceChronicle.homeTeamFile();
        Path awayFile = ReferenceChronicle.awayTeamFile();
        PreparedMatch fresh = ReferenceChronicle.prepare(homeFile, awayFile);
        return preparation.handControlTo(fresh, USER_SIDE, session);
    }

    private Scenario findScenario() {
        for (long candidate = 1; candidate <= LAST_SEED_TRIED; candidate++) {
            List<MatchEvent> events = playWithoutNarration(candidate);
            Optional<UserInjury> injury = findUserInjuryWithSubstitute(events);
            if (injury.isPresent()) {
                UserInjury found = injury.get();
                return new Scenario(candidate, found);
            }
        }
        throw new IllegalStateException("no seed up to " + LAST_SEED_TRIED
                + " has an injury of the user side with its forced change and no repair");
    }

    private Optional<UserInjury> findUserInjuryWithSubstitute(List<MatchEvent> events) {
        for (int index = 0; index + 1 < events.size(); index++) {
            MatchEvent injury = events.get(index);
            MatchEvent change = events.get(index + 1);
            boolean isInjuryWithItsChange = isUserInjury(injury) && isForcedInjuryChangeOfTheUser(change);
            if (isInjuryWithItsChange && !isFollowedByAUserRepair(events, index + 2)) {
                Player injured = injury.participants().primary().orElseThrow();
                Player substitute = change.participants().secondary().orElseThrow();
                UserInjury userInjury = new UserInjury(injured, substitute);
                return Optional.of(userInjury);
            }
        }
        return Optional.empty();
    }

    private boolean isFollowedByAUserRepair(List<MatchEvent> events, int index) {
        if (index >= events.size()) {
            return false;
        }
        MatchEvent next = events.get(index);
        return next.side() == USER_SIDE && next.type() == EventType.PLAYER_MOVED;
    }

    private static boolean isUserInjury(MatchEvent event) {
        return event.side() == USER_SIDE && event.type() == EventType.INJURY;
    }

    private static boolean isForcedInjuryChangeOfTheUser(MatchEvent event) {
        boolean isUserSubstitution = event.side() == USER_SIDE && event.type() == EventType.SUBSTITUTION;
        return isUserSubstitution && event.detail() instanceof EventDetail.LineupChange change
                && change.reason() == ChangeReason.INJURY;
    }

    private SheetPlayer sheetPlayerOf(TeamSheet sheet, Player player) {
        return sheet.players().stream()
                .filter(sheetPlayer -> sheetPlayer.player().equals(player))
                .findFirst()
                .orElseThrow();
    }

    private List<String> outlineOf(List<HighlightBeat> beats) {
        return beats.stream()
                .map(this::outlineOfBeat)
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<String> outlineOfBeat(HighlightBeat beat) {
        return switch (beat) {
            case HighlightBeat.Show show when show.hasText() -> outlineOfShownText(show.text());
            case HighlightBeat.Wait wait when config.userInjuryPause().equals(wait.duration()) ->
                    Optional.of(DEDICATED_WAIT);
            default -> Optional.empty();
        };
    }

    private Optional<String> outlineOfShownText(String text) {
        String outline = isMarked(text) ? MARKED : LINE;
        return Optional.of(outline);
    }

    private List<String> markedTextsOf(List<HighlightBeat> beats) {
        return shownTextsOf(beats).stream()
                .filter(this::isMarked)
                .toList();
    }

    private List<String> shownTextsOf(List<HighlightBeat> beats) {
        return beats.stream()
                .filter(HighlightBeat.Show.class::isInstance)
                .map(HighlightBeat.Show.class::cast)
                .filter(HighlightBeat.Show::hasText)
                .map(HighlightBeat.Show::text)
                .toList();
    }

    private boolean isMarked(String text) {
        return text.startsWith(LABEL);
    }

    private static LiveMatch newLiveMatch() {
        EngineConfig engineConfig = EngineConfig.defaults();
        MatchEngine engine = new MatchEngine(engineConfig);
        return new LiveMatch(engine);
    }

    private static HighlightsConfig readConfig() {
        HighlightsConfigReader reader = new HighlightsConfigReader();
        return reader.readDefault();
    }

    private record UserInjury(Player injured, Player substitute) {
    }

    private record Scenario(long seed, UserInjury injury) {
    }

    private record Played(List<MatchEvent> events, List<HighlightBeat> beats, BenchSession session) {
    }

    private static final class PausingOnTheUserInjury implements MatchObserver {

        private final MatchObserver narration;
        private final BenchSession session;
        private boolean pauseRequested;

        PausingOnTheUserInjury(MatchObserver narration, BenchSession session) {
            this.narration = narration;
            this.session = session;
        }

        @Override
        public void eventsHappened(List<MatchEvent> newEvents) {
            narration.eventsHappened(newEvents);
            boolean hasUserInjury = newEvents.stream()
                    .anyMatch(LiveMatchUserInjuryTest::isUserInjury);
            if (hasUserInjury && !pauseRequested) {
                pauseRequested = true;
                session.requestPause();
            }
        }

        @Override
        public void matchFinished() {
            narration.matchFinished();
        }
    }

    private static final class BeatsOfHighlights implements HighlightsListener {

        private final HighlightsPace pace;
        private final List<HighlightBeat> beats;

        BeatsOfHighlights(HighlightsPace pace, List<HighlightBeat> beats) {
            this.pace = pace;
            this.beats = beats;
        }

        @Override
        public void segmentNarrated(NarratedSegment segment) {
            List<HighlightBeat> segmentBeats = pace.beatsOf(segment);
            beats.addAll(segmentBeats);
        }

        @Override
        public void chronicleFinished() {
            pace.forgetPendingPause();
        }

        @Override
        public void chroniclePaused() {
            pace.forgetPendingPause();
        }
    }

    private static final class BeatsOfFullMatch implements FullMatchListener {

        private final List<HighlightBeat> beats;

        BeatsOfFullMatch(List<HighlightBeat> beats) {
            this.beats = beats;
        }

        @Override
        public void beatsReady(List<HighlightBeat> delivered) {
            beats.addAll(delivered);
        }

        @Override
        public void matchFinished() {
        }

        @Override
        public void matchPaused() {
        }
    }

    private static final class BenchSession implements DugoutSession {

        private final List<TeamSheet> sheetsSeen = new ArrayList<>();
        private boolean pauseRequested;

        void requestPause() {
            pauseRequested = true;
        }

        List<TeamSheet> sheetsSeen() {
            return sheetsSeen;
        }

        @Override
        public boolean isPauseRequested() {
            return pauseRequested;
        }

        @Override
        public void prepareForPause() {
        }

        @Override
        public List<Intervention> open(TeamSheet sheet, PlannedMoves plannedMoves) {
            sheetsSeen.add(sheet);
            pauseRequested = false;
            return plannedMoves.accepted();
        }

        @Override
        public void showOutcomes(List<Intervention> moves, List<InterventionResult> results) {
        }
    }
}
