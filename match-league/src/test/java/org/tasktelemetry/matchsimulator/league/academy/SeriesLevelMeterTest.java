package org.tasktelemetry.matchsimulator.league.academy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;

class SeriesLevelMeterTest {

    private static final int FIRST_GROUP_STRENGTH = 60;
    private static final int SECOND_GROUP_STRENGTH = 70;
    private static final int OTHER_SERIES_STRENGTH = 50;
    private static final int TEAMS_PER_GROUP = 4;
    private static final int PLAYERS_PER_EIGHTEEN = 18;
    private static final int PLAYERS_PER_TWENTY_TWO = 22;

    private final SeriesLevelMeter meter = SeriesLevelMeter.standard();

    @Test
    void theLevelOfASeriesIsTheMeanStrengthOfAllItsPlayersAcrossItsGroups() {
        LeagueGroup firstGroup = AcademyLeagues.groupOfEighteens("A", 1, FIRST_GROUP_STRENGTH);
        LeagueGroup secondGroup = groupOfTwentyTwos("A", 2, SECOND_GROUP_STRENGTH);
        LeagueGroup otherSeries = AcademyLeagues.groupOfEighteens("B", 1, OTHER_SERIES_STRENGTH);
        League league = AcademyLeagues.leagueOf(firstGroup, secondGroup, otherSeries);

        Map<String, Double> levels = meter.levelsOf(league);

        int firstPlayers = TEAMS_PER_GROUP * PLAYERS_PER_EIGHTEEN;
        int secondPlayers = TEAMS_PER_GROUP * PLAYERS_PER_TWENTY_TWO;
        double expectedMean = (double) (firstPlayers * FIRST_GROUP_STRENGTH + secondPlayers * SECOND_GROUP_STRENGTH)
                / (firstPlayers + secondPlayers);
        assertThat(levels).containsOnlyKeys("A", "B");
        assertThat(levels.get("A")).isCloseTo(expectedMean, within(1e-9));
        assertThat(levels.get("B")).isCloseTo(OTHER_SERIES_STRENGTH, within(1e-9));
    }

    private static LeagueGroup groupOfTwentyTwos(String division, int index, int strength) {
        String prefix = division + index + " ";
        Squad first = AcademyLeagues.squadOfStrength(prefix + "Alpha", strength, 3, 7, 7, 5);
        Squad second = AcademyLeagues.squadOfStrength(prefix + "Beta", strength, 3, 7, 7, 5);
        Squad third = AcademyLeagues.squadOfStrength(prefix + "Gamma", strength, 3, 7, 7, 5);
        Squad fourth = AcademyLeagues.squadOfStrength(prefix + "Delta", strength, 3, 7, 7, 5);
        return AcademyLeagues.groupOf(division, index, first, second, third, fourth);
    }
}
