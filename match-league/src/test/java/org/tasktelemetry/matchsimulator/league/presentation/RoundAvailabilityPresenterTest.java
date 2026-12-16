package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.RosterSquads;
import org.tasktelemetry.matchsimulator.league.availability.Absence;
import org.tasktelemetry.matchsimulator.league.availability.AbsenceCause;
import org.tasktelemetry.matchsimulator.league.availability.Absences;
import org.tasktelemetry.matchsimulator.league.generation.AgeProfile;
import org.tasktelemetry.matchsimulator.league.generation.DivisionProfile;
import org.tasktelemetry.matchsimulator.league.generation.LeagueFactory;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.generation.TierBand;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferMarket;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.MatchResult;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.model.TeamTier;
import org.tasktelemetry.matchsimulator.league.transition.FirstSeasonStarter;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class RoundAvailabilityPresenterTest {

    private static final String USER_TEAM = "a1";
    private static final String OTHER_TEAM = "a2";
    private static final int CLOSED_ROUND = 3;
    private static final int LAST_ROUND = 6;
    private static final League LEAGUE = league();

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final RoundAvailabilityPresenter presenter = RoundAvailabilityPresenter.standard(messages);
    private final LeaguePresenter leaguePresenter = LeaguePresenter.italian();
    private final String keeper = userPlayer(Role.GOALKEEPER, 1);
    private final String defender = userPlayer(Role.DEFENDER, 1);
    private final String midfielder = userPlayer(Role.MIDFIELDER, 1);
    private final String forward = userPlayer(Role.FORWARD, 1);

    @Test
    void theThreeGroupsAreInTheOrderReturnsInjuredSuspended() {
        Absences before = Absences.none()
                .with(idOf(USER_TEAM, keeper), new Absence(AbsenceCause.INJURED, 4))
                .with(idOf(USER_TEAM, defender), new Absence(AbsenceCause.SUSPENDED, 4));
        Absences after = Absences.none()
                .with(idOf(USER_TEAM, midfielder), new Absence(AbsenceCause.INJURED, 6))
                .with(idOf(USER_TEAM, forward), new Absence(AbsenceCause.SUSPENDED, 5));
        Season season = seasonAfterRounds(CLOSED_ROUND, after);

        RoundAvailabilityView view = presented(before, season);

        assertThat(view.title()).isEqualTo("Dopo la partita");
        assertThat(view.groups()).containsExactly(
                new AvailabilityGroupView("Rientrano", List.of(
                        keeper + ": guarito, torna disponibile",
                        defender + ": squalifica scontata, torna disponibile")),
                new AvailabilityGroupView("Nuovi infortunati", List.of(
                        midfielder + ": infortunato, salta 2 giornate")),
                new AvailabilityGroupView("Nuovi squalificati", List.of(
                        forward + ": squalificato, salta 1 giornata")));
    }

    @Test
    void aNewInjuryOfOneRoundUsesTheSingularAndOfSeveralRoundsThePlural() {
        Absences after = Absences.none()
                .with(idOf(USER_TEAM, defender), new Absence(AbsenceCause.INJURED, 5))
                .with(idOf(USER_TEAM, midfielder), new Absence(AbsenceCause.INJURED, 8));
        Season season = seasonAfterRounds(CLOSED_ROUND, after);

        RoundAvailabilityView view = presented(Absences.none(), season);

        assertThat(view.groups()).containsExactly(
                new AvailabilityGroupView("Nuovi infortunati", List.of(
                        defender + ": infortunato, salta 1 giornata",
                        midfielder + ": infortunato, salta 4 giornate")));
    }

    @Test
    void aNewSuspensionOfOneRoundUsesTheSingularAndOfSeveralRoundsThePlural() {
        Absences after = Absences.none()
                .with(idOf(USER_TEAM, defender), new Absence(AbsenceCause.SUSPENDED, 5))
                .with(idOf(USER_TEAM, midfielder), new Absence(AbsenceCause.SUSPENDED, 7));
        Season season = seasonAfterRounds(CLOSED_ROUND, after);

        RoundAvailabilityView view = presented(Absences.none(), season);

        assertThat(view.groups()).containsExactly(
                new AvailabilityGroupView("Nuovi squalificati", List.of(
                        defender + ": squalificato, salta 1 giornata",
                        midfielder + ": squalificato, salta 3 giornate")));
    }

    @Test
    void emptyGroupsAreLeftOut() {
        Absences before = Absences.none().with(idOf(USER_TEAM, keeper), new Absence(AbsenceCause.INJURED, 4));
        Season season = seasonAfterRounds(CLOSED_ROUND, Absences.none());

        RoundAvailabilityView view = presented(before, season);

        assertThat(view.groups()).hasSize(1);
        assertThat(view.groups().get(0).title()).isEqualTo("Rientrano");
    }

    @Test
    void whoWasAlreadyAbsentAndStillIsDoesNotAppear() {
        Absence stillAbsent = new Absence(AbsenceCause.INJURED, 6);
        Absences before = Absences.none().with(idOf(USER_TEAM, defender), stillAbsent);
        Absences after = Absences.none().with(idOf(USER_TEAM, defender), stillAbsent);
        Season season = seasonAfterRounds(CLOSED_ROUND, after);

        Optional<RoundAvailabilityView> view = leaguePresenter.availabilityAfterRoundOf(before, season);

        assertThat(view).isEmpty();
    }

    @Test
    void withNoChangeAtAllThereIsNoView() {
        Season season = seasonAfterRounds(CLOSED_ROUND, Absences.none());

        Optional<RoundAvailabilityView> view = leaguePresenter.availabilityAfterRoundOf(Absences.none(), season);

        assertThat(view).isEmpty();
    }

    @Test
    void afterTheLastRoundThereIsNoViewEvenWithChanges() {
        Absences before = Absences.none().with(idOf(USER_TEAM, keeper), new Absence(AbsenceCause.INJURED, LAST_ROUND));
        Absences after = Absences.none().with(idOf(USER_TEAM, defender), new Absence(AbsenceCause.INJURED, 9));
        Season season = seasonAfterRounds(LAST_ROUND, after);

        Optional<RoundAvailabilityView> view = leaguePresenter.availabilityAfterRoundOf(before, season);

        assertThat(view).isEmpty();
    }

    @Test
    void onlyTheUserTeamAppears() {
        String otherDefender = RosterSquads.player(RosterSquads.fullRoster(OTHER_TEAM), Role.DEFENDER, 1).name();
        Absences before = Absences.none().with(idOf(OTHER_TEAM, otherDefender), new Absence(AbsenceCause.INJURED, 4));
        Absences after = Absences.none().with(idOf(OTHER_TEAM, keeperOf(OTHER_TEAM)),
                new Absence(AbsenceCause.SUSPENDED, 6));
        Season season = seasonAfterRounds(CLOSED_ROUND, after);

        Optional<RoundAvailabilityView> view = leaguePresenter.availabilityAfterRoundOf(before, season);

        assertThat(view).isEmpty();
    }

    @Test
    void theLinesFollowTheRosterOrder() {
        Absences after = Absences.none()
                .with(idOf(USER_TEAM, forward), new Absence(AbsenceCause.INJURED, 5))
                .with(idOf(USER_TEAM, keeper), new Absence(AbsenceCause.INJURED, 5));
        Season season = seasonAfterRounds(CLOSED_ROUND, after);

        RoundAvailabilityView view = presented(Absences.none(), season);

        assertThat(view.groups().get(0).lines()).containsExactly(
                keeper + ": infortunato, salta 1 giornata",
                forward + ": infortunato, salta 1 giornata");
    }

    @Test
    void aSeasonWithoutUserTeamIsRejected() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, USER_TEAM, OTHER_TEAM, "a3", "a4");
        League withoutUserTeam = new League(7L, List.of(group), null);
        Season season = new Season(withoutUserTeam);

        assertThatThrownBy(() -> leaguePresenter.availabilityAfterRoundOf(Absences.none(), season))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void theSalesOfTheUserAreShownEvenWithoutAvailabilityChanges() {
        Season season = marketSeasonWithLastTransfers();
        String userTeam = season.league().userTeamName();
        String sold = season.league().teamNamed(userTeam).squad().players().getFirst().name();
        PlayerId soldId = season.league().idOf(userTeam, sold);
        Transfer sale = new Transfer(soldId, sold, Optional.of(userTeam), "Compratori", 1_250,
                TransferReason.BARGAIN);
        putLastTransfers(season, List.of(sale));

        RoundAvailabilityView view = presented(Absences.none(), season);

        assertThat(view.title()).isEqualTo("Dopo la partita");
        assertThat(view.groups()).isEmpty();
        assertThat(view.saleLines()).containsExactly(sold + ": ceduto a Compratori per 1.250K");
    }

    @Test
    void theTransfersBetweenOtherClubsAreNotShown() {
        Season season = marketSeasonWithLastTransfers();
        String userTeam = season.league().userTeamName();
        String otherTeam = season.league().groups().getFirst().teams().stream()
                .map(team -> team.name())
                .filter(name -> !name.equals(userTeam))
                .findFirst()
                .orElseThrow();
        String otherPlayer = season.league().teamNamed(otherTeam).squad().players().getFirst().name();
        PlayerId otherId = season.league().idOf(otherTeam, otherPlayer);
        Transfer elsewhere = new Transfer(otherId, otherPlayer, Optional.of(otherTeam), userTeam, 500,
                TransferReason.USER_PURCHASE);
        Transfer freeAgentPurchase = new Transfer(otherId, otherPlayer, Optional.empty(), otherTeam, 300,
                TransferReason.REINFORCEMENT);
        putLastTransfers(season, List.of(elsewhere, freeAgentPurchase));

        Optional<RoundAvailabilityView> view = leaguePresenter.availabilityAfterRoundOf(Absences.none(), season);

        assertThat(view).isEmpty();
    }

    private Season marketSeasonWithLastTransfers() {
        TierBand medium = new TierBand(TeamTier.MEDIUM, 3, 62, 70);
        TierBand weak = new TierBand(TeamTier.WEAK, 3, 55, 61);
        DivisionProfile upper = new DivisionProfile("A", 1, List.of(medium, weak), 0);
        DivisionProfile lower = DivisionProfile.lowerThan(upper, "B", -10);
        LeagueProfile profile = new LeagueProfile(List.of(upper, lower), 3, 40, 70, AgeProfile.defaults());
        League generated = LeagueFactory.standard().create(profile, 77L);
        String firstTeam = generated.groups().getFirst().teams().getFirst().name();
        return FirstSeasonStarter.standard().start(generated.withUserTeam(firstTeam));
    }

    private void putLastTransfers(Season season, List<Transfer> transfers) {
        TransferMarket withTransfers = season.market().withLastTransfers(transfers);
        season.recordMarket(withTransfers);
    }

    private RoundAvailabilityView presented(Absences before, Season season) {
        Optional<RoundAvailabilityView> view = leaguePresenter.availabilityAfterRoundOf(before, season);
        return view.orElseThrow();
    }

    private static String keeperOf(String teamName) {
        return RosterSquads.player(RosterSquads.fullRoster(teamName), Role.GOALKEEPER, 1).name();
    }

    private static String userPlayer(Role role, int number) {
        return RosterSquads.player(RosterSquads.fullRoster(USER_TEAM), role, number).name();
    }

    private static Season seasonAfterRounds(int closedRounds, Absences absencesAfterTheLastRound) {
        Season season = new Season(LEAGUE);
        for (int round = 1; round < closedRounds; round++) {
            closeNextRound(season, Absences.none());
        }
        closeNextRound(season, absencesAfterTheLastRound);
        return season;
    }

    private static void closeNextRound(Season season, Absences absences) {
        int round = season.nextRound();
        List<MatchResult> results = season.league().groups().stream()
                .flatMap(group -> group.calendar().fixturesOf(round).stream())
                .map(fixture -> new MatchResult(round, fixture.home(), fixture.away(), 0, 0))
                .toList();
        season.closeRound(results, absences);
    }

    private static PlayerId idOf(String teamName, String playerName) {
        return LEAGUE.idOf(teamName, playerName);
    }

    private static League league() {
        LeagueGroup group = RosterSquads.groupOfFour("A", 1, USER_TEAM, OTHER_TEAM, "a3", "a4");
        return new League(7L, List.of(group), USER_TEAM);
    }
}
