package org.tasktelemetry.matchsimulator.narration.topview;

public interface TopViewListener {

    void segmentReady(MotionSegment segment);

    void matchPaused();

    void matchFinished();
}
