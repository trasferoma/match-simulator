package org.tasktelemetry.matchsimulator.engine.agents.movement;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.agents.pitch.PitchAgents;
import org.tasktelemetry.matchsimulator.engine.config.agents.BlockConfig;
import org.tasktelemetry.matchsimulator.engine.team.Role;

public final class FormationSpots {

    private static final List<Role> LINES_FROM_THE_BACK = List.of(Role.DEFENDER, Role.MIDFIELDER, Role.FORWARD);

    private final BlockConfig config;

    public FormationSpots(BlockConfig config) {
        this.config = Objects.requireNonNull(config, "block configuration must not be null");
    }

    public void assign(PitchAgents agents, MatchSide side) {
        List<List<PitchAgents.Agent>> lines = LINES_FROM_THE_BACK.stream()
                .map(sector -> membersOf(agents, side, sector))
                .filter(line -> !line.isEmpty())
                .toList();
        int widest = lines.stream()
                .mapToInt(List::size)
                .max()
                .orElse(0);
        for (int index = 0; index < lines.size(); index++) {
            double depthShare = depthShareOf(index, lines.size());
            List<PitchAgents.Agent> line = lines.get(index);
            spread(line, depthShare, widest);
        }
    }

    private List<PitchAgents.Agent> membersOf(PitchAgents agents, MatchSide side, Role sector) {
        return agents.all().stream()
                .filter(agent -> agent.side() == side && agent.sector() == sector)
                .toList();
    }

    private double depthShareOf(int index, int lines) {
        return lines == 1 ? 0 : index / (double) (lines - 1);
    }

    private void spread(List<PitchAgents.Agent> line, double depthShare, int widest) {
        int men = line.size();
        double span = spanOf(men, widest);
        for (int index = 0; index < men; index++) {
            double widthShare = widthShareOf(index, men, span);
            line.get(index).takeSpot(depthShare, widthShare);
        }
    }

    private double spanOf(int men, int widest) {
        if (men == widest) {
            return 1;
        }
        double natural = (men - 1) * config.size().lineGapShare();
        return Math.min(1, natural);
    }

    private double widthShareOf(int index, int men, double span) {
        if (men == 1) {
            return 0;
        }
        int gaps = men - 1;
        return span * (2 * index - gaps) / (2 * gaps);
    }
}
