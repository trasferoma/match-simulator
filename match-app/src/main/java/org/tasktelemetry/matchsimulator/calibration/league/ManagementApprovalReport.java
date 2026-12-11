package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;

public record ManagementApprovalReport(List<SeasonRow> rows, List<ExpectedScore> expectedScores,
        List<GroupObjectives> leagueObjectives, UserCostComparison cost) {

    private static final String COUNTS = "stagioni simulate: %d; con traguardo di classifica uguale al girone: %d;"
            + " con traguardo di coppa al turno 1: %d; con la conferma applicata alla stagione nuova: %d%n";
    private static final String LEADERS_COUNTS = "stagioni con giocatori dell'utente sul podio dei cannonieri o dei"
            + " portieri: %d; con un vincitore dell'utente: %d%n";
    private static final String SCORERS_DISTRIBUTION = "capocannonieri di tutti i gironi (%d): minimo %d,"
            + " mediana %d, massimo %d gol%n";
    private static final String GOALKEEPERS_DISTRIBUTION = "migliori portieri di tutti i gironi (%d): minimo %.2f,"
            + " mediana %.2f, massimo %.2f gol subiti ogni 90 minuti%n";
    private static final String NO_SCORERS = "capocannonieri di tutti i gironi (0): nessun valore%n";
    private static final String NO_GOALKEEPERS = "migliori portieri di tutti i gironi (0): nessun valore%n";
    private static final double HUNDREDTHS_PER_GOAL = 100.0;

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

    public long seasonsWithUserPlayersOnAPodium() {
        return rows.stream()
                .filter(SeasonRow::hasUserPlayersOnAPodium)
                .count();
    }

    public long seasonsWithAUserWinner() {
        return rows.stream()
                .filter(SeasonRow::hasAUserWinner)
                .count();
    }

    public ValueDistribution topScorerGoalsDistribution() {
        List<Integer> goals = rows.stream()
                .flatMap(row -> row.leaders().topScorerGoals().stream())
                .toList();
        return new ValueDistribution(goals);
    }

    public ValueDistribution bestGoalkeeperValuesDistribution() {
        List<Integer> values = rows.stream()
                .flatMap(row -> row.leaders().bestGoalkeeperHundredths().stream())
                .toList();
        return new ValueDistribution(values);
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
        String leadersText = renderLeaders();
        text.append(leadersText);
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

    private String renderLeaders() {
        long withPodium = seasonsWithUserPlayersOnAPodium();
        long withWinner = seasonsWithAUserWinner();
        String countsText = String.format(Locale.ROOT, LEADERS_COUNTS, withPodium, withWinner);
        String scorersText = renderScorersDistribution();
        String goalkeepersText = renderGoalkeepersDistribution();
        return countsText + scorersText + goalkeepersText;
    }

    private String renderScorersDistribution() {
        ValueDistribution goals = topScorerGoalsDistribution();
        if (goals.isEmpty()) {
            return String.format(Locale.ROOT, NO_SCORERS);
        }
        int count = goals.size();
        int minimum = goals.minimum();
        int median = goals.median();
        int maximum = goals.maximum();
        return String.format(Locale.ROOT, SCORERS_DISTRIBUTION, count, minimum, median, maximum);
    }

    private String renderGoalkeepersDistribution() {
        ValueDistribution values = bestGoalkeeperValuesDistribution();
        if (values.isEmpty()) {
            return String.format(Locale.ROOT, NO_GOALKEEPERS);
        }
        int count = values.size();
        double minimum = values.minimum() / HUNDREDTHS_PER_GOAL;
        double median = values.median() / HUNDREDTHS_PER_GOAL;
        double maximum = values.maximum() / HUNDREDTHS_PER_GOAL;
        return String.format(Locale.ROOT, GOALKEEPERS_DISTRIBUTION, count, minimum, median, maximum);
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
            int roundCount, SeasonObjectivesOutcome objectives, boolean confirmationApplied,
            SeasonLeaders leaders) {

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
            Objects.requireNonNull(leaders, "leaders must not be null");
            reasons = Map.copyOf(reasons);
        }

        public boolean standingsTargetIsWholeGroup() {
            return objectives.objectives().standingsTargetIsWholeGroup();
        }

        public boolean cupTargetIsFirstTurn() {
            return objectives.objectives().cupTargetIsFirstTurn();
        }

        public boolean hasUserPlayersOnAPodium() {
            return leaders.hasUserPlayersOnAPodium();
        }

        public boolean hasAUserWinner() {
            return leaders.hasAUserWinner();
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
            String leadersLine = leaders.render();
            return valueLine + objectivesLine + leadersLine;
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

    public record SeasonLeaders(List<Integer> userScorerPositions, List<Integer> userGoalkeeperPositions,
            int bonusTenths, List<Integer> topScorerGoals, List<Integer> bestGoalkeeperHundredths) {

        private static final String LINE = "    podi dell'utente: cannonieri %s, portieri %s; bonus ricevuto"
                + " (somma delle variazioni registrate, prima dei limiti della scala) %+.1f%n";
        private static final int WINNER_POSITION = 1;
        private static final double TENTHS_PER_POINT = 10.0;

        public SeasonLeaders {
            Objects.requireNonNull(userScorerPositions, "user scorer positions must not be null");
            Objects.requireNonNull(userGoalkeeperPositions, "user goalkeeper positions must not be null");
            Objects.requireNonNull(topScorerGoals, "top scorer goals must not be null");
            Objects.requireNonNull(bestGoalkeeperHundredths, "best goalkeeper values must not be null");
            userScorerPositions = List.copyOf(userScorerPositions);
            userGoalkeeperPositions = List.copyOf(userGoalkeeperPositions);
            topScorerGoals = List.copyOf(topScorerGoals);
            bestGoalkeeperHundredths = List.copyOf(bestGoalkeeperHundredths);
        }

        public boolean hasUserPlayersOnAPodium() {
            return !userScorerPositions.isEmpty() || !userGoalkeeperPositions.isEmpty();
        }

        public boolean hasAUserWinner() {
            return userScorerPositions.contains(WINNER_POSITION) || userGoalkeeperPositions.contains(WINNER_POSITION);
        }

        public String render() {
            double bonusPoints = bonusTenths / TENTHS_PER_POINT;
            return String.format(Locale.ROOT, LINE, userScorerPositions, userGoalkeeperPositions, bonusPoints);
        }
    }

    public record ValueDistribution(List<Integer> values) {

        public ValueDistribution {
            Objects.requireNonNull(values, "values must not be null");
            List<Integer> sorted = new ArrayList<>(values);
            Collections.sort(sorted);
            values = List.copyOf(sorted);
        }

        public boolean isEmpty() {
            return values.isEmpty();
        }

        public int size() {
            return values.size();
        }

        public int minimum() {
            return values.get(0);
        }

        public int median() {
            int middleIndex = values.size() / 2;
            return values.get(middleIndex);
        }

        public int maximum() {
            int lastIndex = values.size() - 1;
            return values.get(lastIndex);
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
