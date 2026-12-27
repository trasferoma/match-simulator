package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.market.SaleListing;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;

class SeasonTakeoverTest {

    private static final String CHOSEN = "a1";
    private static final String RIVAL = "a2";

    @Test
    void theTakenOverClubLosesOnlyItsListingsAndThePastTransfers() {
        Season season = computerSeason();
        SaleListing ofTheClub = listingOf(season, CHOSEN);
        SaleListing ofTheRival = listingOf(season, RIVAL);
        PlayerId bought = season.league().idOf(CHOSEN, "a1 forward");
        Transfer pastTransfer = new Transfer(bought, "a1 forward", Optional.of(RIVAL), CHOSEN, 100,
                TransferReason.REINFORCEMENT);
        TransferMarket market = season.market()
                .withListing(ofTheClub)
                .withListing(ofTheRival)
                .withLastTransfers(List.of(pastTransfer));
        season.recordMarket(market);
        League before = season.league();

        season.handOverTo(CHOSEN);

        assertThat(season.league()).isEqualTo(before.withUserTeam(CHOSEN));
        assertThat(season.market().listings()).containsExactly(ofTheRival);
        assertThat(season.market().lastTransfers()).isEmpty();
        assertThat(season.market().freeAgents()).isEqualTo(market.freeAgents());
    }

    @Test
    void anUnknownTeamCannotBeHandedOver() {
        Season season = computerSeason();

        assertThatIllegalArgumentException().isThrownBy(() -> season.handOverTo("nobody"));
    }

    @Test
    void aSeasonThatAlreadyHasAUserTeamCannotBeHandedOver() {
        Season season = computerSeason();
        season.handOverTo(CHOSEN);

        assertThatIllegalStateException().isThrownBy(() -> season.handOverTo(RIVAL));
    }

    @Test
    void aSeasonAlreadyPlayedCannotBeHandedOver() {
        Season season = CupSeasons.finishedWithoutCup(CupSeasons.twoSeriesLeague(null));

        assertThatIllegalStateException().isThrownBy(() -> season.handOverTo(CHOSEN));
    }

    private static Season computerSeason() {
        League league = CupSeasons.twoSeriesLeague(null);
        return FirstSeasonStarter.standard().start(league);
    }

    private static SaleListing listingOf(Season season, String teamName) {
        PlayerId id = season.league().idOf(teamName, teamName + " defender");
        return new SaleListing(id, teamName, 80, 0);
    }
}
