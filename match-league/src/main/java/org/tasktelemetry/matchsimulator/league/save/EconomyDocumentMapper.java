package org.tasktelemetry.matchsimulator.league.save;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.BiFunction;
import java.util.function.Supplier;

import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.AccountEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.ContractEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.EconomyEntry;
import org.tasktelemetry.matchsimulator.league.save.SeasonDocument.MovementEntry;

final class EconomyDocumentMapper {

    private static final String ECONOMY_FIELD = "economy";
    private static final String CONTRACTS_FIELD = ECONOMY_FIELD + ".contracts";
    private static final String ACCOUNTS_FIELD = ECONOMY_FIELD + ".accounts";

    private final SaveFileErrors errors;

    EconomyDocumentMapper(SaveFileErrors errors) {
        this.errors = Objects.requireNonNull(errors, "save file errors must not be null");
    }

    EconomyEntry toEntry(League league, LeagueEconomy economy) {
        if (!economy.isOpen()) {
            return null;
        }
        PlayerKeyMapper keys = new PlayerKeyMapper(league);
        List<ContractEntry> contracts = keys.entriesInSavedOrder(economy.contracts().entries()).stream()
                .map(this::toContractEntry)
                .toList();
        List<AccountEntry> accounts = economy.accounts().entrySet().stream()
                .map(this::toAccountEntry)
                .toList();
        return new EconomyEntry(contracts, accounts);
    }

    LeagueEconomy toEconomy(League league, EconomyEntry entry, boolean carriesSizeTrack) {
        List<ContractEntry> contractEntries = requirePresent(entry.contracts(), CONTRACTS_FIELD);
        List<AccountEntry> accountEntries = requirePresent(entry.accounts(), ACCOUNTS_FIELD);
        ContractBook contracts = toContractBook(contractEntries, league);
        Map<String, ClubAccount> accounts = toAccounts(accountEntries, carriesSizeTrack);
        return construct(ECONOMY_FIELD, () -> LeagueEconomy.of(contracts, accounts));
    }

    void record(Season season, LeagueEconomy economy) {
        try {
            season.recordEconomy(economy);
        } catch (IllegalArgumentException | IllegalStateException exception) {
            throw errors.inconsistent(ECONOMY_FIELD, exception);
        }
    }

    private ContractEntry toContractEntry(Map.Entry<PlayerKey, PlayerContract> signed) {
        PlayerKey key = signed.getKey();
        PlayerContract contract = signed.getValue();
        Optional<AgreedRenewal> renewal = contract.renewal();
        Integer renewalSalary = renewal.map(AgreedRenewal::salaryThousands).orElse(null);
        Integer renewalYears = renewal.map(AgreedRenewal::years).orElse(null);
        return new ContractEntry(key.teamName(), key.playerName(), contract.salaryThousands(),
                contract.yearsLeft(), renewalSalary, renewalYears);
    }

    private AccountEntry toAccountEntry(Map.Entry<String, ClubAccount> held) {
        ClubAccount account = held.getValue();
        List<MovementEntry> movements = account.movements().stream()
                .map(this::toMovementEntry)
                .toList();
        String size = account.size().name();
        ClubSizeTrack sizeTrack = account.sizeTrack();
        return new AccountEntry(held.getKey(), size, account.balanceThousands(), movements,
                sizeTrack.seasonsFarBelowExpectations(), sizeTrack.seasonsLargeInLowestSeries());
    }

    private MovementEntry toMovementEntry(FinancialMovement movement) {
        String cause = movement.cause().name();
        return new MovementEntry(cause, movement.amountThousands(), movement.balanceAfterThousands(),
                movement.closedRounds(), movement.arguments());
    }

    private ContractBook toContractBook(List<ContractEntry> entries, League league) {
        List<Map.Entry<PlayerKey, PlayerContract>> signed = translateEach(entries, CONTRACTS_FIELD, this::toContract);
        Map<PlayerKey, PlayerContract> onePerPlayer = new LinkedHashMap<>();
        for (Map.Entry<PlayerKey, PlayerContract> contract : signed) {
            requireNoContractYet(onePerPlayer, contract.getKey());
            onePerPlayer.put(contract.getKey(), contract.getValue());
        }
        Map<PlayerId, PlayerContract> byId = rosterIdsOf(onePerPlayer, league);
        return ContractBook.of(byId);
    }

    private Map<PlayerId, PlayerContract> rosterIdsOf(Map<PlayerKey, PlayerContract> contracts, League league) {
        Map<PlayerId, PlayerContract> byId = new LinkedHashMap<>();
        for (Map.Entry<PlayerKey, PlayerContract> contract : contracts.entrySet()) {
            PlayerKey key = contract.getKey();
            PlayerId id = construct(CONTRACTS_FIELD, () -> league.idOf(key.teamName(), key.playerName()));
            byId.put(id, contract.getValue());
        }
        return byId;
    }

    private void requireNoContractYet(Map<PlayerKey, PlayerContract> collected, PlayerKey key) {
        if (collected.containsKey(key)) {
            String detail = "more than one contract for " + key.playerName() + " of " + key.teamName();
            throw errors.inconsistent(CONTRACTS_FIELD, detail);
        }
    }

    private Map.Entry<PlayerKey, PlayerContract> toContract(ContractEntry entry, String field) {
        String teamField = field + ".team";
        String team = requirePresent(entry.team(), teamField);
        String playerField = field + ".player";
        String player = requirePresent(entry.player(), playerField);
        String salaryField = field + ".salaryThousands";
        Integer salary = requirePresent(entry.salaryThousands(), salaryField);
        String yearsField = field + ".yearsLeft";
        Integer years = requirePresent(entry.yearsLeft(), yearsField);
        AgreedRenewal renewalOrNull = toRenewalOrNull(entry, field);
        PlayerKey key = construct(field, () -> new PlayerKey(team, player));
        PlayerContract contract = construct(field, () -> new PlayerContract(salary, years, renewalOrNull));
        return Map.entry(key, contract);
    }

    private AgreedRenewal toRenewalOrNull(ContractEntry entry, String field) {
        String salaryField = field + ".renewalSalaryThousands";
        String yearsField = field + ".renewalYears";
        Integer salary = entry.renewalSalaryThousands();
        Integer years = entry.renewalYears();
        if (salary == null && years == null) {
            return null;
        }
        requirePresent(salary, salaryField);
        requirePresent(years, yearsField);
        return construct(field, () -> new AgreedRenewal(salary, years));
    }

    private Map<String, ClubAccount> toAccounts(List<AccountEntry> entries, boolean carriesSizeTrack) {
        List<Map.Entry<String, ClubAccount>> held = translateEach(entries, ACCOUNTS_FIELD,
                (entry, field) -> toAccount(entry, field, carriesSizeTrack));
        Map<String, ClubAccount> onePerTeam = new LinkedHashMap<>();
        for (Map.Entry<String, ClubAccount> account : held) {
            requireNoAccountYet(onePerTeam, account.getKey());
            onePerTeam.put(account.getKey(), account.getValue());
        }
        return onePerTeam;
    }

    private void requireNoAccountYet(Map<String, ClubAccount> collected, String team) {
        if (collected.containsKey(team)) {
            throw errors.inconsistent(ACCOUNTS_FIELD, "more than one account for " + team);
        }
    }

    private Map.Entry<String, ClubAccount> toAccount(AccountEntry entry, String field, boolean carriesSizeTrack) {
        String teamField = field + ".team";
        String team = requirePresent(entry.team(), teamField);
        String sizeField = field + ".size";
        String sizeText = requirePresent(entry.size(), sizeField);
        ClubSize size = toEnum(ClubSize.class, sizeText, sizeField);
        String balanceField = field + ".balanceThousands";
        Integer balance = requirePresent(entry.balanceThousands(), balanceField);
        String movementsField = field + ".movements";
        List<MovementEntry> movementEntries = requirePresent(entry.movements(), movementsField);
        List<FinancialMovement> movements = translateEach(movementEntries, movementsField, this::toMovement);
        ClubSizeTrack sizeTrack = toSizeTrack(entry, field, carriesSizeTrack);
        ClubAccount account = construct(field, () -> new ClubAccount(size, balance, movements, sizeTrack));
        return Map.entry(team, account);
    }

    private ClubSizeTrack toSizeTrack(AccountEntry entry, String field, boolean carriesSizeTrack) {
        Integer farBelow = entry.seasonsFarBelowExpectations();
        Integer largeInLowest = entry.seasonsLargeInLowestSeries();
        if (!carriesSizeTrack || (farBelow == null && largeInLowest == null)) {
            return ClubSizeTrack.none();
        }
        String farBelowField = field + ".seasonsFarBelowExpectations";
        Integer farBelowSeasons = requirePresent(farBelow, farBelowField);
        String largeInLowestField = field + ".seasonsLargeInLowestSeries";
        Integer largeInLowestSeasons = requirePresent(largeInLowest, largeInLowestField);
        return construct(field, () -> new ClubSizeTrack(farBelowSeasons, largeInLowestSeasons));
    }

    private FinancialMovement toMovement(MovementEntry entry, String field) {
        String causeField = field + ".cause";
        String causeText = requirePresent(entry.cause(), causeField);
        MovementCause cause = toEnum(MovementCause.class, causeText, causeField);
        String amountField = field + ".amountThousands";
        Integer amount = requirePresent(entry.amountThousands(), amountField);
        String balanceAfterField = field + ".balanceAfterThousands";
        Integer balanceAfter = requirePresent(entry.balanceAfterThousands(), balanceAfterField);
        String roundsField = field + ".closedRounds";
        Integer closedRounds = requirePresent(entry.closedRounds(), roundsField);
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

    private <T> T requirePresent(T value, String field) {
        if (value == null) {
            throw errors.missingField(field);
        }
        return value;
    }
}
