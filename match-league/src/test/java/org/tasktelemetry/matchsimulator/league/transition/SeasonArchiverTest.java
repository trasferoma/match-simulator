package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Set;
import java.util.TreeSet;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.history.GroupTable;
import org.tasktelemetry.matchsimulator.league.history.SeasonHonours;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.history.UserSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

class SeasonArchiverTest {

    private static final int TURN_OF_DEFEAT = 2;

    private final SeasonArchiver archiver = SeasonArchiver.standard();
    private final SeasonReviewer reviewer = SeasonReviewer.standard();

    @Test
    void archivesTheNumberAndAllTheRatingsOfEveryTeamOfTheSeason() {
        Season season = simulatedSeasonWithTheUser();

        SeasonRecord record = archiver.archive(season);

        assertThat(record.seasonNumber()).isEqualTo(season.seasonNumber());
        assertThat(record.ratings()).isEqualTo(season.ratings());
        assertThat(record.ratings().entries()).isNotEmpty();
        assertThat(teamsWithRatings(record, season)).hasSizeGreaterThan(1);
    }

    @Test
    void archivesTheOutcomeOfTheUserTeamWhenTheCupIsWon() {
        League league = FinishedSeasons.twoSeriesLeague("a2");
        Season season = FinishedSeasons.withCup(league, "a2", FinishedSeasons.NEVER);

        UserSeasonOutcome outcome = archiver.archive(season).userOutcome().orElseThrow();

        assertThat(outcome.cup().kind()).isEqualTo(CupResultKind.WINNER);
        assertTheOutcomeIsTheOneOfTheReviewer(outcome, season);
    }

    @Test
    void archivesTheOutcomeOfTheUserTeamWhenTheCupIsLost() {
        League league = FinishedSeasons.twoSeriesLeague("b2");
        Season season = FinishedSeasons.withCup(league, "b2", TURN_OF_DEFEAT);

        UserSeasonOutcome outcome = archiver.archive(season).userOutcome().orElseThrow();

        assertThat(outcome.cup().kind()).isEqualTo(CupResultKind.ELIMINATED);
        assertThat(outcome.cup().turn()).isEqualTo(TURN_OF_DEFEAT);
        assertTheOutcomeIsTheOneOfTheReviewer(outcome, season);
    }

    @Test
    void archivesTheOutcomeOfTheUserTeamWhenThereIsNoCup() {
        League league = FinishedSeasons.twoSeriesLeague("a4");
        Season season = FinishedSeasons.withoutCup(league);

        UserSeasonOutcome outcome = archiver.archive(season).userOutcome().orElseThrow();

        assertThat(outcome.cup().kind()).isEqualTo(CupResultKind.NOT_IN_CUP);
        assertThat(outcome.division()).isEqualTo("A");
        assertThat(outcome.finalPosition()).isEqualTo(4);
        assertTheOutcomeIsTheOneOfTheReviewer(outcome, season);
    }

    @Test
    void aLeagueWithoutTheUserTeamArchivesTheNumberAndTheRatingsWithoutOutcome() {
        League league = FinishedSeasons.generatedTwoSeriesLeague();
        Season season = new Season(league);
        LeagueSimulator.standard().simulateSeason(season);

        SeasonRecord record = archiver.archive(season);

        assertThat(record.seasonNumber()).isEqualTo(season.seasonNumber());
        assertThat(record.ratings()).isEqualTo(season.ratings());
        assertThat(record.userOutcome()).isEmpty();
    }

    @Test
    void theRecordCarriesThePodiumsOfEveryGroupComputedOnTheFinalTallies() {
        Season season = simulatedSeasonWithTheUser();
        SeasonPodiums expected = PodiumSelector.standard()
                .select(season.league(), season.tallies(), season.closedRoundCount());

        SeasonRecord record = archiver.archive(season);

        assertThat(record.podiums()).isEqualTo(expected);
        assertThat(record.podiums().groups()).hasSameSizeAs(season.league().groups());
        assertThat(record.podiums().groups()).anyMatch(podium -> !podium.scorers().isEmpty());
    }

    @Test
    void aLeagueWithoutTheUserTeamArchivesThePodiumsAnyway() {
        League league = FinishedSeasons.generatedTwoSeriesLeague();
        Season season = new Season(league);
        LeagueSimulator.standard().simulateSeason(season);
        SeasonPodiums expected = PodiumSelector.standard()
                .select(season.league(), season.tallies(), season.closedRoundCount());

        SeasonRecord record = archiver.archive(season);

        assertThat(record.userOutcome()).isEmpty();
        assertThat(record.podiums()).isEqualTo(expected);
        assertThat(record.podiums().groups()).hasSameSizeAs(league.groups());
    }

    @Test
    void theRecordCarriesTheStandingsAndTheCupResultOfEveryTeamEvenWithoutTheUserTeam() {
        LeagueGroup upper = TestSquads.groupOfFour("A", 1, "a3", "a1", "a4", "a2");
        LeagueGroup lower = TestSquads.groupOfFour("B", 1, "b4", "b2", "b1", "b3");
        League league = new League(7L, List.of(upper, lower), null);
        Season season = FinishedSeasons.withCup(league, "a1", FinishedSeasons.NEVER);
        String finalWinner = season.cup().closedTurns().getLast().ties().getFirst().winner();

        SeasonHonours honours = archiver.archive(season).honours();

        assertThat(honours.tables()).containsExactly(
                new GroupTable("A", 1, List.of("a1", "a2", "a3", "a4")),
                new GroupTable("B", 1, List.of("b1", "b2", "b3", "b4")));
        assertThat(honours.cupWinner()).contains(finalWinner);
        assertThat(honours.cupResults()).containsOnlyKeys("a1", "a2", "a3", "a4", "b1", "b2", "b3", "b4");
        assertThat(honours.cupResults().get(finalWinner).kind()).isEqualTo(CupResultKind.WINNER);
        String finalLoser = season.cup().closedTurns().getLast().ties().getFirst().loser();
        assertThat(honours.cupResults().get(finalLoser).kind()).isEqualTo(CupResultKind.ELIMINATED);
    }

    @Test
    void refusesASeasonThatIsNotOver() {
        League league = FinishedSeasons.twoSeriesLeague("a1");
        Season season = Season.started(league);

        assertThatThrownBy(() -> archiver.archive(season))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("only a finished season can be archived");
    }

    private Season simulatedSeasonWithTheUser() {
        League league = FinishedSeasons.generatedTwoSeriesLeagueWithUser();
        Season season = Season.started(league);
        LeagueSimulator.standard().simulateSeason(season);
        return season;
    }

    private Set<String> teamsWithRatings(SeasonRecord record, Season season) {
        Set<String> teams = new TreeSet<>();
        for (PlayerId id : record.ratings().entries().keySet()) {
            teams.add(season.league().teamNameOf(id).orElseThrow());
        }
        return teams;
    }

    private void assertTheOutcomeIsTheOneOfTheReviewer(UserSeasonOutcome outcome, Season season) {
        SeasonReview review = reviewer.review(season);

        assertThat(outcome.division()).isEqualTo(review.division());
        assertThat(outcome.finalPosition()).isEqualTo(review.finalPosition());
        assertThat(outcome.cup()).isEqualTo(review.cup());
    }
}
