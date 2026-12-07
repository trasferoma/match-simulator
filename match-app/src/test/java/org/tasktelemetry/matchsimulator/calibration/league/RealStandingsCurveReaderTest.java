package org.tasktelemetry.matchsimulator.calibration.league;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.tasktelemetry.matchsimulator.calibration.Band;

class RealStandingsCurveReaderTest {

    private static final String HEADER = "league,season,date,home_team,away_team,ht_home,ht_away,ft_home,ft_away";
    private static final String TWO_SEASONS_OF_FOUR_TEAMS = String.join("\n",
            HEADER,
            "it,2014-15,2014-08-30,Alfa,Beta,0,0,2,0",
            "it,2014-15,2014-08-31,Gamma,Delta,0,0,1,1",
            "it,2014-15,2014-09-13,Alfa,Gamma,0,0,0,0",
            "it,2014-15,2014-09-14,Beta,Delta,0,0,3,1",
            "en,2014-15,2014-09-14,Rovers,United,0,0,9,0",
            "it,2015-16,2015-08-30,Alfa,Beta,0,0,0,1",
            "it,2015-16,2015-08-31,Gamma,Delta,0,0,2,0",
            "it,2015-16,2015-09-13,Alfa,Gamma,0,0,1,1",
            "it,2015-16,2015-09-14,Beta,Delta,0,0,1,1",
            "");

    private final RealStandingsCurveReader reader = new RealStandingsCurveReader();

    @TempDir
    Path directory;

    @Test
    void averagesAndRangesPerPositionComeFromTheSortedPointsOfEachSeason() throws IOException {
        writeMatches(TWO_SEASONS_OF_FOUR_TEAMS);

        RealStandingsCurve curve = reader.read(directory);

        assertThat(curve.seasonCount()).isEqualTo(2);
        assertThat(curve.averagePoints()).containsExactly(4.0, 3.5, 1.5, 1.0);
        assertThat(curve.observedRanges()).containsExactly(
                new Band(4, 4), new Band(3, 4), new Band(1, 2), new Band(1, 1));
    }

    @Test
    void theMatchesOfOtherLeaguesDoNotEnterTheCurve() throws IOException {
        writeMatches(TWO_SEASONS_OF_FOUR_TEAMS);

        RealStandingsCurve curve = reader.read(directory);

        assertThat(curve.positionCount()).isEqualTo(4);
    }

    @Test
    void clubNamesOfEveryLeagueAreListedOnce() throws IOException {
        writeMatches(TWO_SEASONS_OF_FOUR_TEAMS);

        List<String> clubs = reader.readClubNames(directory);

        assertThat(clubs).containsExactlyInAnyOrder("Alfa", "Beta", "Gamma", "Delta", "Rovers", "United");
    }

    @Test
    void aSeasonWithADifferentNumberOfTeamsIsRejectedWithItsName() throws IOException {
        String content = String.join("\n",
                HEADER,
                "it,2014-15,2014-08-30,Alfa,Beta,0,0,2,0",
                "it,2014-15,2014-08-31,Gamma,Delta,0,0,1,1",
                "it,2015-16,2015-08-30,Alfa,Beta,0,0,0,1",
                "");
        writeMatches(content);

        assertThatThrownBy(() -> reader.read(directory))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("2015-16");
    }

    @Test
    void aFileWithoutMatchesOfTheFirstDivisionIsRejected() throws IOException {
        String content = String.join("\n", HEADER, "en,2014-15,2014-08-30,Rovers,United,0,0,1,0", "");
        writeMatches(content);

        assertThatThrownBy(() -> reader.read(directory))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("no match");
    }

    @Test
    void aMissingFileIsRejectedWithItsPath() {
        assertThatThrownBy(() -> reader.read(directory))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("big5-matches.csv");
    }

    @Test
    void aRowWithNonNumericGoalsIsRejected() throws IOException {
        String content = String.join("\n", HEADER, "it,2014-15,2014-08-30,Alfa,Beta,0,0,x,0", "");
        writeMatches(content);

        assertThatThrownBy(() -> reader.read(directory))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not numbers");
    }

    @Test
    void deviationIsZeroInsideTheRangeAndSignedOutsideIt() {
        RealStandingsCurve curve = new RealStandingsCurve(2, List.of(10.0), List.of(new Band(8, 12)));

        assertThat(curve.deviationFromRange(1, 10.0)).isZero();
        assertThat(curve.deviationFromRange(1, 14.5)).isEqualTo(2.5);
        assertThat(curve.deviationFromRange(1, 5.0)).isEqualTo(-3.0);
    }

    @Test
    void positionsBeyondToleranceAreOnlyThoseFartherThanTheToleranceFromTheRange() {
        List<Band> ranges = List.of(new Band(8, 12), new Band(4, 6), new Band(1, 2));
        RealStandingsCurve curve = new RealStandingsCurve(2, List.of(10.0, 5.0, 1.5), ranges);

        List<Integer> beyond = curve.positionsBeyondTolerance(List.of(15.0, 9.0, -2.5), 3.0);

        assertThat(beyond).containsExactly(3);
    }

    @Test
    void theRealFileGivesTwentyPositionsOverEightSeasonsWithNonIncreasingAverages() {
        Path calibrationDirectory = calibrationDirectory();

        RealStandingsCurve curve = reader.read(calibrationDirectory);

        assertThat(curve.seasonCount()).isEqualTo(8);
        assertThat(curve.positionCount()).isEqualTo(20);
        assertThat(curve.averagePoints()).isSortedAccordingTo((first, second) -> Double.compare(second, first));
    }

    private void writeMatches(String content) throws IOException {
        Path file = directory.resolve("big5-matches.csv");
        Files.writeString(file, content);
    }

    private static Path calibrationDirectory() {
        String value = System.getProperty("calibration.dir");
        if (value == null || value.isBlank()) {
            throw new IllegalStateException("system property calibration.dir is not set: Surefire of match-app"
                    + " sets it");
        }
        return Path.of(value);
    }
}
