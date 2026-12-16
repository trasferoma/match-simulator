package org.tasktelemetry.matchsimulator.league.market.computer;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.TreeMap;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.league.market.MarketChange;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor;
import org.tasktelemetry.matchsimulator.league.market.TransferExecutor.PurchaseTerms;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.roster.RosterLimitRule;

public final class ComputerMarketRound {

    private static final int NO_LISTED_ROUNDS = 0;
    private static final int NO_SALARY = 0;
    private static final List<Transfer> NO_TRANSFERS = List.of();

    private final MarketTurnSchedule schedule;
    private final ComputerTransferPolicy policy;
    private final TransferExecutor executor;
    private final RosterLimitRule rosterRule;

    private ComputerMarketRound(MarketTurnSchedule schedule, ComputerTransferPolicy policy,
            TransferExecutor executor, RosterLimitRule rosterRule) {
        this.schedule = schedule;
        this.policy = policy;
        this.executor = executor;
        this.rosterRule = rosterRule;
    }

    public static ComputerMarketRound of(MarketTurnSchedule schedule, ComputerTransferPolicy policy,
            TransferExecutor executor, RosterLimitRule rosterRule) {
        Objects.requireNonNull(schedule, "market turn schedule must not be null");
        Objects.requireNonNull(policy, "computer transfer policy must not be null");
        Objects.requireNonNull(executor, "transfer executor must not be null");
        Objects.requireNonNull(rosterRule, "roster limit rule must not be null");
        return new ComputerMarketRound(schedule, policy, executor, rosterRule);
    }

    public MarketChange afterRound(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        if (!hasOpenMarket(season) || season.isOver()) {
            return changeOf(season, NO_TRANSFERS);
        }
        List<PlannedMove> planned = planMovesAfterTheRound(season);
        List<PlannedMove> withoutLosers = withoutConflictLosers(season, planned);
        ageListings(season);
        List<Transfer> transfers = execute(season, withoutLosers, SalaryCharge.REMAINING_ROUNDS);
        return changeOf(season, transfers);
    }

    public MarketChange seasonOpening(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        if (!hasOpenMarket(season)) {
            return changeOf(season, NO_TRANSFERS);
        }
        List<PlannedMove> planned = planMovesAtSeasonOpening(season);
        List<PlannedMove> withoutLosers = withoutConflictLosers(season, planned);
        List<Transfer> transfers = execute(season, withoutLosers, SalaryCharge.NONE);
        return changeOf(season, transfers);
    }

    private List<PlannedMove> planMovesAfterTheRound(Season season) {
        List<String> clubs = schedule.computerClubsOf(season);
        List<String> clubsInTurn = schedule.movesAfter(season, season.closedRoundCount());
        List<PlayerId> newBargains = policy.newBargainsOf(season);
        return clubs.stream()
                .map(club -> moveAfterTheRoundOf(season, club, clubsInTurn, newBargains))
                .flatMap(Optional::stream)
                .toList();
    }

    private List<PlannedMove> planMovesAtSeasonOpening(Season season) {
        List<String> clubs = schedule.computerClubsOf(season);
        return clubs.stream()
                .map(club -> moveAtSeasonOpeningOf(season, club))
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<PlannedMove> moveAfterTheRoundOf(Season season, String club, List<String> clubsInTurn,
            List<PlayerId> newBargains) {
        Squad squad = season.league().teamNamed(club).squad();
        boolean isBelowMinimum = rosterRule.isBelowMinimum(squad);
        boolean hasTurn = clubsInTurn.contains(club);
        if (isBelowMinimum || hasTurn) {
            return policy.moveOf(season, club)
                    .map(move -> new PlannedMove(move, !hasTurn));
        }
        return policy.bargainMoveOf(season, club, newBargains)
                .map(move -> new PlannedMove(move, true));
    }

    private Optional<PlannedMove> moveAtSeasonOpeningOf(Season season, String club) {
        return policy.openingMoveOf(season, club)
                .map(move -> new PlannedMove(move, false));
    }

    private List<PlannedMove> withoutConflictLosers(Season season, List<PlannedMove> planned) {
        Map<PlayerId, PlannedMove> winnerByPlayer = new TreeMap<>();
        for (PlannedMove candidate : planned) {
            if (candidate.move().isPurchase()) {
                winnerByPlayer.merge(candidate.player(), candidate,
                        (current, challenger) -> richerOf(season, current, challenger));
            }
        }
        return planned.stream()
                .filter(candidate -> isNotBeaten(candidate, winnerByPlayer))
                .toList();
    }

    private boolean isNotBeaten(PlannedMove candidate, Map<PlayerId, PlannedMove> winnerByPlayer) {
        if (!candidate.move().isPurchase()) {
            return true;
        }
        PlannedMove winner = winnerByPlayer.get(candidate.player());
        return winner.equals(candidate);
    }

    private PlannedMove richerOf(Season season, PlannedMove current, PlannedMove challenger) {
        int currentBalance = balanceOf(season, current.team());
        int challengerBalance = balanceOf(season, challenger.team());
        if (currentBalance != challengerBalance) {
            return currentBalance > challengerBalance ? current : challenger;
        }
        boolean currentIsFirstByName = current.team().compareTo(challenger.team()) <= 0;
        return currentIsFirstByName ? current : challenger;
    }

    private void ageListings(Season season) {
        TransferMarket aged = season.market().afterRound();
        season.recordMarket(aged);
    }

    private List<Transfer> execute(Season season, List<PlannedMove> moves, SalaryCharge charge) {
        List<Transfer> transfers = new ArrayList<>();
        for (PlannedMove planned : moves) {
            if (planned.move().isPurchase()) {
                List<Transfer> bought = buyIfStillPossible(season, planned, charge);
                transfers.addAll(bought);
            } else {
                listIfStillAllowed(season, planned);
            }
        }
        return transfers;
    }

    private List<Transfer> buyIfStillPossible(Season season, PlannedMove planned, SalaryCharge charge) {
        if (!isStillPossible(season, planned, charge)) {
            return NO_TRANSFERS;
        }
        TransferReason reason = reasonOf(planned);
        boolean chargeRemainingSalary = charge == SalaryCharge.REMAINING_ROUNDS;
        MarketChange change = executor.execute(season, planned.player(), planned.team(), reason,
                chargeRemainingSalary);
        season.recordMarketChange(change);
        return change.transfers();
    }

    private void listIfStillAllowed(Season season, PlannedMove planned) {
        if (!policy.isListingAllowed(season, planned.team(), planned.player())) {
            return;
        }
        int percent = SaleListing.MAXIMUM_PERCENT;
        SaleListing listing = new SaleListing(planned.player(), planned.team(), percent, NO_LISTED_ROUNDS);
        TransferMarket withListing = season.market().withListing(listing);
        season.recordMarket(withListing);
    }

    private boolean isStillPossible(Season season, PlannedMove planned, SalaryCharge charge) {
        if (!season.market().contains(planned.player())) {
            return false;
        }
        PurchaseTerms terms = executor.termsOf(season, planned.player());
        Squad squad = season.league().teamNamed(planned.team()).squad();
        boolean hasRoom = rosterRule.entryRefusal(squad).isEmpty();
        boolean nameIsFree = !hasPlayerNamed(squad, terms.player().name());
        int outlay = terms.priceThousands() + salaryDueNow(terms, charge);
        boolean canPay = balanceOf(season, planned.team()) - outlay >= 0;
        return hasRoom && nameIsFree && canPay;
    }

    private boolean hasPlayerNamed(Squad squad, String name) {
        return squad.players().stream()
                .anyMatch(player -> player.name().equals(name));
    }

    private int salaryDueNow(PurchaseTerms terms, SalaryCharge charge) {
        if (charge == SalaryCharge.REMAINING_ROUNDS) {
            return terms.remainingSalaryThousands();
        }
        return NO_SALARY;
    }

    private TransferReason reasonOf(PlannedMove planned) {
        return switch (planned.move().kind()) {
            case BUY_TO_MINIMUM -> TransferReason.ROSTER_MINIMUM;
            case BUY_REINFORCEMENT -> TransferReason.REINFORCEMENT;
            case BUY_BARGAIN -> bargainReasonOf(planned);
            case LIST_FOR_SALE -> throw new IllegalStateException("a listing has no transfer reason");
        };
    }

    private TransferReason bargainReasonOf(PlannedMove planned) {
        if (planned.isOutOfTurn()) {
            return TransferReason.OUT_OF_TURN_BARGAIN;
        }
        return TransferReason.BARGAIN;
    }

    private boolean hasOpenMarket(Season season) {
        boolean marketIsOpen = season.market().isOpen();
        boolean economyIsOpen = season.economy().isOpen();
        return marketIsOpen && economyIsOpen;
    }

    private int balanceOf(Season season, String team) {
        return season.economy().account(team).balanceThousands();
    }

    private MarketChange changeOf(Season season, List<Transfer> transfers) {
        return new MarketChange(season.league(), season.economy(), season.market(), season.negotiations(),
                season.missedRounds(), transfers);
    }

    private enum SalaryCharge {
        REMAINING_ROUNDS,
        NONE
    }

    private record PlannedMove(ComputerMove move, boolean isOutOfTurn) {

        String team() {
            return move.team();
        }

        PlayerId player() {
            return move.player();
        }
    }
}
