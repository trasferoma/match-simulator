package org.tasktelemetry.matchsimulator.league.presentation;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Stream;

import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.availability.AvailabilityChanges;
import org.tasktelemetry.matchsimulator.league.availability.AvailabilityChangesFinder;
import org.tasktelemetry.matchsimulator.league.availability.NewAbsence;
import org.tasktelemetry.matchsimulator.league.availability.ReturningPlayer;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.model.LeagueTeam;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

public final class RoundAvailabilityPresenter {

    private final UserMessages messages;
    private final AvailabilityChangesFinder finder;
    private final MoneyFormatter moneyFormatter;

    public RoundAvailabilityPresenter(UserMessages leagueMessages, AvailabilityChangesFinder finder) {
        this.messages = Objects.requireNonNull(leagueMessages, "league messages must not be null");
        this.finder = Objects.requireNonNull(finder, "availability changes finder must not be null");
        this.moneyFormatter = new MoneyFormatter(leagueMessages);
    }

    public static RoundAvailabilityPresenter standard(UserMessages leagueMessages) {
        AvailabilityChangesFinder finder = new AvailabilityChangesFinder();
        return new RoundAvailabilityPresenter(leagueMessages, finder);
    }

    public Optional<RoundAvailabilityView> viewOf(Absences beforeTheRound, Season seasonAfterTheRound,
            LeagueTeam team) {
        if (seasonAfterTheRound.isOver()) {
            return Optional.empty();
        }
        Absences afterTheRound = seasonAfterTheRound.absences();
        int closedRound = seasonAfterTheRound.closedRoundCount();
        AvailabilityChanges changes = finder.find(beforeTheRound, afterTheRound, team, closedRound);
        List<AvailabilityGroupView> groups = describeGroups(changes);
        List<String> saleLines = describeSales(seasonAfterTheRound, team);
        if (groups.isEmpty() && saleLines.isEmpty()) {
            return Optional.empty();
        }
        String title = messages.text(LeagueText.AVAILABILITY_TITLE);
        RoundAvailabilityView view = new RoundAvailabilityView(title, groups, saleLines);
        return Optional.of(view);
    }

    private List<String> describeSales(Season seasonAfterTheRound, LeagueTeam team) {
        String teamName = team.name();
        return seasonAfterTheRound.market().lastTransfers().stream()
                .filter(transfer -> transfer.sellerTeam().filter(teamName::equals).isPresent())
                .map(this::describeSale)
                .toList();
    }

    private String describeSale(Transfer sale) {
        int priceThousands = sale.priceThousands();
        String price = moneyFormatter.formatPlayerAmount(priceThousands);
        String playerName = sale.playerName();
        String buyerTeam = sale.buyerTeam();
        return messages.text(LeagueText.SALE_ROUND_LINE, playerName, buyerTeam, price);
    }

    private List<AvailabilityGroupView> describeGroups(AvailabilityChanges changes) {
        List<String> returnLines = changes.returning().stream()
                .map(this::describeReturn)
                .toList();
        List<String> injuryLines = changes.newlyInjured().stream()
                .map(this::describeNewInjury)
                .toList();
        List<String> suspensionLines = changes.newlySuspended().stream()
                .map(this::describeNewSuspension)
                .toList();
        Optional<AvailabilityGroupView> returns = groupOf(LeagueText.AVAILABILITY_RETURNS_GROUP, returnLines);
        Optional<AvailabilityGroupView> injured = groupOf(LeagueText.AVAILABILITY_INJURED_GROUP, injuryLines);
        Optional<AvailabilityGroupView> suspended = groupOf(LeagueText.AVAILABILITY_SUSPENDED_GROUP,
                suspensionLines);
        return Stream.of(returns, injured, suspended)
                .flatMap(Optional::stream)
                .toList();
    }

    private Optional<AvailabilityGroupView> groupOf(LeagueText groupTitle, List<String> lines) {
        if (lines.isEmpty()) {
            return Optional.empty();
        }
        String title = messages.text(groupTitle);
        AvailabilityGroupView group = new AvailabilityGroupView(title, lines);
        return Optional.of(group);
    }

    private String describeReturn(ReturningPlayer returning) {
        AbsenceCause cause = returning.cause();
        LeagueText line = switch (cause) {
            case INJURED -> LeagueText.RETURN_FROM_INJURY;
            case SUSPENDED -> LeagueText.RETURN_FROM_SUSPENSION;
        };
        return messages.text(line, returning.playerName());
    }

    private String describeNewInjury(NewAbsence injury) {
        return describeNewAbsence(injury, LeagueText.NEW_INJURY_ONE_ROUND, LeagueText.NEW_INJURY_MANY_ROUNDS);
    }

    private String describeNewSuspension(NewAbsence suspension) {
        return describeNewAbsence(suspension, LeagueText.NEW_SUSPENSION_ONE_ROUND,
                LeagueText.NEW_SUSPENSION_MANY_ROUNDS);
    }

    private String describeNewAbsence(NewAbsence absence, LeagueText oneRound, LeagueText manyRounds) {
        int roundsMissed = absence.roundsMissed();
        LeagueText line = roundsMissed == 1 ? oneRound : manyRounds;
        return messages.text(line, absence.playerName(), roundsMissed);
    }
}
