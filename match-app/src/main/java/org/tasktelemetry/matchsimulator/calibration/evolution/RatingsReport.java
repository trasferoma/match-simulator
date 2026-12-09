package org.tasktelemetry.matchsimulator.calibration.evolution;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.summary.RatingContribution;

public record RatingsReport(int seasons, List<RoleRatingStatistics> roles, RatingTargets targets,
        List<RoleContributions> contributions) {

    private static final double TENTHS_PER_POINT = 10.0;
    private static final double PERCENT = 100.0;
    private static final String HEADING = "Pagelle di %d stagioni complete (registro del solo campionato)%n";
    private static final String ROLE_LINE = "%-10s voti %d | media %.2f | dispersione %.2f | minimo %.1f"
            + " | massimo %.1f | voti fra %.1f e %.1f: %.1f%% | senza voto %d su %d (%.1f%%)"
            + " | correlazione livello-pagella %s (su %d giocatori)%n";
    private static final String CONTRIBUTION_HEADING = "contributi medi per giocatore-partita (decimi di voto)%n";
    private static final String CONTRIBUTION_LINE = "%-10s partite %d";
    private static final String CONTRIBUTION_ENTRY = " | %s %+.2f";
    private static final String CRITERION_LINE = "criterio %s: %s -> %s%n";
    private static final String MEAN_CRITERION = "media fra i limiti di partenza";
    private static final String RANGE_CRITERION = "quota minima dei voti nell'intervallo";
    private static final String CORRELATION_FORMAT = "%.3f";
    private static final String NO_CORRELATION = "non calcolabile";
    private static final String HOLDS = "regge";
    private static final String DOES_NOT_HOLD = "NON REGGE";

    public RatingsReport {
        Objects.requireNonNull(roles, "roles must not be null");
        Objects.requireNonNull(targets, "targets must not be null");
        Objects.requireNonNull(contributions, "contributions must not be null");
        roles = List.copyOf(roles);
        contributions = List.copyOf(contributions);
    }

    public boolean holds() {
        return roles.stream()
                .allMatch(this::holdsForRole);
    }

    public String render() {
        StringBuilder text = new StringBuilder();
        String heading = String.format(Locale.ROOT, HEADING, seasons);
        text.append(heading);
        for (RoleRatingStatistics role : roles) {
            String roleLine = renderRole(role);
            text.append(roleLine);
        }
        for (RoleRatingStatistics role : roles) {
            String criteria = renderCriteria(role);
            text.append(criteria);
        }
        String contributionSection = renderContributions();
        text.append(contributionSection);
        return text.toString();
    }

    private String renderContributions() {
        StringBuilder text = new StringBuilder();
        String heading = String.format(Locale.ROOT, CONTRIBUTION_HEADING);
        text.append(heading);
        for (RoleContributions roleContributions : contributions) {
            String line = renderContributionsOf(roleContributions);
            text.append(line);
        }
        return text.toString();
    }

    private String renderContributionsOf(RoleContributions roleContributions) {
        String start = String.format(Locale.ROOT, CONTRIBUTION_LINE, roleContributions.role(),
                roleContributions.playerMatches());
        StringBuilder line = new StringBuilder(start);
        Map<RatingContribution, Double> averages = roleContributions.averageTenths();
        for (RatingContribution contribution : RatingContribution.values()) {
            double average = averages.get(contribution);
            String entry = String.format(Locale.ROOT, CONTRIBUTION_ENTRY, contribution, average);
            line.append(entry);
        }
        line.append(System.lineSeparator());
        return line.toString();
    }

    private boolean holdsForRole(RoleRatingStatistics role) {
        boolean meanHolds = targets.meanHolds(role.meanTenths());
        boolean rangeHolds = targets.shareInRangeHolds(role.shareInRange());
        return meanHolds && rangeHolds;
    }

    private String renderRole(RoleRatingStatistics role) {
        double mean = role.meanTenths() / TENTHS_PER_POINT;
        double deviation = role.deviationTenths() / TENTHS_PER_POINT;
        double minimum = role.minimumTenths() / TENTHS_PER_POINT;
        double maximum = role.maximumTenths() / TENTHS_PER_POINT;
        double rangeFloor = targets.rangeFloorTenths() / TENTHS_PER_POINT;
        double rangeCeiling = targets.rangeCeilingTenths() / TENTHS_PER_POINT;
        double shareInRangePercent = role.shareInRange() * PERCENT;
        double withoutVotePercent = role.shareWithoutVote() * PERCENT;
        String correlation = correlationText(role);
        return String.format(Locale.ROOT, ROLE_LINE, role.role(), role.votes(), mean, deviation, minimum, maximum,
                rangeFloor, rangeCeiling, shareInRangePercent, role.playersWithoutVote(), role.players(),
                withoutVotePercent, correlation, role.correlatedPlayers());
    }

    private String correlationText(RoleRatingStatistics role) {
        if (!role.hasCorrelation()) {
            return NO_CORRELATION;
        }
        return String.format(Locale.ROOT, CORRELATION_FORMAT, role.correlation());
    }

    private String renderCriteria(RoleRatingStatistics role) {
        boolean meanHolds = targets.meanHolds(role.meanTenths());
        boolean rangeHolds = targets.shareInRangeHolds(role.shareInRange());
        String meanVerdict = verdictOf(meanHolds);
        String rangeVerdict = verdictOf(rangeHolds);
        String meanLine = String.format(Locale.ROOT, CRITERION_LINE, role.role(), MEAN_CRITERION, meanVerdict);
        String rangeLine = String.format(Locale.ROOT, CRITERION_LINE, role.role(), RANGE_CRITERION, rangeVerdict);
        return meanLine + rangeLine;
    }

    private String verdictOf(boolean holds) {
        return holds ? HOLDS : DOES_NOT_HOLD;
    }
}
