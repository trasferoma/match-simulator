package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserTeam;
import org.tasktelemetry.matchsimulator.calibration.league.ManagementApprovalReport.UserTeamStrength;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageMood;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageProfile;
import org.tasktelemetry.matchsimulator.league.management.message.ManagementMessageReason;
import org.tasktelemetry.matchsimulator.league.management.message.PositionUpsetProfile;

public record ManagementMessageReport(ManagementMessageProfile profile, ManagementBenchConfig config,
        List<Integer> swingMinTenths, List<MessageSeason> seasons) {

    private static final String THRESHOLDS = "soglie in uso: sorpresa di coppa %.2f; campionato %.2f;"
            + " finale di coppa %.2f;"
            + " capolista: scarto %d posizioni dopo almeno %d giornate; posizioni: distanza %d posizioni dopo"
            + " almeno %d giornate; soglie del totale (punti): %s%n";
    private static final String SETUP = "stagioni per catena: %d; semi: %s; stagioni simulate per soglia: %d%n";
    private static final String BLOCK = "%n== soglia del totale: %.1f punti ==%n";
    private static final String TEAM = "squadra %s: stagioni %d; messaggi a stagione: media %.2f (%s), massimo %d (%s);"
            + " stagioni senza messaggi: %.0f%% (%s); dopo un turno di coppa: totale %d, a stagione %.2f%n";
    private static final String REASON_LINE = "    motivo %-38s totale %4d; a stagione %.2f%n";
    private static final String MOOD_LINE = "    tono %-14s totale %4d; a stagione %.2f%n";
    private static final String TARGET = "%nobiettivo della SPEC (orientamento): media fra %.1f e %.1f messaggi a"
            + " stagione, nessuna stagione oltre %d, almeno %.0f%% di stagioni senza messaggi; nessuna soglia di"
            + " arresto; misura attesa: 10 stagioni di fila su almeno 3 semi%n";
    private static final String UNDERESTIMATE = "nota: dopo ogni giornata il selettore è chiamato una volta; se nella"
            + " stessa chiamata si chiude un turno di coppa dell'utente si usa solo quello di coppa, quindi una"
            + " giornata coincidente con un turno può perdere un messaggio di campionato (sottostima)%n";
    private static final String WITHIN = "ok";
    private static final String OUTSIDE = "fuori";
    private static final double MINIMUM_MEAN = 0.5;
    private static final double MAXIMUM_MEAN = 1.5;
    private static final int MAXIMUM_PER_SEASON = 4;
    private static final double MINIMUM_QUOTA_WITHOUT_MESSAGES = 0.2;
    private static final double PERCENT = 100.0;
    private static final double TENTHS_PER_POINT = 10.0;

    public ManagementMessageReport {
        Objects.requireNonNull(profile, "profile must not be null");
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(swingMinTenths, "swing minimum tenths must not be null");
        Objects.requireNonNull(seasons, "seasons must not be null");
        swingMinTenths = List.copyOf(swingMinTenths);
        seasons = List.copyOf(seasons);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        String thresholdsText = renderThresholds();
        text.append(thresholdsText);
        String setupText = renderSetup();
        text.append(setupText);
        for (int minTenths : swingMinTenths) {
            String blockText = renderBlock(minTenths);
            text.append(blockText);
        }
        double minimumQuotaPercent = MINIMUM_QUOTA_WITHOUT_MESSAGES * PERCENT;
        String targetText = String.format(Locale.ROOT, TARGET, MINIMUM_MEAN, MAXIMUM_MEAN, MAXIMUM_PER_SEASON,
                minimumQuotaPercent);
        text.append(targetText);
        String underestimateText = String.format(Locale.ROOT, UNDERESTIMATE);
        text.append(underestimateText);
        return text.toString();
    }

    private String renderThresholds() {
        double cupSurprise = profile.cupTieMinSurprise();
        double league = profile.leagueMilestoneMinFactor();
        double cup = profile.cupMilestoneMinFactor();
        int leaderGap = profile.leaderMinGap();
        int leaderRounds = profile.leaderMinRounds();
        PositionUpsetProfile positionUpset = profile.positionUpset();
        int positionGap = positionUpset.minGap();
        int positionRounds = positionUpset.minRounds();
        List<Double> swingPoints = swingMinPoints();
        return String.format(Locale.ROOT, THRESHOLDS, cupSurprise, league, cup, leaderGap, leaderRounds,
                positionGap, positionRounds, swingPoints);
    }

    private List<Double> swingMinPoints() {
        return swingMinTenths.stream()
                .map(this::pointsOf)
                .toList();
    }

    private double pointsOf(int tenths) {
        return tenths / TENTHS_PER_POINT;
    }

    private String renderSetup() {
        int seasonsPerChain = config.seasonsPerChain();
        List<Long> seeds = config.seeds();
        int seasonCount = seasons.size() / swingMinTenths.size();
        return String.format(Locale.ROOT, SETUP, seasonsPerChain, seeds, seasonCount);
    }

    private String renderBlock(int minTenths) {
        double points = pointsOf(minTenths);
        String head = String.format(Locale.ROOT, BLOCK, points);
        StringBuilder text = new StringBuilder(head);
        for (UserTeamStrength strength : UserTeamStrength.values()) {
            List<MessageSeason> own = seasonsOf(minTenths, strength);
            String teamText = renderTeam(strength, own);
            text.append(teamText);
        }
        return text.toString();
    }

    private String renderTeam(UserTeamStrength strength, List<MessageSeason> own) {
        int count = own.size();
        IntSummaryStatistics totals = own.stream()
                .mapToInt(MessageSeason::total)
                .summaryStatistics();
        long withoutMessages = own.stream()
                .filter(MessageSeason::hasNoMessages)
                .count();
        int cupTurnMessages = own.stream()
                .mapToInt(MessageSeason::cupTurnMessages)
                .sum();
        double mean = totals.getAverage();
        int maximum = totals.getMax();
        double quota = (double) withoutMessages / count;
        double cupTurnPerSeason = (double) cupTurnMessages / count;
        String meanVerdict = verdictOf(mean >= MINIMUM_MEAN && mean <= MAXIMUM_MEAN);
        String maximumVerdict = verdictOf(maximum <= MAXIMUM_PER_SEASON);
        String quotaVerdict = verdictOf(quota >= MINIMUM_QUOTA_WITHOUT_MESSAGES);
        String strengthLabel = strength.label();
        double quotaPercent = quota * PERCENT;
        String head = String.format(Locale.ROOT, TEAM, strengthLabel, count, mean, meanVerdict, maximum,
                maximumVerdict, quotaPercent, quotaVerdict, cupTurnMessages, cupTurnPerSeason);
        String reasonsText = renderReasons(own);
        String moodsText = renderMoods(own);
        return head + reasonsText + moodsText;
    }

    private String verdictOf(boolean withinTarget) {
        return withinTarget ? WITHIN : OUTSIDE;
    }

    private List<MessageSeason> seasonsOf(int minTenths, UserTeamStrength strength) {
        return seasons.stream()
                .filter(season -> season.swingMinTenths() == minTenths)
                .filter(season -> season.userTeam().strength() == strength)
                .toList();
    }

    private String renderReasons(List<MessageSeason> own) {
        StringBuilder text = new StringBuilder();
        int count = own.size();
        for (ManagementMessageReason reason : ManagementMessageReason.values()) {
            int total = own.stream()
                    .mapToInt(season -> season.countOf(reason))
                    .sum();
            double perSeason = (double) total / count;
            String line = String.format(Locale.ROOT, REASON_LINE, reason, total, perSeason);
            text.append(line);
        }
        return text.toString();
    }

    private String renderMoods(List<MessageSeason> own) {
        StringBuilder text = new StringBuilder();
        int count = own.size();
        for (ManagementMessageMood mood : ManagementMessageMood.values()) {
            int total = own.stream()
                    .mapToInt(season -> season.countOfMood(mood))
                    .sum();
            double perSeason = (double) total / count;
            String line = String.format(Locale.ROOT, MOOD_LINE, mood, total, perSeason);
            text.append(line);
        }
        return text.toString();
    }

    public record MessageSeason(long seed, UserTeam userTeam, int seasonNumber, int swingMinTenths,
            Map<ManagementMessageReason, Integer> reasons, int cupTurnMessages) {

        public MessageSeason {
            Objects.requireNonNull(userTeam, "user team must not be null");
            Objects.requireNonNull(reasons, "reasons must not be null");
            reasons = Map.copyOf(reasons);
        }

        public int total() {
            return reasons.values().stream()
                    .mapToInt(Integer::intValue)
                    .sum();
        }

        public boolean hasNoMessages() {
            return total() == 0;
        }

        public int countOf(ManagementMessageReason reason) {
            return reasons.getOrDefault(reason, 0);
        }

        public int countOfMood(ManagementMessageMood mood) {
            return reasons.entrySet().stream()
                    .filter(entry -> entry.getKey().mood() == mood)
                    .mapToInt(Map.Entry::getValue)
                    .sum();
        }
    }
}
