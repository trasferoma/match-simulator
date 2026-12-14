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
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class ContractPresenterTest {

    private static final int SALARY = 420;
    private static final int RISING_INDEX = 2;
    private static final int VETERAN_INDEX = 3;
    private static final PlayerAttributes PLAIN = new PlayerAttributes(50, 50, 50, 50, 50, 50, 50, 50, 50);

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final MoneyFormatter money = new MoneyFormatter(messages);
    private final ContractPresenter presenter = ContractPresenter.standard(messages);
    private final EconomyProfile profile = EconomyProfile.defaults();
    private final PlayerValuer valuer = PlayerValuer.of(profile.value(), leagueScale());
    private final PreferredTermRule termRule = PreferredTermRule.of(profile.term(), valuer);
    private final RenewalDemandCalculator calculator = RenewalDemandCalculator.of(profile.demand(), valuer);

    @Test
    void aContractWithManyYearsLeftShowsOnlyTheContractLine() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 2));

        ContractView view = presenter.viewOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(view.contractLine()).isEqualTo("420 mila l'anno, ancora 2 anni");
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

        assertThat(view.contractLine()).isEqualTo("1,3 mln l'anno, ancora 3 anni");
    }

    @Test
    void anExpiringContractTellsItIsLastingOneMoreYearAndShowsTheDemandOfThePlayer() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        Player player = userPlayer(season, FIRST_PLAYER);
        ContractDemand demand = demandOf(season, player);

        ContractView view = presenter.viewOf(season, player);

        assertThat(view.contractLine()).isEqualTo("420 mila l'anno, ancora 1 anno");
        assertThat(view.expiryLine()).isEqualTo("Contratto in scadenza a fine stagione");
        assertThat(view.demandLine()).isEqualTo("Chiede " + money.format(demand.requestThousands()) + " l'anno");
        assertThat(view.renewalOffered()).isTrue();
        assertThat(view.renewalLabel()).isEqualTo("Firma il rinnovo");
    }

    @Test
    void thePreferredYearsAreThoseOfThePreferredTermRule() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        Player player = userPlayer(season, FIRST_PLAYER);
        int years = termRule.yearsFor(player);

        ContractView view = presenter.viewOf(season, player);

        String expected = years == 1
                ? "Preferisce un contratto di 1 anno"
                : "Preferisce un contratto di " + years + " anni";
        assertThat(view.yearsLine()).isEqualTo(expected);
    }

    @Test
    void theMinimumOfThePlayerIsNeverShown() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        Player player = userPlayer(season, FIRST_PLAYER);
        ContractDemand demand = demandOf(season, player);
        String minimumText = money.format(demand.minimumThousands());
        String requestText = money.format(demand.requestThousands());

        ContractView view = presenter.viewOf(season, player);

        List<String> shownTexts = new java.util.ArrayList<>(view.motiveLines());
        shownTexts.add(view.contractLine());
        shownTexts.add(view.expiryLine());
        shownTexts.add(view.demandLine());
        shownTexts.add(view.yearsLine());
        shownTexts.add(view.renewalLabel());
        assertThat(minimumText).isNotEqualTo(requestText);
        assertThat(shownTexts).noneMatch(text -> text.contains(minimumText));
    }

    @Test
    void aRisingTalentGivesItsMotiveWithTheSignedPercent() {
        Season season = seasonWithContractOfRisingPlayer();
        Player rising = userPlayer(season, RISING_INDEX);
        DemandMotive motive = motiveOf(demandOf(season, rising), DemandReason.RISING_TALENT);

        ContractView view = presenter.viewOf(season, rising);

        assertThat(motive.percent()).isPositive();
        assertThat(view.motiveLines()).contains("Giovane promessa +" + motive.percent() + "%");
    }

    @Test
    void aNegativeMotiveIsWrittenWithItsMinusAndTheMagnitudeOnce() {
        Season season = seasonWithContractOfVeteranPlayer();
        Player veteran = userPlayer(season, VETERAN_INDEX);
        DemandMotive motive = motiveOf(demandOf(season, veteran), DemandReason.VETERAN_CALM);

        ContractView view = presenter.viewOf(season, veteran);

        assertThat(motive.percent()).isNegative();
        assertThat(view.motiveLines()).contains("Fine carriera -" + Math.abs(motive.percent()) + "%");
    }

    @Test
    void aPlayerWithoutMotivesHasNoMotiveLines() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        Player player = userPlayer(season, FIRST_PLAYER);

        ContractView view = presenter.viewOf(season, player);

        assertThat(demandOf(season, player).motives()).isEmpty();
        assertThat(view.motiveLines()).isEmpty();
    }

    @Test
    void anAgreedRenewalIsToldInsteadOfTheDemandAndIsNotOfferedAgain() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        ContractSeasons.giveUserPlayerAContract(season, FIRST_PLAYER,
                new PlayerContract(SALARY, 1, new AgreedRenewal(500, 3)));

        ContractView view = presenter.viewOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(view.expiryLine()).isEqualTo("Rinnovo firmato: 500 mila l'anno per 3 anni dalla prossima stagione");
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

        assertThat(view.expiryLine()).isEqualTo("Rinnovo firmato: 500 mila l'anno per 1 anno dalla prossima stagione");
    }

    @Test
    void whenTheSeasonIsOverTheContractsAreClosedAndNoRenewalIsOffered() {
        Season season = finishedSeasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));

        ContractView view = presenter.viewOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(season.isOver()).isTrue();
        assertThat(view.expiryLine()).isEqualTo("Stagione finita: i contratti si sono chiusi");
        assertThat(view.demandLine()).isEmpty();
        assertThat(view.renewalOffered()).isFalse();
        assertThat(view.renewalLabel()).isEmpty();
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
    void theMarkStaysOnAnExpiringPlayerWithAnAgreedRenewal() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        ContractSeasons.giveUserPlayerAContract(season, FIRST_PLAYER,
                new PlayerContract(SALARY, 1, new AgreedRenewal(500, 2)));

        String mark = presenter.contractMarkOf(season, userPlayer(season, FIRST_PLAYER));

        assertThat(mark).isEqualTo("C");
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
        Season over = finishedSeasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        Season withoutEconomy = ContractSeasons.startedWithoutEconomy();

        String signed = presenter.renew(expiring, FIRST_PLAYER);
        String alreadySigned = presenter.renew(expiring, FIRST_PLAYER);

        assertThat(signed).isEqualTo("Rinnovo firmato");
        assertThat(alreadySigned).isEqualTo("Il rinnovo è già stato firmato");
        assertThat(presenter.renew(lasting, FIRST_PLAYER)).isEqualTo("Il contratto non è in scadenza");
        assertThat(presenter.renew(over, FIRST_PLAYER)).isEqualTo("La stagione è finita: i contratti si sono chiusi");
        assertThat(presenter.renew(withoutEconomy, FIRST_PLAYER)).isEqualTo("In questa lega i conti non sono aperti");
    }

    @Test
    void aSignatureRecordsTheRenewalOfTheDemandInTheSeason() {
        Season season = seasonWithContractOfFirstPlayer(new PlayerContract(SALARY, 1));
        Player player = userPlayer(season, FIRST_PLAYER);
        ContractDemand demand = demandOf(season, player);

        presenter.renew(season, FIRST_PLAYER);

        PlayerKey key = new PlayerKey(ContractSeasons.USER, player.name());
        PlayerContract contract = season.economy().contracts().contractOf(key).orElseThrow();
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
        PlayerKey key = new PlayerKey(ContractSeasons.USER, player.name());
        PlayerContract contract = season.economy().contracts().contractOf(key).orElseThrow();
        int years = termRule.yearsFor(player);
        SeasonPodiums podiums = PodiumSelector.standard()
                .select(season.league(), season.tallies(), season.closedRoundCount());
        return calculator.demandFor(player, contract, years, podiums, ContractSeasons.USER);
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
