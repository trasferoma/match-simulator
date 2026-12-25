package org.tasktelemetry.matchsimulator.engine.motion;

@FunctionalInterface
public interface MotionListener {

    void frameRecorded(MotionFrame frame);
}
