package org.tasktelemetry.matchsimulator.league.management.morale;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Season;

public final class TeamStrengthFactorRule {

    private static final double NEUTRAL_FACTOR = 1.0;

    private final MoraleProfile profile;
    private final boolean moraleActive;

    private TeamStrengthFactorRule(MoraleProfile profile, boolean moraleActive) {
        this.profile = profile;
        this.moraleActive = moraleActive;
    }

    public static TeamStrengthFactorRule standard() {
        MoraleProfile profile = MoraleProfile.defaults();
        return of(profile);
    }

    public static TeamStrengthFactorRule of(MoraleProfile profile) {
        Objects.requireNonNull(profile, "morale profile must not be null");
        return new TeamStrengthFactorRule(profile, true);
    }

    public static TeamStrengthFactorRule withoutMorale() {
        MoraleProfile profile = MoraleProfile.defaults();
        return new TeamStrengthFactorRule(profile, false);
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
        // TODO JESTER fattore temporaneo di Riposo e Allenamento Extra: specifica successiva
        return NEUTRAL_FACTOR;
    }
}
