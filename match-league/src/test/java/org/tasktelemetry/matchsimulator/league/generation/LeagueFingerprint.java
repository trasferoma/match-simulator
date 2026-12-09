package org.tasktelemetry.matchsimulator.league.generation;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;

public final class LeagueFingerprint {

    private LeagueFingerprint() {
    }

    public static String digestOf(League league) {
        List<String> lines = linesOf(league);
        String text = String.join("\n", lines);
        return sha256Of(text);
    }

    public static List<String> linesOf(League league) {
        List<String> lines = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            lines.add("group " + group.groupId());
            lines.addAll(teamLinesOf(group));
            lines.addAll(calendarLinesOf(group));
        }
        return lines;
    }

    public static List<String> playerLinesOf(Squad squad) {
        return squad.players().stream()
                .map(LeagueFingerprint::playerLine)
                .toList();
    }

    private static List<String> teamLinesOf(LeagueGroup group) {
        List<String> lines = new ArrayList<>();
        for (LeagueTeam team : group.teams()) {
            Squad squad = team.squad();
            lines.add("team " + squad.name() + " " + team.tier() + " coach " + squad.coach().name() + " "
                    + squad.coach().attributes().tacticalReading());
            lines.addAll(playerLinesOf(squad));
        }
        return lines;
    }

    private static List<String> calendarLinesOf(LeagueGroup group) {
        List<String> lines = new ArrayList<>();
        int roundCount = group.calendar().roundCount();
        for (int round = 1; round <= roundCount; round++) {
            List<Fixture> fixtures = group.calendar().fixturesOf(round);
            lines.add("round " + round + " " + fixtures.stream()
                    .map(fixture -> fixture.home() + "-" + fixture.away())
                    .toList());
        }
        return lines;
    }

    private static String playerLine(Player player) {
        PlayerAttributes values = player.attributes();
        return player.name() + " " + player.role() + " " + player.age() + " "
                + values.passing() + "," + values.dribbling() + "," + values.shooting() + ","
                + values.tackling() + "," + values.positioning() + "," + values.pace() + ","
                + values.aerial() + "," + values.goalkeeping() + "," + values.stamina();
    }

    private static String sha256Of(String text) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}
