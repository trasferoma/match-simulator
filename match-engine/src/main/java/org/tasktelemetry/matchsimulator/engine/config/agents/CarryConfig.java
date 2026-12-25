package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.List;
import java.util.Objects;

public record CarryConfig(Steering steering, Keeping keeping, Course course) {

    public CarryConfig {
        Objects.requireNonNull(steering, "carry steering must not be null");
        Objects.requireNonNull(keeping, "ball keeping configuration must not be null");
        Objects.requireNonNull(course, "carrier course configuration must not be null");
    }

    public record Heading(double forward, double sideways) {
    }

    public record Steering(
            List<Heading> headings,
            double lookahead,
            double keeperLookahead,
            double switchMargin,
            double speedShare,
            double edgeMargin) {

        public Steering {
            headings = List.copyOf(headings);
        }
    }

    public record Keeping(
            double bias,
            double base,
            double room,
            double roomGain,
            double skillGain,
            double floor,
            double ceiling,
            double calmPassMargin) {
    }

    public record Course(
            double nearDistance,
            double attackedDistance,
            double leastMovement,
            int releaseSteps,
            int releaseSpreadSteps) {
    }

    public static CarryConfig defaults() {
        Heading straight = new Heading(1, 0);
        Heading halfRight = new Heading(0.766, 0.643);
        Heading halfLeft = new Heading(0.766, -0.643);
        Heading right = new Heading(0.174, 0.985);
        Heading left = new Heading(0.174, -0.985);
        Heading backRight = new Heading(-0.5, 0.866);
        Heading backLeft = new Heading(-0.5, -0.866);
        Heading standing = new Heading(0, 0);
        List<Heading> headings = List.of(straight, halfRight, halfLeft, right, left, backRight, backLeft, standing);
        Steering steering = new Steering(headings, 6, 2, 0.025, 0.65, 1);
        Keeping keeping = new Keeping(-0.006, 0.1, 9, 0.85, 0.12, 0.05, 0.9, 0.01);
        Course course = new Course(6.5, 3.5, 0.5, 10, 5);
        return new CarryConfig(steering, keeping, course);
    }
}
