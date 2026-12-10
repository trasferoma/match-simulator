package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;

public record ManagementApprovalReport(List<SeasonRow> rows, List<ExpectedScore> expectedScores,
        UserCostComparison cost) {

    public ManagementApprovalReport {
        Objects.requireNonNull(rows, "rows must not be null");
        Objects.requireNonNull(expectedScores, "expected scores must not be null");
        Objects.requireNonNull(cost, "cost must not be null");
        rows = List.copyOf(rows);
        expectedScores = List.copyOf(expectedScores);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        for (SeasonRow row : rows) {
            String rowText = row.render();
            text.append(rowText);
        }
        for (ExpectedScore expectedScore : expectedScores) {
            String expectedScoreText = expectedScore.render();
            text.append(expectedScoreText);
        }
        String costText = cost.render();
        text.append(costText);
        return text.toString();
    }

    public enum UserTeamStrength {
        STRONGEST("più forte"),
        MEDIUM("media"),
        WEAKEST("più debole");

        private final String label;

        UserTeamStrength(String label) {
            this.label = label;
        }

        public String label() {
            return label;
        }
    }

    public record UserTeam(UserTeamStrength strength, String name) {

        public UserTeam {
            Objects.requireNonNull(strength, "strength must not be null");
            Objects.requireNonNull(name, "name must not be null");
        }
    }

    public record SeasonRow(long seed, UserTeam userTeam, int seasonNumber, int finalTenths, int minimumTenths,
            int maximumTenths, Map<ApprovalReason, Integer> reasons, int roundsWithCupTurn,
            int roundCount) {

        private static final String LINE = "seme %d, squadra %-10s %-22s stagione %2d: finale %5.1f, minimo %5.1f,"
                + " massimo %5.1f; motivi:%s"
                + " (motivi contati per difetto in %d giornate su %d)%n";
        private static final double TENTHS_PER_POINT = 10.0;

        public SeasonRow {
            Objects.requireNonNull(userTeam, "user team must not be null");
            Objects.requireNonNull(reasons, "reasons must not be null");
            reasons = Map.copyOf(reasons);
        }

        public String render() {
            String strengthLabel = userTeam.strength().label();
            String teamName = userTeam.name();
            double finalPoints = finalTenths / TENTHS_PER_POINT;
            double minimumPoints = minimumTenths / TENTHS_PER_POINT;
            double maximumPoints = maximumTenths / TENTHS_PER_POINT;
            String reasonsText = renderReasons();
            return String.format(Locale.ROOT, LINE, seed, strengthLabel, teamName, seasonNumber, finalPoints,
                    minimumPoints, maximumPoints, reasonsText, roundsWithCupTurn, roundCount);
        }

        private String renderReasons() {
            StringBuilder text = new StringBuilder();
            for (ApprovalReason reason : ApprovalReason.values()) {
                int count = reasons.getOrDefault(reason, 0);
                if (count > 0) {
                    text.append(' ').append(reason).append('=').append(count);
                }
            }
            return text.toString();
        }
    }

    public record ExpectedScore(long seed, double strongestAgainstWeakest) {

        private static final String LINE = "seme %d: punteggio atteso medio della squadra più forte contro la più"
                + " debole del primo girone: %.3f%n";

        public String render() {
            return String.format(Locale.ROOT, LINE, seed, strongestAgainstWeakest);
        }
    }

    public record UserCostComparison(double withoutUserMillis, double withUserMillis, int repetitions) {

        private static final String LINE = "Stagione senza utente: %9.0f ms; con utente: %9.0f ms; rapporto: %.3f"
                + " (media di %d misure)%n";

        public double ratio() {
            return withUserMillis / withoutUserMillis;
        }

        public String render() {
            double ratio = ratio();
            return String.format(Locale.ROOT, LINE, withoutUserMillis, withUserMillis, ratio, repetitions);
        }
    }
}
