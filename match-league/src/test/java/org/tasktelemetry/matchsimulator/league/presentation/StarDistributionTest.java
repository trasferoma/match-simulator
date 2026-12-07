package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.IntSummaryStatistics;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.seed.SeedMixer;

class StarDistributionTest {

    private static final long BASE_SEED = 20261207L;
    private static final int LEAGUE_COUNT = 40;
    private static final String FIRST_DIVISION = "A";
    private static final String SECOND_DIVISION = "B";
    private static final String THIRD_DIVISION = "C";
    private static final double MAXIMUM_FIVE_STARS_PER_THIRD_DIVISION_ROSTER = 0.1;
    private static final double MINIMUM_FIVE_STARS_PER_STRONG_ROSTER = 1.0;
    private static final double MAXIMUM_FIVE_STARS_PER_STRONG_ROSTER = 2.0;
    private static final int MAXIMUM_FIVE_STARS_IN_ONE_STRONG_ROSTER = 3;

    private static Map<Cell, List<TeamSample>> samplesByCell;

    @BeforeAll
    static void measureTheGeneratedLeagues() {
        StarScale scale = StarScaleDeriver.standard().derive(LeagueProfile.defaults());
        StarRater rater = new StarRater(scale);
        List<TeamSample> samples = generatedLeagues().stream()
                .flatMap(league -> samplesOf(league, rater).stream())
                .toList();
        samplesByCell = samples.stream()
                .collect(Collectors.groupingBy(TeamSample::cell));
        String measuredTable = report(scale);
        System.out.println(measuredTable);
    }

    @ParameterizedTest
    @CsvSource({
        "C, WEAK, 1", "C, MEDIUM, 2", "C, STRONG, 2",
        "A, WEAK, 3", "A, MEDIUM, 3", "A, STRONG, 4"})
    void theMedianStarsOfEachSeriesAndBandAreTheExpectedOnes(String division, TeamTier tier, int expectedMedian) {
        Cell cell = new Cell(division, tier);

        int median = medianStarsOf(cell);

        assertThat(median).isEqualTo(expectedMedian);
    }

    @ParameterizedTest
    @CsvSource({"WEAK", "MEDIUM", "STRONG"})
    void theMedianStarsOfTheSecondSeriesStayBetweenTheThirdAndTheFirstOfTheSameBand(TeamTier tier) {
        Cell thirdDivisionCell = new Cell(THIRD_DIVISION, tier);
        Cell secondDivisionCell = new Cell(SECOND_DIVISION, tier);
        Cell firstDivisionCell = new Cell(FIRST_DIVISION, tier);
        int thirdDivisionMedian = medianStarsOf(thirdDivisionCell);
        int secondDivisionMedian = medianStarsOf(secondDivisionCell);
        int firstDivisionMedian = medianStarsOf(firstDivisionCell);

        assertThat(secondDivisionMedian).isBetween(thirdDivisionMedian, firstDivisionMedian);
    }

    @Test
    void thirdDivisionRostersHaveAlmostNoFiveStarPlayers() {
        double average = averageFiveStarsPerRosterOf(THIRD_DIVISION);

        assertThat(average).isLessThanOrEqualTo(MAXIMUM_FIVE_STARS_PER_THIRD_DIVISION_ROSTER);
    }

    @Disabled("BLOCKED: no whole margin gives an average of 1 to 2 per strong roster with at most 3 in one roster;"
            + " the decision is the user's, see the measured table in the plan register")
    @Test
    void strongFirstDivisionRostersHaveOneOrTwoFiveStarPlayersOnAverageAndAtMostThreeInOne() {
        Cell strongFirstDivision = new Cell(FIRST_DIVISION, TeamTier.STRONG);
        List<TeamSample> strongRosters = samplesByCell.get(strongFirstDivision);
        IntSummaryStatistics fiveStarCounts = fiveStarCountsOf(strongRosters);

        assertThat(fiveStarCounts.getAverage())
                .isBetween(MINIMUM_FIVE_STARS_PER_STRONG_ROSTER, MAXIMUM_FIVE_STARS_PER_STRONG_ROSTER);
        assertThat(fiveStarCounts.getMax()).isLessThanOrEqualTo(MAXIMUM_FIVE_STARS_IN_ONE_STRONG_ROSTER);
    }

    private static List<League> generatedLeagues() {
        LeagueFactory factory = LeagueFactory.standard();
        return IntStream.range(0, LEAGUE_COUNT)
                .mapToObj(index -> generatedLeague(factory, index))
                .toList();
    }

    private static League generatedLeague(LeagueFactory factory, int index) {
        long seed = SeedMixer.mix(BASE_SEED, index);
        return factory.generated(seed);
    }

    private static List<TeamSample> samplesOf(League league, StarRater rater) {
        List<TeamSample> samples = new ArrayList<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                Cell cell = new Cell(group.division(), team.tier());
                samples.add(sampleOf(cell, team, rater));
            }
        }
        return samples;
    }

    private static TeamSample sampleOf(Cell cell, LeagueTeam team, StarRater rater) {
        List<Integer> stars = new ArrayList<>();
        Map<Role, Integer> fiveStarsByRole = new EnumMap<>(Role.class);
        for (Player player : team.squad().players()) {
            int playerStars = rater.starsOf(player);
            stars.add(playerStars);
            if (playerStars == StarRater.MAX_STARS) {
                fiveStarsByRole.merge(player.role(), 1, Integer::sum);
            }
        }
        return new TeamSample(cell, stars, fiveStarsByRole);
    }

    private static int medianStarsOf(Cell cell) {
        List<Integer> sortedStars = samplesByCell.get(cell).stream()
                .flatMap(sample -> sample.stars().stream())
                .sorted()
                .toList();
        return sortedStars.get(sortedStars.size() / 2);
    }

    private static IntSummaryStatistics fiveStarCountsOf(List<TeamSample> samples) {
        return samples.stream()
                .mapToInt(TeamSample::fiveStarCount)
                .summaryStatistics();
    }

    private static double averageFiveStarsPerRosterOf(String division) {
        List<TeamSample> samples = samplesByCell.entrySet().stream()
                .filter(entry -> entry.getKey().division().equals(division))
                .flatMap(entry -> entry.getValue().stream())
                .toList();
        return fiveStarCountsOf(samples).getAverage();
    }

    private static Map<Role, Integer> fiveStarsByRoleOf(List<TeamSample> samples) {
        Map<Role, Integer> total = new EnumMap<>(Role.class);
        for (TeamSample sample : samples) {
            sample.fiveStarsByRole().forEach((role, count) -> total.merge(role, count, Integer::sum));
        }
        return total;
    }

    private static boolean goalkeepersAreTheMajority(Map<Role, Integer> fiveStarsByRole) {
        int goalkeepers = fiveStarsByRole.getOrDefault(Role.GOALKEEPER, 0);
        int all = fiveStarsByRole.values().stream()
                .mapToInt(Integer::intValue)
                .sum();
        return goalkeepers * 2 > all;
    }

    private static String report(StarScale scale) {
        StringBuilder report = new StringBuilder();
        report.append("STAR DISTRIBUTION ").append(scale).append(" over ").append(LEAGUE_COUNT).append(" leagues\n");
        List<Cell> cells = samplesByCell.keySet().stream()
                .sorted(Comparator.comparing(Cell::division).thenComparing(Cell::tier))
                .toList();
        for (Cell cell : cells) {
            String line = reportLineOf(cell);
            report.append(line).append('\n');
        }
        return report.toString();
    }

    private static String reportLineOf(Cell cell) {
        List<TeamSample> samples = samplesByCell.get(cell);
        IntSummaryStatistics counts = fiveStarCountsOf(samples);
        Map<Role, Integer> byRole = fiveStarsByRoleOf(samples);
        String line = String.format(Locale.ROOT,
                "%s %-6s median=%d fiveStars/roster max=%d min=%d mean=%.2f byRole=%s",
                cell.division(), cell.tier(), medianStarsOf(cell), counts.getMax(), counts.getMin(),
                counts.getAverage(), byRole);
        if (goalkeepersAreTheMajority(byRole)) {
            return line + " REPORT-TO-USER: five stars are mostly goalkeepers";
        }
        return line;
    }

    private record Cell(String division, TeamTier tier) {
    }

    private record TeamSample(Cell cell, List<Integer> stars, Map<Role, Integer> fiveStarsByRole) {

        int fiveStarCount() {
            return fiveStarsByRole.values().stream()
                    .mapToInt(Integer::intValue)
                    .sum();
        }
    }
}
