package org.tasktelemetry.matchsimulator.league.economy;

import java.util.Objects;

import org.tasktelemetry.matchsimulator.league.model.Fixture;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.standings.StandingsCalculator;

public final class RivalryRule {

    private final RevenueProfile revenue;
    private final int zonePositions;
    private final StandingsCalculator standingsCalculator;

    private RivalryRule(RevenueProfile revenue, int zonePositions, StandingsCalculator standingsCalculator) {
        this.revenue = revenue;
        this.zonePositions = zonePositions;
        this.standingsCalculator = standingsCalculator;
    }

    public static RivalryRule of(RevenueProfile revenue, int promotedPerBoundary) {
        Objects.requireNonNull(revenue, "revenue profile must not be null");
        ProfileValueUtility.requirePositive("promoted per boundary", promotedPerBoundary);
        int zonePositions = promotedPerBoundary + revenue.rivalryZoneExtraPositions();
        StandingsCalculator standingsCalculator = new StandingsCalculator();
        return new RivalryRule(revenue, zonePositions, standingsCalculator);
    }

    public boolean isRivalry(Season season, Fixture fixture, int round) {
        SeriesLadder ladder = SeriesLadder.of(season.league());
        LeagueGroup group = ladder.groupOf(fixture.home());
        if (!isInLastRounds(group, round)) {
            return false;
        }
        StandingsBeforeRound table = StandingsBeforeRound.of(standingsCalculator, season, group, round);
        boolean contendPromotion = ladder.hasPromotion(group) && bothInPromotionZone(table, fixture);
        boolean contendRelegation = ladder.hasRelegation(group) && bothInRelegationZone(table, fixture);
        boolean closeInPoints = areCloseInPoints(table, fixture);
        return contendPromotion || contendRelegation || closeInPoints;
    }

    private boolean isInLastRounds(LeagueGroup group, int round) {
        int roundCount = group.calendar().roundCount();
        int firstRivalryRound = roundCount - revenue.rivalryRounds() + 1;
        return round >= firstRivalryRound;
    }

    private boolean bothInPromotionZone(StandingsBeforeRound table, Fixture fixture) {
        int homePosition = table.positionOf(fixture.home());
        int awayPosition = table.positionOf(fixture.away());
        return homePosition <= zonePositions && awayPosition <= zonePositions;
    }

    private boolean bothInRelegationZone(StandingsBeforeRound table, Fixture fixture) {
        int homePosition = table.positionOf(fixture.home());
        int awayPosition = table.positionOf(fixture.away());
        int firstRelegationPosition = table.teamCount() - zonePositions + 1;
        return homePosition >= firstRelegationPosition && awayPosition >= firstRelegationPosition;
    }

    private boolean areCloseInPoints(StandingsBeforeRound table, Fixture fixture) {
        int homePoints = table.pointsOf(fixture.home());
        int awayPoints = table.pointsOf(fixture.away());
        int gap = Math.abs(homePoints - awayPoints);
        return gap <= revenue.rivalryPointsGap();
    }
}
