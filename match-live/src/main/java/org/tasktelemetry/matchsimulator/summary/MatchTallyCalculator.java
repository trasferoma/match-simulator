package org.tasktelemetry.matchsimulator.summary;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.MatchSide;
import org.tasktelemetry.matchsimulator.engine.event.EventDetail;
import org.tasktelemetry.matchsimulator.engine.event.MatchEvent;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

public final class MatchTallyCalculator {

    public MatchTallies calculate(List<MatchEvent> events, Team home, Team away) {
        Objects.requireNonNull(events, "events must not be null");
        Objects.requireNonNull(home, "home team must not be null");
        Objects.requireNonNull(away, "away team must not be null");
        MatchAppearances appearances = MatchAppearances.of(home, away);
        Map<MatchSide, SideGoalkeeper> goalkeepers = placeStartingGoalkeepers(appearances, home, away);
        PlayedMatch played = PlayedMatch.of(events);
        applyEvents(appearances, goalkeepers, played.events());
        int finalMinute = played.finalMinute();
        closeGoalkeepers(goalkeepers, finalMinute);
        List<PlayerTally> homeTallies = tallySide(appearances, MatchSide.HOME, home, finalMinute);
        List<PlayerTally> awayTallies = tallySide(appearances, MatchSide.AWAY, away, finalMinute);
        return new MatchTallies(homeTallies, awayTallies);
    }

    private Map<MatchSide, SideGoalkeeper> placeStartingGoalkeepers(MatchAppearances appearances, Team home,
            Team away) {
        SideGoalkeeper homeGoalkeeper = startingGoalkeeperOf(appearances, MatchSide.HOME, home);
        SideGoalkeeper awayGoalkeeper = startingGoalkeeperOf(appearances, MatchSide.AWAY, away);
        Map<MatchSide, SideGoalkeeper> goalkeepers = new EnumMap<>(MatchSide.class);
        goalkeepers.put(MatchSide.HOME, homeGoalkeeper);
        goalkeepers.put(MatchSide.AWAY, awayGoalkeeper);
        return goalkeepers;
    }

    private SideGoalkeeper startingGoalkeeperOf(MatchAppearances appearances, MatchSide side, Team team) {
        Player goalkeeper = team.starters().stream()
                .filter(starter -> isStartingGoalkeeper(team, starter))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException(team.name() + " has no starting goalkeeper"));
        PlayerAppearance appearance = appearances.find(side, goalkeeper).orElseThrow();
        return SideGoalkeeper.startingWith(appearance);
    }

    private boolean isStartingGoalkeeper(Team team, Player starter) {
        return team.sectorOfStarter(starter) == Role.GOALKEEPER;
    }

    private void applyEvents(MatchAppearances appearances, Map<MatchSide, SideGoalkeeper> goalkeepers,
            List<MatchEvent> events) {
        for (MatchEvent event : events) {
            applyEvent(appearances, goalkeepers, event);
        }
    }

    private void applyEvent(MatchAppearances appearances, Map<MatchSide, SideGoalkeeper> goalkeepers,
            MatchEvent event) {
        switch (event.type()) {
            case SUBSTITUTION -> substitute(appearances, goalkeepers, event);
            case PLAYER_MOVED -> moveWithinPitch(appearances, goalkeepers, event);
            case INJURY, SECOND_YELLOW_CARD, RED_CARD -> removeFromPitch(appearances, goalkeepers, event);
            case GOAL -> scoreGoal(appearances, goalkeepers, event);
            default -> {
            }
        }
    }

    private void substitute(MatchAppearances appearances, Map<MatchSide, SideGoalkeeper> goalkeepers,
            MatchEvent event) {
        removeFromPitch(appearances, goalkeepers, event);
        int minute = event.time().minute();
        Optional<PlayerAppearance> entering = appearances.secondaryOf(event.participants());
        entering.ifPresent(appearance -> appearance.enter(minute));
        entering.ifPresent(appearance -> placeInGoalIfAssigned(goalkeepers, event, appearance));
    }

    private void moveWithinPitch(MatchAppearances appearances, Map<MatchSide, SideGoalkeeper> goalkeepers,
            MatchEvent event) {
        Optional<PlayerAppearance> moved = appearances.primaryOf(event.participants());
        moved.ifPresent(appearance -> placeInGoalIfAssigned(goalkeepers, event, appearance));
    }

    private void removeFromPitch(MatchAppearances appearances, Map<MatchSide, SideGoalkeeper> goalkeepers,
            MatchEvent event) {
        int minute = event.time().minute();
        SideGoalkeeper goalkeeper = goalkeepers.get(event.side());
        Optional<PlayerAppearance> leaving = appearances.primaryOf(event.participants());
        leaving.ifPresent(appearance -> goalkeeper.release(appearance, minute));
        leaving.ifPresent(appearance -> appearance.leave(minute));
    }

    private void placeInGoalIfAssigned(Map<MatchSide, SideGoalkeeper> goalkeepers, MatchEvent event,
            PlayerAppearance appearance) {
        if (isAssignedToTheGoal(event)) {
            int minute = event.time().minute();
            SideGoalkeeper goalkeeper = goalkeepers.get(event.side());
            goalkeeper.takeOver(appearance, minute);
        }
    }

    private boolean isAssignedToTheGoal(MatchEvent event) {
        return event.detail() instanceof EventDetail.LineupChange change && change.sector() == Role.GOALKEEPER;
    }

    private void scoreGoal(MatchAppearances appearances, Map<MatchSide, SideGoalkeeper> goalkeepers,
            MatchEvent event) {
        Optional<PlayerAppearance> scorer = appearances.primaryOf(event.participants());
        scorer.ifPresent(PlayerAppearance::scoreGoal);
        MatchSide concedingSide = event.side().opposite();
        SideGoalkeeper concedingGoalkeeper = goalkeepers.get(concedingSide);
        concedingGoalkeeper.concedeGoal();
    }

    private void closeGoalkeepers(Map<MatchSide, SideGoalkeeper> goalkeepers, int finalMinute) {
        for (SideGoalkeeper goalkeeper : goalkeepers.values()) {
            goalkeeper.close(finalMinute);
        }
    }

    private List<PlayerTally> tallySide(MatchAppearances appearances, MatchSide side, Team team,
            int finalMinute) {
        String teamName = team.name();
        return appearances.inFormationOrder(side).stream()
                .filter(PlayerAppearance::hasEntered)
                .map(appearance -> toTally(appearance, teamName, finalMinute))
                .toList();
    }

    private PlayerTally toTally(PlayerAppearance appearance, String teamName, int finalMinute) {
        Player player = appearance.player();
        int minutes = appearance.minutesPlayed(finalMinute);
        return new PlayerTally(teamName, player.name(), minutes, appearance.goalsScored(),
                appearance.goalkeeperMinutes(), appearance.goalsConceded());
    }
}
