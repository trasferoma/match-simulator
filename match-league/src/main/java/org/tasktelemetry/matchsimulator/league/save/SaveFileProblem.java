package org.tasktelemetry.matchsimulator.league.save;

public enum SaveFileProblem {
    NOT_READABLE,
    NOT_JSON,
    MISSING_FIELD,
    WRONG_VALUE_TYPE,
    UNKNOWN_VERSION,
    INVALID_SQUAD,
    INCONSISTENT_CONTENT
}
