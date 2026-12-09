package org.tasktelemetry.matchsimulator.narration.quick;

public interface QuickStopListener {

    QuickDecision stopped(QuickStop stop);

    void chronicleCaughtUp(QuickChronicle chronicle);

    void matchFinished();
}
