package org.tasktelemetry.matchsimulator.narration.field;

import java.util.List;

import org.tasktelemetry.matchsimulator.narration.highlights.HighlightBeat;

public interface FullMatchListener {

    void beatsReady(List<HighlightBeat> beats);

    void matchFinished();

    void matchPaused();
}
