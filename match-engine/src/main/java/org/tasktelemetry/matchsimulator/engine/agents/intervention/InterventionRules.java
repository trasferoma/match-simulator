package org.tasktelemetry.matchsimulator.engine.agents.intervention;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.intervention.Intervention;
import org.tasktelemetry.matchsimulator.engine.intervention.RefusalReason;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.FormationChangeRule;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.SectorMoveRule;
import org.tasktelemetry.matchsimulator.engine.resolution.lineup.VoluntarySubstitutionRule;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;

public final class InterventionRules {

    private final VoluntarySubstitutionRule substitutions;
    private final SectorMoveRule sectorMoves;
    private final FormationChangeRule formationChanges;

    public InterventionRules(VoluntarySubstitutionRule substitutions, SectorMoveRule sectorMoves,
            FormationChangeRule formationChanges) {
        this.substitutions = Objects.requireNonNull(substitutions, "substitution rule must not be null");
        this.sectorMoves = Objects.requireNonNull(sectorMoves, "sector move rule must not be null");
        this.formationChanges = Objects.requireNonNull(formationChanges, "formation change rule must not be null");
    }

    public Optional<RefusalReason> refusalOf(TeamOnPitch team, Intervention intervention) {
        return switch (intervention) {
            case Intervention.StyleChange change -> styleRefusalOf(team, change);
            case Intervention.VoluntarySubstitution request -> substitutions.refusalOf(team, request);
            case Intervention.SectorMove request -> sectorMoves.refusalOf(team, request);
            case Intervention.FormationChange request -> formationChanges.refusalOf(team, request);
        };
    }

    public TeamOnPitch teamAfter(TeamOnPitch team, Intervention intervention) {
        return switch (intervention) {
            case Intervention.StyleChange change -> team.withStyle(change.style());
            case Intervention.VoluntarySubstitution request -> substitutions.substitute(team, request);
            case Intervention.SectorMove request -> sectorMoves.move(team, request);
            case Intervention.FormationChange request -> formationChanges.change(team, request);
        };
    }

    private Optional<RefusalReason> styleRefusalOf(TeamOnPitch team, Intervention.StyleChange change) {
        if (team.style() == change.style()) {
            return Optional.of(RefusalReason.STYLE_ALREADY_IN_USE);
        }
        return Optional.empty();
    }
}
