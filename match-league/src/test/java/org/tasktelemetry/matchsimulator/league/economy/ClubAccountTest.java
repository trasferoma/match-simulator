package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ClubAccountTest {

    private static final int KEPT = 30;

    private static FinancialMovement movement(MovementCause cause, int amount, int balanceAfter) {
        return new FinancialMovement(cause, amount, balanceAfter, 0, List.of());
    }

    private static ClubAccount emptyAccount(int balance) {
        return new ClubAccount(ClubSize.MEDIUM, balance, List.of());
    }

    @Test
    void anAccountWithoutMovementsAcceptsAnyBalance() {
        assertThat(emptyAccount(-500).balanceThousands()).isEqualTo(-500);
        assertThat(emptyAccount(8000).movements()).isEmpty();
    }

    @Test
    void aChainOfMovementsMustAddUpBetweenOneMovementAndTheNext() {
        FinancialMovement first = movement(MovementCause.OPENING_BUDGET, 1000, 1000);
        FinancialMovement second = movement(MovementCause.SALARIES, -800, 200);

        ClubAccount account = new ClubAccount(ClubSize.SMALL, 200, List.of(first, second));

        assertThat(account.movements()).containsExactly(first, second);
    }

    @Test
    void aBrokenChainIsRefusedWithTheRuleItViolates() {
        FinancialMovement first = movement(MovementCause.OPENING_BUDGET, 1000, 1000);
        FinancialMovement wrong = movement(MovementCause.SALARIES, -800, 250);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ClubAccount(ClubSize.SMALL, 250, List.of(first, wrong)))
                .withMessageContaining("previous balance plus amount")
                .withMessageContaining("must leave a balance of 200")
                .withMessageContaining("found 250");
    }

    @Test
    void theLastBalanceAfterMustBeTheAccountBalance() {
        FinancialMovement only = movement(MovementCause.SERIES_SHARE, 500, 700);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ClubAccount(ClubSize.SMALL, 600, List.of(only)))
                .withMessageContaining("last movement must leave the account balance 600")
                .withMessageContaining("found 700");
    }

    @Test
    void withMovementAddsItAndMovesTheBalance() {
        ClubAccount account = emptyAccount(1000);
        FinancialMovement revenue = movement(MovementCause.MATCH_REVENUE, 462, 1462);

        ClubAccount updated = account.withMovement(revenue, KEPT);

        assertThat(updated.balanceThousands()).isEqualTo(1462);
        assertThat(updated.movements()).containsExactly(revenue);
        assertThat(account.movements()).isEmpty();
    }

    @Test
    void withMovementRefusesABalanceAfterThatDoesNotFollowTheAmount() {
        ClubAccount account = emptyAccount(1000);
        FinancialMovement wrong = movement(MovementCause.MATCH_REVENUE, 462, 1500);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> account.withMovement(wrong, KEPT))
                .withMessageContaining("balance plus amount")
                .withMessageContaining("found 1500");
    }

    @Test
    void theLogKeepsOnlyTheMostRecentMovements() {
        ClubAccount account = emptyAccount(0);
        for (int step = 1; step <= 35; step++) {
            FinancialMovement revenue = movement(MovementCause.MATCH_REVENUE, 10, step * 10);
            account = account.withMovement(revenue, KEPT);
        }

        assertThat(account.movements()).hasSize(30);
        assertThat(account.movements().getFirst().balanceAfterThousands()).isEqualTo(60);
        assertThat(account.movements().getLast().balanceAfterThousands()).isEqualTo(350);
        assertThat(account.balanceThousands()).isEqualTo(350);
    }

    @Test
    void theKeptMovementsMustBePositive() {
        ClubAccount account = emptyAccount(0);
        FinancialMovement revenue = movement(MovementCause.MATCH_REVENUE, 10, 10);

        assertThatIllegalArgumentException()
                .isThrownBy(() -> account.withMovement(revenue, 0))
                .withMessageContaining("kept movements must be positive")
                .withMessageContaining("found 0");
    }

    @Test
    void withoutLogKeepsTheBalanceAndDropsTheMovements() {
        FinancialMovement revenue = movement(MovementCause.MATCH_REVENUE, 10, 10);
        ClubAccount account = emptyAccount(0).withMovement(revenue, KEPT);

        ClubAccount computerAccount = account.withoutLog();

        assertThat(computerAccount.balanceThousands()).isEqualTo(10);
        assertThat(computerAccount.size()).isEqualTo(ClubSize.MEDIUM);
        assertThat(computerAccount.movements()).isEmpty();
    }

    @Test
    void theThreeArgumentConstructorStartsWithAnEmptySizeTrack() {
        assertThat(emptyAccount(0).sizeTrack()).isEqualTo(ClubSizeTrack.none());
    }

    @Test
    void withSizeChangesSizeAndTrackKeepingBalanceAndMovements() {
        FinancialMovement revenue = movement(MovementCause.MATCH_REVENUE, 10, 10);
        ClubAccount account = emptyAccount(0).withMovement(revenue, KEPT);
        ClubSizeTrack track = new ClubSizeTrack(1, 2);

        ClubAccount resized = account.withSize(ClubSize.LARGE, track);

        assertThat(resized.size()).isEqualTo(ClubSize.LARGE);
        assertThat(resized.sizeTrack()).isEqualTo(track);
        assertThat(resized.balanceThousands()).isEqualTo(10);
        assertThat(resized.movements()).containsExactly(revenue);
    }

    @Test
    void withMovementAndWithoutLogKeepTheSizeTrack() {
        ClubSizeTrack track = new ClubSizeTrack(1, 2);
        ClubAccount account = emptyAccount(0).withSize(ClubSize.MEDIUM, track);
        FinancialMovement revenue = movement(MovementCause.MATCH_REVENUE, 10, 10);

        ClubAccount extended = account.withMovement(revenue, KEPT);

        assertThat(extended.sizeTrack()).isEqualTo(track);
        assertThat(extended.withoutLog().sizeTrack()).isEqualTo(track);
    }

    @ParameterizedTest
    @CsvSource({
            "-1, 0, seasonsFarBelowExpectations, -1",
            "0, -3, seasonsLargeInLowestSeries, -3"
    })
    void aNegativeSizeTrackCounterIsRefusedNamingCounterAndValue(int farBelow, int largeInLowest,
            String counterName, int value) {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new ClubSizeTrack(farBelow, largeInLowest))
                .withMessageContaining(counterName)
                .withMessageContaining("found " + value);
    }

    @Test
    void aMovementWithANegativeClosedRoundsCountIsRefused() {
        assertThatIllegalArgumentException()
                .isThrownBy(() -> new FinancialMovement(MovementCause.SALARIES, -1, 0, -1, List.of()))
                .withMessageContaining("found -1");
    }

    @Test
    void nullsAreRefused() {
        assertThatNullPointerException()
                .isThrownBy(() -> new ClubAccount(null, 0, List.of()))
                .withMessageContaining("club size must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> new FinancialMovement(null, 0, 0, 0, List.of()))
                .withMessageContaining("movement cause must not be null");
    }
}
