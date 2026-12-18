package org.tasktelemetry.matchsimulator.league.academy;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.generation.PlayerStrengthMeter;

public final class AcademyAdmissionRule {

    private static final Comparator<MeasuredCandidate> STRONGEST_FIRST =
            Comparator.comparingDouble(MeasuredCandidate::strength).reversed();

    private final AcademyProfile profile;
    private final PlayerStrengthMeter strengthMeter;

    public AcademyAdmissionRule(AcademyProfile profile, PlayerStrengthMeter strengthMeter) {
        this.profile = Objects.requireNonNull(profile, "academy profile must not be null");
        this.strengthMeter = Objects.requireNonNull(strengthMeter, "strength meter must not be null");
    }

    public List<Player> admit(List<Player> candidates, double seriesLevel, int placesLeft) {
        if (placesLeft < 0) {
            throw new IllegalArgumentException("places left must not be negative, found " + placesLeft);
        }
        double threshold = seriesLevel - profile.tolerance();
        int admissionLimit = Math.min(profile.maximumAdmitted(), placesLeft);
        return candidates.stream()
                .map(this::measured)
                .filter(candidate -> candidate.strength() >= threshold)
                .sorted(STRONGEST_FIRST)
                .limit(admissionLimit)
                .map(MeasuredCandidate::player)
                .toList();
    }

    private MeasuredCandidate measured(Player player) {
        double strength = strengthMeter.strengthOf(player);
        return new MeasuredCandidate(player, strength);
    }

    private record MeasuredCandidate(Player player, double strength) {
    }
}
