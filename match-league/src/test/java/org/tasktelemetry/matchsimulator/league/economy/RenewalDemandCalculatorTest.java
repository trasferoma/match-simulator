package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.stream.IntStream;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.leaders.GoalkeeperRow;
import org.tasktelemetry.matchsimulator.league.leaders.GroupPodium;
import org.tasktelemetry.matchsimulator.league.leaders.ScorerRow;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class RenewalDemandCalculatorTest {

    private static final StarScale SCALE = new StarScale(20, 80);
    private static final int LEVEL_SIXTY_PERCENT = 56;
    private static final int NEUTRAL_GROWTH = 50;
    private static final int MIDDLE_AGE = 26;
    private static final String TEAM = "Rovers";
    private static final String PLAYER_NAME = "Rossi";
    private static final PlayerId PLAYER_ID = PlayerId.of(10);
    private static final PlayerId OTHER_PLAYER_ID = PlayerId.of(11);

    private final EconomyProfile economy = EconomyProfile.defaults();
    private final PlayerValuer valuer = PlayerValuer.of(economy.value(), SCALE);
    private final RenewalDemandCalculator calculator = RenewalDemandCalculator.of(economy.demand(), valuer);

    @Test
    void aPlayerPaidLessThanTheToleranceAsksTheExcessWithTheMargin() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        ContractDemand demand = demandAtSalary(player, 700, 2);

        assertThat(demand.valueThousands()).isEqualTo(792);
        assertThat(demand.requestThousands()).isEqualTo(726);
        assertThat(demand.minimumThousands()).isEqualTo(722);
        assertThat(demand.motives()).isEmpty();
        assertThat(demand.years()).isEqualTo(2);
    }

    @Test
    void aSatisfiedPlayerAsksExactlyTheCurrentSalary() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        ContractDemand demand = demandAtSalary(player, 760, 2);

        assertThat(demand.requestThousands()).isEqualTo(760);
        assertThat(demand.minimumThousands()).isEqualTo(760);
    }

    @Test
    void anOverpaidPlayerAsksTheCurrentSalaryAndWouldAcceptAtMostTheMaximumCut() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        ContractDemand demand = demandAtSalary(player, 900, 2);

        assertThat(demand.requestThousands()).isEqualTo(900);
        assertThat(demand.minimumThousands()).isEqualTo(810);
    }

    @Test
    void aSlightlyOverpaidPlayerWouldAcceptTheReferenceValue() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        ContractDemand demand = demandAtSalary(player, 830, 2);

        assertThat(demand.requestThousands()).isEqualTo(830);
        assertThat(demand.minimumThousands()).isEqualTo(792);
    }

    @Test
    void aGapOfElevenPercentAsksJustMoreThanTheCurrentSalary() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        ContractDemand demand = demandAtSalary(player, 714, 2);

        assertThat(demand.requestThousands()).isGreaterThan(714);
        assertThat(demand.requestThousands() - 714).isLessThan(10);
    }

    @Test
    void aGapWithinTheToleranceAsksExactlyTheCurrentSalary() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        ContractDemand demand = demandAtSalary(player, 730, 2);

        assertThat(demand.requestThousands()).isEqualTo(730);
    }

    @Test
    void aRisingTalentWithTheTopTalentHasTheMaximumPercent() {
        Player player = playerOf(economy.demand().risingTalentMaxAge(), 100);

        ContractDemand demand = demandAtSalary(player, 700, 1);

        assertThat(demand.motives()).containsExactly(new DemandMotive(DemandReason.RISING_TALENT, 10));
    }

    @Test
    void theRisingTalentRequiresTalentStrictlyAboveTheProfileMinimum() {
        int minimumGrowth = economy.demand().risingTalentMinGrowth();
        Player atMinimum = playerOf(20, minimumGrowth);
        Player aboveMinimum = playerOf(20, minimumGrowth + 1);

        ContractDemand atMinimumDemand = demandAtSalary(atMinimum, 700, 1);
        ContractDemand aboveMinimumDemand = demandAtSalary(aboveMinimum, 700, 1);

        assertThat(atMinimumDemand.motives()).isEmpty();
        assertThat(aboveMinimumDemand.motives()).containsExactly(new DemandMotive(DemandReason.RISING_TALENT, 5));
    }

    @Test
    void theRisingTalentStopsAfterTheMaximumAgeOfTheProfile() {
        int tooOld = economy.demand().risingTalentMaxAge() + 1;
        Player player = playerOf(tooOld, 100);

        ContractDemand demand = demandAtSalary(player, 700, 1);

        assertThat(demand.motives()).isEmpty();
    }

    @Test
    void theWinnerOfAClassificationAsksMore() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        SeasonPodiums podiums = podiumsWithScorer(1, PLAYER_ID, TEAM);

        ContractDemand demand = demandWith(player, 700, 2, podiums);

        assertThat(demand.motives()).containsExactly(new DemandMotive(DemandReason.SEASON_WINNER, 8));
    }

    @Test
    void aPlayerOnThePodiumOfScorersAsksLessThanAWinner() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        SeasonPodiums podiums = podiumsWithScorer(3, PLAYER_ID, TEAM);

        ContractDemand demand = demandWith(player, 700, 2, podiums);

        assertThat(demand.motives()).containsExactly(new DemandMotive(DemandReason.SEASON_PODIUM, 4));
    }

    @Test
    void aGoalkeeperOnThePodiumOfGoalkeepersCounts() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        SeasonPodiums podiums = podiumsWithGoalkeeper(2, PLAYER_ID, TEAM);

        ContractDemand demand = demandWith(player, 700, 2, podiums);

        assertThat(demand.motives()).containsExactly(new DemandMotive(DemandReason.SEASON_PODIUM, 4));
    }

    @Test
    void theBestPositionAmongTheTwoClassificationsDecidesTheMotive() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        PlayerKey key = new PlayerKey(TEAM, PLAYER_NAME);
        List<ScorerRow> scorers = scorersUpTo(3, PLAYER_ID, key);
        List<GoalkeeperRow> goalkeepers = goalkeepersUpTo(1, PLAYER_ID, key);
        GroupPodium group = new GroupPodium("A", 0, scorers, goalkeepers);
        SeasonPodiums podiums = new SeasonPodiums(List.of(group));

        ContractDemand demand = demandWith(player, 700, 2, podiums);

        assertThat(demand.motives()).containsExactly(new DemandMotive(DemandReason.SEASON_WINNER, 8));
    }

    @Test
    void aDifferentPlayerOfTheSameTeamDoesNotCount() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        SeasonPodiums podiums = podiumsWithScorer(1, OTHER_PLAYER_ID, TEAM);

        ContractDemand demand = demandWith(player, 700, 2, podiums);

        assertThat(demand.motives()).isEmpty();
    }

    @Test
    void thePodiumMotiveIsFoundByPlayerIdEvenWithAnotherTeam() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        SeasonPodiums podiums = podiumsWithScorer(1, PLAYER_ID, "United");

        ContractDemand demand = demandWith(player, 700, 2, podiums);

        assertThat(demand.motives()).containsExactly(new DemandMotive(DemandReason.SEASON_WINNER, 8));
    }

    @Test
    void noPodiumsMeansNoClassificationMotive() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        ContractDemand demand = demandWith(player, 700, 2, SeasonPodiums.none());

        assertThat(demand.motives()).isEmpty();
    }

    @Test
    void aMaturePlayerAsksLessForEachYearBeyondTheFirst() {
        int matureAge = economy.demand().longDealMatureAge();
        Player player = playerOf(matureAge, NEUTRAL_GROWTH);

        ContractDemand oneYear = demandAtSalary(player, 700, 1);
        ContractDemand twoYears = demandAtSalary(player, 700, 2);
        ContractDemand threeYears = demandAtSalary(player, 700, 3);

        assertThat(oneYear.motives()).isEmpty();
        assertThat(twoYears.motives()).containsExactly(new DemandMotive(DemandReason.LONG_DEAL_DISCOUNT, -4));
        assertThat(threeYears.motives()).containsExactly(new DemandMotive(DemandReason.LONG_DEAL_DISCOUNT, -8));
    }

    @Test
    void aPlayerBeforeTheMatureAgeHasNoLongDealDiscount() {
        int youngerAge = economy.demand().longDealMatureAge() - 1;
        Player player = playerOf(youngerAge, NEUTRAL_GROWTH);

        ContractDemand demand = demandAtSalary(player, 700, 3);

        assertThat(demand.motives()).isEmpty();
    }

    @Test
    void aPlayerAtTheEndOfTheCareerAsksLess() {
        int veteranAge = economy.demand().veteranAge();
        Player player = playerOf(veteranAge, NEUTRAL_GROWTH);

        ContractDemand demand = demandAtSalary(player, 700, 1);

        assertThat(demand.motives()).containsExactly(new DemandMotive(DemandReason.VETERAN_CALM, -5));
    }

    @Test
    void theMotivesFollowTheOrderOfTheReasons() {
        Player player = playerOf(34, NEUTRAL_GROWTH);
        SeasonPodiums podiums = podiumsWithScorer(1, PLAYER_ID, TEAM);

        ContractDemand demand = demandWith(player, 700, 3, podiums);

        assertThat(demand.motives()).containsExactly(
                new DemandMotive(DemandReason.SEASON_WINNER, 8),
                new DemandMotive(DemandReason.LONG_DEAL_DISCOUNT, -8),
                new DemandMotive(DemandReason.VETERAN_CALM, -5));
    }

    @Test
    void theSumOfTheMotivesIsLimitedByTheCapWhileEachMotiveKeepsItsPoints() {
        DemandProfile base = economy.demand();
        DemandProfile cappedAtFive = new DemandProfile(0, 0, 0, 5, base.risingTalentMaxAge(),
                base.risingTalentMinGrowth(), base.risingTalentMaxPercent(), base.winnerPercent(),
                base.podiumPercent(), base.longDealMatureAge(), base.longDealDiscountPercentPerYear(),
                base.veteranAge(), base.veteranPercent());
        RenewalDemandCalculator cappedCalculator = RenewalDemandCalculator.of(cappedAtFive, valuer);
        Player player = playerOf(34, NEUTRAL_GROWTH);
        PlayerContract contract = new PlayerContract(100, 1);

        ContractDemand demand = cappedCalculator.demandFor(player, contract, 3, SeasonPodiums.none(), PLAYER_ID);

        assertThat(demand.valueThousands()).isEqualTo(594);
        assertThat(demand.motives()).containsExactly(
                new DemandMotive(DemandReason.LONG_DEAL_DISCOUNT, -8),
                new DemandMotive(DemandReason.VETERAN_CALM, -5));
        assertThat(demand.requestThousands()).isEqualTo(564);
    }

    @Test
    void thePositiveSumOfTheMotivesIsLimitedByTheCapToo() {
        DemandProfile base = economy.demand();
        DemandProfile cappedAtFive = new DemandProfile(0, 0, 0, 5, base.risingTalentMaxAge(),
                base.risingTalentMinGrowth(), base.risingTalentMaxPercent(), base.winnerPercent(),
                base.podiumPercent(), base.longDealMatureAge(), base.longDealDiscountPercentPerYear(),
                base.veteranAge(), base.veteranPercent());
        RenewalDemandCalculator cappedCalculator = RenewalDemandCalculator.of(cappedAtFive, valuer);
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        PlayerContract contract = new PlayerContract(100, 1);
        SeasonPodiums podiums = podiumsWithScorer(1, PLAYER_ID, TEAM);

        ContractDemand demand = cappedCalculator.demandFor(player, contract, 2, podiums, PLAYER_ID);

        assertThat(demand.motives()).containsExactly(new DemandMotive(DemandReason.SEASON_WINNER, 8));
        assertThat(demand.requestThousands()).isEqualTo(832);
    }

    @Test
    void theRisingTalentComesBeforeTheClassificationMotive() {
        Player player = playerOf(22, 80);
        SeasonPodiums podiums = podiumsWithScorer(1, PLAYER_ID, TEAM);

        ContractDemand demand = demandWith(player, 700, 1, podiums);

        assertThat(demand.motives()).containsExactly(
                new DemandMotive(DemandReason.RISING_TALENT, 8),
                new DemandMotive(DemandReason.SEASON_WINNER, 8));
    }

    @Test
    void aPlayerOneYearYoungerThanTheVeteranAgeHasNoVeteranMotive() {
        int beforeVeteranAge = economy.demand().veteranAge() - 1;
        Player player = playerOf(beforeVeteranAge, NEUTRAL_GROWTH);

        ContractDemand demand = demandAtSalary(player, 700, 1);

        assertThat(demand.motives()).isEmpty();
    }

    @Test
    void aRisingTalentWhosePercentRoundsToZeroHasNoMotive() {
        DemandProfile base = economy.demand();
        DemandProfile tinyPercent = new DemandProfile(base.tolerancePercent(), base.marginPercent(),
                base.maxCutPercent(), base.motiveCapPercent(), base.risingTalentMaxAge(), 0, 1,
                base.winnerPercent(), base.podiumPercent(), base.longDealMatureAge(),
                base.longDealDiscountPercentPerYear(), base.veteranAge(), base.veteranPercent());
        RenewalDemandCalculator tinyCalculator = RenewalDemandCalculator.of(tinyPercent, valuer);
        Player player = playerOf(20, 40);
        PlayerContract contract = new PlayerContract(700, 1);

        ContractDemand demand = tinyCalculator.demandFor(player, contract, 1, SeasonPodiums.none(), PLAYER_ID);

        assertThat(demand.motives()).isEmpty();
    }

    @Test
    void aDifferentYearsThanThePreferredOneIsCalculatedAndExposesEveryField() {
        Player player = playerOf(30, NEUTRAL_GROWTH);

        ContractDemand demand = demandAtSalary(player, 700, 3);

        assertThat(demand.years()).isEqualTo(3);
        assertThat(demand.valueThousands()).isPositive();
        assertThat(demand.motives()).hasSize(1);
        assertThat(demand.minimumThousands()).isPositive();
        assertThat(demand.requestThousands()).isGreaterThanOrEqualTo(demand.minimumThousands());
    }

    @Test
    void theSameInputGivesTheSameDemand() {
        Player player = playerOf(22, 80);

        ContractDemand first = demandAtSalary(player, 500, 2);
        ContractDemand second = demandAtSalary(player, 500, 2);

        assertThat(second).isEqualTo(first);
    }

    @Test
    void yearsOutsideOneToThreeAreRefused() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);

        assertThatIllegalArgumentException().isThrownBy(() -> demandAtSalary(player, 700, 0));
        assertThatIllegalArgumentException().isThrownBy(() -> demandAtSalary(player, 700, 4));
    }

    @Test
    void theNullInputsAreRefused() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        PlayerContract contract = new PlayerContract(700, 1);
        SeasonPodiums podiums = SeasonPodiums.none();

        assertThatNullPointerException().isThrownBy(() -> RenewalDemandCalculator.of(null, valuer));
        assertThatNullPointerException().isThrownBy(() -> RenewalDemandCalculator.of(economy.demand(), null));
        assertThatNullPointerException().isThrownBy(() -> calculator.demandFor(null, contract, 1, podiums, PLAYER_ID));
        assertThatNullPointerException().isThrownBy(() -> calculator.demandFor(player, null, 1, podiums, PLAYER_ID));
        assertThatNullPointerException().isThrownBy(() -> calculator.demandFor(player, contract, 1, null, PLAYER_ID));
        assertThatNullPointerException().isThrownBy(() -> calculator.demandFor(player, contract, 1, podiums, null));
    }

    @Test
    void theCappedAdditionalMotivesAreAddedToTheOnesOfTheDemandInTheOrderOfTheReasons() {
        Player player = playerOf(22, 80);
        SeasonPodiums podiums = podiumsWithScorer(1, PLAYER_ID, TEAM);
        DemandMotive outgrown = new DemandMotive(DemandReason.OUTGROWN_TEAM, 3);
        DemandMotive littlePlayingTime = new DemandMotive(DemandReason.LITTLE_PLAYING_TIME, 2);

        ContractDemand demand = demandWithExtras(player, 700, 1, podiums, List.of(outgrown, littlePlayingTime),
                List.of());

        assertThat(demand.motives()).containsExactly(
                new DemandMotive(DemandReason.RISING_TALENT, 8),
                new DemandMotive(DemandReason.SEASON_WINNER, 8),
                new DemandMotive(DemandReason.LITTLE_PLAYING_TIME, 2),
                new DemandMotive(DemandReason.OUTGROWN_TEAM, 3));
    }

    @Test
    void theCappedAdditionalMotivesRaiseTheReferenceValue() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        DemandMotive littlePlayingTime = new DemandMotive(DemandReason.LITTLE_PLAYING_TIME, 5);

        ContractDemand demand = demandWithExtras(player, 700, 2, SeasonPodiums.none(), List.of(littlePlayingTime),
                List.of());

        assertThat(demand.minimumThousands()).isEqualTo(762);
        assertThat(demand.requestThousands()).isEqualTo(774);
    }

    @Test
    void theCappedAdditionalMotivesAreLimitedByTheCapTogetherWithTheOnesOfTheDemand() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        DemandMotive outgrown = new DemandMotive(DemandReason.OUTGROWN_TEAM, 20);
        DemandMotive littlePlayingTime = new DemandMotive(DemandReason.LITTLE_PLAYING_TIME, 20);

        ContractDemand demand = demandWithExtras(player, 700, 2, SeasonPodiums.none(),
                List.of(littlePlayingTime, outgrown), List.of());

        assertThat(demand.motives()).containsExactly(littlePlayingTime, outgrown);
        assertThat(demand.minimumThousands()).isEqualTo(920);
        assertThat(demand.requestThousands()).isEqualTo(964);
    }

    @Test
    void theUncappedMotivesAreAddedAfterTheCap() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        DemandMotive outgrown = new DemandMotive(DemandReason.OUTGROWN_TEAM, 20);
        DemandMotive littlePlayingTime = new DemandMotive(DemandReason.LITTLE_PLAYING_TIME, 20);
        DemandMotive unwantedTerm = new DemandMotive(DemandReason.UNWANTED_TERM, 16);

        ContractDemand demand = demandWithExtras(player, 700, 2, SeasonPodiums.none(),
                List.of(littlePlayingTime, outgrown), List.of(unwantedTerm));

        assertThat(demand.motives()).containsExactly(unwantedTerm, littlePlayingTime, outgrown);
        assertThat(demand.minimumThousands()).isEqualTo(1047);
        assertThat(demand.requestThousands()).isEqualTo(1116);
    }

    @Test
    void anUncappedMotiveAloneIsNotLimitedByTheCap() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        DemandMotive bigTerm = new DemandMotive(DemandReason.UNWANTED_TERM, 40);

        ContractDemand demand = demandWithExtras(player, 700, 2, SeasonPodiums.none(), List.of(), List.of(bigTerm));

        assertThat(demand.requestThousands()).isEqualTo(1107);
    }

    @Test
    void withoutAdditionalMotivesTheOverloadGivesTheSameDemandAsTheFiveParametersMethod() {
        Player player = playerOf(22, 80);
        SeasonPodiums podiums = podiumsWithScorer(1, PLAYER_ID, TEAM);
        PlayerContract contract = new PlayerContract(700, 1);

        ContractDemand fiveParameters = calculator.demandFor(player, contract, 2, podiums, PLAYER_ID);
        ContractDemand overload = calculator.demandFor(player, contract, 2, podiums, PLAYER_ID, List.of(), List.of());

        assertThat(overload).isEqualTo(fiveParameters);
    }

    @Test
    void theNullAdditionalMotivesAreRefused() {
        Player player = playerOf(MIDDLE_AGE, NEUTRAL_GROWTH);
        PlayerContract contract = new PlayerContract(700, 1);
        SeasonPodiums podiums = SeasonPodiums.none();

        assertThatNullPointerException().isThrownBy(() -> calculator.demandFor(player, contract, 1, podiums, PLAYER_ID,
                null, List.of()));
        assertThatNullPointerException().isThrownBy(() -> calculator.demandFor(player, contract, 1, podiums, PLAYER_ID,
                List.of(), null));
    }

    private ContractDemand demandWithExtras(Player player, int salaryThousands, int years, SeasonPodiums podiums,
            List<DemandMotive> cappedMotives, List<DemandMotive> uncappedMotives) {
        PlayerContract contract = new PlayerContract(salaryThousands, 1);
        return calculator.demandFor(player, contract, years, podiums, PLAYER_ID, cappedMotives, uncappedMotives);
    }

    private ContractDemand demandAtSalary(Player player, int salaryThousands, int years) {
        return demandWith(player, salaryThousands, years, SeasonPodiums.none());
    }

    private ContractDemand demandWith(Player player, int salaryThousands, int years, SeasonPodiums podiums) {
        PlayerContract contract = new PlayerContract(salaryThousands, 1);
        return calculator.demandFor(player, contract, years, podiums, PLAYER_ID);
    }

    private SeasonPodiums podiumsWithScorer(int position, PlayerId id, String teamName) {
        PlayerKey key = new PlayerKey(teamName, PLAYER_NAME);
        List<ScorerRow> scorers = scorersUpTo(position, id, key);
        GroupPodium group = new GroupPodium("A", 0, scorers, List.of());
        return new SeasonPodiums(List.of(group));
    }

    private SeasonPodiums podiumsWithGoalkeeper(int position, PlayerId id, String teamName) {
        PlayerKey key = new PlayerKey(teamName, PLAYER_NAME);
        List<GoalkeeperRow> goalkeepers = goalkeepersUpTo(position, id, key);
        GroupPodium group = new GroupPodium("A", 0, List.of(), goalkeepers);
        return new SeasonPodiums(List.of(group));
    }

    private List<ScorerRow> scorersUpTo(int position, PlayerId id, PlayerKey key) {
        return IntStream.rangeClosed(1, position)
                .mapToObj(place -> scorerRowAt(place, position, id, key))
                .toList();
    }

    private ScorerRow scorerRowAt(int place, int keyPosition, PlayerId id, PlayerKey key) {
        PlayerKey owner = place == keyPosition ? key : new PlayerKey("Others", "Scorer" + place);
        PlayerId ownerId = place == keyPosition ? id : PlayerId.of(1000 + place);
        return new ScorerRow(place, ownerId, owner, 10, 2000, 30);
    }

    private List<GoalkeeperRow> goalkeepersUpTo(int position, PlayerId id, PlayerKey key) {
        return IntStream.rangeClosed(1, position)
                .mapToObj(place -> goalkeeperRowAt(place, position, id, key))
                .toList();
    }

    private GoalkeeperRow goalkeeperRowAt(int place, int keyPosition, PlayerId id, PlayerKey key) {
        PlayerKey owner = place == keyPosition ? key : new PlayerKey("Others", "Keeper" + place);
        PlayerId ownerId = place == keyPosition ? id : PlayerId.of(2000 + place);
        return new GoalkeeperRow(place, ownerId, owner, 20, 3000, 60, 30);
    }

    private Player playerOf(int age, int growth) {
        int level = LEVEL_SIXTY_PERCENT;
        PlayerAttributes attributes = new PlayerAttributes(level, level, level, level, level, level, level, level,
                level);
        DevelopmentTraits traits = new DevelopmentTraits(growth, NEUTRAL_GROWTH);
        return new Player(PLAYER_NAME, Role.MIDFIELDER, age, attributes, traits);
    }
}
