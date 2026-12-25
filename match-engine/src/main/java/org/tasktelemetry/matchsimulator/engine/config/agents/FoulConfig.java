package org.tasktelemetry.matchsimulator.engine.config.agents;

import java.util.Objects;

public record FoulConfig(Challenge challenge, Tackling tackling, double penaltyAreaFactor, Severity severity,
        Cards cards) {

    public FoulConfig {
        Objects.requireNonNull(challenge, "foul probability per challenge must not be null");
        Objects.requireNonNull(tackling, "tackling influence on fouls must not be null");
        Objects.requireNonNull(severity, "foul severity shares must not be null");
        Objects.requireNonNull(cards, "card probabilities must not be null");
    }

    public record Challenge(double ballWon, double beaten, double heldOff) {
    }

    public record Tackling(double neutral, double slope, double lowestFactor, double highestFactor) {
    }

    public record Severity(double lightShare, double hardShare) {
    }

    public record Card(double yellow, double red) {
    }

    public record Cards(Card light, Card hard, Card reckless) {

        public Cards {
            Objects.requireNonNull(light, "cards of a light foul must not be null");
            Objects.requireNonNull(hard, "cards of a hard foul must not be null");
            Objects.requireNonNull(reckless, "cards of a reckless foul must not be null");
        }
    }

    public static FoulConfig defaults() {
        Challenge challenge = new Challenge(0.095, 0.11, 0.075);
        Tackling tackling = new Tackling(0.65, 1, 0.5, 1.5);
        Severity severity = new Severity(0.7, 0.22);
        Card light = new Card(0.04, 0);
        Card hard = new Card(0.3, 0.002);
        Card reckless = new Card(0.65, 0.02);
        Cards cards = new Cards(light, hard, reckless);
        return new FoulConfig(challenge, tackling, 0.2, severity, cards);
    }
}
