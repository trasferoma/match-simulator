package org.tasktelemetry.matchsimulator.league.academy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalDouble;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.generation.PlayerStrengthMeter;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;

public final class SeriesLevelMeter {

    private final PlayerStrengthMeter strengthMeter;

    public SeriesLevelMeter(PlayerStrengthMeter strengthMeter) {
        this.strengthMeter = Objects.requireNonNull(strengthMeter, "strength meter must not be null");
    }

    public static SeriesLevelMeter standard() {
        PlayerStrengthMeter strengthMeter = PlayerStrengthMeter.standard();
        return new SeriesLevelMeter(strengthMeter);
    }

    public Map<String, Double> levelsOf(League league) {
        List<String> divisions = league.groups().stream()
                .map(LeagueGroup::division)
                .distinct()
                .toList();
        Map<String, Double> levelByDivision = new LinkedHashMap<>();
        for (String division : divisions) {
            List<Player> players = playersOfDivision(league, division);
            OptionalDouble level = meanStrengthOf(players);
            if (level.isPresent()) {
                double meanLevel = level.getAsDouble();
                levelByDivision.put(division, meanLevel);
            }
        }
        return levelByDivision;
    }

    private List<Player> playersOfDivision(League league, String division) {
        return league.groups().stream()
                .filter(group -> group.division().equals(division))
                .flatMap(group -> group.teams().stream())
                .map(LeagueTeam::squad)
                .flatMap(squad -> squad.players().stream())
                .toList();
    }

    private OptionalDouble meanStrengthOf(List<Player> players) {
        return players.stream()
                .mapToDouble(strengthMeter::strengthOf)
                .average();
    }
}
