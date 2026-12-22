package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;

public record CoachView(String title, List<CoachDepartmentView> departments, String moraleLine,
        CoachCalendarView calendar, List<TrainingButtonView> trainingButtons) {

    public CoachView {
        Objects.requireNonNull(title, "coach title must not be null");
        Objects.requireNonNull(departments, "coach departments must not be null");
        Objects.requireNonNull(moraleLine, "coach morale line must not be null");
        Objects.requireNonNull(calendar, "coach calendar must not be null");
        Objects.requireNonNull(trainingButtons, "coach training buttons must not be null");
        departments = List.copyOf(departments);
        trainingButtons = List.copyOf(trainingButtons);
    }
}
