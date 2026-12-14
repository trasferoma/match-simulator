package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ContractDemand;
import org.tasktelemetry.matchsimulator.league.economy.ContractDesk;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.RenewalOutcome;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class ContractPresenter {

    private static final String NO_TEXT = "";
    private static final int ONE_YEAR = 1;

    private final UserMessages messages;
    private final ContractDesk desk;
    private final RenewalDemandCalculator demandCalculator;
    private final PreferredTermRule termRule;
    private final PodiumSelector podiumSelector;
    private final MoneyFormatter moneyFormatter;

    public ContractPresenter(
            UserMessages leagueMessages,
            ContractDesk desk,
            RenewalDemandCalculator demandCalculator,
            PreferredTermRule termRule,
            PodiumSelector podiumSelector) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.desk = Objects.requireNonNull(desk, "contract desk must not be null");
        this.demandCalculator = Objects.requireNonNull(demandCalculator, "demand calculator must not be null");
        this.termRule = Objects.requireNonNull(termRule, "preferred term rule must not be null");
        this.podiumSelector = Objects.requireNonNull(podiumSelector, "podium selector must not be null");
        this.moneyFormatter = new MoneyFormatter(leagueMessages);
    }

    public static ContractPresenter standard(UserMessages leagueMessages) {
        EconomyProfile profile = EconomyProfile.defaults();
        StarScaleDeriver scaleDeriver = StarScaleDeriver.standard();
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        StarScale scale = scaleDeriver.derive(leagueProfile);
        PlayerValuer valuer = PlayerValuer.of(profile.value(), scale);
        PreferredTermRule termRule = PreferredTermRule.of(profile.term(), valuer);
        RenewalDemandCalculator demandCalculator = RenewalDemandCalculator.of(profile.demand(), valuer);
        PodiumSelector podiumSelector = PodiumSelector.standard();
        ContractDesk desk = ContractDesk.of(demandCalculator, termRule, podiumSelector);
        return new ContractPresenter(leagueMessages, desk, demandCalculator, termRule, podiumSelector);
    }

    public ContractView viewOf(Season season, Player player) {
        Optional<PlayerContract> contract = contractOf(season, player);
        return contract
                .map(found -> describeContract(season, player, found))
                .orElseGet(ContractView::none);
    }

    public String contractMarkOf(Season season, Player player) {
        Optional<PlayerContract> contract = contractOf(season, player);
        boolean expiring = contract
                .map(PlayerContract::isExpiring)
                .orElse(false);
        if (expiring) {
            return messages.text(LeagueText.CONTRACT_MARK);
        }
        return NO_TEXT;
    }

    public String renew(Season season, int playerIndex) {
        RenewalOutcome outcome = desk.renew(season, playerIndex);
        return messages.text(outcome);
    }

    private Optional<PlayerContract> contractOf(Season season, Player player) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(player, "player must not be null");
        String teamName = season.league().userTeamName();
        PlayerKey key = new PlayerKey(teamName, player.name());
        return season.economy().contracts().contractOf(key);
    }

    private ContractView describeContract(Season season, Player player, PlayerContract contract) {
        String contractLine = describeContractLine(contract);
        if (!contract.isExpiring()) {
            return withoutDemand(contractLine, NO_TEXT);
        }
        String expiryLine = describeExpiry(season, contract);
        if (!isRenewalOpen(season, contract)) {
            return withoutDemand(contractLine, expiryLine);
        }
        ContractDemand demand = demandOf(season, player, contract);
        return withDemand(contractLine, expiryLine, demand);
    }

    private ContractView withoutDemand(String contractLine, String expiryLine) {
        List<String> noMotives = List.of();
        return new ContractView(contractLine, expiryLine, NO_TEXT, NO_TEXT, noMotives, false, NO_TEXT);
    }

    private ContractView withDemand(String contractLine, String expiryLine, ContractDemand demand) {
        String request = moneyFormatter.format(demand.requestThousands());
        String demandLine = messages.text(LeagueText.CONTRACT_DEMAND_LINE, request);
        String yearsLine = describePreferredYears(demand.years());
        List<String> motiveLines = describeMotives(demand);
        String renewalLabel = messages.text(LeagueText.RENEWAL_BUTTON);
        return new ContractView(contractLine, expiryLine, demandLine, yearsLine, motiveLines, true, renewalLabel);
    }

    private boolean isRenewalOpen(Season season, PlayerContract contract) {
        boolean notRenewedYet = !contract.hasRenewal();
        boolean seasonRunning = !season.isOver();
        return notRenewedYet && seasonRunning;
    }

    private String describeContractLine(PlayerContract contract) {
        String salary = moneyFormatter.format(contract.salaryThousands());
        int years = contract.yearsLeft();
        if (years == ONE_YEAR) {
            return messages.text(LeagueText.CONTRACT_LINE_ONE_YEAR, salary);
        }
        return messages.text(LeagueText.CONTRACT_LINE_MANY_YEARS, salary, years);
    }

    private String describeExpiry(Season season, PlayerContract contract) {
        Optional<AgreedRenewal> renewal = contract.renewal();
        return renewal
                .map(this::describeAgreedRenewal)
                .orElseGet(() -> describeOpenExpiry(season));
    }

    private String describeOpenExpiry(Season season) {
        if (season.isOver()) {
            return messages.text(LeagueText.CONTRACTS_CLOSED_LINE);
        }
        return messages.text(LeagueText.CONTRACT_EXPIRING_LINE);
    }

    private String describeAgreedRenewal(AgreedRenewal renewal) {
        String salary = moneyFormatter.format(renewal.salaryThousands());
        int years = renewal.years();
        if (years == ONE_YEAR) {
            return messages.text(LeagueText.CONTRACT_RENEWED_LINE_ONE_YEAR, salary);
        }
        return messages.text(LeagueText.CONTRACT_RENEWED_LINE_MANY_YEARS, salary, years);
    }

    private ContractDemand demandOf(Season season, Player player, PlayerContract contract) {
        String teamName = season.league().userTeamName();
        int years = termRule.yearsFor(player);
        SeasonPodiums podiums = podiumsOf(season);
        return demandCalculator.demandFor(player, contract, years, podiums, teamName);
    }

    private SeasonPodiums podiumsOf(Season season) {
        return podiumSelector.select(season.league(), season.tallies(), season.closedRoundCount());
    }

    private String describePreferredYears(int years) {
        if (years == ONE_YEAR) {
            return messages.text(LeagueText.CONTRACT_PREFERRED_YEARS_ONE);
        }
        return messages.text(LeagueText.CONTRACT_PREFERRED_YEARS_MANY, years);
    }

    private List<String> describeMotives(ContractDemand demand) {
        return demand.motives().stream()
                .map(this::describeMotive)
                .toList();
    }

    private String describeMotive(DemandMotive motive) {
        int magnitude = Math.abs(motive.percent());
        return messages.text(motive.reason(), magnitude);
    }
}
