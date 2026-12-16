package org.tasktelemetry.matchsimulator.summary.report;

import java.util.List;
import java.util.Objects;

public record MatchRatingsView(Team home, Team away, String emptyText) {

    public MatchRatingsView {
        Objects.requireNonNull(home, "ratings view home team must not be null");
        Objects.requireNonNull(away, "ratings view away team must not be null");
        Objects.requireNonNull(emptyText, "ratings view empty text must not be null");
    }

    public boolean hasRatings() {
        return !home.lines().isEmpty() || !away.lines().isEmpty();
    }

    public record Team(String teamName, List<Line> lines) {

        public Team {
            Objects.requireNonNull(teamName, "ratings view team name must not be null");
            Objects.requireNonNull(lines, "ratings view lines must not be null");
            lines = List.copyOf(lines);
        }
    }

    public record Line(String playerName, String roleText, String minutesText, String ratingText, boolean best,
            boolean bestOfTeam) {

        public Line(String playerName, String roleText, String minutesText, String ratingText, boolean best) {
            this(playerName, roleText, minutesText, ratingText, best, best);
        }

        public Line {
            Objects.requireNonNull(playerName, "ratings view player name must not be null");
            Objects.requireNonNull(roleText, "ratings view role text must not be null");
            Objects.requireNonNull(minutesText, "ratings view minutes text must not be null");
            Objects.requireNonNull(ratingText, "ratings view rating text must not be null");
        }
    }
}
