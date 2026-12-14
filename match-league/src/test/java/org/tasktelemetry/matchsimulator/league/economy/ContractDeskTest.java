package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.BRAVO;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.league.rating.PlayerKey;

class ContractDeskTest {

    private static final EconomyProfile PROFILE = FirstSeasonEconomies.PROFILE;
    private static final int FIRST_PLAYER = 0;
    private static final int LOW_SALARY = 50;
    private static final int LAST_ROUND_BUT_ONE = 5;

    private final PlayerValuer valuer = FirstSeasonEconomies.valuer();
    private final PreferredTermRule termRule = PreferredTermRule.of(PROFILE.term(), valuer);
    private final RenewalDemandCalculator calculator = RenewalDemandCalculator.of(PROFILE.demand(), valuer);
    private final ContractDesk desk = ContractDesk.of(calculator, termRule, PodiumSelector.standard());

    @Test
    void signingAnExpiringPlayerRecordsTheRequestWithoutTouchingSalaryYearsOrBalance() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        Player player = firstPlayerOf(season);
        ContractDemand demand = demandOf(season, player);
        int balanceBefore = season.economy().account(ALPHA).balanceThousands();

        RenewalOutcome outcome = desk.renew(season, FIRST_PLAYER);

        PlayerContract contract = contractOf(season, player);
        assertThat(outcome).isEqualTo(RenewalOutcome.SIGNED);
        assertThat(demand.requestThousands()).isGreaterThan(LOW_SALARY);
        assertThat(contract.renewal()).contains(new AgreedRenewal(demand.requestThousands(), demand.years()));
        assertThat(contract.salaryThousands()).isEqualTo(LOW_SALARY);
        assertThat(contract.yearsLeft()).isEqualTo(1);
        assertThat(season.economy().account(ALPHA).balanceThousands()).isEqualTo(balanceBefore);
    }

    @Test
    void theRenewalYearsAreThePreferredOnesOfThePlayer() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        Player player = firstPlayerOf(season);

        desk.renew(season, FIRST_PLAYER);

        AgreedRenewal renewal = contractOf(season, player).renewal().orElseThrow();
        assertThat(renewal.years()).isEqualTo(termRule.yearsFor(player));
    }

    @Test
    void onlyTheContractOfTheChosenPlayerChanges() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        ContractBook before = season.economy().contracts();

        desk.renew(season, FIRST_PLAYER);

        ContractBook after = season.economy().contracts();
        PlayerKey signed = new PlayerKey(ALPHA, firstPlayerOf(season).name());
        before.entries().forEach((key, contract) -> {
            if (!key.equals(signed)) {
                assertThat(after.contractOf(key)).as(key.toString()).contains(contract);
            }
        });
    }

    @Test
    void aSecondSignatureForTheSamePlayerIsAlreadyRenewedAndChangesNothing() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        desk.renew(season, FIRST_PLAYER);
        LeagueEconomy afterTheFirst = season.economy();

        RenewalOutcome outcome = desk.renew(season, FIRST_PLAYER);

        assertThat(outcome).isEqualTo(RenewalOutcome.ALREADY_RENEWED);
        assertThat(season.economy()).isEqualTo(afterTheFirst);
    }

    @Test
    void aPlayerWithMoreThanOneYearLeftIsNotExpiring() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 2));
        LeagueEconomy before = season.economy();

        RenewalOutcome outcome = desk.renew(season, FIRST_PLAYER);

        assertThat(outcome).isEqualTo(RenewalOutcome.NOT_EXPIRING);
        assertThat(season.economy()).isEqualTo(before);
    }

    @Test
    void aFinishedSeasonCannotBeSigned() {
        Season season = seasonWithFirstPlayerContract(6, new PlayerContract(LOW_SALARY, 1));
        LeagueEconomy before = season.economy();

        RenewalOutcome outcome = desk.renew(season, FIRST_PLAYER);

        assertThat(season.isOver()).isTrue();
        assertThat(outcome).isEqualTo(RenewalOutcome.SEASON_OVER);
        assertThat(season.economy()).isEqualTo(before);
    }

    @Test
    void theSignatureIsStillOpenAfterTheLastButOneRound() {
        Season season = seasonWithFirstPlayerContract(LAST_ROUND_BUT_ONE, new PlayerContract(LOW_SALARY, 1));

        RenewalOutcome outcome = desk.renew(season, FIRST_PLAYER);

        assertThat(season.isOver()).isFalse();
        assertThat(outcome).isEqualTo(RenewalOutcome.SIGNED);
    }

    @Test
    void aSeasonWithoutEconomyHasNothingToSign() {
        League league = EconomySeasons.twoSeries(ALPHA);
        Season season = SeasonScript.of(league).build();

        RenewalOutcome outcome = desk.renew(season, FIRST_PLAYER);

        assertThat(outcome).isEqualTo(RenewalOutcome.NO_ECONOMY);
        assertThat(season.economy().isOpen()).isFalse();
    }

    @Test
    void aLeagueWithoutTheUserTeamHasNothingToSign() {
        League league = EconomySeasons.twoSeries(null);
        Season season = SeasonScript.of(league).buildWithEconomy();

        RenewalOutcome outcome = desk.renew(season, FIRST_PLAYER);

        assertThat(season.economy().isOpen()).isTrue();
        assertThat(outcome).isEqualTo(RenewalOutcome.NO_ECONOMY);
    }

    @Test
    void anIndexOutsideTheRosterOfTheUserIsRefused() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        int rosterSize = season.league().teamNamed(ALPHA).squad().players().size();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> desk.renew(season, rosterSize))
                .withMessageContaining("player index must be between 0 and " + (rosterSize - 1))
                .withMessageContaining("was " + rosterSize);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> desk.renew(season, -1))
                .withMessageContaining("was -1");
    }

    @Test
    void theRosterOfAnotherTeamIsNeverReachedThroughTheIndex() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        Player ofTheUser = firstPlayerOf(season);
        Player ofBravo = season.league().teamNamed(BRAVO).squad().players().getFirst();

        desk.renew(season, FIRST_PLAYER);

        assertThat(contractOf(season, ofTheUser).hasRenewal()).isTrue();
        PlayerKey bravoKey = new PlayerKey(BRAVO, ofBravo.name());
        assertThat(season.economy().contracts().contractOf(bravoKey).orElseThrow().hasRenewal()).isFalse();
    }

    @Test
    void aNullSeasonIsRefused() {
        assertThatNullPointerException()
                .isThrownBy(() -> desk.renew(null, FIRST_PLAYER))
                .withMessageContaining("season must not be null");
    }

    private Season seasonWithFirstPlayerContract(int closedRounds, PlayerContract contract) {
        League league = EconomySeasons.twoSeries(ALPHA);
        SeasonScript script = SeasonScript.of(league);
        for (int round = 0; round < closedRounds; round++) {
            script.round();
        }
        Season season = script.buildWithEconomy();
        PlayerKey key = new PlayerKey(ALPHA, firstPlayerOf(season).name());
        LeagueEconomy economy = season.economy();
        ContractBook book = economy.contracts().with(key, contract);
        season.recordEconomy(economy.withContracts(book));
        return season;
    }

    private Player firstPlayerOf(Season season) {
        return season.league().teamNamed(ALPHA).squad().players().get(FIRST_PLAYER);
    }

    private PlayerContract contractOf(Season season, Player player) {
        PlayerKey key = new PlayerKey(ALPHA, player.name());
        return season.economy().contracts().contractOf(key).orElseThrow();
    }

    private ContractDemand demandOf(Season season, Player player) {
        PlayerContract contract = contractOf(season, player);
        int years = termRule.yearsFor(player);
        SeasonPodiums podiums = PodiumSelector.standard()
                .select(season.league(), season.tallies(), season.closedRoundCount());
        return calculator.demandFor(player, contract, years, podiums, ALPHA);
    }
}
