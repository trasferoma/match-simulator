package org.tasktelemetry.matchsimulator.league.economy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.ALPHA;
import static org.tasktelemetry.matchsimulator.league.economy.EconomySeasons.BRAVO;

import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.leaders.PodiumSelector;
import org.tasktelemetry.matchsimulator.league.leaders.SeasonPodiums;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;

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
        PlayerId signed = idOf(season, firstPlayerOf(season));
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
        PlayerId bravoId = season.league().idOf(BRAVO, ofBravo.name());
        assertThat(season.economy().contracts().contractOf(bravoId).orElseThrow().hasRenewal()).isFalse();
    }

    @Test
    void aNullSeasonIsRefused() {
        assertThatNullPointerException()
                .isThrownBy(() -> desk.renew(null, FIRST_PLAYER))
                .withMessageContaining("season must not be null");
    }

    @Test
    void anExpiringPlayerWithoutRenewalHasNoRefusal() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));

        Optional<RenewalOutcome> refusal = desk.refusalOf(season, FIRST_PLAYER);

        assertThat(refusal).isEmpty();
    }

    @Test
    void theRefusalOfAPlayerWithMoreThanOneYearLeftIsNotExpiring() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 2));

        Optional<RenewalOutcome> refusal = desk.refusalOf(season, FIRST_PLAYER);

        assertThat(refusal).contains(RenewalOutcome.NOT_EXPIRING);
    }

    @Test
    void theRefusalOfAPlayerAlreadyRenewedIsAlreadyRenewed() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        desk.renew(season, FIRST_PLAYER);

        Optional<RenewalOutcome> refusal = desk.refusalOf(season, FIRST_PLAYER);

        assertThat(refusal).contains(RenewalOutcome.ALREADY_RENEWED);
    }

    @Test
    void theRefusalOfAFinishedSeasonIsSeasonOver() {
        Season season = seasonWithFirstPlayerContract(6, new PlayerContract(LOW_SALARY, 1));

        Optional<RenewalOutcome> refusal = desk.refusalOf(season, FIRST_PLAYER);

        assertThat(refusal).contains(RenewalOutcome.SEASON_OVER);
    }

    @Test
    void theRefusalOfASeasonWithoutOpenEconomyOrWithoutUserTeamIsNoEconomy() {
        Season withoutEconomy = SeasonScript.of(EconomySeasons.twoSeries(ALPHA)).build();
        Season withoutUserTeam = SeasonScript.of(EconomySeasons.twoSeries(null)).buildWithEconomy();

        assertThat(desk.refusalOf(withoutEconomy, FIRST_PLAYER)).contains(RenewalOutcome.NO_ECONOMY);
        assertThat(desk.refusalOf(withoutUserTeam, FIRST_PLAYER)).contains(RenewalOutcome.NO_ECONOMY);
    }

    @Test
    void theRefusalChecksComeInTheOrderOfTheSignature() {
        Season withoutEconomy = SeasonScript.of(EconomySeasons.twoSeries(ALPHA)).build();
        int rosterSize = withoutEconomy.league().teamNamed(ALPHA).squad().players().size();

        Optional<RenewalOutcome> refusal = desk.refusalOf(withoutEconomy, rosterSize);

        assertThat(refusal).contains(RenewalOutcome.NO_ECONOMY);
    }

    @Test
    void theRefusalOfAnIndexOutsideTheRosterIsAnError() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        int rosterSize = season.league().teamNamed(ALPHA).squad().players().size();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> desk.refusalOf(season, rosterSize))
                .withMessageContaining("was " + rosterSize);
        assertThatIllegalArgumentException()
                .isThrownBy(() -> desk.refusalOf(season, -1))
                .withMessageContaining("was -1");
    }

    @Test
    void theRefusalDoesNotChangeTheEconomy() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 2));
        LeagueEconomy before = season.economy();

        desk.refusalOf(season, FIRST_PLAYER);

        assertThat(season.economy()).isEqualTo(before);
    }

    @Test
    void signingAtGivenTermsRecordsThemWithoutTouchingSalaryYearsOrBalance() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        Player player = firstPlayerOf(season);
        AgreedRenewal agreed = new AgreedRenewal(777, 3);
        int balanceBefore = season.economy().account(ALPHA).balanceThousands();

        RenewalOutcome outcome = desk.renewAt(season, FIRST_PLAYER, agreed);

        PlayerContract contract = contractOf(season, player);
        assertThat(outcome).isEqualTo(RenewalOutcome.SIGNED);
        assertThat(contract.renewal()).contains(agreed);
        assertThat(contract.salaryThousands()).isEqualTo(LOW_SALARY);
        assertThat(contract.yearsLeft()).isEqualTo(1);
        assertThat(season.economy().account(ALPHA).balanceThousands()).isEqualTo(balanceBefore);
    }

    @Test
    void signingAtGivenTermsChangesOnlyTheContractOfTheChosenPlayer() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        ContractBook before = season.economy().contracts();

        desk.renewAt(season, FIRST_PLAYER, new AgreedRenewal(777, 3));

        ContractBook after = season.economy().contracts();
        PlayerId signed = idOf(season, firstPlayerOf(season));
        before.entries().forEach((key, contract) -> {
            if (!key.equals(signed)) {
                assertThat(after.contractOf(key)).as(key.toString()).contains(contract);
            }
        });
    }

    @Test
    void signingAtGivenTermsIsRefusedLikeASignatureAndChangesNothing() {
        AgreedRenewal agreed = new AgreedRenewal(777, 3);
        Season notExpiring = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 2));
        Season alreadyRenewed = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        desk.renew(alreadyRenewed, FIRST_PLAYER);
        Season finished = seasonWithFirstPlayerContract(6, new PlayerContract(LOW_SALARY, 1));
        Season withoutEconomy = SeasonScript.of(EconomySeasons.twoSeries(ALPHA)).build();
        LeagueEconomy notExpiringBefore = notExpiring.economy();
        LeagueEconomy alreadyRenewedBefore = alreadyRenewed.economy();
        LeagueEconomy finishedBefore = finished.economy();

        assertThat(desk.renewAt(notExpiring, FIRST_PLAYER, agreed)).isEqualTo(RenewalOutcome.NOT_EXPIRING);
        assertThat(desk.renewAt(alreadyRenewed, FIRST_PLAYER, agreed)).isEqualTo(RenewalOutcome.ALREADY_RENEWED);
        assertThat(desk.renewAt(finished, FIRST_PLAYER, agreed)).isEqualTo(RenewalOutcome.SEASON_OVER);
        assertThat(desk.renewAt(withoutEconomy, FIRST_PLAYER, agreed)).isEqualTo(RenewalOutcome.NO_ECONOMY);
        assertThat(notExpiring.economy()).isEqualTo(notExpiringBefore);
        assertThat(alreadyRenewed.economy()).isEqualTo(alreadyRenewedBefore);
        assertThat(finished.economy()).isEqualTo(finishedBefore);
    }

    @Test
    void signingAtGivenTermsRefusesAnIndexOutsideTheRosterAndMissingArguments() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        AgreedRenewal agreed = new AgreedRenewal(777, 3);
        int rosterSize = season.league().teamNamed(ALPHA).squad().players().size();

        assertThatIllegalArgumentException()
                .isThrownBy(() -> desk.renewAt(season, rosterSize, agreed))
                .withMessageContaining("was " + rosterSize);
        assertThatNullPointerException()
                .isThrownBy(() -> desk.renewAt(season, FIRST_PLAYER, null))
                .withMessageContaining("agreed renewal must not be null");
        assertThatNullPointerException()
                .isThrownBy(() -> desk.renewAt(null, FIRST_PLAYER, agreed))
                .withMessageContaining("season must not be null");
    }

    @Test
    void thePodiumsOfTheSeasonAreTheOnesOfTheSelector() {
        Season season = seasonWithFirstPlayerContract(2, new PlayerContract(LOW_SALARY, 1));
        SeasonPodiums expected = PodiumSelector.standard()
                .select(season.league(), season.tallies(), season.closedRoundCount());

        SeasonPodiums podiums = desk.podiumsOf(season);

        assertThat(podiums).isEqualTo(expected);
    }

    @Test
    void theUserPlayerAtAnIndexIsOfTheRosterOfTheUserTeam() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));

        Player player = desk.userPlayerAt(season, FIRST_PLAYER);

        assertThat(player).isEqualTo(firstPlayerOf(season));
    }

    @Test
    void theContractOfAPlayerOfTheUserIsTheOneOfTheOpenEconomy() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        PlayerId id = idOf(season, firstPlayerOf(season));

        PlayerContract contract = desk.contractOf(season, id);

        assertThat(contract).isEqualTo(new PlayerContract(LOW_SALARY, 1));
    }

    @Test
    void theContractOfAPlayerWithoutOneIsAnInconsistencyOfTheEconomy() {
        Season season = seasonWithFirstPlayerContract(0, new PlayerContract(LOW_SALARY, 1));
        PlayerId unknown = PlayerId.of(season.league().nextPlayerId() + 1);

        assertThatThrownBy(() -> desk.contractOf(season, unknown))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("has no contract for");
    }

    private Season seasonWithFirstPlayerContract(int closedRounds, PlayerContract contract) {
        League league = EconomySeasons.twoSeries(ALPHA);
        SeasonScript script = SeasonScript.of(league);
        for (int round = 0; round < closedRounds; round++) {
            script.round();
        }
        Season season = script.buildWithEconomy();
        PlayerId id = idOf(season, firstPlayerOf(season));
        LeagueEconomy economy = season.economy();
        ContractBook book = economy.contracts().with(id, contract);
        season.recordEconomy(economy.withContracts(book));
        return season;
    }

    private Player firstPlayerOf(Season season) {
        return season.league().teamNamed(ALPHA).squad().players().get(FIRST_PLAYER);
    }

    private PlayerContract contractOf(Season season, Player player) {
        PlayerId id = idOf(season, player);
        return season.economy().contracts().contractOf(id).orElseThrow();
    }

    private PlayerId idOf(Season season, Player player) {
        return season.league().idOf(ALPHA, player.name());
    }

    private ContractDemand demandOf(Season season, Player player) {
        PlayerContract contract = contractOf(season, player);
        int years = termRule.yearsFor(player);
        SeasonPodiums podiums = PodiumSelector.standard()
                .select(season.league(), season.tallies(), season.closedRoundCount());
        return calculator.demandFor(player, contract, years, podiums, idOf(season, player));
    }
}
