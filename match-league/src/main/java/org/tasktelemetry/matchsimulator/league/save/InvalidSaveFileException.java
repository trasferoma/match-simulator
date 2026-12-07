package org.tasktelemetry.matchsimulator.league.save;

import java.util.Objects;

public final class InvalidSaveFileException extends RuntimeException {

    private final SaveFileProblem problem;

    InvalidSaveFileException(SaveFileProblem problem, String message, Throwable cause) {
        super(message, cause);
        this.problem = Objects.requireNonNull(problem, "save file problem must not be null");
    }

    public SaveFileProblem problem() {
        return problem;
    }
}
