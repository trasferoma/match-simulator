package org.tasktelemetry.matchsimulator.league.presentation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatNullPointerException;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.tasktelemetry.matchsimulator.coach.squad.Squad;
import org.tasktelemetry.matchsimulator.dugout.StarRater;
import org.tasktelemetry.matchsimulator.engine.team.DevelopmentTraits;
import org.tasktelemetry.matchsimulator.engine.team.Player;
import org.tasktelemetry.matchsimulator.engine.team.PlayerAttributes;
import org.tasktelemetry.matchsimulator.engine.team.Role;
import org.tasktelemetry.matchsimulator.league.TestSquads;
import org.tasktelemetry.matchsimulator.league.evolution.AgeSteps;
import org.tasktelemetry.matchsimulator.league.evolution.PlayerEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.RosterEvolution;
import org.tasktelemetry.matchsimulator.league.evolution.SeasonEvolution;
import org.tasktelemetry.matchsimulator.league.generation.LeagueProfile;
import org.tasktelemetry.matchsimulator.league.market.Transfer;
import org.tasktelemetry.matchsimulator.league.market.TransferReason;
import org.tasktelemetry.matchsimulator.league.model.PlayerId;
import org.tasktelemetry.matchsimulator.league.model.Season;

class SeasonEvolutionPresenterTest {

    private static final int LOW_VALUE = 20;
    private static final int HIGH_VALUE = 95;

    private final SeasonEvolutionPresenter presenter = SeasonEvolutionPresenter.italian();
    private final StarRater starRater = new StarRater(StarScaleDeriver.standard().derive(LeagueProfile.defaults()));

    @Test
    void theValuesUsedByTheTestsFallInTheStarBandsTheyAreMeantFor() {
        int lowStars = starRater.starsOf(player("Basso", Role.MIDFIELDER, 27, LOW_VALUE));
        int highStars = starRater.starsOf(player("Alto", Role.MIDFIELDER, 27, HIGH_VALUE));
        List<Integer> steadyStars = List.of(48, 49, 50, 51, 52, 53, 55, 56).stream()
                .map(value -> starRater.starsOf(player("Medio", Role.MIDFIELDER, 27, value)))
                .distinct()
                .toList();

        assertThat(lowStars).isLessThan(highStars);
        assertThat(steadyStars).hasSize(1);
    }

    @Test
    void theSectionAndItsPartsHaveTheirItalianTitles() {
        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(), List.of()));

        assertThat(view.title()).isEqualTo("Evoluzione della rosa");
        assertThat(view.retiredTitle()).isEqualTo("Ritirati");
        assertThat(view.arrivedTitle()).isEqualTo("Nuovi arrivati");
    }

    @Test
    void anEvolutionWithoutChangesHasNoLines() {
        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(), List.of()));

        assertThat(view.stayingGroups()).isEmpty();
        assertThat(view.unchangedSummary()).isEmpty();
        assertThat(view.retired()).isEmpty();
        assertThat(view.arrived()).isEmpty();
    }

    @Test
    void theViewCarriesTheMaximumOfStarsForDrawingThem() {
        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(), List.of()));

        assertThat(view.maxStars()).isEqualTo(StarRater.MAX_STARS);
    }

    @Test
    void aPlayerWhoStaysShowsAgeAverageStarsAndCauseWithTheSigns() {
        Player before = player("Bianchi", Role.MIDFIELDER, 30, 50);
        Player after = player("Bianchi", Role.MIDFIELDER, 31, 52);
        PlayerEvolution evolution = new PlayerEvolution(before, after, new AgeSteps(-1, 0, 1), 1);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        SeasonEvolutionView.EvolvedLine line = firstLineOf(view);
        assertThat(line.name()).isEqualTo("Bianchi");
        assertThat(line.ageText()).isEqualTo("età 30 → 31");
        assertThat(line.averageText()).isEqualTo("media 50 → 52 (+2)");
        assertThat(line.starsBefore()).isEqualTo(starRater.starsOf(before));
        assertThat(line.starsAfter()).isEqualTo(starRater.starsOf(after));
        assertThat(line.causeText()).isEqualTo("età: fisico -1, tecnico 0, esperienza +1; pagelle +1");
    }

    @Test
    void aDeclineShowsANegativeVariationWithoutAPlusSign() {
        Player before = player("Verdi", Role.FORWARD, 33, 52);
        Player after = player("Verdi", Role.FORWARD, 34, 50);
        PlayerEvolution evolution = new PlayerEvolution(before, after, new AgeSteps(-2, -1, -1), -1);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        SeasonEvolutionView.EvolvedLine line = firstLineOf(view);
        assertThat(line.averageText()).isEqualTo("media 52 → 50 (-2)");
        assertThat(line.causeText()).isEqualTo("età: fisico -2, tecnico -1, esperienza -1; pagelle -1");
    }

    @Test
    void aZeroStepInTheCauseShowsZeroWithoutSign() {
        PlayerEvolution evolution = playerEvolution("Neri", 55, 56);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        assertThat(firstLineOf(view).causeText()).isEqualTo("età: fisico 0, tecnico 0, esperienza 0; pagelle 0");
    }

    @Test
    void theAverageIsTheRoundedMeanOfTheNineValues() {
        PlayerAttributes meanOfFiftyPointOne = new PlayerAttributes(51, 50, 50, 50, 50, 50, 50, 50, 50);
        PlayerAttributes meanOfFiftyPointSeven = new PlayerAttributes(56, 50, 50, 50, 50, 50, 50, 50, 50);
        Player before = new Player("Gialli", Role.FORWARD, 25, meanOfFiftyPointOne);
        Player after = new Player("Gialli", Role.FORWARD, 26, meanOfFiftyPointSeven);
        PlayerEvolution evolution = new PlayerEvolution(before, after, new AgeSteps(0, 0, 0), 0);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        assertThat(firstLineOf(view).averageText()).isEqualTo("media 50 → 51 (+1)");
    }

    @Test
    void aPlayerWhoGainsAStarIsInTheGainedGroupWithTheGainedTrend() {
        PlayerEvolution evolution = playerEvolution("Promosso", LOW_VALUE, HIGH_VALUE);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        SeasonEvolutionView.EvolvedGroup group = view.stayingGroups().get(0);
        assertThat(group.title()).isEqualTo("Chi ha guadagnato una stella");
        SeasonEvolutionView.EvolvedLine line = group.lines().get(0);
        assertThat(line.name()).isEqualTo("Promosso");
        assertThat(line.starsTrend()).isEqualTo(StarsTrend.GAINED);
        assertThat(line.starsBefore()).isLessThan(line.starsAfter());
    }

    @Test
    void aPlayerWhoLosesAStarIsInTheLostGroupWithTheLostTrend() {
        PlayerEvolution evolution = playerEvolution("Calato", HIGH_VALUE, LOW_VALUE);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        SeasonEvolutionView.EvolvedGroup group = view.stayingGroups().get(0);
        assertThat(group.title()).isEqualTo("Chi ha perso una stella");
        SeasonEvolutionView.EvolvedLine line = group.lines().get(0);
        assertThat(line.name()).isEqualTo("Calato");
        assertThat(line.starsTrend()).isEqualTo(StarsTrend.LOST);
        assertThat(line.starsBefore()).isGreaterThan(line.starsAfter());
    }

    @Test
    void aPlayerWhoChangesOnlyTheAverageIsInTheAverageGroupWithASteadyTrend() {
        PlayerEvolution evolution = playerEvolution("Stabile", 50, 52);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(evolution), List.of(), List.of()));

        SeasonEvolutionView.EvolvedGroup group = view.stayingGroups().get(0);
        assertThat(group.title()).isEqualTo("Chi è cambiato nella media");
        assertThat(group.lines().get(0).starsTrend()).isEqualTo(StarsTrend.STEADY);
    }

    @Test
    void theGroupsFollowTheOrderGainedLostAverageAndSkipTheEmptyOnes() {
        PlayerEvolution average = playerEvolution("Media", 50, 52);
        PlayerEvolution lost = playerEvolution("Perso", HIGH_VALUE, LOW_VALUE);
        PlayerEvolution gained = playerEvolution("Guadagnato", LOW_VALUE, HIGH_VALUE);

        SeasonEvolutionView withAll = presenter.viewOf(evolutionOf(List.of(average, lost, gained), List.of(), List.of()));
        SeasonEvolutionView withoutLost = presenter.viewOf(evolutionOf(List.of(average, gained), List.of(), List.of()));

        assertThat(withAll.stayingGroups()).extracting(SeasonEvolutionView.EvolvedGroup::title)
                .containsExactly("Chi ha guadagnato una stella", "Chi ha perso una stella",
                        "Chi è cambiato nella media");
        assertThat(withoutLost.stayingGroups()).extracting(SeasonEvolutionView.EvolvedGroup::title)
                .containsExactly("Chi ha guadagnato una stella", "Chi è cambiato nella media");
    }

    @Test
    void thePlayersWhoGainedStarsKeepTheOrderOfTheRoster() {
        PlayerEvolution first = playerEvolution("Primo", LOW_VALUE, HIGH_VALUE);
        PlayerEvolution second = playerEvolution("Secondo", LOW_VALUE, HIGH_VALUE);
        PlayerEvolution third = playerEvolution("Terzo", LOW_VALUE, HIGH_VALUE);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(first, second, third), List.of(), List.of()));

        assertThat(view.stayingGroups().get(0).lines()).extracting(SeasonEvolutionView.EvolvedLine::name)
                .containsExactly("Primo", "Secondo", "Terzo");
    }

    @Test
    void thePlayersWithOnlyTheAverageChangedAreSortedByDecreasingVariation() {
        PlayerEvolution small = playerEvolution("Piccola", 50, 51);
        PlayerEvolution drop = playerEvolution("Calo", 52, 50);
        PlayerEvolution large = playerEvolution("Grande", 50, 53);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(small, drop, large), List.of(), List.of()));

        assertThat(view.stayingGroups().get(0).lines()).extracting(SeasonEvolutionView.EvolvedLine::name)
                .containsExactly("Grande", "Piccola", "Calo");
    }

    @Test
    void thePlayersWithoutVariationsAreNotListedAndAreCounted() {
        PlayerEvolution first = playerEvolution("Primo", 50, 50);
        PlayerEvolution second = playerEvolution("Secondo", 55, 55);
        PlayerEvolution third = playerEvolution("Terzo", 50, 50);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(first, second, third), List.of(), List.of()));

        assertThat(view.stayingGroups()).isEmpty();
        assertThat(view.unchangedSummary()).isEqualTo("Altri 3 giocatori senza variazioni");
    }

    @Test
    void aSingleUnchangedPlayerIsSummarizedInTheSingular() {
        PlayerEvolution changed = playerEvolution("Cambiato", 50, 52);
        PlayerEvolution unchanged = playerEvolution("Fermo", 50, 50);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(changed, unchanged), List.of(), List.of()));

        assertThat(view.stayingGroups().get(0).lines()).extracting(SeasonEvolutionView.EvolvedLine::name)
                .containsExactly("Cambiato");
        assertThat(view.unchangedSummary()).isEqualTo("Un altro giocatore senza variazioni");
    }

    @Test
    void withoutUnchangedPlayersThereIsNoSummary() {
        PlayerEvolution changed = playerEvolution("Cambiato", 50, 52);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(changed), List.of(), List.of()));

        assertThat(view.unchangedSummary()).isEmpty();
    }

    @Test
    void aRetiredPlayerShowsNameRoleAndAge() {
        Player retired = player("Vecchi", Role.DEFENDER, 35, 50);

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(retired), List.of()));

        assertThat(view.retired()).containsExactly("Vecchi, difensore, 35 anni");
    }

    @Test
    void thePlayersWhoseContractIsNotRenewedAreListedLikeTheRetiredOnes() {
        Player released = player("Scaduto", Role.MIDFIELDER, 31, 50);

        SeasonEvolutionView view = presenter.viewOf(evolutionWithReleased(List.of(released)));

        assertThat(view.releasedTitle()).isEqualTo("Lasciano la rosa a contratto scaduto");
        assertThat(view.released()).containsExactly("Scaduto, centrocampista, 31 anni");
        assertThat(view.retired()).isEmpty();
    }

    @Test
    void withoutReleasedPlayersTheListIsEmptyButTheTitleIsThere() {
        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(), List.of()));

        assertThat(view.released()).isEmpty();
        assertThat(view.releasedTitle()).isEqualTo("Lasciano la rosa a contratto scaduto");
    }

    @Test
    void theReleasedAndTheRetiredStayInTheirOwnLists() {
        Player retired = player("Vecchi", Role.DEFENDER, 35, 50);
        Player released = player("Scaduto", Role.FORWARD, 29, 50);
        Squad squad = TestSquads.squad("a1");
        RosterEvolution evolution = new RosterEvolution("a1", squad, List.of(), List.of(retired),
                List.of(released), List.of());

        SeasonEvolutionView view = presenter.viewOf(evolution);

        assertThat(view.retired()).containsExactly("Vecchi, difensore, 35 anni");
        assertThat(view.released()).containsExactly("Scaduto, attaccante, 29 anni");
    }

    @Test
    void anArrivedPlayerShowsRoleAgeStarsAndTheTraitLevels() {
        Player arrived = new Player("Giovani", Role.FORWARD, 17, uniform(40), new DevelopmentTraits(90, 10));

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(), List.of(arrived)));

        SeasonEvolutionView.ArrivedLine line = view.arrived().get(0);
        assertThat(line.name()).isEqualTo("Giovani");
        assertThat(line.roleText()).isEqualTo("attaccante");
        assertThat(line.ageText()).isEqualTo("Età: 17 anni");
        assertThat(line.starsText()).isEqualTo("Stelle: " + starRater.starsOf(arrived));
        assertThat(line.growthText()).isEqualTo("Talento: alto");
        assertThat(line.resilienceText()).isEqualTo("Resilienza: basso");
    }

    @Test
    void anArrivedPlayerWithNeutralTraitsIsShownAsMedium() {
        Player arrived = new Player("Medi", Role.GOALKEEPER, 18, uniform(40));

        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), List.of(), List.of(arrived)));

        SeasonEvolutionView.ArrivedLine line = view.arrived().get(0);
        assertThat(line.growthText()).isEqualTo("Talento: medio");
        assertThat(line.resilienceText()).isEqualTo("Resilienza: medio");
    }

    @Test
    void theViewsAreImmutableCopiesOfTheLists() {
        List<Player> retired = new ArrayList<>(List.of(player("Vecchi", Role.DEFENDER, 35, 50)));
        SeasonEvolutionView view = presenter.viewOf(evolutionOf(List.of(), retired, List.of()));

        retired.clear();

        assertThat(view.retired()).hasSize(1);
    }

    @Test
    void aMissingEvolutionIsRejected() {
        assertThatNullPointerException().isThrownBy(() -> presenter.viewOf(null));
    }

    @Test
    void theSalesOfTheSeasonChangeAreWrittenWithBuyerAndPrice() {
        Transfer first = sale(1, "Rossi", "Verdi", 1_250);
        Transfer second = sale(2, "Bianchi", "Neri", 400);
        SeasonEvolution evolution = seasonEvolutionWith(List.of(first, second));

        SeasonEvolutionView view = presenter.viewOfSeasonEvolution(evolution);

        assertThat(view.soldTitle()).isEqualTo("Ceduti nel mercato di fine stagione");
        assertThat(view.sold()).containsExactly("Rossi: ceduto a Verdi per 1.250K",
                "Bianchi: ceduto a Neri per 400K");
    }

    @Test
    void withoutSalesTheSoldListIsEmptyAndTheRestOfTheViewIsTheSame() {
        SeasonEvolution evolution = seasonEvolutionWith(List.of());

        SeasonEvolutionView view = presenter.viewOfSeasonEvolution(evolution);

        assertThat(view.sold()).isEmpty();
        assertThat(view).isEqualTo(presenter.viewOf(evolution.userRoster().orElseThrow()));
    }

    @Test
    void theSalesStandNextToTheRetiredAndTheReleased() {
        Player retired = player("Vecchi", Role.DEFENDER, 35, 50);
        Player released = player("Scaduto", Role.FORWARD, 29, 50);
        Squad squad = TestSquads.squad("a1");
        RosterEvolution roster = new RosterEvolution("a1", squad, List.of(), List.of(retired), List.of(released),
                List.of());
        Season season = ContractSeasons.startedWithoutEconomy();
        SeasonEvolution evolution = new SeasonEvolution(season, roster, List.of(sale(3, "Gialli", "Blu", 90)));

        SeasonEvolutionView view = presenter.viewOfSeasonEvolution(evolution);

        assertThat(view.retired()).containsExactly("Vecchi, difensore, 35 anni");
        assertThat(view.released()).containsExactly("Scaduto, attaccante, 29 anni");
        assertThat(view.sold()).containsExactly("Gialli: ceduto a Blu per 90K");
    }

    @Test
    void aSeasonEvolutionWithoutTheUserRosterIsRefused() {
        SeasonEvolution withoutUserRoster = new SeasonEvolution(ContractSeasons.startedWithoutEconomy());

        assertThatIllegalArgumentException().isThrownBy(() -> presenter.viewOfSeasonEvolution(withoutUserRoster))
                .withMessageContaining("no user roster");
    }

    private SeasonEvolution seasonEvolutionWith(List<Transfer> sales) {
        RosterEvolution roster = evolutionOf(List.of(), List.of(), List.of());
        Season season = ContractSeasons.startedWithoutEconomy();
        return new SeasonEvolution(season, roster, sales);
    }

    private Transfer sale(int id, String playerName, String buyer, int priceThousands) {
        return new Transfer(PlayerId.of(id), playerName, Optional.of("a1"), buyer, priceThousands,
                TransferReason.BARGAIN);
    }

    private SeasonEvolutionView.EvolvedLine firstLineOf(SeasonEvolutionView view) {
        return view.stayingGroups().get(0).lines().get(0);
    }

    private RosterEvolution evolutionWithReleased(List<Player> released) {
        Squad squad = TestSquads.squad("a1");
        return new RosterEvolution("a1", squad, List.of(), List.of(), released, List.of());
    }

    private RosterEvolution evolutionOf(List<PlayerEvolution> evolved, List<Player> retired, List<Player> arrived) {
        Squad squad = TestSquads.squad("a1");
        return new RosterEvolution("a1", squad, evolved, retired, arrived);
    }

    private PlayerEvolution playerEvolution(String name, int valueBefore, int valueAfter) {
        Player before = player(name, Role.MIDFIELDER, 27, valueBefore);
        Player after = player(name, Role.MIDFIELDER, 28, valueAfter);
        return new PlayerEvolution(before, after, new AgeSteps(0, 0, 0), 0);
    }

    private Player player(String name, Role role, int age, int value) {
        return new Player(name, role, age, uniform(value));
    }

    private PlayerAttributes uniform(int value) {
        return new PlayerAttributes(value, value, value, value, value, value, value, value, value);
    }
}
