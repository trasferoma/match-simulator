package org.tasktelemetry.matchsimulator.summary;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

public final class MatchRatingCalculator {

    private static final Set<Role> BACK_LINE_ROLES = EnumSet.of(Role.GOALKEEPER, Role.DEFENDER);
    private static final int NO_CONTRIBUTION = 0;

    private final RatingProfile profile;
    private final Consumer<RatingBreakdown> breakdownObserver;
    private final Map<EventType, FlatCredit> flatCreditByType;

    public MatchRatingCalculator(RatingProfile profile) {
        this(profile, MatchRatingCalculator::ignoreBreakdown);
    }

    public MatchRatingCalculator(RatingProfile profile, Consumer<RatingBreakdown> breakdownObserver) {
        Objects.requireNonNull(profile, "rating profile must not be null");
        Objects.requireNonNull(breakdownObserver, "breakdown observer must not be null");
        this.profile = profile;
        this.breakdownObserver = breakdownObserver;
        this.flatCreditByType = mapFlatCreditByType(profile);
    }

    public static MatchRatingCalculator standard() {
        RatingProfile profile = RatingProfile.defaults();
        return new MatchRatingCalculator(profile);
    }

    public static MatchRatingCalculator standardObservedBy(Consumer<RatingBreakdown> breakdownObserver) {
        RatingProfile profile = RatingProfile.defaults();
        return new MatchRatingCalculator(profile, breakdownObserver);
    }

    public MatchRatings calculate(List<MatchEvent> events, Team home, Team away) {
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(home, "home team must not be null");
        Objects.requireNonNull(away, "away team must not be null");
        MatchAppearances appearances = MatchAppearances.of(home, away);
        List<MatchEvent> playedEvents = excludeShootout(events);
        applyEvents(appearances, playedEvents);
        SideOutcome homeOutcome = findOutcomeOf(home, MatchSide.HOME, playedEvents);
        SideOutcome awayOutcome = findOutcomeOf(away, MatchSide.AWAY, playedEvents);
        List<PlayerRating> homeRatings = rateSide(appearances, MatchSide.HOME, homeOutcome);
        List<PlayerRating> awayRatings = rateSide(appearances, MatchSide.AWAY, awayOutcome);
        return new MatchRatings(homeRatings, awayRatings);
    }

    private List<MatchEvent> excludeShootout(List<MatchEvent> events) {
        return events.stream()
                .filter(event -> !event.type().isShootout())
                .toList();
    }

    private void applyEvents(MatchAppearances appearances, List<MatchEvent> events) {
        for (MatchEvent event : events) {
            applyEvent(appearances, event);
        }
    }

    private void applyEvent(MatchAppearances appearances, MatchEvent event) {
        switch (event.type()) {
            case SUBSTITUTION -> substitute(appearances, event);
            case INJURY -> removeInjured(appearances, event);
            case SECOND_YELLOW_CARD, RED_CARD -> dismiss(appearances, event);
            case GOAL -> scoreGoal(appearances, event);
            case SHOT_SAVED -> saveShot(appearances, event);
            case FOUL -> penalizeFoul(appearances, event);
            default -> creditFlatContribution(appearances, event);
        }
    }

    private void substitute(MatchAppearances appearances, MatchEvent event) {
        int minute = event.time().minute();
        Optional<PlayerAppearance> leaving = appearances.primaryOf(event.participants());
        Optional<PlayerAppearance> entering = appearances.secondaryOf(event.participants());
        leaving.ifPresent(appearance -> appearance.leave(minute));
        entering.ifPresent(appearance -> appearance.enter(minute));
    }

    private void removeInjured(MatchAppearances appearances, MatchEvent event) {
        int minute = event.time().minute();
        Optional<PlayerAppearance> injured = appearances.primaryOf(event.participants());
        injured.ifPresent(appearance -> appearance.leave(minute));
    }

    private void dismiss(MatchAppearances appearances, MatchEvent event) {
        int minute = event.time().minute();
        Optional<PlayerAppearance> dismissed = appearances.primaryOf(event.participants());
        dismissed.ifPresent(appearance -> appearance.credit(RatingContribution.CARD, profile.dismissalTenths()));
        dismissed.ifPresent(appearance -> appearance.leave(minute));
    }

    private void scoreGoal(MatchAppearances appearances, MatchEvent event) {
        creditPrimary(appearances, event, RatingContribution.GOAL, profile.goalTenths());
        creditSecondary(appearances, event, RatingContribution.ASSIST, profile.assistTenths());
        MatchSide concedingSide = event.side().opposite();
        penalizeBackLineOnPitch(appearances, concedingSide);
    }

    private void saveShot(MatchAppearances appearances, MatchEvent event) {
        creditPrimary(appearances, event, RatingContribution.SHOT_SAVED, profile.shotSavedTenths());
        creditSecondary(appearances, event, RatingContribution.SAVE, profile.saveTenths());
    }

    private void penalizeFoul(MatchAppearances appearances, MatchEvent event) {
        if (event.detail() instanceof EventDetail.Foul foul) {
            int foulTenths = profile.foulTenthsOf(foul.severity());
            creditPrimary(appearances, event, RatingContribution.FOUL, foulTenths);
            return;
        }
        throw new IllegalStateException("a foul event must carry the foul detail: " + event);
    }

    private void creditFlatContribution(MatchAppearances appearances, MatchEvent event) {
        FlatCredit credit = flatCreditByType.get(event.type());
        if (credit == null) {
            return;
        }
        creditPrimary(appearances, event, credit.contribution(), credit.tenths());
    }

    private void creditPrimary(MatchAppearances appearances, MatchEvent event, RatingContribution contribution,
            int tenths) {
        Optional<PlayerAppearance> primary = appearances.primaryOf(event.participants());
        primary.ifPresent(appearance -> appearance.credit(contribution, tenths));
    }

    private void creditSecondary(MatchAppearances appearances, MatchEvent event, RatingContribution contribution,
            int tenths) {
        Optional<PlayerAppearance> secondary = appearances.secondaryOf(event.participants());
        secondary.ifPresent(appearance -> appearance.credit(contribution, tenths));
    }

    private void penalizeBackLineOnPitch(MatchAppearances appearances, MatchSide concedingSide) {
        List<PlayerAppearance> onPitch = appearances.onPitch(concedingSide);
        for (PlayerAppearance appearance : onPitch) {
            if (isBackLine(appearance)) {
                appearance.credit(RatingContribution.GOAL_CONCEDED, profile.goalConcededTenths());
            }
        }
    }

    private SideOutcome findOutcomeOf(Team team, MatchSide side, List<MatchEvent> playedEvents) {
        int finalMinute = findFinalMinute(playedEvents);
        int goalsFor = countGoals(playedEvents, side);
        MatchSide opponentSide = side.opposite();
        int goalsAgainst = countGoals(playedEvents, opponentSide);
        return new SideOutcome(team.name(), finalMinute, goalsFor, goalsAgainst);
    }

    private int findFinalMinute(List<MatchEvent> playedEvents) {
        if (playedEvents.isEmpty()) {
            return 0;
        }
        int lastIndex = playedEvents.size() - 1;
        MatchEvent lastEvent = playedEvents.get(lastIndex);
        return lastEvent.time().minute();
    }

    private int countGoals(List<MatchEvent> playedEvents, MatchSide side) {
        return (int) playedEvents.stream()
                .filter(event -> event.type() == EventType.GOAL)
                .filter(event -> event.side() == side)
                .count();
    }

    private List<PlayerRating> rateSide(MatchAppearances appearances, MatchSide side, SideOutcome outcome) {
        List<PlayerAppearance> sideAppearances = appearances.inFormationOrder(side);
        return sideAppearances.stream()
                .filter(appearance -> isRated(appearance, outcome))
                .map(appearance -> toRating(appearance, outcome))
                .toList();
    }

    private boolean isRated(PlayerAppearance appearance, SideOutcome outcome) {
        int minutes = appearance.minutesPlayed(outcome.finalMinute());
        return minutes >= profile.minimumRatedMinutes();
    }

    private PlayerRating toRating(PlayerAppearance appearance, SideOutcome outcome) {
        int minutes = appearance.minutesPlayed(outcome.finalMinute());
        int resultTenths = resultTenthsOf(outcome);
        int cleanSheetTenths = cleanSheetTenthsOf(appearance, minutes, outcome);
        int ratingTenths = ratingTenthsOf(appearance, resultTenths, cleanSheetTenths);
        Player player = appearance.player();
        observeBreakdown(appearance, resultTenths, cleanSheetTenths);
        return new PlayerRating(outcome.teamName(), player.name(), player.role(), minutes, ratingTenths);
    }

    private void observeBreakdown(PlayerAppearance appearance, int resultTenths, int cleanSheetTenths) {
        Map<RatingContribution, Integer> tenthsByContribution = new EnumMap<>(RatingContribution.class);
        tenthsByContribution.putAll(appearance.contributions());
        tenthsByContribution.put(RatingContribution.TEAM_RESULT, resultTenths);
        tenthsByContribution.put(RatingContribution.CLEAN_SHEET, cleanSheetTenths);
        Role role = appearance.player().role();
        RatingBreakdown breakdown = new RatingBreakdown(role, tenthsByContribution);
        breakdownObserver.accept(breakdown);
    }

    private int ratingTenthsOf(PlayerAppearance appearance, int resultTenths, int cleanSheetTenths) {
        int rawTenths = profile.baseTenths() + appearance.contributionTenths() + resultTenths + cleanSheetTenths;
        return limitToScale(rawTenths);
    }

    private int resultTenthsOf(SideOutcome outcome) {
        if (outcome.isWin()) {
            return profile.winTenths();
        }
        if (outcome.isLoss()) {
            return profile.lossTenths();
        }
        return NO_CONTRIBUTION;
    }

    private int cleanSheetTenthsOf(PlayerAppearance appearance, int minutes, SideOutcome outcome) {
        boolean keptCleanSheet = outcome.isCleanSheet() && isBackLine(appearance)
                && minutes >= profile.cleanSheetMinutes();
        if (keptCleanSheet) {
            return profile.cleanSheetTenths();
        }
        return NO_CONTRIBUTION;
    }

    private int limitToScale(int tenths) {
        int cappedAbove = Math.min(tenths, profile.highestTenths());
        return Math.max(cappedAbove, profile.lowestTenths());
    }

    private boolean isBackLine(PlayerAppearance appearance) {
        return BACK_LINE_ROLES.contains(appearance.player().role());
    }

    private static void ignoreBreakdown(RatingBreakdown breakdown) {
    }

    private static Map<EventType, FlatCredit> mapFlatCreditByType(RatingProfile profile) {
        FlatCredit yellowCard = new FlatCredit(RatingContribution.CARD, profile.yellowCardTenths());
        FlatCredit ballWon = new FlatCredit(RatingContribution.BALL_WON, profile.ballWonTenths());
        FlatCredit dribble = new FlatCredit(RatingContribution.DRIBBLE, profile.dribbleTenths());
        FlatCredit offside = new FlatCredit(RatingContribution.OFFSIDE, profile.offsideTenths());
        Map<EventType, FlatCredit> creditByType = new EnumMap<>(EventType.class);
        creditByType.put(EventType.YELLOW_CARD, yellowCard);
        creditByType.put(EventType.TACKLE, ballWon);
        creditByType.put(EventType.INTERCEPTION, ballWon);
        creditByType.put(EventType.CLEARANCE, ballWon);
        creditByType.put(EventType.DRIBBLE_COMPLETED, dribble);
        creditByType.put(EventType.OFFSIDE, offside);
        return creditByType;
    }

    private record FlatCredit(RatingContribution contribution, int tenths) {
    }

    private record SideOutcome(String teamName, int finalMinute, int goalsFor, int goalsAgainst) {

        boolean isWin() {
            return goalsFor > goalsAgainst;
        }

        boolean isLoss() {
            return goalsFor < goalsAgainst;
        }

        boolean isCleanSheet() {
            return goalsAgainst == 0;
        }
    }
}
