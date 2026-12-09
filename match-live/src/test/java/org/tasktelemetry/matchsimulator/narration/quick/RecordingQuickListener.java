package org.tasktelemetry.matchsimulator.narration.quick;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;

final class RecordingQuickListener implements QuickStopListener {

    static final String STOPPED = "stopped";
    static final String CHRONICLE = "chronicle";
    static final String FINISHED = "finished";

    private final List<String> calls;
    private final Function<QuickStop, QuickDecision> answer;
    private final List<QuickStop> stops = new ArrayList<>();
    private final List<QuickChronicle> chronicles = new ArrayList<>();

    RecordingQuickListener() {
        this(new ArrayList<>(), stop -> QuickDecision.CONTINUE);
    }

    RecordingQuickListener(List<String> calls, Function<QuickStop, QuickDecision> answer) {
        this.calls = calls;
        this.answer = answer;
    }

    @Override
    public QuickDecision stopped(QuickStop stop) {
        calls.add(STOPPED);
        stops.add(stop);
        return answer.apply(stop);
    }

    @Override
    public void chronicleCaughtUp(QuickChronicle chronicle) {
        calls.add(CHRONICLE);
        chronicles.add(chronicle);
    }

    @Override
    public void matchFinished() {
        calls.add(FINISHED);
    }

    List<String> calls() {
        return calls;
    }

    List<QuickStop> stops() {
        return stops;
    }

    List<QuickChronicle> chronicles() {
        return chronicles;
    }

    List<QuickStopReason> stopReasons() {
        return stops.stream()
                .map(QuickStop::reason)
                .toList();
    }

    long finishedCount() {
        return calls.stream()
                .filter(FINISHED::equals)
                .count();
    }
}
