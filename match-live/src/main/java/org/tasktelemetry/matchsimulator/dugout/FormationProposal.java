package org.tasktelemetry.matchsimulator.dugout;

import org.tasktelemetry.matchsimulator.engine.event.Deployment;
import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;

public record FormationProposal(Deployment target, Intervention.FormationChange change, String shiftsText,
        String text) {
}
