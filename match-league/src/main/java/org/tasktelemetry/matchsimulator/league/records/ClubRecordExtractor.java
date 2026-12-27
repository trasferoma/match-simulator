package org.tasktelemetry.matchsimulator.league.records;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalInt;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.management.morale.TeamMorale;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.Season;

public class ClubRecordExtractor {

    private final RecordProfile profile;

    public ClubRecordExtractor(RecordProfile profile) {
        this.profile = Objects.requireNonNull(profile, "record profile must not be null");
    }

    public static ClubRecordExtractor standard() {
        RecordProfile profile = RecordProfile.defaults();
        return new ClubRecordExtractor(profile);
    }

    public CareerProgress careerAfterClubActivity(CareerProgress progress, Season season) {
        Objects.requireNonNull(progress, "career progress must not be null");
        Objects.requireNonNull(season, "season must not be null");
        String userTeam = SeasonEndRecordExtractor.userTeamOf(season);
        List<Transfer> transfers = transfersOf(season, userTeam);
        CareerProgress afterMarket = progress.withMarketActivity(season.closedRoundCount(), transfers);
        LeagueEconomy economy = season.economy();
        if (!economy.isOpen()) {
            return afterMarket;
        }
        List<FinancialMovement> movements = economy.account(userTeam).movements();
        return afterMarket.withEconomyMovements(movements);
    }

    public List<RecordCandidate> candidatesOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        String userTeam = SeasonEndRecordExtractor.userTeamOf(season);
        List<RecordCandidate> standing = standingCandidatesOf(season, userTeam);
        List<RecordCandidate> transfers = transferCandidatesOf(season, userTeam);
        return joined(standing, transfers);
    }

    public List<RecordCandidate> seasonEndCandidates(CareerProgress progress,
            SeasonEndRecordExtractor.ClosedSeason closed, String teamName) {
        Objects.requireNonNull(progress, "career progress must not be null");
        Objects.requireNonNull(closed, "closed season must not be null");
        Objects.requireNonNull(teamName, "team name must not be null");
        RecordHolder holder = RecordHolder.of(teamName, closed.seasonNumber());
        List<RecordCandidate> consecutive = consecutiveCandidatesOf(progress, closed.seasonNumber(), holder);
        List<RecordCandidate> cupRun = cupRunCandidatesOf(progress.careerId(), closed, holder);
        return joined(consecutive, cupRun);
    }

    private List<RecordCandidate> standingCandidatesOf(Season season, String userTeam) {
        TeamMorale morale = season.morale().moraleOf(userTeam);
        int approval = season.managementApproval().valueTenths();
        Map<RecordKind, Integer> values = new EnumMap<>(RecordKind.class);
        values.put(RecordKind.HIGHEST_MORALE, morale.valueTenths());
        values.put(RecordKind.LOWEST_MORALE, morale.valueTenths());
        values.put(RecordKind.HIGHEST_APPROVAL, approval);
        values.put(RecordKind.LOWEST_APPROVAL, approval);
        addBalanceValues(season, userTeam, values);
        RecordHolder holder = RecordHolder.of(userTeam, season.seasonNumber());
        long careerId = season.careerProgress().careerId();
        String runId = SeasonEndRecordExtractor.seasonRunId(careerId, season.seasonNumber());
        return admittedCandidates(values, holder, runId);
    }

    private void addBalanceValues(Season season, String userTeam, Map<RecordKind, Integer> values) {
        LeagueEconomy economy = season.economy();
        if (!economy.isOpen()) {
            return;
        }
        int balance = economy.account(userTeam).balanceThousands();
        InheritedBalance inherited = season.careerProgress().inheritedBalance();
        if (inherited.allowsHighest(balance)) {
            values.put(RecordKind.HIGHEST_BALANCE, balance);
        }
        if (inherited.allowsLowest(balance)) {
            values.put(RecordKind.LOWEST_BALANCE, balance);
        }
    }

    private List<Transfer> transfersOf(Season season, String userTeam) {
        return season.market().lastTransfers().stream()
                .filter(transfer -> involves(transfer, userTeam))
                .toList();
    }

    private boolean involves(Transfer transfer, String teamName) {
        boolean bought = transfer.buyerTeam().equals(teamName);
        boolean sold = transfer.sellerTeam().filter(teamName::equals).isPresent();
        return bought || sold;
    }

    private List<RecordCandidate> transferCandidatesOf(Season season, String userTeam) {
        return transfersOf(season, userTeam).stream()
                .map(transfer -> transferCandidateOf(transfer, userTeam, season.seasonNumber()))
                .filter(candidate -> profile.admits(candidate.key().kind(), candidate.mark().value()))
                .toList();
    }

    private RecordCandidate transferCandidateOf(Transfer transfer, String userTeam, int seasonNumber) {
        boolean purchase = transfer.reason() == TransferReason.USER_PURCHASE;
        RecordKind kind = purchase ? RecordKind.MOST_EXPENSIVE_PURCHASE : RecordKind.MOST_EXPENSIVE_SALE;
        RecordKey key = RecordKey.of(kind);
        RecordHolder holder = RecordHolder.ofTransfer(userTeam, transfer.playerName(), seasonNumber);
        RecordMark mark = RecordMark.ofSingleEvent(transfer.priceThousands(), holder);
        return new RecordCandidate(key, mark);
    }

    private List<RecordCandidate> consecutiveCandidatesOf(CareerProgress progress, int seasonNumber,
            RecordHolder holder) {
        CareerProgress.ConsecutiveSeasons consecutive = progress.consecutiveSeasons();
        Map<RecordKind, Integer> lengths = new EnumMap<>(RecordKind.class);
        lengths.put(RecordKind.CONSECUTIVE_LEAGUE_TITLES, consecutive.leagueTitles());
        lengths.put(RecordKind.CONSECUTIVE_CUPS, consecutive.cups());
        lengths.put(RecordKind.CONSECUTIVE_PROMOTIONS, consecutive.promotions());
        lengths.put(RecordKind.CONSECUTIVE_RELEGATIONS, consecutive.relegations());
        return lengths.entrySet().stream()
                .filter(length -> profile.admits(length.getKey(), length.getValue()))
                .map(length -> consecutiveCandidateOf(progress.careerId(), length, seasonNumber, holder))
                .toList();
    }

    private RecordCandidate consecutiveCandidateOf(long careerId, Map.Entry<RecordKind, Integer> length,
            int seasonNumber, RecordHolder holder) {
        RecordKind kind = length.getKey();
        int firstSeason = seasonNumber - length.getValue() + 1;
        String runId = careerId + ":consecutive:" + kind.name() + ":" + firstSeason;
        return candidateOf(kind, length.getValue(), holder, runId);
    }

    private List<RecordCandidate> cupRunCandidatesOf(long careerId, SeasonEndRecordExtractor.ClosedSeason closed,
            RecordHolder holder) {
        OptionalInt passedTurns = closed.passedCupTurns();
        if (passedTurns.isEmpty()) {
            return List.of();
        }
        Map<RecordKind, Integer> values = new EnumMap<>(RecordKind.class);
        values.put(RecordKind.BEST_CUP_RUN, passedTurns.getAsInt());
        values.put(RecordKind.WORST_CUP_RUN, passedTurns.getAsInt());
        String runId = SeasonEndRecordExtractor.seasonRunId(careerId, closed.seasonNumber());
        return admittedCandidates(values, holder, runId);
    }

    private List<RecordCandidate> admittedCandidates(Map<RecordKind, Integer> values, RecordHolder holder,
            String runId) {
        return values.entrySet().stream()
                .filter(value -> profile.admits(value.getKey(), value.getValue()))
                .map(value -> candidateOf(value.getKey(), value.getValue(), holder, runId))
                .toList();
    }

    private RecordCandidate candidateOf(RecordKind kind, int value, RecordHolder holder, String runId) {
        RecordKey key = RecordKey.of(kind);
        RecordMark mark = new RecordMark(value, holder, runId);
        return new RecordCandidate(key, mark);
    }

    private List<RecordCandidate> joined(List<RecordCandidate> first, List<RecordCandidate> second) {
        return Stream.of(first, second)
                .flatMap(List::stream)
                .toList();
    }
}
