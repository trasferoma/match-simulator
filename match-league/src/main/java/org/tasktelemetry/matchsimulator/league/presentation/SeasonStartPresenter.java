package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeChangeReason;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeReview;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeVerdict;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class SeasonStartPresenter {

    private static final String NO_ANNOUNCEMENT = "";

    private final UserMessages messages;
    private final ArrivedLineMapper arrivedLineMapper;
    private final ManagementPresenter managementPresenter;
    private final MoneyFormatter moneyFormatter;

    SeasonStartPresenter(UserMessages leagueMessages, ArrivedLineMapper arrivedLineMapper,
            ManagementPresenter managementPresenter) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.arrivedLineMapper = Objects.requireNonNull(arrivedLineMapper, "arrived line mapper must not be null");
        this.managementPresenter = Objects.requireNonNull(managementPresenter,
                "management presenter must not be null");
        this.moneyFormatter = new MoneyFormatter(leagueMessages);
    }

    static SeasonStartPresenter standard(UserMessages leagueMessages, ArrivedLineMapper arrivedLineMapper,
            ManagementPresenter managementPresenter) {
        return new SeasonStartPresenter(leagueMessages, arrivedLineMapper, managementPresenter);
    }

    public Optional<SeasonStartView> viewOf(SeasonEvolution evolution) {
        Objects.requireNonNull(evolution, "season evolution must not be null");
        Season season = evolution.season();
        Optional<String> userTeamName = season.league().userTeam();
        return userTeamName.map(teamName -> describe(evolution, teamName));
    }

    private SeasonStartView describe(SeasonEvolution evolution, String userTeamName) {
        Season season = evolution.season();
        List<Player> academyPlayers = evolution.academyIntakes().playersOf(userTeamName);
        String title = messages.text(LeagueText.SEASON_START_TITLE, season.seasonNumber());
        String academyTitle = messages.text(LeagueText.SEASON_START_ACADEMY_TITLE);
        String academySummary = describeAcademySummary(academyPlayers.size());
        List<SeasonStartView.AcademyLine> academyLines = describeAcademyLines(season, userTeamName, academyPlayers);
        Optional<SeasonStartView.MoneyBlock> money = describeMoney(evolution, userTeamName);
        String expectationsTitle = messages.text(LeagueText.SEASON_START_EXPECTATIONS_TITLE);
        ManagementView management = managementPresenter.viewOf(season);
        return new SeasonStartView(title, academyTitle, academySummary, academyLines, money, expectationsTitle,
                management.objectiveLine(), management.objectiveStatusLine(), management.cupObjectiveLine());
    }

    private String describeAcademySummary(int admitted) {
        if (admitted == 0) {
            return messages.text(LeagueText.SEASON_START_ACADEMY_NONE);
        }
        if (admitted == 1) {
            return messages.text(LeagueText.SEASON_START_ACADEMY_ONE);
        }
        return messages.text(LeagueText.SEASON_START_ACADEMY_MANY, admitted);
    }

    private List<SeasonStartView.AcademyLine> describeAcademyLines(Season season, String teamName,
            List<Player> academyPlayers) {
        return academyPlayers.stream()
                .map(player -> describeAcademyLine(season, teamName, player))
                .toList();
    }

    private SeasonStartView.AcademyLine describeAcademyLine(Season season, String teamName, Player player) {
        SeasonEvolutionView.ArrivedLine arrived = arrivedLineMapper.lineOf(player);
        PlayerContract contract = contractOf(season, teamName, player);
        String contractText = describeAcademyContract(contract);
        return new SeasonStartView.AcademyLine(arrived, contractText);
    }

    private PlayerContract contractOf(Season season, String teamName, Player player) {
        PlayerId id = season.league().idOf(teamName, player.name());
        return season.economy().contracts().contractOf(id)
                .orElseThrow(() -> new IllegalStateException("the economy has no contract for the academy player "
                        + player.name()));
    }

    private String describeAcademyContract(PlayerContract contract) {
        String salary = moneyFormatter.formatPlayerAmount(contract.salaryThousands());
        int years = contract.yearsLeft();
        if (years == 1) {
            return messages.text(LeagueText.SEASON_START_ACADEMY_CONTRACT_ONE_YEAR, salary);
        }
        return messages.text(LeagueText.SEASON_START_ACADEMY_CONTRACT_MANY_YEARS, years, salary);
    }

    private Optional<SeasonStartView.MoneyBlock> describeMoney(SeasonEvolution evolution, String teamName) {
        Season season = evolution.season();
        LeagueEconomy economy = season.economy();
        if (!economy.isOpen()) {
            return Optional.empty();
        }
        ClubAccount account = economy.account(teamName);
        List<FinancialMovement> startOfSeason = movementsFromTheSeriesShare(account);
        String title = messages.text(LeagueText.SEASON_START_MONEY_TITLE);
        String previousBalanceLine = describePreviousBalance(startOfSeason.getFirst());
        String seriesName = seriesNameOf(season.league(), teamName);
        List<SeasonStartView.MoneyLine> lines = describeMoneyLines(startOfSeason, seriesName);
        int startingBalance = account.balanceThousands();
        String startingBalanceLine = describeAmountLine(LeagueText.SEASON_START_STARTING_BALANCE_LINE,
                startingBalance);
        String clubSizeLine = describeClubSizeAnnouncement(evolution.clubSizeReview(), teamName);
        SeasonStartView.MoneyBlock block = new SeasonStartView.MoneyBlock(title, previousBalanceLine, lines,
                startingBalanceLine, clubSizeLine);
        return Optional.of(block);
    }

    private String describeClubSizeAnnouncement(ClubSizeReview review, String teamName) {
        Optional<ClubSizeVerdict> change = review.changeOf(teamName);
        return change.map(this::describeClubSizeChange).orElse(NO_ANNOUNCEMENT);
    }

    private String describeClubSizeChange(ClubSizeVerdict verdict) {
        LeagueText announcement = announcementOf(verdict.reason());
        LeagueText sizeName = sizeNameOf(verdict.size());
        String size = messages.text(sizeName);
        return messages.text(announcement, size);
    }

    private LeagueText announcementOf(ClubSizeChangeReason reason) {
        return switch (reason) {
            case UNEXPECTED_PROMOTION -> LeagueText.SEASON_START_CLUB_SIZE_UNEXPECTED_PROMOTION;
            case FAR_ABOVE_EXPECTATIONS -> LeagueText.SEASON_START_CLUB_SIZE_FAR_ABOVE_EXPECTATIONS;
            case FAR_BELOW_EXPECTATIONS -> LeagueText.SEASON_START_CLUB_SIZE_FAR_BELOW_EXPECTATIONS;
            case LONG_STAY_IN_LOWEST_SERIES -> LeagueText.SEASON_START_CLUB_SIZE_LONG_STAY_IN_LOWEST_SERIES;
            case UNCHANGED -> throw new IllegalStateException("an unchanged club size has no announcement");
        };
    }

    private LeagueText sizeNameOf(ClubSize size) {
        return switch (size) {
            case SMALL -> LeagueText.SEASON_START_CLUB_SIZE_SMALL;
            case MEDIUM -> LeagueText.SEASON_START_CLUB_SIZE_MEDIUM;
            case LARGE -> LeagueText.SEASON_START_CLUB_SIZE_LARGE;
        };
    }

    private List<FinancialMovement> movementsFromTheSeriesShare(ClubAccount account) {
        List<FinancialMovement> movements = account.movements();
        for (int index = movements.size() - 1; index >= 0; index--) {
            if (movements.get(index).cause() == MovementCause.SERIES_SHARE) {
                return movements.subList(index, movements.size());
            }
        }
        throw new IllegalStateException("the user account has no " + MovementCause.SERIES_SHARE
                + " movement: the money of the season start cannot be rebuilt");
    }

    private String describePreviousBalance(FinancialMovement seriesShare) {
        int previousBalance = seriesShare.balanceAfterThousands() - seriesShare.amountThousands();
        return describeAmountLine(LeagueText.SEASON_START_PREVIOUS_BALANCE_LINE, previousBalance);
    }

    private String describeAmountLine(LeagueText line, int amountThousands) {
        String amount = moneyFormatter.format(amountThousands);
        return messages.text(line, amount);
    }

    private String seriesNameOf(League league, String teamName) {
        LeagueGroup group = league.groups().stream()
                .filter(candidate -> candidate.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no group of the league has the team " + teamName));
        return messages.text(LeagueText.DIVISION_TITLE, group.division());
    }

    private List<SeasonStartView.MoneyLine> describeMoneyLines(List<FinancialMovement> movements,
            String seriesName) {
        return movements.stream()
                .map(movement -> describeMoneyLine(movement, seriesName))
                .toList();
    }

    private SeasonStartView.MoneyLine describeMoneyLine(FinancialMovement movement, String seriesName) {
        boolean isSeriesShare = movement.cause() == MovementCause.SERIES_SHARE;
        String label = describeMovementLabel(movement, seriesName);
        String amount = moneyFormatter.format(movement.amountThousands());
        String balanceAfter = moneyFormatter.format(movement.balanceAfterThousands());
        return new SeasonStartView.MoneyLine(label, amount, balanceAfter, isSeriesShare);
    }

    private String describeMovementLabel(FinancialMovement movement, String seriesName) {
        if (movement.cause() == MovementCause.SERIES_SHARE) {
            return messages.text(LeagueText.SEASON_START_SERIES_SHARE_LINE, seriesName);
        }
        Object[] causeArguments = movement.arguments().toArray();
        return messages.text(movement.cause(), causeArguments);
    }
}
