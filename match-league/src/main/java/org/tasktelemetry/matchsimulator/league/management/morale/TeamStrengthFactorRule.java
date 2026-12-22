package org.tasktelemetry.matchsimulator.league.management.morale;

import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.model.Season;

public final class TeamStrengthFactorRule {

    private static final double NEUTRAL_FACTOR = 1.0;

    private final MoraleProfile profile;
    private final TrainingProfile trainingProfile;
    private final boolean moraleActive;

    private TeamStrengthFactorRule(MoraleProfile profile, TrainingProfile trainingProfile, boolean moraleActive) {
        this.profile = profile;
        this.trainingProfile = trainingProfile;
        this.moraleActive = moraleActive;
    }

    public static TeamStrengthFactorRule standard() {
        MoraleProfile profile = MoraleProfile.defaults();
        return of(profile);
    }

    public static TeamStrengthFactorRule of(MoraleProfile profile) {
        TrainingProfile trainingProfile = TrainingProfile.defaults();
        return of(profile, trainingProfile);
    }

    public static TeamStrengthFactorRule of(MoraleProfile profile, TrainingProfile trainingProfile) {
        Objects.requireNonNull(profile, "morale profile must not be null");
        Objects.requireNonNull(trainingProfile, "training profile must not be null");
        return new TeamStrengthFactorRule(profile, trainingProfile, true);
    }

    public static TeamStrengthFactorRule withoutMorale() {
        MoraleProfile profile = MoraleProfile.defaults();
        TrainingProfile trainingProfile = TrainingProfile.defaults();
        return new TeamStrengthFactorRule(profile, trainingProfile, false);
    }

    public double factorOf(Season season, String teamName) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        requireTeamOfTheLeague(season, teamName);
        double moraleFactor = moraleFactorOf(season, teamName);
        double nextMatchFactor = nextMatchFactorOf(season, teamName);
        return moraleFactor * nextMatchFactor;
    }

    private void requireTeamOfTheLeague(Season season, String teamName) {
        season.league().teamNamed(teamName);
    }

    private double moraleFactorOf(Season season, String teamName) {
        if (!moraleActive) {
            return NEUTRAL_FACTOR;
        }
        TeamMorale morale = season.morale().moraleOf(teamName);
        return profile.factorOf(morale.valueTenths());
    }

    private double nextMatchFactorOf(Season season, String teamName) {
        if (!moraleActive || !isUserTeam(season, teamName)) {
            return NEUTRAL_FACTOR;
        }
        Optional<TrainingChoice> pendingChoice = season.training().pendingChoice();
        return pendingChoice.map(trainingProfile::strengthFactorOf).orElse(NEUTRAL_FACTOR);
    }

    private boolean isUserTeam(Season season, String teamName) {
        Optional<String> userTeam = season.league().userTeam();
        return userTeam.isPresent() && userTeam.get().equals(teamName);
    }
}
