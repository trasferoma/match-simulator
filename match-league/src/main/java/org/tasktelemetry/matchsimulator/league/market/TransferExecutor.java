package org.tasktelemetry.matchsimulator.league.market;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.availability.MissedRoundsLedger;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.ContractDemand;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.Attachment;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksBook;
import org.tasktelemetry.matchsimulator.league.history.SeasonRecord;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;

public final class TransferExecutor {

    private final PreferredTermRule termRule;
    private final RenewalDemandCalculator demandCalculator;
    private final TransferPriceRule priceRule;
    private final int keptMovements;

    private TransferExecutor(PreferredTermRule termRule, RenewalDemandCalculator demandCalculator,
            TransferPriceRule priceRule, int keptMovements) {
        this.termRule = termRule;
        this.demandCalculator = demandCalculator;
        this.priceRule = priceRule;
        this.keptMovements = keptMovements;
    }

    public static TransferExecutor of(EconomyProfile profile, PreferredTermRule termRule,
            RenewalDemandCalculator demandCalculator, TransferPriceRule priceRule) {
        Objects.requireNonNull(profile, "economy profile must not be null");
        Objects.requireNonNull(termRule, "preferred term rule must not be null");
        Objects.requireNonNull(demandCalculator, "demand calculator must not be null");
        Objects.requireNonNull(priceRule, "transfer price rule must not be null");
        int keptMovements = profile.clubs().keptMovements();
        return new TransferExecutor(termRule, demandCalculator, priceRule, keptMovements);
    }

    public PurchaseTerms termsOf(Season season, PlayerId id) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(id, "player id must not be null");
        Player player = playerOnTheMarket(season, id);
        Optional<String> sellerTeam = season.league().teamNameOf(id);
        int price = priceOf(season, id, player);
        PlayerContract currentContract = currentContractOf(season, id);
        PlayerContract signedContract = demandedContractOf(season, id, player, currentContract);
        int remainingSalary = salaryOfTheRemainingRounds(season, signedContract);
        return new PurchaseTerms(player, sellerTeam, price, signedContract, remainingSalary);
    }

    public int remainingSalaryOf(Season season, PlayerId id) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(id, "player id must not be null");
        PlayerContract signedContract = season.economy().contracts().contractOf(id)
                .orElseThrow(() -> new IllegalStateException("the open economy has no contract for " + id.value()));
        return salaryOfTheRemainingRounds(season, signedContract);
    }

    public MarketChange execute(Season season, PlayerId id, String buyerTeam, TransferReason reason,
            boolean chargeRemainingSalary) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(id, "player id must not be null");
        Objects.requireNonNull(buyerTeam, "buyer team must not be null");
        Objects.requireNonNull(reason, "transfer reason must not be null");
        PurchaseTerms terms = termsOf(season, id);
        Transfer transfer = transferOf(id, terms, buyerTeam, reason);
        League league = movePlayer(season.league(), id, terms, buyerTeam);
        LeagueEconomy economy = settleAccounts(season, id, terms, buyerTeam, chargeRemainingSalary);
        TransferMarket market = marketWithout(season.market(), id, transfer);
        SeasonNegotiations negotiations = negotiationsWithout(season.negotiations(), id);
        MissedRoundsLedger missedRounds = missedRoundsWithout(season.missedRounds(), id);
        List<Transfer> transfers = List.of(transfer);
        return new MarketChange(league, economy, market, negotiations, missedRounds, transfers);
    }

    private Player playerOnTheMarket(Season season, PlayerId id) {
        TransferMarket market = season.market();
        if (!market.contains(id)) {
            throw new IllegalArgumentException("player " + id.value() + " is not on the market");
        }
        return season.league().playerOf(id)
                .or(() -> market.freeAgentOf(id).map(FreeAgent::player))
                .orElseThrow(() -> new IllegalStateException(
                        "player " + id.value() + " is on the market but neither in a roster nor a free agent"));
    }

    private int priceOf(Season season, PlayerId id, Player player) {
        Optional<SaleListing> listing = season.market().listingOf(id);
        if (listing.isPresent()) {
            int percent = listing.get().percent();
            return priceRule.priceOf(player, percent);
        }
        return priceRule.freeAgentPriceOf(player);
    }

    private PlayerContract currentContractOf(Season season, PlayerId id) {
        return season.economy().contracts().contractOf(id)
                .or(() -> referenceContractOfFreeAgent(season, id))
                .orElseThrow(() -> new IllegalStateException("the open economy has no contract for " + id.value()));
    }

    private Optional<PlayerContract> referenceContractOfFreeAgent(Season season, PlayerId id) {
        return season.market().freeAgentOf(id)
                .map(freeAgent -> new PlayerContract(freeAgent.referenceSalaryThousands(), PlayerContract.MIN_YEARS));
    }

    private PlayerContract demandedContractOf(Season season, PlayerId id, Player player, PlayerContract current) {
        int years = termRule.yearsFor(player);
        SeasonPodiums podiums = podiumsOfTheLastSeason(season);
        ContractDemand demand = demandCalculator.demandFor(player, current, years, podiums, id);
        return new PlayerContract(demand.requestThousands(), demand.years());
    }

    private SeasonPodiums podiumsOfTheLastSeason(Season season) {
        List<SeasonRecord> records = season.history().records();
        if (records.isEmpty()) {
            return SeasonPodiums.none();
        }
        return records.getLast().podiums();
    }

    private int salaryOfTheRemainingRounds(Season season, PlayerContract contract) {
        LeagueGroup firstGroup = season.league().groups().getFirst();
        int totalRounds = firstGroup.calendar().roundCount();
        int remainingRounds = totalRounds - season.closedRoundCount();
        double share = (double) contract.salaryThousands() * remainingRounds / totalRounds;
        long rounded = Math.round(share);
        return Math.toIntExact(rounded);
    }

    private Transfer transferOf(PlayerId id, PurchaseTerms terms, String buyerTeam, TransferReason reason) {
        String playerName = terms.player().name();
        return new Transfer(id, playerName, terms.sellerTeam(), buyerTeam, terms.priceThousands(), reason);
    }

    private League movePlayer(League league, PlayerId id, PurchaseTerms terms, String buyerTeam) {
        League withoutSeller = terms.sellerTeam()
                .map(sellerTeam -> leagueWithoutPlayer(league, sellerTeam, id))
                .orElse(league);
        LeagueTeam receiving = withoutSeller.teamNamed(buyerTeam);
        LeagueTeam receivingWithPlayer = teamWithPlayer(receiving, terms.player(), id);
        return withoutSeller.withTeam(receivingWithPlayer);
    }

    private League leagueWithoutPlayer(League league, String sellerTeam, PlayerId id) {
        LeagueTeam seller = league.teamNamed(sellerTeam);
        int position = seller.playerIds().indexOf(id);
        List<Player> players = new ArrayList<>(seller.squad().players());
        List<PlayerId> ids = new ArrayList<>(seller.playerIds());
        players.remove(position);
        ids.remove(position);
        Squad squad = new Squad(seller.name(), seller.squad().coach(), players);
        LeagueTeam reduced = new LeagueTeam(squad, seller.tier(), ids);
        return league.withTeam(reduced);
    }

    private LeagueTeam teamWithPlayer(LeagueTeam team, Player player, PlayerId id) {
        List<Player> players = new ArrayList<>(team.squad().players());
        List<PlayerId> ids = new ArrayList<>(team.playerIds());
        players.add(player);
        ids.add(id);
        Squad squad = new Squad(team.name(), team.squad().coach(), players);
        return new LeagueTeam(squad, team.tier(), ids);
    }

    private LeagueEconomy settleAccounts(Season season, PlayerId id, PurchaseTerms terms, String buyerTeam,
            boolean chargeRemainingSalary) {
        LeagueEconomy economy = season.economy();
        ContractBook contracts = economy.contracts().with(id, terms.contract());
        LeagueEconomy withNewContract = economy.withContracts(contracts);
        List<Posting> postings = postingsOf(terms, buyerTeam, chargeRemainingSalary);
        LeagueEconomy settled = withNewContract;
        for (Posting posting : postings) {
            settled = posted(settled, season, posting);
        }
        return settled;
    }

    private List<Posting> postingsOf(PurchaseTerms terms, String buyerTeam, boolean chargeRemainingSalary) {
        List<Posting> postings = new ArrayList<>();
        Posting purchase = purchasePosting(terms, buyerTeam);
        postings.add(purchase);
        if (chargeRemainingSalary) {
            Posting salary = salaryPosting(terms, buyerTeam);
            postings.add(salary);
        }
        Optional<String> sellerTeam = terms.sellerTeam();
        if (sellerTeam.isPresent()) {
            Posting sale = salePosting(terms, sellerTeam.get(), buyerTeam);
            postings.add(sale);
        }
        return postings;
    }

    private Posting purchasePosting(PurchaseTerms terms, String buyerTeam) {
        String playerName = terms.player().name();
        int paid = -terms.priceThousands();
        Optional<String> sellerTeam = terms.sellerTeam();
        if (sellerTeam.isEmpty()) {
            List<String> freeAgentArguments = List.of(playerName);
            return new Posting(buyerTeam, MovementCause.TRANSFER_PURCHASE_FREE_AGENT, paid, freeAgentArguments);
        }
        List<String> arguments = List.of(playerName, sellerTeam.get());
        return new Posting(buyerTeam, MovementCause.TRANSFER_PURCHASE, paid, arguments);
    }

    private Posting salaryPosting(PurchaseTerms terms, String buyerTeam) {
        List<String> arguments = List.of(terms.player().name());
        int paid = -terms.remainingSalaryThousands();
        return new Posting(buyerTeam, MovementCause.TRANSFER_SALARY, paid, arguments);
    }

    private Posting salePosting(PurchaseTerms terms, String sellerTeam, String buyerTeam) {
        List<String> arguments = List.of(terms.player().name(), buyerTeam);
        return new Posting(sellerTeam, MovementCause.TRANSFER_SALE, terms.priceThousands(), arguments);
    }

    private LeagueEconomy posted(LeagueEconomy economy, Season season, Posting posting) {
        ClubAccount account = economy.account(posting.team());
        int balanceAfter = account.balanceThousands() + posting.amountThousands();
        int closedRounds = season.closedRoundCount();
        FinancialMovement movement = new FinancialMovement(posting.cause(), posting.amountThousands(),
                balanceAfter, closedRounds, posting.arguments());
        ClubAccount credited = account.withMovement(movement, keptMovements);
        String userTeam = season.league().userTeamName();
        boolean isUserTeam = posting.team().equals(userTeam);
        ClubAccount updated = isUserTeam ? credited : credited.withoutLog();
        return economy.withAccount(posting.team(), updated);
    }

    private TransferMarket marketWithout(TransferMarket market, PlayerId id, Transfer transfer) {
        TransferMarket withoutListing = market.withoutListing(id);
        TransferMarket withoutFreeAgent = withoutListing.withoutFreeAgent(id);
        List<Transfer> transfers = new ArrayList<>(market.lastTransfers());
        transfers.add(transfer);
        return withoutFreeAgent.withLastTransfers(transfers);
    }

    private SeasonNegotiations negotiationsWithout(SeasonNegotiations negotiations, PlayerId id) {
        TalksBook talks = negotiations.talks().without(id);
        AttachmentBook attachments = attachmentsWithout(negotiations.attachments(), id);
        SeasonNegotiations withoutTalks = negotiations.withTalks(talks);
        return withoutTalks.withAttachments(attachments);
    }

    private AttachmentBook attachmentsWithout(AttachmentBook attachments, PlayerId id) {
        Map<PlayerId, Attachment> entries = new LinkedHashMap<>(attachments.entries());
        entries.remove(id);
        return AttachmentBook.of(entries);
    }

    private MissedRoundsLedger missedRoundsWithout(MissedRoundsLedger missedRounds, PlayerId id) {
        Map<PlayerId, Integer> entries = new LinkedHashMap<>(missedRounds.entries());
        entries.remove(id);
        return MissedRoundsLedger.of(entries);
    }

    public record PurchaseTerms(Player player, Optional<String> sellerTeam, int priceThousands,
            PlayerContract contract, int remainingSalaryThousands) {

        public PurchaseTerms {
            Objects.requireNonNull(player, "terms player must not be null");
            Objects.requireNonNull(sellerTeam, "terms seller team must not be null");
            Objects.requireNonNull(contract, "terms contract must not be null");
        }

        public int totalThousands() {
            return priceThousands + remainingSalaryThousands;
        }
    }

    private record Posting(String team, MovementCause cause, int amountThousands, List<String> arguments) {
    }
}
