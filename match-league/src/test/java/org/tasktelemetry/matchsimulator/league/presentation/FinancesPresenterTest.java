package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.management.ApprovalChange;
import org.tasktelemetry.matchsimulator.league.management.ApprovalReason;
import org.tasktelemetry.matchsimulator.league.management.ManagementApproval;
import org.tasktelemetry.matchsimulator.league.management.ManagementProfile;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class FinancesPresenterTest {

    private static final int SALARY = 100;
    private static final int PAYROLL_OF_FOUR = 400;
    private static final int LOW_THRESHOLD_OF_THAT_PAYROLL = 40;
    private static final List<FinancialMovement> NO_MOVEMENTS = List.of();

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final FinancesPresenter presenter = FinancesPresenter.standard(messages);

    @Test
    void theBalanceIsWrittenWithItsUnitAndASmallBalanceIsInTheBlack() {
        Season season = seasonWithBalance(850);

        FinancesView view = presenter.viewOf(season);

        assertThat(view.title()).isEqualTo("Conti");
        assertThat(view.balanceLine()).isEqualTo("Saldo: 850 mila");
        assertThat(view.bandLine()).isEqualTo("Conti in attivo");
    }

    @Test
    void aBalanceInMillionsIsWrittenWithACommaDecimal() {
        Season season = seasonWithBalance(12_400);

        FinancesView view = presenter.viewOf(season);

        assertThat(view.balanceLine()).isEqualTo("Saldo: 12,4 mln");
    }

    @Test
    void aBalanceBelowTheLowThresholdIsLowAndOneExactlyOnItIsStillHealthy() {
        Season below = seasonWithBalance(LOW_THRESHOLD_OF_THAT_PAYROLL - 1);
        Season exactly = seasonWithBalance(LOW_THRESHOLD_OF_THAT_PAYROLL);

        assertThat(presenter.viewOf(below).bandLine()).isEqualTo("Conti bassi");
        assertThat(presenter.viewOf(exactly).bandLine()).isEqualTo("Conti in attivo");
    }

    @Test
    void aNegativeBalanceIsInTheRedAndKeepsItsMinusAndUnit() {
        Season season = seasonWithBalance(-1_200);

        FinancesView view = presenter.viewOf(season);

        assertThat(view.balanceLine()).isEqualTo("Saldo: -1,2 mln");
        assertThat(view.bandLine()).isEqualTo("Conti in rosso");
    }

    @Test
    void theLowThresholdFollowsThePayrollOfTheTeam() {
        Season season = seasonWithBalance(LOW_THRESHOLD_OF_THAT_PAYROLL);
        ContractSeasons.giveEveryUserPlayerAContract(season, SALARY * 10, PlayerContract.MAX_YEARS);

        FinancesView view = presenter.viewOf(season);

        assertThat(view.bandLine()).isEqualTo("Conti bassi");
        assertThat(view.payrollLine()).isEqualTo("Monte stipendi: 4,0 mln l'anno");
    }

    @Test
    void thePayrollIsTheYearlySumOfTheCurrentSalariesOfTheUserTeam() {
        Season season = seasonWithBalance(850);

        FinancesView view = presenter.viewOf(season);

        assertThat(view.payrollLine()).isEqualTo("Monte stipendi: " + PAYROLL_OF_FOUR + " mila l'anno");
    }

    @Test
    void theExpiringContractsAreCounted() {
        Season none = seasonWithBalance(850);
        Season one = seasonWithBalance(850);
        ContractSeasons.giveUserPlayerAContract(one, 0, new PlayerContract(SALARY, PlayerContract.EXPIRING_YEARS));
        Season three = seasonWithBalance(850);
        for (int index = 0; index < 3; index++) {
            ContractSeasons.giveUserPlayerAContract(three, index,
                    new PlayerContract(SALARY, PlayerContract.EXPIRING_YEARS));
        }

        assertThat(presenter.viewOf(none).expiringLine()).isEqualTo("Nessun contratto in scadenza");
        assertThat(presenter.viewOf(one).expiringLine()).isEqualTo("Un contratto in scadenza");
        assertThat(presenter.viewOf(three).expiringLine()).isEqualTo("3 contratti in scadenza");
    }

    @Test
    void theExpiringContractsOfOtherTeamsAreNotCounted() {
        Season season = seasonWithBalance(850);

        FinancesView view = presenter.viewOf(season);

        assertThat(view.expiringLine()).isEqualTo("Nessun contratto in scadenza");
    }

    @Test
    void theLatestMovementsComeMostRecentFirstWithCauseAmountAndBalanceAfter() {
        Season season = seasonWithBalance(850);
        FinancialMovement budget = new FinancialMovement(MovementCause.OPENING_BUDGET, 1_000, 1_000, 0, List.of());
        FinancialMovement salaries = new FinancialMovement(MovementCause.SALARIES, -400, 600, 0, List.of());
        FinancialMovement revenue = new FinancialMovement(MovementCause.MATCH_REVENUE, 250, 850, 1,
                List.of("Verdi", "140"));
        ContractSeasons.setUserAccount(season, 850, List.of(budget, salaries, revenue));

        FinancesView view = presenter.viewOf(season);

        assertThat(view.movementsTitle()).isEqualTo("Ultimi movimenti");
        assertThat(view.movementLines()).containsExactly(
                new FinancesLineView("Incasso della partita in casa contro Verdi", "250 mila", "850 mila"),
                new FinancesLineView("Stipendi della stagione", "-400 mila", "600 mila"),
                new FinancesLineView("Budget iniziale", "1,0 mln", "1,0 mln"));
    }

    @Test
    void aStartedSeasonShowsTheOpeningBudgetAndTheSalariesOfTheUserTeam() {
        Season season = ContractSeasons.startedWithEconomy();

        FinancesView view = presenter.viewOf(season);

        assertThat(view.movementLines()).extracting(FinancesLineView::cause)
                .containsExactly("Stipendi della stagione", "Budget iniziale");
    }

    @Test
    void anAccountWithoutMovementsHasNoMovementLines() {
        Season season = seasonWithBalance(850);

        FinancesView view = presenter.viewOf(season);

        assertThat(view.movementLines()).isEmpty();
    }

    @Test
    void withoutAFinancesVariationTheManagementLineSaysThereIsNone() {
        Season season = seasonWithBalance(850);

        FinancesView view = presenter.viewOf(season);

        assertThat(view.managementLine()).isEqualTo("Dirigenza: nessuna variazione dovuta ai conti");
    }

    @Test
    void theManagementLineGivesTheReasonOfTheLatestFinancesVariation() {
        Season season = seasonWithBalance(850);
        ApprovalChange low = new ApprovalChange(ApprovalReason.FINANCES_LOW, -30, List.of("30", "40"));
        ApprovalChange negative = new ApprovalChange(ApprovalReason.FINANCES_NEGATIVE, -80, List.of("-20"));
        ApprovalChange other = new ApprovalChange(ApprovalReason.MATCH_DRAWN, 10, List.of());
        recordChanges(season, List.of(List.of(low), List.of(negative), List.of(other)));

        FinancesView view = presenter.viewOf(season);

        assertThat(view.managementLine()).isEqualTo("Dirigenza: Conti in rosso: saldo di -20 mila");
    }

    @Test
    void aFinancesVariationOlderThanTheOtherReasonsIsStillTheLatestDueToTheFinances() {
        Season season = seasonWithBalance(850);
        ApprovalChange low = new ApprovalChange(ApprovalReason.FINANCES_LOW, -30, List.of("30", "40"));
        ApprovalChange other = new ApprovalChange(ApprovalReason.MATCH_DRAWN, 10, List.of());
        recordChanges(season, List.of(List.of(low), List.of(other)));

        FinancesView view = presenter.viewOf(season);

        assertThat(view.managementLine()).isEqualTo("Dirigenza: Conti bassi: saldo di 30 mila, soglia di 40 mila");
    }

    @Test
    void aFinancesVariationOfTheLastClosingIsFoundBeforeItReachesTheRecentOnes() {
        Season season = seasonWithBalance(850);
        ApprovalChange low = new ApprovalChange(ApprovalReason.FINANCES_LOW, -30, List.of("30", "40"));
        recordChanges(season, List.of(List.of(low)));

        FinancesView view = presenter.viewOf(season);

        assertThat(view.managementLine()).isEqualTo("Dirigenza: Conti bassi: saldo di 30 mila, soglia di 40 mila");
    }

    @Test
    void aSeasonWithoutAnOpenEconomyIsRefused() {
        Season season = ContractSeasons.startedWithoutEconomy();

        assertThatIllegalStateException()
                .isThrownBy(() -> presenter.viewOf(season))
                .withMessageContaining("the season has no open economy");
    }

    @Test
    void missingCollaboratorsAndSeasonsAreRefused() {
        ManagementProfile profile = ManagementProfile.defaults();

        assertThatNullPointerException().isThrownBy(() -> presenter.viewOf(null));
        assertThatNullPointerException().isThrownBy(() -> new FinancesPresenter(null, profile.financesImpact()));
        assertThatNullPointerException().isThrownBy(() -> new FinancesPresenter(messages, null));
    }

    private Season seasonWithBalance(int balanceThousands) {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveEveryUserPlayerAContract(season, SALARY, PlayerContract.MAX_YEARS);
        ContractSeasons.setUserAccount(season, balanceThousands, NO_MOVEMENTS);
        return season;
    }

    private void recordChanges(Season season, List<List<ApprovalChange>> closings) {
        ManagementProfile profile = ManagementProfile.defaults();
        ManagementApproval approval = season.managementApproval();
        for (List<ApprovalChange> closing : closings) {
            approval = approval.applying(closing, profile);
        }
        season.recordManagementApproval(approval);
    }
}
