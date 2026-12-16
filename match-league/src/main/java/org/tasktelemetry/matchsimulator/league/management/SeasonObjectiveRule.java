package org.tasktelemetry.matchsimulator.league.management;

import java.util.List;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.transition.MovementProfile;

public final class SeasonObjectiveRule {

    private static final int FIRST_POSITION = 1;
    private static final int NO_RELEGATED = 0;

    private final ExpectedPositionRanker expectedPositionRanker;
    private final StandingsImpactProfile profile;
    private final MovementProfile movementProfile;

    public SeasonObjectiveRule(ExpectedPositionRanker expectedPositionRanker, StandingsImpactProfile profile,
            MovementProfile movementProfile) {
        this.expectedPositionRanker = Objects.requireNonNull(expectedPositionRanker,
                "expected position ranker must not be null");
        this.profile = Objects.requireNonNull(profile, "standings impact profile must not be null");
        this.movementProfile = Objects.requireNonNull(movementProfile, "movement profile must not be null");
    }

    public static SeasonObjectiveRule standard() {
        ExpectedPositionRanker positionRanker = ExpectedPositionRanker.standard();
        StandingsImpactProfile standingsImpact = ManagementProfile.defaults().standingsImpact();
        MovementProfile movement = MovementProfile.defaults();
        return new SeasonObjectiveRule(positionRanker, standingsImpact, movement);
    }

    public SeasonObjective objectiveOf(League league, String userTeam) {
        int expectedPosition = expectedPositionRanker.expectedPositionOf(league, userTeam);
        LeagueGroup group = groupOf(league, userTeam);
        int groupSize = group.teams().size();
        int lastSafePosition = groupSize - relegatedFrom(league, group);
        int targetPosition = targetPositionOf(expectedPosition, lastSafePosition);
        return new SeasonObjective(expectedPosition, targetPosition, groupSize);
    }

    private int targetPositionOf(int expectedPosition, int lastSafePosition) {
        int expectedPlusMargin = expectedPosition + profile.targetMarginPositions();
        int safeTarget = Math.min(expectedPlusMargin, lastSafePosition);
        int oneBeforeExpected = expectedPosition - 1;
        int target = Math.max(safeTarget, oneBeforeExpected);
        return Math.max(FIRST_POSITION, target);
    }

    private int relegatedFrom(League league, LeagueGroup group) {
        List<LeagueGroup> groups = league.groups();
        LeagueGroup lowest = groups.get(groups.size() - 1);
        boolean isLowestSeries = group.groupId().equals(lowest.groupId());
        return isLowestSeries ? NO_RELEGATED : movementProfile.promotedPerBoundary();
    }

    private LeagueGroup groupOf(League league, String userTeam) {
        return league.groups().stream()
                .filter(candidate -> candidate.teamNames().contains(userTeam))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unknown team: " + userTeam));
    }
}
