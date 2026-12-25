package org.tasktelemetry.matchsimulator.engine;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.InterventionResult;
import org.tasktelemetry.matchsimulator.engine.intervention.PreviewVerdict;

public interface PlayableMatch {

    void step();

    InterventionResult apply(Intervention intervention);

    List<PreviewVerdict> previewInterventions(List<Intervention> requests);

    boolean isFinished();

    boolean isBallLive();

    List<MatchEvent> events();
}
