package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;

class RoundSalesPresenterTest {

    private final LeaguePresenter presenter = LeaguePresenter.italian();
    private final Season season = marketSeason();
    private final String userTeam = season.league().userTeamName();
    private final String lowerSeriesTeam = season.league().groups().getLast().teams().getFirst().name();

    @Test
    void aSaleOfTheUserNamesThePlayerTheBuyerTheSeriesOfTheBuyerAndThePrice() {
        String sold = firstPlayerOf(userTeam);
        Transfer sale = new Transfer(idOf(userTeam, sold), sold, Optional.of(userTeam), lowerSeriesTeam, 1_250,
                TransferReason.BARGAIN);
        putLastTransfers(List.of(sale));

        RoundSalesView view = presenter.salesAfterRoundOf(season).orElseThrow();

        assertThat(view.title()).isEqualTo("Hai venduto");
        assertThat(view.lines()).containsExactly(sold + ": ceduto a " + lowerSeriesTeam + " (Serie B) per 1.250K");
    }

    @Test
    void theTransfersOfOtherClubsAndTheNoSaleCaseGiveNoView() {
        String otherPlayer = firstPlayerOf(lowerSeriesTeam);
        Transfer elsewhere = new Transfer(idOf(lowerSeriesTeam, otherPlayer), otherPlayer,
                Optional.of(lowerSeriesTeam), userTeam, 500, TransferReason.USER_PURCHASE);
        Transfer freeAgentPurchase = new Transfer(idOf(lowerSeriesTeam, otherPlayer), otherPlayer, Optional.empty(),
                lowerSeriesTeam, 300, TransferReason.REINFORCEMENT);
        putLastTransfers(List.of(elsewhere, freeAgentPurchase));

        assertThat(presenter.salesAfterRoundOf(season)).isEmpty();

        putLastTransfers(List.of());

        assertThat(presenter.salesAfterRoundOf(season)).isEmpty();
    }

    private String firstPlayerOf(String teamName) {
        return season.league().teamNamed(teamName).squad().players().getFirst().name();
    }

    private PlayerId idOf(String teamName, String playerName) {
        return season.league().idOf(teamName, playerName);
    }

    private void putLastTransfers(List<Transfer> transfers) {
        TransferMarket withTransfers = season.market().withLastTransfers(transfers);
        season.recordMarket(withTransfers);
    }

    private static Season marketSeason() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 3, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 3, 55, 61);
        DivisionProfile upper = new DivisionProfile("A", 1, List.of(medium, weak), 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        LeagueProfile profile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, AgeProfile.defaults());
        League generated = LeagueFactory.standard().create(profile, 77L);
        String firstTeam = generated.groups().getFirst().teams().getFirst().name();
        return FirstSeasonStarter.standard().start(generated.withUserTeam(firstTeam));
    }
}
