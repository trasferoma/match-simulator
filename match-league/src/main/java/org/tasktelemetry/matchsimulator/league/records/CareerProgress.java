package org.tasktelemetry.matchsimulator.league.records;

import java.util.Collections;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.stream.IntStream;

import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;

public record CareerProgress(long careerId, boolean contourTrackedFromStart, BackfillStatus backfill,
        int matchesPlayed, Map<StreakKind, Streak> streaks, SeasonCounters seasonCounters,
        ConsecutiveSeasons consecutiveSeasons, CareerTotals totals, Set<CountedTransfer> countedTransfers,
        List<FinancialMovement> countedMovements, InheritedBalance inheritedBalance) {

    private static final long UNASSIGNED_CAREER = 0L;
    private static final int NO_MATCH_PLAYED = 0;
    private static final InheritedBalance NO_INHERITED_BALANCE = InheritedBalance.none();

    public CareerProgress {
        Objects.requireNonNull(backfill, "backfill status must not be null");
        Objects.requireNonNull(streaks, "streaks must not be null");
        Objects.requireNonNull(seasonCounters, "season counters must not be null");
        Objects.requireNonNull(consecutiveSeasons, "consecutive seasons must not be null");
        Objects.requireNonNull(totals, "career totals must not be null");
        Objects.requireNonNull(countedTransfers, "counted transfers must not be null");
        Objects.requireNonNull(countedMovements, "counted movements must not be null");
        Objects.requireNonNull(inheritedBalance, "inherited balance must not be null");
        requireMatchesNotNegative(matchesPlayed);
        Map<StreakKind, Streak> ongoing = new EnumMap<>(StreakKind.class);
        ongoing.putAll(streaks);
        streaks = Collections.unmodifiableMap(ongoing);
        Set<CountedTransfer> transfers = new LinkedHashSet<>(countedTransfers);
        countedTransfers = Collections.unmodifiableSet(transfers);
        countedMovements = List.copyOf(countedMovements);
    }

    public CareerProgress(long careerId, boolean contourTrackedFromStart, BackfillStatus backfill,
            int matchesPlayed, Map<StreakKind, Streak> streaks, SeasonCounters seasonCounters,
            ConsecutiveSeasons consecutiveSeasons, CareerTotals totals, Set<CountedTransfer> countedTransfers,
            List<FinancialMovement> countedMovements) {
        this(careerId, contourTrackedFromStart, backfill, matchesPlayed, streaks, seasonCounters,
                consecutiveSeasons, totals, countedTransfers, countedMovements, NO_INHERITED_BALANCE);
    }

    public static CareerProgress none() {
        return blank(true, BackfillStatus.NONE);
    }

    public static CareerProgress takenOver(int balanceThousands, List<FinancialMovement> openingMovements) {
        CareerProgress initial = none();
        InheritedBalance threshold = InheritedBalance.of(balanceThousands);
        return new CareerProgress(initial.careerId, initial.contourTrackedFromStart, initial.backfill,
                initial.matchesPlayed, initial.streaks, initial.seasonCounters, initial.consecutiveSeasons,
                initial.totals, initial.countedTransfers, openingMovements, threshold);
    }

    public static CareerProgress awaitingBackfill(boolean contourTrackedFromStart) {
        return blank(contourTrackedFromStart, BackfillStatus.PENDING);
    }

    public CareerProgress withCareerIdIfUnassigned(long newCareerId) {
        if (careerId != UNASSIGNED_CAREER) {
            return this;
        }
        return new CareerProgress(newCareerId, contourTrackedFromStart, backfill, matchesPlayed, streaks,
                seasonCounters, consecutiveSeasons, totals, countedTransfers, countedMovements, inheritedBalance);
    }

    public CareerProgress withMatchesPlayed(int newMatchesPlayed) {
        return new CareerProgress(careerId, contourTrackedFromStart, backfill, newMatchesPlayed, streaks,
                seasonCounters, consecutiveSeasons, totals, countedTransfers, countedMovements, inheritedBalance);
    }

    public CareerProgress withStateSeeded() {
        return withBackfill(BackfillStatus.BOOK_ONLY);
    }

    public CareerProgress withBookSeeded() {
        return withBackfill(BackfillStatus.NONE);
    }

    public CareerProgress withPlayedMatch(Map<StreakKind, Streak> newStreaks, SeasonCounters newSeasonCounters,
            CareerTotals newTotals) {
        return new CareerProgress(careerId, contourTrackedFromStart, backfill, matchesPlayed + 1, newStreaks,
                newSeasonCounters, consecutiveSeasons, newTotals, countedTransfers, countedMovements,
                inheritedBalance);
    }

    public CareerProgress withSeasonCounters(SeasonCounters newSeasonCounters) {
        return new CareerProgress(careerId, contourTrackedFromStart, backfill, matchesPlayed, streaks,
                newSeasonCounters, consecutiveSeasons, totals, countedTransfers, countedMovements, inheritedBalance);
    }

    public CareerProgress withConsecutiveSeasons(ConsecutiveSeasons newConsecutiveSeasons) {
        return new CareerProgress(careerId, contourTrackedFromStart, backfill, matchesPlayed, streaks,
                seasonCounters, newConsecutiveSeasons, totals, countedTransfers, countedMovements, inheritedBalance);
    }

    public CareerProgress withTotals(CareerTotals newTotals) {
        return new CareerProgress(careerId, contourTrackedFromStart, backfill, matchesPlayed, streaks,
                seasonCounters, consecutiveSeasons, newTotals, countedTransfers, countedMovements, inheritedBalance);
    }

    public CareerProgress withMarketActivity(int closedRounds, List<Transfer> userTransfers) {
        Objects.requireNonNull(userTransfers, "user transfers must not be null");
        Set<CountedTransfer> listed = new LinkedHashSet<>();
        SortedMap<RecordKey, Integer> additions = new TreeMap<>();
        for (Transfer transfer : userTransfers) {
            CountedTransfer counted = CountedTransfer.of(closedRounds, transfer);
            listed.add(counted);
            if (!countedTransfers.contains(counted)) {
                addMarketAmounts(additions, transfer);
            }
        }
        CareerTotals newTotals = totals.plus(additions);
        return new CareerProgress(careerId, contourTrackedFromStart, backfill, matchesPlayed, streaks,
                seasonCounters, consecutiveSeasons, newTotals, listed, countedMovements, inheritedBalance);
    }

    public CareerProgress withEconomyMovements(List<FinancialMovement> userLog) {
        Objects.requireNonNull(userLog, "user movements must not be null");
        int alreadyCounted = countedLengthAtTheStartOf(userLog);
        List<FinancialMovement> fresh = userLog.subList(alreadyCounted, userLog.size());
        SortedMap<RecordKey, Integer> additions = new TreeMap<>();
        fresh.forEach(movement -> addMoneyAmount(additions, movement));
        CareerTotals newTotals = totals.plus(additions);
        return new CareerProgress(careerId, contourTrackedFromStart, backfill, matchesPlayed, streaks,
                seasonCounters, consecutiveSeasons, newTotals, countedTransfers, userLog, inheritedBalance);
    }

    public CareerProgress forNextSeason() {
        SeasonCounters noCounters = SeasonCounters.none();
        Set<CountedTransfer> noTransfers = new LinkedHashSet<>();
        return new CareerProgress(careerId, true, backfill, matchesPlayed, streaks, noCounters,
                consecutiveSeasons, totals, noTransfers, countedMovements, inheritedBalance);
    }

    private CareerProgress withBackfill(BackfillStatus newBackfill) {
        return new CareerProgress(careerId, contourTrackedFromStart, newBackfill, matchesPlayed, streaks,
                seasonCounters, consecutiveSeasons, totals, countedTransfers, countedMovements, inheritedBalance);
    }

    private int countedLengthAtTheStartOf(List<FinancialMovement> userLog) {
        int longest = Math.min(countedMovements.size(), userLog.size());
        return IntStream.iterate(longest, length -> length > 0, length -> length - 1)
                .filter(length -> endsCountedWithTheStartOf(userLog, length))
                .findFirst()
                .orElse(0);
    }

    private boolean endsCountedWithTheStartOf(List<FinancialMovement> userLog, int length) {
        int countedSize = countedMovements.size();
        List<FinancialMovement> countedEnd = countedMovements.subList(countedSize - length, countedSize);
        List<FinancialMovement> logStart = userLog.subList(0, length);
        return countedEnd.equals(logStart);
    }

    private static void addMarketAmounts(SortedMap<RecordKey, Integer> additions, Transfer transfer) {
        boolean purchase = transfer.reason() == TransferReason.USER_PURCHASE;
        RecordKind count = purchase ? RecordKind.TOTAL_PURCHASES : RecordKind.TOTAL_SALES;
        RecordKind money = purchase ? RecordKind.TOTAL_MONEY_SPENT : RecordKind.TOTAL_MONEY_EARNED;
        RecordKey countKey = RecordKey.of(count);
        RecordKey moneyKey = RecordKey.of(money);
        additions.merge(countKey, 1, Integer::sum);
        additions.merge(moneyKey, transfer.priceThousands(), Integer::sum);
    }

    private static void addMoneyAmount(SortedMap<RecordKey, Integer> additions, FinancialMovement movement) {
        Optional<RecordKind> total = moneyTotalOf(movement.cause());
        int amount = Math.abs(movement.amountThousands());
        total.map(RecordKey::of)
                .ifPresent(key -> additions.merge(key, amount, Integer::sum));
    }

    private static Optional<RecordKind> moneyTotalOf(MovementCause cause) {
        return switch (cause) {
            case MATCH_REVENUE -> Optional.of(RecordKind.TOTAL_MATCH_REVENUE);
            case SERIES_SHARE -> Optional.of(RecordKind.TOTAL_SERIES_SHARES);
            case SALARIES, TRANSFER_SALARY -> Optional.of(RecordKind.TOTAL_SALARIES_PAID);
            case OPENING_BUDGET, OPENING_ADJUSTMENT, TRANSFER_PURCHASE, TRANSFER_SALE,
                    TRANSFER_PURCHASE_FREE_AGENT, OWNER_WITHHOLDING -> Optional.empty();
        };
    }

    private static CareerProgress blank(boolean contourTrackedFromStart, BackfillStatus backfill) {
        Map<StreakKind, Streak> noStreaks = new EnumMap<>(StreakKind.class);
        SeasonCounters noCounters = SeasonCounters.none();
        ConsecutiveSeasons noConsecutiveSeasons = ConsecutiveSeasons.none();
        CareerTotals noTotals = CareerTotals.none();
        Set<CountedTransfer> noTransfers = new LinkedHashSet<>();
        List<FinancialMovement> noMovements = List.of();
        return new CareerProgress(UNASSIGNED_CAREER, contourTrackedFromStart, backfill, NO_MATCH_PLAYED, noStreaks,
                noCounters, noConsecutiveSeasons, noTotals, noTransfers, noMovements);
    }

    private static void requireMatchesNotNegative(int matchesPlayed) {
        if (matchesPlayed < NO_MATCH_PLAYED) {
            throw new IllegalArgumentException("matches played must not be negative, was " + matchesPlayed);
        }
    }

    public record ConsecutiveSeasons(int leagueTitles, int cups, int promotions, int relegations) {

        public ConsecutiveSeasons {
            if (leagueTitles < 0 || cups < 0 || promotions < 0 || relegations < 0) {
                throw new IllegalArgumentException("consecutive seasons must not be negative, were " + leagueTitles
                        + ", " + cups + ", " + promotions + " and " + relegations);
            }
        }

        public static ConsecutiveSeasons none() {
            return new ConsecutiveSeasons(0, 0, 0, 0);
        }
    }
}
