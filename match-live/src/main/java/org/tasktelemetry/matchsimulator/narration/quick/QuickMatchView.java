package org.tasktelemetry.matchsimulator.narration.quick;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BooleanSupplier;

import org.tasktelemetry.matchsimulator.engine.event.EventType;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.live.MatchObserver;
import org.tasktelemetry.matchsimulator.message.UserMessages;
import org.tasktelemetry.matchsimulator.narration.ChronicleMode;
import org.tasktelemetry.matchsimulator.narration.MatchSetups;
import org.tasktelemetry.matchsimulator.narration.NarratedEventFilter;
import org.tasktelemetry.matchsimulator.narration.NarrationContext;
import org.tasktelemetry.matchsimulator.narration.Narrator;
import org.tasktelemetry.matchsimulator.narration.PitchDrawing;
import org.tasktelemetry.matchsimulator.narration.PitchView;
import org.tasktelemetry.matchsimulator.narration.TeamNames;

public final class QuickMatchView implements MatchObserver {

    private final Narrator narrator;
    private final PitchDrawing pitchDrawing;
    private final NarratedEventFilter eventFilter;
    private final UserMessages messages;
    private final Opening opening;
    private final QuickStopDetector detector;
    private final BooleanSupplier dugoutPending;
    private final boolean dugoutOpensAtHalfTime;
    private final QuickStopListener listener;
    private final List<MatchEvent> happenedEvents = new ArrayList<>();
    private final List<List<MatchEvent>> heldBackDeliveries = new ArrayList<>();

    public QuickMatchView(Wording wording, Opening opening, QuickStopDetector detector,
            BooleanSupplier dugoutPending, QuickStopListener listener) {
        this(wording, opening, detector, dugoutPending, false, listener);
    }

    public QuickMatchView(Wording wording, Opening opening, QuickStopDetector detector,
            BooleanSupplier dugoutPending, boolean dugoutOpensAtHalfTime, QuickStopListener listener) {
        Objects.requireNonNull(wording, "wording must not be null");
        this.narrator = wording.narrator();
        this.pitchDrawing = wording.pitchDrawing();
        this.eventFilter = wording.eventFilter();
        this.messages = wording.messages();
        this.opening = Objects.requireNonNull(opening, "opening must not be null");
        this.detector = Objects.requireNonNull(detector, "detector must not be null");
        this.dugoutPending = Objects.requireNonNull(dugoutPending, "dugout pending must not be null");
        this.dugoutOpensAtHalfTime = dugoutOpensAtHalfTime;
        this.listener = Objects.requireNonNull(listener, "listener must not be null");
    }

    @Override
    public void eventsHappened(List<MatchEvent> newEvents) {
        rememberHappened(newEvents);
        if (hasShootoutEvent(newEvents)) {
            tellShootoutStep(newEvents);
            return;
        }
        if (!detector.hasStoppingEvent(newEvents)) {
            return;
        }
        Optional<QuickStopReason> reason = findStoppingReason(newEvents);
        if (reason.isEmpty() || isDugoutPending() || isHalfTimeHandedToTheDugout(reason.get())) {
            holdBack(newEvents);
            return;
        }
        QuickStopReason stoppingReason = reason.get();
        stopForTheUser(stoppingReason, newEvents);
    }

    @Override
    public void matchFinished() {
        publishHeldBack();
        announceMatchFinished();
    }

    public void catchUpForPause() {
        publishHeldBack();
    }

    private void rememberHappened(List<MatchEvent> newEvents) {
        happenedEvents.addAll(newEvents);
    }

    private boolean hasShootoutEvent(List<MatchEvent> delivery) {
        return delivery.stream()
                .anyMatch(this::isShootoutEvent);
    }

    private boolean isShootoutEvent(MatchEvent event) {
        EventType type = event.type();
        return type.isShootout();
    }

    private Optional<QuickStopReason> findStoppingReason(List<MatchEvent> delivery) {
        return detector.reasonOf(delivery);
    }

    private boolean isHalfTimeHandedToTheDugout(QuickStopReason reason) {
        return dugoutOpensAtHalfTime && reason == QuickStopReason.HALF_TIME;
    }

    private boolean isDugoutPending() {
        return dugoutPending.getAsBoolean();
    }

    private void holdBack(List<MatchEvent> delivery) {
        heldBackDeliveries.add(delivery);
    }

    private void stopForTheUser(QuickStopReason reason, List<MatchEvent> delivery) {
        publishHeldBack();
        QuickStop stop = composeStop(reason, delivery);
        listener.stopped(stop);
    }

    private void tellShootoutStep(List<MatchEvent> delivery) {
        publishHeldBack();
        List<List<MatchEvent>> deliveries = List.of(delivery);
        QuickChronicle step = composeChronicle(deliveries);
        listener.shootoutStepTold(step);
    }

    private void publishHeldBack() {
        if (heldBackDeliveries.isEmpty()) {
            return;
        }
        QuickChronicle chronicle = composeChronicle(heldBackDeliveries);
        heldBackDeliveries.clear();
        listener.chronicleCaughtUp(chronicle);
    }

    private void announceMatchFinished() {
        listener.matchFinished();
    }

    private QuickStop composeStop(QuickStopReason reason, List<MatchEvent> delivery) {
        NarrationContext context = readContext();
        String title = messages.text(reason);
        PitchView view = findViewAfterTheLastOf(delivery, context);
        List<String> lines = tellDelivery(delivery, context);
        return new QuickStop(reason, title, view, lines);
    }

    private QuickChronicle composeChronicle(List<List<MatchEvent>> deliveries) {
        NarrationContext context = readContext();
        List<MatchEvent> lastDelivery = lastOf(deliveries);
        PitchView view = findViewAfterTheLastOf(lastDelivery, context);
        List<String> lines = tellDeliveries(deliveries, context);
        return new QuickChronicle(view, lines);
    }

    private NarrationContext readContext() {
        TeamNames teamNames = opening.teamNames();
        MatchSetups openingSetups = opening.setups();
        return new NarrationContext(happenedEvents, teamNames, openingSetups);
    }

    private PitchView findViewAfterTheLastOf(List<MatchEvent> delivery, NarrationContext context) {
        MatchEvent last = lastOf(delivery);
        return pitchDrawing.view(last, last, context);
    }

    private <T> T lastOf(List<T> items) {
        int lastIndex = items.size() - 1;
        return items.get(lastIndex);
    }

    private List<String> tellDeliveries(List<List<MatchEvent>> deliveries, NarrationContext context) {
        List<String> lines = new ArrayList<>();
        for (List<MatchEvent> delivery : deliveries) {
            List<String> deliveryLines = tellDelivery(delivery, context);
            lines.addAll(deliveryLines);
        }
        return lines;
    }

    private List<String> tellDelivery(List<MatchEvent> delivery, NarrationContext context) {
        List<MatchEvent> narratedEvents = eventFilter.select(delivery, ChronicleMode.DEFAULT);
        List<String> lines = new ArrayList<>();
        for (MatchEvent event : narratedEvents) {
            List<String> eventLines = tellEvent(event, context);
            lines.addAll(eventLines);
        }
        return lines;
    }

    private List<String> tellEvent(MatchEvent event, NarrationContext context) {
        String eventLine = narrator.narrateEventLine(event, context);
        Optional<String> goalContextLine = narrator.narrateGoalContextLine(event, context);
        if (goalContextLine.isEmpty()) {
            return List.of(eventLine);
        }
        String contextLine = goalContextLine.get();
        return List.of(eventLine, contextLine);
    }

    public record Wording(Narrator narrator, PitchDrawing pitchDrawing, NarratedEventFilter eventFilter,
            UserMessages messages) {

        public Wording {
            Objects.requireNonNull(narrator, "narrator must not be null");
            Objects.requireNonNull(pitchDrawing, "pitch drawing must not be null");
            Objects.requireNonNull(eventFilter, "event filter must not be null");
            Objects.requireNonNull(messages, "messages must not be null");
        }
    }

    public record Opening(TeamNames teamNames, MatchSetups setups) {

        public Opening {
            Objects.requireNonNull(teamNames, "team names must not be null");
            Objects.requireNonNull(setups, "opening setups must not be null");
        }
    }
}
