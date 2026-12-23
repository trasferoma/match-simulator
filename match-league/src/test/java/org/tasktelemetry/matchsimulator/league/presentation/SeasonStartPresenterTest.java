package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.tasktelemetry.matchsimulator.dugout.RoleWording;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.dugout.StarScale;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.league.CupSeasons;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.academy.AcademyIntakes;
import org.tasktelemetry.matchsimulator.league.economy.ClubSize;
import org.tasktelemetry.matchsimulator.league.economy.ClubSizeTrack;
import org.tasktelemetry.matchsimulator.league.economy.FinancialMovement;
import org.tasktelemetry.matchsimulator.league.economy.MovementCause;
import org.tasktelemetry.matchsimulator.league.economy.PlayerContract;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSeasonOutcome;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeChangeReason;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeReview;
import org.tasktelemetry.matchsimulator.league.economy.clubsize.ClubSizeVerdict;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.model.League;
import org.tasktelemetry.matchsimulator.league.model.LeagueGroup;
import org.tasktelemetry.matchsimulator.league.model.Season;
import org.tasktelemetry.matchsimulator.message.UserMessages;

class SeasonStartPresenterTest {

    private static final String USER = ContractSeasons.USER;
    private static final String OTHER = ContractSeasons.OTHER;
    private static final String NO_USER_TEAM = null;
    private static final RosterEvolution NO_ROSTER_EVOLUTION = null;
    private static final List<Transfer> NO_SALES = List.of();
    private static final int ACADEMY_YEARS = 2;
    private static final int ENTRY_SALARY = 50;
    private static final int SALARY_OF_THE_ROSTER_PLAYERS = 2_450;
    private static final int PAYROLL_OF_THE_ROSTER = 4 * SALARY_OF_THE_ROSTER_PLAYERS;
    private static final int PREVIOUS_BALANCE = 4_200;
    private static final int SERIES_SHARE = 13_900;
    private static final int SALE_PRICE = 300;
    private static final int SALARIES = -PAYROLL_OF_THE_ROSTER;
    private static final int BALANCE_AFTER_THE_SHARE = PREVIOUS_BALANCE + SERIES_SHARE;
    private static final int BALANCE_AFTER_THE_SALE = BALANCE_AFTER_THE_SHARE + SALE_PRICE;
    private static final int STARTING_BALANCE = BALANCE_AFTER_THE_SALE + SALARIES;
    private static final int BALANCE_BEFORE_THE_LAST_CLOSING = 1_000;

    private final UserMessages messages = LeaguePresenter.italianMessages();
    private final ManagementPresenter management = ManagementPresenter.standard(messages);
    private final ArrivedLineMapper arrivedLineMapper = arrivedLineMapper();
    private final SeasonStartPresenter presenter = SeasonStartPresenter.standard(messages, arrivedLineMapper,
            management);

    @Test
    void theViewIsThereWithoutAcademyIntakesAndSaysThatNobodyArrived() {
        Season season = seasonWithAccountEndingAt(STARTING_BALANCE);
        AcademyIntakes intakesOfAnotherTeam = intakesOf(OTHER, ContractSeasons.userPlayer(season, 0));

        SeasonStartView view = presenter.viewOf(evolutionOf(season, intakesOfAnotherTeam)).orElseThrow();

        assertThat(view.title()).isEqualTo("Inizio della stagione 1");
        assertThat(view.academyTitle()).isEqualTo("Dal vivaio");
        assertThat(view.academySummary()).isEqualTo("Dal vivaio quest'anno non è arrivato nessuno");
        assertThat(view.academyLines()).isEmpty();
    }

    @Test
    void withoutTheEconomyOnlyTheMoneySectionIsMissing() {
        Season season = ContractSeasons.startedWithoutEconomy();

        SeasonStartView view = presenter.viewOf(evolutionOf(season, AcademyIntakes.none())).orElseThrow();

        assertThat(view.money()).isEmpty();
        assertThat(view.academySummary()).isEqualTo("Dal vivaio quest'anno non è arrivato nessuno");
        assertThat(view.objectiveLine()).isEqualTo(management.viewOf(season).objectiveLine());
    }

    @Test
    void withoutTheUserTeamThereIsNoView() {
        LeagueGroup group = TestSquads.groupOfFour("A", 1, USER, OTHER, "Blu", "Gialli");
        League leagueWithoutUser = new League(2026L, List.of(group), NO_USER_TEAM);
        Season season = Season.started(leagueWithoutUser);

        Optional<SeasonStartView> view = presenter.viewOf(evolutionOf(season, AcademyIntakes.none()));

        assertThat(view).isEmpty();
    }

    @Test
    void anAdmittedPlayerIsDescribedAsAnArrivalWithHisContractAndNoTransferFee() {
        Season season = seasonWithAccountEndingAt(STARTING_BALANCE);
        Player admitted = admittedPlayer(season, 0);
        AcademyIntakes intakes = intakesOf(USER, admitted);

        SeasonStartView view = presenter.viewOf(evolutionOf(season, intakes)).orElseThrow();

        assertThat(view.academySummary())
                .isEqualTo("Dal vivaio è entrato un giocatore, senza costo di cartellino");
        assertThat(view.academyLines()).containsExactly(academyLineOf(admitted));
        assertThat(view.academyLines().getFirst().contractText())
                .isEqualTo("Contratto di 2 anni a 50K l'anno, nessun costo di cartellino");
    }

    @Test
    void twoAdmittedPlayersAreTwoLinesInTheOrderOfTheIntake() {
        Season season = seasonWithAccountEndingAt(STARTING_BALANCE);
        Player first = admittedPlayer(season, 0);
        Player second = admittedPlayer(season, 1);
        AcademyIntakes intakes = intakesOf(USER, first, second);

        SeasonStartView view = presenter.viewOf(evolutionOf(season, intakes)).orElseThrow();

        assertThat(view.academySummary())
                .isEqualTo("Dal vivaio sono entrati 2 giocatori, senza costo di cartellino");
        assertThat(view.academyLines()).containsExactly(academyLineOf(first), academyLineOf(second));
    }

    @Test
    void theMoneyChainGoesFromThePreviousBalanceThroughTheSeriesShareToTheStartingBalance() {
        Season season = seasonWithMovements(movementsOfTheMoneyChain());

        SeasonStartView.MoneyBlock money = presenter.viewOf(evolutionOf(season, AcademyIntakes.none()))
                .orElseThrow()
                .money()
                .orElseThrow();

        assertThat(money.title()).isEqualTo("I conti");
        assertThat(money.previousBalanceLine()).isEqualTo("Cassa a fine stagione scorsa: 4,2 mln");
        assertThat(money.lines()).containsExactly(
                new SeasonStartView.MoneyLine("Quota della Serie A aggiunta alla cassa per affrontare la stagione", "13,9 mln", "18,1 mln",
                        true),
                new SeasonStartView.MoneyLine("Cessione di Bianchi a Verdi", "300 mila", "18,4 mln", false),
                new SeasonStartView.MoneyLine("Stipendi della stagione", "-9,8 mln", "8,6 mln", false));
        assertThat(money.startingBalanceLine()).isEqualTo("Cassa di partenza: 8,6 mln");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
        "UNEXPECTED_PROMOTION|SMALL|MEDIUM|La dirigenza, colpita da una promozione arrivata oltre ogni attesa,"
                + " fa crescere il club: da questa stagione è un club medio, con quota della serie e"
                + " incassi più alti.",
        "FAR_ABOVE_EXPECTATIONS|MEDIUM|LARGE|La dirigenza, soddisfatta di una stagione molto sopra le attese,"
                + " fa crescere il club: da questa stagione è un club grande, con quota della serie e"
                + " incassi più alti.",
        "FAR_BELOW_EXPECTATIONS|MEDIUM|SMALL|Dopo due stagioni molto sotto le attese la dirigenza ridimensiona il"
                + " club: da questa stagione è un club piccolo, con quota della serie e incassi più bassi.",
        "LONG_STAY_IN_LOWEST_SERIES|LARGE|MEDIUM|Dopo troppe stagioni nella serie più bassa la dirigenza"
                + " ridimensiona il club: da questa stagione è un club medio, con quota della serie e incassi più"
                + " bassi."})
    void aChangeOfTheUserClubIsAnnouncedInTheDedicatedFieldAndNotAmongTheMovements(
            ClubSizeChangeReason reason, ClubSize previousSize, ClubSize size, String expectedText) {
        Season season = seasonWithMovements(movementsOfTheMoneyChain());
        ClubSizeVerdict verdict = verdictOf(previousSize, size, reason);
        ClubSizeReview review = reviewOf(USER, verdict);
        ClubSizeReview noReview = ClubSizeReview.none();
        SeasonEvolution announcedEvolution = evolutionOf(season, review);
        SeasonEvolution plainEvolution = evolutionOf(season, noReview);

        SeasonStartView.MoneyBlock announced = moneyOf(announcedEvolution);
        SeasonStartView.MoneyBlock plain = moneyOf(plainEvolution);

        assertThat(announced.clubSizeLine()).isEqualTo(expectedText);
        assertThat(announced.hasClubSizeLine()).isTrue();
        assertThat(announced.lines()).isEqualTo(plain.lines());
        assertThat(announced.previousBalanceLine()).isEqualTo(plain.previousBalanceLine());
        assertThat(announced.startingBalanceLine()).isEqualTo(plain.startingBalanceLine());
    }

    @Test
    void withoutAChangeOfTheUserClubThereIsNoAnnouncementEvenIfAnotherClubChanges() {
        Season season = seasonWithMovements(movementsOfTheMoneyChain());
        ClubSizeVerdict otherChange = verdictOf(ClubSize.MEDIUM, ClubSize.LARGE,
                ClubSizeChangeReason.FAR_ABOVE_EXPECTATIONS);
        ClubSizeVerdict userStays = verdictOf(ClubSize.MEDIUM, ClubSize.MEDIUM, ClubSizeChangeReason.UNCHANGED);
        Map<String, ClubSizeVerdict> verdicts = Map.of(OTHER, otherChange, USER, userStays);
        ClubSizeReview review = new ClubSizeReview(verdicts);
        SeasonEvolution evolution = evolutionOf(season, review);

        SeasonStartView.MoneyBlock money = moneyOf(evolution);

        assertThat(money.clubSizeLine()).isEmpty();
        assertThat(money.hasClubSizeLine()).isFalse();
    }

    @Test
    void theExpectationsAreTheLinesOfTheManagementMenuWithoutACupObjective() {
        Season season = new Season(ContractSeasons.league());

        SeasonStartView view = presenter.viewOf(evolutionOf(season, AcademyIntakes.none())).orElseThrow();

        ManagementView menu = management.viewOf(season);
        assertThat(view.expectationsTitle()).isEqualTo("Le aspettative della dirigenza");
        assertThat(view.objectiveLine()).isEqualTo(menu.objectiveLine());
        assertThat(view.objectiveStatusLine()).isEqualTo(menu.objectiveStatusLine());
        assertThat(view.cupObjectiveLine()).isEqualTo(menu.cupObjectiveLine()).isEmpty();
    }

    @Test
    void theExpectationsAreTheLinesOfTheManagementMenuWithACupObjective() {
        League league = CupSeasons.twoSeriesLeague("a2");
        Season season = CupSeasons.firstTurnWaitingInTwoSeries(league);

        SeasonStartView view = presenter.viewOf(evolutionOf(season, AcademyIntakes.none())).orElseThrow();

        ManagementView menu = management.viewOf(season);
        assertThat(view.objectiveLine()).isEqualTo(menu.objectiveLine());
        assertThat(view.objectiveStatusLine()).isEqualTo(menu.objectiveStatusLine());
        assertThat(view.cupObjectiveLine()).isEqualTo(menu.cupObjectiveLine()).isNotEmpty();
    }

    @Test
    void anOpenEconomyWithoutTheSeriesShareIsAProgrammingError() {
        Season season = ContractSeasons.startedWithEconomy();
        SeasonEvolution evolution = evolutionOf(season, AcademyIntakes.none());

        assertThatIllegalStateException()
                .isThrownBy(() -> presenter.viewOf(evolution))
                .withMessageContaining("SERIES_SHARE");
    }

    @Test
    void aNullEvolutionIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> presenter.viewOf(null));
    }

    private ArrivedLineMapper arrivedLineMapper() {
        UserMessages liveMessages = UserMessages.italian();
        RoleWording roleWording = new RoleWording(liveMessages);
        StarScale scale = StarScaleDeriver.standard().derive(LeagueProfile.defaults());
        StarRater stars = new StarRater(scale);
        TraitWording traitWording = new TraitWording(messages, TraitLevelProfile.defaults());
        return new ArrivedLineMapper(messages, roleWording, stars, traitWording);
    }

    private SeasonEvolution evolutionOf(Season season, AcademyIntakes intakes) {
        return new SeasonEvolution(season, NO_ROSTER_EVOLUTION, NO_SALES, intakes);
    }

    private SeasonEvolution evolutionOf(Season season, ClubSizeReview review) {
        AcademyIntakes noIntakes = AcademyIntakes.none();
        return new SeasonEvolution(season, NO_ROSTER_EVOLUTION, NO_SALES, noIntakes, review);
    }

    private SeasonStartView.MoneyBlock moneyOf(SeasonEvolution evolution) {
        return presenter.viewOf(evolution)
                .orElseThrow()
                .money()
                .orElseThrow();
    }

    private ClubSizeReview reviewOf(String teamName, ClubSizeVerdict verdict) {
        Map<String, ClubSizeVerdict> verdicts = Map.of(teamName, verdict);
        return new ClubSizeReview(verdicts);
    }

    private ClubSizeVerdict verdictOf(ClubSize previousSize, ClubSize size, ClubSizeChangeReason reason) {
        ClubSizeTrack noTrack = ClubSizeTrack.none();
        ClubSeasonOutcome outcome = new ClubSeasonOutcome(5, 5, 2, false, false);
        return new ClubSizeVerdict(previousSize, size, reason, noTrack, outcome);
    }

    private AcademyIntakes intakesOf(String teamName, Player... players) {
        return new AcademyIntakes(Map.of(teamName, List.of(players)));
    }

    private Player admittedPlayer(Season season, int index) {
        PlayerContract entryContract = new PlayerContract(ENTRY_SALARY, ACADEMY_YEARS);
        ContractSeasons.giveUserPlayerAContract(season, index, entryContract);
        return ContractSeasons.userPlayer(season, index);
    }

    private SeasonStartView.AcademyLine academyLineOf(Player player) {
        SeasonEvolutionView.ArrivedLine arrived = arrivedLineMapper.lineOf(player);
        String contractText = "Contratto di 2 anni a 50K l'anno, nessun costo di cartellino";
        return new SeasonStartView.AcademyLine(arrived, contractText);
    }

    private Season seasonWithAccountEndingAt(int startingBalance) {
        int balanceAfterTheShare = BALANCE_BEFORE_THE_LAST_CLOSING + SERIES_SHARE;
        int salaries = startingBalance - balanceAfterTheShare;
        FinancialMovement share = movement(MovementCause.SERIES_SHARE, SERIES_SHARE, balanceAfterTheShare);
        FinancialMovement salariesMovement = movement(MovementCause.SALARIES, salaries, startingBalance);
        return seasonWithMovements(List.of(share, salariesMovement));
    }

    private List<FinancialMovement> movementsOfTheMoneyChain() {
        FinancialMovement lastClosing = new FinancialMovement(MovementCause.MATCH_REVENUE, 200, PREVIOUS_BALANCE, 1,
                List.of("Verdi", "140"));
        FinancialMovement share = movement(MovementCause.SERIES_SHARE, SERIES_SHARE, BALANCE_AFTER_THE_SHARE);
        FinancialMovement sale = new FinancialMovement(MovementCause.TRANSFER_SALE, SALE_PRICE,
                BALANCE_AFTER_THE_SALE, 0, List.of("Bianchi", "Verdi"));
        FinancialMovement salaries = movement(MovementCause.SALARIES, SALARIES, STARTING_BALANCE);
        return List.of(lastClosing, share, sale, salaries);
    }

    private Season seasonWithMovements(List<FinancialMovement> movements) {
        Season season = ContractSeasons.startedWithEconomy();
        ContractSeasons.giveEveryUserPlayerAContract(season, SALARY_OF_THE_ROSTER_PLAYERS,
                PlayerContract.MAX_YEARS);
        int balance = movements.getLast().balanceAfterThousands();
        ContractSeasons.setUserAccount(season, balance, movements);
        return season;
    }

    private FinancialMovement movement(MovementCause cause, int amount, int balanceAfter) {
        return new FinancialMovement(cause, amount, balanceAfter, 0, List.of());
    }
}
