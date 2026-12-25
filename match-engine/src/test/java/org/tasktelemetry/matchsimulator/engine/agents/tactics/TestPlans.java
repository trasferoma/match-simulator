package org.tasktelemetry.matchsimulator.engine.agents.tactics;

import org.tasktelemetry.matchsimulator.engine.TestTeams;
import org.tasktelemetry.matchsimulator.engine.config.agents.GamePlanConfig;
import org.tasktelemetry.matchsimulator.engine.state.TeamOnPitch;
import org.tasktelemetry.matchsimulator.engine.team.Team;

public final class TestPlans {

    private TestPlans() {
    }

    public static SidePlans balanced() {
        GamePlanConfig config = GamePlanConfig.defaults();
        GamePlanCatalog catalog = new GamePlanCatalog(config);
        Team homeTeam = TestTeams.uniformTeam("home", 65);
        Team awayTeam = TestTeams.uniformTeam("away", 65);
        TeamOnPitch home = TeamOnPitch.startingWith(homeTeam);
        TeamOnPitch away = TeamOnPitch.startingWith(awayTeam);
        return new SidePlans(catalog, home, away);
    }
}
