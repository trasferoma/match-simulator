package org.tasktelemetry.matchsimulator.narration.field;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;

@FunctionalInterface
public interface SetPiecePreparer {

    SetPiecePreparations prepare(List<MatchEvent> events, List<PitchScene> scenes);

    static SetPiecePreparer none() {
        return (events, scenes) -> SetPiecePreparations.none();
    }
}
