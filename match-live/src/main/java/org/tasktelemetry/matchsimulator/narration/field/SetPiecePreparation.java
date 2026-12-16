package org.tasktelemetry.matchsimulator.narration.field;

import java.util.Objects;

public record SetPiecePreparation(PitchScene scene, boolean decisive) {

    public SetPiecePreparation {
        Objects.requireNonNull(scene, "preparation scene must not be null");
    }

    public static SetPiecePreparation routine(PitchScene scene) {
        return new SetPiecePreparation(scene, false);
    }

    public static SetPiecePreparation decisive(PitchScene scene) {
        return new SetPiecePreparation(scene, true);
    }
}
