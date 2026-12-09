package org.tasktelemetry.matchsimulator.coach.lineup;

import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.engine.team.Team;

final class TeamStrength {

    private static final int OUTFIELD_COUNT = Team.STARTERS_COUNT - 1;

    private final RosterRanking ranking;

    public TeamStrength(RosterRanking ranking) {
        this.ranking = ranking;
    }

    public double of(Squad squad) {
        return of(squad.players());
    }

    public double of(List<Player> players) {
        Player bestGoalkeeper = pickBestGoalkeeper(players);
        List<Player> bestOutfield = pickBestOutfield(players, bestGoalkeeper);
        double outfieldTotal = sumMovementAverages(bestOutfield);
        double goalkeeping = bestGoalkeeper.attributes().goalkeeping();
        return (outfieldTotal + goalkeeping) / Team.STARTERS_COUNT;
    }

    private List<Player> pickBestOutfield(List<Player> players, Player bestGoalkeeper) {
        List<Player> outfield = ranking.bestFirstOutfield(players);
        if (outfield.size() >= OUTFIELD_COUNT) {
            return outfield.subList(0, OUTFIELD_COUNT);
        }
        if (players.size() < Team.STARTERS_COUNT) {
            throw new IllegalArgumentException("a squad needs at least " + OUTFIELD_COUNT
                    + " outfield players to measure its strength, found " + outfield.size());
        }
        int missing = OUTFIELD_COUNT - outfield.size();
        List<Player> spareGoalkeepers = listSpareGoalkeepersBestFirst(players, bestGoalkeeper);
        List<Player> fillers = spareGoalkeepers.subList(0, missing);
        return Stream.concat(outfield.stream(), fillers.stream()).toList();
    }

    private List<Player> listSpareGoalkeepersBestFirst(List<Player> players, Player bestGoalkeeper) {
        Comparator<Player> byMovementDescending = Comparator
                .comparingDouble((Player player) -> player.attributes().movementAverage())
                .reversed();
        return players.stream()
                .filter(player -> player.role() == Role.GOALKEEPER)
                .filter(player -> !player.equals(bestGoalkeeper))
                .sorted(byMovementDescending)
                .toList();
    }

    private Player pickBestGoalkeeper(List<Player> players) {
        List<Player> goalkeepers = ranking.bestFirstIn(players, Role.GOALKEEPER);
        if (goalkeepers.isEmpty()) {
            return ranking.bestInGoalFirst(players).getFirst();
        }
        return goalkeepers.getFirst();
    }

    private double sumMovementAverages(List<Player> players) {
        return players.stream()
                .mapToDouble(player -> player.attributes().movementAverage())
                .sum();
    }
}
