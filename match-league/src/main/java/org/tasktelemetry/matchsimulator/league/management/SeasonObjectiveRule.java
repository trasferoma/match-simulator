package org.tasktelemetry.matchsimulator.league.management;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;

public final class SeasonObjectiveRule {

    private final ExpectedPositionRanker expectedPositionRanker;
    private final StandingsImpactProfile profile;

    public SeasonObjectiveRule(ExpectedPositionRanker expectedPositionRanker, StandingsImpactProfile profile) {
        this.expectedPositionRanker = Objects.requireNonNull(expectedPositionRanker,
                "expected position ranker must not be null");
        this.profile = Objects.requireNonNull(profile, "standings impact profile must not be null");
    }

    public static SeasonObjectiveRule standard() {
        ExpectedPositionRanker positionRanker = ExpectedPositionRanker.standard();
        StandingsImpactProfile standingsImpact = ManagementProfile.defaults().standingsImpact();
        return new SeasonObjectiveRule(positionRanker, standingsImpact);
    }

    public SeasonObjective objectiveOf(League league, String userTeam) {
        int expectedPosition = expectedPositionRanker.expectedPositionOf(league, userTeam);
        int groupSize = groupSizeOf(league, userTeam);
        int expectedPlusMargin = expectedPosition + profile.targetMarginPositions();
        int targetPosition = Math.min(groupSize, expectedPlusMargin);
        return new SeasonObjective(expectedPosition, targetPosition, groupSize);
    }

    private int groupSizeOf(League league, String userTeam) {
        LeagueGroup group = league.groups().stream()
                .filter(candidate -> candidate.teamNames().contains(userTeam))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + userTeam));
        return group.teams().size();
    }
}
