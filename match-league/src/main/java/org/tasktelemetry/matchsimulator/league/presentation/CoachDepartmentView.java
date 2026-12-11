package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.DepartmentGrader;

public record CoachDepartmentView(String title, int grade, int maxGrade) {

    public CoachDepartmentView {
        Objects.requireNonNull(title, "coach department title must not be null");
        requireGradeWithinScale(grade, maxGrade);
    }

    private static void requireGradeWithinScale(int grade, int maxGrade) {
        if (maxGrade <= 0) {
            throw new IllegalArgumentException("coach department max grade must be positive, found " + maxGrade);
        }
        if (grade < DepartmentGrader.LOWEST_GRADE || grade > maxGrade) {
            throw new IllegalArgumentException("coach department grade must be within "
                    + DepartmentGrader.LOWEST_GRADE + " and the max grade " + maxGrade + ", found " + grade);
        }
    }
}
