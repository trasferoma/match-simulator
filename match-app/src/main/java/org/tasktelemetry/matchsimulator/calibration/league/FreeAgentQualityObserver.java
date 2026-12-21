package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.market.FreeAgent;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;

public final class FreeAgentQualityObserver {

    private static final int FIRST_SERIES = 1;
    private static final double NO_FREE_AGENT_LEVEL = 0.0;

    private final PlayerValuer valuer;
    private final int seasonNumber;
    private final List<Double> seriesLevels;
    private final Map<Integer, Integer> poolAtStart;
    private final List<Round> rounds = new ArrayList<>();

    private FreeAgentQualityObserver(PlayerValuer valuer, int seasonNumber, List<Double> seriesLevels,
            TransferMarket startMarket) {
        this.valuer = valuer;
        this.seasonNumber = seasonNumber;
        this.seriesLevels = seriesLevels;
        this.poolAtStart = countBySeries(startMarket.freeAgents());
    }

    public static FreeAgentQualityObserver start(Season season, PlayerValuer valuer) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(valuer, "player valuer must not be null");
        List<Double> seriesLevels = meanLevelsOfTheSeries(season.league(), valuer);
        return new FreeAgentQualityObserver(valuer, season.seasonNumber(), seriesLevels, season.market());
    }

    public void afterRound(Season season) {
        TransferMarket market = season.market();
        if (!market.isOpen()) {
            return;
        }
        List<FreeAgent> freeAgents = market.freeAgents();
        Map<SeriesRole, Double> bestLevels = bestLevelsOf(freeAgents);
        Map<Role, Double> bestOverall = bestOverallLevelsOf(freeAgents);
        int transfers = market.lastTransfers().size();
        Round round = new Round(bestLevels, bestOverall, freeAgents.size(), transfers);
        rounds.add(round);
    }

    public Observation result() {
        List<Round> observedRounds = List.copyOf(rounds);
        return new Observation(seasonNumber, poolAtStart, observedRounds);
    }

    private Map<Integer, Integer> countBySeries(List<FreeAgent> freeAgents) {
        Map<Integer, Integer> counts = new LinkedHashMap<>();
        for (int series = FIRST_SERIES; series <= seriesLevels.size(); series++) {
            counts.put(series, 0);
        }
        for (FreeAgent freeAgent : freeAgents) {
            double level = valuer.levelFractionOf(freeAgent.player());
            int series = seriesOf(level);
            counts.merge(series, 1, Integer::sum);
        }
        return counts;
    }

    private Map<SeriesRole, Double> bestLevelsOf(List<FreeAgent> freeAgents) {
        Map<SeriesRole, Double> bestLevels = new LinkedHashMap<>();
        for (int series = FIRST_SERIES; series <= seriesLevels.size(); series++) {
            for (Role role : Role.values()) {
                SeriesRole key = new SeriesRole(series, role);
                bestLevels.put(key, NO_FREE_AGENT_LEVEL);
            }
        }
        for (FreeAgent freeAgent : freeAgents) {
            Player player = freeAgent.player();
            double level = valuer.levelFractionOf(player);
            int series = seriesOf(level);
            SeriesRole key = new SeriesRole(series, player.role());
            bestLevels.merge(key, level, Math::max);
        }
        return bestLevels;
    }

    private Map<Role, Double> bestOverallLevelsOf(List<FreeAgent> freeAgents) {
        Map<Role, Double> bestLevels = new LinkedHashMap<>();
        for (Role role : Role.values()) {
            bestLevels.put(role, NO_FREE_AGENT_LEVEL);
        }
        for (FreeAgent freeAgent : freeAgents) {
            Player player = freeAgent.player();
            double level = valuer.levelFractionOf(player);
            bestLevels.merge(player.role(), level, Math::max);
        }
        return bestLevels;
    }

    private int seriesOf(double level) {
        int closest = FIRST_SERIES;
        double closestDistance = Double.MAX_VALUE;
        for (int series = FIRST_SERIES; series <= seriesLevels.size(); series++) {
            double seriesLevel = seriesLevels.get(series - FIRST_SERIES);
            double distance = Math.abs(seriesLevel - level);
            if (distance < closestDistance) {
                closest = series;
                closestDistance = distance;
            }
        }
        return closest;
    }

    private static List<Double> meanLevelsOfTheSeries(League league, PlayerValuer valuer) {
        Map<String, List<Double>> levelsByDivision = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            List<Double> levels = levelsByDivision.computeIfAbsent(group.division(), division -> new ArrayList<>());
            List<Double> groupLevels = levelsOfTheGroup(group, valuer);
            levels.addAll(groupLevels);
        }
        return levelsByDivision.values().stream()
                .map(FreeAgentQualityObserver::meanOf)
                .toList();
    }

    private static List<Double> levelsOfTheGroup(LeagueGroup group, PlayerValuer valuer) {
        return group.teams().stream()
                .map(LeagueTeam::squad)
                .flatMap(squad -> squad.players().stream())
                .map(valuer::levelFractionOf)
                .toList();
    }

    private static double meanOf(List<Double> levels) {
        return levels.stream()
                .mapToDouble(Double::doubleValue)
                .average()
                .orElseThrow();
    }

    public record SeriesRole(int series, Role role) {
    }

    public record Round(Map<SeriesRole, Double> bestLevels, Map<Role, Double> bestOverall, int freeAgents,
            int transfers) {

        public Round {
            Objects.requireNonNull(bestLevels, "best levels must not be null");
            Objects.requireNonNull(bestOverall, "best overall levels must not be null");
            bestLevels = Map.copyOf(bestLevels);
            bestOverall = Map.copyOf(bestOverall);
        }
    }

    public record Observation(int seasonNumber, Map<Integer, Integer> poolAtStartBySeries, List<Round> rounds) {

        public Observation {
            Objects.requireNonNull(poolAtStartBySeries, "pool at start must not be null");
            Objects.requireNonNull(rounds, "rounds must not be null");
            poolAtStartBySeries = Map.copyOf(poolAtStartBySeries);
            rounds = List.copyOf(rounds);
        }
    }
}
