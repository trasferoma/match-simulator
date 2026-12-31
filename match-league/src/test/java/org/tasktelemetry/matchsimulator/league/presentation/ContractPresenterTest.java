package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.presentation.ContractSeasons.FIRST_PLAYER;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.economy.AgreedRenewal;
import org.tasktelemetry.matchsimulator.league.economy.ContractDemand;
import org.tasktelemetry.matchsimulator.league.economy.DemandMotive;
import org.tasktelemetry.matchsimulator.league.economy.DemandReason;
import org.tasktelemetry.matchsimulator.league.economy.EconomyProfile;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.PlayerValuer;
import org.tasktelemetry.matchsimulator.league.economy.PreferredTermRule;
import org.tasktelemetry.matchsimulator.league.economy.RenewalDemandCalculator;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class ContractPresenterTest {

    private static final int SALARY = 420;
    private static final int RISING_INDEX = 2;
    private static final int VETERAN_INDEX = 3;
    private static final PlayerAttributes PLAIN = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final ContractPresenter presenter = ContractPresenter.standard(messages);
    private final EconomyProfile profile = EconomyProfile.defaults();
    private final PlayerValuer valuer = PlayerValuer.of(profile.value(), leagueScale());
    private final PreferredTermRule termRule = PreferredTermRule.of(profile.term(), valuer);
    private final RenewalDemandCalculator calculator = RenewalDemandCalculator.of(profile.demand(), valuer);

    @Test
    void aContractWithManyYearsLeftShowsOnlyTheContractLine() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 2));

        ContractView view = presenter.viewOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(view.contractLine()).isEqualTo("420K l'anno, ancora 2 anni");
        assertThat(view.expiryLine()).isEmpty();
        assertThat(view.demandLine()).isEmpty();
        assertThat(view.yearsLine()).isEmpty();
        assertThat(view.motiveLines()).isEmpty();
        assertThat(view.renewalOffered()).isFalse();
        assertThat(view.renewalLabel()).isEmpty();
    }

    @Test
    void aSalaryInMillionsIsWrittenWithItsUnit() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(1_250, 3));

        ContractView view = presenter.viewOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(view.contractLine()).isEqualTo("1.250K l'anno, ancora 3 anni");
    }

    @Test
    void anExpiringContractTellsItIsLastingOneMoreYearAndLeavesTheDemandToTheNegotiation() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));

        ContractView view = presenter.viewOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(view.contractLine()).isEqualTo("420K l'anno, ancora 1 anno");
        assertThat(view.expiryLine()).isEqualTo("Contratto in scadenza a fine stagione");
        assertThat(view.demandLine()).isEmpty();
        assertThat(view.yearsLine()).isEmpty();
        assertThat(view.renewalOffered()).isFalse();
        assertThat(view.renewalLabel()).isEmpty();
    }

    @Test
    void theRequestTheYearsAndTheMotivesOfAnExpiringContractAreNotInTheContractView() {
        Season rising = seasonWithContractOfRisingPlayer();
        Season veteran = seasonWithContractOfVeteranPlayer();
        Player risingPlayer = userPlayer(rising, RISING_INDEX);
        Player veteranPlayer = userPlayer(veteran, VETERAN_INDEX);

        ContractView risingView = presenter.viewOf(rising, risingPlayer);
        ContractView veteranView = presenter.viewOf(veteran, veteranPlayer);

        assertThat(motiveOf(demandOf(rising, risingPlayer), DemandReason.RISING_TALENT).percent()).isPositive();
        assertThat(motiveOf(demandOf(veteran, veteranPlayer), DemandReason.VETERAN_CALM).percent()).isNegative();
        assertThat(risingView.motiveLines()).isEmpty();
        assertThat(veteranView.motiveLines()).isEmpty();
        assertThat(risingView.demandLine()).isEmpty();
        assertThat(veteranView.yearsLine()).isEmpty();
    }

    @Test
    void anAgreedRenewalIsToldInsteadOfTheDemandAndIsNotOfferedAgain() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        ContractSeasons.giveUserPlayerAContract(season, FIRST_PLAYER,
                new PlayerContract(SALARY, 1, new AgreedRenewal(500, 3)));

        ContractView view = presenter.viewOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(view.expiryLine()).isEqualTo("Rinnovo firmato: 500K l'anno per 3 anni dalla prossima stagione");
        assertThat(view.demandLine()).isEmpty();
        assertThat(view.yearsLine()).isEmpty();
        assertThat(view.motiveLines()).isEmpty();
        assertThat(view.renewalOffered()).isFalse();
        assertThat(view.renewalLabel()).isEmpty();
    }

    @Test
    void anAgreedRenewalOfOneYearIsWrittenInTheSingular() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        ContractSeasons.giveUserPlayerAContract(season, FIRST_PLAYER,
                new PlayerContract(SALARY, 1, new AgreedRenewal(500, 1)));

        ContractView view = presenter.viewOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(view.expiryLine()).isEqualTo("Rinnovo firmato: 500K l'anno per 1 anno dalla prossima stagione");
    }

    @Test
    void aFinishedSeasonStillShowsTheContractAsExpiring() {
        Season season = finishedSeasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));

        ContractView view = presenter.viewOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(season.isOver()).isTrue();
        assertThat(view.expiryLine()).isEqualTo("Contratto in scadenza a fine stagione");
    }

    @Test
    void aSeasonWithoutEconomyHasNoContractView() {
        Season season = ContractSeasons.startedWithoutEconomy();

        ContractView view = presenter.viewOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(view).isEqualTo(ContractView.none());
    }

    @Test
    void theMarkIsOnlyForTheExpiringContractsOfTheUserTeam() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        ContractSeasons.giveUserPlayerAContract(season, 1, new PlayerContract(SALARY, 2));

        assertThat(presenter.contractMarkOf(season, userPlayer(season, FIRST_PLAYER))).isEqualTo("C");
        assertThat(presenter.contractMarkOf(season, userPlayer(season, 1))).isEmpty();
    }

    @Test
    void theMarkGoesAwayOnceTheRenewalIsAgreed() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        ContractSeasons.giveUserPlayerAContract(season, FIRST_PLAYER,
                new PlayerContract(SALARY, 1, new AgreedRenewal(500, 2)));

        String mark = presenter.contractMarkOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(mark).isEmpty();
    }

    @Test
    void thereIsNoMarkForAPlayerOfAnotherTeamNorWithoutEconomy() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        Player ofAnotherTeam = season.league().teamNamed(ContractSeasons.OTHER).squad().players().getFirst();
        Season withoutEconomy = ContractSeasons.startedWithoutEconomy();

        assertThat(presenter.contractMarkOf(season, ofAnotherTeam)).isEmpty();
        assertThat(presenter.contractMarkOf(withoutEconomy, userPlayer(withoutEconomy, FIRST_PLAYER))).isEmpty();
    }

    @Test
    void everyOutcomeOfASignatureHasItsAnswer() {
        Season expiring = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        Season lasting = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 2));
        Season withoutEconomy = ContractSeasons.startedWithoutEconomy();

        String signed = presenter.renew(expiring, FIRST_PLAYER);
        String alreadySigned = presenter.renew(expiring, FIRST_PLAYER);

        assertThat(signed).isEqualTo("Rinnovo firmato");
        assertThat(alreadySigned).isEqualTo("Il rinnovo è già stato firmato");
        assertThat(presenter.renew(lasting, FIRST_PLAYER)).isEqualTo("Il contratto non è in scadenza");
        assertThat(presenter.renew(withoutEconomy, FIRST_PLAYER)).isEqualTo("In questa lega i conti non sono aperti");
    }

    @Test
    void aSignatureRecordsTheRenewalOfTheDemandInTheSeason() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        Player player = userPlayer(season, FIRST_PLAYER);
        ContractDemand demand = demandOf(season, player);

        presenter.renew(season, FIRST_PLAYER);

        PlayerId id = season.league().idOf(ContractSeasons.USER, player.name());
        PlayerContract contract = season.economy().contracts().contractOf(id).orElseThrow();
        assertThat(contract.renewal()).contains(new AgreedRenewal(demand.requestThousands(), demand.years()));
        assertThat(contract.salaryThousands()).isEqualTo(SALARY);
    }

    @Test
    void anIndexOutsideTheRosterIsRefused() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.renew(season, 99));
    }

    @Test
    void missingSeasonsPlayersAndCollaboratorsAreRefused() {
        Season season = ContractSeasons.startedWithEconomy();
        Player player = userPlayer(season, FIRST_PLAYER);

        assertThatNullPointerException().isThrownBy(() -> presenter.viewOf(null, player));
        assertThatNullPointerException().isThrownBy(() -> presenter.viewOf(season, null));
        assertThatNullPointerException().isThrownBy(() -> presenter.contractMarkOf(null, player));
        assertThatNullPointerException().isThrownBy(() -> presenter.contractMarkOf(season, null));
        assertThatNullPointerException().isThrownBy(() -> ContractPresenter.standard(null));
    }

    @Test
    void theWarningNamesTheUserPlayersWhoseContractExpiresWithoutRenewal() {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveEveryUserPlayerALongContract(season);
        ContractSeasons.giveUserPlayerAContract(season, FIRST_PLAYER, new PlayerContract(SALARY, 1));
        String first = userPlayer(season, FIRST_PLAYER).name();
        String second = userPlayer(season, 1).name();

        String one = presenter.expiryWarningOf(season).orElseThrow();
        ContractSeasons.giveUserPlayerAContract(season, 1, new PlayerContract(SALARY, 1));
        String two = presenter.expiryWarningOf(season).orElseThrow();

        assertThat(one).startsWith(first + " ha il contratto in scadenza");
        assertThat(two).startsWith(first + ", " + second + " hanno il contratto in scadenza");
    }

    @Test
    void thereIsNoWarningWithoutExpiringContractsOrWithoutEconomy() {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveEveryUserPlayerALongContract(season);
        ContractSeasons.giveUserPlayerAContract(season, FIRST_PLAYER,
                new PlayerContract(SALARY, 1, new AgreedRenewal(500, 2)));

        assertThat(presenter.expiryWarningOf(season)).isEmpty();
        assertThat(presenter.expiryWarningOf(ContractSeasons.startedWithoutEconomy())).isEmpty();
    }

    private Season seasonWithContractOfFirstPlayer(PlayerContract contract) {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveUserPlayerAContract(season, FIRST_PLAYER, contract);
        return season;
    }

    private Season finishedSeasonWithContractOfFirstPlayer(PlayerContract contract) {
        Season season = ContractSeasons.finishedWithEconomy();
        ContractSeasons.giveUserPlayerAContract(season, FIRST_PLAYER, contract);
        return season;
    }

    private Season seasonWithContractOfRisingPlayer() {
        Season season = ContractSeasons.startedWithEconomy(leagueWithRisingAndVeteranPlayers());
        ContractSeasons.giveUserPlayerAContract(season, RISING_INDEX, new PlayerContract(SALARY, 1));
        return season;
    }

    private Season seasonWithContractOfVeteranPlayer() {
        Season season = ContractSeasons.startedWithEconomy(leagueWithRisingAndVeteranPlayers());
        ContractSeasons.giveUserPlayerAContract(season, VETERAN_INDEX, new PlayerContract(SALARY, 1));
        return season;
    }

    private League leagueWithRisingAndVeteranPlayers() {
        Player goalkeeper = new Player("Portiere", Role.GOALKEEPER, Player.DEFAULT_AGE, PLAIN);
        Player defender = new Player("Difensore", Role.DEFENDER, Player.DEFAULT_AGE, PLAIN);
        Player rising = new Player("Giovane", Role.FORWARD, 20, PLAIN, new DevelopmentTraits(90, 50));
        Player veteran = new Player("Vecchio", Role.MIDFIELDER, 36, PLAIN);
        List<Player> players = List.of(goalkeeper, defender, rising, veteran);
        return ContractSeasons.leagueWithUserPlayers(players);
    }

    private Player userPlayer(Season season, int index) {
        return ContractSeasons.userPlayer(season, index);
    }

    private ContractDemand demandOf(Season season, Player player) {
        PlayerId id = season.league().idOf(ContractSeasons.USER, player.name());
        PlayerContract contract = season.economy().contracts().contractOf(id).orElseThrow();
        int years = termRule.yearsFor(player);
        SeasonPodiums podiums = PodiumSelector.standard()
                .select(season.league(), season.tallies(), season.closedRoundCount());
        return calculator.demandFor(player, contract, years, podiums, id);
    }

    private DemandMotive motiveOf(ContractDemand demand, DemandReason reason) {
        return demand.motives().stream()
                .filter(motive -> motive.reason() == reason)
                .findFirst()
                .orElseThrow(() -> new AssertionError("the demand has no motive " + reason));
    }

    private static StarScale leagueScale() {
        LeagueProfile leagueProfile = LeagueProfile.defaults();
        return StarScaleDeriver.standard().derive(leagueProfile);
    }
}
