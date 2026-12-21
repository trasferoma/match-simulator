package org.tasktelemetry.matchsimulator.league.market;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerMarketProfile;
import org.tasktelemetry.matchsimulator.league.market.lot.MarketLotProfile;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitsProfile;

class MarketProfileTest {

    private final MarketProfile defaults = MarketProfile.defaults();

    private PriceProfile priceWith(double multiplier, int freeAgentPercent, int minimum, int maximum, int step,
            int bargainBelowPercent, int minimumPrice, List<Integer> bands) {
        return new PriceProfile(multiplier, freeAgentPercent, minimum, maximum, step, bargainBelowPercent,
                minimumPrice, bands);
    }

    private PriceProfile priceWithBands(List<Integer> bands) {
        return priceWith(1.0, 50, 30, 100, 10, 70, 1, bands);
    }

    private MarketSizeProfile sizeWith(int opening, int newPlayers, int talentPercent, int growth, int exits,
            int unsoldSeasons, int minimumAge, int maximumAge) {
        return new MarketSizeProfile(opening, newPlayers, talentPercent, growth, exits, unsoldSeasons, minimumAge,
                maximumAge);
    }

    private ComputerMarketProfile computerWith(int turn, int reserve, int listings, List<Integer> salaries) {
        Map<Role, Integer> starters = startersOneFourFourTwo();
        return new ComputerMarketProfile(turn, reserve, listings, starters, salaries);
    }

    private Map<Role, Integer> startersOneFourFourTwo() {
        Map<Role, Integer> starters = new EnumMap<>(Role.class);
        starters.put(Role.GOALKEEPER, 1);
        starters.put(Role.DEFENDER, 4);
        starters.put(Role.MIDFIELDER, 4);
        starters.put(Role.FORWARD, 2);
        return starters;
    }

    @Test
    void theDefaultPricesAreTheStartingValuesOfTheSpecification() {
        PriceProfile price = defaults.price();

        assertThat(price.priceMultiplier()).isEqualTo(4.0);
        assertThat(price.freeAgentPercent()).isEqualTo(50);
        assertThat(price.userMinimumPercent()).isEqualTo(30);
        assertThat(price.userMaximumPercent()).isEqualTo(100);
        assertThat(price.userStepPercent()).isEqualTo(10);
        assertThat(price.bargainBelowPercent()).isEqualTo(70);
        assertThat(price.minimumPriceThousands()).isEqualTo(1);
        assertThat(price.priceBandUpperBoundsThousands()).containsExactly(600, 1600, 3200);
    }

    @Test
    void theDefaultMarketSizeIsTheStartingValueOfTheSpecification() {
        MarketSizeProfile size = defaults.size();

        assertThat(size.openingFreeAgentsPerSeries()).isEqualTo(100);
        assertThat(size.seasonStartPlayersPerSeries()).isEqualTo(30);
        assertThat(size.talentPercent()).isEqualTo(20);
        assertThat(size.talentMinimumGrowth()).isEqualTo(70);
        assertThat(size.exitsPerSeason()).isEqualTo(150);
        assertThat(size.unsoldSeasonsBeforeExit()).isEqualTo(2);
        assertThat(size.minimumAge()).isEqualTo(18);
        assertThat(size.maximumAge()).isEqualTo(33);
    }

    @Test
    void theDefaultComputerRulesAreTheStartingValuesOfTheSpecification() {
        ComputerMarketProfile computer = defaults.computer();

        assertThat(computer.turnEveryRounds()).isEqualTo(3);
        assertThat(computer.reservePercentOfPayroll()).isEqualTo(20);
        assertThat(computer.maximumListingsPerClub()).isEqualTo(1);
        assertThat(computer.startersByRole()).containsEntry(Role.GOALKEEPER, 1).containsEntry(Role.DEFENDER, 4)
                .containsEntry(Role.MIDFIELDER, 4).containsEntry(Role.FORWARD, 2);
    }

    @Test
    void theDefaultReplacementSalaryIsPositiveAndNeverGrowsFromTheTopSeriesDown() {
        List<Integer> salaries = defaults.computer().replacementSalaryThousandsBySeries();

        assertThat(salaries).hasSize(3).allMatch(salary -> salary > 0);
        assertThat(salaries).isSortedAccordingTo((first, second) -> second.compareTo(first));
    }

    @Test
    void theDefaultRosterLimitsAreTheOnesOfTheSpecification() {
        RosterLimitsProfile roster = defaults.roster();

        assertThat(roster.minimumPlayers()).isEqualTo(18);
        assertThat(roster.maximumPlayers()).isEqualTo(25);
        assertThat(roster.minimumByRole()).containsEntry(Role.GOALKEEPER, 2).containsEntry(Role.DEFENDER, 5)
                .containsEntry(Role.MIDFIELDER, 5).containsEntry(Role.FORWARD, 3);
        assertThat(roster.targetByRole()).containsEntry(Role.GOALKEEPER, 2).containsEntry(Role.DEFENDER, 8)
                .containsEntry(Role.MIDFIELDER, 7).containsEntry(Role.FORWARD, 4);
    }

    @Test
    void theBargainThresholdMustBeBetweenOneAndOneHundred() {
        List<Integer> bands = List.of(250);

        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(1.0, 50, 30, 100, 10, 0, 1, bands))
                .withMessageContaining("bargain below percent must be between 1 and 100, found 0");
        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(1.0, 50, 30, 100, 10, 101, 1, bands))
                .withMessageContaining("found 101");
        assertThat(priceWith(1.0, 50, 30, 100, 10, 100, 1, bands).bargainBelowPercent()).isEqualTo(100);
        assertThat(priceWith(1.0, 50, 30, 100, 10, 1, 1, bands).bargainBelowPercent()).isEqualTo(1);
    }

    @Test
    void theFreeAgentPercentMustBeAboveZero() {
        List<Integer> bands = List.of(250);

        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(1.0, 0, 30, 100, 10, 70, 1, bands))
                .withMessageContaining("free agent percent must be between 1 and 100, found 0");
        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(1.0, -5, 30, 100, 10, 70, 1, bands));
    }

    @Test
    void theMultiplierAndTheMinimumPriceMustBePositive() {
        List<Integer> bands = List.of(250);

        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(0.0, 50, 30, 100, 10, 70, 1, bands))
                .withMessageContaining("price multiplier must be positive, found 0.0");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> priceWith(Double.NaN, 50, 30, 100, 10, 70, 1, bands));
        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(1.0, 50, 30, 100, 10, 70, 0, bands))
                .withMessageContaining("minimum price must be positive, found 0");
    }

    @Test
    void thePriceBandsMustBePositiveIncreasingAndNotEmpty() {
        assertThatIllegalArgumentException().isThrownBy(() -> priceWithBands(List.of()))
                .withMessageContaining("must not be empty");
        assertThatIllegalArgumentException().isThrownBy(() -> priceWithBands(List.of(0, 100)))
                .withMessageContaining("positive and increasing");
        assertThatIllegalArgumentException().isThrownBy(() -> priceWithBands(List.of(250, 250)))
                .withMessageContaining("250 follows 250");
        assertThatIllegalArgumentException().isThrownBy(() -> priceWithBands(List.of(1000, 250)))
                .withMessageContaining("250 follows 1000");
        assertThatNullPointerException().isThrownBy(() -> priceWithBands(null));
    }

    @Test
    void theUserPercentsMustBeOfferableAndCarriedByAListing() {
        List<Integer> bands = List.of(250);

        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(1.0, 50, 30, 100, 0, 70, 1, bands))
                .withMessageContaining("user step percent must be positive, found 0");
        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(1.0, 50, 90, 60, 10, 70, 1, bands))
                .withMessageContaining("minimum percent 90 must not exceed");
        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(1.0, 50, 30, 100, 20, 70, 1, bands))
                .withMessageContaining("reachable in steps of 20");
        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(1.0, 50, 20, 100, 10, 70, 1, bands))
                .withMessageContaining("user percent 20");
        assertThatIllegalArgumentException().isThrownBy(() -> priceWith(1.0, 50, 30, 110, 10, 70, 1, bands))
                .withMessageContaining("user percent 110");
    }

    @Test
    void theMarketSizesMustBePositive() {
        assertThatIllegalArgumentException().isThrownBy(() -> sizeWith(0, 15, 20, 70, 45, 2, 18, 33))
                .withMessageContaining("opening free agents per series must be positive, found 0");
        assertThatIllegalArgumentException().isThrownBy(() -> sizeWith(40, 0, 20, 70, 45, 2, 18, 33))
                .withMessageContaining("season start players per series must be positive");
        assertThatIllegalArgumentException().isThrownBy(() -> sizeWith(40, 15, 20, 70, 0, 2, 18, 33))
                .withMessageContaining("exits per season must be positive");
        assertThatIllegalArgumentException().isThrownBy(() -> sizeWith(40, 15, 20, 70, 45, 0, 18, 33))
                .withMessageContaining("unsold seasons before exit must be positive");
    }

    @Test
    void theTalentShareAndGrowthAndTheAgesMustBeInTheirScales() {
        assertThatIllegalArgumentException().isThrownBy(() -> sizeWith(40, 15, 0, 70, 45, 2, 18, 33))
                .withMessageContaining("talent percent must be between 1 and 100, found 0");
        assertThatIllegalArgumentException().isThrownBy(() -> sizeWith(40, 15, 101, 70, 45, 2, 18, 33));
        assertThatIllegalArgumentException().isThrownBy(() -> sizeWith(40, 15, 20, 0, 45, 2, 18, 33))
                .withMessageContaining("talent minimum growth must be between 1 and 100");
        assertThatIllegalArgumentException().isThrownBy(() -> sizeWith(40, 15, 20, 70, 45, 2, 14, 33))
                .withMessageContaining("minimum age must be between");
        assertThatIllegalArgumentException().isThrownBy(() -> sizeWith(40, 15, 20, 70, 45, 2, 18, 46))
                .withMessageContaining("maximum age must be between");
        assertThatIllegalArgumentException().isThrownBy(() -> sizeWith(40, 15, 20, 70, 45, 2, 30, 25))
                .withMessageContaining("minimum age 30 must not exceed maximum age 25");
    }

    @Test
    void theTurnMustBeAtLeastOneAndTheReserveNotNegative() {
        List<Integer> salaries = List.of(150, 100, 70);

        assertThatIllegalArgumentException().isThrownBy(() -> computerWith(0, 20, 1, salaries))
                .withMessageContaining("turn every rounds must be positive, found 0");
        assertThat(computerWith(1, 20, 1, salaries).turnEveryRounds()).isEqualTo(1);
        assertThatIllegalArgumentException().isThrownBy(() -> computerWith(3, -1, 1, salaries))
                .withMessageContaining("reserve percent of payroll must not be negative, found -1");
        assertThat(computerWith(3, 0, 1, salaries).reservePercentOfPayroll()).isZero();
        assertThatIllegalArgumentException().isThrownBy(() -> computerWith(3, 20, 0, salaries))
                .withMessageContaining("maximum listings per club must be positive, found 0");
    }

    @Test
    void theReplacementSalaryMustBePresentAndPositiveForEverySeries() {
        assertThatIllegalArgumentException().isThrownBy(() -> computerWith(3, 20, 1, List.of()))
                .withMessageContaining("replacement salary by series must not be empty");
        assertThatIllegalArgumentException().isThrownBy(() -> computerWith(3, 20, 1, List.of(150, 0, 70)))
                .withMessageContaining("replacement salary must be positive, found 0");
        assertThatNullPointerException().isThrownBy(() -> computerWith(3, 20, 1, null));
    }

    @Test
    void theStartersMustBeGivenForEveryRoleAndBePositive() {
        Map<Role, Integer> missingForward = startersOneFourFourTwo();
        missingForward.remove(Role.FORWARD);
        Map<Role, Integer> noDefenders = startersOneFourFourTwo();
        noDefenders.put(Role.DEFENDER, 0);
        List<Integer> salaries = List.of(150);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ComputerMarketProfile(3, 20, 1, missingForward, salaries))
                .withMessageContaining("starters by role must have a value for FORWARD");
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ComputerMarketProfile(3, 20, 1, noDefenders, salaries))
                .withMessageContaining("starters of DEFENDER must be positive, found 0");
    }

    @Test
    void theProfileValuesCannotBeChangedFromOutside() {
        Map<Role, Integer> starters = startersOneFourFourTwo();
        ComputerMarketProfile computer = new ComputerMarketProfile(3, 20, 1, starters, List.of(150));
        starters.put(Role.GOALKEEPER, 9);

        assertThat(computer.startersByRole()).containsEntry(Role.GOALKEEPER, 1);
        assertThat(defaults.price().priceBandUpperBoundsThousands()).isUnmodifiable();
    }

    @Test
    void theDefaultLotIsFivePlayersPerSeriesEverySixRounds() {
        MarketLotProfile lot = defaults.lot();

        assertThat(lot.roundsBetweenLots()).isEqualTo(6);
        assertThat(lot.playersPerSeries()).isEqualTo(5);
    }

    @Test
    void aMarketProfileNeedsEveryGroup() {
        MarketSizeProfile size = defaults.size();
        assertThatNullPointerException()
                .isThrownBy(() -> new MarketProfile(null, size, defaults.computer(), defaults.roster(), defaults.lot()));
        assertThatNullPointerException().isThrownBy(
                () -> new MarketProfile(defaults.price(), null, defaults.computer(), defaults.roster(), defaults.lot()));
        assertThatNullPointerException().isThrownBy(
                () -> new MarketProfile(defaults.price(), size, null, defaults.roster(), defaults.lot()));
        assertThatNullPointerException().isThrownBy(
                () -> new MarketProfile(defaults.price(), size, defaults.computer(), null, defaults.lot()));
        assertThatNullPointerException().isThrownBy(
                () -> new MarketProfile(defaults.price(), size, defaults.computer(), defaults.roster(), null));
    }

    @ParameterizedTest
    @CsvSource({"100, 30, 30", "100, 30, 31", "30, 30, 5", "29, 30, 5"})
    void theSeasonStartLotMustExceedTheLotAndTheOpeningMarketMustExceedTheSeasonStartLot(int opening, int seasonStart,
            int lotPlayers) {
        MarketSizeProfile size = sizeWith(opening, seasonStart, 20, 70, 150, 2, 18, 33);
        MarketLotProfile lot = new MarketLotProfile(6, lotPlayers);

        assertThatIllegalArgumentException().isThrownBy(() -> new MarketProfile(defaults.price(), size,
                defaults.computer(), defaults.roster(), lot))
                .withMessageContaining("must exceed");
    }
}
