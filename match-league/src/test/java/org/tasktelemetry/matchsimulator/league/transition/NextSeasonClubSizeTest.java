package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.league.economy.ClubFinanceProfile;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeProfile;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeReview;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeRule;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeStepThresholds;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeVerdict;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositionRanker;
import org.tasktelemetry.matchsimulator.league.management.ExpectedPositions;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.simulation.LeagueSimulator;

class NextSeasonClubSizeTest {

    private static final ClubSizeStepThresholds LOW_STEP = new ClubSizeStepThresholds(1, 1);
    private static final ClubSizeRule LOW_THRESHOLDS = ClubSizeRule.of(new ClubSizeProfile(1, LOW_STEP, LOW_STEP, 1, 1));
    private static final ClubFinanceProfile CLUBS = EconomyProfile.defaults().clubs();

    private final LeagueSimulator simulator = LeagueSimulator.standard();
    private final NextSeasonStarter starter = NextSeasonStarter.standard().withClubSizeRule(LOW_THRESHOLDS);

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theSeriesShareOfTheNewSeasonIsCreditedForTheSizeOfTheVerdict(boolean marketOpen) {
        League generated = FinishedSeasons.generatedTwoSeriesLeague();
        boolean someTeamChangedSize = false;

        for (String userTeam : teamNamesOf(generated)) {
            League league = generated.withUserTeam(userTeam);
            Season finished = finishedSeason(league, marketOpen);
            SeasonEvolution evolution = starter.startNextSeasonWithEvolution(finished);

            ClubSizeVerdict verdict = evolution.clubSizeReview().verdictOf(userTeam).orElseThrow();
            Season next = evolution.season();
            int seriesRank = seriesRankOf(next, userTeam);
            int expectedShare = CLUBS.seriesIncomeOf(seriesRank, verdict.size());
            assertThat(seriesSharesOf(next, userTeam)).last().isEqualTo(expectedShare);
            someTeamChangedSize = someTeamChangedSize || verdict.isChange();
        }

        assertThat(someTeamChangedSize).isTrue();
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void everyTeamIsReviewedAndTheAccountsOfTheNewSeasonCarryTheSizeOfTheVerdict(boolean marketOpen) {
        League league = FinishedSeasons.generatedTwoSeriesLeague();
        Season finished = finishedSeason(league, marketOpen);
        LeagueEconomy economyBefore = finished.economy();

        SeasonEvolution evolution = starter.startNextSeasonWithEvolution(finished);

        ClubSizeReview review = evolution.clubSizeReview();
        Season next = evolution.season();
        assertThat(review.verdictByTeam().keySet()).containsExactlyElementsOf(teamNamesOf(league));
        assertThat(review.changes()).isNotEmpty();
        for (Map.Entry<String, ClubSizeVerdict> entry : review.verdictByTeam().entrySet()) {
            String teamName = entry.getKey();
            ClubSizeVerdict verdict = entry.getValue();
            assertThat(verdict.previousSize()).isEqualTo(economyBefore.account(teamName).size());
            assertThat(next.economy().account(teamName).size()).isEqualTo(verdict.size());
        }
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theNewSeasonStartsWithTheExpectedPositionsOfTheLeagueItActuallyStartsWith(boolean marketOpen) {
        League league = FinishedSeasons.generatedTwoSeriesLeague();
        Season finished = finishedSeason(league, marketOpen);

        Season next = starter.startNextSeason(finished);

        ExpectedPositions expected = ExpectedPositionRanker.standard().expectedPositionsOf(next.league());
        assertThat(next.expectedPositions()).isEqualTo(expected);
    }

    @ParameterizedTest
    @ValueSource(booleans = {false, true})
    void theSameSeedGivesTheSameReviewAndTheSameEconomy(boolean marketOpen) {
        League league = FinishedSeasons.generatedTwoSeriesLeague();

        SeasonEvolution first = playTwoSeasons(league, marketOpen);
        SeasonEvolution second = playTwoSeasons(league, marketOpen);

        assertThat(second.clubSizeReview()).isEqualTo(first.clubSizeReview());
        assertThat(second.season().economy()).isEqualTo(first.season().economy());
    }

    @Test
    void aClosedEconomyHasNoReviewAndStaysClosed() {
        League league = FinishedSeasons.twoSeriesLeague("a4");
        Season finished = FinishedSeasons.withoutCup(league);

        SeasonEvolution evolution = starter.startNextSeasonWithEvolution(finished);

        assertThat(evolution.clubSizeReview()).isEqualTo(ClubSizeReview.none());
        assertThat(evolution.season().economy().isOpen()).isFalse();
    }

    private SeasonEvolution playTwoSeasons(League league, boolean marketOpen) {
        Season first = finishedSeason(league, marketOpen);
        Season second = starter.startNextSeason(first);
        simulator.simulateSeason(second);
        return starter.startNextSeasonWithEvolution(second);
    }

    private Season finishedSeason(League league, boolean marketOpen) {
        FirstSeasonStarter firstSeasonStarter = firstSeasonStarterOf(marketOpen);
        Season season = firstSeasonStarter.start(league);
        simulator.simulateSeason(season);
        return season;
    }

    private FirstSeasonStarter firstSeasonStarterOf(boolean marketOpen) {
        if (marketOpen) {
            return FirstSeasonStarter.standard();
        }
        return FirstSeasonStarter.standardWithoutMarket();
    }

    private List<String> teamNamesOf(League league) {
        return league.groups().stream()
                .flatMap(group -> group.teamNames().stream())
                .toList();
    }

    private int seriesRankOf(Season season, String teamName) {
        List<LeagueGroup> groups = season.league().groups();
        for (int index = 0; index < groups.size(); index++) {
            if (groups.get(index).teamNames().contains(teamName)) {
                return index + 1;
            }
        }
        throw new IllegalArgumentException("unknown team: " + teamName);
    }

    private List<Integer> seriesSharesOf(Season season, String teamName) {
        List<FinancialMovement> movements = season.economy().account(teamName).movements();
        return movements.stream()
                .filter(movement -> movement.cause() == MovementCause.SERIES_SHARE)
                .map(FinancialMovement::amountThousands)
                .toList();
    }
}
