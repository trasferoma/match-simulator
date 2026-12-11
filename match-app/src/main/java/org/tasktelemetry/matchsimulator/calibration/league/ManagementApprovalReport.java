package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;

public record ManagementApprovalReport(List<SeasonRow> rows, List<ExpectedScore> expectedScores,
        List<GroupObjectives> leagueObjectives, UserCostComparison cost) {

    private static final String COUNTS = "stagioni simulate: %d; con traguardo di classifica uguale al girone: %d;"
            + " con traguardo di coppa al turno 1: %d; con la conferma applicata alla stagione nuova: %d%n";

    public ManagementApprovalReport {
        Objects.requireNonNull(rows, "rows must not be null");
        Objects.requireNonNull(expectedScores, "expected scores must not be null");
        Objects.requireNonNull(leagueObjectives, "league objectives must not be null");
        Objects.requireNonNull(cost, "cost must not be null");
        rows = List.copyOf(rows);
        expectedScores = List.copyOf(expectedScores);
        leagueObjectives = List.copyOf(leagueObjectives);
    }

    public long seasonsWithStandingsTargetEqualToTheGroup() {
        return rows.stream()
                .filter(SeasonRow::standingsTargetIsWholeGroup)
                .count();
    }

    public long seasonsWithCupTargetAtTheFirstTurn() {
        return rows.stream()
                .filter(SeasonRow::cupTargetIsFirstTurn)
                .count();
    }

    public long seasonsWithConfirmationApplied() {
        return rows.stream()
                .filter(SeasonRow::confirmationApplied)
                .count();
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
        String countsText = renderCounts();
        text.append(countsText);
        for (GroupObjectives group : leagueObjectives) {
            String groupText = group.render();
            text.append(groupText);
        }
        String costText = cost.render();
        text.append(costText);
        return text.toString();
    }

    private String renderCounts() {
        long wholeGroup = seasonsWithStandingsTargetEqualToTheGroup();
        long firstTurn = seasonsWithCupTargetAtTheFirstTurn();
        long confirmed = seasonsWithConfirmationApplied();
        int seasonCount = rows.size();
        return String.format(Locale.ROOT, COUNTS, seasonCount, wholeGroup, firstTurn, confirmed);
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
            int roundCount, SeasonObjectivesOutcome objectives, boolean confirmationApplied) {

        private static final String LINE = "seme %d, squadra %-10s %-22s stagione %2d: finale %5.1f, minimo %5.1f,"
                + " massimo %5.1f; motivi:%s"
                + " (motivi contati per difetto in %d giornate su %d)%n";
        private static final String OBJECTIVES_LINE = "    obiettivi: %s; conferma alla stagione nuova: %s%n";
        private static final String YES = "sì";
        private static final String NO = "no";
        private static final double TENTHS_PER_POINT = 10.0;

        public SeasonRow {
            Objects.requireNonNull(userTeam, "user team must not be null");
            Objects.requireNonNull(reasons, "reasons must not be null");
            Objects.requireNonNull(objectives, "objectives must not be null");
            reasons = Map.copyOf(reasons);
        }

        public boolean standingsTargetIsWholeGroup() {
            return objectives.objectives().standingsTargetIsWholeGroup();
        }

        public boolean cupTargetIsFirstTurn() {
            return objectives.objectives().cupTargetIsFirstTurn();
        }

        public String render() {
            String strengthLabel = userTeam.strength().label();
            String teamName = userTeam.name();
            double finalPoints = finalTenths / TENTHS_PER_POINT;
            double minimumPoints = minimumTenths / TENTHS_PER_POINT;
            double maximumPoints = maximumTenths / TENTHS_PER_POINT;
            String reasonsText = renderReasons();
            String valueLine = String.format(Locale.ROOT, LINE, seed, strengthLabel, teamName, seasonNumber,
                    finalPoints, minimumPoints, maximumPoints, reasonsText, roundsWithCupTurn, roundCount);
            String objectivesLine = renderObjectives();
            return valueLine + objectivesLine;
        }

        private String renderObjectives() {
            String objectivesText = objectives.render();
            String confirmationText = confirmationApplied ? YES : NO;
            return String.format(Locale.ROOT, OBJECTIVES_LINE, objectivesText, confirmationText);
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
