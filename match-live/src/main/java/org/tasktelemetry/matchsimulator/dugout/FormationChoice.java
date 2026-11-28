package org.tasktelemetry.matchsimulator.dugout;

import org.tasktelemetry.matchsimulator.engine.event.Deployment;

public record FormationChoice(Deployment formation, String label) {
}
