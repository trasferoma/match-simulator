package org.tasktelemetry.matchsimulator.calibration.league;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.presentation.StarScaleDeriver;

public final class EvolutionMeasurer {

    private final StarRater starRater;

    public EvolutionMeasurer(StarRater starRater) {
        this.starRater = Objects.requireNonNull(starRater, "star rater must not be null");
    }

    public static EvolutionMeasurer forProfile(LeagueProfile profile) {
        StarScaleDeriver deriver = StarScaleDeriver.standard();
        StarScale scale = deriver.derive(profile);
        StarRater rater = new StarRater(scale);
        return new EvolutionMeasurer(rater);
    }

    public EvolutionMeasure measure(int seasonNumber, Season finished, Season next) {
        Objects.requireNonNull(finished, "finished season must not be null");
        Objects.requireNonNull(next, "next season must not be null");
        League previousLeague = finished.league();
        League nextLeague = next.league();
        List<Player> players = playersOf(previousLeague);
        int[] attributeValues = attributeValuesOf(players);
        double meanAge = meanAgeOf(players);
        double valueDeviation = deviationOf(attributeValues);
        double fiveStarShare = fiveStarShareOf(players);
        double clippedShare = clippedShareOf(attributeValues);
        int retired = countAbsentFrom(previousLeague, nextLeague);
        int arrived = countAbsentFrom(nextLeague, previousLeague);
        return new EvolutionMeasure(seasonNumber, meanAge, retired, arrived, valueDeviation, fiveStarShare,
                clippedShare);
    }

    private List<LeagueTeam> teamsOf(League league) {
        return league.groups().stream()
                .flatMap(group -> group.teams().stream())
                .toList();
    }

    private List<Player> playersOf(League league) {
        return teamsOf(league).stream()
                .map(LeagueTeam::squad)
                .flatMap(squad -> squad.players().stream())
                .toList();
    }

    private int[] attributeValuesOf(List<Player> players) {
        return players.stream()
                .map(Player::attributes)
                .flatMapToInt(this::valuesOf)
                .toArray();
    }

    private IntStream valuesOf(PlayerAttributes attributes) {
        return IntStream.of(attributes.passing(), attributes.dribbling(), attributes.shooting(),
                attributes.tackling(), attributes.positioning(), attributes.pace(), attributes.aerial(),
                attributes.goalkeeping(), attributes.stamina());
    }

    private double meanAgeOf(List<Player> players) {
        return players.stream()
                .mapToInt(Player::age)
                .average()
                .orElseThrow();
    }

    private double deviationOf(int[] values) {
        double mean = Arrays.stream(values).average().orElseThrow();
        double variance = Arrays.stream(values)
                .mapToDouble(value -> squaredDistance(value, mean))
                .average()
                .orElseThrow();
        return Math.sqrt(variance);
    }

    private double squaredDistance(int value, double mean) {
        double distance = value - mean;
        return distance * distance;
    }

    private double fiveStarShareOf(List<Player> players) {
        long fiveStarCount = players.stream()
                .filter(this::isFiveStar)
                .count();
        return (double) fiveStarCount / players.size();
    }

    private boolean isFiveStar(Player player) {
        int stars = starRater.starsOf(player);
        return stars == StarRater.MAX_STARS;
    }

    private double clippedShareOf(int[] values) {
        long clippedCount = Arrays.stream(values)
                .filter(this::isClipped)
                .count();
        return (double) clippedCount / values.length;
    }

    private boolean isClipped(int value) {
        return value == PlayerAttributes.MIN_VALUE || value == PlayerAttributes.MAX_VALUE;
    }

    private int countAbsentFrom(League source, League target) {
        int absent = 0;
        for (LeagueTeam team : teamsOf(source)) {
            LeagueTeam targetTeam = target.teamNamed(team.name());
            absent += countAbsent(team.squad(), targetTeam.squad());
        }
        return absent;
    }

    private int countAbsent(Squad source, Squad target) {
        List<String> targetNames = target.players().stream()
                .map(Player::name)
                .toList();
        long absent = source.players().stream()
                .map(Player::name)
                .filter(name -> !targetNames.contains(name))
                .count();
        return (int) absent;
    }
}
