package org.tasktelemetry.matchsimulator.engine.knockout;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.stream.LongStream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.Match;
import org.tasktelemetry.matchsimulator.engine.MatchEngine;
import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.TestConfigs;
import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.config.EngineConfig;
import org.tasktelemetry.matchsimulator.engine.config.InjuryConfig;
import org.tasktelemetry.matchsimulator.engine.config.KnockoutConfig;
import org.tasktelemetry.matchsimulator.engine.config.LineupConfig;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.event.MatchTime;
import org.tasktelemetry.matchsimulator.engine.intervention.ChangeReason;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.state.MatchPeriod;
import org.tasktelemetry.matchsimulator.engine.team.PlayStyle;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Team;

class KnockoutMatchTest {

    private static final int SEEDS = 150;
    private static final int SUSPENSION_SEEDS = 250;
    private static final int SMALLEST_DECIDED_SHOOTOUT = 6;
    private static final int FIRST_MINUTE_OF_EXTRA_TIME = 2 * MatchPeriod.MINUTES_PER_HALF;
    private static final int LATEST_MINUTE_OF_EXTRA_TIME = 130;
    private static final double[] INJURY_PROBABILITIES = {0.015, 0.025, 0.035};
    private static final Set<EventType> KNOCKOUT_EVENTS = EnumSet.of(EventType.REGULATION_TIME_END,
            EventType.EXTRA_TIME_START, EventType.EXTRA_TIME_FIRST_HALF_END, EventType.EXTRA_TIME_SECOND_HALF_START,
            EventType.EXTRA_TIME_END, EventType.SHOOTOUT_START, EventType.SHOOTOUT_KICK);
    private static final Set<EventType> PERIOD_EVENTS = EnumSet.of(EventType.KICK_OFF, EventType.STOPPAGE_ANNOUNCED,
            EventType.FIRST_HALF_END, EventType.SECOND_HALF_START, EventType.REGULATION_TIME_END,
            EventType.EXTRA_TIME_START, EventType.EXTRA_TIME_FIRST_HALF_END, EventType.EXTRA_TIME_SECOND_HALF_START,
            EventType.EXTRA_TIME_END, EventType.SHOOTOUT_START, EventType.MATCH_END, EventType.MATCH_SUSPENDED);
    private static final List<EventType> PERIOD_EVENTS_UNTIL_THE_SECOND_EXTRA_TIME_ANNOUNCEMENT = List.of(
            EventType.KICK_OFF, EventType.STOPPAGE_ANNOUNCED, EventType.FIRST_HALF_END, EventType.SECOND_HALF_START,
            EventType.STOPPAGE_ANNOUNCED, EventType.REGULATION_TIME_END, EventType.EXTRA_TIME_START,
            EventType.STOPPAGE_ANNOUNCED, EventType.EXTRA_TIME_FIRST_HALF_END,
            EventType.EXTRA_TIME_SECOND_HALF_START, EventType.STOPPAGE_ANNOUNCED);
    private static final MatchTime START_OF_THE_FIRST_EXTRA_TIME = new MatchTime(MatchPeriod.EXTRA_TIME_FIRST_HALF, 0);
    private static final MatchTime START_OF_THE_SECOND_EXTRA_TIME =
            new MatchTime(MatchPeriod.EXTRA_TIME_SECOND_HALF, 0);

    private static final Team HOME = TestTeams.team("Home", PlayStyle.BALANCED, 60);
    private static final Team AWAY = TestTeams.team("Away", PlayStyle.BALANCED, 60);
    private static final MatchEngine ENGINE = new MatchEngine(EngineConfig.defaults());

    private static List<List<MatchEvent>> knockoutMatches;

    @BeforeAll
    static void playTheKnockoutMatches() {
        knockoutMatches = LongStream.range(0, SEEDS)
                .mapToObj(seed -> playToTheEnd(ENGINE.startKnockout(HOME, AWAY, seed)))
                .toList();
    }

    @Test
    void aMatchDecidedInRegulationTimeHasNoKnockoutEvent() {
        List<List<MatchEvent>> decided = completedMatchesWithout(EventType.REGULATION_TIME_END);

        assertThat(decided).isNotEmpty();
        for (List<MatchEvent> events : decided) {
            assertThat(typesOf(events)).doesNotContainAnyElementsOf(KNOCKOUT_EVENTS);
            assertThat(lastOf(events).type()).isEqualTo(EventType.MATCH_END);
            assertThat(goalsOf(events, MatchSide.HOME)).isNotEqualTo(goalsOf(events, MatchSide.AWAY));
        }
    }

    @Test
    void aMatchLevelAfterNinetyMinutesPlaysTwoHalvesOfExtraTimeInOrder() {
        List<List<MatchEvent>> withExtraTime = completedMatchesWith(EventType.REGULATION_TIME_END);

        assertThat(withExtraTime).isNotEmpty();
        int prefixSize = PERIOD_EVENTS_UNTIL_THE_SECOND_EXTRA_TIME_ANNOUNCEMENT.size();
        List<EventType> endedByTheScore = List.of(EventType.MATCH_END);
        List<EventType> endedByTheShootout = List.of(EventType.EXTRA_TIME_END, EventType.SHOOTOUT_START,
                EventType.MATCH_END);
        for (List<MatchEvent> events : withExtraTime) {
            List<EventType> periodTypes = periodEventTypesOf(events);
            List<EventType> prefix = periodTypes.subList(0, prefixSize);
            List<EventType> tail = periodTypes.subList(prefixSize, periodTypes.size());

            assertThat(prefix).containsExactlyElementsOf(PERIOD_EVENTS_UNTIL_THE_SECOND_EXTRA_TIME_ANNOUNCEMENT);
            assertThat(tail).isIn(endedByTheScore, endedByTheShootout);
            assertThat(goalsBefore(events, EventType.REGULATION_TIME_END, MatchSide.HOME))
                    .isEqualTo(goalsBefore(events, EventType.REGULATION_TIME_END, MatchSide.AWAY));
        }
    }

    @Test
    void aMatchLevelAfterNinetyMinutesCanBeDecidedInExtraTime() {
        List<List<MatchEvent>> decidedInExtraTime = completedMatchesWith(EventType.REGULATION_TIME_END).stream()
                .filter(events -> !hasType(events, EventType.EXTRA_TIME_END))
                .toList();

        assertThat(decidedInExtraTime).isNotEmpty();
        for (List<MatchEvent> events : decidedInExtraTime) {
            assertThat(lastOf(events).type()).isEqualTo(EventType.MATCH_END);
            assertThat(typesOf(events)).doesNotContain(EventType.SHOOTOUT_START, EventType.SHOOTOUT_KICK);
            assertThat(goalsOf(events, MatchSide.HOME)).isNotEqualTo(goalsOf(events, MatchSide.AWAY));
        }
    }

    @Test
    void aMatchLevelAlsoAfterExtraTimeIsDecidedByAShootoutOfAlternatingKicksStartingAtHome() {
        List<List<MatchEvent>> withShootout = completedMatchesWith(EventType.EXTRA_TIME_END);

        assertThat(withShootout).isNotEmpty();
        for (List<MatchEvent> events : withShootout) {
            List<MatchEvent> kicks = kicksOf(events);

            assertThat(goalsOf(events, MatchSide.HOME)).isEqualTo(goalsOf(events, MatchSide.AWAY));
            assertThat(lastOf(events).type()).isEqualTo(EventType.MATCH_END);
            assertThat(kicks.size()).isGreaterThanOrEqualTo(SMALLEST_DECIDED_SHOOTOUT);
            for (int index = 0; index < kicks.size(); index++) {
                MatchSide expectedSide = index % 2 == 0 ? MatchSide.HOME : MatchSide.AWAY;
                assertThat(kicks.get(index).side()).isEqualTo(expectedSide);
            }
        }
    }

    @Test
    void everyKickCarriesTheTakerTheGoalkeeperTheKickNumberAndTheRunningScoreOfTheShootout() {
        for (List<MatchEvent> events : completedMatchesWith(EventType.EXTRA_TIME_END)) {
            int homeScored = 0;
            int awayScored = 0;
            int homeKicks = 0;
            int awayKicks = 0;
            for (MatchEvent kick : kicksOf(events)) {
                EventDetail.ShootoutKick detail = (EventDetail.ShootoutKick) kick.detail();
                boolean isHome = kick.side() == MatchSide.HOME;
                boolean scored = detail.outcome() == ShootoutKickOutcome.SCORED;
                homeScored += isHome && scored ? 1 : 0;
                awayScored += !isHome && scored ? 1 : 0;
                homeKicks += isHome ? 1 : 0;
                awayKicks += isHome ? 0 : 1;

                assertThat(detail.homeScore()).isEqualTo(homeScored);
                assertThat(detail.awayScore()).isEqualTo(awayScored);
                assertThat(detail.kickNumber()).isEqualTo(isHome ? homeKicks : awayKicks);
                assertThat(kick.participants().primary()).isPresent();
                assertThat(kick.participants().primarySide()).contains(kick.side());
                assertThat(kick.participants().secondary()).isPresent();
                assertThat(kick.participants().secondarySide()).contains(kick.side().opposite());
            }
            assertThat(homeScored).isNotEqualTo(awayScored);
        }
    }

    @Test
    void theEventsOfTheShootoutCarryTheLastSecondOfExtraTime() {
        for (List<MatchEvent> events : completedMatchesWith(EventType.EXTRA_TIME_END)) {
            MatchEvent extraTimeEnd = firstOfType(events, EventType.EXTRA_TIME_END);
            int afterExtraTimeEnd = events.indexOf(extraTimeEnd) + 1;
            List<MatchEvent> shootoutEvents = events.subList(afterExtraTimeEnd, events.size());

            assertThat(extraTimeEnd.time().period()).isEqualTo(MatchPeriod.EXTRA_TIME_SECOND_HALF);
            assertThat(shootoutEvents).isNotEmpty();
            assertThat(shootoutEvents).extracting(MatchEvent::time).containsOnly(extraTimeEnd.time());
        }
    }

    @Test
    void everyMatchEndsWithAWinner() {
        KnockoutResultReader reader = new KnockoutResultReader();

        for (List<MatchEvent> events : knockoutMatches) {
            KnockoutResult result = reader.read(events);

            assertThat(result.winner()).isNotNull();
        }
    }

    @Test
    void theExtraTimeHalvesLastTheConstantOfThePeriodPlusTheStoppageOfTheConfiguration() {
        int stoppageMinutes = 3;
        MatchEngine engine = new MatchEngine(withExtraTimeStoppage(stoppageMinutes));
        int expiry = MatchPeriod.EXTRA_TIME_SECONDS + stoppageMinutes * MatchPeriod.SECONDS_PER_MINUTE;
        List<List<MatchEvent>> withExtraTime = new ArrayList<>();
        for (long seed = 0; seed < SEEDS; seed++) {
            List<MatchEvent> events = playToTheEnd(engine.startKnockout(HOME, AWAY, seed));
            if (!hasType(events, EventType.MATCH_SUSPENDED) && hasType(events, EventType.REGULATION_TIME_END)) {
                withExtraTime.add(events);
            }
        }

        assertThat(withExtraTime).isNotEmpty();
        for (List<MatchEvent> events : withExtraTime) {
            MatchEvent firstAnnouncement = announcementIn(events, MatchPeriod.EXTRA_TIME_FIRST_HALF);
            MatchEvent secondAnnouncement = announcementIn(events, MatchPeriod.EXTRA_TIME_SECOND_HALF);
            MatchEvent firstHalfEnd = firstOfType(events, EventType.EXTRA_TIME_FIRST_HALF_END);
            MatchEvent last = lastOf(events);

            assertThat(firstAnnouncement.detail()).isEqualTo(EventDetail.stoppageAnnounced(stoppageMinutes));
            assertThat(secondAnnouncement.detail()).isEqualTo(EventDetail.stoppageAnnounced(stoppageMinutes));
            assertThat(firstAnnouncement.time().seconds()).isGreaterThanOrEqualTo(MatchPeriod.EXTRA_TIME_SECONDS);
            assertThat(firstHalfEnd.time().period()).isEqualTo(MatchPeriod.EXTRA_TIME_FIRST_HALF);
            assertThat(firstHalfEnd.time().seconds()).isGreaterThan(expiry);
            assertThat(last.time().period()).isEqualTo(MatchPeriod.EXTRA_TIME_SECOND_HALF);
            assertThat(last.time().seconds()).isGreaterThan(expiry);
        }
    }

    @Test
    void theClockOfTheEventsOfExtraTimeContinuesFromNinetyMinutes() {
        for (List<MatchEvent> events : completedMatchesWith(EventType.REGULATION_TIME_END)) {
            int afterRegulation = events.indexOf(firstOfType(events, EventType.EXTRA_TIME_START));
            List<MatchEvent> extraTimeEvents = events.subList(afterRegulation, events.size());

            for (MatchEvent event : extraTimeEvents) {
                assertThat(event.time().period().isExtraTime()).isTrue();
                assertThat(event.time().minute()).isBetween(FIRST_MINUTE_OF_EXTRA_TIME, LATEST_MINUTE_OF_EXTRA_TIME);
            }
        }
    }

    @Test
    void aStyleChangeInThePauseAfterNinetyMinutesIsAcceptedAndRecordedAtTheStartOfExtraTime() {
        Match match = matchPausedAfter(EventType.REGULATION_TIME_END).orElseThrow();

        InterventionResult result = match.apply(styleChange());

        MatchEvent change = lastEventOf(match);
        assertThat(result).isEqualTo(InterventionResult.executed());
        assertThat(change.type()).isEqualTo(EventType.STYLE_CHANGED);
        assertThat(change.time()).isEqualTo(START_OF_THE_FIRST_EXTRA_TIME);
        match.step();
        MatchEvent start = lastEventOf(match);
        assertThat(start.type()).isEqualTo(EventType.EXTRA_TIME_START);
        assertThat(start.time()).isEqualTo(START_OF_THE_FIRST_EXTRA_TIME);
    }

    @Test
    void aSubstitutionInThePauseAfterNinetyMinutesIsRecordedWithAValidTimeAndNoDuration() {
        Match match = matchPausedAfter(EventType.REGULATION_TIME_END).orElseThrow();
        Intervention request = acceptedSubstitution(match).orElseThrow();

        InterventionResult result = match.apply(request);

        MatchEvent substitution = lastEventOf(match);
        assertThat(result).isEqualTo(InterventionResult.executed());
        assertThat(substitution.type()).isEqualTo(EventType.SUBSTITUTION);
        assertThat(substitution.time()).isEqualTo(START_OF_THE_FIRST_EXTRA_TIME);
        assertThat(substitution.durationSeconds()).isZero();
        match.step();
        assertThat(lastEventOf(match).type()).isEqualTo(EventType.EXTRA_TIME_START);
    }

    @Test
    void aSubstitutionAtTheBreakOfExtraTimeIsRecordedWithAValidTimeAndNoDuration() {
        Match match = matchPausedAfter(EventType.EXTRA_TIME_FIRST_HALF_END).orElseThrow();
        Intervention request = acceptedSubstitution(match).orElseThrow();

        InterventionResult result = match.apply(request);

        MatchEvent substitution = lastEventOf(match);
        assertThat(result).isEqualTo(InterventionResult.executed());
        assertThat(substitution.type()).isEqualTo(EventType.SUBSTITUTION);
        assertThat(substitution.time()).isEqualTo(START_OF_THE_SECOND_EXTRA_TIME);
        assertThat(substitution.durationSeconds()).isZero();
        match.step();
        MatchEvent start = lastEventOf(match);
        assertThat(start.type()).isEqualTo(EventType.EXTRA_TIME_SECOND_HALF_START);
        assertThat(start.time()).isEqualTo(START_OF_THE_SECOND_EXTRA_TIME);
    }

    @Test
    void anInterventionDuringTheShootoutIsRefusedBeforeAndAfterTheFirstKick() {
        Match match = matchPausedAfter(EventType.EXTRA_TIME_END).orElseThrow();
        InterventionResult refused = InterventionResult.refused(RefusalReason.MATCH_NOT_IN_PLAY);

        assertThat(match.apply(styleChange())).isEqualTo(refused);
        match.step();
        assertThat(lastEventOf(match).type()).isEqualTo(EventType.SHOOTOUT_START);
        assertThat(match.apply(styleChange())).isEqualTo(refused);
        assertThat(match.isBallLive()).isFalse();
        match.step();
        assertThat(lastEventOf(match).type()).isEqualTo(EventType.SHOOTOUT_KICK);
        assertThat(match.apply(styleChange())).isEqualTo(refused);
    }

    @Test
    void thePausesAreNeitherBallLiveNorTheEndOfTheMatch() {
        Match afterRegulation = matchPausedAfter(EventType.REGULATION_TIME_END).orElseThrow();
        Match afterTheFirstExtraTime = matchPausedAfter(EventType.EXTRA_TIME_FIRST_HALF_END).orElseThrow();

        assertThat(afterRegulation.isBallLive()).isFalse();
        assertThat(afterRegulation.isFinished()).isFalse();
        assertThat(afterTheFirstExtraTime.isBallLive()).isFalse();
        assertThat(afterTheFirstExtraTime.isFinished()).isFalse();
    }

    @Test
    void thePlayersDoNotRecoverBetweenTheHalvesOfExtraTime() {
        List<List<MatchEvent>> withExtraTime = completedMatchesWith(EventType.REGULATION_TIME_END);

        assertThat(withExtraTime).isNotEmpty();
        for (List<MatchEvent> events : withExtraTime) {
            int secondHalfStart = events.indexOf(firstOfType(events, EventType.SECOND_HALF_START));
            List<MatchEvent> afterTheInterval = events.subList(secondHalfStart, events.size());

            assertThat(typesOf(afterTheInterval)).doesNotContain(EventType.PLAYER_RECOVERED);
        }
    }

    @Test
    void cardsAreShownInExtraTime() {
        List<MatchEvent> cardsInExtraTime = completedMatchesWith(EventType.REGULATION_TIME_END).stream()
                .flatMap(List::stream)
                .filter(event -> event.type().isCard())
                .filter(event -> event.time().period().isExtraTime())
                .toList();

        assertThat(cardsInExtraTime).isNotEmpty();
    }

    @Test
    void injuriesStrikeInExtraTime() {
        EngineConfig config = withInjuries(INJURY_PROBABILITIES[0], 5);
        MatchEngine engine = new MatchEngine(config);
        List<MatchEvent> injuriesInExtraTime = new ArrayList<>();
        for (long seed = 0; seed < SEEDS; seed++) {
            List<MatchEvent> events = playToTheEnd(engine.startKnockout(HOME, AWAY, seed));
            events.stream()
                    .filter(event -> event.type() == EventType.INJURY)
                    .filter(event -> event.time().period().isExtraTime())
                    .forEach(injuriesInExtraTime::add);
        }

        assertThat(injuriesInExtraTime).isNotEmpty();
    }

    @Test
    void aMatchSuspendedInExtraTimeEndsSuspendedWithoutTheEndEventAndTheSideNotResponsibleWins() {
        List<List<MatchEvent>> suspendedInExtraTime = new ArrayList<>();
        for (double probability : INJURY_PROBABILITIES) {
            MatchEngine engine = new MatchEngine(withInjuries(probability, 1));
            for (long seed = 0; seed < SUSPENSION_SEEDS; seed++) {
                List<MatchEvent> events = playToTheEnd(engine.startKnockout(HOME, AWAY, seed));
                if (isSuspendedInExtraTime(events)) {
                    suspendedInExtraTime.add(events);
                }
            }
        }

        assertThat(suspendedInExtraTime).isNotEmpty();
        KnockoutResultReader reader = new KnockoutResultReader();
        for (List<MatchEvent> events : suspendedInExtraTime) {
            EventDetail.Suspension suspension = (EventDetail.Suspension) lastOf(events).detail();
            KnockoutResult result = reader.read(events);

            assertThat(typesOf(events)).doesNotContain(EventType.MATCH_END, EventType.SHOOTOUT_START);
            assertThat(result.winner()).isEqualTo(suspension.responsibleSide().opposite());
            assertThat(result.decidedIn()).isEqualTo(KnockoutStage.REGULATION_TIME);
        }
    }

    @Test
    void theSameSeedPlaysTheSameMatch() {
        for (long seed = 0; seed < 10; seed++) {
            List<MatchEvent> first = playToTheEnd(ENGINE.startKnockout(HOME, AWAY, seed));
            List<MatchEvent> second = playToTheEnd(ENGINE.startKnockout(HOME, AWAY, seed));

            assertThat(first).containsExactlyElementsOf(second);
        }
    }

    @Test
    void theRegularFormatHasNoKnockoutEventAndEndsAtNinetyMinutesEvenWhenLevel() {
        for (long seed = 0; seed < SEEDS; seed++) {
            List<MatchEvent> events = playToTheEnd(ENGINE.start(HOME, AWAY, seed));

            assertThat(typesOf(events)).doesNotContainAnyElementsOf(KNOCKOUT_EVENTS);
            assertThat(lastOf(events).type()).isIn(EventType.MATCH_END, EventType.MATCH_SUSPENDED);
        }
    }

    @Test
    void theRegularFormatGivesTheSameEventsAsTheKnockoutFormatUpToTheEndOfRegulationTime() {
        for (long seed = 0; seed < SEEDS; seed++) {
            List<MatchEvent> regular = playToTheEnd(ENGINE.start(HOME, AWAY, seed));
            List<MatchEvent> knockout = knockoutMatches.get((int) seed);
            int untilTheLastEvent = regular.size() - 1;

            assertThat(knockout.subList(0, untilTheLastEvent))
                    .containsExactlyElementsOf(regular.subList(0, untilTheLastEvent));
            assertThat(typesOf(knockout.subList(untilTheLastEvent, untilTheLastEvent + 1)))
                    .isSubsetOf(EventType.MATCH_END, EventType.REGULATION_TIME_END, EventType.MATCH_SUSPENDED);
        }
    }

    private static List<MatchEvent> playToTheEnd(Match match) {
        while (!match.isFinished()) {
            match.step();
        }
        return match.events();
    }

    private static Optional<Match> matchPausedAfter(EventType pause) {
        for (long seed = 0; seed < SEEDS; seed++) {
            Match match = ENGINE.startKnockout(HOME, AWAY, seed);
            while (!match.isFinished() && !endsWith(match, pause)) {
                match.step();
            }
            if (endsWith(match, pause)) {
                return Optional.of(match);
            }
        }
        return Optional.empty();
    }

    private static boolean endsWith(Match match, EventType type) {
        List<MatchEvent> events = match.events();
        return !events.isEmpty() && lastOf(events).type() == type;
    }

    private static Optional<Intervention> acceptedSubstitution(Match match) {
        for (Player leaving : HOME.starters()) {
            for (Player entering : HOME.bench()) {
                Intervention request = new Intervention.VoluntarySubstitution(MatchSide.HOME, leaving, entering,
                        ChangeReason.PROTECT_LEAD);
                List<PreviewVerdict> verdicts = match.previewInterventions(List.of(request));
                if (verdicts.get(0).isAccepted()) {
                    return Optional.of(request);
                }
            }
        }
        return Optional.empty();
    }

    private static Intervention styleChange() {
        return new Intervention.StyleChange(MatchSide.HOME, PlayStyle.ATTACKING, ChangeReason.PROTECT_LEAD);
    }

    private static EngineConfig withExtraTimeStoppage(int minutes) {
        EngineConfig base = EngineConfig.defaults();
        KnockoutConfig defaults = base.knockout();
        KnockoutConfig knockout = new KnockoutConfig(minutes, defaults.kicksPerSide(),
                defaults.baseScoringProbability(), defaults.shooterWeight(), defaults.goalkeeperWeight(),
                defaults.neutralAttribute(), defaults.minimumScoringProbability(),
                defaults.maximumScoringProbability(), defaults.offTargetShare());
        return new EngineConfig(base.buildUpAndMidfieldDuration(), base.attackingThirdDuration(),
                base.dribbleProbability(), base.noTeammateDribbleThreshold(), base.stoppage(), base.shot(),
                base.setPiece(), base.cross(), base.counterAttack(), base.playStyles(), base.foul(), base.offside(),
                base.injury(), base.lineup(), base.zonePresence(), base.fatigue(), base.homeAdvantage(), knockout);
    }

    private static EngineConfig withInjuries(double probability, int maximumSubstitutions) {
        EngineConfig base = EngineConfig.defaults();
        InjuryConfig injury = new InjuryConfig(probability, base.injury().duration());
        LineupConfig lineup = new LineupConfig(maximumSubstitutions, base.lineup().outOfPositionMultiplier(),
                base.lineup().substitutionDuration());
        EngineConfig withInjury = TestConfigs.withInjury(base, injury);
        return TestConfigs.withLineup(withInjury, lineup);
    }

    private static boolean isSuspendedInExtraTime(List<MatchEvent> events) {
        MatchEvent last = lastOf(events);
        return last.type() == EventType.MATCH_SUSPENDED && last.time().period().isExtraTime();
    }

    private static MatchEvent announcementIn(List<MatchEvent> events, MatchPeriod period) {
        return events.stream()
                .filter(event -> event.type() == EventType.STOPPAGE_ANNOUNCED)
                .filter(event -> event.time().period() == period)
                .findFirst()
                .orElseThrow();
    }

    private static List<List<MatchEvent>> completedMatches() {
        return knockoutMatches.stream()
                .filter(events -> !hasType(events, EventType.MATCH_SUSPENDED))
                .toList();
    }

    private static List<List<MatchEvent>> completedMatchesWith(EventType type) {
        return completedMatches().stream()
                .filter(events -> hasType(events, type))
                .toList();
    }

    private static List<List<MatchEvent>> completedMatchesWithout(EventType type) {
        return completedMatches().stream()
                .filter(events -> !hasType(events, type))
                .toList();
    }

    private static boolean hasType(List<MatchEvent> events, EventType type) {
        return events.stream().anyMatch(event -> event.type() == type);
    }

    private static List<EventType> typesOf(List<MatchEvent> events) {
        return events.stream()
                .map(MatchEvent::type)
                .toList();
    }

    private static List<EventType> periodEventTypesOf(List<MatchEvent> events) {
        return events.stream()
                .map(MatchEvent::type)
                .filter(PERIOD_EVENTS::contains)
                .toList();
    }

    private static List<MatchEvent> kicksOf(List<MatchEvent> events) {
        return events.stream()
                .filter(event -> event.type() == EventType.SHOOTOUT_KICK)
                .toList();
    }

    private static MatchEvent firstOfType(List<MatchEvent> events, EventType type) {
        return events.stream()
                .filter(event -> event.type() == type)
                .findFirst()
                .orElseThrow();
    }

    private static MatchEvent lastOf(List<MatchEvent> events) {
        int lastIndex = events.size() - 1;
        return events.get(lastIndex);
    }

    private static MatchEvent lastEventOf(Match match) {
        return lastOf(match.events());
    }

    private static int goalsOf(List<MatchEvent> events, MatchSide side) {
        return (int) events.stream()
                .filter(event -> event.type() == EventType.GOAL)
                .filter(event -> event.side() == side)
                .count();
    }

    private static int goalsBefore(List<MatchEvent> events, EventType limit, MatchSide side) {
        int limitIndex = events.indexOf(firstOfType(events, limit));
        return goalsOf(events.subList(0, limitIndex), side);
    }
}
