package org.tasktelemetry.matchsimulator.league.management;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Ambition;
import org.tasktelemetry.matchsimulator.league.model.League;

public final class AmbitionClassifier {

    private final ExpectedPositionRanker expectedPositionRanker;
    private final AmbitionProfile profile;

    public AmbitionClassifier(ExpectedPositionRanker expectedPositionRanker, AmbitionProfile profile) {
        this.expectedPositionRanker = Objects.requireNonNull(expectedPositionRanker,
                "expected position ranker must not be null");
        this.profile = Objects.requireNonNull(profile, "ambition profile must not be null");
    }

    public static AmbitionClassifier standard() {
        ExpectedPositionRanker positionRanker = ExpectedPositionRanker.standard();
        AmbitionProfile ambitionProfile = AmbitionProfile.defaults();
        return new AmbitionClassifier(positionRanker, ambitionProfile);
    }

    public Ambition ambitionOf(League league, String teamName) {
        int expectedPosition = expectedPositionRanker.expectedPositionOf(league, teamName);
        int groupSize = teamsPerGroupOf(league);
        return profile.ambitionAt(expectedPosition, groupSize);
    }

    private int teamsPerGroupOf(League league) {
        return league.groups().get(0).teams().size();
    }
}
