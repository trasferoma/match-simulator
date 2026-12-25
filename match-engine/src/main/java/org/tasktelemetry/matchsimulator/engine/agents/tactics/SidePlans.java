package org.tasktelemetry.matchsimulator.engine.agents.tactics;

import java.util.EnumMap;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;

public final class SidePlans {

    private final GamePlanCatalog catalog;
    private final Map<MatchSide, TeamOnPitch> teams = new EnumMap<>(MatchSide.class);
    private final Map<MatchSide, GamePlan> plans = new EnumMap<>(MatchSide.class);

    public SidePlans(GamePlanCatalog catalog, TeamOnPitch home, TeamOnPitch away) {
        this.catalog = Objects.requireNonNull(catalog, "game plan catalog must not be null");
        field(MatchSide.HOME, home);
        field(MatchSide.AWAY, away);
    }

    public void field(MatchSide side, TeamOnPitch team) {
        Objects.requireNonNull(team, "team on the pitch must not be null");
        teams.put(side, team);
        GamePlan plan = catalog.planOf(team.style());
        plans.put(side, plan);
    }

    public TeamOnPitch teamOf(MatchSide side) {
        return teams.get(side);
    }

    public GamePlan planOf(MatchSide side) {
        return plans.get(side);
    }
}
