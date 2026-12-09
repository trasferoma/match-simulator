package org.tasktelemetry.matchsimulator.league.simulation;

import java.util.List;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.TeamIncident;
import org.tasktelemetry.matchsimulator.summary.MatchIncident;
import org.tasktelemetry.matchsimulator.summary.MatchSummary;

final class IncidentAttributor {

    List<TeamIncident> attribute(MatchSummary summary, String homeName, String awayName, List<Player> youth) {
        return summary.incidents().stream()
                .filter(incident -> !youth.contains(incident.player()))
                .map(incident -> attributeToTeam(incident, homeName, awayName))
                .toList();
    }

    private TeamIncident attributeToTeam(MatchIncident incident, String homeName, String awayName) {
        String teamName = incident.side() == MatchSide.HOME ? homeName : awayName;
        return new TeamIncident(teamName, incident);
    }
}
