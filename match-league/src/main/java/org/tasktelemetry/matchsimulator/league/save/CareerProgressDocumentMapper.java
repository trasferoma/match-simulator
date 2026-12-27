package org.tasktelemetry.matchsimulator.league.save;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.records.BackfillStatus;
import org.tasktelemetry.matchsimulator.league.records.CareerProgress;
import org.tasktelemetry.matchsimulator.league.records.CareerProgress.ConsecutiveSeasons;
import org.tasktelemetry.matchsimulator.league.records.CareerTotals;
import org.tasktelemetry.matchsimulator.league.records.CountedTransfer;
import org.tasktelemetry.matchsimulator.league.records.InheritedBalance;
import org.tasktelemetry.matchsimulator.league.records.RecordKey;
import org.tasktelemetry.matchsimulator.league.records.RecordKind;
import org.tasktelemetry.matchsimulator.league.records.SeasonCounters;
import org.tasktelemetry.matchsimulator.league.records.Streak;
import org.tasktelemetry.matchsimulator.league.records.StreakKind;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.CareerProgressEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.CareerTotalEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ConsecutiveSeasonsEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.CountedTransferEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.MovementEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.SeasonCountersEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.StreakEntry;

final class CareerProgressDocumentMapper {

    private static final String CAREER_FIELD = "careerProgress";
    private static final String STREAKS_FIELD = CAREER_FIELD + ".streaks";
    private static final String SEASON_COUNTERS_FIELD = CAREER_FIELD + ".seasonCounters";
    private static final String CONSECUTIVE_FIELD = CAREER_FIELD + ".consecutiveSeasons";
    private static final String TOTALS_FIELD = CAREER_FIELD + ".totals";
    private static final String TRANSFERS_FIELD = CAREER_FIELD + ".countedTransfers";
    private static final String MOVEMENTS_FIELD = CAREER_FIELD + ".countedMovements";

    private final SaveFileErrors errors;

    CareerProgressDocumentMapper(SaveFileErrors errors) {
        this.errors = Objects.requireNonNull(errors, "save file errors must not be null");
    }

    CareerProgressEntry toEntry(Season season) {
        CareerProgress progress = season.careerProgress();
        CareerProgress untouched = CareerProgress.none();
        if (progress.equals(untouched)) {
            return null;
        }
        List<StreakEntry> streaks = progress.streaks().entrySet().stream()
                .map(this::toStreakEntry)
                .toList();
        SeasonCountersEntry seasonCounters = toSeasonCountersEntry(progress.seasonCounters());
        ConsecutiveSeasonsEntry consecutiveSeasons = toConsecutiveSeasonsEntry(progress.consecutiveSeasons());
        List<CareerTotalEntry> totals = progress.totals().values().entrySet().stream()
                .map(this::toCareerTotalEntry)
                .toList();
        List<CountedTransferEntry> transfers = progress.countedTransfers().stream()
                .map(this::toCountedTransferEntry)
                .toList();
        List<MovementEntry> movements = progress.countedMovements().stream()
                .map(this::toMovementEntry)
                .toList();
        Integer inheritedBalance = toInheritedBalanceValue(progress.inheritedBalance());
        return new CareerProgressEntry(progress.careerId(), progress.contourTrackedFromStart(),
                progress.backfill().name(), progress.matchesPlayed(), streaks, seasonCounters, consecutiveSeasons,
                totals, transfers, movements, inheritedBalance);
    }

    void restore(SeasonDocument document, Season season) {
        if (document.formatVersion() < SeasonDocument.FIRST_VERSION_WITH_CAREER_PROGRESS) {
            CareerProgress pending = pendingProgressOf(season);
            season.recordCareerProgress(pending);
            return;
        }
        CareerProgressEntry entry = document.careerProgress();
        if (entry == null) {
            return;
        }
        CareerProgress progress = toProgress(entry);
        season.recordCareerProgress(progress);
    }

    private CareerProgress pendingProgressOf(Season season) {
        boolean noRoundClosed = season.closedRoundCount() == 0;
        boolean noCupTurnClosed = season.cup().closedTurns().isEmpty();
        return CareerProgress.awaitingBackfill(noRoundClosed && noCupTurnClosed);
    }

    private Integer toInheritedBalanceValue(InheritedBalance inherited) {
        OptionalInt balance = inherited.balanceThousands();
        return balance.isPresent() ? balance.getAsInt() : null;
    }

    private StreakEntry toStreakEntry(Map.Entry<StreakKind, Streak> ongoing) {
        Streak streak = ongoing.getValue();
        return new StreakEntry(ongoing.getKey().name(), streak.length(), streak.firstMatch());
    }

    private SeasonCountersEntry toSeasonCountersEntry(SeasonCounters counters) {
        return new SeasonCountersEntry(counters.cleanSheets(), counters.failedToScore(), counters.yellowCards(),
                counters.redCards(), counters.injuries());
    }

    private ConsecutiveSeasonsEntry toConsecutiveSeasonsEntry(ConsecutiveSeasons consecutive) {
        return new ConsecutiveSeasonsEntry(consecutive.leagueTitles(), consecutive.cups(), consecutive.promotions(),
                consecutive.relegations());
    }

    private CareerTotalEntry toCareerTotalEntry(Map.Entry<RecordKey, Integer> total) {
        RecordKey key = total.getKey();
        return new CareerTotalEntry(key.kind().name(), key.division(), total.getValue());
    }

    private CountedTransferEntry toCountedTransferEntry(CountedTransfer transfer) {
        String sellerTeam = transfer.sellerTeam().orElse(null);
        return new CountedTransferEntry(transfer.closedRounds(), transfer.id().value(), sellerTeam,
                transfer.buyerTeam(), transfer.priceThousands());
    }

    private MovementEntry toMovementEntry(FinancialMovement movement) {
        String cause = movement.cause().name();
        return new MovementEntry(cause, movement.amountThousands(), movement.balanceAfterThousands(),
                movement.closedRounds(), movement.arguments());
    }

    private CareerProgress toProgress(CareerProgressEntry entry) {
        Long careerId = requireMember(entry.careerId(), CAREER_FIELD, "careerId");
        Boolean contourTracked = requireMember(entry.contourTrackedFromStart(), CAREER_FIELD,
                "contourTrackedFromStart");
        String backfillText = requireMember(entry.backfill(), CAREER_FIELD, "backfill");
        BackfillStatus backfill = toEnum(BackfillStatus.class, backfillText, CAREER_FIELD + ".backfill");
        Integer matchesPlayed = requireMember(entry.matchesPlayed(), CAREER_FIELD, "matchesPlayed");
        Map<StreakKind, Streak> streaks = toStreaks(entry);
        SeasonCounters seasonCounters = toSeasonCounters(entry);
        ConsecutiveSeasons consecutiveSeasons = toConsecutiveSeasons(entry);
        CareerTotals totals = toTotals(entry);
        Set<CountedTransfer> transfers = toCountedTransfers(entry);
        List<FinancialMovement> movements = toMovements(entry);
        InheritedBalance inheritedBalance = toInheritedBalance(entry);
        return construct(CAREER_FIELD, () -> new CareerProgress(careerId, contourTracked, backfill, matchesPlayed,
                streaks, seasonCounters, consecutiveSeasons, totals, transfers, movements, inheritedBalance));
    }

    private InheritedBalance toInheritedBalance(CareerProgressEntry entry) {
        Optional<Integer> balance = Optional.ofNullable(entry.inheritedBalance());
        return balance.map(InheritedBalance::of)
                .orElseGet(InheritedBalance::none);
    }

    private Map<StreakKind, Streak> toStreaks(CareerProgressEntry entry) {
        List<StreakEntry> entries = requirePresent(entry.streaks(), STREAKS_FIELD);
        List<Map.Entry<StreakKind, Streak>> listed = translateEach(entries, STREAKS_FIELD, this::toStreak);
        Map<StreakKind, Streak> streaks = new EnumMap<>(StreakKind.class);
        for (Map.Entry<StreakKind, Streak> streak : listed) {
            if (streaks.put(streak.getKey(), streak.getValue()) != null) {
                throw errors.inconsistent(STREAKS_FIELD, "more than one streak " + streak.getKey());
            }
        }
        return streaks;
    }

    private Map.Entry<StreakKind, Streak> toStreak(StreakEntry entry, String field) {
        String kindText = requireMember(entry.kind(), field, "kind");
        StreakKind kind = toEnum(StreakKind.class, kindText, field + ".kind");
        Integer length = requireMember(entry.length(), field, "length");
        Integer firstMatch = requireMember(entry.firstMatch(), field, "firstMatch");
        Streak streak = construct(field, () -> new Streak(length, firstMatch));
        return Map.entry(kind, streak);
    }

    private SeasonCounters toSeasonCounters(CareerProgressEntry entry) {
        SeasonCountersEntry counters = requirePresent(entry.seasonCounters(), SEASON_COUNTERS_FIELD);
        Integer cleanSheets = requireMember(counters.cleanSheets(), SEASON_COUNTERS_FIELD, "cleanSheets");
        Integer failedToScore = requireMember(counters.failedToScore(), SEASON_COUNTERS_FIELD, "failedToScore");
        Integer yellowCards = requireMember(counters.yellowCards(), SEASON_COUNTERS_FIELD, "yellowCards");
        Integer redCards = requireMember(counters.redCards(), SEASON_COUNTERS_FIELD, "redCards");
        Integer injuries = requireMember(counters.injuries(), SEASON_COUNTERS_FIELD, "injuries");
        return construct(SEASON_COUNTERS_FIELD,
                () -> new SeasonCounters(cleanSheets, failedToScore, yellowCards, redCards, injuries));
    }

    private ConsecutiveSeasons toConsecutiveSeasons(CareerProgressEntry entry) {
        ConsecutiveSeasonsEntry consecutive = requirePresent(entry.consecutiveSeasons(), CONSECUTIVE_FIELD);
        Integer leagueTitles = requireMember(consecutive.leagueTitles(), CONSECUTIVE_FIELD, "leagueTitles");
        Integer cups = requireMember(consecutive.cups(), CONSECUTIVE_FIELD, "cups");
        Integer promotions = requireMember(consecutive.promotions(), CONSECUTIVE_FIELD, "promotions");
        Integer relegations = requireMember(consecutive.relegations(), CONSECUTIVE_FIELD, "relegations");
        return construct(CONSECUTIVE_FIELD,
                () -> new ConsecutiveSeasons(leagueTitles, cups, promotions, relegations));
    }

    private CareerTotals toTotals(CareerProgressEntry entry) {
        List<CareerTotalEntry> entries = requirePresent(entry.totals(), TOTALS_FIELD);
        List<Map.Entry<RecordKey, Integer>> listed = translateEach(entries, TOTALS_FIELD, this::toTotal);
        SortedMap<RecordKey, Integer> values = new TreeMap<>();
        for (Map.Entry<RecordKey, Integer> total : listed) {
            if (values.put(total.getKey(), total.getValue()) != null) {
                throw errors.inconsistent(TOTALS_FIELD, "more than one total for " + total.getKey().kind());
            }
        }
        return new CareerTotals(values);
    }

    private Map.Entry<RecordKey, Integer> toTotal(CareerTotalEntry entry, String field) {
        String kindText = requireMember(entry.kind(), field, "kind");
        RecordKind kind = toEnum(RecordKind.class, kindText, field + ".kind");
        String division = requireMember(entry.division(), field, "division");
        Integer value = requireMember(entry.value(), field, "value");
        RecordKey key = construct(field, () -> new RecordKey(kind, division));
        return Map.entry(key, value);
    }

    private Set<CountedTransfer> toCountedTransfers(CareerProgressEntry entry) {
        List<CountedTransferEntry> entries = requirePresent(entry.countedTransfers(), TRANSFERS_FIELD);
        List<CountedTransfer> transfers = translateEach(entries, TRANSFERS_FIELD, this::toCountedTransfer);
        return new LinkedHashSet<>(transfers);
    }

    private CountedTransfer toCountedTransfer(CountedTransferEntry entry, String field) {
        Integer closedRounds = requireMember(entry.closedRounds(), field, "closedRounds");
        Integer listedId = requireMember(entry.playerId(), field, "playerId");
        PlayerId id = construct(field + ".playerId", () -> PlayerId.of(listedId));
        Optional<String> sellerTeam = Optional.ofNullable(entry.sellerTeam());
        String buyerTeam = requireMember(entry.buyerTeam(), field, "buyerTeam");
        Integer price = requireMember(entry.priceThousands(), field, "priceThousands");
        return construct(field, () -> new CountedTransfer(closedRounds, id, sellerTeam, buyerTeam, price));
    }

    private List<FinancialMovement> toMovements(CareerProgressEntry entry) {
        List<MovementEntry> entries = requirePresent(entry.countedMovements(), MOVEMENTS_FIELD);
        return translateEach(entries, MOVEMENTS_FIELD, this::toMovement);
    }

    private FinancialMovement toMovement(MovementEntry entry, String field) {
        String causeText = requireMember(entry.cause(), field, "cause");
        MovementCause cause = toEnum(MovementCause.class, causeText, field + ".cause");
        Integer amount = requireMember(entry.amountThousands(), field, "amountThousands");
        Integer balanceAfter = requireMember(entry.balanceAfterThousands(), field, "balanceAfterThousands");
        Integer closedRounds = requireMember(entry.closedRounds(), field, "closedRounds");
        String argumentsField = field + ".arguments";
        List<String> listedArguments = requirePresent(entry.arguments(), argumentsField);
        List<String> arguments = translateEach(listedArguments, argumentsField, (argument, argumentField) -> argument);
        return construct(field, () -> new FinancialMovement(cause, amount, balanceAfter, closedRounds, arguments));
    }

    private <E extends Enum<E>> E toEnum(Class<E> type, String text, String field) {
        return construct(field, () -> Enum.valueOf(type, text));
    }

    private <E, T> List<T> translateEach(List<E> entries, String listField, BiFunction<E, String, T> translation) {
        List<T> translated = new ArrayList<>();
        for (int index = 0; index < entries.size(); index++) {
            String field = listField + "[" + index + "]";
            E listed = entries.get(index);
            E entry = requirePresent(listed, field);
            T element = translation.apply(entry, field);
            translated.add(element);
        }
        return translated;
    }

    private <T> T construct(String location, Supplier<T> construction) {
        try {
            return construction.get();
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(location, exception);
        }
    }

    private <T> T requireMember(T value, String field, String member) {
        return requirePresent(value, field + "." + member);
    }

    private <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw errors.missingField(field);
        }
        return value;
    }
}
