package org.tasktelemetry.matchsimulator.league.market.computer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.ADULT_AGE;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.BRAVO;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.CHARLIE;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.DEFAULT_BALANCE;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.DELTA;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.FIVE_STARS_LEVEL;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.FLOOR_LEVEL;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.FOUR_STARS_LEVEL;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.SALARY;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.THREE_STARS_LEVEL;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.USER;
import static org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.nameOf;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerMove.Kind;
import org.tasktelemetry.matchsimulator.league.market.computer.ComputerSeasons.Roster;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;

class ComputerTransferPolicyTest {

    private static final int RESERVE_OF_AN_ORDINARY_CLUB = 420;
    private static final int LOW_BALANCE = 100;
    private static final int OLDER_AGE = 34;
    private static final int YOUNGER_AGE = 25;
    private static final int USER_PERCENT_AS_BARGAIN = 40;
    private static final int FRESH_LISTING = 0;
    private static final int OLD_LISTING_ROUNDS = 2;
    private static final int FULL_PRICE = 100;
    private static final int BARGAIN_PERCENT = 60;

    private final ComputerMarketKit kit = ComputerMarketKit.standard();
    private final ComputerTransferPolicy policy = kit.policy();

    @Test
    void theReinforcementIsLookedForInTheRoleOfTheWeakestStarter() {
        Season season = seasonOf(weakGoalkeepersSquad());
        PlayerId goalkeeper = freeAgent(season, 1, "Free Goalkeeper", Role.GOALKEEPER, THREE_STARS_LEVEL);
        freeAgent(season, 2, "Free Forward", Role.FORWARD, FIVE_STARS_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_REINFORCEMENT, goalkeeper));
    }

    @Test
    void aCandidateWithoutMoreStarsThanTheWeakestStarterIsNotAReinforcement() {
        Season season = seasonOf(weakGoalkeepersSquad());
        freeAgent(season, 1, "Free Goalkeeper", Role.GOALKEEPER, FLOOR_LEVEL);
        freeAgent(season, 2, "Free Defender", Role.DEFENDER, FIVE_STARS_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void withoutCandidatesThereIsNoMove() {
        Season season = seasonOf(weakGoalkeepersSquad());

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void aCandidateWhoLeavesTheReserveAfterPriceAndAYearOfSalaryIsBought() {
        Player candidate = ComputerSeasons.player("Free Goalkeeper", Role.GOALKEEPER, ADULT_AGE, THREE_STARS_LEVEL);
        int outlay = kit.priceRule().freeAgentPriceOf(candidate) + SALARY;
        Season season = seasonOf(weakGoalkeepersSquad(), outlay + RESERVE_OF_AN_ORDINARY_CLUB);
        PlayerId id = ComputerSeasons.addFreeAgent(season, 1, candidate);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_REINFORCEMENT, id));
    }

    @Test
    void aCandidateWhoWouldLeaveLessThanTheReserveIsOutOfReach() {
        Player candidate = ComputerSeasons.player("Free Goalkeeper", Role.GOALKEEPER, ADULT_AGE, THREE_STARS_LEVEL);
        int outlay = kit.priceRule().freeAgentPriceOf(candidate) + SALARY;
        Season season = seasonOf(weakGoalkeepersSquad(), outlay + RESERVE_OF_AN_ORDINARY_CLUB - 1);
        ComputerSeasons.addFreeAgent(season, 1, candidate);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void theStrongestAffordableCandidateIsChosenFirst() {
        Season season = seasonOf(weakGoalkeepersSquad());
        PlayerId strongest = freeAgent(season, 1, "Strong Goalkeeper", Role.GOALKEEPER, FOUR_STARS_LEVEL);
        freeAgent(season, 2, "Middling Goalkeeper", Role.GOALKEEPER, THREE_STARS_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_REINFORCEMENT, strongest));
    }

    @Test
    void atTheSameLevelTheYoungestCandidateWins() {
        Season season = seasonOf(weakGoalkeepersSquad());
        PlayerId youngest = freeAgent(season, 1, "Young Goalkeeper", Role.GOALKEEPER, YOUNGER_AGE, FOUR_STARS_LEVEL);
        freeAgent(season, 2, "Old Goalkeeper", Role.GOALKEEPER, OLDER_AGE, FOUR_STARS_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_REINFORCEMENT, youngest));
    }

    @Test
    void atTheSameLevelAndAgeTheLowestIdentifierWins() {
        Season season = seasonOf(weakGoalkeepersSquad());
        freeAgent(season, 1, "First Goalkeeper", Role.GOALKEEPER, FOUR_STARS_LEVEL);
        PlayerId lowestId = freeAgent(season, 2, "Second Goalkeeper", Role.GOALKEEPER, FOUR_STARS_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_REINFORCEMENT, lowestId));
    }

    @Test
    void aCandidateWhoseNameIsAlreadyInTheRosterIsSkipped() {
        Season season = seasonOf(weakGoalkeepersSquad());
        String takenName = nameOf(BRAVO, Role.GOALKEEPER, 1);
        freeAgent(season, 1, takenName, Role.GOALKEEPER, FIVE_STARS_LEVEL);
        PlayerId other = freeAgent(season, 2, "Other Goalkeeper", Role.GOALKEEPER, FOUR_STARS_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_REINFORCEMENT, other));
    }

    @Test
    void aBargainIsSoughtOnlyInTheRolesUnderTheTargetNumber() {
        Season season = seasonOf(holeInDefenceSquad());
        freeAgent(season, 1, "Free Midfielder", Role.MIDFIELDER, FLOOR_LEVEL);
        PlayerId defender = freeAgent(season, 2, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_BARGAIN, defender));
    }

    @Test
    void withoutAHoleInTheRosterNoBargainIsBought() {
        Season season = seasonOf(ComputerSeasons.standardSquad(BRAVO, FIVE_STARS_LEVEL));
        freeAgent(season, 1, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void aListingAtFullPriceIsNotABargain() {
        Season season = seasonOf(holeInDefenceSquad());
        PlayerId defender = idOf(season, CHARLIE, nameOf(CHARLIE, Role.DEFENDER, 1));
        ComputerSeasons.list(season, defender, CHARLIE, FULL_PRICE);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void theBargainWithTheLowestPriceToValueRatioWins() {
        Season season = seasonOf(holeInDefenceSquad());
        freeAgent(season, 1, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);
        PlayerId userDefender = idOf(season, USER, nameOf(USER, Role.DEFENDER, 1));
        ComputerSeasons.list(season, userDefender, USER, USER_PERCENT_AS_BARGAIN);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_BARGAIN, userDefender));
    }

    @Test
    void atTheSameRatioTheStrongerBargainWins() {
        Season season = seasonOf(holeInDefenceSquad());
        freeAgent(season, 1, "Weak Defender", Role.DEFENDER, FLOOR_LEVEL);
        PlayerId stronger = freeAgent(season, 2, "Strong Defender", Role.DEFENDER, FIVE_STARS_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_BARGAIN, stronger));
    }

    @Test
    void atTheSameRatioAndLevelTheLowestIdentifierWins() {
        Season season = seasonOf(holeInDefenceSquad());
        freeAgent(season, 1, "First Defender", Role.DEFENDER, FLOOR_LEVEL);
        PlayerId lowestId = freeAgent(season, 2, "Second Defender", Role.DEFENDER, FLOOR_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_BARGAIN, lowestId));
    }

    @Test
    void theReinforcementComesBeforeTheBargain() {
        Season season = seasonOf(holeInDefenceWithWeakGoalkeepersSquad());
        PlayerId goalkeeper = freeAgent(season, 1, "Free Goalkeeper", Role.GOALKEEPER, FOUR_STARS_LEVEL);
        freeAgent(season, 2, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_REINFORCEMENT, goalkeeper));
    }

    @Test
    void theNewBargainsAreTheFreshListingsPricedBelowTheBargainShare() {
        Season season = seasonOf(holeInDefenceSquad());
        PlayerId freshBargain = idOf(season, USER, nameOf(USER, Role.DEFENDER, 1));
        PlayerId freshFullPrice = idOf(season, USER, nameOf(USER, Role.DEFENDER, 2));
        PlayerId oldBargain = idOf(season, USER, nameOf(USER, Role.DEFENDER, 3));
        ComputerSeasons.list(season, freshBargain, USER, BARGAIN_PERCENT, FRESH_LISTING);
        ComputerSeasons.list(season, freshFullPrice, USER, FULL_PRICE, FRESH_LISTING);
        ComputerSeasons.list(season, oldBargain, USER, BARGAIN_PERCENT, OLD_LISTING_ROUNDS);
        freeAgent(season, 1, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);

        List<PlayerId> newBargains = policy.newBargainsOf(season);

        assertThat(newBargains).containsExactly(freshBargain);
    }

    @Test
    void aBargainMoveConsidersOnlyTheNewBargainsItIsGiven() {
        Season season = seasonOf(holeInDefenceSquad());
        freeAgent(season, 1, "Better Defender", Role.DEFENDER, FIVE_STARS_LEVEL);
        PlayerId given = freeAgent(season, 2, "Given Defender", Role.DEFENDER, FLOOR_LEVEL);

        Optional<ComputerMove> move = policy.bargainMoveOf(season, BRAVO, List.of(given));

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_BARGAIN, given));
    }

    @Test
    void aBargainMoveNeedsAHoleInTheRoster() {
        Season season = seasonOf(ComputerSeasons.standardSquad(BRAVO, FIVE_STARS_LEVEL));
        PlayerId given = freeAgent(season, 1, "Given Defender", Role.DEFENDER, FLOOR_LEVEL);

        Optional<ComputerMove> move = policy.bargainMoveOf(season, BRAVO, List.of(given));

        assertThat(move).isEmpty();
    }

    @Test
    void aBargainMoveIsNotMadeByAClubWithAFullRoster() {
        Season season = seasonOf(fullRosterWithAHoleInDefence());
        PlayerId given = freeAgent(season, 1, "Given Defender", Role.DEFENDER, FLOOR_LEVEL);

        Optional<ComputerMove> move = policy.bargainMoveOf(season, BRAVO, List.of(given));

        assertThat(move).isEmpty();
    }

    @Test
    void aFullRosterListsTheLeastUsefulPlayerOfTheRoleWithTheLargestSurplus() {
        Squad squad = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 3, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 1, FIVE_STARS_LEVEL)
                .add(Role.FORWARD, 1, FIVE_STARS_LEVEL)
                .add(Role.FORWARD, 1, FOUR_STARS_LEVEL)
                .add(Role.FORWARD, 1, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 1, FLOOR_LEVEL)
                .add(Role.FORWARD, 1, FOUR_STARS_LEVEL)
                .add(Role.FORWARD, 1, FIVE_STARS_LEVEL)
                .squad();
        Season season = seasonOf(squad);
        PlayerId weakestForward = idOf(season, BRAVO, nameOf(BRAVO, Role.FORWARD, 5));

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.LIST_FOR_SALE, weakestForward));
    }

    @Test
    void aFullRosterListsInsteadOfBuyingAReinforcementWithinReach() {
        Season season = seasonOf(fullRosterWithWeakGoalkeepers(7));
        freeAgent(season, 1, "Free Goalkeeper", Role.GOALKEEPER, FIVE_STARS_LEVEL);
        PlayerId lastForward = idOf(season, BRAVO, nameOf(BRAVO, Role.FORWARD, 7));

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.LIST_FOR_SALE, lastForward));
    }

    @Test
    void theSameRosterWithAFreePlaceBuysTheReinforcement() {
        Season season = seasonOf(fullRosterWithWeakGoalkeepers(6));
        PlayerId goalkeeper = freeAgent(season, 1, "Free Goalkeeper", Role.GOALKEEPER, FIVE_STARS_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_REINFORCEMENT, goalkeeper));
    }

    @Test
    void twoRolesWithTheSameSurplusListFromTheFirstInTheOrderAttackMidfieldDefenceGoalkeeper() {
        Squad attackAndDefence = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 9, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 1, FLOOR_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 5, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 1, FLOOR_LEVEL)
                .squad();
        Squad midfieldAndDefence = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 9, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 1, FLOOR_LEVEL)
                .add(Role.MIDFIELDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 1, FLOOR_LEVEL)
                .add(Role.FORWARD, 4, THREE_STARS_LEVEL)
                .squad();
        Season attackSeason = seasonOf(attackAndDefence);
        Season midfieldSeason = seasonOf(midfieldAndDefence);

        Optional<ComputerMove> attackMove = policy.moveOf(attackSeason, BRAVO);
        Optional<ComputerMove> midfieldMove = policy.moveOf(midfieldSeason, BRAVO);

        PlayerId weakestForward = idOf(attackSeason, BRAVO, nameOf(BRAVO, Role.FORWARD, 6));
        PlayerId weakestMidfielder = idOf(midfieldSeason, BRAVO, nameOf(BRAVO, Role.MIDFIELDER, 9));
        assertThat(attackMove).contains(new ComputerMove(BRAVO, Kind.LIST_FOR_SALE, weakestForward));
        assertThat(midfieldMove).contains(new ComputerMove(BRAVO, Kind.LIST_FOR_SALE, weakestMidfielder));
    }

    @Test
    void inTheRoleTheOldestPlayerGoesWhenTheStarsAreTheSame() {
        Squad squad = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 1, FLOOR_LEVEL, YOUNGER_AGE)
                .add(Role.FORWARD, 1, FLOOR_LEVEL + 5, OLDER_AGE)
                .add(Role.FORWARD, 6, THREE_STARS_LEVEL)
                .squad();
        Season season = seasonOf(squad);
        PlayerId oldest = idOf(season, BRAVO, nameOf(BRAVO, Role.FORWARD, 2));

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.LIST_FOR_SALE, oldest));
    }

    @Test
    void atTheSameStarsAndAgeTheHighestIdentifierGoes() {
        Season season = seasonOf(fullRosterWithWeakGoalkeepers(7));
        PlayerId highestId = idOf(season, BRAVO, nameOf(BRAVO, Role.FORWARD, 7));

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.LIST_FOR_SALE, highestId));
    }

    @Test
    void aClubBelowTheReserveListsEvenWithoutAFullRoster() {
        Squad squad = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, THREE_STARS_LEVEL)
                .add(Role.GOALKEEPER, 1, FLOOR_LEVEL)
                .add(Role.DEFENDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 4, THREE_STARS_LEVEL)
                .squad();
        Season season = seasonOf(squad, LOW_BALANCE);
        PlayerId weakestGoalkeeper = idOf(season, BRAVO, nameOf(BRAVO, Role.GOALKEEPER, 3));

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.LIST_FOR_SALE, weakestGoalkeeper));
    }

    @Test
    void aClubWithoutASurplusInAnyRoleDoesNotList() {
        Season season = seasonOf(ComputerSeasons.standardSquad(BRAVO, THREE_STARS_LEVEL), LOW_BALANCE);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void aListingThatWouldBreakTheRosterMinimumIsNotMade() {
        Squad squad = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 4, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 5, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 5, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 4, THREE_STARS_LEVEL)
                .squad();
        Season season = seasonOf(squad, LOW_BALANCE);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void aClubWithAListingAlreadyOpenDoesNotListAnotherPlayer() {
        Season season = seasonOf(fullRosterWithWeakGoalkeepers(7));
        PlayerId alreadyListed = idOf(season, BRAVO, nameOf(BRAVO, Role.FORWARD, 1));
        ComputerSeasons.list(season, alreadyListed, BRAVO, FULL_PRICE);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void theSaleConditionOfTheSeasonOpeningCountsTheBalanceNetOfThePayroll() {
        Squad squad = Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 3, THREE_STARS_LEVEL)
                .add(Role.DEFENDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 4, THREE_STARS_LEVEL)
                .squad();
        int balanceAbovePayrollByLessThanTheReserve = 2500;
        Season season = seasonOf(squad, balanceAbovePayrollByLessThanTheReserve);
        PlayerId lastGoalkeeper = idOf(season, BRAVO, nameOf(BRAVO, Role.GOALKEEPER, 3));

        Optional<ComputerMove> duringTheSeason = policy.moveOf(season, BRAVO);
        Optional<ComputerMove> atTheOpening = policy.openingMoveOf(season, BRAVO);

        assertThat(duringTheSeason).isEmpty();
        assertThat(atTheOpening).contains(new ComputerMove(BRAVO, Kind.LIST_FOR_SALE, lastGoalkeeper));
    }

    @Test
    void aClubBelowTheMinimumBuysAnythingInTheRoleToRestoreEvenWithoutABargain() {
        Season season = seasonOf(belowTheMinimumInDefenceSquad());
        PlayerId defender = idOf(season, CHARLIE, nameOf(CHARLIE, Role.DEFENDER, 1));
        ComputerSeasons.list(season, defender, CHARLIE, FULL_PRICE);

        Optional<ComputerMove> move = policy.minimumMoveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_TO_MINIMUM, defender));
    }

    @Test
    void belowTheMinimumTheLowestPriceToValueRatioInTheRoleToRestoreWins() {
        Season season = seasonOf(belowTheMinimumInDefenceSquad());
        PlayerId listed = idOf(season, CHARLIE, nameOf(CHARLIE, Role.DEFENDER, 1));
        ComputerSeasons.list(season, listed, CHARLIE, FULL_PRICE);
        PlayerId freeDefender = freeAgent(season, 1, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);
        freeAgent(season, 2, "Free Goalkeeper", Role.GOALKEEPER, FLOOR_LEVEL);

        Optional<ComputerMove> move = policy.minimumMoveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_TO_MINIMUM, freeDefender));
    }

    @Test
    void theMinimumRuleComesBeforeTheReinforcement() {
        Season season = seasonOf(belowTheMinimumInDefenceSquad());
        PlayerId freeDefender = freeAgent(season, 1, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);
        freeAgent(season, 2, "Free Goalkeeper", Role.GOALKEEPER, FIVE_STARS_LEVEL);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).contains(new ComputerMove(BRAVO, Kind.BUY_TO_MINIMUM, freeDefender));
    }

    @Test
    void aClubBelowTheMinimumNeverListsAPlayer() {
        Season season = seasonOf(belowTheMinimumInDefenceSquad(), LOW_BALANCE);

        Optional<ComputerMove> move = policy.moveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void belowTheMinimumWithNothingWithinReachThereIsNoMove() {
        int tooLittle = 500;
        Season season = seasonOf(belowTheMinimumInDefenceSquad(), tooLittle);
        freeAgent(season, 1, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);

        Optional<ComputerMove> move = policy.minimumMoveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void aClubAtItsMinimumHasNoMinimumMove() {
        Season season = seasonOf(ComputerSeasons.standardSquad(BRAVO, THREE_STARS_LEVEL));
        freeAgent(season, 1, "Free Defender", Role.DEFENDER, FLOOR_LEVEL);

        Optional<ComputerMove> move = policy.minimumMoveOf(season, BRAVO);

        assertThat(move).isEmpty();
    }

    @Test
    void theMissingArgumentsAreRefused() {
        Season season = seasonOf(ComputerSeasons.standardSquad(BRAVO, THREE_STARS_LEVEL));

        assertThatNullPointerException().isThrownBy(() -> policy.moveOf(null, BRAVO));
        assertThatNullPointerException().isThrownBy(() -> policy.moveOf(season, null));
        assertThatNullPointerException().isThrownBy(() -> policy.bargainMoveOf(season, BRAVO, null));
    }

    private Season seasonOf(Squad bravo) {
        return seasonOf(bravo, DEFAULT_BALANCE);
    }

    private Season seasonOf(Squad bravo, int bravoBalance) {
        Squad user = ComputerSeasons.standardSquad(USER, THREE_STARS_LEVEL);
        Squad charlie = ComputerSeasons.standardSquad(CHARLIE, FIVE_STARS_LEVEL);
        Squad delta = ComputerSeasons.standardSquad(DELTA, FIVE_STARS_LEVEL);
        League league = ComputerSeasons.league(user, bravo, charlie, delta);
        return ComputerSeasons.season(league, 1, ComputerSeasons.finances(BRAVO, bravoBalance, SALARY));
    }

    private PlayerId freeAgent(Season season, int number, String name, Role role, int level) {
        return freeAgent(season, number, name, role, ADULT_AGE, level);
    }

    private PlayerId freeAgent(Season season, int number, String name, Role role, int age, int level) {
        Player player = ComputerSeasons.player(name, role, age, level);
        return ComputerSeasons.addFreeAgent(season, number, player);
    }

    private PlayerId idOf(Season season, String team, String playerName) {
        return season.league().idOf(team, playerName);
    }

    private Squad weakGoalkeepersSquad() {
        return Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, FLOOR_LEVEL)
                .add(Role.DEFENDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 4, THREE_STARS_LEVEL)
                .squad();
    }

    private Squad holeInDefenceSquad() {
        return Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, FIVE_STARS_LEVEL)
                .add(Role.DEFENDER, 7, FIVE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, FIVE_STARS_LEVEL)
                .add(Role.FORWARD, 4, FIVE_STARS_LEVEL)
                .squad();
    }

    private Squad holeInDefenceWithWeakGoalkeepersSquad() {
        return Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, FLOOR_LEVEL)
                .add(Role.DEFENDER, 7, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 4, THREE_STARS_LEVEL)
                .squad();
    }

    private Squad fullRosterWithAHoleInDefence() {
        return Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, FIVE_STARS_LEVEL)
                .add(Role.DEFENDER, 7, FIVE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, FIVE_STARS_LEVEL)
                .add(Role.FORWARD, 9, FIVE_STARS_LEVEL)
                .squad();
    }

    private Squad fullRosterWithWeakGoalkeepers(int forwards) {
        return Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 3, FLOOR_LEVEL)
                .add(Role.DEFENDER, 8, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 7, THREE_STARS_LEVEL)
                .add(Role.FORWARD, forwards, THREE_STARS_LEVEL)
                .squad();
    }

    private Squad belowTheMinimumInDefenceSquad() {
        return Roster.of(BRAVO)
                .add(Role.GOALKEEPER, 2, FLOOR_LEVEL)
                .add(Role.DEFENDER, 4, THREE_STARS_LEVEL)
                .add(Role.MIDFIELDER, 6, THREE_STARS_LEVEL)
                .add(Role.FORWARD, 6, THREE_STARS_LEVEL)
                .squad();
    }
}
