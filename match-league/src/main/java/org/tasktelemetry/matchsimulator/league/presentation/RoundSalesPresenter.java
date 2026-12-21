package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class RoundSalesPresenter {

    private final UserMessages messages;
    private final MoneyFormatter moneyFormatter;

    public RoundSalesPresenter(UserMessages leagueMessages) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.moneyFormatter = new MoneyFormatter(leagueMessages);
    }

    public static RoundSalesPresenter standard(UserMessages leagueMessages) {
        return new RoundSalesPresenter(leagueMessages);
    }

    public Optional<RoundSalesView> viewOf(Season seasonAfterTheRound, String userTeamName) {
        League league = seasonAfterTheRound.league();
        List<Transfer> transfers = seasonAfterTheRound.market().lastTransfers();
        List<String> lines = transfers.stream()
                .filter(transfer -> isSaleOf(transfer, userTeamName))
                .map(transfer -> describeSale(transfer, league))
                .toList();
        if (lines.isEmpty()) {
            return Optional.empty();
        }
        String title = messages.text(LeagueText.ROUND_SALES_TITLE);
        RoundSalesView view = new RoundSalesView(title, lines);
        return Optional.of(view);
    }

    private boolean isSaleOf(Transfer transfer, String teamName) {
        return transfer.sellerTeam().filter(teamName::equals).isPresent();
    }

    private String describeSale(Transfer sale, League league) {
        int priceThousands = sale.priceThousands();
        String price = moneyFormatter.formatPlayerAmount(priceThousands);
        String playerName = sale.playerName();
        String buyerTeam = sale.buyerTeam();
        String series = seriesOf(league, buyerTeam);
        return messages.text(LeagueText.ROUND_SALES_LINE, playerName, buyerTeam, series, price);
    }

    private String seriesOf(League league, String teamName) {
        LeagueGroup group = league.groups().stream()
                .filter(candidate -> candidate.teamNames().contains(teamName))
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("no group of the league has the team " + teamName));
        String division = group.division();
        return messages.text(LeagueText.DIVISION_TITLE, division);
    }
}
