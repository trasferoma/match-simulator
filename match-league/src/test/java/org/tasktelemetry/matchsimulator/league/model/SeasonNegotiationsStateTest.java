package org.tasktelemetry.matchsimulator.league.model;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.economy.ClubAccount;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ContractBook;
import org.tasktelemetry.matchsimulator.league.economy.LeagueEconomy;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.Attachment;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.AttachmentBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.NegotiationPhase;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalPrices;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.RenewalTalks;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.SeasonNegotiations;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TalksBook;
import org.tasktelemetry.matchsimulator.league.economy.negotiation.TermPrice;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class SeasonNegotiationsStateTest {

    private static final String USER_TEAM = "a1";
    private static final PlayerKey EXPIRING = new PlayerKey(USER_TEAM, "a1 defender");
    private static final PlayerKey NOT_EXPIRING = new PlayerKey(USER_TEAM, "a1 forward");
    private static final PlayerKey RIVAL_EXPIRING = new PlayerKey("a2", "a2 defender");
    private static final PlayerKey STRANGER = new PlayerKey(USER_TEAM, "nobody");

    @Test
    void aSeasonBeginsWithoutNegotiations() {
        League league = league(USER_TEAM);

        assertThat(new Season(league).negotiations().isEmpty()).isTrue();
        assertThat(Season.started(league).negotiations()).isEqualTo(SeasonNegotiations.none());
    }

    @Test
    void aCoherentStateIsRecordedAndReturned() {
        Season season = seasonWithOpenEconomy();
        SeasonNegotiations coherent = negotiationsOf(EXPIRING, NOT_EXPIRING);

        season.recordNegotiations(coherent);

        assertThat(season.negotiations()).isEqualTo(coherent);
    }

    @Test
    void anAttachmentDoesNotNeedAnExpiringContractNorAnOpenEconomy() {
        Season season = Season.started(league(USER_TEAM));
        AttachmentBook attachments = attachmentsOf(NOT_EXPIRING);
        SeasonNegotiations onlyAttachments = SeasonNegotiations.none().withAttachments(attachments);

        season.recordNegotiations(onlyAttachments);

        assertThat(season.negotiations()).isEqualTo(onlyAttachments);
    }

    @Test
    void aNullStateIsRefused() {
        Season season = seasonWithOpenEconomy();

        assertThatNullPointerException().isThrownBy(() -> season.recordNegotiations(null))
                .withMessageContaining("negotiations must not be null");
    }

    @Test
    void talksOfAPlayerOutsideTheUserRosterAreRefused() {
        Season season = seasonWithOpenEconomy();
        SeasonNegotiations ofAStranger = negotiationsWithTalksOf(STRANGER);

        assertThatThrownBy(() -> season.recordNegotiations(ofAStranger))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in the roster of a1")
                .hasMessageContaining("nobody");
    }

    @Test
    void talksOfAComputerTeamPlayerAreRefused() {
        Season season = seasonWithOpenEconomy();
        SeasonNegotiations ofARival = negotiationsWithTalksOf(RIVAL_EXPIRING);

        assertThatThrownBy(() -> season.recordNegotiations(ofARival))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in the roster of the user team")
                .hasMessageContaining("a2 defender");
    }

    @Test
    void anAttachmentOfAPlayerOutsideTheUserRosterIsRefused() {
        Season season = seasonWithOpenEconomy();
        AttachmentBook ofARival = attachmentsOf(RIVAL_EXPIRING);
        SeasonNegotiations negotiations = SeasonNegotiations.none().withAttachments(ofARival);

        assertThatThrownBy(() -> season.recordNegotiations(negotiations))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("attachment name a player")
                .hasMessageContaining("a2 defender");
    }

    @Test
    void anythingIsRefusedWhenTheSeasonHasNoUserTeam() {
        Season season = Season.started(league(null));
        SeasonNegotiations negotiations = negotiationsOf(EXPIRING);

        assertThatThrownBy(() -> season.recordNegotiations(negotiations))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("not in the roster of the user team");
    }

    @Test
    void talksWithoutAnExpiringContractAreRefused() {
        Season season = seasonWithOpenEconomy();
        SeasonNegotiations notExpiring = negotiationsWithTalksOf(NOT_EXPIRING);

        assertThatThrownBy(() -> season.recordNegotiations(notExpiring))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("without an expiring contract")
                .hasMessageContaining("a1 forward");
    }

    @Test
    void talksWithoutAnOpenEconomyAreRefused() {
        Season season = Season.started(league(USER_TEAM));
        SeasonNegotiations negotiations = negotiationsWithTalksOf(EXPIRING);

        assertThatThrownBy(() -> season.recordNegotiations(negotiations))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("open economy");
        assertThat(season.negotiations().isEmpty()).isTrue();
    }

    @Test
    void aRefusedStateLeavesThePreviousOneInPlace() {
        Season season = seasonWithOpenEconomy();
        SeasonNegotiations valid = negotiationsOf(EXPIRING);
        season.recordNegotiations(valid);
        SeasonNegotiations invalid = negotiationsWithTalksOf(NOT_EXPIRING);

        assertThatThrownBy(() -> season.recordNegotiations(invalid))
                .isInstanceOf(IllegalArgumentException.class);

        assertThat(season.negotiations()).isEqualTo(valid);
    }

    @Test
    void twoSeasonsDoNotShareTheNegotiations() {
        Season recording = seasonWithOpenEconomy();
        Season other = seasonWithOpenEconomy();

        recording.recordNegotiations(negotiationsOf(EXPIRING));

        assertThat(recording.negotiations().isEmpty()).isFalse();
        assertThat(other.negotiations().isEmpty()).isTrue();
    }

    private static Season seasonWithOpenEconomy() {
        League league = league(USER_TEAM);
        Season season = Season.started(league);
        season.recordEconomy(openEconomy(league));
        return season;
    }

    private static LeagueEconomy openEconomy(League league) {
        Map<PlayerKey, PlayerContract> contracts = new LinkedHashMap<>();
        Map<String, ClubAccount> accounts = new LinkedHashMap<>();
        for (LeagueGroup group : league.groups()) {
            for (LeagueTeam team : group.teams()) {
                accounts.put(team.name(), new ClubAccount(ClubSize.MEDIUM, 1000, List.of()));
                for (Player player : team.squad().players()) {
                    PlayerKey key = new PlayerKey(team.name(), player.name());
                    contracts.put(key, new PlayerContract(300, 2));
                }
            }
        }
        contracts.put(EXPIRING, new PlayerContract(300, 1));
        contracts.put(RIVAL_EXPIRING, new PlayerContract(300, 1));
        return LeagueEconomy.of(ContractBook.of(contracts), accounts);
    }

    private static SeasonNegotiations negotiationsOf(PlayerKey... players) {
        TalksBook talks = TalksBook.EMPTY;
        AttachmentBook attachments = AttachmentBook.EMPTY;
        for (PlayerKey player : players) {
            attachments = attachments.with(player, new Attachment(50, 0));
        }
        talks = talks.with(EXPIRING, openTalks());
        return new SeasonNegotiations(talks, attachments);
    }

    private static SeasonNegotiations negotiationsWithTalksOf(PlayerKey player) {
        TalksBook talks = TalksBook.EMPTY.with(player, openTalks());
        return SeasonNegotiations.none().withTalks(talks);
    }

    private static AttachmentBook attachmentsOf(PlayerKey player) {
        return AttachmentBook.EMPTY.with(player, new Attachment(50, 0));
    }

    private static RenewalTalks openTalks() {
        TermPrice oneYear = new TermPrice(1, 1020, 1104);
        TermPrice twoYears = new TermPrice(2, 940, 1008);
        TermPrice threeYears = new TermPrice(3, 1020, 1104);
        RenewalPrices prices = new RenewalPrices(2, List.of(), List.of(oneYear, twoYears, threeYears));
        return new RenewalTalks(NegotiationPhase.OPEN, prices, RenewalTalks.FULL_GAP_PERMILLE, 3, 3, 0, 0, 2);
    }

    private static League league(String userTeam) {
        LeagueGroup first = TestSquads.groupOfFour("A", 1, "a1", "a2", "a3", "a4");
        LeagueGroup second = TestSquads.groupOfFour("B", 1, "b1", "b2", "b3", "b4");
        return new League(7L, List.of(first, second), userTeam);
    }
}
