package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.ContractDesk;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.economy.RenewalOutcome;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class ContractPresenter {

    private static final String NO_TEXT = "";
    private static final String NAME_SEPARATOR = ", ";
    private static final int ONE_YEAR = 1;

    private final UserMessages messages;
    private final ContractDesk desk;
    private final MoneyFormatter moneyFormatter;

    public ContractPresenter(UserMessages leagueMessages, ContractDesk desk) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.desk = Objects.requireNonNull(desk, "contract desk must not be null");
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
        return new ContractPresenter(leagueMessages, desk);
    }

    public ContractView viewOf(Season season, Player player) {
        Optional<PlayerContract> contract = contractOf(season, player);
        return contract
                .map(this::describeContract)
                .orElseGet(ContractView::none);
    }

    public String contractMarkOf(Season season, Player player) {
        Optional<PlayerContract> contract = contractOf(season, player);
        boolean expiring = contract
                .map(this::isExpiringWithoutRenewal)
                .orElse(false);
        if (expiring) {
            return messages.text(LeagueText.CONTRACT_MARK);
        }
        return NO_TEXT;
    }

    public Optional<String> expiryWarningOf(Season season) {
        Objects.requireNonNull(season, "season must not be null");
        List<String> names = expiringUserPlayerNamesOf(season);
        if (names.isEmpty()) {
            return Optional.empty();
        }
        String warning = describeExpiryWarning(names);
        return Optional.of(warning);
    }

    public String renew(Season season, int playerIndex) {
        RenewalOutcome outcome = desk.renew(season, playerIndex);
        return messages.text(outcome);
    }

    private Optional<PlayerContract> contractOf(Season season, Player player) {
        Objects.requireNonNull(season, "season must not be null");
        Objects.requireNonNull(player, "player must not be null");
        String teamName = season.league().userTeamName();
        Optional<PlayerId> id = season.league().findIdOf(teamName, player.name());
        return id.flatMap(season.economy().contracts()::contractOf);
    }

    private List<String> expiringUserPlayerNamesOf(Season season) {
        if (!season.economy().isOpen()) {
            return List.of();
        }
        String teamName = season.league().userTeamName();
        LeagueTeam team = season.league().teamNamed(teamName);
        ContractBook contracts = season.economy().contracts();
        List<PlayerId> expiring = contracts.expiringWithoutRenewal(team.playerIds());
        return expiring.stream()
                .map(id -> team.playerOf(id).orElseThrow())
                .map(Player::name)
                .toList();
    }

    private String describeExpiryWarning(List<String> names) {
        String joinedNames = String.join(NAME_SEPARATOR, names);
        if (names.size() == 1) {
            return messages.text(LeagueText.CONTRACT_EXPIRY_WARNING_ONE, joinedNames);
        }
        return messages.text(LeagueText.CONTRACT_EXPIRY_WARNING_MANY, joinedNames);
    }

    private boolean isExpiringWithoutRenewal(PlayerContract contract) {
        return contract.isExpiring() && contract.renewal().isEmpty();
    }

    private ContractView describeContract(PlayerContract contract) {
        String contractLine = describeContractLine(contract);
        String expiryLine = describeExpiryLine(contract);
        return contractOnly(contractLine, expiryLine);
    }

    private String describeExpiryLine(PlayerContract contract) {
        if (!contract.isExpiring()) {
            return NO_TEXT;
        }
        return describeExpiry(contract);
    }

    private ContractView contractOnly(String contractLine, String expiryLine) {
        List<String> noMotives = List.of();
        return new ContractView(contractLine, expiryLine, NO_TEXT, NO_TEXT, noMotives, false, NO_TEXT);
    }

    private String describeContractLine(PlayerContract contract) {
        String salary = moneyFormatter.formatPlayerAmount(contract.salaryThousands());
        int years = contract.yearsLeft();
        if (years == ONE_YEAR) {
            return messages.text(LeagueText.CONTRACT_LINE_ONE_YEAR, salary);
        }
        return messages.text(LeagueText.CONTRACT_LINE_MANY_YEARS, salary, years);
    }

    private String describeExpiry(PlayerContract contract) {
        Optional<AgreedRenewal> renewal = contract.renewal();
        return renewal
                .map(this::describeAgreedRenewal)
                .orElseGet(() -> messages.text(LeagueText.CONTRACT_EXPIRING_LINE));
    }

    private String describeAgreedRenewal(AgreedRenewal renewal) {
        String salary = moneyFormatter.formatPlayerAmount(renewal.salaryThousands());
        int years = renewal.years();
        if (years == ONE_YEAR) {
            return messages.text(LeagueText.CONTRACT_RENEWED_LINE_ONE_YEAR, salary);
        }
        return messages.text(LeagueText.CONTRACT_RENEWED_LINE_MANY_YEARS, salary, years);
    }
}
