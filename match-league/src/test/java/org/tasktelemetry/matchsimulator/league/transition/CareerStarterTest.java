package org.tasktelemetry.matchsimulator.league.transition;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.records.RecordBook;
import org.tasktelemetry.matchsimulator.league.records.RecordKeeper;
import org.tasktelemetry.matchsimulator.league.records.RecordKey;
import org.tasktelemetry.matchsimulator.league.records.RecordKind;
import org.tasktelemetry.matchsimulator.league.records.RecordMark;

class CareerStarterTest {

    private static final String CHOSEN = "a1";
    private static final int ACCUMULATED_BALANCE = 5000;

    private final CareerStarter starter = CareerStarter.standard();
    private final RecordKeeper keeper = RecordKeeper.standard();

    @Test
    void theCareerOpensWithBudgetAndSalariesLeavingTheAccumulatedBalanceOutOfTheTotals() {
        Season season = seasonWithAccumulatedBalance();
        int payroll = season.economy().contracts().payrollOf(season.league().teamNamed(CHOSEN).playerIds());

        starter.start(season, CHOSEN);
        keeper.afterClubChange(season, RecordBook.empty());

        ClubAccount account = season.economy().account(CHOSEN);
        assertThat(season.league().userTeam()).contains(CHOSEN);
        assertThat(account.balanceThousands()).isEqualTo(ACCUMULATED_BALANCE);
        assertThat(account.movements())
                .extracting(FinancialMovement::cause, FinancialMovement::amountThousands,
                        FinancialMovement::balanceAfterThousands)
                .containsExactly(
                        tuple(MovementCause.OPENING_BUDGET, ACCUMULATED_BALANCE + payroll,
                                ACCUMULATED_BALANCE + payroll),
                        tuple(MovementCause.SALARIES, -payroll, ACCUMULATED_BALANCE));
        RecordKey salariesPaid = RecordKey.of(RecordKind.TOTAL_SALARIES_PAID);
        assertThat(season.careerProgress().totals().valueOf(salariesPaid)).isZero();
    }

    @ParameterizedTest
    @ValueSource(ints = {-1, 0, 1})
    void onlyABalanceBeyondTheInheritedOneIsABalanceRecord(int change) {
        Season season = seasonWithAccumulatedBalance();
        starter.start(season, CHOSEN);
        int balance = ACCUMULATED_BALANCE + change;
        recordBalance(season, balance);

        RecordBook book = keeper.afterClubChange(season, RecordBook.empty()).book();

        assertThat(balanceRecord(book, RecordKind.HIGHEST_BALANCE))
                .isEqualTo(change > 0 ? Optional.of(balance) : Optional.empty());
        assertThat(balanceRecord(book, RecordKind.LOWEST_BALANCE))
                .isEqualTo(change < 0 ? Optional.of(balance) : Optional.empty());
    }

    @Test
    void withoutAnInheritedBalanceTheCurrentOneIsBothBalanceRecords() {
        Season season = FirstSeasonStarter.standard().start(CupSeasons.twoSeriesLeague(CHOSEN));
        recordBalance(season, ACCUMULATED_BALANCE);

        RecordBook book = keeper.afterClubChange(season, RecordBook.empty()).book();

        assertThat(balanceRecord(book, RecordKind.HIGHEST_BALANCE)).contains(ACCUMULATED_BALANCE);
        assertThat(balanceRecord(book, RecordKind.LOWEST_BALANCE)).contains(ACCUMULATED_BALANCE);
    }

    private static Season seasonWithAccumulatedBalance() {
        Season season = FirstSeasonStarter.standard().start(CupSeasons.twoSeriesLeague(null));
        recordBalance(season, ACCUMULATED_BALANCE);
        return season;
    }

    private static void recordBalance(Season season, int balance) {
        LeagueEconomy economy = season.economy();
        ClubAccount current = economy.account(CHOSEN);
        ClubAccount changed = new ClubAccount(current.size(), balance, List.of());
        LeagueEconomy updated = economy.withAccount(CHOSEN, changed);
        season.recordEconomy(updated);
    }

    private static Optional<Integer> balanceRecord(RecordBook book, RecordKind kind) {
        return book.markOf(RecordKey.of(kind))
                .map(RecordMark::value);
    }
}
